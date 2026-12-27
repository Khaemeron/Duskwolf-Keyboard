// SPDX-License-Identifier: GPL-3.0-only
#include "dictionary.h"

#include <algorithm>
#include <cstring>
#include <unordered_map>
#include <vector>

#include "text.h"

namespace delta {
namespace {

struct Source {
  std::string word, key;
  uint8_t freq, flags;
  std::optional<std::string> whitelist;
  std::vector<std::string> next;
};

std::string_view trim(std::string_view s) {
  size_t a = s.find_first_not_of(" \t\r\n");
  if (a == std::string_view::npos) return {};
  return s.substr(a, s.find_last_not_of(" \t\r\n") - a + 1);
}

std::optional<std::string_view> field(std::string_view line, std::string_view name) {
  while (true) {
    size_t comma = line.find(',');
    std::string_view part = trim(line.substr(0, comma));
    if (part.size() > name.size() && part.substr(0, name.size()) == name && part[name.size()] == '=')
      return part.substr(name.size() + 1);
    if (comma == std::string_view::npos) return std::nullopt;
    line.remove_prefix(comma + 1);
  }
}

void put(std::string& out, uint32_t value, int bytes = 4) {
  for (int i = 0; i < bytes; i++) out += static_cast<char>((value >> (8 * i)) & 0xff);
}

}  // namespace

std::string compile(std::istream& input) {
  std::vector<Source> words;
  std::string raw;
  while (std::getline(input, raw)) {
    std::string_view line = trim(raw);
    if (auto word = field(line, "word")) {
      int freq = 0;
      if (auto f = field(line, "f")) {
        freq = atoi(std::string(*f).c_str());
        if (freq < 0 || freq > 255) freq = 0;
      }
      uint8_t flags = 0;
      if (field(line, "not_a_word") == std::string_view("true")) flags |= NOT_A_WORD;
      if (field(line, "possibly_offensive") == std::string_view("true") ||
          field(line, "flags") == std::string_view("offensive"))
        flags |= OFFENSIVE;
      words.push_back({std::string(*word), fold(*word), static_cast<uint8_t>(freq), flags, {}, {}});
    } else if (words.empty()) {
      continue;
    } else if (auto to = field(line, "shortcut")) {
      if (field(line, "f") == std::string_view("whitelist")) words.back().whitelist = *to;
    } else if (auto next = field(line, "bigram")) {
      words.back().next.emplace_back(*next);
    }
  }
  std::stable_sort(words.begin(), words.end(), [](const Source& a, const Source& b) {
    return a.key != b.key ? a.key < b.key : a.word < b.word;
  });
  words.erase(std::unique(words.begin(), words.end(),
                          [](const Source& a, const Source& b) { return a.word == b.word; }),
              words.end());
  std::unordered_map<std::string_view, uint32_t> index;
  for (size_t i = 0; i < words.size(); i++) index[words[i].word] = i;

  std::string records, blob, links;
  std::u32string previous;
  uint32_t linked = 0;
  for (const Source& w : words) {
    std::u32string key = points(w.key);
    size_t shared = 0;
    while (shared < previous.size() && shared < key.size() && previous[shared] == key[shared])
      shared++;
    shared = std::min<size_t>(shared, 255);
    previous = key;
    uint32_t word_at = blob.size();
    blob += w.word;
    uint32_t key_at = word_at;
    if (w.key != w.word) {
      key_at = blob.size();
      blob += w.key;
    }
    uint32_t whitelist = NONE;
    if (w.whitelist) {
      auto found = index.find(*w.whitelist);
      if (found != index.end()) whitelist = found->second;
    }
    uint32_t first = linked;
    for (const std::string& n : w.next) {
      auto found = index.find(n);
      if (found != index.end()) {
        put(links, found->second);
        linked++;
      }
    }
    put(records, word_at);
    put(records, key_at);
    put(records, whitelist);
    put(records, first);
    records += static_cast<char>(w.freq);
    records += static_cast<char>(w.flags);
    records += static_cast<char>(shared);
    records += static_cast<char>(std::min<uint32_t>(linked - first, 255));
    put(records, w.word.size(), 2);
    put(records, w.key.size(), 2);
  }
  std::string out = "FDC1";
  put(out, words.size());
  put(out, linked);
  put(out, blob.size());
  return out + records + links + blob;
}

uint32_t Dictionary::number(size_t at) const {
  if (at + 4 > size_) return 0;
  return data_[at] | (data_[at + 1] << 8) | (data_[at + 2] << 16) |
         (static_cast<uint32_t>(data_[at + 3]) << 24);
}

std::string_view Dictionary::text(size_t at, size_t length) const {
  if (blob_at_ + at + length > size_) return {};
  return {reinterpret_cast<const char*>(data_ + blob_at_ + at), length};
}

std::optional<Dictionary> Dictionary::open(const uint8_t* data, size_t size) {
  if (!data || size < HEADER || memcmp(data, "FDC1", 4) != 0) return std::nullopt;
  Dictionary d;
  d.data_ = data;
  d.size_ = size;
  uint64_t words = d.number(4), links = d.number(8), blob = d.number(12);
  uint64_t links_at = HEADER + words * RECORD, blob_at = links_at + links * 4;
  if (blob_at + blob != size) return std::nullopt;
  d.words_ = words;
  d.links_at_ = links_at;
  d.blob_at_ = blob_at;
  return d;
}

Entry Dictionary::entry(size_t i) const {
  size_t at = HEADER + i * RECORD;
  uint32_t lengths = number(at + 20);
  return {text(number(at), lengths & 0xffff), text(number(at + 4), lengths >> 16),
          data_[at + 16],     data_[at + 17], data_[at + 18],
          number(at + 8)};
}

std::pair<size_t, size_t> Dictionary::spelled(std::string_view key) const {
  size_t low = 0, high = words_;
  while (low < high) {
    size_t middle = (low + high) / 2;
    if (entry(middle).key < key)
      low = middle + 1;
    else
      high = middle;
  }
  size_t end = low;
  while (end < words_ && entry(end).key == key) end++;
  return {low, end};
}

std::optional<size_t> Dictionary::find(std::string_view word) const {
  auto [from, to] = spelled(fold(word));
  for (size_t i = from; i < to; i++)
    if (entry(i).word == word) return i;
  return std::nullopt;
}

bool Dictionary::contains(std::string_view word) const {
  auto i = find(word);
  return i && !(entry(*i).flags & NOT_A_WORD);
}

}  // namespace delta
