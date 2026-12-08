'use strict';
// Run:  node test-difficulties.js
const { ChaseManager, PathPredictor, destination, DIFFICULTY, SAFE } = require('./zombiesnew-gamemode');

const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

// Same runner every time: square loop, 4 x 400 m, ~10 km/h, a GPS fix every 2 s
function loopFixes() {
  const fixes = []; let lat = 51.4416, lon = 5.4697, t = 0;
  for (const bearing of [90, 0, 270, 180]) {
    for (let i = 0; i < 72; i++) {
      const p = destination(lat, lon, bearing, 5.56);
      lat = p.lat; lon = p.lon; t += 2000;
      fixes.push({ lat, lon, t, accuracyM: 8, speedKmH: 10 });
    }
  }
  return fixes;
}

for (const level of Object.keys(DIFFICULTY)) {
  const rng = mulberry(42);
  const chase = new ChaseManager({ predictor: new PathPredictor(rng), rng });
  chase.start(level);
  const first = chase.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
  const spawns = first.events.filter((event) => event.type === 'spawned');
  const expectedOpeningCount = DIFFICULTY[level].startZombies + DIFFICULTY[level].openingBonus;
  if (spawns.length !== expectedOpeningCount) {
    throw new Error(`${level}: expected ${expectedOpeningCount} opening zombies, got ${spawns.length}`);
  }
  for (const spawn of spawns) {
    if (spawn.distM < SAFE.INITIAL_SPAWN_MIN_M - 1 || spawn.distM > SAFE.INITIAL_SPAWN_MAX_M + 1) {
      throw new Error(`${level}: opening zombie spawned outside the closer initial range (${spawn.distM} m)`);
    }
  }
}

const regularRng = mulberry(42);
const regularRun = new ChaseManager({ predictor: new PathPredictor(regularRng), rng: regularRng });
regularRun.start('EASY');
regularRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
regularRun.activeS = DIFFICULTY.EASY.spawnEveryS;
regularRun.zombies.pop();
const laterSpawns = regularRun.update({ lat: 51.4416, lon: 5.4697, t: 1000, accuracyM: 8, speedKmH: 0 })
  .events.filter((event) => event.type === 'spawned');
if (laterSpawns.length !== 1 || laterSpawns[0].distM < SAFE.MIN_SPAWN_DIST_M - 1 ||
    laterSpawns[0].distM > SAFE.MAX_SPAWN_DIST_M + 1) {
  throw new Error('Regular spawns should keep their existing count and distance range');
}

console.log('Difficulty | grace | zombies spawned | catches | lives left | run over');
for (const level of Object.keys(DIFFICULTY)) {
  const rng = mulberry(42);                       // same dice for every level = fair comparison
  const chase = new ChaseManager({ predictor: new PathPredictor(rng), rng });
  chase.start(level);
  let spawned = 0, caught = 0, over = false;
  for (const fix of loopFixes()) {
    for (const e of chase.update(fix).events) {
      if (e.type === 'spawned') spawned++;
      if (e.type === 'caught') caught++;
      if (e.type === 'run-over') over = true;
    }
    if (over) break;
  }
  console.log(`${level.padEnd(10)} | ${String(DIFFICULTY[level].graceS).padStart(3)} s | ${String(spawned).padStart(15)} | ${String(caught).padStart(7)} | ${String(chase.lives).padStart(10)} | ${over}`);
}
