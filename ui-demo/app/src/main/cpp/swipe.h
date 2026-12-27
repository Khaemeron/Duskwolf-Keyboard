// SPDX-License-Identifier: GPL-3.0-only
// Swipe decoding and word completion.
#pragma once
#include <array>
#include <cstdint>
#include <string>
#include <unordered_map>
#include <vector>

namespace delta {

using Point = std::array<float, 2>;

class Lexicon {
 public:
  // `words` are lower case, most frequent first; `letters` holds each word's letters and `bases`
  // maps an accented letter to its plain one.
  Lexicon(std::vector<std::string> words, const std::vector<std::vector<int>>& letters,
          const std::unordered_map<int, int>& bases);
  // Indices of up to `limit` longer words starting with the prefix, most frequent first.
  std::vector<int> complete(const std::string& prefix, size_t limit) const;
  // Indices of up to `limit` words matching the traced points, best first.
  std::vector<int> decode(const std::vector<Point>& trace, const std::unordered_map<int, Point>& keys,
                          float keyWidth, size_t limit) const;

 private:
  std::vector<std::string> words_;
  std::vector<uint32_t> sorted_;
  std::vector<uint16_t> letters_;
  std::vector<uint32_t> starts_;
  std::vector<std::pair<int, int>> alphabet_;
};

}  // namespace delta
