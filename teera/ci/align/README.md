# Teera alignment check

An automatic check of every render picture, so overlaps, cut words and items out of place are
caught by the machine before anyone looks (Ali, Dec 26). It does not guess from pixels: each
render test writes, beside its picture, where every word, button and picture really is, read out
of Compose's own layout and semantics trees (`desktop/src/test/kotlin/com/teera/app/LayoutDump.kt`).

## What it finds

| Check | What it means |
|---|---|
| `overlap-text` | two words or lines on top of each other |
| `overlap-picture` | words over a picture, icon or drawn ornament they do not sit inside (the «فريقك» over the rose) |
| `overlap-images` | two pictures partly over each other |
| `overlap-buttons` | two buttons partly over each other |
| `cut-ellipsis` | a line cut short with … |
| `cut-text` | a text that does not fit (lines lost, or too wide) |
| `clipped` | words cut off by the box they are in (scrolling does not count) |
| `outside-screen` | anything sticking out of the screen |
| `outside-box` | words or a button sticking out of their card, chip or button |
| `lineup-row` / `lineup-column` | items in one row or column a little off (1.5 to 8 dp): a mistake, not a choice |

How it keeps false alarms out: things composed but not placed (a pager's next page) are left out;
a text whose letters are not on the picture (one flat colour there) is left out; a drawing counts
only where the picture shows something drawn just above or below the words inside its box; the
dominoes and cups drawn under the whole screen are backdrop, not overlap; scrolling never counts
as cutting; line-up compares only items of one kind and size, and never chips that wrap.

Tolerances are at the top of `check.py`. Intended cases go in `allow.txt`, one per line with a reason.

## How it runs

`.github/workflows/teera-align.yml` (push to `claude/project-thread-ab2gsx` or an `align-*` branch,
or "Run workflow"): one job per render part, in parallel:

1. `:desktop:test --tests <part> -Pteera.audit=1`: the pictures and their `*.layout.json.gz`.
   `AlignSweep` adds the main screens (home, missions, league, shop, profile, friends, ranking,
   rules, tutorial, the friends' room alone and full, the table) on 12 sizes, in Arabic, Sorani,
   Badini and English, at normal text and at 130 % text.
2. `check.py` per part: `findings.json`, red-marked copies of the pictures with problems
   (red box: first item, orange: the second, numbered as in the report), clean copies, the dumps.
3. `report.py`: `teera/design/align/REPORT.md` (counts per part and screen, and the list for the
   final alignment pass), `summary.json`, `problems.json`, committed to the branch. The run fails
   while any problem is left.

Run the checks again on the committed dumps without rendering (after changing a rule or allow.txt):

```bash
cd teera
for d in design/align/*/layout; do p=$(basename $(dirname $d)); python3 ci/align/check.py $d --part $p --out /tmp/re/$p; done
python3 ci/align/report.py /tmp/re --out /tmp/re-report
```
(The red marks need the clean pictures, which are kept only for pictures with problems.)

To check one item branch: take `LayoutDump.kt`, `AlignSweep.kt`, the `auditWrite` lines in the render
tests, the three `systemProperty` lines in `desktop/build.gradle.kts`, `teera/ci/align/` and the
workflow, and push to an `align-*` branch.

The web page and the admin page are HTML, not Compose; they are not in this check yet.
