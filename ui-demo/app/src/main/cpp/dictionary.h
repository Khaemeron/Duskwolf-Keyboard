// SPDX-License-Identifier: GPL-3.0-only
// A compact, memory-mapped dictionary. Entries are sorted by their folded spelling, and each stores
// how many letters it shares with the one before, so a search can skip whole branches.
#pragma once
#include <cstdint>
#include <istream>
#include <optional>
#include <string>
#include <string_view>

namespace delta {

constexpr uint32_t NONE = 0xffffffffu;
constexpr uint8_t NOT_A_WORD = 1, OFFENSIVE = 2;

struct Entry {
  std::string_view word, key;
  uint8_t freq, flags;
  size_t shared;
  uint32_t whitelist;
};

// Builds the binary form of a LatinIME "combined" word list.
std::string compile(std::istream& input);

class Dictionary {
 public:
  // A view over bytes that outlive it. Refuses anything whose header does not match its size.
  static std::optional<Dictionary> open(const uint8_t* data, size_t size);

  size_t size() const { return words_; }
  size_t shared(size_t i) const { return data_[HEADER + i * RECORD + 18]; }
  Entry entry(size_t i) const;
  // The words that most often follow this one, most likely first.
  template <typename F>
  void next(size_t i, F&& found) const {
    size_t at = HEADER + i * RECORD, first = number(at + 12), count = data_[at + 19];
    for (size_t n = first; n < first + count; n++) {
      size_t link = number(links_at_ + 4 * n);
      if (link < words_) found(link);
    }
  }
  // All entries with this folded spelling, as a half-open range.
  std::pair<size_t, size_t> spelled(std::string_view key) const;
  // The entry with exactly this spelling, capitals and accents included.
  std::optional<size_t> find(std::string_view word) const;
  bool contains(std::string_view word) const;

 private:
  static constexpr size_t HEADER = 16, RECORD = 24;
  uint32_t number(size_t at) const;
  std::string_view text(size_t at, size_t length) const;
  const uint8_t* data_ = nullptr;
  size_t size_ = 0, words_ = 0, links_at_ = 0, blob_at_ = 0;
};

}  // namespace delta
