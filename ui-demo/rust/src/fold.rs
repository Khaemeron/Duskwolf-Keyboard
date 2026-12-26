// SPDX-License-Identifier: GPL-3.0-only
//! The spelling-independent form of a word: lowercase, without accents or apostrophes.

use unicode_normalization::char::is_combining_mark;
use unicode_normalization::UnicodeNormalization;

pub fn fold(word: &str) -> String {
    word.to_lowercase()
        .nfd()
        .filter(|&c| !is_combining_mark(c) && c != '\'' && c != '\u{2019}')
        .map(|c| match c {
            'ł' => 'l',
            'ø' => 'o',
            'đ' => 'd',
            other => other,
        })
        .collect()
}
