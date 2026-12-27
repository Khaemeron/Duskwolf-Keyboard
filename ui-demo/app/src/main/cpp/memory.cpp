// SPDX-License-Identifier: GPL-3.0-only
#include "memory.h"

#include <algorithm>
#include <cstdlib>
#include <optional>

#include "text.h"

namespace delta {
namespace {

constexpr int THRESHOLD = 3;
constexpr size_t CAPACITY = 500, CLIPS = 6, CLIP_LENGTH = 2000;
constexpr int64_t LIFETIME_MS = 60 * 60 * 1000;
constexpr char ALPHABET[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

std::string encode(const std::string& in) {
  std::string out;
  for (size_t i = 0; i < in.size(); i += 3) {
    uint32_t block = static_cast<uint8_t>(in[i]) << 16;
    if (i + 1 < in.size()) block |= static_cast<uint8_t>(in[i + 1]) << 8;
    if (i + 2 < in.size()) block |= static_cast<uint8_t>(in[i + 2]);
    out += ALPHABET[block >> 18];
    out += ALPHABET[(block >> 12) & 63];
    out += i + 1 < in.size() ? ALPHABET[(block >> 6) & 63] : '=';
    out += i + 2 < in.size() ? ALPHABET[block & 63] : '=';
  }
  return out;
}

std::optional<std::string> decode(const std::string& in) {
  if (in.size() % 4) return std::nullopt;
  std::string out;
  uint32_t block = 0;
  int bits = 0;
  for (char c : in) {
    if (c == '=') break;
    const char* at = std::find(ALPHABET, ALPHABET + 64, c);
    if (at == ALPHABET + 64) return std::nullopt;
    block = (block << 6) | (at - ALPHABET);
    bits += 6;
    if (bits >= 8) {
      bits -= 8;
      out += static_cast<char>((block >> bits) & 0xff);
    }
  }
  return out;
}

template <typename F>
void lines(const std::string& stored, F&& found) {
  size_t start = 0;
  while (start < stored.size()) {
    size_t end = stored.find('\n', start);
    if (end == std::string::npos) end = stored.size();
    std::string line = stored.substr(start, end - start);
    size_t tab = line.find('\t');
    if (tab != std::string::npos) found(line.substr(0, tab), line.substr(tab + 1));
    start = end + 1;
  }
}

bool number(const std::string& s, long long& out) {
  if (s.empty()) return false;
  char* end = nullptr;
  out = strtoll(s.c_str(), &end, 10);
  return *end == '\0';
}

std::vector<std::pair<std::string, int>> counts(const std::string& stored) {
  std::vector<std::pair<std::string, int>> all;
  lines(stored, [&](const std::string& word, const std::string& count) {
    long long n;
    if (!word.empty() && number(count, n) && n >= 0) all.emplace_back(word, n);
  });
  return all;
}

std::vector<std::pair<int64_t, std::string>> clips(const std::string& stored, int64_t now) {
  std::vector<std::pair<int64_t, std::string>> all;
  lines(stored, [&](const std::string& time, const std::string& encoded) {
    long long at;
    if (!number(time, at) || now - at >= LIFETIME_MS) return;
    if (auto text = decode(encoded)) all.emplace_back(at, *text);
  });
  return all;
}

std::string write(const std::vector<std::pair<int64_t, std::string>>& entries) {
  std::string out;
  for (const auto& [time, text] : entries) out += std::to_string(time) + '\t' + encode(text) + '\n';
  return out;
}

}  // namespace

std::string learn(const std::string& stored, const std::string& word) {
  std::u32string letters = points(word);
  if (letters.size() < 3 || !std::all_of(letters.begin(), letters.end(), alphabetic)) return stored;
  auto all = counts(stored);
  int before = 0;
  auto at = std::find_if(all.begin(), all.end(), [&](const auto& e) { return e.first == word; });
  if (at != all.end()) {
    before = at->second;
    all.erase(at);
  }
  all.emplace_back(word, std::min(THRESHOLD, before + 1));
  std::string out;
  for (size_t i = all.size() > CAPACITY ? all.size() - CAPACITY : 0; i < all.size(); i++)
    out += all[i].first + '\t' + std::to_string(all[i].second) + '\n';
  return out;
}

std::vector<std::string> learned(const std::string& stored) {
  std::vector<std::string> out;
  for (const auto& [word, n] : counts(stored))
    if (n >= THRESHOLD) out.push_back(word);
  return out;
}

std::string addClip(const std::string& stored, const std::string& text, int64_t now) {
  if (text.find_first_not_of(" \t\r\n") == std::string::npos || utf16(text).size() > CLIP_LENGTH)
    return stored;
  auto all = clips(stored, now);
  all.erase(std::remove_if(all.begin(), all.end(),
                           [&](const auto& e) { return e.second == text; }),
            all.end());
  all.insert(all.begin(), {now, text});
  if (all.size() > CLIPS) all.resize(CLIPS);
  return write(all);
}

std::string pruneClips(const std::string& stored, int64_t now) { return write(clips(stored, now)); }

std::vector<std::string> clipTexts(const std::string& stored, int64_t now) {
  std::vector<std::string> out;
  for (auto& [time, text] : clips(stored, now)) out.push_back(text);
  return out;
}

}  // namespace delta
