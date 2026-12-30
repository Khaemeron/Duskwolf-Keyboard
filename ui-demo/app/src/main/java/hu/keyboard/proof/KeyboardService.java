// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.List;
import java.util.regex.*;

/** Real IME. External editor text is never retained in the preview buffer or preferences. */
public final class KeyboardService extends InputMethodService implements KeyboardProofView.Output {
  private LinearLayout root;
  private KeyboardProofView keyboard;
  private KeyboardSettings settings;
  private CorrectionManager correction;
  private CompositionSession composition;
  private boolean sensitive, searching;
  private String query = "";
  private TextView queryLabel;
  private LinearLayout emojiResults;
  private int emojiResultOffset;
  private HorizontalScrollView resultScroll;
  private CompositionSession.Suggestions shown = CompositionSession.Suggestions.NONE;
  private ClipboardManager clipboard;
  private final ClipboardOffer clipboardOffer = new ClipboardOffer();
  private boolean inputViewActive;
  private long lastSpace;
  // The last swiped word: the next letter adds a space after it, Backspace removes it whole.
  private String swiped;
  // Words wiped by Backspace, newest first, kept only while this field is open.
  private final java.util.ArrayDeque<String> wiped = new java.util.ArrayDeque<>();
  private static final long DOUBLE_SPACE_MS = 700;
  private final ClipboardManager.OnPrimaryClipChangedListener clipListener = this::clipCopied;
  private Dictation dictation;
  // Decided when dictation starts: the space and capital the recognized text needs here.
  private String dictationSpace = "", dictationPartial = "";
  private boolean dictationCaps;
  private final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener =
      (p, k) -> {
        if (!"emoji_recent".equals(k) && !"emoji_category".equals(k) && root != null)
          root.post(
              () -> {
                if (!settings.enabled("dictation", true)) endDictation();
                if (k == null || "clipboard_suggest".equals(k)) clipChanged();
                applyWindowTheme();
                if (composition != null) {
                  composition.finish();
                  composition.reset(correctionAllowed(getCurrentInputEditorInfo()));
                }
                if (!searching) showLetters(false);
              });
      };

  @Override
  public void onCreate() {
    super.onCreate();
    settings = new KeyboardSettings(this);
    correction = new CorrectionManager(this);
    composition =
        new CompositionSession(
            new CompositionSession.Editor() {
              public boolean compose(String value) {
                InputConnection ic = getCurrentInputConnection();
                flashHandler.removeCallbacksAndMessages(null);
                boolean typed = value.length() > composed.length() && value.startsWith(composed);
                composed = value;
                if (ic == null) return false;
                if (!typed || !settings.enabled("letter_flash", true))
                  return ic.setComposingText(value, 1);
                flash(value, FLASH_MS, 0x30);
                flash(value, 2 * FLASH_MS, 0);
                return ic.setComposingText(lit(value, 0x70), 1);
              }

              public void commit(String value) {
                InputConnection ic = getCurrentInputConnection();
                endFlash();
                if (ic != null) ic.commitText(value, 1);
              }

              public void finish() {
                InputConnection ic = getCurrentInputConnection();
                endFlash();
                if (ic != null) ic.finishComposingText();
              }

              public String before(int length) {
                InputConnection ic = getCurrentInputConnection();
                CharSequence value = ic == null ? null : ic.getTextBeforeCursor(length, 0);
                return value == null ? "" : value.toString();
              }

              public int cursor() {
                InputConnection ic = getCurrentInputConnection();
                if (ic == null) return -1;
                SurroundingText text = ic.getSurroundingText(0, 0, 0);
                return text == null || text.getOffset() < 0
                    ? -1
                    : text.getOffset() + text.getSelectionEnd();
              }

              public String after(int length) {
                InputConnection ic = getCurrentInputConnection();
                CharSequence value = ic == null ? null : ic.getTextAfterCursor(length, 0);
                return value == null ? "" : value.toString();
              }

              public boolean recompose(int length) {
                InputConnection ic = getCurrentInputConnection();
                int end = cursor();
                return ic != null && end >= length && ic.setComposingRegion(end - length, end);
              }

              public boolean deleteBefore(int length) {
                InputConnection ic = getCurrentInputConnection();
                return ic != null && ic.deleteSurroundingText(length, 0);
              }
            },
            (word, previous, x, y, callback) -> {
              if (keyboard == null) return;
              correction.request(
                  settings.language(),
                  settings.layout(),
                  keyboard.correctionLayout(),
                  word,
                  previous,
                  x,
                  y,
                  callback);
            });
    correction.setNextLetterListener(
        (word, chances) -> {
          if (keyboard != null) keyboard.setNextLetters(word, chances);
        });
    composition.setLearner(
        word -> {
          if (!settings.enabled("learn_words", true)) return;
          if (privateEditor(getCurrentInputEditorInfo())) return;
          String key = learnedKey(), before = settings.text(key, "");
          String after = LearnedWords.add(before, word);
          if (!after.equals(before)) {
            settings.prefs.edit().putString(key, after).apply();
            composition.setPersonal(personalWords());
          }
        });
    composition.setCompleter(
        prefix -> {
          if (prefix.length() < 2 || !settings.enabled("autocomplete", true)) return java.util.List.of();
          java.util.List<String> found = new java.util.ArrayList<>();
          java.util.List<String> own = new java.util.ArrayList<>(myWords());
          own.addAll(learnedWords());
          for (String word : own)
            if (word.length() > prefix.length()
                && word.regionMatches(true, 0, prefix, 0, prefix.length())) found.add(word);
          SwipeDecoder words = SwipeDecoder.get(this, settings.language());
          if (words != null) found.addAll(words.complete(prefix, 2));
          return found;
        });
    composition.setListener(
        value -> {
          shown = value;
          refreshStrip();
        });
    clipboard = getSystemService(ClipboardManager.class);
    if (clipboard != null) clipboard.addPrimaryClipChangedListener(clipListener);
    dictation =
        new Dictation(
            this,
            new Dictation.Listener() {
              public void ready() {
                if (keyboard != null && settings.enabled("haptic", true))
                  keyboard.readyTap();
              }

              public void status(String value) {
                showDictation(value);
              }

              public void partial(String text) {
                dictationPartial = text;
                InputConnection ic = getCurrentInputConnection();
                if (ic != null) ic.setComposingText(dictated(text), 1);
              }

              public void done(String text) {
                commitDictation(text.isBlank() ? dictationPartial : text);
              }

              public void failed(int error) {
                commitDictation(dictationPartial);
                dictationError(error);
              }
            });
    settings.prefs.registerOnSharedPreferenceChangeListener(listener);
  }

  @Override
  public void onDestroy() {
    inputViewActive = false;
    if (dictation != null) dictation.cancel();
    clipboardOffer.clear();
    if (clipboard != null) clipboard.removePrimaryClipChangedListener(clipListener);
    settings.prefs.unregisterOnSharedPreferenceChangeListener(listener);
    if (correction != null) correction.close();
    super.onDestroy();
  }

  @Override
  public boolean onEvaluateInputViewShown() {
    super.onEvaluateInputViewShown();
    return true;
  }

  @Override
  public boolean onShowInputRequested(int flags, boolean configChange) {
    super.onShowInputRequested(flags, configChange);
    return true;
  }

  @Override
  public boolean onEvaluateFullscreenMode() {
    return false;
  }

  @Override
  public View onCreateInputView() {
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Color.TRANSPARENT);
    root.setOnApplyWindowInsetsListener((v, insets) -> {
      readInsets(insets);
      return insets;
    });
    root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      public void onViewAttachedToWindow(View v) {
        v.requestApplyInsets();
      }

      public void onViewDetachedFromWindow(View v) {}
    });
    // Rotation can move the window without new insets reaching this view, so look after layout.
    root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
        v.post(() -> readInsets(v.getRootWindowInsets())));
    applyWindowTheme();
    showLetters(true);
    return root;
  }

  // Password, passkey and one-time-code chips drawn by the autofill service. Their contents are
  // never visible to the keyboard.
  private LinearLayout autofillChips;
  private View autofillRow;
  private int autofillRound;

  @Override
  public android.view.inputmethod.InlineSuggestionsRequest onCreateInlineSuggestionsRequest(
      android.os.Bundle hints) {
    android.widget.inline.InlinePresentationSpec spec =
        new android.widget.inline.InlinePresentationSpec.Builder(
            new android.util.Size(dp(48), dp(40)), new android.util.Size(dp(280), dp(40))).build();
    return new android.view.inputmethod.InlineSuggestionsRequest.Builder(java.util.List.of(spec))
        .setMaxSuggestionCount(4)
        .build();
  }

  @Override
  public boolean onInlineSuggestionsResponse(
      android.view.inputmethod.InlineSuggestionsResponse response) {
    clearAutofill();
    java.util.List<android.view.inputmethod.InlineSuggestion> found =
        response.getInlineSuggestions();
    if (found.isEmpty() || root == null) return true;
    int round = autofillRound;
    autofillChips = new LinearLayout(this);
    autofillChips.setPadding(dp(8), dp(4), dp(8), dp(4));
    android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(this);
    scroller.setHorizontalScrollBarEnabled(false);
    scroller.setBackgroundColor(settings.boardColor() | 0xff000000);
    scroller.addView(autofillChips);
    scroller.setPadding(insetLeft, 0, insetRight, 0);
    autofillRow = scroller;
    LinearLayout chips = autofillChips;
    android.view.View[] ready = new android.view.View[found.size()];
    for (int i = 0; i < found.size(); i++) {
      int at = i;
      found.get(i).inflate(this,
          new android.util.Size(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)),
          getMainExecutor(), view -> {
            if (view == null || round != autofillRound) return;
            ready[at] = view;
            chips.removeAllViews();
            for (android.view.View chip : ready)
              if (chip != null) chips.addView(chip);
            showAutofill();
          });
    }
    return true;
  }

  private void showAutofill() {
    if (autofillRow == null || keyboard == null || keyboard.getParent() != root
        || autofillRow.getParent() == root) return;
    root.addView(autofillRow, 0, new LinearLayout.LayoutParams(-1, dp(48)));
  }

  private void clearAutofill() {
    autofillRound++;
    if (autofillRow != null && root != null) root.removeView(autofillRow);
    autofillRow = null;
    autofillChips = null;
  }

  @Override
  public void onFinishInput() {
    clearAutofill();
    super.onFinishInput();
  }

  @Override
  public void onStartInput(EditorInfo info, boolean restarting) {
    super.onStartInput(info, restarting);
    endDictation();
    query = "";
    swiped = null;
    forgetWiped();
    endFlash();
    searching = false;
    sensitive = isSensitive(info);
    clipboardOffer.clear();
    composition.forgetRejected();
    composition.reset(correctionAllowed(info));
  }

  @Override
  public void onStartInputView(EditorInfo info, boolean restarting) {
    super.onStartInputView(info, restarting);
    // Load the dictionary and word list now, so the first word is as quick as the rest.
    if (keyboard != null) {
      correction.request(settings.language(), settings.layout(), keyboard.correctionLayout(), "", "",
          new int[0], new int[0], result -> {});
      SwipeDecoder.get(this, settings.language());
    }
    inputViewActive = true;
    if (!restarting && (info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_NULL)
      setNavigating(false);
    applyWindowTheme();
    hideSystemImeBar();
    if (root != null) showLetters(true);
    clipChanged();
  }

  /**
   * Asks for the panel's fastest refresh rate while the keyboard is up, except under Battery Saver,
   * and gives the request back when it closes. The system may refuse.
   */
  private void requestHighRefresh(boolean shown) {
    if (getWindow() == null || getWindow().getWindow() == null) return;
    Window window = getWindow().getWindow();
    android.hardware.display.DisplayManager displays =
        getSystemService(android.hardware.display.DisplayManager.class);
    android.view.Display display =
        displays == null ? null : displays.getDisplay(android.view.Display.DEFAULT_DISPLAY);
    if (display == null) return;
    android.view.Display.Mode now = display.getMode(), best = now;
    for (android.view.Display.Mode mode : display.getSupportedModes())
      if (mode.getPhysicalWidth() == now.getPhysicalWidth()
          && mode.getPhysicalHeight() == now.getPhysicalHeight()
          && mode.getRefreshRate() > best.getRefreshRate()) best = mode;
    android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
    boolean wanted = shown && (power == null || !power.isPowerSaveMode());
    WindowManager.LayoutParams attrs = window.getAttributes();
    attrs.preferredDisplayModeId = wanted ? best.getModeId() : 0;
    attrs.preferredRefreshRate = wanted ? best.getRefreshRate() : 0;
    window.setAttributes(attrs);
    if (android.os.Build.VERSION.SDK_INT >= 35 && root != null)
      root.setRequestedFrameRate(wanted ? View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
          : View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT);
    if (android.os.Build.VERSION.SDK_INT >= 35 && keyboard != null)
      keyboard.setRequestedFrameRate(wanted ? View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
          : View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT);
  }

  @Override
  public void onWindowShown() {
    super.onWindowShown();
    hideSystemImeBar();
    requestHighRefresh(true);
  }

  @Override
  public void onWindowHidden() {
    requestHighRefresh(false);
    super.onWindowHidden();
  }

  /**
   * Android 16 draws its own back and keyboard-switch buttons over the bottom of the keyboard,
   * exactly where the emoji and microphone keys sit (iOS has no such buttons). Tapping the lower
   * half of the microphone switched keyboards. The IME may hide that bar (captionBar insets);
   * holding the emoji key then lists the other keyboards, and the back gesture still closes it.
   */
  private void hideSystemImeBar() {
    if (android.os.Build.VERSION.SDK_INT < 36) return;
    Window window = getWindow() == null ? null : getWindow().getWindow();
    WindowInsetsController controller = window == null ? null : window.getInsetsController();
    if (controller != null) controller.hide(WindowInsets.Type.captionBar());
  }

  @Override
  public void keyboardPicker() {
    endDictation();
    InputMethodManager manager = getSystemService(InputMethodManager.class);
    if (manager != null) manager.showInputMethodPicker();
  }

  @Override
  public void holdMenu() {
    endDictation();
    if (root == null || searching || sensitive) {
      keyboardPicker();
      return;
    }
    composition.finish();
    showPanel(false);
  }

  /** The hold menu (two choices) or the tools grid, in place of the keys. */
  private void showPanel(boolean tools) {
    ToolsPanel panel = new ToolsPanel(this, settings, tools ? 3 : 2);
    if (!tools) {
      panel.add(getString(R.string.switch_input), this::keyboardPicker);
      panel.add(getString(R.string.tools), () -> showPanel(true));
    } else {
      panel.add(getString(R.string.clipboard), () -> showClipboard(pinned()));
      panel.add(mark(getString(R.string.number_row_app), appFlag("number_row", false)),
          () -> toggleForApp("number_row", false));
      panel.add(mark(getString(R.string.auto_caps_app), appFlag("auto_caps", true)),
          () -> toggleForApp("auto_caps", true));
      panel.add(getString(android.R.string.selectAll), () -> edit(android.R.id.selectAll));
      panel.add(getString(android.R.string.copy), () -> edit(android.R.id.copy));
      panel.add(getString(android.R.string.cut), () -> edit(android.R.id.cut));
      panel.add(getString(android.R.string.paste), () -> edit(android.R.id.paste));
      panel.add(getString(R.string.undo), () -> {
        if (wiped.isEmpty()) edit(android.R.id.undo);
        else undoDelete();
      });
      panel.add(getString(R.string.one_handed), () -> {
        String now = settings.text("one_handed", "off");
        settings.prefs.edit().putString("one_handed",
            now.equals("off") ? "right" : now.equals("right") ? "left" : "off").apply();
        showLetters(true);
      });
      panel.add(mark(getString(R.string.split_keyboard), settings.enabled("split", false)), () -> {
        settings.prefs.edit().putBoolean("split", !settings.enabled("split", false)).apply();
        showLetters(true);
      });
      panel.add("\u25c0", () -> cursor(-1));
      panel.add("\u25b6", () -> cursor(1));
      panel.add(getString(R.string.settings), () -> startActivity(
          new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
    }
    panel.add("ABC", () -> showLetters(true));
    present(panel);
  }

  private static String mark(String label, boolean on) {
    return (on ? "\u2713 " : "") + label;
  }

  private void edit(int action) {
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) ic.performContextMenuAction(action);
  }

  private boolean stripEnabled() {
    return settings.enabled("suggestions", true);
  }

  private boolean privateEditor(EditorInfo info) {
    return info == null || isSensitive(info)
        || (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
  }

  private boolean clipboardAllowed() {
    return inputViewActive && !searching && !privateEditor(getCurrentInputEditorInfo())
        && settings.enabled("clipboard_suggest", false);
  }

  private String readClipboardText() {
    if (clipboard == null) return null;
    try {
      ClipData clip = clipboard.getPrimaryClip();
      if (clip == null || clip.getItemCount() == 0) return null;
      ClipDescription description = clip.getDescription();
      if (description.getExtras() != null
          && description.getExtras().getBoolean(ClipDescription.EXTRA_IS_SENSITIVE)) return null;
      CharSequence value = clip.getItemAt(0).getText();
      return value == null ? null : value.toString();
    } catch (SecurityException denied) {
      return null;
    }
  }

  /** A new copy: remember it, unless it is marked sensitive or came from a private field. */
  private void clipCopied() {
    EditorInfo info = getCurrentInputEditorInfo();
    if (settings.enabled("clipboard_history", true)
        && !(inputViewActive && info != null && privateEditor(info))) {
      String text = readClipboardText();
      if (text != null)
        settings.prefs.edit().putString("clip_history",
            ClipHistory.add(settings.text("clip_history", ""), text, System.currentTimeMillis()))
            .apply();
    }
    clipChanged();
  }

  private void clipChanged() {
    String history = settings.text("clip_history", "");
    String kept = settings.enabled("clipboard_history", true)
        ? ClipHistory.prune(history, System.currentTimeMillis()) : "";
    if (!kept.equals(history)) settings.prefs.edit().putString("clip_history", kept).apply();
    scheduleClipClear();
    clipboardOffer.refresh(clipboardAllowed(), SystemClock.elapsedRealtime(), this::readClipboardText);
    refreshStrip();
  }

  private void refreshStrip() {
    if (keyboard == null) return;
    String preview = clipboardOffer.preview(clipboardAllowed(), SystemClock.elapsedRealtime());
    EditorInfo field = getCurrentInputEditorInfo();
    boolean privateField = !inputViewActive || searching || field == null || isSensitive(field);
    keyboard.showSuggestions(privateField ? CompositionSession.Suggestions.NONE : shown, preview);
    applyHeight();
  }

  private final android.os.Handler stripHandler =
      new android.os.Handler(android.os.Looper.getMainLooper());

  /** Resizes the window when the strip room appears or goes away. */
  private void applyHeight() {
    if (keyboard == null || keyboard.getParent() != root) return;
    int base = boardHeight();
    android.view.ViewGroup.LayoutParams lp = keyboard.getLayoutParams();
    if (lp.height != base + extraHeight(base) + insetBottom) {
      lp.height = base + extraHeight(base) + insetBottom;
      keyboard.setLayoutParams(lp);
    }
  }

  /** The room above the keys is left out of the content and touch insets. */
  @Override
  public void onComputeInsets(Insets insets) {
    super.onComputeInsets(insets);
    if (keyboard == null || keyboard.getParent() != root || searching) return;
    // With autofill chips above the board the window top is theirs, so leave the insets alone.
    if (autofillRow != null && autofillRow.getParent() == root) return;
    int board = boardHeight(), above = keyboard.getLayoutParams().height - insetBottom - board;
    int hidden = above - Math.round(board * keyboard.insetRoom() / 906f);
    if (hidden <= 0) return;
    insets.contentTopInsets += hidden;
    insets.visibleTopInsets += hidden;
    insets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE;
  }

  private void updateShift() {
    if (keyboard == null || searching) return;
    keyboard.autoShift(capitalsAtCursor());
  }

  private static boolean email(EditorInfo info) {
    if (info == null || (info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT)
      return false;
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    return variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
  }

  private boolean capitalsAtCursor() {
    EditorInfo info = getCurrentInputEditorInfo();
    InputConnection ic = getCurrentInputConnection();
    return !sensitive
        && !email(info)
        && !searching
        && appFlag("auto_caps", true)
        && ic != null
        && info != null
        && ic.getCursorCapsMode(info.inputType) != 0;
  }

  @Override
  public void onFinishInputView(boolean finishing) {
    inputViewActive = false;
    setNavigating(false);
    clipboardOffer.clear();
    endDictation();
    if (composition != null) composition.finish();
    searching = false;
    query = "";
    if (keyboard != null) {
      keyboard.setFieldLayout(false, false);
      keyboard.startEditor(false, false, true, "", false);
      keyboard.showSuggestions(CompositionSession.Suggestions.NONE, null);
    }
    super.onFinishInputView(finishing);
  }

  /** Whether words are composed for the strip; autocorrection is a separate opt-in on top. */
  private boolean correctionAllowed(EditorInfo info) {
    composition.setAutocorrect(settings.enabled("autocorrect", true));
    composition.setStrong(settings.enabled("strong_correct", true));
    composition.setPersonal(personalWords());
    if (info == null
        || searching
        || settings.language().equals("ja")
        || isSensitive(info)
        || !(settings.enabled("autocorrect", true) || stripEnabled())) return false;
    if ((info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    // Address bars and fields that opt out get suggestions, but nothing is replaced for them.
    if (variation == InputType.TYPE_TEXT_VARIATION_URI
        || (info.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0)
      composition.setAutocorrect(false);
    return variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        && variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
  }

  @Override
  public void onUpdateSelection(
      int oldStart, int oldEnd, int newStart, int newEnd, int candidatesStart, int candidatesEnd) {
    super.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, candidatesStart, candidatesEnd);
    if (composition != null) composition.selectionChanged(newStart, newEnd, candidatesEnd);
    // A change that no arrow caused is a tap back into the text.
    if (navigating && SystemClock.uptimeMillis() - movedAt > 600) setNavigating(false);
    if (composition != null) updatePredictions(newStart == newEnd);
    updateShift();
    refreshStrip();
  }

  @Override
  public void key(String value, int x, int y) {
    endDictation();
    setNavigating(false);
    if (searching) {
      text(value);
      return;
    }
    if (swiped != null) {
      InputConnection ic = getCurrentInputConnection();
      if (ic != null && value.codePoints().allMatch(Character::isLetterOrDigit) && endsWithSwiped(ic)) {
        composition.finish();
        ic.commitText(" ", 1);
      }
      swiped = null;
    }
    if (!wiped.isEmpty()) forgetWiped();
    if (!value.codePoints().allMatch(Character::isLetterOrDigit) && !value.equals("'")) replaceShortcut(value);
    if (value.equals(" ") && doubleSpacePeriod()) return;
    composition.type(value, x, y);
  }

  private boolean endsWithSwiped(InputConnection ic) {
    CharSequence before = ic.getTextBeforeCursor(swiped.length(), 0);
    return before != null && swiped.contentEquals(before);
  }

  private java.util.List<String> myWords() {
    java.util.List<String> words = new java.util.ArrayList<>();
    for (String line : settings.text("my_words", "").split("\n"))
      if (!line.isBlank()) words.add(line.trim());
    return words;
  }

  private String learnedKey() {
    return "learned_" + settings.language();
  }

  private java.util.List<String> learnedWords() {
    return settings.enabled("learn_words", true)
        ? LearnedWords.known(settings.text(learnedKey(), "")) : java.util.List.of();
  }

  private java.util.Set<String> personalWords() {
    java.util.Set<String> words = new java.util.HashSet<>();
    for (String word : myWords()) words.add(word.toLowerCase(java.util.Locale.ROOT));
    for (String word : learnedWords()) words.add(word.toLowerCase(java.util.Locale.ROOT));
    return words;
  }

  private java.util.List<String> swipeOthers = java.util.List.of();
  private String predictedFor;

  /** Fills the empty strip: other readings of a swipe, else likely next words. */
  private void updatePredictions(boolean cursorOnly) {
    if (keyboard == null) return;
    InputConnection ic = getCurrentInputConnection();
    EditorInfo info = getCurrentInputEditorInfo();
    CharSequence before = null;
    if (cursorOnly && ic != null && !composition.composing() && stripEnabled()
        && settings.enabled("predictions", true) && correctionAllowed(info))
      before = ic.getTextBeforeCursor(64, 0);
    String text = before == null ? "" : before.toString();
    if (swiped != null && !text.isEmpty() && text.endsWith(swiped) && !swipeOthers.isEmpty()) {
      predictedFor = null;
      keyboard.setPredictions(swipeOthers);
      refreshStrip();
      return;
    }
    if (text.length() < 2 || text.charAt(text.length() - 1) != ' '
        || !Character.isLetter(text.charAt(text.length() - 2))) {
      predictedFor = null;
      keyboard.setPredictions(java.util.List.of());
      return;
    }
    if (text.equals(predictedFor)) return;
    predictedFor = text;
    keyboard.setPredictions(java.util.List.of());
    int end = text.length() - 1, start = end;
    while (start > 0 && (Character.isLetter(text.charAt(start - 1)) || text.charAt(start - 1) == '\''))
      start--;
    correction.request(settings.language(), settings.layout(), keyboard.correctionLayout(), "",
        text.substring(start, end), new int[0], new int[0], result -> {
          if (keyboard == null || !text.equals(predictedFor)) return;
          java.util.List<String> words = new java.util.ArrayList<>();
          for (CompositionSession.Candidate c : result.candidates())
            if (c.known() && words.size() < 3 && !words.contains(c.text())) words.add(c.text());
          keyboard.setPredictions(words);
          refreshStrip();
        });
  }

  @Override
  public void predict(String word) {
    endDictation();
    InputConnection ic = getCurrentInputConnection();
    if (searching || sensitive || ic == null) return;
    composition.finish();
    if (swiped != null && swipeOthers.contains(word) && endsWithSwiped(ic)) {
      java.util.List<String> others = new java.util.ArrayList<>(swipeOthers);
      others.set(others.indexOf(word), swiped);
      ic.deleteSurroundingText(swiped.length(), 0);
      ic.commitText(word, 1);
      swiped = word;
      swipeOthers = others;
      keyboard.setPredictions(others);
    } else ic.commitText(word + " ", 1);
  }

  @Override
  public void swipe(String word, java.util.List<String> others) {
    swipeOthers = new java.util.ArrayList<>(others);
    swipe(word);
  }

  @Override
  public void swipe(String word) {
    endDictation();
    InputConnection ic = getCurrentInputConnection();
    if (searching || sensitive || ic == null) return;
    if (composition.composing()) composition.type(" ", 0, 0);
    else {
      CharSequence before = ic.getTextBeforeCursor(1, 0);
      if (before != null && before.length() == 1 && !Character.isWhitespace(before.charAt(0))
          && "([{\"'\u201c\u201e\u00ab-/@#".indexOf(before.charAt(0)) < 0) ic.commitText(" ", 1);
    }
    composition.finish();
    ic.commitText(word, 1);
    swiped = word;
    lastSpace = 0;
  }

  /** iOS shortcut: a quick second space after a word becomes ". ". */
  private boolean doubleSpacePeriod() {
    long now = SystemClock.uptimeMillis(), previous = lastSpace;
    lastSpace = now;
    if (sensitive || email(getCurrentInputEditorInfo()) || !settings.enabled("double_space", true) || now - previous > DOUBLE_SPACE_MS)
      return false;
    InputConnection ic = getCurrentInputConnection();
    CharSequence before = ic == null ? null : ic.getTextBeforeCursor(2, 0);
    if (before == null
        || before.length() < 2
        || before.charAt(1) != ' '
        || !Character.isLetterOrDigit(before.charAt(0))) return false;
    composition.finish();
    ic.deleteSurroundingText(1, 0);
    ic.commitText(". ", 1);
    lastSpace = 0;
    return true;
  }

  private boolean isSensitive(EditorInfo info) {
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    return (info.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER
        ? variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        : variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
            || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
  }

  /** The solid board fills the window, which is see-through only above its rounded top. */
  private void applyWindowTheme() {
    if (getWindow() == null || getWindow().getWindow() == null) return;
    Window window = getWindow().getWindow();
    // Draw the whole width and down to the screen edge; keys are padded from the insets instead.
    window.setDecorFitsSystemWindows(false);
    window.setNavigationBarContrastEnforced(false);
    WindowManager.LayoutParams attrs = window.getAttributes();
    attrs.setFitInsetsTypes(0);
    attrs.layoutInDisplayCutoutMode =
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
    attrs.flags &= ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
    attrs.setBlurBehindRadius(0);
    window.setAttributes(attrs);
    window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    window.setBackgroundBlurRadius(0);
  }

  private int insetLeft, insetRight, insetBottom;

  private void readInsets(WindowInsets insets) {
    if (insets == null || root == null) return;
    android.graphics.Insets sides = insets.getInsets(
        WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout());
    // The same padding on both sides keeps the keyboard centred when only one edge has a cutout.
    int left = Math.max(sides.left, sides.right), right = left;
    // Only navigation buttons are tappable along the bottom; the gesture handle is not. With
    // gestures the upright board already has room for it under the emoji and microphone keys.
    int buttons = insets.getInsets(WindowInsets.Type.tappableElement()).bottom;
    int bottom = buttons > 0 ? Math.max(buttons, sides.bottom)
        : settings.landscape()
            ? Math.max(sides.bottom,
                insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom)
            : 0;
    // The window may report nothing here; sideways, keep the bottom row off the gesture handle.
    if (buttons == 0 && settings.landscape()) bottom = Math.max(bottom, dp(16));
    if (left == insetLeft && right == insetRight && bottom == insetBottom) return;
    insetLeft = left;
    insetRight = right;
    insetBottom = bottom;
    if (keyboard != null) {
      keyboard.setInsets(left, right, bottom);
      if (keyboard.getParent() == root) applyHeight();
    }
    for (int i = 0; i < root.getChildCount(); i++) {
      View child = root.getChildAt(i);
      if (child != keyboard && child.getTag() instanceof int[] base) padPanel(child, base);
    }
  }

  /** Adds a panel with its content clear of the insets; its background still fills the edges. */
  private void addPanel(View panel, int height) {
    int[] base = {panel.getPaddingLeft(), panel.getPaddingTop(), panel.getPaddingRight(),
        panel.getPaddingBottom(), height};
    panel.setTag(base);
    root.addView(panel, new LinearLayout.LayoutParams(-1, height));
    padPanel(panel, base);
  }

  private void padPanel(View panel, int[] base) {
    int height = base[4];
    int bottom = height < 0 ? 0 : insetBottom;
    panel.setPadding(base[0] + insetLeft, base[1], base[2] + insetRight, base[3] + bottom);
    android.view.ViewGroup.LayoutParams lp = panel.getLayoutParams();
    if (lp != null && height >= 0) {
      lp.height = height + bottom;
      panel.setLayoutParams(lp);
    }
  }

  private int width() {
    return getResources().getDisplayMetrics().widthPixels;
  }

  private int boardHeight() {
    if (settings.landscape()) {
      android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
      return Math.round(Math.min(screen.widthPixels * 0.22f * settings.number("height", 100) / 100f,
          screen.heightPixels * 0.52f));
    }
    int wanted = Math.round(width() * 906f / 1179f * settings.number("height", 100) / 100f);
    return Math.min(wanted,
        Math.round(getResources().getDisplayMetrics().heightPixels * 0.44f));
  }

  @Override
  public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype) {
    super.onCurrentInputMethodSubtypeChanged(subtype);
    Languages.Language language =
        subtype == null ? null : Languages.forLocale(subtype.getLanguageTag());
    if (language != null) settings.setLanguage(language.code());
  }

  private String action() {
    if (searching) return getString(R.string.search);
    EditorInfo info = getCurrentInputEditorInfo();
    if (info == null || (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "";
    switch (info.imeOptions & EditorInfo.IME_MASK_ACTION) {
      case EditorInfo.IME_ACTION_SEARCH:
        return getString(R.string.search);
      case EditorInfo.IME_ACTION_NEXT:
        return getString(R.string.next);
      case EditorInfo.IME_ACTION_DONE:
        return getString(R.string.done);
      case EditorInfo.IME_ACTION_SEND:
        return getString(R.string.send);
      case EditorInfo.IME_ACTION_GO:
        return getString(R.string.go);
      default:
        return "";
    }
  }

  private void showLetters(boolean reset) {
    if (root == null) return;
    root.removeAllViews();
    if (searching) {
      boolean dark = settings.dark();
      int ink = dark ? Color.WHITE : Color.BLACK;
      LinearLayout panel = new LinearLayout(this);
      panel.setOrientation(LinearLayout.VERTICAL);
      panel.setPadding(dp(12), dp(10), dp(12), dp(4));
      var background = rounded(dark ? 0xcf333333 : 0xa6e3e3e5, 0);
      float r = dp(26);
      background.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
      panel.setBackground(background);
      LinearLayout row = new LinearLayout(this);
      row.setGravity(Gravity.CENTER_VERTICAL);
      queryLabel = new TextView(this);
      queryLabel.setHint(R.string.search_emoji);
      queryLabel.setHintTextColor(dark ? 0xffc7c7cc : 0xff626268);
      queryLabel.setTextColor(ink);
      queryLabel.setTextSize(16);
      queryLabel.setSingleLine();
      queryLabel.setEllipsize(android.text.TextUtils.TruncateAt.START);
      queryLabel.setGravity(Gravity.CENTER_VERTICAL);
      queryLabel.setPadding(dp(14), 0, dp(14), 0);
      queryLabel.setBackground(rounded(dark ? 0xff454545 : Color.WHITE, 20));
      queryLabel.setOnClickListener(v -> showEmoji());
      row.addView(queryLabel, new LinearLayout.LayoutParams(0, -1, 1));
      TextView cancel = new TextView(this);
      cancel.setText(R.string.cancel);
      cancel.setTextColor(dark ? 0xff68b3ff : 0xff0063cd);
      cancel.setGravity(Gravity.CENTER);
      cancel.setPadding(dp(10), 0, dp(4), 0);
      cancel.setOnClickListener(v -> { query = ""; showEmoji(); });
      row.addView(cancel, new LinearLayout.LayoutParams(-2, -1));
      panel.addView(row, new LinearLayout.LayoutParams(-1, dp(40)));
      resultScroll = new HorizontalScrollView(this);
      resultScroll.setHorizontalScrollBarEnabled(false);
      emojiResults = new LinearLayout(this);
      resultScroll.addView(emojiResults);
      panel.addView(resultScroll, new LinearLayout.LayoutParams(-1, dp(52)));
      addPanel(panel, -2);
      emojiResultOffset = 0;
      updateEmojiResults();
    }
    if (keyboard == null) {
      keyboard = new KeyboardProofView(this);
      keyboard.setOutput(this);
      applyWindowTheme();
    } else if (keyboard.getParent() != null)
      ((android.view.ViewGroup) keyboard.getParent()).removeView(keyboard);
    keyboard.setNumberRow(!searching && appFlag("number_row", false));
    int height = boardHeight();
    keyboard.setImeBoardPixels(height);
    keyboard.setInsets(insetLeft, insetRight, insetBottom);
    keyboard.setSuggestionStrip(stripEnabled());
    root.addView(keyboard, new LinearLayout.LayoutParams(-1, height + extraHeight(height) + insetBottom));
    showAutofill();
    // Height scaling is expressed by the renderer relative to actual width, including landscape.
    if (reset) {
      EditorInfo info = getCurrentInputEditorInfo();
      int cls = info == null ? 1 : info.inputType & InputType.TYPE_MASK_CLASS;
      boolean numbers =
          !searching
              && (cls == InputType.TYPE_CLASS_NUMBER
                  || cls == InputType.TYPE_CLASS_PHONE
                  || cls == InputType.TYPE_CLASS_DATETIME);
      // A browser places its own bar once, so an address bar gets the strip up from the start.
      keyboard.setStripPinned(!searching && info != null && cls == InputType.TYPE_CLASS_TEXT
          && (info.inputType & InputType.TYPE_MASK_VARIATION)
              == InputType.TYPE_TEXT_VARIATION_URI);
      keyboard.setFieldLayout(!searching && info != null && (email(info)
          || (cls == InputType.TYPE_CLASS_TEXT && isSensitive(info))), searching);
      keyboard.setPrivateStrip(info != null && !isSensitive(info));
      keyboard.startEditor(
          capitalsAtCursor(),
          numbers,
          privateEditor(info),
          action(),
          EnterKey.primary(info == null ? 0 : info.imeOptions, searching));
      refreshStrip();
    }
  }

  /** Strip height above the keys. */
  private int extraHeight(int board) {
    int room = keyboard == null ? 0 : keyboard.topRoom();
    return Math.round(board * room / 906f);
  }

  @Override
  public void text(String value) {
    endDictation();
    setNavigating(false);
    if (searching) {
      query += value;
      emojiResultOffset = 0;
      updateEmojiResults();
      return;
    }
    composition.finish();
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) ic.commitText(value, 1);
  }

  @Override
  public void delete() {
    setNavigating(false);
    InputConnection batch = searching ? null : getCurrentInputConnection();
    if (batch != null) batch.beginBatchEdit();
    deleteOnce();
    if (batch != null) {
      if (!sensitive) composition.resume(this::keyCentre);
      batch.endBatchEdit();
    }
  }

  /** Where the finger would have landed for a letter, for words that were not just typed. */
  private int[] keyCentre(int letter) {
    if (keyboard != null) {
      int plain = Character.toLowerCase(java.text.Normalizer
          .normalize(new String(Character.toChars(letter)), java.text.Normalizer.Form.NFD)
          .codePointAt(0));
      int[][] layout = keyboard.correctionLayout();
      for (int i = 0; i < layout[0].length; i++)
        if (layout[0][i] == plain)
          return new int[] {layout[1][i * 4] + layout[1][i * 4 + 2] / 2,
              layout[1][i * 4 + 1] + layout[1][i * 4 + 3] / 2};
    }
    return new int[] {0, 0};
  }

  private void deleteOnce() {
    endDictation();
    if (searching) {
      query = removeLast(query);
      emojiResultOffset = 0;
      updateEmojiResults();
      return;
    }
    InputConnection ic = getCurrentInputConnection();
    if (ic == null) return;
    CharSequence selected = ic.getSelectedText(0);
    if (selected != null && selected.length() > 0) {
      composition.finish();
      ic.commitText("", 1);
      return;
    }
    if (swiped != null) {
      boolean whole = endsWithSwiped(ic);
      int length = swiped.length();
      swiped = null;
      if (whole) {
        ic.deleteSurroundingText(length, 0);
        return;
      }
    }
    if (!sensitive && composition.delete()) return;
    if (sensitive) {
      ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
      ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
      return;
    }
    CharSequence before = ic.getTextBeforeCursor(512, 0);
    if (before == null || before.length() == 0) {
      ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
      ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
      return;
    }
    String value = before.toString();
    String shortened = removeLast(value);
    ic.deleteSurroundingText(value.length() - shortened.length(), 0);
  }

  @Override
  public void deleteWord() {
    endDictation();
    InputConnection ic = getCurrentInputConnection();
    if (searching || ic == null) {
      delete();
      return;
    }
    composition.finish();
    CharSequence selected = ic.getSelectedText(0);
    CharSequence before = ic.getTextBeforeCursor(64, 0);
    if ((selected != null && selected.length() > 0) || before == null || before.length() == 0) {
      delete();
      return;
    }
    String value = before.toString();
    int end = value.length();
    while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) end--;
    int start = end;
    while (start > 0 && Character.isLetterOrDigit(value.codePointBefore(start)))
      start = value.offsetByCodePoints(start, -1);
    if (start == end) start = removeLast(value.substring(0, end)).length();
    String removed = value.substring(start);
    ic.deleteSurroundingText(removed.length(), 0);
    if (!privateEditor(getCurrentInputEditorInfo())) {
      wiped.push(removed);
      while (wiped.size() > 30) wiped.removeLast();
      if (keyboard != null) keyboard.setUndoable(true);
      applyHeight();
    }
  }

  private void forgetWiped() {
    wiped.clear();
    if (keyboard != null) keyboard.setUndoable(false);
  }

  @Override
  public void undoDelete() {
    InputConnection ic = getCurrentInputConnection();
    if (ic == null || wiped.isEmpty()) return;
    composition.finish();
    ic.commitText(wiped.pop(), 1);
    if (wiped.isEmpty()) forgetWiped();
    applyHeight();
  }

  /** English: a lone "i" becomes "I" when a space or sentence mark follows. */
  private void capitalizeI(String separator) {
    InputConnection ic = getCurrentInputConnection();
    if (ic == null || !" ,!?".contains(separator) || !settings.language().equals("en")
        || !settings.enabled("autocorrect", true)
        || !correctionAllowed(getCurrentInputEditorInfo())) return;
    CharSequence before = ic.getTextBeforeCursor(2, 0);
    if (before == null || before.length() == 0 || before.charAt(before.length() - 1) != 'i'
        || (before.length() == 2 && !Character.isWhitespace(before.charAt(0)))) return;
    composition.finish();
    ic.deleteSurroundingText(1, 0);
    ic.commitText("I", 1);
  }

  private String appKey(String key) {
    EditorInfo info = getCurrentInputEditorInfo();
    return "app." + (info == null ? "" : info.packageName) + "." + key;
  }

  /** A choice remembered for the app being typed in, else the general setting. */
  private boolean appFlag(String key, boolean fallback) {
    return settings.enabled(appKey(key), settings.enabled(key, fallback));
  }

  private void toggleForApp(String key, boolean fallback) {
    settings.prefs.edit().putBoolean(appKey(key), !appFlag(key, fallback)).apply();
    showLetters(true);
  }

  private static final long SENSITIVE_CLIP_MS = 60_000;
  private long sensitiveStamp;
  private final Runnable clearClip = () -> {
    if (clipboard != null && sensitiveClipStamp() == sensitiveStamp) {
      try {
        clipboard.clearPrimaryClip();
      } catch (SecurityException denied) {
        android.util.Log.w("Keyboard", "Clipboard not cleared");
      }
    }
  };

  /** When the current clip was copied, if its source marked it sensitive; otherwise -1. */
  private long sensitiveClipStamp() {
    try {
      ClipDescription d = clipboard == null ? null : clipboard.getPrimaryClipDescription();
      return d != null && d.getExtras() != null
          && d.getExtras().getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) ? d.getTimestamp() : -1;
    } catch (SecurityException denied) {
      return -1;
    }
  }

  private void scheduleClipClear() {
    stripHandler.removeCallbacks(clearClip);
    sensitiveStamp = settings.enabled("clear_sensitive", true) ? sensitiveClipStamp() : -1;
    if (sensitiveStamp >= 0)
      stripHandler.postDelayed(clearClip,
          Math.max(0, sensitiveStamp + SENSITIVE_CLIP_MS - System.currentTimeMillis()));
  }

  private java.util.List<String> pinned() {
    java.util.List<String> out = new java.util.ArrayList<>();
    try {
      org.json.JSONArray array = new org.json.JSONArray(settings.text("pinned_clips", "[]"));
      for (int i = 0; i < array.length(); i++) out.add(array.getString(i));
    } catch (org.json.JSONException damaged) {
      out.clear();
    }
    return out;
  }

  private void savePinned(java.util.List<String> clips) {
    settings.prefs.edit().putString("pinned_clips", new org.json.JSONArray(clips).toString()).apply();
    showClipboard(clips);
  }

  /** The copied text and pinned snippets. Text marked sensitive is never shown or pinned. */
  private void showClipboard(java.util.List<String> clips) {
    ToolsPanel panel = new ToolsPanel(this, settings, 2);
    String current = readClipboardText();
    if (current != null && !current.isBlank() && !clips.contains(current)) {
      panel.add(shorten(current), () -> paste(current));
      if (current.length() <= 2000)
        panel.add("\uD83D\uDCCC " + getString(R.string.pin), () -> {
          java.util.List<String> next = new java.util.ArrayList<>(clips);
          next.add(0, current);
          while (next.size() > 4) next.remove(next.size() - 1);
          savePinned(next);
        });
    }
    for (String clip : clips)
      panel.add("\uD83D\uDCCC " + shorten(clip), () -> paste(clip), () -> {
        java.util.List<String> next = new java.util.ArrayList<>(clips);
        next.remove(clip);
        savePinned(next);
      });
    if (!clips.isEmpty()) panel.add(getString(R.string.pinned_hint), () -> {});
    java.util.List<String> recent = settings.enabled("clipboard_history", true)
        ? ClipHistory.texts(settings.text("clip_history", ""), System.currentTimeMillis())
        : java.util.List.of();
    for (String clip : recent)
      if (!clips.contains(clip) && !clip.equals(current))
        panel.add(shorten(clip), () -> paste(clip), () -> {
          java.util.List<String> next = new java.util.ArrayList<>(clips);
          next.add(0, clip);
          while (next.size() > 4) next.remove(next.size() - 1);
          savePinned(next);
          showClipboard(next);
        });
    if (!recent.isEmpty())
      panel.add(getString(R.string.clear_history), () -> {
        settings.prefs.edit().remove("clip_history").apply();
        showClipboard(clips);
      });
    panel.add("ABC", () -> showLetters(true));
    present(panel);
  }

  private static String shorten(String text) {
    String flat = text.strip().replaceAll("\\s+", " ");
    return flat.length() > 40 ? flat.substring(0, 40) + "\u2026" : flat;
  }

  private void paste(String text) {
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) ic.commitText(text, 1);
    showLetters(true);
  }

  private void present(ToolsPanel panel) {
    root.removeAllViews();
    addPanel(panel, boardHeight());
    if (settings.animate()) {
      panel.setAlpha(0);
      panel.setTranslationY(dp(24));
      panel.animate().alpha(1).translationY(0).setDuration(140);
    }
  }

  /** Swaps a finished shortcut such as "omw" for the user's own expansion. */
  private void replaceShortcut(String value) {
    if (sensitive) return;
    capitalizeI(value);
    if (!settings.enabled("auto_replace", true)) return;
    String list = settings.text("replacements", "");
    InputConnection ic = getCurrentInputConnection();
    CharSequence before = list.isEmpty() || ic == null ? null : ic.getTextBeforeCursor(64, 0);
    if (before == null) return;
    String text = before.toString();
    int start = text.length();
    while (start > 0 && !Character.isWhitespace(text.charAt(start - 1))) start--;
    String typed = text.substring(start);
    if (typed.isEmpty()) return;
    for (String line : list.split("\n")) {
      int split = line.indexOf('=');
      if (split > 0 && line.substring(0, split).trim().equalsIgnoreCase(typed)) {
        composition.finish();
        ic.deleteSurroundingText(typed.length(), 0);
        ic.commitText(line.substring(split + 1).trim(), 1);
        return;
      }
    }
  }

  @Override
  public void shiftCheck() {
    updateShift();
  }

  @Override
  public void pick(String value) {
    endDictation();
    if (searching) return;
    if (value != null) {
      composition.pick(value);
      return;
    }
    InputConnection ic = getCurrentInputConnection();
    String clip = clipboardOffer.take(clipboardAllowed(), SystemClock.elapsedRealtime());
    if (clip == null || ic == null) return;
    composition.finish();
    ic.commitText(clip, 1);
    refreshStrip();
  }

  private static String removeLast(String value) {
    if (value.isEmpty()) return value;
    Matcher matcher = Pattern.compile("\\X").matcher(value);
    int start = 0;
    while (matcher.find()) start = matcher.start();
    return value.substring(0, start);
  }

  @Override
  public void enter() {
    endDictation();
    if (searching) {
      showEmoji();
      return;
    }
    composition.finish();
    InputConnection ic = getCurrentInputConnection();
    EditorInfo info = getCurrentInputEditorInfo();
    if (ic == null || info == null) return;
    int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
    if ((info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0
        && action != EditorInfo.IME_ACTION_NONE
        && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
      ic.performEditorAction(action);
    } else ic.commitText("\n", 1);
  }

  @Override
  public void emoji() {
    endDictation();
    if (!sensitive) {
      composition.finish();
      query = "";
      showEmoji();
    }
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private android.graphics.drawable.GradientDrawable rounded(int color, int radius) {
    var shape = new android.graphics.drawable.GradientDrawable();
    shape.setColor(color);
    shape.setCornerRadius(dp(radius));
    return shape;
  }

  private void updateEmojiResults() {
    if (emojiResults == null) return;
    emojiResults.removeAllViews();
    queryLabel.setText(query);
    resultScroll.scrollTo(0, 0);
    EmojiCatalog catalog = EmojiCatalog.get(this);
    int shown = 0;
    int seen = 0;
    boolean more = false;
    List<EmojiCatalog.Entry> matches = catalog.filter(settings, 1, query.trim(), settings.language());
    if (query.trim().isEmpty()) {
      var recent = catalog.filter(settings, 0, "");
      if (!recent.isEmpty()) matches = recent;
    }
    for (EmojiCatalog.Entry item : catalog.renderable(this, matches)) {
      if (seen++ < emojiResultOffset) continue;
      if (shown == 40) { more = true; break; }
      TextView result = new TextView(this);
      result.setText(item.emoji);
      result.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 28);
      result.setIncludeFontPadding(false);
      result.setSingleLine();
      result.setGravity(Gravity.CENTER);
      result.setContentDescription(item.keywords(settings.language()));
      result.setOnClickListener(v -> {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(item.emoji, 1);
        catalog.remember(settings, item.emoji);
        query = "";
        searching = false;
        composition.reset(correctionAllowed(getCurrentInputEditorInfo()));
        showLetters(true);
      });
      emojiResults.addView(result, new LinearLayout.LayoutParams(
          Math.round(52 * getResources().getDisplayMetrics().density), -1));
      shown++;
    }
    if (more || emojiResultOffset > 0) {
      TextView next = new TextView(this);
      next.setText(more ? "…" : "↺");
      next.setTextSize(24);
      next.setTextColor(queryLabel.getCurrentTextColor());
      next.setGravity(Gravity.CENTER);
      final boolean hasMore = more;
      next.setOnClickListener(v -> { emojiResultOffset = hasMore ? emojiResultOffset + 40 : 0; updateEmojiResults(); });
      emojiResults.addView(next, new LinearLayout.LayoutParams(
          Math.round(52 * getResources().getDisplayMetrics().density), -1));
    }
    if (shown == 0) {
      TextView empty = new TextView(this);
      empty.setText(R.string.no_results);
      empty.setTextColor(queryLabel.getCurrentTextColor());
      empty.setGravity(Gravity.CENTER_VERTICAL);
      empty.setPadding(dp(12), 0, 0, 0);
      emojiResults.addView(empty, new LinearLayout.LayoutParams(-2, -1));
    }
  }

  private void showEmoji() {
    searching = false;
    root.removeAllViews();
    EmbeddedEmojiView panel =
        new EmbeddedEmojiView(
            this,
            settings,
            query,
            value -> {
              InputConnection ic = getCurrentInputConnection();
              if (ic != null) ic.commitText(value, 1);
              if (settings.enabled("emoji_return", false)) {
                query = "";
                showLetters(true);
              }
            },
            this::delete,
            () -> {
              query = "";
              searching = false;
              composition.reset(correctionAllowed(getCurrentInputEditorInfo()));
              showLetters(true);
            },
            () -> {
              composition.finish();
              composition.reset(false);
              searching = true;
              showLetters(true);
            },
            () -> {
              query = "";
              composition.reset(correctionAllowed(getCurrentInputEditorInfo()));
              showLetters(true);
              dictate();
            });
    int height =
        Math.min(
            Math.round(width() * 1164f / 1179f),
            Math.round(getResources().getDisplayMetrics().heightPixels * 0.49f));
    addPanel(panel, height);
  }

  @Override
  public void dictate() {
    if (dictation.active()) {
      dictation.stop();
      return;
    }
    if (sensitive || searching || privateEditor(getCurrentInputEditorInfo())) {
      Toast.makeText(this, getString(R.string.no_dictation_field), Toast.LENGTH_SHORT).show();
      return;
    }
    if (!settings.enabled("dictation", true)) {
      Toast.makeText(this, getString(R.string.dictation_disabled), Toast.LENGTH_SHORT)
          .show();
      return;
    }
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
        != PackageManager.PERMISSION_GRANTED) {
      askMicrophone();
      return;
    }
    composition.finish();
    InputConnection ic = getCurrentInputConnection();
    CharSequence before = ic == null ? null : ic.getTextBeforeCursor(1, 0);
    dictationSpace =
        before != null && before.length() > 0 && !Character.isWhitespace(before.charAt(0))
            ? " "
            : "";
    dictationCaps = capitalsAtCursor();
    dictationPartial = "";
    if (!dictation.start(settings.current().speech()))
      Toast.makeText(this, getString(R.string.recognizer_missing), Toast.LENGTH_LONG).show();
  }

  private void askMicrophone() {
    startActivity(
        new Intent(this, MicPermissionActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  private String dictated(String text) {
    String value = text.strip();
    if (value.isEmpty()) return "";
    if (dictationCaps)
      value =
          new String(Character.toChars(Character.toUpperCase(value.codePointAt(0))))
              + value.substring(Character.charCount(value.codePointAt(0)));
    return dictationSpace + value;
  }

  private void commitDictation(String text) {
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) {
      String value = dictated(text);
      if (value.isEmpty()) ic.finishComposingText();
      else ic.commitText(value, 1);
    }
    dictationPartial = "";
    showDictation(null);
    updateShift();
  }

  /** Typing, leaving the field or closing the keyboard keeps what was heard so far. */
  private void endDictation() {
    if (dictation == null || !dictation.active()) return;
    dictation.cancel();
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) ic.finishComposingText();
    dictationPartial = "";
    showDictation(null);
  }

  private void showDictation(String status) {
    if (keyboard == null) return;
    keyboard.setDictation(status);
    applyHeight();
  }

  private void dictationError(int error) {
    String message;
    switch (error) {
      case SpeechRecognizer.ERROR_NO_MATCH:
      case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
        message = getString(R.string.nothing_heard);
        break;
      case SpeechRecognizer.ERROR_NETWORK:
      case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
      case SpeechRecognizer.ERROR_SERVER:
      case SpeechRecognizer.ERROR_SERVER_DISCONNECTED:
        message = getString(R.string.recognizer_connection);
        break;
      case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
        askMicrophone();
        return;
      case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
        message = getString(R.string.recognizer_busy);
        break;
      case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:
      case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE:
        message = getString(R.string.speech_language_unavailable);
        break;
      case SpeechRecognizer.ERROR_CLIENT:
        return;
      default:
        message = getString(R.string.speech_error, error);
    }
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
  }

  @Override
  public void settings() {
    Intent i = new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    startActivity(i);
  }

  @Override
  public void next() {
    List<String> enabled = settings.languages();
    if (enabled.size() == 1) {
      switchToNextInputMethod(false);
      return;
    }
    String language = enabled.get((enabled.indexOf(settings.language()) + 1) % enabled.size());
    settings.setLanguage(language);
    // iOS names the new language inside the space bar instead of a separate notice.
    if (keyboard != null) keyboard.showLanguage(Languages.get(language).name());
  }

  @Override
  public void cursor(int direction) {
    move(direction > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT);
  }

  @Override
  public void cursorLine(int direction) {
    move(direction > 0 ? KeyEvent.KEYCODE_DPAD_DOWN : KeyEvent.KEYCODE_DPAD_UP);
  }

  /** Set once the trackpad moves past the text, until typing or a tap brings it back. */
  private boolean navigating;
  private long movedAt, selectedAt;

  private static final int FLASH_MS = 6000;
  private final android.os.Handler flashHandler =
      new android.os.Handler(android.os.Looper.getMainLooper());
  private String composed = "";

  private void endFlash() {
    flashHandler.removeCallbacksAndMessages(null);
    composed = "";
  }

  /** The word being typed with its newest letter lit; a text box only lets a keyboard tint it. */
  private CharSequence lit(String word, int alpha) {
    android.text.SpannableString text = new android.text.SpannableString(word);
    int flags = android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE | android.text.Spanned.SPAN_COMPOSING;
    text.setSpan(new android.text.style.UnderlineSpan(), 0, word.length(), flags);
    text.setSpan(
        new android.text.style.BackgroundColorSpan(
            settings.skin().accent & 0x00ffffff | alpha << 24),
        word.offsetByCodePoints(word.length(), -1), word.length(), flags);
    return text;
  }

  /** One fading step, skipped if the app or the finger has changed the word meanwhile. */
  private void flash(String word, long delay, int alpha) {
    flashHandler.postDelayed(() -> {
      InputConnection ic = getCurrentInputConnection();
      if (ic == null || !composition.composing() || !word.equals(composed)) return;
      CharSequence before = ic.getTextBeforeCursor(word.length(), 0);
      if (before == null || !word.contentEquals(before)) return;
      ic.setComposingText(alpha == 0 ? word : lit(word, alpha), 1);
    }, delay);
  }

  private void setNavigating(boolean value) {
    navigating = value;
    if (keyboard != null) keyboard.setNavigating(value);
  }

  /** Whether an arrow has no text to move through and so moves the app's highlight instead. */
  private boolean leavesText(InputConnection ic, int key) {
    EditorInfo info = getCurrentInputEditorInfo();
    if (info == null || (info.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_NULL)
      return true;
    boolean back = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_UP;
    boolean upDown = key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN;
    if (upDown && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0) return true;
    CharSequence text = back ? ic.getTextBeforeCursor(1, 0) : ic.getTextAfterCursor(1, 0);
    return text == null || text.length() == 0;
  }

  /** Held as long as the finger is, so the app sees a real press or long press. */
  @Override
  public void select(boolean down) {
    InputConnection ic = getCurrentInputConnection();
    if (ic == null) return;
    long now = SystemClock.uptimeMillis();
    movedAt = now;
    if (down) selectedAt = now;
    ic.sendKeyEvent(new KeyEvent(selectedAt, now,
        down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0));
  }

  private void move(int key) {
    endDictation();
    if (searching) return;
    composition.finish();
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) {
      movedAt = SystemClock.uptimeMillis();
      boolean across = key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT;
      if (leavesText(ic, key)) setNavigating(true);
      else if (across) setNavigating(false);
      ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
      ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
    }
  }
}
