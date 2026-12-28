// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Shared persistent configuration for settings and the keyboard preview. */
public final class KeyboardSettings {
  public final SharedPreferences prefs;
  private final Context context;
  // Set for a theme preview: the settings behave as if this theme were chosen.
  private String previewTheme;

  KeyboardSettings(Context context, String previewTheme) {
    this(context);
    this.previewTheme = previewTheme;
  }

  public KeyboardSettings(Context context) {
    this.context = context;
    prefs = context.getSharedPreferences("keyboard_settings_v1", Context.MODE_PRIVATE);
  }

  public int number(String key, int fallback) {
    return prefs.getInt(key, fallback);
  }

  public boolean enabled(String key, boolean fallback) {
    return prefs.getBoolean(key, fallback);
  }

  public String text(String key, String fallback) {
    if (!key.equals("theme")) return prefs.getString(key, fallback);
    String theme = previewTheme != null ? previewTheme : prefs.getString(key, THEMES[0]);
    // Themes this build no longer has fall back to its own.
    return java.util.Arrays.asList(THEMES).contains(theme) ? theme : THEMES[0];
  }

  static final String[] THEMES = {"lycan"};

  /** The illustrated theme in use, or null for the plain ones. */
  Skin skin() {
    return Skin.of(text("theme", "lycan"));
  }

  /** Whether the chosen theme draws light ink on a dark board. */
  boolean dark() {
    return skin() != null
        || (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            == android.content.res.Configuration.UI_MODE_NIGHT_YES;
  }

  /** The board behind the keys. */
  int boardColor(boolean blurred) {
    if (skin() != null) return blurred ? skin().board & 0x00ffffff | 0xb0000000 : skin().board;
    return dark() ? 0xfc2c2c2c : 0xf2e3e3e5;
  }

  /** A theme's own key cap colour, or 0 to keep the standard light and dark caps. */
  int keyColor(boolean down) {
    if (skin() == null) return 0;
    return down ? skin().pressed : skin().key;
  }

  boolean animate() {
    return enabled("animations", true);
  }

  boolean landscape() {
    return context.getResources().getConfiguration().orientation
        == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
  }

  /** Fine rim around each key for the theme that uses one, or 0. */
  int rimColor() {
    return skin() == null ? 0 : skin().rim;
  }

  /** Moves to the next theme and returns its name. */
  String nextTheme() {
    int i = java.util.Arrays.asList(THEMES).indexOf(text("theme", "lycan"));
    String next = THEMES[(i + 1) % THEMES.length];
    prefs.edit().putString("theme", next).apply();
    return next;
  }

  /** The active typing language; the phone's language on first use when supported. */
  public String language() {
    String code = text("language", null);
    return code != null && Languages.get(code) != null ? code : fallbackLanguage();
  }

  private String fallbackLanguage() {
    android.os.LocaleList locales = context.getSystemService(android.app.LocaleManager.class).getSystemLocales();
    Languages.Language language = locales.isEmpty() ? null : Languages.forLocale(locales.get(0).toLanguageTag());
    return language == null ? "en" : language.code();
  }

  Languages.Language current() {
    return Languages.get(language());
  }

  /** Languages a long press on the space bar cycles through, in settings order; always includes the active one. */
  public List<String> languages() {
    List<String> result = new ArrayList<>();
    for (String code : text("languages", "").split(","))
      if (Languages.get(code) != null && !result.contains(code)) result.add(code);
    if (!result.contains(language())) result.add(0, language());
    return result;
  }

  /** Selecting a typing language also keeps it in the language cycle after later switches. */
  public void setLanguage(String code) {
    if (Languages.get(code) == null) throw new IllegalArgumentException("Unsupported language");
    List<String> enabled = languages();
    if (!enabled.contains(code)) enabled.add(code);
    prefs.edit().putString("languages", String.join(",", enabled)).putString("language", code).apply();
  }

  /** Persist a nonempty, deduplicated language cycle and keep its active language valid. */
  public void setLanguages(List<String> codes) {
    List<String> valid = new ArrayList<>();
    for (String code : codes)
      if (Languages.get(code) != null && !valid.contains(code)) valid.add(code);
    if (valid.isEmpty()) throw new IllegalArgumentException("Select at least one supported language");
    SharedPreferences.Editor edit = prefs.edit().putString("languages", String.join(",", valid));
    if (!valid.contains(language())) edit.putString("language", valid.get(0));
    edit.apply();
  }

  /** The one letter layout. */
  public String layout() {
    Languages.Language language = current();
    String chosen = text("layout_" + language.code(), language.layouts().get(0));
    return language.layouts().contains(chosen) ? chosen : language.layouts().get(0);
  }

  public boolean qwerty() {
    return layout().equals("QWERTY");
  }
}
