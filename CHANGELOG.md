# Changelog

## Duskwolf Keyboard additions

- Kiba 4: animated suggestion strip inside a fixed-height window; per-key click pitch; fading highlight on the newest composed letter.
- Kiba 3: Look page crash fixed (toggle added before its card); Select key with real press and long press once the trackpad leaves the text; strip room always reserved; primitive-click haptics, low-bodied key sounds, sunk held caps.
- Kiba 2: an iPod-style click-wheel tick for each cursor step on the space-bar trackpad.
- Kiba 1: new app (`hu.keyboard.proof.kiba`) from Lycan 5; one follow-system look; K.U.X.S. toggle (bloom, space ripple, predictive touch areas); SoundPool key sounds from tools/generate_sounds.rs; Android 14+, arm64; Kotlin build scripts.
- Lycan 5: smaller APK (English-only emoji search words and font subset, swipe list derived from the dictionary, zopfli recompression).
- Lycan 4: Follow system theme; hold-character popups and hints removed from the code; less settings text.
- Lycan 3: Delta's space-bar trackpad; blur and its switch removed.
- Lycan 2: app renamed to Duskwolf Lycan; predictive touch areas (a likely next letter reaches up to 28% into a neighbour); lighter blurred glass with a 72 dp radius.
- Lycan 1: new app (`hu.keyboard.proof.lycan`) from Fenrir 15; Delta's two-weight haptics; one plum theme with a Blur switch; autocorrect falloff scaled by word length, per-length confidence floors and "alot".
- Fenrir 15: dictation is on-device only (no online recognizer fallback); Translate removed; "What's new" note on first launch; published as a GitHub Release signed with a throwaway key, so updating means uninstalling first.
- Fenrir 14: rounded iOS-style card top restored; the dark sliver in its corners is fixed by drawing the card and theme picture with one outline.
- Fenrir 13: square top corners in portrait; matching split space bars; new defaults (sound 3%, accent and Backspace delay 250 ms); vibration always uses the system effect; Key preview help text, Open emoji panel and custom emoji font removed.
- Fenrir 12: External speech approval row removed from dictation settings (the microphone still asks before its first use).
- Fenrir 11: Theme card removed from the Test screen (themes stay under Look).
- Fenrir 10: emoji key shows the wolf mark; plain dark-red backdrop with no image; sound and vibration on touch-down for emoji and microphone keys; fastest refresh only while the keyboard is open and Battery Saver is off; finished setup help hidden; High refresh rate switch and theme sound note removed.
- Fenrir 9: emoji and tools panels no longer crash; split keyboard centred with the emblem between the halves; no extra height with gesture navigation.
- Fenrir 8: suggestions in address bars and private tabs; Backspace picks a word back up; themes are Fenrir and Follow system, each with its own sound; full-width backdrop with keys kept clear of screen edges; Bottom corners removed; landscape emoji panel redesigned.
- Fenrir 7: project files renamed to Duskwolf Keyboard.

- Fenrir 6: release build (unused code removed), 64-bit only.
- Fenrir 5: QWERTY is the only keyboard layout.
- Fenrir 4: English only; three themes (Fenrir Glass, Dark, Light); Fenrir or system key sound; no blur; keys are drawn once and reused while typing; dictionary loads when the keyboard opens.
- Fenrir 3: the C++ LatinIME engine is replaced by a memory-mapped Rust dictionary for autocorrect and next-word guesses.
- Fenrir 2: everything in Alpha 6; correction decisions, swipe, completion, key arrangement, kana, learned words and clipboard history now run only in Rust.
- Fenrir 1 (experimental branch): swipe decoding and word completion in Rust, installs separately.
- Alpha 6: autofill suggestions from password managers, a second typing language, optional on-device dictation, and no dictation in no-learning fields.
- Alpha 5: hold or drag from 123 to pick a symbol in one slide. Holding 123 no longer changes the theme.
- Alpha 4: word learning, clipboard history, Japanese kana input and Danish, Swedish, Norwegian, Finnish and Icelandic layouts (autocorrect dictionaries for Danish and Swedish).
- Alpha 3: the "In development" page lists only what is still missing.
- Alpha 2: the version now comes from one place and goes up with every update.
- Bottom corners setting (fits the phone by default) and a Duskwolf app icon.
- App themes (Duskwolf, TwilightFox, Aurora, Silvermoon, Lo-Fi); APK named after the version.
- Alpha 1: first official work-in-progress version of Duskwolf Keyboard.
- Renamed to Duskwolf Keyboard.
- OLED black, Glass and Material You themes; hold 123 or ABC to change theme.
- Extra long-press symbols for English letters, currency and dash keys.
- Every accented form on long press; E-ink theme, frosted Glass, key shadows and a tapered swipe trail.
- Hold emoji for Switch input or Tools (translate via an installed app, editing, cursor, settings).
- Landscape layout without stretched glyphs, one-handed modes, Duskwolf and AMOLED themes, popup and
  emoji animations, Backspace swipe with Undo, text replacements and key sound volume.
- Word completion, number row, per-app number row and auto-caps, pinned clipboard items, clearing of
  sensitive copies, vibration strength, sound styles, and no repeat of a correction you undid.
- A full-width landscape layout and a split keyboard, toggled by dragging two fingers down the
  middle, from Tools or from Settings.
- Next-word and swipe alternatives, symbols on held letters, stronger autocorrect, personal words,
  drag-back restore for Backspace swipes, push-to-join for split, a continuous emoji pager and a
  high refresh rate request.
- Hold characters are hidden on the keys unless switched on in Settings.
- Illustrated themes: Duskwolf Signature, Femboy, Kawaii, Crimson Shadow Glass, Phosphor Terminal,
  Neon Graffiti, Obsidian Slate and Dead Signal.
- A squeaky-toy key sound.
- A dusk-styled settings app with Test, Look, Typing and System tabs and theme previews grouped as
  Basic and Signature, the Duskwolf Glass theme, and the name Duskwolf Keyboard.
- Swipe typing, decoded offline from the bundled wordlists (the swipe list now comes from the compiled dictionary).

## 0.8.4-preview — 2026-12-16

- Refine the keyboard's rounded corners, colours and translucency.
- Fix the e-mail and password fields' layout.
- Refine the emoji panel and emoji search.
- Fix accent popup bubbles for accented letters.
- Remove the empty suggestion strip: space is reserved only when there is content to show.

## 0.8.3-preview — 2026-11-19

- Decide between an emoji tap and a hold (keyboard picker) from the touch's own
  timestamps at release, so a busy device that delivers the release late can no longer
  open the picker from a tap.
- Autocorrect words typed without their accents (koszonom → köszönöm, kesobb → később,
  manana → mañana); before, only one changed letter was allowed, so two missing accents
  were offered in the bar but never applied. A bare form that the dictionary also lists
  is corrected only when its accented form is clearly preferred (szivesen, perche, wiec,
  amanha, jo); words like schon, esta, el, tu, la and ou are kept.
- Apply the dictionary's apostrophe corrections (im → I'm, cant → can't, ill → I'll,
  lets → let's); its other whitelist entries that would rewrite real words (hid → his)
  stay suggestions.
- Add a nine-language correction check on the emulator (100 typed words).
- Offer the lowercase form of a suggestion mid-sentence when the dictionary also lists a
  capitalised sentence-start form (köszönöm instead of Köszönöm); names stay capitalised.
- Quote the typed word in the suggestion bar with the typing language's own marks
  (“word” in English, „szó” in Hungarian, „Wort“ in German, « mot » in French and so on);
  it used Hungarian quotes in every language.
- Leave an empty suggestion cell without a divider, as on iOS; dividers only separate words.
- Show the dictation approval in the phone's own dialog style (it used a legacy
  look) with shorter wording and plain Allow / Not now buttons, in all nine languages.
- Name the debug build "iOS Keyboard (debug)" so system keyboard lists, which merge
  same-named keyboards on some phones, show it apart from the release build.
- Keep the microphone key neutral while dictating, as iOS does: a key-coloured disc
  and a filled microphone glyph replace the red circle.
- Redraw the emoji key's grinning face with iOS-like proportions (firmer outline,
  rounder eyes, half-moon mouth with a filled lower part), still drawn in code.
- Show the new typing language's name inside the space bar after a hold-space switch,
  fading out, instead of an Android toast. TalkBack announces it.
- Draw Search, Go, Send and Done return keys blue with a white label (Next and plain
  return keep the ordinary key), matching iOS.
- On Android 16, hide the system IME back/switch buttons that were drawn over the
  emoji and microphone keys; tapping the lower half of the microphone could switch
  to another keyboard. Holding the emoji key now opens the keyboard picker, like
  holding the iOS globe key. Emoji opens on release instead of on touch.
- Correct Hungarian interface wording that described the visual preview as an
  unfinished "UI test" and dictation there as "not active yet".

- Improve the repository introduction, installation heading and FAQ for people
  looking for an iPhone-style Android keyboard; add relevant GitHub topics and
  a direct release-page link to the repository metadata. No app behavior changes.

## 0.8.2-preview — 2026-11-16

- Request one discreet native haptic tap when the recognizer is ready to listen,
  respecting keyboard and system haptic settings. Document device/provider limits.

- Respect the configured system speech recognizer before Google fallbacks. Guide
  Android 15+ users to voice-input setup when a downloaded fallback lacks a
  privileged system binding, instead of repeatedly starting a muted microphone.
- Report the actual recognizer package in settings and link to system voice input.
- Add an emulator-only synthetic speech engine to verify partial text appears in
  the host editor before finalization, without duplicate text or audio recording.
- Match Hungarian A/E/I/O accent choices and popup placement to the supplied
  reference, including Ó immediately to the right of O.

## 0.8.1-preview — 2026-11-16

- Publish a signed preview APK with checksum and certificate verification instructions.
- Wait for writable emulator storage before starting diagnostics, including on the
  Android 15 16 KB image, whose boot flag can precede storage readiness.

- Fix emoji-grid gestures so horizontal swipes page in both directions without
  selecting a crossed cell. Add an IME gesture regression test.
- Show matching emoji while typing a search; page result batches and support the
  dark theme. Add search-and-insert coverage.
- Start the heart category with hearts; keep component-only characters out of the
  standalone grid. Verify catalog reachability through variant selection.
- Remove the globe control. Keep language switching on a long press of the space
  bar, with matching instructions in all nine interface languages.
- Replace the launcher artwork with an original keyboard mark and a monochrome
  variant for Android themed icons.
- Document font-dependent emoji limitations and the remaining release-signing,
  update-channel and physical-device validation work.

This is a signed development preview, with the limitations listed in README.md.
