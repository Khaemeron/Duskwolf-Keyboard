// SPDX-License-Identifier: GPL-3.0-only
// Candidates for a typed word, weighed by where the fingers landed and how common the word is.
#pragma once
#include <string>
#include <unordered_map>
#include <vector>

#include "dictionary.h"

namespace delta {

// Key centres and the width of a letter key, in the keyboard's own units.
struct Keys {
  std::unordered_map<char32_t, std::pair<float, float>> centres;
  float width = 0;
  // `rects` holds left, top, width and height for each code.
  static Keys of(const std::vector<int>& codes, const std::vector<int>& rects);
};

struct Suggestion {
  std::string word;
  int score;
  float confidence;
};

// Likely words for what was typed, best first; with nothing typed, likely next words.
std::vector<Suggestion> suggest(const Dictionary& dictionary, const Keys& keys,
                                const std::string& word, const std::vector<int>& x,
                                const std::vector<int>& y, const std::string& previous);

}  // namespace delta
