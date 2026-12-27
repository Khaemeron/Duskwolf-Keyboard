// SPDX-License-Identifier: GPL-3.0-only
// The glue between Java and the C++ engine. A failure gives an empty answer, never a crash.
#include <fcntl.h>
#include <jni.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#include "arrange.h"
#include "correct.h"
#include "dictionary.h"
#include "memory.h"
#include "suggest.h"
#include "swipe.h"
#include "text.h"
#include "touch.h"

using namespace delta;

#define JNI(type, name) extern "C" JNIEXPORT type JNICALL Java_hu_keyboard_proof_##name

namespace {

// Java strings are UTF-16; JNI's own "UTF" calls would mangle emoji.
std::string text(JNIEnv* env, jstring value) {
  if (!value) return {};
  jsize length = env->GetStringLength(value);
  std::u16string out(length, u'\0');
  env->GetStringRegion(value, 0, length, reinterpret_cast<jchar*>(out.data()));
  return utf8(std::u16string_view(out));
}

jstring string(JNIEnv* env, const std::string& value) {
  std::u16string wide = utf16(value);
  return env->NewString(reinterpret_cast<const jchar*>(wide.data()), wide.size());
}

jobjectArray strings(JNIEnv* env, const std::vector<std::string>& values) {
  jobjectArray array =
      env->NewObjectArray(values.size(), env->FindClass("java/lang/String"), nullptr);
  if (!array) return nullptr;
  for (size_t i = 0; i < values.size(); i++) {
    jstring item = string(env, values[i]);
    env->SetObjectArrayElement(array, i, item);
    env->DeleteLocalRef(item);
  }
  return array;
}

std::vector<int> ints(JNIEnv* env, jintArray array) {
  std::vector<int> out(env->GetArrayLength(array));
  env->GetIntArrayRegion(array, 0, out.size(), out.data());
  return out;
}

std::vector<float> floats(JNIEnv* env, jfloatArray array) {
  std::vector<float> out(env->GetArrayLength(array));
  env->GetFloatArrayRegion(array, 0, out.size(), out.data());
  return out;
}

jintArray answer(JNIEnv* env, const std::vector<int>& found) {
  jintArray array = env->NewIntArray(found.size());
  if (array) env->SetIntArrayRegion(array, 0, found.size(), found.data());
  return array;
}

struct Open {
  void* map;
  size_t size;
  Dictionary dictionary;
  Keys keys;
};

}  // namespace

// ---- NativeDictionary

JNI(jlong, NativeDictionary_openNative)(JNIEnv* env, jclass, jstring path) {
  int file = open(text(env, path).c_str(), O_RDONLY | O_CLOEXEC);
  if (file < 0) return 0;
  struct stat info{};
  void* map = MAP_FAILED;
  // The app writes each dictionary once, under a new name, and never changes it.
  if (fstat(file, &info) == 0 && info.st_size > 0)
    map = mmap(nullptr, info.st_size, PROT_READ, MAP_PRIVATE, file, 0);
  close(file);
  if (map == MAP_FAILED) return 0;
  auto dictionary = Dictionary::open(static_cast<const uint8_t*>(map), info.st_size);
  if (!dictionary) {
    munmap(map, info.st_size);
    return 0;
  }
  return reinterpret_cast<jlong>(
      new Open{map, static_cast<size_t>(info.st_size), *dictionary, {}});
}

JNI(void, NativeDictionary_closeNative)(JNIEnv*, jclass, jlong handle) {
  auto* open = reinterpret_cast<Open*>(handle);
  if (!open) return;
  munmap(open->map, open->size);
  delete open;
}

JNI(void, NativeDictionary_layoutNative)
(JNIEnv* env, jclass, jlong handle, jintArray codes, jintArray rects) {
  auto* open = reinterpret_cast<Open*>(handle);
  if (open) open->keys = Keys::of(ints(env, codes), ints(env, rects));
}

JNI(jboolean, NativeDictionary_containsNative)(JNIEnv* env, jclass, jlong handle, jstring word) {
  auto* open = reinterpret_cast<Open*>(handle);
  return open && open->dictionary.contains(text(env, word));
}

// Returns the words, and fills `confidence` and `score` in the same order.
JNI(jobjectArray, NativeDictionary_suggestNative)
(JNIEnv* env, jclass, jlong handle, jstring word, jintArray x, jintArray y, jstring previous,
 jfloatArray confidence, jintArray score) {
  auto* open = reinterpret_cast<Open*>(handle);
  if (!open) return nullptr;
  auto found = suggest(open->dictionary, open->keys, text(env, word), ints(env, x), ints(env, y),
                       text(env, previous));
  std::vector<std::string> words;
  std::vector<float> values;
  std::vector<int> scores;
  for (const Suggestion& s : found) {
    words.push_back(s.word);
    values.push_back(s.confidence);
    scores.push_back(s.score);
  }
  env->SetFloatArrayRegion(confidence, 0, values.size(), values.data());
  env->SetIntArrayRegion(score, 0, scores.size(), scores.data());
  if (env->ExceptionCheck()) return nullptr;
  return strings(env, words);
}

// ---- NativeCore

JNI(jstring, NativeCore_arrange)
(JNIEnv* env, jclass, jstring joined, jstring side, jstring mode, jboolean halves,
 jboolean wide, jboolean address) {
  // Rows are separated by U+001E and labels by U+001F.
  Rows rows(1);
  std::string label;
  for (char c : text(env, joined)) {
    if (c == '\x1e' || c == '\x1f') {
      if (!label.empty()) rows.back().push_back(label);
      label.clear();
      if (c == '\x1e') rows.emplace_back();
    } else {
      label += c;
    }
  }
  if (!label.empty()) rows.back().push_back(label);
  if (rows.size() < 3) return nullptr;
  auto slots = halves ? split(rows, text(env, side), text(env, mode), wide, address)
                      : landscape(rows, text(env, side), text(env, mode), address);
  std::string out;
  for (const Slot& s : slots) {
    out += s.label;
    for (float v : {s.left, s.top, s.right, s.bottom}) out += '\x1f' + std::to_string(v);
    out += '\x1e';
  }
  return string(env, out);
}

JNI(jstring, NativeCore_learn)(JNIEnv* env, jclass, jstring stored, jstring word) {
  return string(env, learn(text(env, stored), text(env, word)));
}

JNI(jobjectArray, NativeCore_learned)(JNIEnv* env, jclass, jstring stored) {
  return strings(env, learned(text(env, stored)));
}

JNI(jstring, NativeCore_addClip)
(JNIEnv* env, jclass, jstring stored, jstring value, jlong now) {
  return string(env, addClip(text(env, stored), text(env, value), now));
}

JNI(jstring, NativeCore_pruneClips)(JNIEnv* env, jclass, jstring stored, jlong now) {
  return string(env, pruneClips(text(env, stored), now));
}

JNI(jobjectArray, NativeCore_clipTexts)(JNIEnv* env, jclass, jstring stored, jlong now) {
  return strings(env, clipTexts(text(env, stored), now));
}

JNI(jstring, NativeCore_best)
(JNIEnv* env, jclass, jstring original, jboolean known, jobjectArray texts,
 jfloatArray confidence, jfloatArray flags, jboolean strong) {
  auto scores = floats(env, confidence), marks = floats(env, flags);
  std::vector<Candidate> candidates;
  jsize count = env->GetArrayLength(texts);
  for (jsize i = 0; i < count && i < static_cast<jsize>(scores.size()) &&
                    i < static_cast<jsize>(marks.size());
       i++) {
    auto item = static_cast<jstring>(env->GetObjectArrayElement(texts, i));
    candidates.push_back({text(env, item), scores[i], marks[i] > 0.5f});
    env->DeleteLocalRef(item);
  }
  auto found = best(text(env, original), known, candidates, strong);
  return found ? string(env, *found) : nullptr;
}

// Kind: 0 accents only, 1 apostrophe only, 2 one edit, 3 two misses.
JNI(jboolean, NativeCore_compare)(JNIEnv* env, jclass, jint kind, jstring a, jstring b) {
  std::string x = text(env, a), y = text(env, b);
  return kind == 0   ? accentsOnly(x, y)
         : kind == 1 ? apostropheOnly(x, y)
         : kind == 2 ? oneEdit(x, y)
                     : twoMisses(x, y);
}

JNI(jstring, NativeCore_matchCase)(JNIEnv* env, jclass, jstring original, jstring value) {
  return string(env, matchCase(text(env, original), text(env, value)));
}

JNI(jstring, NativeCore_lastWord)(JNIEnv* env, jclass, jstring value) {
  return string(env, lastWord(text(env, value)));
}

// ---- NativeSwipe (a lexicon lives as long as the process)

JNI(jlong, NativeSwipe_create)
(JNIEnv* env, jclass, jstring joined, jintArray letters, jintArray counts, jintArray accented,
 jintArray plain) {
  std::vector<std::string> words(1);
  for (char c : text(env, joined)) {
    if (c == '\n')
      words.emplace_back();
    else
      words.back() += c;
  }
  auto all = ints(env, letters), sizes = ints(env, counts);
  if (sizes.size() != words.size()) return 0;
  std::vector<std::vector<int>> wordLetters;
  size_t at = 0;
  for (int size : sizes) {
    if (size < 0 || at + size > all.size()) return 0;
    wordLetters.emplace_back(all.begin() + at, all.begin() + at + size);
    at += size;
  }
  auto from = ints(env, accented), to = ints(env, plain);
  std::unordered_map<int, int> bases;
  for (size_t i = 0; i < from.size() && i < to.size(); i++) bases[from[i]] = to[i];
  return reinterpret_cast<jlong>(new Lexicon(std::move(words), wordLetters, bases));
}

JNI(jintArray, NativeSwipe_complete)
(JNIEnv* env, jclass, jlong handle, jstring prefix, jint limit) {
  auto* lexicon = reinterpret_cast<Lexicon*>(handle);
  if (!lexicon) return answer(env, {});
  return answer(env, lexicon->complete(text(env, prefix), limit > 0 ? limit : 0));
}

JNI(jintArray, NativeSwipe_decode)
(JNIEnv* env, jclass, jlong handle, jfloatArray trace, jintArray codes, jfloatArray centers,
 jfloat keyWidth, jint limit) {
  auto* lexicon = reinterpret_cast<Lexicon*>(handle);
  if (!lexicon) return answer(env, {});
  auto flat = floats(env, trace), middles = floats(env, centers);
  std::vector<Point> points;
  for (size_t i = 0; i + 1 < flat.size(); i += 2) points.push_back({flat[i], flat[i + 1]});
  auto letters = ints(env, codes);
  std::unordered_map<int, Point> keys;
  for (size_t i = 0; i < letters.size() && i * 2 + 1 < middles.size(); i++)
    keys[letters[i]] = {middles[i * 2], middles[i * 2 + 1]};
  return answer(env, lexicon->decode(points, keys, keyWidth, limit > 0 ? limit : 0));
}

// ---- NativeTouch: the hot paths, primitives only so that nothing is created per touch.

namespace {
struct Touchpad {
  HitMap keys;
  Trackpad trackpad;
};
}  // namespace

JNI(jlong, NativeTouch_create)(JNIEnv*, jclass) { return reinterpret_cast<jlong>(new Touchpad); }

JNI(void, NativeTouch_destroy)(JNIEnv*, jclass, jlong handle) {
  delete reinterpret_cast<Touchpad*>(handle);
}

JNI(void, NativeTouch_setKeys)(JNIEnv* env, jclass, jlong handle, jfloatArray rects, jint count) {
  float copy[HitMap::CAPACITY * 4];
  int n = count < 0 ? 0 : count > HitMap::CAPACITY ? HitMap::CAPACITY : count;
  env->GetFloatArrayRegion(rects, 0, n * 4, copy);
  if (!env->ExceptionCheck()) reinterpret_cast<Touchpad*>(handle)->keys.set(copy, n);
}

JNI(jint, NativeTouch_find)(JNIEnv*, jclass, jlong handle, jfloat x, jfloat y) {
  return reinterpret_cast<Touchpad*>(handle)->keys.find(x, y);
}

JNI(void, NativeTouch_start)
(JNIEnv*, jclass, jlong handle, jfloat x, jfloat y, jfloat stepX, jfloat stepY) {
  reinterpret_cast<Touchpad*>(handle)->trackpad.start(x, y, stepX, stepY);
}

JNI(jint, NativeTouch_move)(JNIEnv*, jclass, jlong handle, jfloat x, jfloat y) {
  return static_cast<jint>(reinterpret_cast<Touchpad*>(handle)->trackpad.move(x, y));
}
