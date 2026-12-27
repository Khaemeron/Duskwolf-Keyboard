// SPDX-License-Identifier: GPL-3.0-only
// Key positions for the landscape and split layouts, in the keyboard's 1179-unit coordinates.
#pragma once
#include <string>
#include <vector>

namespace delta {

struct Slot {
  std::string label;
  float left, top, right, bottom;
};
using Rows = std::vector<std::vector<std::string>>;

// The full-width landscape keyboard. `rows` holds the three upper rows of characters.
std::vector<Slot> landscape(const Rows& rows, const std::string& side, const std::string& mode,
                            bool address);
// Two halves for thumbs; a middle key of an odd row appears on both sides.
std::vector<Slot> split(const Rows& rows, const std::string& side, const std::string& mode,
                        bool landscape, bool address);

}  // namespace delta
