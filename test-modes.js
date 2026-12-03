'use strict';
// Run:  node test-modes.js
const { ChaseManager, PathPredictor, destination, bearingDeg, distanceM, DIFFICULTY } = require('./zombiesnew-gamemode');
const assert = require('assert');
const mb = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

for (const [level, max] of Object.entries({ EASY: 3, MEDIUM: 5, HARD: 10 })) {
  const defaultRun = new ChaseManager();
  defaultRun.start(level, 'SUPPLY_RUN');
  const defaultSnap = defaultRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
  assert.strictEqual(defaultSnap.supplies.length, max, `${level} default supply count`);

  const chosenRun = new ChaseManager();
  chosenRun.start(level, 'SUPPLY_RUN', { supplyCount: 2 });
  const chosenSnap = chosenRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
  assert.strictEqual(chosenSnap.supplies.length, 2, `${level} player-selected supply count`);
}

const cappedRun = new ChaseManager();
cappedRun.start('EASY', 'SUPPLY_RUN', { supplyCount: 10 });
assert.strictEqual(cappedRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 }).supplies.length, 3,
  'supply count cannot exceed difficulty maximum');

// Simulated runner at ~10 km/h, a fix every 2 s. In SUPPLY_RUN it walks toward snap.target; otherwise it runs loops.
function simulate(level, mode) {
  const rng = mb(7), chase = new ChaseManager({ predictor: new PathPredictor(rng), rng });
  chase.start(level, mode);
  let lat = 51.4416, lon = 5.4697, t = 0, snap = { mode: 'RUNNING', events: [], lives: 3 };
  const log = [];
  for (let i = 0; i < 6000; i++) {                           // max 200 minutes of game time
    let bearing = [90, 0, 270, 180][Math.floor(i / 72) % 4]; // square loops
    if (snap.target) bearing = snap.target.bearingDeg;
    const step = snap.target ? Math.min(5.56, snap.target.distM) : 5.56;
    const p = destination(lat, lon, bearing, step); lat = p.lat; lon = p.lon; t += 2000;
    snap = chase.update({ lat, lon, t, accuracyM: 8, speedKmH: 10 });
    for (const e of snap.events) if (['supply-collected', 'warehouse-revealed', 'run-complete', 'run-over'].includes(e.type)) log.push(`${Math.round(t / 1000)}s ${e.type}`);
    if (snap.mode === 'COMPLETE' || snap.mode === 'OVER') break;
  }
  return { result: snap.mode, lives: snap.lives, zombies: snap.zombies.length, seconds: Math.round(t / 1000), log };
}

console.log('Mode        | Level  | Result   | Lives | Zombies alive | Game time');
const cases = [['ENDLESS', 'none'], ...Object.keys(DIFFICULTY).map((l) => ['SUPPLY_RUN', l])];
for (const [mode, level] of cases) {
  const r = simulate(level === 'none' ? 'MEDIUM' : level, mode);   // endless ignores the difficulty
  console.log(`${mode.padEnd(11)} | ${level.padEnd(6)} | ${r.result.padEnd(8)} | ${String(r.lives).padStart(5)} | ${String(r.zombies).padStart(13)} | ${r.seconds} s`);
  if (mode === 'SUPPLY_RUN' && level === 'EASY') console.log('   EASY supply events: ' + r.log.join(', '));
}
