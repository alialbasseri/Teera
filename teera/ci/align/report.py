#!/usr/bin/env python3
"""
Puts the parts of the alignment check together (teera/ci/align/README.md):
  report.py <dir with align-<part>/findings.json> --out teera/design/align [--run URL] [--sha SHA]
Writes REPORT.md (counts per part and per screen, and the list of problems for the final
alignment pass), summary.json, and each part's red-marked pictures, clean copies and layout dumps.
"""
import argparse, glob, json, os, shutil
from collections import defaultdict

CHECK_WORDS = {
    "overlap-text": "words on words",
    "overlap-picture": "words over a picture or ornament",
    "overlap-images": "picture over picture",
    "overlap-buttons": "button over button",
    "cut-ellipsis": "line cut with …",
    "cut-text": "text does not fit",
    "clipped": "words cut off by their box",
    "outside-screen": "out of the screen",
    "outside-box": "out of its card or button",
    "lineup-row": "row not level",
    "lineup-column": "column not lined up",
}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("src")
    ap.add_argument("--out", required=True)
    ap.add_argument("--run", default="")
    ap.add_argument("--sha", default="")
    a = ap.parse_args()
    parts = []
    for f in sorted(glob.glob(os.path.join(a.src, "*", "findings.json"))):
        with open(f, encoding="utf-8") as fh: parts.append((os.path.dirname(f), json.load(fh)))
    if os.path.isdir(a.out): shutil.rmtree(a.out)
    os.makedirs(a.out)

    total = allowed = pictures = checked = 0
    by_check = defaultdict(int)
    distinct = {}  # (check, part, key, a, b) -> info
    per_part, per_screen = [], defaultdict(lambda: [0, 0, set()])
    errors, notes, unused = [], set(), set()
    for d, s in parts:
        part = s.get("part") or os.path.basename(d)
        for sub in ("marked", "sample", "showcase"):
            if os.path.isdir(os.path.join(d, sub)):
                shutil.copytree(os.path.join(d, sub), os.path.join(a.out, part, sub))
        n = s["problems"]; total += n; allowed += s["allowed"]; pictures += s["pictures"]; checked += s["checked"]
        shots_with = sum(1 for r in s["shots"] if r["problems"])
        per_part.append((part, s["checked"], s["pictures"], n, shots_with, len(s.get("errors", []))))
        errors += [dict(e, part=part) for e in s.get("errors", [])]
        notes |= set(s.get("notes", []))
        unused |= set(s.get("unused_allow", []))
        for r in s["shots"]:
            ps = per_screen[(part, r["key"])]
            ps[1] += 1
            for f in r["problems"]:
                by_check[f["check"]] += 1
                ps[0] += 1
                k = (f["check"], part, r["key"], f["a"], f["b"])
                info = distinct.setdefault(k, {"count": 0, "worst": 0, "pic": None, "shots": []})
                info["count"] += 1
                info["shots"].append(r["shot"])
                if f["dp"] >= info["worst"] or info["pic"] is None:
                    info["worst"] = max(info["worst"], f["dp"])
                    if r["picture"]: info["pic"] = f"{part}/{r['picture']}"
                ps[2].add(k)

    summary = {"problems": total, "distinct": len(distinct), "allowed": allowed, "pictures": pictures,
               "checked": checked, "by_check": dict(by_check), "sha": a.sha, "run": a.run,
               "parts": {p[0]: {"checked": p[1], "pictures": p[2], "problems": p[3]} for p in per_part}}
    with open(os.path.join(a.out, "summary.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=1)
    import gzip
    with gzip.open(os.path.join(a.out, "problems.json.gz"), "wt", encoding="utf-8") as f:
        json.dump([{"check": k[0], "part": k[1], "screen": k[2], "a": k[3], "b": k[4], **v} for k, v in
                   sorted(distinct.items(), key=lambda kv: (-kv[1]["count"], kv[0]))[:20000]], f, ensure_ascii=False)

    L = []
    L.append(f"# Teera alignment check")
    L.append("")
    L.append(f"Commit `{a.sha}`" + (f" · [run]({a.run})" if a.run else ""))
    L.append("")
    L.append(f"**{total} problems** ({len(distinct)} different ones, the rest the same problem on other sizes) "
             f"in {checked} checked pictures of {pictures}. {allowed} intended cases left out by allow.txt.")
    L.append("")
    L.append("| Kind | Count |")
    L.append("|---|---:|")
    for c in CHECK_WORDS:
        if by_check.get(c): L.append(f"| {CHECK_WORDS[c]} (`{c}`) | {by_check[c]} |")
    L.append("")
    L.append("## Per part")
    L.append("")
    L.append("| Part | Pictures checked | Problems | Pictures with problems | Errors |")
    L.append("|---|---:|---:|---:|---:|")
    for p in per_part:
        L.append(f"| {p[0]} | {p[1]} of {p[2]} | {p[3]} | {p[4]} | {p[5]} |")
    L.append("")
    L.append("## Per screen (all sizes together)")
    L.append("")
    L.append("| Part | Screen | Problems | Different | Sizes |")
    L.append("|---|---|---:|---:|---:|")
    for (part, key), (n, shots, ks) in sorted(per_screen.items(), key=lambda kv: -kv[1][0]):
        if n: L.append(f"| {part} | `{key}` | {n} | {len(ks)} | {shots} |")
    L.append("")
    L.append("## The list for the final alignment pass")
    L.append("")
    L.append("Each line is one problem; *on N* is how many pictures (sizes, languages) show it. "
             "Red box: the first item, orange box: the second.")
    L.append("")
    for i, (k, v) in enumerate(sorted(distinct.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0], -kv[1]["count"]))[:600], 1):
        check, part, key, aa, bb = k
        what = f"«{aa}»" + (f" ↔ «{bb}»" if bb else "")
        pic = f" · [picture]({v['pic']})" if v["pic"] else ""
        L.append(f"{i}. `{part}` `{key}` · {CHECK_WORDS.get(check, check)}: {what} · up to {v['worst']} dp · on {v['count']}{pic}")
    if len(distinct) > 600: L.append(f"\n… and {len(distinct) - 600} more in problems.json.gz")
    if errors:
        L.append("")
        L.append("## Pictures the check could not read")
        L.append("")
        for e in errors[:30]:
            L.append(f"- `{e['part']}` {e['file']}: {e['text'].splitlines()[0][:200] if e['text'] else ''}")
    if unused:
        L.append("")
        L.append("## allow.txt lines that matched nothing")
        L.append("")
        for u in sorted(unused): L.append(f"- `{u}`")
    if notes:
        L.append("")
        L.append("<details><summary>Reader notes</summary>\n")
        for n in sorted(notes): L.append(f"- {n}")
        L.append("\n</details>")
    with open(os.path.join(a.out, "REPORT.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(L) + "\n")
    print(f"{total} problems, {len(distinct)} distinct, {checked}/{pictures} pictures")


if __name__ == "__main__":
    main()
