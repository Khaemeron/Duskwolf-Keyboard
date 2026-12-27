// SPDX-License-Identifier: Apache-2.0
// Which dictionary candidate, if any, replaces the typed word.
#pragma once
#include <optional>
#include <string>
#include <vector>

namespace delta {

// Scores this high come from the dictionary's own whitelist of corrections.
constexpr float WHITELIST = 100.0f;

struct Candidate {
  std::string text;
  float confidence;
  bool known;
};

bool accentsOnly(const std::string& a, const std::string& b);
bool apostropheOnly(const std::string& typed, const std::string& candidate);
bool twoMisses(const std::string& a, const std::string& b);
bool oneEdit(const std::string& a, const std::string& b);
std::string matchCase(const std::string& original, const std::string& replacement);
std::string lastWord(const std::string& value);
std::optional<std::string> best(const std::string& original, bool known,
                                const std::vector<Candidate>& candidates, bool strong);

}  // namespace delta
