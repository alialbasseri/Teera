#!/usr/bin/env python3
"""The website's and admin page's findings (web.mjs) in the same report as the game's (check.py).

  webcheck.py <dir with *.web.json and *.png> --part web --out <dir> [--allow allow.txt]
"""
import argparse, glob, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check  # noqa: E402  (mark, allow-list)


def key(name):
    return re.sub(r"-\d+x\d+$", "-*", name)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("shots")
    ap.add_argument("--part", default="web")
    ap.add_argument("--out", required=True)
    ap.add_argument("--allow", default=os.path.join(os.path.dirname(__file__), "allow.txt"))
    ap.add_argument("--max-marked", type=int, default=25)
    a = ap.parse_args()
    rules = check.load_allow(a.allow)
    os.makedirs(a.out, exist_ok=True)
    rows, errors = [], []
    for f in sorted(glob.glob(os.path.join(a.shots, "*.error.txt"))):
        errors.append({"file": os.path.basename(f), "text": open(f, encoding="utf-8", errors="replace").read()[:1500]})
    for path in sorted(glob.glob(os.path.join(a.shots, "*.web.json"))):
        d = json.load(open(path, encoding="utf-8"))
        kept, allowed = [], []
        for f in d["findings"]:
            f = dict(f, shot=d["name"], root=0)
            r = check.allowed(rules, f)
            (allowed if r else kept).append(f if not r else dict(f, reason=r["reason"]))
        rows.append({"name": d["name"], "kept": kept, "allowed": allowed, "png": path[: -len(".web.json")] + ".png"})
    chosen, seen = [], set()
    left = [r for r in rows if r["kept"]]
    sig = lambda r: {(f["check"], f["a"], f["b"], key(r["name"])) for f in r["kept"]}
    while left and len(chosen) < a.max_marked:
        best = max(left, key=lambda r: (len(sig(r) - seen), len(r["kept"])))
        if not (sig(best) - seen) and chosen: break
        chosen.append(best); seen |= sig(best); left.remove(best)
    results = []
    for r in rows:
        pic = None
        if r in chosen and check.mark(r["png"], {"roots": []}, r["kept"][:40], os.path.join(a.out, "marked", r["name"] + ".jpg"), 0.6):
            pic = "marked/" + r["name"] + ".jpg"
        results.append({"shot": r["name"], "file": r["name"], "key": key(r["name"]), "problems": r["kept"], "allowed": r["allowed"], "picture": pic})
    # A few clean pages as samples, so a look shows what was checked.
    clean = [r for r in rows if not r["kept"]]
    if check.Image is not None:
        os.makedirs(os.path.join(a.out, "sample"), exist_ok=True)
        for r in clean[:: max(1, len(clean) // 4)][:4]:
            if os.path.exists(r["png"]):
                im = check.Image.open(r["png"]).convert("RGB")
                im.thumbnail((900, 4000))
                im.save(os.path.join(a.out, "sample", r["name"] + ".jpg"), "JPEG", quality=75)
    summary = {
        "part": a.part, "pictures": len(rows), "checked": len(results),
        "problems": sum(len(r["problems"]) for r in results),
        "allowed": sum(len(r["allowed"]) for r in results),
        "notes": [], "errors": errors[:40],
        "unused_allow": [],
        "shots": results,
    }
    with open(os.path.join(a.out, "findings.json"), "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=1)
    print(f"{a.part}: {len(results)} pages checked, {summary['problems']} problems, {summary['allowed']} allowed, {len(errors)} errors")
    from collections import Counter
    for (c, x, y), k in Counter((f["check"], f["a"], f["b"]) for r in results for f in r["problems"]).most_common(15):
        print(f"  {k}x {c}: «{x}» ↔ «{y}»")


if __name__ == "__main__":
    main()
