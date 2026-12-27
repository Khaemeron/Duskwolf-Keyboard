// SPDX-License-Identifier: Apache-2.0
#include "correct.h"

#include <algorithm>
#include <cmath>

#include "text.h"

namespace delta {
namespace {

std::u32string small(const std::string& s) { return points(lower(s)); }
bool same(const std::string& a, const std::string& b) { return small(a) == small(b); }

}  // namespace

bool accentsOnly(const std::string& a, const std::string& b) {
  return !same(a, b) && unaccented(a) == unaccented(b);
}

bool apostropheOnly(const std::string& typed, const std::string& candidate) {
  std::u32string bare;
  for (char32_t c : points(candidate))
    if (c != U'\'' && c != U'\u2019') bare.push_back(c);
  std::string joined = utf8(bare);
  return joined != candidate && same(joined, typed);
}

bool twoMisses(const std::string& a, const std::string& b) {
  std::u32string x = small(a), y = small(b);
  if (x.size() != y.size()) return false;
  int differ = 0;
  for (size_t i = 0; i < x.size(); i++) differ += x[i] != y[i];
  return differ >= 1 && differ <= 2;
}

bool oneEdit(const std::string& a, const std::string& b) {
  std::u32string x = small(a), y = small(b);
  size_t longest = std::max(x.size(), y.size()), shortest = std::min(x.size(), y.size());
  if (x == y || longest - shortest > 1) return false;
  if (x.size() == y.size()) {
    std::vector<size_t> differ;
    for (size_t i = 0; i < x.size(); i++)
      if (x[i] != y[i]) differ.push_back(i);
    if (differ.size() == 1) return true;
    if (differ.size() != 2) return false;
    size_t i = differ[0], j = differ[1];
    return j == i + 1 && x[i] == y[j] && x[j] == y[i];
  }
  const std::u32string& more = x.size() > y.size() ? x : y;
  const std::u32string& less = x.size() > y.size() ? y : x;
  size_t i = 0, k = 0;
  int skips = 0;
  while (i < more.size() && k < less.size()) {
    if (more[i] == less[k])
      k++;
    else if (++skips > 1)
      return false;
    i++;
  }
  return true;
}

std::string matchCase(const std::string& original, const std::string& replacement) {
  std::u32string from = points(original), to = points(replacement);
  if (from.size() > 1 && original == upper(original)) return upper(replacement);
  if (!from.empty() && !to.empty() && uppercase(from[0]))
    return upper(utf8(std::u32string_view(to).substr(0, 1))) +
           utf8(std::u32string_view(to).substr(1));
  return replacement;
}

std::string lastWord(const std::string& value) {
  std::u32string all = points(value);
  size_t end = all.size();
  while (end > 0 && !alphabetic(all[end - 1])) end--;
  size_t start = end;
  while (start > 0 && alphabetic(all[start - 1])) start--;
  return utf8(std::u32string_view(all).substr(start, end - start));
}

std::optional<std::string> best(const std::string& original, bool known,
                                const std::vector<Candidate>& candidates, bool strong) {
  if (original.empty()) return std::nullopt;
  size_t length = points(original).size();
  float own = -1.0f;
  for (const Candidate& c : candidates)
    if (same(c.text, original) && std::isfinite(c.confidence)) own = std::max(own, c.confidence);
  std::vector<std::pair<std::u32string, const Candidate*>> distinct;
  for (const Candidate& c : candidates) {
    if (!c.known || !std::isfinite(c.confidence) || c.confidence < 0.185f) continue;
    bool listed = c.confidence >= WHITELIST;
    bool accents = accentsOnly(original, c.text);
    bool eligible =
        listed  ? !known || apostropheOnly(original, c.text)
        : known ? accents && own >= 0.0f && c.confidence - own >= 0.1f
                : oneEdit(original, c.text) || accents ||
                      (strong && length >= 5 && c.confidence >= 0.3f && twoMisses(original, c.text));
    if (!eligible || length < (listed || accents ? 2u : 3u)) continue;
    std::u32string key = small(c.text);
    auto entry = std::find_if(distinct.begin(), distinct.end(),
                              [&](const auto& d) { return d.first == key; });
    if (entry == distinct.end())
      distinct.emplace_back(key, &c);
    else if (c.confidence > entry->second->confidence)
      entry->second = &c;
  }
  std::stable_sort(distinct.begin(), distinct.end(), [](const auto& a, const auto& b) {
    return a.second->confidence > b.second->confidence;
  });
  if (distinct.empty()) return std::nullopt;
  const Candidate& top = *distinct[0].second;
  // Two accented forms of one word both beat the bare one.
  bool clear = distinct.size() == 1 || top.confidence >= WHITELIST ||
               top.confidence - distinct[1].second->confidence >= 0.02f ||
               (accentsOnly(original, top.text) && accentsOnly(original, distinct[1].second->text));
  if (!clear) return std::nullopt;
  return matchCase(original, top.text);
}

}  // namespace delta
