import { createRequire } from "node:module";
import { execSync } from "node:child_process";
import { pathToFileURL, fileURLToPath } from "node:url";
import { resolve, dirname, join } from "node:path";
import { mkdirSync, rmSync } from "node:fs";
const root = execSync("npm root -g").toString().trim();
const { chromium } = createRequire(join(root, "playwright/package.json"))("playwright");
const here = dirname(fileURLToPath(import.meta.url));
const name = process.argv[2];
const dir = resolve(here, name);
const page = f => pathToFileURL(join(dir, f)).href;
const size = { width: 412, height: 915 };
const browser = await chromium.launch();
const problems = [];
const open = async (url, extra = {}) => {
  const ctx = await browser.newContext({ viewport: size, deviceScaleFactor: 2, ...extra });
  const p = await ctx.newPage();
  p.on("pageerror", e => problems.push(`${url}: ${e.message}`));
  p.on("requestfailed", r => problems.push(`failed: ${r.url()}`));
  const cdp = await ctx.newCDPSession(p);
  await cdp.send("Emulation.setEmulatedMedia", { features: [{ name: "prefers-reduced-transparency", value: "no-preference" }, { name: "prefers-reduced-motion", value: "no-preference" }, { name: "prefers-color-scheme", value: extra.colorScheme || "light" }] });
  await p.goto(url, { waitUntil: "load" });
  await p.evaluate(() => document.fonts.ready);
  return [ctx, p];
};
const still = async (theme, screen) => {
  const [ctx, p] = await open(`${page("index.html")}?theme=${theme}&screen=${screen}`, { colorScheme: theme });
  await p.waitForTimeout(1800);
  await p.screenshot({ path: join(dir, `${screen}-${theme}.png`) });
  const info = await p.evaluate(() => ({
    reducedTransparency: matchMedia("(prefers-reduced-transparency: reduce)").matches,
    overflowX: document.documentElement.scrollWidth > innerWidth,
    fonts: [...document.fonts].filter(f => f.status === "loaded").map(f => f.family).filter((v, i, a) => a.indexOf(v) === i),
    small: [...document.querySelectorAll("button,a,input,[role=button]")].filter(e => { const r = e.getBoundingClientRect(); return r.width && r.height && (r.width < 48 || r.height < 48); }).map(e => (e.getAttribute("aria-label") || e.textContent || e.name || "").trim().slice(0, 20))
  }));
  console.log(screen, theme, JSON.stringify(info));
  await ctx.close();
};
const jobs = [];
for (const t of ["light", "dark"]) for (const s of ["home", "sheet", "fuel"]) jobs.push(() => still(t, s));
jobs.push(async () => {
  const [ctx, p] = await open(page("fonts.html"));
  await p.waitForTimeout(800);
  await p.screenshot({ path: join(dir, "fonts.png"), fullPage: true });
  await ctx.close();
});
jobs.push(async () => {
  const tmp = join(dir, ".video");
  mkdirSync(tmp, { recursive: true });
  const [ctx, p] = await open(`${page("index.html")}?theme=light&screen=home`, { deviceScaleFactor: 1, recordVideo: { dir: tmp, size } });
  await p.waitForTimeout(700);
  await p.evaluate(() => window.demo());
  await p.waitForTimeout(500);
  const v = p.video();
  await ctx.close();
  await v.saveAs(join(dir, "demo.webm"));
  rmSync(tmp, { recursive: true, force: true });
});
const run = async () => { while (jobs.length) await jobs.shift()(); };
await Promise.all([run(), run(), run()]);
await browser.close();
console.log(problems.length ? `PROBLEMS\n${problems.join("\n")}` : "no page errors");
