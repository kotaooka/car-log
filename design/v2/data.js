window.DATA = {
  car: { name: "マイカー", odometerKm: 48231, estimated: true, fuelEconomy: 15.4, averageEconomy: 14.6, rangeKm: 412, rangeFullKm: 620, parkedAt: "18:42", parkedPlace: "中央公園の近く" },
  trips: [
    { day: "今日", start: "17:54", end: "18:42", km: 23.4, min: 48, from: "港の倉庫街", to: "中央公園の近く", sky: "dusk" },
    { day: "今日", start: "8:05", end: "8:51", km: 22.9, min: 46, from: "中央公園の近く", to: "港の倉庫街", sky: "morning" },
    { day: "昨日", start: "13:20", end: "14:02", km: 31.2, min: 42, from: "中央公園の近く", to: "北山の展望台", sky: "noon" },
    { day: "昨日", start: "20:10", end: "20:55", km: 30.8, min: 45, from: "北山の展望台", to: "中央公園の近く", sky: "night" }
  ],
  week: { km: 186.5, trips: 11, fuelYen: 5640 },
  maintenance: [
    { name: "タイヤ空気圧", part: "tire", leftDays: 3, ratio: 0.1, state: "soon" },
    { name: "エンジンオイル", part: "engine", leftKm: 820, leftDays: 41, ratio: 0.06, state: "soon" },
    { name: "車検", part: "body", leftDays: 105, ratio: 0.14, state: "ok" },
    { name: "バッテリー", part: "battery", leftDays: 390, ratio: 0.53, state: "ok" },
    { name: "ワイパー", part: "wiper", leftDays: 160, ratio: 0.44, state: "ok" },
    { name: "エアコンフィルター", part: "cabin", leftKm: 6400, ratio: 0.43, state: "ok" }
  ],
  receipt: { station: "みなと給油所", date: "2026/12/18", time: "18:31", liters: "34.60", unitYen: 163, yen: 5640, odometerKm: 48231, lastOdometerKm: 47699, economy: 15.4, fullTank: true, unsure: ["odometerKm"] }
};
