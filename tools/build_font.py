#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Cuts the checked-in Inter font down to what an English keyboard draws.

The weight axis is kept; the optical size is fixed at the one the keys use. Needs fontTools
(pip install fonttools==4.67.0 reproduces the checked-in file exactly).
"""
from pathlib import Path
import hashlib
import io
import json

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "data/fonts/Inter.ttf"
ASSET = ROOT / "ui-demo/app/src/main/assets/fonts/Inter.ttf"
# Basic Latin and Latin-1 (digits, punctuation, currency and the accented letters the app's own
# screens show), l-stroke, then punctuation, currency, arrows, maths and the toolbar symbols.
UNICODES = (
    "U+0020-007E,U+00A0-00FF,U+0141-0142,U+2000-206F,U+20A0-20CF,U+2100-214F,"
    "U+2190-21FF,U+2200-22FF,U+25A0-25FF,U+2699,U+2713,U+2922"
)

font = instancer.instantiateVariableFont(TTFont(SOURCE, recalcTimestamp=False), {"opsz": 28})
# Reload so that every glyph's variations are read before the subsetter removes some.
buffer = io.BytesIO()
font.save(buffer)
buffer.seek(0)
font = TTFont(buffer, recalcTimestamp=False, lazy=False)
options = subset.Options()
options.layout_features = ["*"]
options.name_IDs = ["*"]
options.name_languages = ["*"]
options.notdef_outline = True
options.recalc_timestamp = False
subsetter = subset.Subsetter(options)
subsetter.populate(unicodes=subset.parse_unicodes(UNICODES))
subsetter.subset(font)
font.save(ASSET)

record = ASSET.parent / "SOURCE.json"
data = json.loads(record.read_text())
data["sha256"] = hashlib.sha256(ASSET.read_bytes()).hexdigest()
record.write_text(json.dumps(data, indent=2) + "\n")
print(ASSET.stat().st_size, "bytes,", len(font.getBestCmap()), "characters")
