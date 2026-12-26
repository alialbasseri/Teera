// Item 17 in a real browser (Chromium): the edge pill, F11, the choice kept after a reload,
// and back to full screen on the first key. Pictures and a log in $OUT.
import { chromium } from 'playwright';
import fs from 'node:fs';

const out = process.env.OUT || 'web-shots';
fs.mkdirSync(out, { recursive: true });
const lines = [];
const log = (s) => { console.log(s); lines.push(s); };
// WebGL through SwiftShader: the game draws on a WebGL canvas, and the machine has no graphics card.
const browser = await chromium.launch({ headless: true, args: ['--window-size=1280,800', '--enable-unsafe-swiftshader', '--use-angle=swiftshader', '--ignore-gpu-blocklist'] });
const page = await browser.newPage({ viewport: { width: 1280, height: 800 } });
const full = () => page.evaluate(() => !!document.fullscreenElement);
const kept = () => page.evaluate(() => localStorage.getItem('teera.fullScreen'));
const ready = async () => {
  await page.waitForFunction(() => !document.getElementById('loading'), null, { timeout: 120000 });
  await page.waitForTimeout(8000);
  // The first-open sign-in card: «أنا جديد، بعدين» sits under the three buttons.
};
let ok = true;
const expect = (what, cond) => { log(`${cond ? 'OK  ' : 'FAIL'} ${what}`); if (!cond) ok = false; };

await page.goto('http://localhost:8080/index.html');
await ready();
await page.screenshot({ path: `${out}/web-0-first-open.png` });
// The first-open sign-in card: «أنا جديد، بعدين».
await page.mouse.click(640, 534); await page.waitForTimeout(1500);
expect('the browser offers full screen', await page.evaluate(() => document.fullscreenEnabled));
await page.screenshot({ path: `${out}/web-1-open.png` });

await page.mouse.move(640, 2); await page.waitForTimeout(900);
await page.screenshot({ path: `${out}/web-2-mouse-at-top-edge.png` });
await page.mouse.move(640, 500); await page.waitForTimeout(1800);
await page.screenshot({ path: `${out}/web-3-mouse-away.png` });

await page.keyboard.press('F11'); await page.waitForTimeout(1200);
expect('F11 fills the screen', await full());
expect('the choice is kept (on)', (await kept()) === 'true');
await page.mouse.move(640, 2); await page.waitForTimeout(900);
await page.screenshot({ path: `${out}/web-4-full-screen-pill.png` });

await page.reload(); await ready();
expect('after a reload the browser waits for a tap or key (its own rule)', !(await full()));
await page.keyboard.press('Shift'); await page.waitForTimeout(1200);
expect('the first key brings full screen back', await full());
await page.screenshot({ path: `${out}/web-5-back-after-first-key.png` });

await page.evaluate(() => document.exitFullscreen()); await page.waitForTimeout(800);
expect('leaving it (Esc) is kept as off', (await kept()) === 'false');
await page.reload(); await ready();
await page.keyboard.press('Shift'); await page.waitForTimeout(1000);
expect('off stays off after a reload', !(await full()));

await page.mouse.move(640, 2); await page.waitForTimeout(900);
await page.mouse.click(640, 22); await page.waitForTimeout(1200);
expect('a click on the pill fills the screen', await full());
await page.screenshot({ path: `${out}/web-6-after-pill-click.png` });

// A phone's browser: no hover, so no pill; the profile's line and the table's menu are its way.
const phone = await browser.newContext({ viewport: { width: 393, height: 852 }, hasTouch: true, isMobile: true, deviceScaleFactor: 2 });
const p2 = await phone.newPage();
await p2.goto('http://localhost:8080/index.html');
await p2.waitForFunction(() => !document.getElementById('loading'), null, { timeout: 120000 });
await p2.waitForTimeout(6000);
expect('a phone browser counts as touch (hover: none)', await p2.evaluate(() => matchMedia('(hover: none)').matches));
await p2.screenshot({ path: `${out}/web-7-phone-browser.png` });

fs.writeFileSync(`${out}/web-log.txt`, lines.join('\n') + '\n');
await browser.close();
process.exit(ok ? 0 : 1);
