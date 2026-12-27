// SPDX-License-Identifier: GPL-3.0-only
#include "touch.h"

#include <algorithm>
#include <cfloat>
#include <cmath>

namespace delta {

void HitMap::set(const float* rects, int count) {
  count_ = std::clamp(count, 0, CAPACITY);
  std::copy(rects, rects + count_ * 4, rects_);
}

int HitMap::find(float x, float y) const {
  float row = 0, nearestRow = FLT_MAX;
  for (int i = 0; i < count_; i++) {
    float centre = (rects_[i * 4 + 1] + rects_[i * 4 + 3]) / 2;
    if (std::fabs(y - centre) < nearestRow) {
      nearestRow = std::fabs(y - centre);
      row = centre;
    }
  }
  int found = -1;
  float bestEdge = FLT_MAX, bestCentre = FLT_MAX;
  for (int i = 0; i < count_; i++) {
    const float* r = &rects_[i * 4];
    if (std::fabs((r[1] + r[3]) / 2 - row) > 1) continue;
    float edge = std::max(0.0f, std::max(r[0] - x, x - r[2]));
    float centre = std::fabs(x - (r[0] + r[2]) / 2);
    if (edge < bestEdge || (edge == bestEdge && centre < bestCentre)) {
      found = i;
      bestEdge = edge;
      bestCentre = centre;
    }
  }
  return found;
}

void Trackpad::start(float x, float y, float stepX, float stepY) {
  x_ = x;
  y_ = y;
  stepX_ = std::max(stepX, 1.0f);
  stepY_ = std::max(stepY, 1.0f);
  acrossX_ = acrossY_ = 0;
}

uint32_t Trackpad::move(float x, float y) {
  acrossX_ += x - x_;
  acrossY_ += y - y_;
  x_ = x;
  y_ = y;
  // Steps beyond what one byte holds are dropped rather than replayed later.
  auto take = [](float& across, float step) {
    int steps = static_cast<int>(across / step);
    across -= steps * step;
    return std::clamp(steps, -255, 255);
  };
  int h = take(acrossX_, stepX_), v = take(acrossY_, stepY_);
  auto at = [](int steps, Direction d) { return static_cast<uint32_t>(steps) << (8 * d); };
  return at(std::max(-h, 0), LEFT) | at(std::max(h, 0), RIGHT) | at(std::max(-v, 0), UP) |
         at(std::max(v, 0), DOWN);
}

}  // namespace delta
