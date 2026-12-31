# Duskwolf keyboards: project memory

Last updated 2026-12-30. Built from the repository and the chat that made it. The early part of that chat survived only as a summary, so early details come from that summary and from git history. **This repository is public.**

## 0. Start here (every new chat)

1. Read this file, then `AGENTS.md` on the branch you are about to change.
2. Each keyboard is its own branch. This file lives only on `main`: `git show origin/main:PROJECT_MEMORY.md`.
3. `main` is **not** any keyboard's current code. It is the old pre-fork base (`cd43c10`).
4. Check versions against the Releases page before trusting the table below.
5. Update this file after each release.

### Standing rules from the owner
- Change only the keyboard named. Duskwolf/DuskWolf work means Alpha only. Never update Fenrir unless the request says Fenrir.
- During Fenrir work Alpha is read-only.
- Do not add or redo what already exists unless it looks better. Implement what is missing or broken.
- Every update raises `versionName` and `versionCode`.
- Every update shows a small "What's new" popup on first launch only (`WhatsNew.java`, string `whats_new_body`).
- Everything should be toggleable.
- English-only focus (Fenrir, Lycan, Kiba are English only). Alpha still has other languages: ask before removing any.
- No signing keys stored anywhere. If one is ever unavoidable, use GitHub Secrets.
- No network. `INTERNET` and `ACCESS_NETWORK_STATE` are forbidden.
- Keep GPL and third-party notices, including `ui-demo/app/src/main/assets/licenses/`.
- On-device voice typing only. Translate was removed.
- The owner uses a phone, is new to GitHub, and wants short answers and care with the repo.

## 1. Keyboards

| Keyboard | Branch | Version | App ID | Engine | Min SDK |
|---|---|---|---|---|---|
| Alpha (Duskwolf Keyboard) | `duskwolf-keyboard` | Alpha 9 (code 34) | `hu.keyboard.proof` | Java UI, C++ LatinIME | 33 |
| Fenrir | `fenrir` | Fenrir 15 | `hu.keyboard.proof.fenrir` | Java UI, Rust | 33 |
| Delta | `delta` | Delta 2 | `hu.keyboard.proof.delta` | Java UI, C++ | 33 |
| Lycan | `lycan` | Lycan 5 | `hu.keyboard.proof.lycan` | Java UI, Rust | 33 |
| Kiba | `kiba` | Kiba 4 | `hu.keyboard.proof.kiba` | Java UI, Rust | 34 |

### Planned renames (asked 2026-12-30, NOT done)
- Kiba becomes **TwilightFox**, `com.duskwolf.twilightfox` (flagship, under 5 MB).
- Alpha becomes **DuskWolf**, `com.duskwolf.keyboard` (theme-heavy customization edition).
- Change `applicationId` only. Leave `namespace 'hu.keyboard.proof'`: native method names are bound to the Java package.
- A new app ID installs as a separate app. Settings and learned words do not carry over.
- Also update app label, workflow APK name, tag and title, What's new, and notes.
- Alpha already has an app theme called TwilightFox. Ask whether to rename that theme.

### Lineage
- **Base:** fork of an open-source iOS-style Android keyboard (0.8.4-preview). An earlier Kotlin/Termux prototype was dropped for it.
- **Alpha 1-9 (Dec 25-27):** all accents, swipe, themes, one-handed, split, landscape, word learning, clipboard history, Japanese and Nordic layouts, slide from 123, autofill, second language, on-device dictation.
- **Fenrir 1 (from Alpha 2):** Rust experiment. Fenrir 2 took in Alpha 6 and moved logic to Rust. Fenrir 3 replaced C++ LatinIME with a memory-mapped Rust dictionary. Fenrir 4-6 stripped to English, QWERTY, few themes, R8, arm64. Fenrir 8-15 fixed bugs and polished.
- **Delta 1 (from Fenrir 14):** engine rewritten in C++, blue palette. Compiled dictionary byte-identical to Fenrir's; suggestions matched on 20,714 mistyped words.
- **Lycan 1-5 (from Fenrir 15):** first "one language" test (Rust): Delta haptics, plum glass theme, stronger autocorrect.
- **Kiba 1-4 (from Lycan 5):** the all-in-one merge.

### What each contributed
- **Fenrir:** the Rust engine, cached key drawing, R8, arm64 only, `recompose` Backspace word resume, address-bar suggestions, iOS card outline.
- **Delta:** space-bar 2D trackpad, two-weight haptics, SoundPool clips, instant press darkening, C++ hit-box map.
- **Lycan:** predictive hitboxes (`HitBias`, reach up to 28% into a neighbour), autocorrect falloff by word length with per-length confidence floors and "alot", follow-system theme, size cuts (English emoji words and font subset, swipe list from dictionary, zopfli).
- **Alpha:** the theme collection, multi-language typing, customization.

### Worked well
Rust core, one dictionary format across Rust and C++, follow-system look, Kiba's size, iPod wheel tick, trackpad roaming outside the text box (first looked like a bug, owner likes it).

### Failed or scrapped
- Blur/glass in Lycan did not work on the phone. Removed. Do not re-add.
- **Ultima Moonring** (launchpad app that picks one keyboard "pack"): owner deleted it and shelved the idea. A `moonring` branch remains. Do not bring it up.
- Confining the trackpad to the text box: rejected ("actually cool"). Reverted in `f4b8300`.
- Hold-down characters and their toggle: removed from Lycan and Kiba code.

## 2. Features and tuning (Kiba 4 unless noted)

### Looks
- One look that follows the phone, set in `Skin.java`.

| Role | Dark | Light |
|---|---|---|
| board, board end | `141318`, `0e0d10` | `dfe3ea`, `d8dde5` |
| key, function | `222126`, `19181d` | `f5f7fa`, `f5f7fa` |
| pressed, rim | `3a353c`, `3b3943` | `d3dbe6`, `ffffff` |
| ink, popup | `f4f3f7`, `34323a` | `1a212e`, `ffffff` |
| accent, accent end | `f0283c`, `ff5a68` | `0c8fee`, `21c4f4` |
| enter, enter rim | `32151c`, `702532` | `cfe4f7`, `1b8fe8` |
| KUXS lip, shadow | `6b1a24`, `66000000` | `7fb8e6`, `2e22324a` |

- iOS card top: rounded shoulders (86 board units), straight sides. Board is 1179 units wide.
- Space bar has an accent wave. Fox mark on the emoji key.
- Alpha themes: Duskwolf Signature (most important), Neon Graffiti and Dead Signal (nearly as important), Femboy, Kawaii, Crimson Shadow Glass, Phosphor Terminal, Obsidian Slate (no toolbar), Duskwolf Glass, E-ink, OLED, Glass, Material You; app themes Duskwolf, TwilightFox, Aurora, Silvermoon, Lo-Fi.

### K.U.X.S. (Kinetic Under-Key X-Ray System), off by default, key `kuxs`
- Accent bloom under the pressed key, `BLOOM_MS = 60` (hold, then fades over 60), replaces the preview popup.
- Space bar ripple from the exact touch point, `RIPPLE_MS = 280`.
- Predictive invisible hitboxes weighted by the likely next letter.
- Keycaps sit on an accent lip (9 units).

### Press visuals
Held cap sinks `TRAVEL = 8` units; its shadow and lip hide. Instant, no grow animation on the key.

### Sounds
Generated by `tools/generate_sounds.rs`: sine partials with linear pitch slide `from→to`, envelope `exp(-t·decay)`, hiss burst `exp(-900t)`, 0.3 ms attack, last 10% fade, peak 23000, 44.1 kHz mono 16-bit.

| File | ms | Partials: Hz (level, decay) | Noise |
|---|---|---|---|
| key_letter | 24 | 190→150 (1.0, 190); 2200 (0.55, 520) | 0.45 |
| key_space | 25 | 280→140 (1.0, 130); 560→300 (0.2, 260) | 0.1 |
| key_delete | 22 | 170→140 (1.0, 190); 1200→1150 (0.55, 420) | 0.55 |
| key_modifier | 24 | 210→170 (1.0, 180); 1800 (0.5, 420) | 0.4 |
| key_enter | 38 | 160→130 (1.0, 100); 420→380 (0.5, 140); 2500 (0.6, 500) | 0.55 |
| cursor_wheel | 5 | 3400 (1.0, 1100); 1900 (0.5, 900) | 0.9 |

- Playback pitch (`FeedbackEngine.pitch`): Shift 1.14; 123/ABC/#+= 0.86; letter rows 1.035 / 1.0 / 0.965 plus 0.004 per column from centre; other single characters `1 + 0.006·(c%7 − 3)`; held Delete `max(0.78, 1 − 0.015·n)`.
- SoundPool, 8 streams, sonification usage, touch-down only, silent in silent/vibrate mode. Default volume 20% (1-100).
- Wheel tick throttled to one per 25 ms.
- Delta and Lycan click: 48 kHz, 24 ms, 260→130 Hz sine (0.7, `exp(-5·t/length)`) plus noise (0.55, rate 28). "Snap": 60 ms, noise rate 40.
- Alpha has several sound styles including a squeak.

### Haptics
- Kiba: `PRIMITIVE_CLICK` scale letter .15, space .2, delete .2, modifier .15, enter .25. Fallback one-shot 3/4/4/3/5 ms at amplitude 48. `USAGE_TOUCH`.
- Delta/Lycan: `EFFECT_TICK` light, `EFFECT_CLICK` firm; fallback 8 ms @70 and 12 ms @140.
- Fenrir: system effect only, no strength setting.
- Owner's taste: ultra-short (1-5 ms, about 10-20%), a sharp snap, never buzzy. Apple's haptics are not available on Android.

### Trackpad (hold space 350 ms)
- One step per 36 units across, 78 down (`Trackpad.STEP_X/Y`); 39 down once outside the text. Labels dim while active.
- Each step plays the iPod wheel tick and a haptic.
- Arrows are real DPAD key events. Moving past the text sets "navigating": Return reads **Select** and sends `DPAD_CENTER` down on touch and up on release (real press and long press).
- Typing, a new field, hiding the keyboard, moving back through text, or a tap 600 ms after the last arrow ends it.
- A drag carries on when focus jumps to another field.
- A keyboard cannot send true mouse-wheel scrolls. An iPod-style circular gesture was offered, not requested.

### Suggestion strip
- Window height is fixed; only the drawn sheet slides (`LIFT_MS = 180`, ease-out cubic). Lowers after `LOWER_DELAY_MS = 900` with nothing to show.
- `insetRoom()` tells apps the covered height (final state, not mid-animation).
- Pinned up in web address bars, so Brave's own shortcut bar does not cover it.

### Letter flash (`letter_flash`, on)
Newest composed letter gets an accent `BackgroundColorSpan`, alpha 0x70, 0x30 at 45 ms, gone at 90 ms. Only while composing (not passwords). Apps may ignore it. A keyboard cannot animate glyphs inside another app.

### Privacy and voice
- Clips flagged `ClipDescription.EXTRA_IS_SENSITIVE` are never previewed; `clear_sensitive` wipes them later.
- Learned words are not saved in private fields.
- Dictation: `SpeechRecognizer.createOnDeviceSpeechRecognizer` only; microphone asks first.
- Permissions: `RECORD_AUDIO`, plus `VIBRATE` (Lycan, Kiba).

### Speed
Keys drawn once and cached; dictionary loads when the keyboard opens and is memory-mapped; sounds and effects built once; feedback on touch-down; no blur; one background bitmap reused during the slide.

### Kiba settings keys and defaults
On: `suggestions, autocorrect, strong_correct, autocomplete, auto_replace, auto_caps, double_space, swipe, predictions, learn_words, clipboard_history, clear_sensitive, shadows, animations, letter_flash, key_preview, haptic, emoji, dictation`. Off: `kuxs, number_row, split, clipboard_suggest, emoji_return`. Numbers: `height` 100 (75-115), `sound_volume` 20, `long_press` 250, `delete_delay` 250, `delete_repeat` 65, `shift_double` 330.

### Tastes and rejections
- Wants: iOS card-style look (rounded top, never a flat generic square, no black corner slivers), equal split space bars, mirrored halves, centred landscape, high refresh and no lag, polish and animation, small size.
- Removed on request: external speech approval row, Theme card on the Test screen, Translate, vibration strength (Fenrir), High refresh toggle (Fenrir), Bottom corners (Fenrir), "Key preview" help text, "Open emoji panel" row, custom emoji font, circled settings help text (Lycan), extra languages and layouts (Fenrir, Lycan, Kiba).
- Key hints are off by default.
- Asked for differences between key clicks to be minuscule. No phone feedback yet on Kiba 3 or 4 tuning.

## 3. Bug and fix ledger (do not undo these)

| # | Where | Bug | Fix |
|---|---|---|---|
| 1 | Alpha | Sensitive clip clearing did not compile | Field order (`dc8fd89`) |
| 2 | Alpha | Swipe words failed to load on Android 13 | `SwipeDecoder` (`013c549`) |
| 3 | Fenrir 8 | No suggestions in browser bars or private tabs | `correctionAllowed` keeps URI and NO_SUGGESTIONS fields, with autocorrect off; strip hides only for sensitive fields |
| 4 | Fenrir 8 | Backspace did not pick a word back up | `CompositionSession.resume` + `setComposingRegion`; no replace until another letter |
| 5 | Fenrir 9 | Emoji and tools panels crashed | `addPanel` called itself; now `root.addView(...)` |
| 6 | Fenrir 9 | Split off-centre; too tall with gestures; landscape rows cut off | Equal side insets; bottom inset only for tappable buttons, gesture inset only in landscape |
| 7 | Fenrir 14 | Square top (unwanted), earlier dark corner sliver | One `cardOutline` path for card and picture |
| 8 | Alpha 9 | Landscape uneven sides and space bars | Centred, mirrored |
| 9 | Alpha CI | Quality checks failed after voice/signing changes | `37cdf11` |
| 10 | Delta 1 | Compile errors, field initialiser order | `c7d2e57`, `3ab1eb1` |
| 11 | Lycan 3 | Forward reference in trackpad hold | `4c7b00e` |
| 12 | Lycan 5 | Re-signing failed (no debug keystore) | `shrink_apk.sh` makes and deletes a throwaway key |
| 13 | Font build | fontTools lazy-load error | Reload font from BytesIO before subsetting |
| 14 | Kiba 1 | Missing `Matrix` import; `Skin skin` line removed by a bulk replace | Restored |
| 15 | Kiba 1 | Release titled "Duskwolf Kiba 4" | Workflow corrected; old release title still wrong |
| 16 | Kiba 3 | Settings → Look crashed | A toggle ran before any card existed; `card()` added first |
| 17 | Kiba 3 | Brave's bar covered suggestions | Fixed window height (not confirmed on phone) |
| 18 | Kiba 4 | Strip should lower again | Slide inside fixed window; address bars pinned |

Rules learned: call `section()`/`card()` before `toggle()`; never let `addPanel` call itself; do not resize the IME window while a field is open; cancel delayed letter-flash work on commit/finish; after a bulk replace, build before pushing.

### Open items
**Alpha (DuskWolf)**
- **Emoji and tools panels very likely crash in Alpha 9.** `addPanel` in `KeyboardService.java` (about line 935) calls itself. Found by reading code on 2026-12-30, not run. Fix like bug 5.
- No suggestions in browser address bars (bug 3 not ported).
- No Backspace word resume (bug 4 not ported).
- Rename to DuskWolf not done.

**Kiba (TwilightFox)**
- Not confirmed on a phone: Brave overlap, Select in web pages (long press may only work in native apps), haptics, key pitches, slide speed, flash.
- Space ripple never checked visually.
- Keys moved about 64 px right after first draw on an emulator with 3-button navigation (late bottom inset). May still happen.
- "Everything toggleable": no switch yet for strip sliding (beyond Animations), Select mode, per-key pitch or wheel tick.
- CI rejects `INTERNET` but does not check `ACCESS_NETWORK_STATE`. Add it.
- Kiba 1 release needs its title fixed by hand (pencil icon).
- Rename to TwilightFox not done.

**Others:** Delta never judged on a phone; its allocation-free touch path was never profiled. Lycan shares Fenrir-era code, so check whether Brave covers its strip.

## 4. Architecture, build, release

### Layout (each keyboard branch)
```
ui-demo/app/        Android app (java in src/main/java/hu/keyboard/proof)
ui-demo/rust/       Rust core (Fenrir, Lycan, Kiba); bin/dictc compiles dictionaries
ui-demo/app/src/main/cpp/   Delta C++ core
ui-demo/engine/     Alpha C++ LatinIME
data/               wordlists, Unicode data
tools/              verify_public_release.py, generators, emulator_smoke.sh
.github/workflows/  build, emulator, release
```
Main classes: `KeyboardService`, `KeyboardProofView` (drawing and touch), `CompositionSession`, `SettingsActivity`, `Skin`, `FeedbackEngine` (Kiba), `Trackpad`.

### Build
- compileSdk/targetSdk 36, NDK `27.2.12479018`, Java 17 source level, CI uses JDK 21.
- Kiba uses `build.gradle.kts`; other branches use Groovy.
- arm64 only (`-PtestAbi=x86_64` for emulator). Alpha has no ABI filter seen in its build file.
- Release: R8 minify + resource shrinking (Fenrir onward). Kiba and Lycan also run `tools/shrink_apk.sh` (zopfli).
- Kiba has no app library dependencies; JUnit for tests.
- Rust crates: jni 0.21, base64, unicode-normalization, memmap2, flate2. Profile: opt-level 3, LTO, 1 codegen unit, strip. Kiba links with 16 KB page size.
- Size target: under 5 MB for Kiba/TwilightFox (Kiba 4 is 3,164,403 bytes).

### Release
- Workflows: `duskwolf-apk.yml` (Alpha, Fenrir), `delta-apk.yml`, `lycan-apk.yml`, `kiba-apk.yml`. Emulator: `*-emulator.yml`.
- Tags: `alpha-N`, `fenrir-N`, `delta-N`, `lycan-N`, `kiba-N`. An existing tag is never replaced.
- To test without releasing: push code with the workflow still naming the old tag. To publish: change tag, title and APK name in the workflow and push.
- Every build uses a new throwaway key, so **uninstall before installing an update**.
- Before pushing: `python3 tools/verify_public_release.py`; update `RELEASE_NOTES.md`, `CHANGELOG.md`, `docs/VALIDATION.md`.

### Notes for Claude cloud sessions
- Repo is `Khaemeron/Duskwolf-Keyboard`. With `gh api`, the old name `Khaemeron/iDroid-Keyboard` worked. GraphQL was blocked.
- Sessions could not create, edit or delete releases or delete branches; releases come from CI.
- No Android SDK locally: build in Actions. `cargo`, `rustc`, `javac` were available.
- The emulator test runs when `tools/emulator_smoke.sh` or its workflow changes. Screenshots are base64 between `SHOT-BEGIN/END`, crashes between `CRASH-BEGIN/END`. Hung runs can be rerun.
- Test screen (1080x1920): q row y≈1222, home row 1370, bottom row 1519, space (540,1667).

### Licences
App code GPL-3.0-only; engine and fonts carry Apache-2.0, OFL-1.1 and Unicode-3.0 notices. Keep `LICENSE`, `LICENSES/`, `THIRD_PARTY_NOTICES.md` and the APK copies in `assets/licenses/`. The verify script checks they match.
