// SPDX-License-Identifier: Apache-2.0
package hu.keyboard.proof;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/** Owns the native engine on a single background worker; never reads an InputConnection. */
final class CorrectionManager implements AutoCloseable {
  private final Context context;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final AtomicLong latest = new AtomicLong();
  private RustDictionary engine;
  private String loadedLanguage = "", loadedLayout = "";
  private volatile boolean closed;
  private java.util.function.BiConsumer<String, float[]> nextListener = (word, chances) -> {};

  CorrectionManager(Context context) {
    this.context = context.getApplicationContext();
  }

  /** Told on the main thread which letters are likely to follow the word being typed. */
  void setNextLetterListener(java.util.function.BiConsumer<String, float[]> value) {
    nextListener = value;
  }

  synchronized void request(
      String language,
      String layoutName,
      int[][] layout,
      String word,
      String previous,
      int[] x,
      int[] y,
      Consumer<CompositionSession.Result> callback) {
    long token = latest.incrementAndGet();
    if (closed) return;
    worker.execute(
        () -> {
          if (closed || token != latest.get()) return;
          CompositionSession.Result result = new CompositionSession.Result(false, List.of());
          try {
            if (engine == null || !loadedLanguage.equals(language)) {
              if (engine != null) {
                engine.close();
                engine = null;
              }
              engine = new RustDictionary(dictionary(context, language));
              loadedLanguage = language;
              loadedLayout = "";
            }
            String geometry = language + layoutName;
            if (!loadedLayout.equals(geometry)) {
              engine.setLayout(layout[0], layout[1]);
              loadedLayout = geometry;
            }
            // First, so the touch areas are ready before the next finger lands.
            if (!word.isEmpty()) {
              float[] chances = engine.nextLetters(word.toLowerCase(Locale.ROOT));
              main.post(() -> {
                if (!closed) nextListener.accept(word, chances);
              });
            }
            var candidates =
                engine.suggest(
                    word.toLowerCase(Locale.ROOT), x, y, previous.toLowerCase(Locale.ROOT));
            List<CompositionSession.Candidate> converted = new ArrayList<>();
            for (var c : candidates) {
              String text = lowerVariant(engine, c.text(), language);
              converted.add(
                  new CompositionSession.Candidate(text, c.confidence(), engine.contains(text)));
            }
            result =
                new CompositionSession.Result(
                    engine.contains(word.toLowerCase(Locale.ROOT)), List.copyOf(converted));
          } catch (Exception | LinkageError failure) {
            android.util.Log.w(
                "KeyboardCorrection", "Engine unavailable: " + failure.getClass().getSimpleName());
            // Fail open to literal typing. Never log editor text or rewrite it after failure.
            if (engine != null) {
              engine.close();
              engine = null;
            }
          }
          final var response = result;
          main.post(
              () -> {
                if (!closed && token == latest.get()) callback.accept(response);
              });
        });
  }

  /**
   * The dictionary often holds a sentence-start "Köszönöm" next to "köszönöm", and the capitalised
   * one can rank first. Offer the lowercase form when it is a word too; the session capitalises it
   * again where the typed word is capitalised. Names that exist only capitalised stay as they are.
   */
  static String lowerVariant(RustDictionary engine, String text, String language) {
    int first = text.isEmpty() ? 0 : text.codePointAt(0);
    if (text.codePointCount(0, text.length()) < 3 || !Character.isUpperCase(first)) return text;
    String rest = text.substring(Character.charCount(first));
    if (!rest.equals(rest.toLowerCase(Locale.ROOT))) return text;   // iPhone, McDonald
    if (rest.startsWith("'") || rest.startsWith("\u2019")) return text;   // I'm, I'll
    String lower = new String(Character.toChars(first)).toLowerCase(Locale.forLanguageTag(language)) + rest;
    return engine.contains(lower) ? lower : text;
  }

  /**
   * Copies the dictionary out of the APK once per installed build, so it can be memory-mapped.
   * The APK signature covers its contents.
   */
  static synchronized File dictionary(Context context, String language) throws Exception {
    if (Languages.get(language) == null)
      throw new IllegalArgumentException("Unsupported dictionary");
    long installed = context.getPackageManager()
        .getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
    File folder = new File(context.getFilesDir(), "dictionaries");
    if (!folder.isDirectory() && !folder.mkdirs())
      throw new IOException("Cannot create dictionary directory");
    File destination = new File(folder, language + "-" + installed + ".fdict");
    if (destination.isFile()) return destination;
    File[] old = folder.listFiles((dir, name) -> name.startsWith(language + "-"));
    if (old != null) for (File file : old) file.delete();
    File temporary = File.createTempFile("new-", ".tmp", folder);
    try {
      try (var in = context.getAssets().open("fdict/" + language + ".fdict")) {
        Files.copy(in, temporary.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
      Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE);
      return destination;
    } finally {
      temporary.delete();
    }
  }

  @Override
  public synchronized void close() {
    if (closed) return;
    closed = true;
    latest.incrementAndGet();
    worker.execute(
        () -> {
          if (engine != null) {
            engine.close();
            engine = null;
          }
        });
    worker.shutdown();
  }
}
