// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;

/** One utterance through Android's on-device recognizer only, so audio stays on the phone. */
final class Dictation {
  interface Listener {
    default void ready() {}

    void status(String value);

    void partial(String text);

    void done(String text);

    void failed(int error);
  }

  private final Context context;
  private final Listener listener;
  private SpeechRecognizer recognizer;
  private boolean active;

  Dictation(Context context, Listener listener) {
    this.context = context;
    this.listener = listener;
  }

  boolean active() {
    return active;
  }

  static boolean available(Context context) {
    return SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
  }

  /**
   * @param tag a BCP 47 locale such as en-US
   * @return false when the phone has no on-device recognizer; there is no online fallback
   */
  boolean start(String tag) {
    cancel();
    if (!available(context)) return false;
    recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
    recognizer.setRecognitionListener(new Callbacks(recognizer));
    Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag);
    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, tag);
    intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
    intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
    intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
    intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.getPackageName());
    intent.putExtra(
        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L);
    intent.putExtra(
        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L);
    active = true;
    listener.status(context.getString(R.string.connecting));
    recognizer.startListening(intent);
    return true;
  }

  /** Stops recording; the final text still arrives through {@link Listener#done}. */
  void stop() {
    if (recognizer != null && active) {
      recognizer.stopListening();
      listener.status(context.getString(R.string.processing));
    }
  }

  void cancel() {
    active = false;
    if (recognizer != null) {
      recognizer.destroy();
      recognizer = null;
    }
  }

  private static String first(Bundle results) {
    ArrayList<String> values =
        results == null ? null : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
    return values == null || values.isEmpty() || values.get(0) == null ? "" : values.get(0);
  }

  private final class Callbacks implements RecognitionListener {
    private final SpeechRecognizer owner;
    private boolean readyNotified;

    Callbacks(SpeechRecognizer owner) {
      this.owner = owner;
    }

    private boolean current() {
      return owner == recognizer && active;
    }

    @Override
    public void onReadyForSpeech(Bundle params) {
      android.util.Log.i("KeyboardDictation", "Ready for speech; current=" + current());
      if (!current()) return;
      if (!readyNotified) {
        readyNotified = true;
        listener.ready();
      }
      listener.status(context.getString(R.string.listening));
    }

    @Override
    public void onBeginningOfSpeech() {}

    @Override
    public void onRmsChanged(float rms) {}

    @Override
    public void onBufferReceived(byte[] buffer) {}

    @Override
    public void onEndOfSpeech() {
      if (current()) listener.status(context.getString(R.string.processing));
    }

    @Override
    public void onError(int error) {
      android.util.Log.w("KeyboardDictation", "Recognition error=" + error + "; current=" + current());
      if (!current()) return;
      cancel();
      listener.failed(error);
    }

    @Override
    public void onResults(Bundle results) {
      android.util.Log.i("KeyboardDictation", "Final result received; current=" + current());
      if (!current()) return;
      String text = first(results);
      cancel();
      listener.done(text);
    }

    @Override
    public void onPartialResults(Bundle results) {
      android.util.Log.i("KeyboardDictation", "Partial result received; current=" + current());
      if (current()) listener.partial(first(results));
    }

    @Override
    public void onEvent(int type, Bundle params) {}
  }
}
