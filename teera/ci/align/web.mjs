// The alignment check for the website and the admin page (alignment round, Dec 27).
// A headless Chrome opens each page at each screen size, reads where every piece of text really
// is (getClientRects), and writes the same kind of findings as check.py: text over text, text cut
// with «…», text past the screen's edge or out of the box drawn round it. A picture of each page
// goes beside its findings so webcheck.py can mark them in red.
//
//   node web.mjs <out dir> <pages.json>
// pages.json: [{"name": "site-home", "file": "/abs/path.html", "admin": "dash"?}, ...]

import fs from "node:fs";
import path from "node:path";
import puppeteer from "puppeteer-core";

const [out, list] = process.argv.slice(2);
const pages = JSON.parse(fs.readFileSync(list, "utf8"));
const SIZES = [[1920, 1080], [1366, 768], [820, 1180], [412, 915], [360, 800], [320, 568]];
const chrome = ["/usr/bin/google-chrome", "/usr/bin/google-chrome-stable", "/usr/bin/chromium", "/usr/bin/chromium-browser"]
  .find((p) => fs.existsSync(p));
fs.mkdirSync(out, { recursive: true });

// Runs inside the page. Coordinates are page pixels (the window is made as tall as the page).
function inspect() {
  const W = document.documentElement.clientWidth;
  const out = [];
  const short = (s) => (s || "").trim().replace(/\s+/g, " ").slice(0, 40);
  const shown = (el) => {
    // Inside a folded <details> (but not its <summary>), or kept from readers and eyes alike
    // (aria-hidden, as the guide's side panel while it is shut): not on the page for anyone.
    const fold = el.closest("details:not([open])");
    if (fold && !el.closest("summary")) return false;
    if (el.closest('[aria-hidden="true"]')) return false;
    if (el.checkVisibility && !el.checkVisibility({ contentVisibilityAuto: true, opacityProperty: true, visibilityProperty: true })) return false;
    for (let e = el; e && e.nodeType === 1; e = e.parentElement) {
      const cs = getComputedStyle(e);
      if (cs.display === "none" || cs.visibility === "hidden" || cs.visibility === "collapse" || parseFloat(cs.opacity) < 0.05) return false;
    }
    return true;
  };
  // What of a thing can be seen: its box cut by every ancestor that clips (a scrolling row, a card).
  const clipOf = (el) => {
    let c = [-1e9, -1e9, 1e9, 1e9];
    for (let e = el.parentElement; e && e !== document.body && e !== document.documentElement; e = e.parentElement) {
      const cs = getComputedStyle(e);
      if (/(auto|scroll|hidden|clip)/.test(cs.overflowX + " " + cs.overflowY)) {
        const b = e.getBoundingClientRect();
        c = [Math.max(c[0], b.left), Math.max(c[1], b.top), Math.min(c[2], b.right), Math.min(c[3], b.bottom)];
      }
    }
    return c;
  };
  const cut = (r, c) => [Math.max(r[0], c[0]), Math.max(r[1], c[1]), Math.min(r[2], c[2]), Math.min(r[3], c[3])];
  const empty = (r) => r[2] - r[0] < 1 || r[3] - r[1] < 1;
  const box = (el) => {
    // The nearest box drawn round a piece of text: a background, a border or a picture behind it.
    for (let e = el; e && e !== document.body && e !== document.documentElement; e = e.parentElement) {
      const cs = getComputedStyle(e);
      if (cs.position === "fixed" || cs.position === "absolute") return null; // a floating badge or tip: its own box
      const bg = cs.backgroundColor;
      const drawn = (bg && !/rgba\(.*,\s*0\)$/.test(bg) && bg !== "transparent") || cs.backgroundImage !== "none" ||
        ["Top", "Right", "Bottom", "Left"].some((s) => parseFloat(cs["border" + s + "Width"]) > 0 && cs["border" + s + "Style"] !== "none");
      if (drawn) return e;
    }
    return null;
  };

  const runs = [];
  const walk = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  while (walk.nextNode()) {
    const n = walk.currentNode;
    const text = short(n.textContent);
    if (!text) continue;
    const el = n.parentElement;
    if (!el || ["SCRIPT", "STYLE", "NOSCRIPT", "OPTION", "TEMPLATE", "TITLE"].includes(el.tagName) || !shown(el)) continue;
    const range = document.createRange();
    range.selectNodeContents(n);
    const clip = clipOf(el);
    // A tall display font reports a text box much taller than its line (Aref Ruqaa's «طيرة»):
    // the line itself is what the block gives it, so the box is cut to the block's height.
    let blk = el;
    while (blk && blk !== document.body && /^inline/.test(getComputedStyle(blk).display)) blk = blk.parentElement;
    const bb = blk ? blk.getBoundingClientRect() : null;
    for (const q of range.getClientRects()) {
      const r = [q.left + scrollX, q.top + scrollY, q.right + scrollX, q.bottom + scrollY];
      if (bb) { r[1] = Math.max(r[1], bb.top + scrollY); r[3] = Math.min(r[3], bb.bottom + scrollY); }
      if (empty(r)) continue;
      const v = cut(r, clip);
      if (empty(v)) continue; // scrolled or clipped out of sight
      runs.push({ el, r, v, text, clipped: v[0] > r[0] + 1 || v[2] < r[2] - 1 });
    }
  }
  const add = (check, a, b, rects, amount, msg) => out.push({ check, a, b, rects: rects.map((r) => r.map((x) => Math.round(x * 10) / 10)), dp: Math.round(amount * 10) / 10, msg: msg || "" });

  // The page itself scrolling sideways means something sticks out past the screen.
  const sw = document.documentElement.scrollWidth;
  if (sw > W + 1) {
    // The thing that sticks out furthest, seen or not (a hidden thing can still widen the page).
    // A right-to-left page widens to the left as well, by anything left of its edge.
    let widest = null, over = 1;
    for (const e of document.body.querySelectorAll("*")) {
      const b = e.getBoundingClientRect();
      // What a scrolling or clipping box holds past the edge does not widen the page.
      const c = clipOf(e);
      const o = Math.max(Math.min(b.right, c[2]) - W, -Math.max(b.left, c[0]));
      if (b.width > 0 && o > over) { widest = e; over = o; }
    }
    const b = widest ? widest.getBoundingClientRect() : { left: 0, top: 0, right: sw, bottom: 10 };
    const who = widest ? (widest.tagName.toLowerCase() + (widest.id ? "#" + widest.id : "") + (typeof widest.className === "string" && widest.className ? "." + widest.className.trim().split(/\s+/).join(".") : "") + " " + short(widest.innerText || "")) : "page";
    add("outside-screen", "page:" + short(who), "", [[b.left, b.top, b.right, b.bottom]], sw - W, "the page scrolls sideways");
  }
  for (const u of runs) {
    if (u.v[0] >= W || u.v[2] <= 0) continue; // wholly off the screen on purpose (a drawer, another slide)
    if (u.v[2] > W + 1.5 || u.v[0] < -1.5) add("outside-screen", u.text, "", [u.v], Math.max(u.v[2] - W, -u.v[0]));
  }
  // Text cut with «…» (or cut short by its own box).
  for (const el of document.body.querySelectorAll("*")) {
    if (!shown(el) || !el.textContent.trim() || el.children.length > 3) continue;
    const cs = getComputedStyle(el);
    if (cs.textOverflow === "ellipsis" && el.scrollWidth > el.clientWidth + 1 && /(hidden|clip)/.test(cs.overflowX)) {
      const b = el.getBoundingClientRect();
      add("cut-text", short(el.innerText), "", [[b.left + scrollX, b.top + scrollY, b.right + scrollX, b.bottom + scrollY]], el.scrollWidth - el.clientWidth, "ends in «…»");
    }
  }
  for (const u of runs) if (u.clipped && !/(auto|scroll)/.test(getComputedStyle(u.el).overflowX)) {
    // Cut by a box that does not scroll: the words stop part way.
    let scrolls = false;
    for (let e = u.el.parentElement; e && e !== document.body; e = e.parentElement) if (/(auto|scroll)/.test(getComputedStyle(e).overflowX)) { scrolls = true; break; }
    if (!scrolls) add("cut-text", u.text, "", [u.r], (u.r[2] - u.r[0]) - (u.v[2] - u.v[0]), "cut by its box");
  }
  // Text over text.
  for (let i = runs.length - 1; i >= 0; i--) if (runs[i].v[0] >= W || runs[i].v[2] <= 0) runs.splice(i, 1);
  runs.sort((p, q) => p.v[1] - q.v[1]);
  for (let i = 0; i < runs.length; i++) {
    const p = runs[i];
    for (let j = i + 1; j < runs.length && runs[j].v[1] < p.v[3]; j++) {
      const q = runs[j];
      if (p.el === q.el || p.el.contains(q.el) || q.el.contains(p.el)) continue;
      const w = Math.min(p.v[2], q.v[2]) - Math.max(p.v[0], q.v[0]);
      const h = Math.min(p.v[3], q.v[3]) - Math.max(p.v[1], q.v[1]);
      // Line boxes of lines one under the other touch by a pixel or two; words over words go further.
      if (w > 1 && h > Math.min(4, 0.25 * Math.min(p.v[3] - p.v[1], q.v[3] - q.v[1]))) add("overlap-text", p.text, q.text, [p.v, q.v], Math.min(w, h));
    }
  }
  // Text out of the box drawn round it.
  const seen = new Set();
  for (const u of runs) {
    const b = box(u.el);
    if (!b) continue;
    const q = b.getBoundingClientRect();
    const r = [q.left + scrollX, q.top + scrollY, q.right + scrollX, q.bottom + scrollY];
    const over = Math.max(r[0] - u.v[0], r[1] - u.v[1], u.v[2] - r[2], u.v[3] - r[3]);
    const key = u.text + "|" + short(b.className || b.tagName);
    if (over > 1.5 && !seen.has(key)) { seen.add(key); add("outside-box", u.text, "box:" + short(b.id || b.className || b.tagName), [u.v, r], over); }
  }
  return out;
}

const browser = await puppeteer.launch({ executablePath: chrome, headless: true, args: ["--no-sandbox", "--disable-gpu", "--hide-scrollbars", "--font-render-hinting=none"] });
let shots = 0;
for (const p of pages) {
  for (const [w, h] of SIZES) {
    const tab = await browser.newPage();
    try {
      await tab.setViewport({ width: w, height: h, deviceScaleFactor: 1 });
      await tab.evaluateOnNewDocument((admin) => {
        try { if (admin) sessionStorage.setItem("teera-admin-page", admin); } catch (e) {}
        // Pages that ask the server get nothing back here; they draw what they have.
      }, p.admin || "");
      await tab.goto("file://" + p.file, { waitUntil: "load", timeout: 30000 });
      await tab.addStyleTag({ content: "*{animation:none!important;transition:none!important;caret-color:transparent!important}" });
      await new Promise((r) => setTimeout(r, 800));
      // As tall as the page, so nothing is out of sight below and the picture shows all of it.
      const tall = Math.min(16000, await tab.evaluate(() => Math.max(document.documentElement.scrollHeight, document.body.scrollHeight)));
      if (tall > h) { await tab.setViewport({ width: w, height: tall, deviceScaleFactor: 1 }); await new Promise((r) => setTimeout(r, 300)); }
      const findings = await tab.evaluate(inspect);
      const name = `${p.name}-${w}x${h}`;
      await tab.screenshot({ path: path.join(out, name + ".png") });
      fs.writeFileSync(path.join(out, name + ".web.json"), JSON.stringify({ name, width: w, height: h, findings }));
      shots++;
      console.log(`${name}: ${findings.length}`);
    } catch (e) {
      fs.writeFileSync(path.join(out, `${p.name}-${w}x${h}.error.txt`), String(e && e.stack || e));
      console.log(`${p.name}-${w}x${h}: error ${e}`);
    } finally {
      await tab.close();
    }
  }
}
await browser.close();
console.log(`${shots} pictures`);
