#!/usr/bin/env python3
"""
Teera alignment check (Dec 26). Reads the layout dumps that the render tests write beside each
picture (<picture>.layout.json.gz, from LayoutDump.kt: where every word, button and picture
really is, out of Compose's own trees) and finds:

  overlap-text      two words or lines on top of each other
  overlap-picture   words over a picture, icon or drawn ornament (not one they sit inside)
  overlap-images    two pictures partly over each other
  overlap-buttons   two buttons partly over each other
  cut-ellipsis      a line cut short with "…"
  cut-text          a text that does not fit its space (lines lost, or too wide)
  clipped           words cut off by the box they are in (not by scrolling)
  outside-screen    anything sticking out of the screen
  outside-box       words or a button sticking out of the card, chip or button they belong to
  lineup-row        items in one row whose centres are a little off (1.5 to 8 dp)
  lineup-column     items in one column whose centres and edges are a little off

Each problem is marked in red with its number on a copy of the picture. Intended cases go in
allow.txt with a reason. Usage:
  check.py <pictures dir> --part NAME --out <dir> [--allow allow.txt] [--jpeg-scale 0.75]
"""
import argparse, fnmatch, gzip, json, os, re, statistics, sys

try:
    from PIL import Image, ImageDraw, ImageFont
except ImportError:  # the checking still works, without pictures
    Image = None

# ---------- tolerances, in dp ----------
OVERLAP_MIN = 1.0      # both sides of an overlap must be over this
TEXT_SHRINK = 0.16     # a line's box is taller than its letters: this much off top and bottom
SPILL = 1.5            # how far something may stick out of its box or the screen
LINEUP_MIN, LINEUP_MAX = 1.5, 8.0
BIG_DRAWING = 0.30     # drawings over this share of the screen are backgrounds

SIZE_NAMES = [
    "realme-1080x2400", "ali-realme", "samsung-s24", "xiaomi-redmi", "fold-folded", "fold-unfolded",
    "iphone-se", "iphone-15", "iphone-pro-max", "ipad", "windows-1366x768", "small-320x568",
    "phone-390x844", "realme-360x800", "320", "390", "1366",
]


def inter(a, b):
    if a is None: return b
    if b is None: return a
    r = [max(a[0], b[0]), max(a[1], b[1]), min(a[2], b[2]), min(a[3], b[3])]
    return r


def empty(r):
    return r is None or r[2] - r[0] <= 0.01 or r[3] - r[1] <= 0.01


def area(r):
    return 0 if empty(r) else (r[2] - r[0]) * (r[3] - r[1])


def contains(outer, inner, slack):
    return (inner[0] >= outer[0] - slack and inner[1] >= outer[1] - slack and
            inner[2] <= outer[2] + slack and inner[3] <= outer[3] + slack)


def spill(outer, inner):
    """How far inner sticks out of outer, the worst side (0 when inside)."""
    return max(outer[0] - inner[0], outer[1] - inner[1], inner[2] - outer[2], inner[3] - outer[3], 0)


def union(rs):
    rs = [r for r in rs if not empty(r)]
    if not rs: return None
    return [min(r[0] for r in rs), min(r[1] for r in rs), max(r[2] for r in rs), max(r[3] for r in rs)]


def short(s, n=34):
    s = " ".join((s or "").split())
    return s if len(s) <= n else s[: n - 1] + "…"


def screen_key(name):
    k = name
    for s in sorted(SIZE_NAMES, key=len, reverse=True):
        k = re.sub(r"(^|-)" + re.escape(s) + r"(?=-|$)", r"\1*", k)
    return k


# ---------- allow-list ----------
def load_allow(path):
    rules = []
    if not path or not os.path.exists(path): return rules
    for raw in open(path, encoding="utf-8"):
        line = raw.strip()
        if not line or line.startswith("#"): continue
        parts = [p.strip() for p in line.split("|")]
        if len(parts) < 5 or not parts[4]:
            print(f"allow.txt: needs 5 parts with a reason: {line}", file=sys.stderr); continue
        rules.append({"check": parts[0], "screen": parts[1], "a": parts[2], "b": parts[3], "reason": parts[4], "used": 0})
    return rules


def allowed(rules, f):
    for r in rules:
        if not fnmatch.fnmatchcase(f["check"], r["check"]): continue
        if not fnmatch.fnmatchcase(f["shot"], r["screen"]): continue
        a, b = f.get("a", ""), f.get("b", "")
        if (fnmatch.fnmatchcase(a, r["a"]) and fnmatch.fnmatchcase(b, r["b"])) or \
           (fnmatch.fnmatchcase(b, r["a"]) and fnmatch.fnmatchcase(a, r["b"])):
            r["used"] += 1
            return r
    return None


# ---------- one root (the screen or a dialog layer) ----------
def drawn(img, rect, minstd=4.0):
    """Whether something is drawn in rect on the picture (not one flat colour). None: can't tell."""
    if img is None: return None
    im, ox, oy = img
    box = [int(rect[0] - ox), int(rect[1] - oy), int(rect[2] - ox), int(rect[3] - oy)]
    box = [max(0, box[0]), max(0, box[1]), min(im.width, box[2]), min(im.height, box[3])]
    if box[2] - box[0] < 2 or box[3] - box[1] < 2: return None
    from PIL import ImageStat
    return ImageStat.Stat(im.crop(box)).stddev[0] >= minstd


def analyse_root(root, shot, img=None):
    out = []
    R = root["rect"]
    layout = root.get("layout", [])
    sem = root.get("sem", [])
    lay = {n["id"]: n for n in layout}
    ds = [n["d"] for n in layout if n.get("d", 0) > 0]
    D = statistics.median(ds) if ds else (root.get("density") or 1.0)
    dp = lambda v: v * D
    screen_area = area(R)

    sem_by_id = {s["id"]: s for s in sem}
    scroll_sem = {s["id"] for s in sem if s.get("vscroll") or s.get("hscroll")}

    # layout: alpha, every clip (scrolling included) and the clips that are not scrolling
    for n in layout:  # parents come before children
        p = lay.get(n["p"])
        alpha = p["_alpha"] if p else 1.0
        clip = p["_clip"] if p else None
        clipns = p["_clipns"] if p else None
        mods = n.get("m", [])
        scrolly = n.get("s", -1) in scroll_sem or any("Scroll" in m[0] for m in mods)
        for m in mods:
            cls, mr = m[0], m[1]
            if len(m) >= 4:
                alpha *= m[2]
                if m[3] == 1 and mr:
                    clip = inter(clip, mr)
                    if not scrolly: clipns = inter(clipns, mr)
            elif mr and "Clip" in cls:
                clip = inter(clip, mr)
                if not scrolly and "Scroll" not in cls: clipns = inter(clipns, mr)
            elif mr and "Scroll" in cls:
                clip = inter(clip, mr)  # the window a scrolling list shows its items through
        n["_alpha"], n["_clip"], n["_clipns"] = alpha, clip, clipns
        n["_anc"] = (p["_anc"] | {p["id"]}) if p else frozenset()

    by_sem = {n["s"]: n for n in layout if n.get("s", -1) >= 0}

    # Boxes with a background, in drawing order (a later one is drawn over an earlier one).
    covers = []
    for n in layout:
        if n["_alpha"] < 0.05: continue
        for m in n.get("m", []):
            if "Background" in m[0] and m[1] and not empty(m[1]):
                covers.append((n["id"], m[1], n["_anc"]))
                break
        else:
            # A layer over the whole screen that takes the taps (a picker or dialog with a
            # see-through backdrop): what lies under it is not in play.
            if area(n["r"]) >= 0.8 * screen_area and any(("Clickable" in m[0] or "Draw" in m[0]) for m in n.get("m", [])):
                covers.append((n["id"], n["r"], n["_anc"]))

    def hidden_under(node, rect):
        """Covered by a box drawn after it (a dialog, its dimmed backdrop, a sheet): what is
        under it is not part of the screen the eye sees."""
        if node is None: return False
        for cid, cr, canc in covers:
            if cid <= node["id"] or cid in node["_anc"] or node["id"] in canc: continue
            if contains(cr, rect, 0.5): return True
        return False

    def sem_anc(s):
        a, seen = set(), 0
        while s and s.get("p", -1) in sem_by_id and seen < 200:
            s = sem_by_id[s["p"]]; a.add(s["id"]); seen += 1
        return a

    def visible(n, rect):
        if n is None: return rect
        if n["_alpha"] < 0.05: return None
        v = inter(rect, n["_clip"])
        if empty(v) or empty(inter(v, R)): return None
        return v

    def label_of(s, layout_node=None):
        if s is not None:
            if s.get("text"): return short(s["text"])
            if s.get("desc"): return "img:" + short(s["desc"])
            if s.get("tag"): return "tag:" + s["tag"]
        return ""

    def near_label(n):
        """A name for a drawn node: the nearest ancestor's tag, words or description."""
        cur, hops = n, 0
        while cur is not None and hops < 4:
            s = sem_by_id.get(cur.get("s", -1))
            if s is not None and ((s.get("tag") and s["tag"] != "screen") or s.get("desc")):
                return ("tag:" + s["tag"]) if (s.get("tag") and s["tag"] != "screen") else ("img:" + short(s["desc"]))
            cur = lay.get(cur["p"]); hops += 1
        return ""

    # ----- elements -----
    texts = []
    for s in sem:
        tl = s.get("tl")
        if not tl or not (s.get("text") or s.get("edit") or "").strip(): continue
        if s.get("hidden") or s.get("transparent"): continue
        n = by_sem.get(s["id"])
        # Not in the placed layout: composed ahead (a pager's next page) but not on screen.
        if n is None or n["_alpha"] < 0.05: continue
        lines = []
        # The lines come in the text's own space, put at the node's corner. The node can be
        # larger than the text (padding written before the text, inside the same node): the
        # letters sit in the middle of it. And Compose lays a text out at its widest allowed
        # width, so a right-to-left or centred line reads further right than where it is drawn.
        nr = s["r"]
        sw, sh = tl["size"][0], tl["size"][1]
        cl = nr[0] + max(0.0, (nr[2] - nr[0]) - sw) / 2
        ct = nr[1] + max(0.0, (nr[3] - nr[1]) - sh) / 2
        rel = [[l[0] - nr[0], l[1] - nr[1], l[2] - nr[0], l[3] - nr[1]] + l[4:] for l in tl.get("lines", [])]
        if tl.get("pw", 0) > 1e8:
            # No width limit (a row that scrolls sideways): positions lose their precision; the text is its own width.
            rel = [[0.0, l[1], float(sw), l[3]] + l[4:] for l in rel]
        shift = 0.0
        vis = [l for l in rel if l[2] - l[0] >= 0.5]
        if vis:
            lo, hi = min(l[0] for l in vis), max(l[2] for l in vis)
            if hi > sw + 0.5 and lo > 0:
                shift = min(hi - sw, lo)
        # A line wider than the text's own box is cut there (reported as cut-text below); what
        # shows of it is the box, so overlaps are measured inside the box.
        over_w = max([0.0] + [(l[2] - l[0]) - sw for l in vis])
        if over_w > 0.5:
            rel = [[max(l[0] - shift, 0.0) + shift, l[1], min(l[2] - shift, float(sw)) + shift, l[3]] + l[4:] for l in rel]
        lines_src = [[cl + l[0] - shift, ct + l[1], cl + l[2] - shift, ct + l[3]] + l[4:] for l in rel]
        for l in lines_src:
            r = l[:4]
            if r[2] - r[0] < 0.5: continue
            h = r[3] - r[1]
            ink = [r[0], r[1] + h * TEXT_SHRINK, r[2], r[3] - h * TEXT_SHRINK]
            lines.append({"r": r, "ink": ink, "ell": l[4] if len(l) > 4 else 0})
        if not lines: continue
        allr = union([l["r"] for l in lines])
        if visible(n, allr) is None: continue
        if hidden_under(n, allr): continue
        # A text that is in the tree but not drawn (a page behind another, faded out): the
        # picture is one flat colour where its letters would be.
        if root["i"] == 0 and drawn(img, union([l["ink"] for l in lines])) is False: continue
        texts.append({"s": s, "n": n, "lines": lines, "box": allr, "label": label_of(s), "anc": sem_anc(s), "over_w": over_w})

    pictures, drawings = [], []
    for n in layout:
        mods = n.get("m", [])
        is_text = any(("TextString" in m[0] or "TextAnnotated" in m[0] or "SelectableText" in m[0]) for m in mods)
        for m in mods:
            cls, mr = m[0], m[1]
            if not mr or empty(mr): continue
            if hidden_under(n, mr): continue
            if "Painter" in cls:
                v = visible(n, mr)
                if v is not None: pictures.append({"n": n, "r": mr, "v": v, "label": "img:" + (near_label(n) or cls).replace("img:", "")})
            elif not is_text and ("DrawBehind" in cls or "DrawWithCache" in cls or "Canvas" in cls):
                if area(mr) > BIG_DRAWING * screen_area: continue
                v = visible(n, mr)
                if v is not None: drawings.append({"n": n, "r": mr, "v": v, "label": "draw:" + (near_label(n) or cls)})

    buttons = []
    for s in sem:
        if not s.get("click") or s.get("hidden") or s.get("transparent"): continue
        n = by_sem.get(s["id"])
        if n is None: continue
        v = visible(n, s["r"])
        if v is None or hidden_under(n, s["r"]): continue
        # What the eye sees of a button is its drawn box, not its touch area.
        box = next((m[1] for m in n.get("m", []) if ("Background" in m[0] or "Border" in m[0]) and m[1]), None)
        txt = " ".join(t["s"].get("text", "") for t in texts if s["id"] in t["anc"])
        buttons.append({"s": s, "n": n, "r": s["r"], "v": v, "box": box, "label": "button:" + (short(txt) or label_of(s) or "?"), "anc": sem_anc(s)})

    def add(check, a, b, rects, amount, msg=""):
        out.append({"shot": shot, "root": root["i"], "check": check, "a": a, "b": b,
                    "rects": [[round(x, 1) for x in r] for r in rects], "dp": round(amount / D, 1), "msg": msg})

    def lay_anc(a, b):
        if a is None or b is None: return False
        return a["id"] in b["_anc"] or b["id"] in a["_anc"] or a["id"] == b["id"]

    def backdrop(text_node, pic_node):
        """True when the picture belongs to a layer of its own under the whole screen (the
        scattered dominoes and cups behind the home): the branch it hangs from, below the
        nearest node it shares with the words, covers most of the screen."""
        if text_node is None or pic_node is None: return False
        common = text_node["_anc"] & (pic_node["_anc"] | {pic_node["id"]})

        def branch(n):
            while n is not None and n["p"] in lay and n["p"] not in common:
                n = lay[n["p"]]
            return n
        pb, tb = branch(pic_node), branch(text_node)
        if pb is None or tb is None: return False
        if area(pb["r"]) >= 0.6 * screen_area: return True
        # Drawn before (under) a content layer that fills the screen: a decoration behind it all.
        return pb["id"] < tb["id"] and area(tb["r"]) >= 0.6 * screen_area

    # ----- overlaps: words on words -----
    for i in range(len(texts)):
        for j in range(i + 1, len(texts)):
            A, B = texts[i], texts[j]
            if A["s"]["id"] in B["anc"] or B["s"]["id"] in A["anc"]: continue
            if A["label"] == B["label"] and area(inter(A["box"], B["box"])) > 0.8 * min(area(A["box"]), area(B["box"])):
                continue  # the same words twice in one place: a fade between two copies
            for la in A["lines"]:
                hit = False
                for lb in B["lines"]:
                    x = inter(la["ink"], lb["ink"])
                    if not empty(x) and x[2] - x[0] > dp(OVERLAP_MIN) and x[3] - x[1] > dp(OVERLAP_MIN):
                        add("overlap-text", A["label"], B["label"], [la["r"], lb["r"]], min(x[2] - x[0], x[3] - x[1]))
                        hit = True; break
                if hit: break

    # ----- words over pictures and drawings -----
    for T in texts:
        tn = T["n"]
        field = None
        for a_id in T["anc"]:
            if sem_by_id.get(a_id, {}).get("edit") is not None and a_id in by_sem:
                field = by_sem[a_id]; break
        for P in pictures + drawings:
            if lay_anc(tn, P["n"]) or backdrop(tn, P["n"]): continue
            # A text field's floating label sits on the field's own outline by design.
            if field is not None and (field["id"] in P["n"]["_anc"] or field["id"] == P["n"]["id"]): continue
            for l in T["lines"]:
                x = inter(l["ink"], P["v"])
                if empty(x) or x[2] - x[0] <= dp(OVERLAP_MIN) or x[3] - x[1] <= dp(OVERLAP_MIN): continue
                if contains(P["r"], l["ink"], dp(1)): continue  # words drawn on their own backdrop
                if area(x) < dp(2) * dp(2): continue
                # A drawing's box can be larger than what it draws (room for a glow or shadow):
                # look just above and below the words, inside the drawing's box, for anything drawn.
                if root["i"] == 0 and img is not None:
                    bands = []
                    if l["ink"][1] - P["v"][1] > dp(2):
                        bands.append([x[0], max(P["v"][1], l["ink"][1] - dp(8)), x[2], l["ink"][1] - dp(1)])
                    if P["v"][3] - l["ink"][3] > dp(2):
                        bands.append([x[0], l["ink"][3] + dp(1), x[2], min(P["v"][3], l["ink"][3] + dp(8))])
                    seen = [drawn(img, b, 6.0) for b in bands]
                    if seen and all(v is False for v in seen): continue
                add("overlap-picture", T["label"], P["label"], [l["r"], P["r"]], min(x[2] - x[0], x[3] - x[1]))
                break

    # ----- pictures on pictures -----
    for i in range(len(pictures)):
        for j in range(i + 1, len(pictures)):
            A, B = pictures[i], pictures[j]
            if lay_anc(A["n"], B["n"]): continue
            if contains(A["r"], B["r"], dp(1)) or contains(B["r"], A["r"], dp(1)): continue
            x = inter(A["v"], B["v"])
            if empty(x) or x[2] - x[0] <= dp(2) or x[3] - x[1] <= dp(2): continue
            if area(x) < 0.10 * min(area(A["r"]), area(B["r"])): continue
            add("overlap-images", A["label"], B["label"], [A["r"], B["r"]], min(x[2] - x[0], x[3] - x[1]))

    # ----- buttons on buttons -----
    for i in range(len(buttons)):
        for j in range(i + 1, len(buttons)):
            A, B = buttons[i], buttons[j]
            if A["s"]["id"] in B["anc"] or B["s"]["id"] in A["anc"]: continue
            if A["box"] is None or B["box"] is None: continue
            if contains(A["box"], B["box"], dp(1)) or contains(B["box"], A["box"], dp(1)): continue
            x = inter(inter(A["box"], A["n"]["_clip"]), inter(B["box"], B["n"]["_clip"]))
            if empty(x) or x[2] - x[0] <= dp(6) or x[3] - x[1] <= dp(6): continue
            add("overlap-buttons", A["label"], B["label"], [A["box"], B["box"]], min(x[2] - x[0], x[3] - x[1]))

    # ----- cut text -----
    for T in texts:
        tl = T["s"]["tl"]
        ell = [l for l in T["lines"] if l["ell"]]
        # Some platforms report no ellipsis per line; a paragraph set to end in «…» that ran
        # over its last allowed line was cut all the same.
        if not ell and tl.get("over") == "Ellipsis" and tl.get("oh") and T["lines"] and len(T["lines"]) >= (tl.get("max") or 10**9):
            ell = [T["lines"][-1]]
        if ell:
            add("cut-ellipsis", T["label"], "", [ell[0]["r"]], 0, "line ends in …")
        else:
            # didOverflowWidth/Height compare the widest allowed paragraph with the node, so
            # they are true for most texts; measure the lines themselves instead.
            line_h = max((l["r"][3] - l["r"][1]) for l in T["lines"])
            hidden_h = tl.get("ph", 0) - tl["size"][1]
            widest = max((l["r"][2] - l["r"][0]) for l in T["lines"]) + T.get("over_w", 0)
            if hidden_h > 2 * TEXT_SHRINK * line_h + dp(1):
                add("cut-text", T["label"], "", [T["box"]], hidden_h, "taller than its space: lines lost")
            elif widest > tl["size"][0] + dp(1):
                add("cut-text", T["label"], "", [T["box"]], widest - tl["size"][0], "wider than its space")
        n = T["n"]
        if n is not None and n.get("_clipns") is not None:
            worst, wl = 0, None
            for l in T["lines"]:
                v = inter(l["ink"], n["_clipns"])
                if empty(v): continue
                s_ = spill(n["_clipns"], l["ink"])
                if s_ > worst: worst, wl = s_, l
            if wl is not None and worst > dp(SPILL):
                add("clipped", T["label"], "", [wl["r"], n["_clipns"]], worst, "cut off by its box")

    # ----- outside the screen -----
    def outside(label, rect, n):
        if n is not None:
            if n["_alpha"] < 0.05: return
            v = inter(rect, n["_clip"])
        else:
            v = rect
        if empty(v) or empty(inter(v, R)): return  # off screen on purpose (another page)
        s_ = spill(R, v)
        if s_ > dp(SPILL): add("outside-screen", label, "", [v], s_, "sticks out of the screen")

    for T in texts:
        outside(T["label"], union([l["ink"] for l in T["lines"]]), T["n"])
    for B in buttons:
        outside(B["label"], B["r"], B["n"])
    for P in pictures:
        outside(P["label"], P["r"], P["n"])

    # ----- outside its own card, chip or button -----
    def box_of(n, s_anc):
        cur = lay.get(n["p"]) if n else None
        while cur is not None:
            for m in cur.get("m", []):
                if ("Background" in m[0] or "Border" in m[0]) and m[1] and not empty(m[1]) and area(m[1]) < 0.6 * screen_area:
                    return m[1], near_label(cur) or "box"
            s = sem_by_id.get(cur.get("s", -1))
            if s is not None and s.get("click") and area(s["r"]) < 0.6 * screen_area:
                return s["r"], "button"
            cur = lay.get(cur["p"])
        return None, None

    for T in texts:
        if T["n"] is None: continue
        box, what = box_of(T["n"], T["anc"])
        if box is None: continue
        # Only what can be seen: a line scrolled past the edge of a sliding card is not out of it
        # (a cut by a box that does not slide is reported as "clipped" above).
        ink = inter(union([l["ink"] for l in T["lines"]]), T["n"]["_clip"])
        if not empty(ink) and not empty(inter(ink, box)):
            s_ = spill(box, ink)
            if s_ > dp(SPILL): add("outside-box", T["label"], what, [ink, box], s_, "sticks out of its box")
    for B in buttons:
        if B["n"] is None: continue
        box, what = box_of(B["n"], B["anc"])
        if box is None: continue
        seen = inter(B["r"], B["n"]["_clip"])
        if not empty(seen) and not empty(inter(seen, box)):
            s_ = spill(box, seen)
            if s_ > dp(SPILL): add("outside-box", B["label"], what, [seen, box], s_, "sticks out of its box")

    # ----- line-up of siblings -----
    def align_in(ink, node):
        """How words sit in their own box: c(entred), l(eft), r(ight), or fill (box hugs them)."""
        if node is None or empty(node) or empty(ink): return None
        if (node[2] - node[0]) - (ink[2] - ink[0]) < dp(3): return "fill"
        if abs((ink[0] + ink[2]) / 2 - (node[0] + node[2]) / 2) < dp(1.5): return "c"
        if abs(ink[2] - node[2]) < dp(1.5): return "r"
        if abs(ink[0] - node[0]) < dp(1.5): return "l"
        return None

    content = {}  # layout id -> content rect (words' ink for text nodes)
    for T in texts:
        if T["n"] is not None: content[T["n"]["id"]] = (union([l["ink"] for l in T["lines"]]), T["label"], T["s"]["tl"].get("fs", 0))
    has_content = set()
    for T in texts:
        if T["n"] is not None: has_content |= set(T["n"]["_anc"]) | {T["n"]["id"]}
    for P in pictures:
        has_content |= set(P["n"]["_anc"]) | {P["n"]["id"]}
    kids = {}
    for n in layout:
        if n["id"] in has_content and n["p"] in lay:
            kids.setdefault(n["p"], []).append(n)
    for pid, cs in kids.items():
        if len(cs) < 2: continue
        items = []
        for c in cs:
            if c["_alpha"] < 0.05: continue
            r, lab, fs = content.get(c["id"], (c["r"], None, None))
            if empty(r) or empty(inter(r, R)) or empty(inter(r, c["_clip"])): continue
            if lab is None:
                lab = next((t["label"] for t in texts if t["n"] is not None and c["id"] in t["n"]["_anc"]), "") or near_label(c) or "item"
            items.append((r, lab, fs, align_in(r, c["r"]) if fs is not None else None))
        def side(a, b):
            return min(a[2], b[2]) - max(a[0], b[0]) <= 0 and min(a[3], b[3]) - max(a[1], b[1]) > 0
        def stacked(a, b):
            return min(a[3], b[3]) - max(a[1], b[1]) <= 0
        pairs_ = [(items[i][0], items[j][0]) for i in range(len(items)) for j in range(i + 1, len(items))]
        # Words that wrap onto several lines (a flow of chips): their columns mean nothing.
        mixed = any(side(a, b) for a, b in pairs_) and any(stacked(a, b) for a, b in pairs_)
        for i in range(len(items)):
            for j in range(i + 1, len(items)):
                (a, la, fa, ma), (b, lb, fb, mb) = items[i], items[j]
                ha, hb = a[3] - a[1], b[3] - b[1]
                wa, wb = a[2] - a[0], b[2] - b[0]
                # Only like with like: words of one size, or boxes of near one size. Items of
                # different sizes are placed by design, not by mistake.
                if (fa is None) != (fb is None): continue
                if fa is not None and abs(fa - fb) > 0.5: continue
                if fa is None and (max(ha, hb) > 1.15 * min(ha, hb) or max(wa, wb) > 1.6 * min(wa, wb)): continue
                vo = min(a[3], b[3]) - max(a[1], b[1])
                ho = min(a[2], b[2]) - max(a[0], b[0])
                if ho <= 0 and vo >= 0.5 * min(ha, hb):  # side by side: a row
                    d = abs((a[1] + a[3]) / 2 - (b[1] + b[3]) / 2)
                    if dp(LINEUP_MIN) < d < dp(LINEUP_MAX) and abs(a[1] - b[1]) > dp(LINEUP_MIN) and abs(a[3] - b[3]) > dp(LINEUP_MIN):
                        add("lineup-row", la, lb, [a, b], d, "centres not level")
                elif not mixed and vo <= 0 and ho >= 0.5 * min(wa, wb):  # one above the other: a column
                    # Words set in their own box (centred, or from its start) line up by that:
                    # centred with centred, start with start. Words set differently are not meant
                    # to line up, and a near miss of their ragged ends is chance.
                    # A paragraph that fills its own box, under or over a line centred in its box:
                    # set differently on purpose (a tip in a card under the centred numbers).
                    if ma and mb and ma != mb and "fill" in (ma, mb) and max(ha, hb) > 1.6 * min(ha, hb): continue
                    if ma and mb and "fill" not in (ma, mb):
                        if ma != mb: continue
                        k = {"c": None, "l": 0, "r": 2}[ma]
                        d = abs(((a[0] + a[2]) / 2 - (b[0] + b[2]) / 2) if k is None else (a[k] - b[k]))
                        if dp(LINEUP_MIN) < d < dp(LINEUP_MAX):
                            add("lineup-column", la, lb, [a, b], d, "not lined up with the words above or below")
                        continue
                    d = abs((a[0] + a[2]) / 2 - (b[0] + b[2]) / 2)
                    if dp(LINEUP_MIN) < d < dp(LINEUP_MAX) and abs(a[0] - b[0]) > dp(LINEUP_MIN) and abs(a[2] - b[2]) > dp(LINEUP_MIN):
                        add("lineup-column", la, lb, [a, b], d, "neither centred nor edge to edge")
    return out, D


# ---------- one picture ----------
def analyse(dump_path):
    with gzip.open(dump_path, "rt", encoding="utf-8") as f:
        dump = json.load(f)
    shot = dump["name"]
    findings, dens, notes = [], [], dump.get("notes", [])
    img = load_picture(dump_path, dump)
    for root in dump.get("roots", []):
        fs, D = analyse_root(root, shot, img)
        findings += fs; dens.append(D)
    return dump, findings, notes


def picture_offset(dump, w):
    root0 = dump["roots"][0] if dump.get("roots") else None
    if root0:
        tagged = [s for s in root0.get("sem", []) if s.get("tag") == "screen"]
        if tagged:
            r = tagged[0]["r"]
            if abs((r[2] - r[0]) - w) < 3: return r[0], r[1]
    return 0.0, 0.0


def load_picture(dump_path, dump):
    if Image is None: return None
    base = dump_path[: -len(".layout.json.gz")]
    for ext in (".png", ".jpg"):
        if os.path.exists(base + ext):
            im = Image.open(base + ext).convert("L")
            ox, oy = picture_offset(dump, im.width)
            return im, ox, oy
    return None


def mark(png, dump, findings, out_path, scale):
    if Image is None or not os.path.exists(png): return False
    im = Image.open(png).convert("RGB")
    ox = oy = 0.0
    root0 = dump["roots"][0] if dump.get("roots") else None
    if root0:
        tagged = [s for s in root0.get("sem", []) if s.get("tag") == "screen"]
        if tagged:
            r = tagged[0]["r"]
            if abs((r[2] - r[0]) - im.width) < 3: ox, oy = r[0], r[1]
    dr = ImageDraw.Draw(im, "RGBA")
    try:
        font = ImageFont.truetype("DejaVuSans-Bold.ttf", max(14, im.width // 40))
    except Exception:
        font = ImageFont.load_default()
    for k, f in enumerate(findings, 1):
        for i, r in enumerate(f["rects"][:2]):
            box = [r[0] - ox, r[1] - oy, r[2] - ox, r[3] - oy]
            dr.rectangle(box, outline=(255, 30, 30, 255) if i == 0 else (255, 150, 30, 230), width=3 if i == 0 else 2)
            if i == 0: dr.rectangle(box, fill=(255, 0, 0, 40))
        r = f["rects"][0]
        tx, ty = max(0, r[0] - ox), max(0, r[1] - oy - font.size - 4)
        dr.rectangle([tx, ty, tx + font.size * 1.6, ty + font.size + 4], fill=(200, 0, 0, 230))
        dr.text((tx + 3, ty + 1), str(k), fill=(255, 255, 255, 255), font=font)
    if scale != 1:
        im = im.resize((max(1, int(im.width * scale)), max(1, int(im.height * scale))))
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    im.save(out_path, "JPEG", quality=80)
    return True


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("shots")
    ap.add_argument("--part", default="")
    ap.add_argument("--out", required=True)
    ap.add_argument("--allow", default=os.path.join(os.path.dirname(__file__), "allow.txt"))
    ap.add_argument("--jpeg-scale", type=float, default=0.75)
    ap.add_argument("--max-marked", type=int, default=25, help="red-marked pictures kept per part")
    ap.add_argument("--max-marks", type=int, default=40, help="marks drawn on one picture")
    ap.add_argument("--samples", type=int, default=4, help="layouts and pictures kept as samples per part")
    a = ap.parse_args()
    rules = load_allow(a.allow)
    os.makedirs(a.out, exist_ok=True)
    results, all_notes, errors = [], set(), []
    dumps = []
    for dp_, dirs, files in os.walk(a.shots):
        if os.path.basename(dp_) == "motion": continue
        for fn in files:
            if fn.endswith(".layout.json.gz"): dumps.append(os.path.join(dp_, fn))
            elif fn.endswith(".layout-error.txt") or fn.endswith(".error.txt"):
                errors.append({"file": fn, "text": open(os.path.join(dp_, fn), encoding="utf-8", errors="replace").read()[:1500]})
    pngs = 0
    for dp_, dirs, files in os.walk(a.shots):
        pngs += sum(1 for f in files if f.endswith(".png"))
    dumps = sorted(dumps)
    if pngs == 0:
        errors.append({"file": "(none)", "text": "no pictures were drawn for this part: the render step failed, so nothing was checked"})
    from collections import Counter
    by_check, pairs = Counter(), {}
    rows = []
    for path in dumps:
        try:
            dump, findings, notes = analyse(path)
        except Exception as e:
            errors.append({"file": os.path.basename(path), "text": f"check.py: {e!r}"}); continue
        all_notes |= set(notes)
        kept, allowed_ = [], []
        for f in findings:
            r = allowed(rules, f)
            (allowed_ if r else kept).append(f if not r else dict(f, reason=r["reason"]))
        rel = os.path.relpath(os.path.dirname(path), a.shots)
        sub = "" if rel == "." else rel.replace(os.sep, "_") + "_"
        rows.append({"path": path, "dump": dump, "kept": kept, "allowed": allowed_, "sub": sub,
                     "png": path[: -len(".layout.json.gz")] + ".png"})
        for f in kept:
            by_check[f["check"]] += 1
            pair = (f["check"], f["a"], f["b"])
            if pair not in pairs: pairs[pair] = [0, dump["name"]]
            pairs[pair][0] += 1

    # Which pictures to keep marked: each new kind of problem first, so the kept pictures show
    # as many different problems as they can (big text and small phones included).
    chosen, seen = [], set()
    def sig(r): return {(f["check"], f["a"], f["b"], screen_key(r["dump"]["name"])) for f in r["kept"]}
    left = [r for r in rows if r["kept"]]
    while left and len(chosen) < a.max_marked:
        best = max(left, key=lambda r: (len(sig(r) - seen), len(r["kept"])))
        if not (sig(best) - seen) and chosen: break
        chosen.append(best); seen |= sig(best); left.remove(best)
    chosen_ids = {id(r) for r in chosen}
    clean_rows = [r for r in rows if not r["kept"]]
    step = max(1, len(clean_rows) // max(1, a.samples)) if clean_rows else 1
    sample_ids = chosen_ids | ({id(r) for r in clean_rows[::step][: a.samples]} if a.samples else set())

    show = []
    sp = os.path.join(os.path.dirname(os.path.abspath(__file__)), "showcase.txt")
    if os.path.exists(sp):
        show = [l.strip() for l in open(sp, encoding="utf-8") if l.strip() and not l.startswith("#")]
    for r in rows:
        shot, png, sub = r["dump"]["name"], r["png"], r["sub"]
        if Image is not None and os.path.exists(png) and any(fnmatch.fnmatchcase(sub + shot, g) for g in show):
            os.makedirs(os.path.join(a.out, "showcase"), exist_ok=True)
            Image.open(png).convert("RGB").save(os.path.join(a.out, "showcase", sub + shot + ".jpg"), "JPEG", quality=85)
        pic = None
        if id(r) in chosen_ids and mark(png, r["dump"], r["kept"][:a.max_marks], os.path.join(a.out, "marked", sub + shot + ".jpg"), a.jpeg_scale):
            pic = "marked/" + sub + shot + ".jpg"
        if id(r) in sample_ids:
            os.makedirs(os.path.join(a.out, "sample"), exist_ok=True)
            with open(r["path"], "rb") as src, open(os.path.join(a.out, "sample", sub + os.path.basename(r["path"])), "wb") as dst:
                dst.write(src.read())
            if Image is not None and os.path.exists(png):
                Image.open(png).convert("RGB").save(os.path.join(a.out, "sample", sub + shot + ".jpg"), "JPEG", quality=80)
        results.append({"shot": shot, "file": sub + shot, "key": screen_key(shot), "problems": r["kept"],
                        "allowed": r["allowed"], "picture": pic})
    summary = {
        "part": a.part, "pictures": pngs, "checked": len(results),
        "problems": sum(len(r["problems"]) for r in results),
        "allowed": sum(len(r["allowed"]) for r in results),
        "notes": sorted(all_notes), "errors": errors[:40],
        "unused_allow": [r["check"] + " | " + r["screen"] + " | " + r["a"] + " | " + r["b"] for r in rules if not r["used"]],
        "shots": results,
    }
    with open(os.path.join(a.out, "findings.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=1)
    print(f"{a.part}: {len(results)} pictures checked of {pngs}, {summary['problems']} problems, {summary['allowed']} allowed, {len(errors)} errors")
    for n in sorted(all_notes): print("  note:", n)
    for c, k in by_check.most_common(): print(f"  {c}: {k}")
    for (c, x, y), (k, ex) in sorted(pairs.items(), key=lambda kv: -kv[1][0])[:12]:
        print(f"  top {k}x {c}: «{x}» ↔ «{y}»  e.g. {ex}")


if __name__ == "__main__":
    main()
