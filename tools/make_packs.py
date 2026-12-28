#!/usr/bin/env python3
"""Synthesizes the four howls and writes manifest.json with each pack file's SHA-256.

Needs numpy and ffmpeg. The howls are generated from math, so no recording licence applies.
Run it again after changing any pack file.
"""
import hashlib
import json
import pathlib
import subprocess
import wave

import numpy as np

ROOT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/packs"
RATE = 44100


def voice(seconds, low, high, attack, vibrato, seed):
    n = int(seconds * RATE)
    t = np.linspace(0, seconds, n, endpoint=False)
    pitch = np.interp(t / seconds, [0, .22, .65, 1], [low, high, high * .94, low * .8])
    pitch *= 1 + vibrato * np.sin(2 * np.pi * 5.5 * t) * np.clip(t / seconds * 2, 0, 1)
    phase = 2 * np.pi * np.cumsum(pitch) / RATE
    tone = sum(np.sin(k * phase) * a for k, a in ((1, 1), (2, .45), (3, .2), (4, .08)))
    breath = np.convolve(np.random.default_rng(seed).normal(0, 1, n), np.ones(12) / 12, "same")
    envelope = np.interp(t, [0, attack, seconds * .7, seconds], [0, 1, .75, 0])
    return (tone + breath * .5) * envelope


def mix(*voices):
    out = np.zeros(max(len(v) + d for v, d in voices))
    for v, d in voices:
        out[d:d + len(v)] += v
    return out


HOWLS = {
    "fenrir": mix((voice(1.0, 420, 760, .05, .012, 1), 0)),
    "delta": mix((voice(1.3, 380, 680, .02, .008, 2), 0), (voice(.9, 570, 1010, .02, .008, 3) * .25, 0)),
    "alpha": mix((voice(2.8, 190, 390, .25, .02, 4), 0), (voice(2.4, 240, 470, .3, .025, 5) * .7, RATE // 2)),
    "lycan": mix((voice(1.8, 300, 600, .1, .018, 6), 0), (voice(1.5, 620, 420, .2, .015, 7) * .5, RATE // 4)),
}

# id: name, moon, rank, colour, engine, lore, traits, stats
PACKS = {
    "fenrir": ("Fenrir", "Blood Moon", "Lone Vanguard", "#D2303F", "Rust-leaning",
               "Under the eclipse, the pack goes quiet. Fenrir cuts every ornament and still hits "
               "harder on every word, a Rust-forged blade with razor-sharp autocorrect and zero wasted weight.",
               ["Tiny footprint", "Ferocious speed", "Autocorrect to match Alpha", "Minimal customization", "Classic popups"],
               [("Speed/Latency", "MAX", 5), ("Autocorrect/Word-Swap", "S+", 5), ("Customization", "LOW", 1), ("Footprint", "TINY", 1)]),
    "delta": ("Delta", "Blue Moon", "Twin Fang / Striker", "#3A78E0", "Mostly C++",
              "Fenrir's blood-brother under a colder sky. Delta keeps the sharp discipline, trading Rust's "
              "raw minimalism for a C++ touch engine and its own tactile pulse.",
              ["Distinct haptics", "Seamless hitboxes", "Spacebar trackpad in two directions", "Mild customization at most"],
              [("Speed/Latency", "HIGH+", 4), ("Haptics/Feel", "MAX", 5), ("Customization", "LOW-MID", 2), ("Footprint", "LEAN", 2)]),
    "alpha": ("Alpha", "Dusk Moon", "Sovereign Pack-Weaver", "#E08A3C", "Polyglot",
              "At twilight, the territory opens wide. Alpha is the polyglot heavyweight: big, feature-packed, "
              "and built for maximum freedom of expression without giving up snappy typing.",
              ["Extra themes", "Sound banks", "Transparent skins", "Strong autocorrect", "Maximum customization"],
              [("Speed/Latency", "HIGH", 4), ("Autocorrect/Word-Swap", "S", 4), ("Customization", "MAX", 5), ("Footprint", "HEAVY", 5)]),
    "lycan": ("Lycan", "Plum Moon", "Moonborn Hybrid", "#C0478C", "Rust",
              "Born where the crimson and indigo moons cross. Lycan runs lean like Fenrir, strikes like Delta, "
              "and reads your next letter before your thumb lands.",
              ["Predictive touch areas", "Delta's firm and light vibration", "Spacebar trackpad", "Plum glass theme"],
              [("Speed/Latency", "MAX", 5), ("Autocorrect/Word-Swap", "S+", 5), ("Haptics/Feel", "MAX", 5), ("Footprint", "LEAN", 2)]),
}

manifest = {"version": 1, "packs": []}
for pack_id, (name, moon, rank, colour, engine, lore, traits, stats) in PACKS.items():
    folder = ROOT / pack_id
    (folder / "audio").mkdir(parents=True, exist_ok=True)
    (folder / "themes").mkdir(exist_ok=True)
    (folder / "themes/moon.json").write_text(json.dumps({"accent": colour, "background": "#0B0A14"}) + "\n")
    clip = folder / "audio/howl.ogg"
    if not clip.exists():
        samples = HOWLS[pack_id]
        data = (samples / np.abs(samples).max() * 0.8 * 32767).astype("<i2")
        temp = folder / "audio/howl.wav"
        with wave.open(str(temp), "wb") as out:
            out.setnchannels(1)
            out.setsampwidth(2)
            out.setframerate(RATE)
            out.writeframes(data.tobytes())
        subprocess.run(["ffmpeg", "-loglevel", "error", "-i", str(temp), "-c:a", "libvorbis", "-q:a", "3", str(clip)], check=True)
        temp.unlink()
    files = [{"path": p.relative_to(folder).as_posix(), "sha256": hashlib.sha256(p.read_bytes()).hexdigest()}
             for p in sorted(folder.rglob("*")) if p.is_file()]
    manifest["packs"].append({
        "id": pack_id, "name": name, "moonName": moon, "wolfRank": rank, "lore": lore, "traits": traits,
        "stats": [{"name": a, "rating": b, "bar": c} for a, b, c in stats],
        "engineFamily": engine, "audioClip": "audio/howl.ogg", "color": colour,
        "purgePaths": [f"packs/{pack_id}"], "files": files,
    })
(ROOT / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
