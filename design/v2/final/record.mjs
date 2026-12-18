import { createRequire } from "node:module";
import { execSync } from "node:child_process";
import { pathToFileURL, fileURLToPath } from "node:url";
import { dirname, join } from "node:path";
const root = execSync("npm root -g").toString().trim();
const { chromium } = createRequire(join(root, "playwright/package.json"))("playwright");
const here = dirname(fileURLToPath(import.meta.url)), size = { width: 412, height: 915 };
const browser = await chromium.launch(), problems = [];
const context = await browser.newContext({ viewport: size, recordVideo: { dir: join(here, ".video"), size }, reducedMotion: "no-preference" });
const page = await context.newPage();
page.on("pageerror", e => problems.push(e.message));
const wait = ms => page.waitForTimeout(ms);
await page.goto(`${pathToFileURL(join(here, "home.html")).href}?theme=light`);
await page.evaluate(() => document.fonts.ready);
await wait(1200);
await page.mouse.move(206, 775); await page.mouse.down();
for (let i = 1; i <= 40; i++) { await page.mouse.move(206, 775 - i * 8); await wait(28); }
await page.mouse.up(); await wait(2200);
await page.locator("[data-do=close]").click(); await wait(1300);
await page.locator("[data-do=maintenance]").click(); await wait(1300);
const seen = [];
for (const part of ["engine", "tire", "cabin"]) {
  await page.locator(`.call[data-p=${part}]`).click(); await wait(2100);
  seen.push(await page.evaluate(() => [...document.querySelectorAll("#photo img")].filter(e => getComputedStyle(e).visibility === "visible" && e.parentElement.style.display !== "none").map(e => e.getAttribute("src"))));
  await page.locator("#back").click(); await wait(900);
}
await page.locator("#back").click(); await wait(900);
console.log(JSON.stringify(seen), page.url().split("/").pop(), problems.length ? problems : "no page errors");
const video = page.video();
await context.close();
await video.saveAs(join(here, "demo.webm"));
await video.delete();
await browser.close();
