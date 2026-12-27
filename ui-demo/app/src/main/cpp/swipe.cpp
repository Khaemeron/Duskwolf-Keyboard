// SPDX-License-Identifier: GPL-3.0-only
#include "swipe.h"

#include <algorithm>
#include <cmath>
#include <limits>
#include <numeric>
#include <optional>

namespace delta {
namespace {

// Points per resampled path; matches SwipeDecoder.java.
constexpr int N = 32;

float distance(Point a, Point b) {
  return static_cast<float>(std::hypot(static_cast<double>(a[0] - b[0]),
                                       static_cast<double>(a[1] - b[1])));
}

std::array<Point, N> resample(const std::vector<Point>& points, std::vector<float>& length) {
  length.clear();
  length.push_back(0);
  for (size_t i = 1; i < points.size(); i++)
    length.push_back(length[i - 1] + distance(points[i], points[i - 1]));
  std::array<Point, N> out{};
  size_t j = 1;
  for (int k = 0; k < N; k++) {
    float target = length.back() * k / (N - 1);
    while (j < points.size() - 1 && length[j] < target) j++;
    Point a = points[j - 1], b = points[j];
    float segment = length[j] - length[j - 1];
    float f = segment > 0 ? std::clamp((target - length[j - 1]) / segment, 0.0f, 1.0f) : 0.0f;
    out[k] = {a[0] + f * (b[0] - a[0]), a[1] + f * (b[1] - a[1])};
  }
  return out;
}

}  // namespace

Lexicon::Lexicon(std::vector<std::string> words, const std::vector<std::vector<int>>& letters,
                 const std::unordered_map<int, int>& bases)
    : words_(std::move(words)) {
  sorted_.resize(words_.size());
  std::iota(sorted_.begin(), sorted_.end(), 0);
  std::stable_sort(sorted_.begin(), sorted_.end(),
                   [&](uint32_t a, uint32_t b) { return words_[a] < words_[b]; });
  starts_.push_back(0);
  std::unordered_map<int, uint16_t> seen;
  for (const auto& word : letters) {
    for (int letter : word) {
      auto found = seen.find(letter);
      if (found == seen.end()) {
        auto base = bases.find(letter);
        alphabet_.emplace_back(letter, base == bases.end() ? letter : base->second);
        found = seen.emplace(letter, alphabet_.size() - 1).first;
      }
      letters_.push_back(found->second);
    }
    starts_.push_back(letters_.size());
  }
}

std::vector<int> Lexicon::complete(const std::string& prefix, size_t limit) const {
  std::vector<uint32_t> found;
  if (limit == 0) return {};
  auto from = std::lower_bound(sorted_.begin(), sorted_.end(), prefix,
                               [&](uint32_t i, const std::string& p) { return words_[i] < p; });
  for (; from != sorted_.end(); ++from) {
    uint32_t i = *from;
    const std::string& word = words_[i];
    if (word.compare(0, prefix.size(), prefix) != 0) break;
    if (word.size() == prefix.size() || (found.size() == limit && i >= found.back())) continue;
    found.insert(std::lower_bound(found.begin(), found.end(), i), i);
    if (found.size() > limit) found.resize(limit);
  }
  return {found.begin(), found.end()};
}

std::vector<int> Lexicon::decode(const std::vector<Point>& points,
                                 const std::unordered_map<int, Point>& keys, float keyWidth,
                                 size_t limit) const {
  if (points.size() < 2 || limit == 0) return {};
  std::vector<float> length;
  auto trace = resample(points, length);
  std::vector<std::optional<Point>> centers;
  for (auto [letter, base] : alphabet_) {
    auto found = keys.find(letter);
    if (found == keys.end()) found = keys.find(base);
    centers.push_back(found == keys.end() ? std::nullopt : std::optional<Point>(found->second));
  }
  float near = keyWidth * 1.3f;
  std::vector<std::pair<double, int>> best;
  std::vector<Point> path;
  for (size_t i = 0; i < words_.size(); i++) {
    size_t from = starts_[i], count = starts_[i + 1] - from;
    if (count < 2) continue;
    auto first = centers[letters_[from]], last = centers[letters_[from + count - 1]];
    if (!first || !last) continue;
    if (distance(trace[0], *first) > near || distance(trace[N - 1], *last) > near) continue;
    double penalty = 0.05 * std::log(static_cast<double>(i + 1));
    double worst = best.size() == limit ? best.back().first
                                        : std::numeric_limits<double>::infinity();
    // The list is in frequency order, so from here on no word can make the cut.
    if (penalty >= worst) break;
    path.clear();
    bool usable = true;
    for (size_t k = from; k < from + count && usable; k++) {
      if (centers[letters_[k]])
        path.push_back(*centers[letters_[k]]);
      else
        usable = false;
    }
    if (!usable) continue;
    auto ideal = resample(path, length);
    float sum = 0;
    for (int k = 0; k < N && usable; k++) {
      sum += distance(trace[k], ideal[k]);
      // Distances only add up: give up once this word can no longer beat the worst.
      usable = static_cast<double>(sum / N / keyWidth) + penalty < worst;
    }
    if (!usable) continue;
    double score = static_cast<double>(sum / N / keyWidth) + penalty;
    auto at = std::upper_bound(best.begin(), best.end(), score,
                               [](double s, const auto& e) { return s < e.first; });
    best.insert(at, {score, static_cast<int>(i)});
    if (best.size() > limit) best.resize(limit);
  }
  std::vector<int> out;
  for (const auto& e : best) out.push_back(e.second);
  return out;
}

}  // namespace delta
