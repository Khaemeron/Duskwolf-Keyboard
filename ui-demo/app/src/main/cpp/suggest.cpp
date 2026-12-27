// SPDX-License-Identifier: GPL-3.0-only
#include "suggest.h"

#include <algorithm>
#include <cmath>
#include <optional>

#include "text.h"

namespace delta {
namespace {

constexpr size_t LIMIT = 18;
// Confidence of a dictionary's own listed correction; see WHITELIST in correct.h.
constexpr float LISTED = 1000.0f;

using Touch = std::optional<std::pair<float, float>>;

// The cost of having meant `wanted` when the finger landed at `touch` and gave `typed`.
float miss(const Keys& keys, char32_t typed, char32_t wanted, const Touch& touch) {
  if (typed == wanted) return 0.0f;
  auto a = keys.centres.find(typed), b = keys.centres.find(wanted);
  if (a == keys.centres.end() || b == keys.centres.end()) return 2.4f;
  auto at = touch ? *touch : a->second;
  auto distance = [&](std::pair<float, float> p) {
    return hypotf(p.first - at.first, p.second - at.second) / std::max(keys.width, 1.0f);
  };
  float extra = std::max(distance(b->second) - distance(a->second), 0.0f);
  return std::min(0.3f + 0.35f * extra * extra, 2.4f);
}

// Cheapest edits from what was typed to every dictionary spelling within reach.
template <typename F>
void near(const Dictionary& dictionary, const Keys& keys, const std::u32string& typed,
          const std::vector<Touch>& touches, F&& found) {
  size_t n = typed.size();
  float budget = n <= 1 ? 0.7f : n == 2 ? 1.2f : n <= 4 ? 1.7f : 2.2f;
  // Row d holds the cost of matching the first d letters of a word with each typed prefix.
  // All rows share one buffer, sized for the deepest branch, so the walk never allocates.
  size_t w = n + 1;
  std::vector<float> rows(w * (n + 4), 0.0f);
  for (size_t i = 0; i < w; i++) rows[i] = i * 1.3f;
  size_t used = 1;
  std::u32string letters;
  letters.reserve(n + 4);
  // The depth at which the current branch became hopeless.
  size_t dead = SIZE_MAX;
  for (size_t i = 0; i < dictionary.size(); i++) {
    size_t shared = dictionary.shared(i);
    if (shared >= dead) continue;
    std::string_view key = dictionary.entry(i).key;
    dead = SIZE_MAX;
    size_t keep = std::min(shared, used - 1);
    used = keep + 1;
    if (letters.size() > keep) letters.resize(keep);
    size_t skipped_letters = 0;
    for (size_t at = 0; at < key.size();) {
      unsigned char first = key[at];
      int extra_bytes = first < 0x80 ? 0 : (first >> 5) == 6 ? 1 : (first >> 4) == 14 ? 2 : 3;
      char32_t c = extra_bytes == 0 ? first : first & (0x3f >> extra_bytes);
      for (int k = 1; k <= extra_bytes && at + k < key.size(); k++)
        c = (c << 6) | (key[at + k] & 0x3f);
      at += extra_bytes + 1;
      if (skipped_letters++ < keep) continue;
      size_t depth = used;
      if (depth > n + 3) {
        dead = depth - 1;
        break;
      }
      const float* above = &rows[(depth - 1) * w];
      bool repeated = !letters.empty() && letters.back() == c;
      // A letter the typist left out; a missed double letter is the likeliest.
      float skipped = repeated ? 0.7f : 1.0f;
      float* row = &rows[depth * w];
      row[0] = above[0] + skipped;
      for (size_t k = 1; k <= n; k++) {
        float substitute = above[k - 1] + miss(keys, typed[k - 1], c, touches[k - 1]);
        bool doubled = k > 1 && typed[k - 2] == typed[k - 1];
        float extra = row[k - 1] + (doubled ? 0.7f : 1.1f);
        float best = std::min(std::min(substitute, extra), above[k] + skipped);
        if (k > 1 && depth > 1 && c == typed[k - 2] && letters[depth - 2] == typed[k - 1])
          best = std::min(best, rows[(depth - 2) * w + k - 2] + 0.7f);
        row[k] = best;
      }
      bool hopeless = std::all_of(row, row + w, [&](float v) { return v > budget; });
      used++;
      letters.push_back(c);
      if (hopeless) {
        dead = depth;
        break;
      }
    }
    if (dead != SIZE_MAX) continue;
    float cost = rows[(used - 1) * w + n];
    if (cost <= budget) found(i, cost);
  }
}

// Two common words run together, a missed space bar.
std::optional<Suggestion> split(const Dictionary& dictionary, const std::string& word) {
  std::u32string all = points(lower(word));
  auto strength = [&](const std::string& part) -> std::optional<int> {
    auto i = dictionary.find(part);
    if (!i) return std::nullopt;
    Entry e = dictionary.entry(*i);
    if ((e.flags & (NOT_A_WORD | OFFENSIVE)) || e.freq < 120) return std::nullopt;
    return e.freq;
  };
  int best = -1;
  std::string found;
  for (size_t at = 2; at < all.size(); at++) {
    if (all.size() - at < 2) continue;
    std::string a = utf8(std::u32string_view(all).substr(0, at));
    std::string b = utf8(std::u32string_view(all).substr(at));
    auto first = strength(a);
    if (!first) continue;
    auto second = strength(b);
    if (!second) continue;
    if (std::min(*first, *second) >= best) {
      best = std::min(*first, *second);
      found = a + " " + b;
    }
  }
  if (best < 0) return std::nullopt;
  return Suggestion{found, 1, 0.25f};
}

}  // namespace

Keys Keys::of(const std::vector<int>& codes, const std::vector<int>& rects) {
  Keys keys;
  for (size_t i = 0; i < codes.size() && i * 4 + 3 < rects.size(); i++) {
    const int* r = &rects[i * 4];
    keys.centres[static_cast<char32_t>(codes[i])] = {r[0] + r[2] / 2.0f, r[1] + r[3] / 2.0f};
    if (codes[i] != ' ' && (keys.width == 0 || r[2] < keys.width)) keys.width = r[2];
  }
  return keys;
}

std::vector<Suggestion> suggest(const Dictionary& dictionary, const Keys& keys,
                                const std::string& word, const std::vector<int>& x,
                                const std::vector<int>& y, const std::string& previous) {
  std::optional<size_t> before;
  if (!previous.empty()) {
    before = dictionary.find(previous);
    if (!before) {
      auto [from, to] = dictionary.spelled(fold(previous));
      for (size_t i = from; i < to; i++)
        if (!before || dictionary.entry(i).freq >= dictionary.entry(*before).freq) before = i;
    }
  }
  std::vector<size_t> follows;
  if (before) dictionary.next(*before, [&](size_t i) { follows.push_back(i); });
  auto hidden = [](uint8_t flags) { return (flags & (NOT_A_WORD | OFFENSIVE)) != 0; };
  std::unordered_map<size_t, float> best;
  auto offer = [&](size_t i, float confidence) {
    float& slot = best[i];
    slot = std::max(slot, confidence);
  };
  if (word.empty()) {
    for (size_t rank = 0; rank < follows.size(); rank++)
      if (!hidden(dictionary.entry(follows[rank]).flags))
        offer(follows[rank], 0.9f - rank * 0.02f);
  } else {
    std::string small = lower(word), key = fold(word);
    std::u32string typed = points(key);
    // Touch points line up with the typed letters only when folding removed none of them.
    bool aligned = typed.size() == x.size() && x.size() == y.size();
    std::vector<Touch> touches(typed.size());
    for (size_t i = 0; aligned && i < typed.size(); i++)
      touches[i] = std::pair<float, float>(x[i], y[i]);
    auto listed = [&](size_t i) {
      Entry e = dictionary.entry(i);
      if (e.whitelist != NONE && lower(e.word) == small) offer(e.whitelist, LISTED);
    };
    auto [from, to] = dictionary.spelled(key);
    for (size_t i = from; i < to; i++) listed(i);
    if (auto exact = dictionary.find(small)) listed(*exact);
    near(dictionary, keys, typed, touches, [&](size_t i, float cost) {
      Entry entry = dictionary.entry(i);
      if (hidden(entry.flags)) return;
      // Accents and apostrophes cost little, but the exact spelling still wins.
      float spelled = lower(entry.word) == small ? 0.0f : 0.08f;
      float context = std::find(follows.begin(), follows.end(), i) != follows.end() ? 1.3f : 1.0f;
      float rarity = 0.3f + 0.7f * entry.freq / 255.0f;
      offer(i, std::min(rarity * context * expf(-0.75f * (cost + spelled)), 1.0f));
    });
  }
  std::vector<std::pair<size_t, float>> ranked(best.begin(), best.end());
  std::sort(ranked.begin(), ranked.end(), [](const auto& a, const auto& b) {
    return a.second != b.second ? a.second > b.second : a.first < b.first;
  });
  if (ranked.size() > LIMIT) ranked.resize(LIMIT);
  std::vector<Suggestion> out;
  bool weak = true;
  for (auto [i, confidence] : ranked) {
    out.push_back({std::string(dictionary.entry(i).word),
                   static_cast<int>(std::min(confidence, LISTED) * 1000000.0f), confidence});
    weak = weak && confidence < 0.185f;
  }
  if (weak)
    if (auto pair = split(dictionary, word)) out.insert(out.begin(), *pair);
  return out;
}

}  // namespace delta
