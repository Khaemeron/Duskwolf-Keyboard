// SPDX-License-Identifier: GPL-3.0-only
// The touch hot paths: which key a finger is on, and how far the space-bar trackpad has moved.
// Nothing here allocates.
#pragma once
#include <cstdint>

namespace delta {

// Seamless hit boxes over the drawn caps. A touch goes to the row whose centre line is nearest,
// then to the nearest cap in that row, so every gap splits down its middle and nothing is dropped.
class HitMap {
 public:
  static constexpr int CAPACITY = 96;
  // `rects` holds left, top, right, bottom per key; extra keys beyond CAPACITY are ignored.
  void set(const float* rects, int count);
  // The key's index, or -1 when there are no keys.
  int find(float x, float y) const;

 private:
  float rects_[CAPACITY * 4] = {};
  int count_ = 0;
};

enum Direction { LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3 };

// Turns a finger's travel into whole cursor steps, keeping the remainder for the next move.
class Trackpad {
 public:
  void start(float x, float y, float stepX, float stepY);
  // Adds the travel and returns the steps to send, packed as four bytes: left, right, up, down.
  uint32_t move(float x, float y);

 private:
  float x_ = 0, y_ = 0, stepX_ = 1, stepY_ = 1, acrossX_ = 0, acrossY_ = 0;
};

}  // namespace delta
