// SPDX-License-Identifier: GPL-3.0-only
use lycan::dictionary::{compile, Dictionary};
use lycan::suggest::{suggest, Keys};

const LIST: &str = "dictionary=test
 word=the,f=222,flags=
  bigram=quick,f=1
 word=quick,f=150,flags=
 word=cant,f=100,flags=
  shortcut=can't,f=whitelist
 word=can't,f=140,flags=
";

fn open() -> Dictionary<Vec<u8>> {
    let mut bytes = Vec::new();
    compile(LIST.as_bytes(), &mut bytes).unwrap();
    Dictionary::open(bytes).unwrap()
}

fn words(typed: &str, previous: &str) -> Vec<String> {
    let found = suggest(&open(), &Keys::default(), typed, &[], &[], previous);
    found.into_iter().map(|s| s.word).collect()
}

#[test]
fn finds_swapped_letters_next_words_and_listed_corrections() {
    assert_eq!(words("teh", "")[0], "the");
    assert_eq!(words("", "the"), ["quick"]);
    assert_eq!(words("cant", "")[0], "can't");
    assert!(open().contains("the") && !open().contains("teh"));
}

#[test]
fn refuses_damaged_files() {
    assert!(Dictionary::open(b"nonsense".to_vec()).is_none());
    let mut bytes = Vec::new();
    compile(LIST.as_bytes(), &mut bytes).unwrap();
    bytes.pop();
    assert!(Dictionary::open(bytes).is_none());
}

#[test]
fn predicts_the_next_letter_of_a_prefix() {
    let chances = open().next_letters("th");
    assert!(chances[(b'e' - b'a') as usize] > 0.5);
    assert!(open().next_letters("zzq").iter().all(|&c| c == 0.0));
}

#[test]
fn lists_swipe_words_by_frequency_and_skips_unsuitable_ones() {
    let list = "dictionary=test
 word=beta,f=90
 word=alpha,f=90
 word=top,f=200
 word=zero,f=0
 word=rude,f=250,possibly_offensive=true
 word=code,f=250,not_a_word=true
 word=a1,f=250
 word=it's,f=10
";
    let mut bytes = Vec::new();
    compile(list.as_bytes(), &mut bytes).unwrap();
    let dictionary = Dictionary::open(bytes).unwrap();
    assert_eq!(dictionary.swipe_words(9), ["top", "alpha", "beta", "it's"]);
    assert_eq!(dictionary.swipe_words(2), ["top", "alpha"]);
}
