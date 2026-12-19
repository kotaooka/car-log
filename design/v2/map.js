(() => {
  const major = ["M-40 260C120 250 200 330 320 320S560 240 700 270 860 220 940 230","M210 -40C230 140 300 220 320 320S300 560 360 700 380 900 350 1040","M-40 720C100 700 240 690 360 700S620 760 940 690","M640 -40C650 120 690 200 700 270S660 520 690 730 720 900 700 1040"];
  const minor = [];
  for (let i = 0; i < 11; i++) { const y = 20 + i * 92; minor.push(`M-40 ${y}C180 ${y + 26} 420 ${y - 22} 940 ${y + 18}`); }
  for (let i = 0; i < 11; i++) { const x = 10 + i * 88; minor.push(`M${x} -40C${x + 24} 260 ${x - 20} 620 ${x + 16} 1040`); }
  const water = ["M470 1040C450 900 520 820 480 690S540 470 510 360 430 180 470 60 450 0 460 -40L560 -40C550 60 580 120 560 200S620 360 610 480 570 680 590 760 560 920 580 1040Z"];
  const parks = ["M60 380L250 372 262 520 190 560 70 545Z","M730 420L880 410 890 600 760 620Z","M120 820L290 806 300 930 140 950Z"];
  const route = "M162 548C170 620 250 690 360 700S620 760 690 730C672 610 664 520 676 420S700 320 700 270 760 250 830 240";
  window.MAP = {
    size: [900, 1000], car: [162, 548], start: [830, 240], route,
    svg(c, opt = {}) {
      const p = (list, color, w) => list.map(d => `<path d="${d}" fill="none" stroke="${color}" stroke-width="${w}" stroke-linecap="round"/>`).join("");
      const f = (list, color) => list.map(d => `<path d="${d}" fill="${color}"/>`).join("");
      return `<svg viewBox="${opt.viewBox || "0 0 900 1000"}" preserveAspectRatio="${opt.fit || "xMidYMid slice"}" aria-hidden="true"><rect x="-40" y="-40" width="980" height="1080" fill="${c.land}"/>${f(parks, c.park)}${f(water, c.water)}${p(minor, c.minor, 5)}${p(major, c.casing || c.minor, 17)}${p(major, c.major, 13)}${opt.route ? `<path class="route" d="${route}" pathLength="1" fill="none" stroke="${opt.route}" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>` : ""}</svg>`;
    }
  };
})();
