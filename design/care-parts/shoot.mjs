import { createRequire } from "node:module";
import { execSync } from "node:child_process";
import { pathToFileURL, fileURLToPath } from "node:url";
import { dirname, join } from "node:path";
const { chromium } = createRequire(join(execSync("npm root -g").toString().trim(), "playwright/package.json"))("playwright");
const here = dirname(fileURLToPath(import.meta.url)), browser = await chromium.launch(), shots = ["dark", "light"].flatMap(t => [...["a", "b"].flatMap(v => ["tire", "oilfilter", "battery", "oil"].map(p => [v, p, t])), ["top", "top", t]]);
await Promise.all(shots.map(async ([v, p, t]) => {
  const page = await browser.newPage({ viewport: { width: 412, height: 892 }, deviceScaleFactor: 1.5 });
  page.on("pageerror", e => console.log(v, p, t, e.message));
  await page.goto(`${pathToFileURL(join(here, "mock.html")).href}?v=${v}&p=${p}&t=${t}`);
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(300);
  await page.screenshot({ path: join(process.argv[2], `${v}-${p}-${t}.png`) });
}));
await browser.close();
