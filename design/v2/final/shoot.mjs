import { createRequire } from "node:module";
import { execSync } from "node:child_process";
import { pathToFileURL, fileURLToPath } from "node:url";
import { dirname, join } from "node:path";
const root = execSync("npm root -g").toString().trim();
const { chromium } = createRequire(join(root, "playwright/package.json"))("playwright");
const here = dirname(fileURLToPath(import.meta.url)), browser = await chromium.launch(), problems = [];
for (const [name, query] of [["maintenance-light", "theme=light"], ["maintenance-dark", "theme=dark"], ["part-light", "theme=light&part=engine"]]) {
  const page = await browser.newPage({ viewport: { width: 412, height: 915 }, deviceScaleFactor: 2 });
  page.on("pageerror", e => problems.push(`${name}: ${e.message}`));
  page.on("requestfailed", r => problems.push(`failed: ${r.url()}`));
  await page.goto(`${pathToFileURL(join(here, "maintenance.html")).href}?${query}`);
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(800);
  await page.screenshot({ path: join(here, `${name}.png`) });
  console.log(name, JSON.stringify(await page.evaluate(() => ({
    overflowX: document.documentElement.scrollWidth > innerWidth,
    fonts: [...new Set([...document.fonts].filter(f => f.status === "loaded").map(f => f.family))],
    small: [...document.querySelectorAll("button,input")].filter(e => { const r = e.getBoundingClientRect(); return r.width && (r.width < 48 || r.height < 48); }).map(e => e.textContent.trim())
  }))));
  await page.close();
}
await browser.close();
console.log(problems.length ? problems.join("\n") : "no page errors");
