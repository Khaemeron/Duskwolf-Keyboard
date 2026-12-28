// SPDX-License-Identifier: GPL-3.0-only
//! Candidates for a typed word, weighed by where the fingers landed and how common the word is.

use crate::dictionary::{Dictionary, NONE, NOT_A_WORD, OFFENSIVE};
use crate::fold::fold;
use std::collections::HashMap;
use std::ops::Deref;

const LIMIT: usize = 18;
/// Confidence of a dictionary's own listed correction; see `correct::WHITELIST`.
const LISTED: f32 = 1000.0;

/// Key centres and the width of a letter key, in the keyboard's own units.
#[derive(Default)]
pub struct Keys {
    centres: HashMap<char, (f32, f32)>,
    width: f32,
}

impl Keys {
    /// `rects` holds left, top, width and height for each code.
    pub fn new(codes: &[i32], rects: &[i32]) -> Self {
        let mut centres = HashMap::new();
        let mut width = 0.0;
        for (&code, r) in codes.iter().zip(rects.chunks_exact(4)) {
            let Some(c) = char::from_u32(code as u32) else {
                continue;
            };
            let centre = (
                r[0] as f32 + r[2] as f32 / 2.0,
                r[1] as f32 + r[3] as f32 / 2.0,
            );
            centres.insert(c, centre);
            if c != ' ' && (width == 0.0 || (r[2] as f32) < width) {
                width = r[2] as f32;
            }
        }
        Self { centres, width }
    }

    /// The cost of having meant `wanted` when the finger landed at `touch` and gave `typed`.
    fn miss(&self, typed: char, wanted: char, touch: Option<(f32, f32)>) -> f32 {
        if typed == wanted {
            return 0.0;
        }
        let (Some(&a), Some(&b)) = (self.centres.get(&typed), self.centres.get(&wanted)) else {
            return 2.4;
        };
        let at = touch.unwrap_or(a);
        let distance = |p: (f32, f32)| (p.0 - at.0).hypot(p.1 - at.1) / self.width.max(1.0);
        let extra = (distance(b) - distance(a)).max(0.0);
        (0.3 + 0.35 * extra * extra).min(2.4)
    }
}

pub struct Suggestion {
    pub word: String,
    pub score: i32,
    pub confidence: f32,
}

fn common(freq: u8) -> f32 {
    0.3 + 0.7 * freq as f32 / 255.0
}

/// Cheapest edits from what was typed to every dictionary spelling within reach.
fn near<B: Deref<Target = [u8]>>(
    dictionary: &Dictionary<B>,
    keys: &Keys,
    typed: &[char],
    touches: &[Option<(f32, f32)>],
    mut found: impl FnMut(usize, f32),
) {
    let n = typed.len();
    let budget = match n {
        0 | 1 => 0.7,
        2 => 1.2,
        3 | 4 => 1.7,
        _ => 2.2,
    };
    // Row d holds the cost of matching the first d letters of a word with each typed prefix.
    // All rows share one buffer, sized for the deepest branch, so the walk never allocates.
    let w = n + 1;
    let mut rows = vec![0.0f32; w * (n + 4)];
    for (i, cell) in rows[..w].iter_mut().enumerate() {
        *cell = i as f32 * 1.3;
    }
    let mut used = 1;
    let mut letters: Vec<char> = Vec::new();
    // The depth at which the current branch became hopeless.
    let mut dead = usize::MAX;
    for i in 0..dictionary.len() {
        let shared = dictionary.shared(i);
        if shared >= dead {
            continue;
        }
        let entry = dictionary.entry(i);
        dead = usize::MAX;
        let keep = shared.min(used - 1);
        used = keep + 1;
        letters.truncate(keep);
        for c in entry.key.chars().skip(keep) {
            let depth = used;
            if depth > n + 3 {
                dead = depth - 1;
                break;
            }
            let (filled, rest) = rows.split_at_mut(depth * w);
            let above = &filled[(depth - 1) * w..];
            let repeated = letters.last() == Some(&c);
            // A letter the typist left out; a missed double letter is the likeliest.
            let skipped = if repeated { 0.7 } else { 1.0 };
            let row = &mut rest[..w];
            row[0] = above[0] + skipped;
            for k in 1..=n {
                let substitute = above[k - 1] + keys.miss(typed[k - 1], c, touches[k - 1]);
                let doubled = k > 1 && typed[k - 2] == typed[k - 1];
                let extra = row[k - 1] + if doubled { 0.7 } else { 1.1 };
                let mut best = substitute.min(extra).min(above[k] + skipped);
                if k > 1 && depth > 1 && c == typed[k - 2] && letters[depth - 2] == typed[k - 1] {
                    best = best.min(filled[(depth - 2) * w + k - 2] + 0.7);
                }
                row[k] = best;
            }
            let hopeless = row.iter().all(|&v| v > budget);
            used += 1;
            letters.push(c);
            if hopeless {
                dead = depth;
                break;
            }
        }
        if dead != usize::MAX {
            continue;
        }
        let cost = rows[(used - 1) * w + n];
        if cost <= budget {
            found(i, cost);
        }
    }
}

/// Likely words for what was typed, best first; with nothing typed, likely next words.
pub fn suggest<B: Deref<Target = [u8]>>(
    dictionary: &Dictionary<B>,
    keys: &Keys,
    word: &str,
    x: &[i32],
    y: &[i32],
    previous: &str,
) -> Vec<Suggestion> {
    let before = (!previous.is_empty())
        .then(|| {
            dictionary.find(previous).or_else(|| {
                let same = dictionary.spelled(&fold(previous));
                same.max_by_key(|&i| dictionary.entry(i).freq)
            })
        })
        .flatten();
    let follows: Vec<usize> = before.map_or_else(Vec::new, |i| dictionary.next(i).collect());
    let hidden = |flags: u8| flags & (NOT_A_WORD | OFFENSIVE) != 0;
    let mut best: HashMap<usize, f32> = HashMap::new();
    let mut offer = |i: usize, confidence: f32| {
        let slot = best.entry(i).or_insert(0.0);
        *slot = slot.max(confidence);
    };
    if word.is_empty() {
        for (rank, &i) in follows.iter().enumerate() {
            if !hidden(dictionary.entry(i).flags) {
                offer(i, 0.9 - rank as f32 * 0.02);
            }
        }
    } else {
        let lower = word.to_lowercase();
        let key = fold(word);
        let typed: Vec<char> = key.chars().collect();
        // Touch points line up with the typed letters only when folding removed none of them.
        let aligned = typed.len() == x.len() && x.len() == y.len();
        let touches: Vec<Option<(f32, f32)>> = (0..typed.len())
            .map(|i| aligned.then(|| (x[i] as f32, y[i] as f32)))
            .collect();
        for i in dictionary.spelled(&key).chain(dictionary.find(&lower)) {
            let listed = dictionary.entry(i).whitelist;
            if listed != NONE && dictionary.entry(i).word.to_lowercase() == lower {
                offer(listed as usize, LISTED);
            }
        }
        // One slip says less against a long word than against a short one.
        let falloff = 0.9 * (6.0 / typed.len() as f32).min(1.0);
        near(dictionary, keys, &typed, &touches, |i, cost| {
            let entry = dictionary.entry(i);
            if hidden(entry.flags) {
                return;
            }
            // Accents and apostrophes cost little, but the exact spelling still wins.
            let spelled = if entry.word.to_lowercase() == lower {
                0.0
            } else {
                0.08
            };
            let context = if follows.contains(&i) { 1.3 } else { 1.0 };
            let rarity = common(entry.freq);
            offer(
                i,
                (rarity * context * (-falloff * (cost + spelled)).exp()).min(1.0),
            );
        });
    }
    let mut ranked: Vec<(usize, f32)> = best.into_iter().collect();
    ranked.sort_by(|a, b| b.1.total_cmp(&a.1).then(a.0.cmp(&b.0)));
    ranked.truncate(LIMIT);
    let mut out: Vec<Suggestion> = ranked
        .into_iter()
        .map(|(i, confidence)| Suggestion {
            word: dictionary.entry(i).word.to_owned(),
            score: (confidence.min(LISTED) * 1_000_000.0) as i32,
            confidence,
        })
        .collect();
    if word.eq_ignore_ascii_case("alot") {
        // Two words typed as one; the dictionary has no entry for this slip.
        out.insert(0, Suggestion { word: "a lot".to_owned(), score: 2, confidence: LISTED });
    } else if out.iter().all(|s| s.confidence < 0.185) {
        if let Some(pair) = split(dictionary, word) {
            out.insert(0, pair);
        }
    }
    out
}

/// Two common words run together, a missed space bar.
fn split<B: Deref<Target = [u8]>>(dictionary: &Dictionary<B>, word: &str) -> Option<Suggestion> {
    let lower = word.to_lowercase();
    let strength = |part: &str| {
        let i = dictionary.find(part)?;
        let e = dictionary.entry(i);
        (e.flags & (NOT_A_WORD | OFFENSIVE) == 0 && e.freq >= 120).then_some(e.freq)
    };
    lower
        .char_indices()
        .skip(2)
        .filter_map(|(at, _)| {
            let (a, b) = lower.split_at(at);
            (b.chars().count() >= 2).then_some(())?;
            Some((strength(a)?.min(strength(b)?), format!("{a} {b}")))
        })
        .max_by_key(|(freq, _)| *freq)
        .map(|(_, word)| Suggestion {
            word,
            score: 1,
            confidence: 0.25,
        })
}
