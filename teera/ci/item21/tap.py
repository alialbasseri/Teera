#!/usr/bin/env python3
"""Prints "x y", the centre of the first node on screen whose text or description holds one
of the words given ("=word" for exact text, "class:EditText" for a box), read from a uiautomator dump (item 21's emulator check). Nothing if none."""
import re
import sys
import xml.etree.ElementTree as ET

dump, words = sys.argv[1], sys.argv[2:]
try:
    root = ET.parse(dump).getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    text = node.get("text") or ""
    label = text + " " + (node.get("content-desc") or "")
    # "=word": the text exactly; "class:EditText": the first such box.
    def hit(w):
        if w.startswith("="):
            return text == w[1:]
        if w.startswith("class:"):
            return (node.get("class") or "").endswith(w[6:])
        return w in label
    if any(hit(w) for w in words):
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
