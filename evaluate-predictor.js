'use strict';
/*
 * Idea 1: does the sequence model really learn?   Run:  node evaluate-predictor.js
 * A simulated runner has 3 habitual routes (square loop, out-and-back, rectangle) with sideways wobble.
 * We train on n earlier runs and test on 5 NEW runs: "within 45 degrees, is the next 10 m step predicted right?"
 * Compared against: random guess, "keep going straight", order 1 (cell only), order 2 (cell + arrival heading).
 */
const { PathPredictor, destination } = require('./zombiesnew-gamemode');
const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
const ORIGIN = { lat: 51.4416, lon: 5.4697 };
const ROUTES = [
  { p: 0.5, legs: [[90, 400], [0, 400], [270, 400], [180, 400]] },   // square loop
  { p: 0.3, legs: [[90, 300], [270, 300]] },                          // out and back
  { p: 0.2, legs: [[0, 300], [90, 200], [180, 300], [270, 200]] },    // rectangle
];
const diff = (a, b) => Math.abs(((a - b + 540) % 360) - 180);

function makeRun(rng) {
  let r = rng(), route = ROUTES[0];
  for (const x of ROUTES) { if (r < x.p) { route = x; break; } r -= x.p; }
  let p = { ...ORIGIN }; const pts = [{ ...p }]; let side = 0;
  for (const [bearing, len] of route.legs) {
    for (let d = 0; d < len; d += 10) {
      side = Math.max(-8, Math.min(8, side + (rng() - 0.5) * 3));                        // sideways wobble
      const q = destination(p.lat, p.lon, bearing, 10);
      const w = destination(q.lat, q.lon, bearing + 90, side);
      p = q; pts.push(w);                                                                // GPS-like track point
    }
  }
  return pts;
}
const brg = (a, b) => { const y = Math.sin((b.lon - a.lon) * Math.PI / 180) * Math.cos(b.lat * Math.PI / 180), x = Math.cos(a.lat * Math.PI / 180) * Math.sin(b.lat * Math.PI / 180) - Math.sin(a.lat * Math.PI / 180) * Math.cos(b.lat * Math.PI / 180) * Math.cos((b.lon - a.lon) * Math.PI / 180); return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360; };

function score(models, run, rng, acc) {
  for (let i = 2; i < run.length - 1; i++) {
    const last = brg(run[i - 1], run[i]), actual = brg(run[i], run[i + 1]);
    const turn = diff(actual, last) >= 45;
    const guesses = {
      Random: rng() * 360,
      Straight: last,
      'Order 1': models.o1._next(run[i].lat, run[i].lon, last, 0).heading,
      'Order 2': models.o2._next(run[i].lat, run[i].lon, last, 0).heading,
    };
    for (const k in guesses) {
      acc[k].n++; if (diff(guesses[k], actual) <= 45) acc[k].ok++;
      if (turn) { acc[k].tn++; if (diff(guesses[k], actual) <= 45) acc[k].tok++; }
    }
  }
}

const names = ['Random', 'Straight', 'Order 1', 'Order 2'];
console.log('Training runs | ' + names.map((n) => n.padEnd(17)).join(' | ') + '   (accuracy overall / at turns)');
for (const nTrain of [1, 2, 3, 5, 8, 12, 20]) {
  const acc = Object.fromEntries(names.map((k) => [k, { n: 0, ok: 0, tn: 0, tok: 0 }]));
  for (let trial = 0; trial < 40; trial++) {
    const rng = mulberry(1000 + trial * 31 + nTrain);
    const models = { o1: new PathPredictor(rng, null, 1), o2: new PathPredictor(rng, null, 2) };
    for (let i = 0; i < nTrain; i++) { const run = makeRun(rng); models.o1.learn(run); models.o2.learn(run); }
    for (let i = 0; i < 5; i++) score(models, makeRun(rng), rng, acc);          // held-out runs
  }
  console.log(String(nTrain).padStart(13) + ' | ' + names.map((k) => `${(100 * acc[k].ok / acc[k].n).toFixed(0).padStart(3)}% / ${(100 * acc[k].tok / Math.max(1, acc[k].tn)).toFixed(0).padStart(3)}%`.padEnd(17)).join(' | '));
}
