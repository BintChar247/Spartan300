// Renders the web app's icons from the same shield the app draws. Needs Playwright:
//   node tools/gen_web_icons.mjs
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync } from 'node:fs';
const { chromium } = createRequire(import.meta.url)('playwright');

const web = new URL('../web/app/', import.meta.url);
const inline = (name) => readFileSync(new URL(`js/${name}`, web), 'utf8').replace(/^import .*$/gm, '').replace(/^export /gm, '');
const browser = await chromium.launch();
const page = await browser.newPage();
await page.addScriptTag({ content: `${inline('animations.js')}\n${inline('figure.js')}\nwindow.drawShield = drawShield;` });
for (const size of [180, 192, 512]) {
  const data = await page.evaluate((s) => {
    const c = Object.assign(document.createElement('canvas'), { width: s, height: s });
    const g = c.getContext('2d');
    g.fillStyle = '#080808';
    g.fillRect(0, 0, s, s);
    g.translate(s * 0.1, s * 0.1); // inside the safe zone when the phone rounds the corners
    drawShield(g, s * 0.8);
    return c.toDataURL('image/png').split(',')[1];
  }, size);
  writeFileSync(new URL(`icons/icon-${size}.png`, web), Buffer.from(data, 'base64'));
}
await browser.close();
