// SPDX-License-Identifier: GPL-3.0-only
//! A compact, memory-mapped dictionary. Entries are sorted by their folded spelling, and each
//! stores how many letters it shares with the one before, so a search can skip whole branches.

use crate::fold::fold;
use std::collections::HashMap;
use std::io::{BufRead, Write};
use std::ops::Deref;

const MAGIC: &[u8; 4] = b"FDC1";
const HEADER: usize = 16;
const RECORD: usize = 24;
pub const NONE: u32 = u32::MAX;

pub const NOT_A_WORD: u8 = 1;
pub const OFFENSIVE: u8 = 2;

struct Source {
    word: String,
    key: String,
    freq: u8,
    flags: u8,
    whitelist: Option<String>,
    next: Vec<String>,
}

fn field<'a>(line: &'a str, name: &str) -> Option<&'a str> {
    line.split(',')
        .find_map(|part| part.trim().strip_prefix(name)?.strip_prefix('='))
}

/// Builds the binary form of a LatinIME "combined" word list.
pub fn compile(input: impl BufRead, out: &mut impl Write) -> std::io::Result<()> {
    let mut words: Vec<Source> = Vec::new();
    for line in input.lines() {
        let line = line?;
        let line = line.trim_start();
        if let Some(word) = field(line, "word") {
            let freq = field(line, "f").and_then(|f| f.parse().ok()).unwrap_or(0);
            let mut flags = 0;
            if field(line, "not_a_word") == Some("true") {
                flags |= NOT_A_WORD;
            }
            if field(line, "possibly_offensive") == Some("true")
                || field(line, "flags") == Some("offensive")
            {
                flags |= OFFENSIVE;
            }
            words.push(Source {
                word: word.to_owned(),
                key: fold(word),
                freq,
                flags,
                whitelist: None,
                next: Vec::new(),
            });
        } else if let (Some(to), Some(last)) = (field(line, "shortcut"), words.last_mut()) {
            if field(line, "f") == Some("whitelist") {
                last.whitelist = Some(to.to_owned());
            }
        } else if let (Some(to), Some(last)) = (field(line, "bigram"), words.last_mut()) {
            last.next.push(to.to_owned());
        }
    }
    words.sort_by(|a, b| a.key.cmp(&b.key).then_with(|| a.word.cmp(&b.word)));
    words.dedup_by(|a, b| a.word == b.word);
    let index: HashMap<&str, u32> = words
        .iter()
        .enumerate()
        .map(|(i, w)| (w.word.as_str(), i as u32))
        .collect();
    let (mut records, mut blob, mut links) = (Vec::new(), Vec::new(), Vec::new());
    let mut previous = "";
    for w in &words {
        let shared = previous
            .chars()
            .zip(w.key.chars())
            .take_while(|(a, b)| a == b)
            .count()
            .min(255);
        previous = &w.key;
        let word_at = blob.len() as u32;
        blob.extend_from_slice(w.word.as_bytes());
        let key_at = if w.key == w.word {
            word_at
        } else {
            blob.len() as u32
        };
        if w.key != w.word {
            blob.extend_from_slice(w.key.as_bytes());
        }
        let whitelist = w
            .whitelist
            .as_deref()
            .and_then(|to| index.get(to))
            .copied()
            .unwrap_or(NONE);
        let first = links.len() as u32;
        links.extend(w.next.iter().filter_map(|n| index.get(n.as_str()).copied()));
        let count = (links.len() as u32 - first).min(255) as u8;
        records.extend_from_slice(&word_at.to_le_bytes());
        records.extend_from_slice(&key_at.to_le_bytes());
        records.extend_from_slice(&whitelist.to_le_bytes());
        records.extend_from_slice(&first.to_le_bytes());
        records.extend_from_slice(&[w.freq, w.flags, shared as u8, count]);
        records.extend_from_slice(&(w.word.len() as u16).to_le_bytes());
        records.extend_from_slice(&(w.key.len() as u16).to_le_bytes());
    }
    out.write_all(MAGIC)?;
    for n in [words.len(), links.len(), blob.len()] {
        out.write_all(&(n as u32).to_le_bytes())?;
    }
    out.write_all(&records)?;
    for link in links {
        out.write_all(&link.to_le_bytes())?;
    }
    out.write_all(&blob)
}

pub struct Entry<'a> {
    pub word: &'a str,
    pub key: &'a str,
    pub freq: u8,
    pub flags: u8,
    pub shared: usize,
    pub whitelist: u32,
}

/// A compiled dictionary over any byte storage; the app passes a memory map.
pub struct Dictionary<B: Deref<Target = [u8]>> {
    data: B,
    words: usize,
    links_at: usize,
    blob_at: usize,
}

fn number(data: &[u8], at: usize) -> u32 {
    data.get(at..at + 4)
        .and_then(|b| b.try_into().ok())
        .map_or(0, u32::from_le_bytes)
}

impl<B: Deref<Target = [u8]>> Dictionary<B> {
    /// Refuses anything whose header does not match its size.
    pub fn open(data: B) -> Option<Self> {
        if data.len() < HEADER || &data[..4] != MAGIC {
            return None;
        }
        let words = number(&data, 4) as usize;
        let links = number(&data, 8) as usize;
        let blob = number(&data, 12) as usize;
        let links_at = HEADER.checked_add(words.checked_mul(RECORD)?)?;
        let blob_at = links_at.checked_add(links.checked_mul(4)?)?;
        (blob_at.checked_add(blob)? == data.len()).then_some(Self {
            data,
            words,
            links_at,
            blob_at,
        })
    }

    pub fn len(&self) -> usize {
        self.words
    }

    pub fn is_empty(&self) -> bool {
        self.words == 0
    }

    /// The words offered to swipe typing and completion, most frequent first and then in
    /// dictionary order: ordinary, inoffensive words of letters and apostrophes.
    pub fn swipe_words(&self, limit: usize) -> Vec<&str> {
        let mut found: Vec<(u8, &str)> = (0..self.len())
            .map(|i| self.entry(i))
            .filter(|e| e.freq > 0 && e.flags & (NOT_A_WORD | OFFENSIVE) == 0)
            .filter(|e| e.word.chars().count() <= 24)
            .filter(|e| {
                e.word
                    .chars()
                    .all(|c| c.is_alphabetic() || c == '\'' || c == '\u{2019}')
            })
            .map(|e| (e.freq, e.word))
            .collect();
        found.sort_by_key(|&(freq, _)| std::cmp::Reverse(freq));
        found.into_iter().take(limit).map(|(_, word)| word).collect()
    }

    /// How many letters this spelling shares with the one before; cheap enough to skip by.
    pub fn shared(&self, i: usize) -> usize {
        self.data[HEADER + i * RECORD + 18] as usize
    }

    fn text(&self, at: usize, length: usize) -> &str {
        self.data
            .get(self.blob_at + at..self.blob_at + at + length)
            .and_then(|b| std::str::from_utf8(b).ok())
            .unwrap_or("")
    }

    pub fn entry(&self, i: usize) -> Entry<'_> {
        let at = HEADER + i * RECORD;
        let d = &self.data[..];
        let word_at = number(d, at) as usize;
        let key_at = number(d, at + 4) as usize;
        let lengths = number(d, at + 20);
        Entry {
            word: self.text(word_at, (lengths & 0xffff) as usize),
            key: self.text(key_at, (lengths >> 16) as usize),
            whitelist: number(d, at + 8),
            freq: d[at + 16],
            flags: d[at + 17],
            shared: d[at + 18] as usize,
        }
    }

    /// The words that most often follow this one, most likely first.
    pub fn next(&self, i: usize) -> impl Iterator<Item = usize> + '_ {
        let at = HEADER + i * RECORD;
        let first = number(&self.data, at + 12) as usize;
        let count = self.data[at + 19] as usize;
        (first..first + count)
            .map(move |n| number(&self.data, self.links_at + 4 * n) as usize)
            .filter(move |&n| n < self.words)
    }

    /// All entries with this folded spelling.
    pub fn spelled(&self, key: &str) -> std::ops::Range<usize> {
        let (mut low, mut high) = (0, self.words);
        while low < high {
            let middle = (low + high) / 2;
            if self.entry(middle).key < key {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        let mut end = low;
        while end < self.words && self.entry(end).key == key {
            end += 1;
        }
        low..end
    }

    /// How likely each letter from a to z is to follow this folded prefix; all zero when no
    /// word starts with it.
    pub fn next_letters(&self, prefix: &str) -> [f32; 26] {
        let mut chances = [0.0f32; 26];
        if prefix.is_empty() {
            return chances;
        }
        let mut at = self.spelled(prefix).start;
        while at < self.words {
            let entry = self.entry(at);
            let Some(rest) = entry.key.strip_prefix(prefix) else {
                break;
            };
            if let Some(next) = rest.chars().next().filter(char::is_ascii_lowercase) {
                if entry.flags & (NOT_A_WORD | OFFENSIVE) == 0 {
                    // Frequencies are on a logarithmic scale.
                    chances[(next as u8 - b'a') as usize] += (entry.freq as f32 * 0.06).exp();
                }
            }
            at += 1;
        }
        let total: f32 = chances.iter().sum();
        if total > 0.0 {
            chances.iter_mut().for_each(|c| *c /= total);
        }
        chances
    }

    /// The entry with exactly this spelling, capitals and accents included.
    pub fn find(&self, word: &str) -> Option<usize> {
        self.spelled(&fold(word))
            .find(|&i| self.entry(i).word == word)
    }

    pub fn contains(&self, word: &str) -> bool {
        self.find(word)
            .is_some_and(|i| self.entry(i).flags & NOT_A_WORD == 0)
    }
}
