// SPDX-License-Identifier: GPL-3.0-only
#include "text.h"

#include <unicode/uchar.h>
#include <unicode/unorm2.h>
#include <unicode/ustring.h>

namespace delta {

std::u32string points(std::string_view s) {
  std::u32string out;
  out.reserve(s.size());
  for (size_t i = 0; i < s.size();) {
    unsigned char c = s[i];
    int extra = c < 0x80 ? 0 : (c >> 5) == 6 ? 1 : (c >> 4) == 14 ? 2 : (c >> 3) == 30 ? 3 : -1;
    if (extra < 0 || i + extra >= s.size()) {
      out.push_back(0xfffd);
      i++;
      continue;
    }
    char32_t value = extra == 0 ? c : c & (0x3f >> extra);
    for (int k = 1; k <= extra; k++) value = (value << 6) | (s[i + k] & 0x3f);
    out.push_back(value);
    i += extra + 1;
  }
  return out;
}

static void append(std::string& out, char32_t c) {
  if (c < 0x80) {
    out += static_cast<char>(c);
  } else if (c < 0x800) {
    out += static_cast<char>(0xc0 | (c >> 6));
    out += static_cast<char>(0x80 | (c & 0x3f));
  } else if (c < 0x10000) {
    out += static_cast<char>(0xe0 | (c >> 12));
    out += static_cast<char>(0x80 | ((c >> 6) & 0x3f));
    out += static_cast<char>(0x80 | (c & 0x3f));
  } else {
    out += static_cast<char>(0xf0 | (c >> 18));
    out += static_cast<char>(0x80 | ((c >> 12) & 0x3f));
    out += static_cast<char>(0x80 | ((c >> 6) & 0x3f));
    out += static_cast<char>(0x80 | (c & 0x3f));
  }
}

std::string utf8(std::u32string_view s) {
  std::string out;
  out.reserve(s.size());
  for (char32_t c : s) append(out, c);
  return out;
}

std::u16string utf16(std::string_view s) {
  std::u16string out;
  out.reserve(s.size());
  for (char32_t c : points(s)) {
    if (c < 0x10000) {
      out.push_back(static_cast<char16_t>(c));
    } else {
      c -= 0x10000;
      out.push_back(static_cast<char16_t>(0xd800 + (c >> 10)));
      out.push_back(static_cast<char16_t>(0xdc00 + (c & 0x3ff)));
    }
  }
  return out;
}

std::string utf8(std::u16string_view s) {
  std::string out;
  out.reserve(s.size());
  for (size_t i = 0; i < s.size(); i++) {
    char32_t c = s[i];
    if (c >= 0xd800 && c < 0xdc00 && i + 1 < s.size() && s[i + 1] >= 0xdc00 && s[i + 1] < 0xe000)
      c = 0x10000 + ((c - 0xd800) << 10) + (s[++i] - 0xdc00);
    else if (c >= 0xd800 && c < 0xe000)
      c = 0xfffd;
    append(out, c);
  }
  return out;
}

static std::u16string cased(std::string_view word, bool up) {
  std::u16string in = utf16(word), out(in.size() * 3 + 1, u'\0');
  UErrorCode error = U_ZERO_ERROR;
  auto* to = reinterpret_cast<UChar*>(out.data());
  auto* from = reinterpret_cast<const UChar*>(in.data());
  int32_t length = up ? u_strToUpper(to, out.size(), from, in.size(), "", &error)
                      : u_strToLower(to, out.size(), from, in.size(), "", &error);
  if (U_FAILURE(error)) return in;
  out.resize(length);
  return out;
}

std::string lower(std::string_view word) { return utf8(cased(word, false)); }
std::string upper(std::string_view word) { return utf8(cased(word, true)); }

static std::u32string decomposed(std::string_view word) {
  std::u16string in = cased(word, false);
  UErrorCode error = U_ZERO_ERROR;
  const UNormalizer2* nfd = unorm2_getNFDInstance(&error);
  std::u16string out(in.size() * 4 + 4, u'\0');
  int32_t length = unorm2_normalize(nfd, reinterpret_cast<const UChar*>(in.data()), in.size(),
                                    reinterpret_cast<UChar*>(out.data()), out.size(), &error);
  if (U_FAILURE(error)) return points(utf8(in));
  out.resize(length);
  std::u32string all = points(utf8(out)), kept;
  for (char32_t c : all)
    if (!(U_GET_GC_MASK(static_cast<UChar32>(c)) & U_GC_M_MASK)) kept.push_back(c);
  return kept;
}

std::string fold(std::string_view word) {
  std::u32string out;
  for (char32_t c : decomposed(word)) {
    if (c == U'\'' || c == U'\u2019') continue;
    out.push_back(c == U'ł' ? U'l' : c == U'ø' ? U'o' : c == U'đ' ? U'd' : c);
  }
  return utf8(out);
}

std::string unaccented(std::string_view word) { return utf8(decomposed(word)); }

bool alphabetic(char32_t c) {
  return u_hasBinaryProperty(static_cast<UChar32>(c), UCHAR_ALPHABETIC);
}

bool uppercase(char32_t c) {
  return u_hasBinaryProperty(static_cast<UChar32>(c), UCHAR_UPPERCASE);
}

}  // namespace delta
