// SPDX-License-Identifier: GPL-3.0-only
// Learned words and clipboard history, both kept as small text stored by the app.
#pragma once
#include <cstdint>
#include <string>
#include <vector>

namespace delta {

std::string learn(const std::string& stored, const std::string& word);
std::vector<std::string> learned(const std::string& stored);
std::string addClip(const std::string& stored, const std::string& text, int64_t now);
std::string pruneClips(const std::string& stored, int64_t now);
std::vector<std::string> clipTexts(const std::string& stored, int64_t now);

}  // namespace delta
