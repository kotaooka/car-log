const root = document.documentElement;
const $ = (id) => document.getElementById(id);
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const part = (v, a, b) => clamp((v - a) / (b - a));
const ease = (t) => t * t * (3 - 2 * t);
const mix = (a, b, t) => a + (b - a) * t;
const store = {
  get(key) { try { return localStorage.getItem(key); } catch { return null; } },
  set(key, value) { try { value ? localStorage.setItem(key, value) : localStorage.removeItem(key); } catch { return; } },
};

const BRAND = ["#1b57cc", "#85acff", "#07152f"];
const PAINTS = [
  ["white", "ホワイト", [1.24, 1.25, 1.27], [1.05, 1.06, 1.08], "#f3f5f7", BRAND],
  ["silver", "シルバー", [0.8, 0.83, 0.86], [0.6, 0.63, 0.66], "#b4bbc2", BRAND],
  ["gray", "グレー", [0.27, 0.3, 0.33], [0.26, 0.29, 0.32], "#555d66", BRAND],
  ["black", "ブラック", [0.03, 0.035, 0.045], [0.03, 0.04, 0.05], "#15181c", BRAND],
  ["navy", "ネイビー", [0.04, 0.13, 0.36], [0.02, 0.12, 0.36], "#1a2f6b", ["#2a4596", "#a3b5f7", "#0b1433"]],
  ["blue", "ブルー", [0.03, 0.31, 0.8], [0, 0.27, 0.72], "#1b57cc", BRAND],
  ["green", "グリーン", [0.03, 0.36, 0.22], [0, 0.31, 0.18], "#0e6b46", ["#0e6b46", "#62cf9b", "#04200f"]],
  ["brown", "ブラウン", [0.46, 0.29, 0.19], [0.42, 0.25, 0.15], "#7d4a29", ["#7d4a29", "#e0ac86", "#2a1406"]],
  ["red", "レッド", [0.82, 0.04, 0.06], [0.72, 0, 0.02], "#c4142b", ["#b4162b", "#ff736e", "#34040a"]],
  ["yellow", "イエロー", [1.14, 0.85, 0.08], [1.1, 0.76, 0.04], "#f5c426", ["#745600", "#f4ce52", "#261b00"]],
].map(([id, name, light, dark, chip, tone]) => ({ id, name, light, dark, chip, tone }));
let paint = PAINTS.find((p) => p.id === store.get("car-log-paint")) || PAINTS.find((p) => p.id === "blue");

const darkQuery = matchMedia("(prefers-color-scheme: dark)");
const calm = matchMedia("(prefers-reduced-motion: reduce)");
const isDark = () => (root.dataset.theme ? root.dataset.theme === "dark" : darkQuery.matches);

const files = new Map();
const fetchImage = (src) => new Promise((resolve, reject) => {
  const image = new Image();
  image.onload = () => resolve(image);
  image.onerror = () => reject(new Error(src));
  image.src = src;
});
const pause = (ms) => new Promise((done) => setTimeout(done, ms));
function file(name) {
  const src = `img/${isDark() ? "d" : "l"}/${name}.webp`;
  if (!files.has(src)) {
    const job = fetchImage(src).catch(() => pause(600).then(() => fetchImage(src)));
    job.catch(() => files.delete(src));
    files.set(src, job);
  }
  return files.get(src);
}

async function painted(name) {
  const [r, gr, b] = isDark() ? paint.dark : paint.light;
  const [base, glow] = await Promise.all([file(name), file(`${name}g`)]);
  const w = base.naturalWidth, h = base.naturalHeight, out = document.createElement("canvas");
  out.width = w;
  out.height = h;
  const g = out.getContext("2d", { willReadFrequently: true });
  g.drawImage(glow, 0, 0, w, h);
  const light = g.getImageData(0, 0, w, h).data;
  g.clearRect(0, 0, w, h);
  g.drawImage(base, 0, 0);
  const image = g.getImageData(0, 0, w, h), px = image.data;
  for (let i = 0; i < px.length; i += 4) {
    const v = light[i];
    if (v < 3 || !px[i + 3]) continue;
    const k = (v * 255) / px[i + 3];
    px[i] += k * r;
    px[i + 1] += k * gr;
    px[i + 2] += k * b;
  }
  g.putImageData(image, 0, 0);
  return out;
}

const quiet = (job) => job.catch(() => undefined);
const COUNT = 18;
let frames = [], turn = 0;
async function loadFrames() {
  const mine = ++turn, next = [], first = await painted("t00");
  if (mine !== turn) return;
  next[0] = first;
  frames = next;
  shown = null;
  wake();
  $("car").classList.add("ready");
  if (!root.classList.contains("live")) return;
  const order = [...Array(COUNT - 1).keys()].map((i) => i + 1).sort((a, b) => (a % 4 ? 1 : 0) - (b % 4 ? 1 : 0) || a - b);
  for (const i of order) {
    const image = await quiet(painted(`t${String(i).padStart(2, "0")}`));
    if (mine !== turn) return;
    if (image) next[i] = image;
    wake();
    await pause(0);
  }
}
function frame(i) {
  for (let d = 0; d < COUNT; d++) {
    if (frames[i - d]) return frames[i - d];
    if (frames[i + d]) return frames[i + d];
  }
  return null;
}

const smooth = (points) => {
  const at = (i) => points[clamp(i, 0, points.length - 1)], out = [];
  for (let i = 0; i < points.length - 1; i++) {
    const [a, b, c, d] = [at(i - 1), at(i), at(i + 1), at(i + 2)];
    for (let s = 0; s < 24; s++) {
      const t = s / 24, q = (k) => 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t ** 3);
      out.push([q(0), q(1)]);
    }
  }
  out.push(points.at(-1));
  return out;
};
const trace = (points, close) => {
  const path = new Path2D();
  points.forEach(([x, y], i) => (i ? path.lineTo(x, y) : path.moveTo(x, y)));
  if (close) path.closePath();
  return path;
};
const ROUTE = smooth([[0, 0], [260, 20], [470, 150], [560, 400], [760, 560], [1060, 560], [1290, 690], [1350, 960], [1560, 1130], [1880, 1110], [2100, 1230], [2170, 1480]]);
const LENGTHS = [0];
for (let i = 1; i < ROUTE.length; i++) LENGTHS.push(LENGTHS[i - 1] + Math.hypot(ROUTE[i][0] - ROUTE[i - 1][0], ROUTE[i][1] - ROUTE[i - 1][1]));
const TOTAL = LENGTHS.at(-1);
const along = (d) => {
  const s = clamp(d, 0, TOTAL), i = Math.max(1, LENGTHS.findIndex((l) => l >= s));
  const t = (s - LENGTHS[i - 1]) / (LENGTHS[i] - LENGTHS[i - 1]);
  return [mix(ROUTE[i - 1][0], ROUTE[i][0], t), mix(ROUTE[i - 1][1], ROUTE[i][1], t)];
};
const MAP = (() => {
  let seed = 7;
  const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  const minor = new Path2D(), major = [], lo = -1500, hi = 3700;
  const bend = (x, y) => [x + 46 * Math.sin(y / 430) + 24 * Math.sin(x / 290), y + 52 * Math.sin(x / 510) + 20 * Math.sin(y / 240)];
  const line = (path, from, to, fixed, flip) => {
    for (let s = from; s <= to; s += 60) {
      const [x, y] = flip ? bend(fixed, s) : bend(s, fixed);
      s === from ? path.moveTo(x, y) : path.lineTo(x, y);
    }
  };
  for (let v = lo; v < hi; v += 128 + rnd() * 54) for (const flip of [false, true]) for (let s = lo; s < hi; ) {
    const run = 360 + Math.floor(rnd() * 14) * 60;
    if (rnd() > 0.2) line(minor, s, s + run, v + (flip ? 40 : 0), flip);
    s += run;
  }
  for (const [v, flip] of [[-560, false], [1330, false], [2300, false], [-640, true], [980, true], [2560, true]]) {
    const path = new Path2D();
    line(path, lo, hi, v, flip);
    major.push(path);
  }
  const bank = smooth([[-1600, 900], [-900, 820], [-380, 1010], [60, 1290], [420, 1400], [740, 1620], [980, 2050], [1300, 2380], [1900, 2520], [2600, 2900], [3800, 3000]]);
  const water = trace([...bank, [3800, 4200], [-1600, 4200]], true);
  const river = trace(smooth([[1500, -1600], [1430, -900], [1620, -320], [1960, 120], [2420, 330], [3000, 300], [3800, 520]]));
  const parks = [[[120, -420], [420, -470], [520, -250], [330, -120], [110, -180]], [[820, 720], [1130, 730], [1150, 980], [900, 1040], [770, 900]], [[1700, 700], [2010, 640], [2100, 900], [1800, 960]], [[-620, 160], [-260, 120], [-190, 420], [-520, 520]]].map((p) => trace(p, true));
  return { minor, major, water, river, parks, route: trace(ROUTE) };
})();

const stage = $("stage"), pin = stage.querySelector(".pin"), map = $("map"), ink = map.getContext("2d"), shot = $("shot"), brush = shot.getContext("2d"), car = $("car");
const hero = $("hero"), paints = $("paints"), trip = $("trip"), steps = [...$("steps").children], odo = $("odo");
const colors = {};
let view = {}, shown = null, now = 0, goal = 0, ticking = false;

function readColors() {
  const css = getComputedStyle(root);
  for (const k of ["land", "park", "water", "minor", "major", "casing", "accent"]) colors[k] = css.getPropertyValue(`--${k}`).trim();
}

function measure() {
  const w = pin.clientWidth, h = root.classList.contains("live") ? pin.clientHeight : Math.max(innerHeight, 620), narrow = w <= 900;
  const size = narrow ? Math.min(w * 1.22, h * 0.72, 760) : Math.min(w * 0.6, h * 1.08, 1060);
  const cx = narrow ? w * 0.5 : w * 0.71, cy = narrow ? h * 0.665 : h * 0.55;
  const reach = Math.hypot(Math.max(cx, w - cx), Math.max(cy, h - cy)) * 1.28;
  const side = Math.round(reach * 2), dpr = Math.min(devicePixelRatio || 1, 1.5, 2400 / side);
  view = { size, cx, cy, side, dpr, narrow, zoom: narrow ? 0.8 : 1.12 };
  map.width = map.height = Math.round(side * dpr);
  map.style.width = map.style.height = `${side}px`;
  map.style.display = "block";
  map.style.left = `${cx - side / 2}px`;
  map.style.top = `${cy - side / 2}px`;
  root.style.setProperty("--size", `${size}px`);
  root.style.setProperty("--cx", `${cx}px`);
}

const NOSE = (52 * Math.PI) / 180;
function drawMap(d) {
  const { side, dpr, zoom } = view, [x, y] = along(d), a = along(d - 70), b = along(d + 70);
  ink.setTransform(dpr, 0, 0, dpr, 0, 0);
  ink.fillStyle = colors.land;
  ink.fillRect(0, 0, side, side);
  ink.translate(side / 2, side / 2);
  ink.rotate(NOSE - Math.atan2(b[1] - a[1], b[0] - a[0]));
  ink.scale(zoom, zoom);
  ink.translate(-x, -y);
  ink.lineCap = ink.lineJoin = "round";
  const stroke = (path, color, width) => { ink.strokeStyle = color; ink.lineWidth = width; ink.stroke(path); };
  ink.fillStyle = colors.park;
  MAP.parks.forEach((p) => ink.fill(p));
  ink.fillStyle = colors.water;
  ink.fill(MAP.water);
  stroke(MAP.river, colors.water, 92);
  stroke(MAP.minor, colors.minor, 9);
  MAP.major.forEach((p) => stroke(p, colors.casing, 31));
  stroke(MAP.route, colors.casing, 31);
  MAP.major.forEach((p) => stroke(p, colors.major, 27));
  stroke(MAP.route, colors.major, 27);
  if (d < 1) return;
  ink.setLineDash([d, TOTAL * 2]);
  stroke(MAP.route, colors.accent, 12);
  ink.setLineDash([]);
  ink.beginPath();
  ink.arc(0, 0, 15, 0, 7);
  ink.fillStyle = colors.major;
  ink.fill();
  ink.lineWidth = 8;
  ink.strokeStyle = colors.accent;
  ink.stroke();
}

const fade = (el, v) => { el.style.opacity = v; el.style.visibility = v > 0.01 ? "visible" : "hidden"; };
const RANGES = [[0.22, 0.5], [0.55, 0.74], [0.8, 2]];

function draw(p) {
  const live = root.classList.contains("live"), { size, cx, cy, narrow } = view;
  const t = live ? ease(part(p, 0.05, 0.34)) : 0, go = live ? ease(part(p, 0.34, 0.93)) : 0, scale = mix(1, narrow ? 0.46 : 0.4, t);
  drawMap(go * TOTAL);
  map.style.transform = `rotateX(${mix(64, 0, t)}deg)`;
  const image = frame(Math.round(t * (COUNT - 1)));
  if (image && image !== shown) {
    brush.clearRect(0, 0, shot.width, shot.height);
    brush.imageSmoothingQuality = "high";
    brush.drawImage(image, 0, 0, shot.width, shot.height);
    shown = image;
  }
  car.style.transform = `translate(${cx - (size * scale) / 2}px, ${cy - (size * scale) / 2}px) scale(${scale})`;
  if (!live) return;
  const out = 1 - part(p, 0.03, 0.12);
  fade(hero, out);
  fade(paints, out);
  fade(trip, part(p, 0.13, 0.2));
  steps.forEach((li, i) => {
    const [from, to] = RANGES[i];
    fade(li, Math.min(part(p, from - 0.05, from), 1 - part(p, to, to + 0.04)));
  });
  odo.textContent = (48671.1 + 6.9 * go).toLocaleString("ja-JP", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}

function tick() {
  const gap = goal - now;
  now = Math.abs(gap) < 0.0004 || Math.abs(gap) > 0.3 ? goal : now + gap * 0.2;
  draw(now);
  if (now !== goal) requestAnimationFrame(tick);
  else ticking = false;
}
function wake() {
  if (ticking) return;
  ticking = true;
  requestAnimationFrame(tick);
}
function onScroll() {
  const room = stage.offsetHeight - pin.offsetHeight;
  goal = root.classList.contains("live") && room > 0 ? clamp((scrollY - stage.offsetTop) / room) : 0;
  if (goal !== now) wake();
}

function arrange() {
  root.classList.toggle("live", !calm.matches);
  for (const el of [hero, paints, trip, ...steps]) el.removeAttribute("style");
  measure();
  onScroll();
  now = goal;
  wake();
}

const PARTS = {
  engine: ["エンジンオイル", "あと 6か月"],
  battery: ["バッテリー", "あと 15か月"],
  wiper: ["ワイパーブレード", "あと 76日"],
  cabin: ["エアコンフィルター", "あと 14,058 km"],
  tire: ["タイヤ", "あと 42か月"],
};
let chosen = "engine", asked = 0, near = false;
function put(canvas, image) {
  const g = canvas.getContext("2d");
  g.clearRect(0, 0, canvas.width, canvas.height);
  g.drawImage(image, 0, 0, canvas.width, canvas.height);
}
async function showPart() {
  const mine = ++asked, [name, left] = PARTS[chosen];
  $("part-name").textContent = name;
  $("part-left").textContent = left;
  $("marks").querySelectorAll("button").forEach((b) => b.setAttribute("aria-pressed", b.dataset.part === chosen));
  if (!near) return;
  const image = await painted(chosen);
  if (mine === asked) put($("part"), image);
}
async function showTop() {
  if (!near) return;
  const mine = paint, dark = isDark(), image = await painted("top");
  if (mine === paint && dark === isDark()) put($("top"), image);
}
$("marks").addEventListener("click", (e) => {
  const b = e.target.closest("button");
  if (!b) return;
  chosen = b.dataset.part;
  quiet(showPart());
});
new IntersectionObserver((seen, self) => {
  if (!seen.some((s) => s.isIntersecting)) return;
  self.disconnect();
  near = true;
  quiet(showTop());
  quiet(showPart());
}, { rootMargin: "600px" }).observe($("care"));

function repaint() {
  const [light, dark, onDark] = paint.tone, night = isDark(), yellow = paint.id === "yellow" && !night;
  root.style.setProperty("--accent", night ? dark : light);
  root.style.setProperty("--fill", yellow ? "#f5c426" : night ? dark : light);
  root.style.setProperty("--on-fill", yellow ? "#241a00" : night ? onDark : "#fff");
  $("paint-name").textContent = paint.name;
  readColors();
  wake();
  quiet(loadFrames());
  quiet(showTop());
  quiet(showPart());
}
for (const p of PAINTS) {
  const label = document.createElement("label"), input = document.createElement("input"), chip = document.createElement("i");
  Object.assign(input, { type: "radio", name: "paint", value: p.id, checked: p === paint });
  input.setAttribute("aria-label", p.name);
  input.addEventListener("change", () => { paint = p; store.set("car-log-paint", p.id); repaint(); });
  chip.style.setProperty("--c", p.chip);
  label.append(input, chip);
  paints.append(label);
}

const MODES = [["", "端末に合わせる"], ["light", "ライト"], ["dark", "ダーク"]];
const modeAt = () => MODES.findIndex(([id]) => id === (root.dataset.theme || ""));
function nameTheme() {
  const label = MODES[modeAt()][1];
  $("theme-name").textContent = label;
  $("theme").setAttribute("aria-label", `テーマ：${label}`);
}
$("theme").addEventListener("click", () => {
  const [id] = MODES[(modeAt() + 1) % MODES.length];
  if (id) root.dataset.theme = id;
  else delete root.dataset.theme;
  store.set("car-log-theme", id);
  nameTheme();
  repaint();
});
darkQuery.addEventListener("change", repaint);
calm.addEventListener("change", () => { arrange(); repaint(); });
addEventListener("scroll", onScroll, { passive: true });
let width = innerWidth;
addEventListener("resize", () => {
  if (innerWidth === width && view.narrow) return;
  width = innerWidth;
  measure();
  onScroll();
  wake();
});

nameTheme();
arrange();
repaint();
