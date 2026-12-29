// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import java.util.List;
import java.util.Locale;

/**
 * Every supported typing language in one place: letter layouts, the offline
 * dictionary (assets/dictionaries/{code}.dict) and the dictation locale. Adding a language means
 * adding an entry here, a dictionary, a subtype in res/xml/input_method.xml and translations.
 */
final class Languages {
  /**
   * @param layouts letter layouts, the first is the default
   * @param extra a tenth key on the middle row (Spanish Ñ), or null
   */
  record Language(
      String code, String name, String speech, List<String> layouts, String extra) {
    /** Extra letter keys for row 0, 1 or 2. {@code extra} is "middle" or "top|middle|bottom". */
    String extra(int row) {
      if (extra == null) return "";
      String[] rows = extra.split("\\|", -1);
      if (rows.length == 1) return row == 1 ? rows[0] : "";
      return rows[row];
    }

    Locale locale() {
      return Locale.forLanguageTag(code);
    }

    /** The typed word in quotation marks, as the suggestion bar shows it. */
    String quote(String word) {
      return "\u201c" + word + "\u201d";
    }

  }

  static final List<Language> ALL =
      List.of(
          new Language(
              "en",
              "English",
              "en-US",
              List.of("QWERTY"),
              null));

  private Languages() {}

  static Language get(String code) {
    for (Language language : ALL) if (language.code.equals(code)) return language;
    return null;
  }

  /** Maps a locale such as pt-BR or en_GB to a supported language, or null. */
  static Language forLocale(String tag) {
    if (tag == null || tag.isEmpty()) return null;
    return get(tag.replace('_', '-').split("-")[0].toLowerCase(Locale.ROOT));
  }

  /** The phone's language when supported, otherwise English. */
  static String fallback() {
    Language system = forLocale(Locale.getDefault().toLanguageTag());
    return system == null ? "en" : system.code;
  }
}
