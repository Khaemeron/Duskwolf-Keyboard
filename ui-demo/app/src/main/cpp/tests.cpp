// SPDX-License-Identifier: GPL-3.0-only
#include <cstdio>
#include <cstdlib>
#include <sstream>

#include "arrange.h"
#include "correct.h"
#include "dictionary.h"
#include "memory.h"
#include "suggest.h"
#include "touch.h"

using namespace delta;

#define CHECK(x)                                             \
  do {                                                       \
    if (!(x)) {                                              \
      fprintf(stderr, "failed line %d: %s\n", __LINE__, #x); \
      exit(1);                                               \
    }                                                        \
  } while (0)

int main() {
  // Gaps split down the middle, both between keys and between rows; nothing falls through.
  float rects[] = {0, 0, 90, 100, 100, 0, 190, 100, 0, 120, 90, 220};
  HitMap map;
  map.set(rects, 3);
  CHECK(map.find(94, 50) == 0);
  CHECK(map.find(96, 50) == 1);
  CHECK(map.find(45, 109) == 0);
  CHECK(map.find(45, 111) == 2);
  CHECK(map.find(500, 50) == 1);

  Trackpad pad;
  pad.start(0, 0, 10, 20);
  CHECK(pad.move(9, 0) == 0);
  CHECK(pad.move(25, 0) == (2u << (8 * RIGHT)));
  CHECK(pad.move(5, -45) == ((1u << (8 * LEFT)) | (2u << (8 * UP))));

  Rows rows = {{"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
               {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
               {"z", "x", "c", "v", "b", "n", "m"}};
  for (bool wide : {false, true})
    for (bool address : {false, true}) {
      std::vector<float> widths;
      for (const Slot& s : split(rows, "shift", "123", wide, address))
        if (s.label == "space") widths.push_back(s.right - s.left);
      CHECK(widths.size() == 2 && std::abs(widths[0] - widths[1]) < 0.01f);
    }

  std::istringstream list(
      "word=the,f=220\n bigram=cat,f=1\nword=cat,f=150\nword=can't,f=140\n"
      "word=cant,f=10,not_a_word=true\n shortcut=can't,f=whitelist\n");
  std::string built = compile(list);
  auto d = Dictionary::open(reinterpret_cast<const uint8_t*>(built.data()), built.size());
  CHECK(d && d->size() == 4 && d->contains("cat") && !d->contains("cant"));
  auto found = suggest(*d, Keys{}, "cant", {}, {}, "");
  CHECK(!found.empty() && found[0].word == "can't");
  CHECK(best("teh", false, {{"the", 0.6f, true}}, false) == std::string("the"));
  CHECK(learned(learn(learn(learn("", "wolfy"), "wolfy"), "wolfy")).size() == 1);
  CHECK(clipTexts(addClip("", "hi \xf0\x9f\x90\xba", 5), 6).at(0) == "hi \xf0\x9f\x90\xba");
  return 0;
}
