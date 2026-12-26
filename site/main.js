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

const darkQuery = matchMedia("(prefers-color-scheme: dark)");
const calm = matchMedia("(prefers-reduced-motion: reduce)");
const isDark = () => (root.dataset.theme ? root.dataset.theme === "dark" : darkQuery.matches);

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

const stage = $("stage"), pin = stage.querySelector(".pin"), map = $("map"), ink = map.getContext("2d"), phone = $("phone");
const hero = $("hero"), attempt = $("try"), trip = $("trip"), steps = [...$("steps").children], odo = $("odo");
const colors = {};
let view = {}, now = 0, goal = 0, ticking = false;

function readColors() {
  const css = getComputedStyle(root);
  for (const k of ["land", "park", "water", "minor", "major", "casing", "accent"]) colors[k] = css.getPropertyValue(`--${k}`).trim();
}

const words = () => hero.lastElementChild.offsetTop + hero.lastElementChild.offsetHeight - hero.firstElementChild.offsetTop;

function measure() {
  const live = root.classList.contains("live"), w = pin.clientWidth, h = live ? pin.clientHeight : Math.max(innerHeight, 620), narrow = w <= 900;
  const cx = narrow ? w * 0.5 : w * 0.73, cy = narrow ? h * 0.665 : h * 0.55;
  const top = narrow ? hero.offsetTop + hero.firstElementChild.offsetTop + words() + 20 : 84;
  const wide = narrow ? Math.min(w * 0.64, 300, live ? Math.max(((h - top - 104) / 0.57) * 0.45, 150) : 300) : Math.min((h - top - 28) * 0.45, w * 0.34, 380);
  const tall = wide / 0.45, py = narrow ? top + tall / 2 : top + (h - top - 28) / 2;
  const reach = Math.hypot(Math.max(cx, w - cx), Math.max(cy, h - cy)) * 1.28;
  const side = Math.round(reach * 2), dpr = Math.min(devicePixelRatio || 1, 1.5, 2400 / side);
  view = { cx, cy, py, wide, tall, side, dpr, narrow, zoom: narrow ? 0.8 : 1.12 };
  map.width = map.height = Math.round(side * dpr);
  map.style.width = map.style.height = `${side}px`;
  map.style.display = "block";
  map.style.left = `${cx - side / 2}px`;
  map.style.top = `${cy - side / 2}px`;
  root.style.setProperty("--wide", `${wide}px`);
  root.style.setProperty("--stage", `${Math.max(h, narrow ? top + tall + 130 : 0)}px`);
  root.style.setProperty("--cx", `${cx}px`);
}

function drawMap(d, spot) {
  const { side, dpr, zoom } = view, [x, y] = along(d), a = along(d - 70), b = along(d + 70);
  ink.setTransform(dpr, 0, 0, dpr, 0, 0);
  ink.fillStyle = colors.land;
  ink.fillRect(0, 0, side, side);
  ink.translate(side / 2, side / 2);
  ink.rotate(-Math.PI / 2 - Math.atan2(b[1] - a[1], b[0] - a[0]));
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
  if (d >= 1) {
    ink.setLineDash([d, TOTAL * 2]);
    stroke(MAP.route, colors.accent, 12);
    ink.setLineDash([]);
    dot(0, 0, 15, 8, colors.major, colors.accent);
  }
  if (spot > 0) dot(x, y, 19 * spot, 7 * spot, colors.accent, colors.major);
}
function dot(x, y, r, line, inside, outside) {
  ink.beginPath();
  ink.arc(x, y, r, 0, 7);
  ink.fillStyle = inside;
  ink.fill();
  ink.lineWidth = line;
  ink.strokeStyle = outside;
  ink.stroke();
}

const fade = (el, v) => { el.style.opacity = v; el.style.visibility = v > 0.01 ? "visible" : "hidden"; };
const RANGES = [[0.22, 0.5], [0.55, 0.74], [0.8, 2]];

function draw(p) {
  const live = root.classList.contains("live"), { cx, cy, py, wide, tall } = view;
  const t = live ? ease(part(p, 0.03, 0.3)) : 0, go = live ? ease(part(p, 0.3, 0.93)) : 0, scale = mix(1, 0.05, t);
  drawMap(go * TOTAL, live ? ease(part(t, 0.6, 1)) : 0);
  map.style.transform = `rotateX(${mix(64, 0, t)}deg)`;
  phone.style.transform = `translate(${cx - (wide * scale) / 2}px, ${mix(py, cy, t) - (tall * scale) / 2}px) scale(${scale})`;
  fade(phone, 1 - part(t, 0.72, 0.96));
  if (!live) return;
  const out = 1 - part(p, 0.03, 0.12);
  fade(hero, out);
  fade(attempt, out);
  fade(trip, part(p, 0.13, 0.2));
  steps.forEach((li, i) => {
    const [from, to] = RANGES[i];
    fade(li, Math.min(part(p, from - 0.05, from), 1 - part(p, to, to + 0.04)));
  });
  odo.textContent = (48678 + 6.9 * go).toLocaleString("ja-JP", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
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
  root.classList.toggle("live", innerHeight >= 660 && !calm.matches);
  for (const el of [hero, attempt, trip, ...steps]) el.removeAttribute("style");
  measure();
  onScroll();
  now = goal;
  wake();
}

const LEFT = { oil: 50, cabinfilter: 94, battery: 58, wiper: 19, pressure: 83 };
const ARC = 74.8, marks = $("marks");
function showPart(button) {
  const [name, rest] = [...button.children].map((s) => s.textContent), id = button.dataset.part;
  marks.querySelectorAll("button").forEach((b) => b.setAttribute("aria-pressed", b === button));
  $("part-name").textContent = name;
  $("part-left").textContent = rest;
  $("part").src = `img/part/${id}.webp`;
  $("arc").style.strokeDasharray = `${(ARC * LEFT[id]) / 100} 100`;
}
marks.addEventListener("click", (e) => {
  const b = e.target.closest("button");
  if (b) showPart(b);
});
new IntersectionObserver((seen, self) => {
  if (!seen.some((s) => s.isIntersecting)) return;
  self.disconnect();
  for (const id of Object.keys(LEFT)) new Image().src = `img/part/${id}.webp`;
}, { rootMargin: "600px" }).observe($("care"));

const photo = $("photo"), sample = photo.getAttribute("src"), sampleAlt = photo.alt, note = $("try-note"), promise = note.textContent;
let mine = "", asked = 0;
function putPhoto(src, alt) {
  photo.src = src;
  photo.alt = alt;
  if (mine) URL.revokeObjectURL(mine);
  mine = src === sample ? "" : src;
  $("reset").hidden = !mine;
}
$("file").addEventListener("change", async (e) => {
  const chosen = e.target.files[0], turn = ++asked;
  e.target.value = "";
  if (!chosen) return;
  const src = URL.createObjectURL(chosen), image = new Image();
  image.src = src;
  const ok = await image.decode().then(() => true, () => false);
  if (!ok || turn !== asked) {
    URL.revokeObjectURL(src);
    if (turn === asked) note.textContent = "この写真は開けませんでした。JPEG か PNG の写真を選んでください。";
    return;
  }
  putPhoto(src, "選んだ車の写真");
  note.textContent = promise;
});
$("reset").addEventListener("click", () => {
  asked++;
  putPhoto(sample, sampleAlt);
  note.textContent = promise;
  $("file").focus();
});

function repaint() {
  readColors();
  wake();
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
  arrange();
});

nameTheme();
readColors();
arrange();
phone.classList.add("ready");
document.fonts.ready.then(arrange);
