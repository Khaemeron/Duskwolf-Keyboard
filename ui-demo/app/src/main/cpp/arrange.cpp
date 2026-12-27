// SPDX-License-Identifier: GPL-3.0-only
#include "arrange.h"

#include <algorithm>

namespace delta {
namespace {

constexpr float W = 1179.0f;

struct Board {
  std::vector<Slot> slots;
  float top = 0, height = 0;

  void add(const std::string& label, float left, float width) {
    slots.push_back({label, left, top, left + width, top + height});
  }
  void row(int index, bool wide) {
    top = wide ? 1684.0f + 224.0f * index : 1728.0f + 162.0f * index;
    height = wide ? 181.0f : 132.0f;
  }
  void centered(const std::vector<std::string>& labels, float span, float unit, float gap) {
    float n = labels.size();
    float width = std::min(unit, (span - (n - 1) * gap) / n);
    float left = (W - n * width - (n - 1) * gap) / 2;
    for (size_t i = 0; i < labels.size(); i++) add(labels[i], left + i * (width + gap), width);
  }
};

}  // namespace

std::vector<Slot> landscape(const Rows& rows, const std::string& side, const std::string& mode,
                            bool address) {
  Board a;
  for (int r = 0; r < 2; r++) {
    a.row(r, true);
    a.centered(rows[r], 935.5f, 85.0f, 9.5f);
  }
  a.row(2, true);
  a.add(side, 122, 110);
  a.centered(rows[2], 652, rows[2].size() < 7 ? 122.0f : 85.0f, 9.5f);
  a.add("delete", 947, 110);
  a.row(3, true);
  a.add("emoji", 122, 110);
  a.add(mode, 242, 110);
  if (address) {
    a.add("space", 362, 271);
    a.add("@", 643, 84);
  } else {
    a.add("space", 362, 365);
  }
  a.add(".", 737, 80);
  a.add("return", 827, 110);
  a.add("mic", 947, 110);
  return a.slots;
}

std::vector<Slot> split(const Rows& rows, const std::string& side, const std::string& mode,
                        bool landscape, bool address) {
  Board a;
  float margin = landscape ? 100.0f : 10.0f, pitch = landscape ? 72.0f : 100.0f;
  float gap = landscape ? 10.0f : 9.0f, key = pitch - gap, wide = 1.35f * pitch;
  for (size_t r = 0; r < rows.size() && r < 3; r++) {
    const auto& labels = rows[r];
    a.row(r, landscape);
    int n = labels.size();
    int half = std::min(5, (n + 1) / 2);
    // Eleven or more letters share none: five on the left, the rest on the right.
    bool wideRow = n > 10;
    int rest = wideRow ? n - half : half;
    float offset = r == 2 ? 1.5f * pitch : (n % 2 == 1 && !wideRow) ? pitch / 2 : 0.0f;
    for (int i = 0; i < half && i < n; i++) a.add(labels[i], margin + offset + i * pitch, key);
    float inset = wideRow ? 0.0f : offset;
    float right = W - margin - inset - (rest * pitch - gap);
    for (int i = 0; i < rest; i++) a.add(labels[n - rest + i], right + i * pitch, key);
  }
  a.row(2, landscape);
  a.add(side, margin, wide);
  a.add("delete", W - margin - wide, wide);

  a.row(3, landscape);
  float small = 0.85f * pitch, leftEnd = margin + 5.5f * pitch - gap;
  float emoji = margin + wide + gap, space = emoji + small + gap;
  a.add(mode, margin, wide);
  a.add("emoji", emoji, small);
  // The right half starts where the left one ends, mirrored, so both space bars match.
  float rightStart = W - leftEnd, enter = W - margin - wide;
  float mic = enter - gap - small, rightEnd = mic - gap;
  if (address) {
    a.add("space", space, leftEnd - space - pitch);
    a.add("@", leftEnd - key, key);
    a.add("space", rightStart, rightEnd - rightStart - pitch);
    a.add(".", rightEnd - key, key);
  } else {
    a.add("space", space, leftEnd - space);
    a.add("space", rightStart, rightEnd - rightStart);
  }
  a.add("mic", mic, small);
  a.add("return", enter, wide);
  return a.slots;
}

}  // namespace delta
