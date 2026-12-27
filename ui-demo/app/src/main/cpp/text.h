// SPDX-License-Identifier: GPL-3.0-only
// UTF-8 / UTF-16 / code point conversions and the few Unicode operations the engine needs.
#pragma once
#include <string>
#include <string_view>

namespace delta {

std::u32string points(std::string_view utf8);
std::string utf8(std::u32string_view points);
std::u16string utf16(std::string_view utf8);
std::string utf8(std::u16string_view utf16);

std::string lower(std::string_view word);
std::string upper(std::string_view word);
// Lowercase without accents or apostrophes: the spelling-independent form of a word.
std::string fold(std::string_view word);
// Lowercase without accents; apostrophes stay.
std::string unaccented(std::string_view word);
bool alphabetic(char32_t c);
bool uppercase(char32_t c);

}  // namespace delta
