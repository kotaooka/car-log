import { createRequire } from "node:module";
import { execSync } from "node:child_process";
import { pathToFileURL, fileURLToPath } from "node:url";
import { dirname, join } from "node:path";
const { chromium } = createRequire(join(execSync("npm root -g").toString().trim(), "playwright/package.json"))("playwright");
const here = dirname(fileURLToPath(import.meta.url)), browser = await chromium.launch();
await Promise.all([["a", "light"], ["a", "dark"], ["b", "light"], ["b", "dark"], ["c", "light"], ["c", "dark"], ["b", "light", "&raw=1"]].map(async ([v, t, more = ""]) => {
  const page = await browser.newPage({ viewport: { width: 412, height: 915 }, deviceScaleFactor: 2 });
  page.on("pageerror", e => console.log(v, t, e.message));
  await page.goto(`${pathToFileURL(join(here, "mock.html")).href}?v=${v}&t=${t}${more}`);
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(400);
  await page.screenshot({ path: join(here, `${v}-${t}${more && "-neighbor"}.png`) });
}));
await browser.close();
