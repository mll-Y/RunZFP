'use strict';
// Run:  node test-modes.js
const { ChaseManager, PathPredictor, destination, bearingDeg, distanceM, DIFFICULTY, SAFE } = require('./zombiesnew-gamemode');
const assert = require('assert');
const mb = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

for (const [level, distance] of Object.entries({ EASY: 1000, MEDIUM: 2000, HARD: 5000 })) {
  const defaultRun = new ChaseManager();
  defaultRun.start(level, 'SUPPLY_RUN');
  const defaultSnap = defaultRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
  assert.strictEqual(defaultSnap.supplies.length, 5, `${level} default supply count`);
  assert(defaultSnap.navigation, `${level} supply run exposes navigation data`);
  assert.strictEqual(defaultSnap.navigation.kind, 'supply', `${level} navigation points to a supply`);
  assert.strictEqual(defaultSnap.target.relativeBearingDeg, null, `${level} target relative bearing is null without a heading`);
  assert.strictEqual(defaultSnap.navigation.distanceM, defaultSnap.target.distM,
    `${level} navigation and target distances match`);
  const motionSnap = defaultRun.update({ lat: 51.4416, lon: 5.4697, t: 1000, accuracyM: 8, speedKmH: 0 });
  assert(motionSnap.zombies.every(z => z.motion && z.motion.durationMs === 1000),
    `${level} zombie snapshots include movement segments for the elapsed update`);
  assert(motionSnap.zombies.every(z => z.motion.to.lat === z.lat && z.motion.to.lon === z.lon),
    `${level} movement segments end at each zombie's current position`);
  let routeDistance = 0;
  let previousSupplyPoint = { lat: 51.4416, lon: 5.4697 };
  for (const supply of defaultSnap.supplies) {
    const legDistance = distanceM(previousSupplyPoint.lat, previousSupplyPoint.lon, supply.lat, supply.lon);
    assert(Math.abs(legDistance - distance / defaultSnap.supplies.length) < 0.1,
      `${level} supply route divides its total distance across the supplies`);
    routeDistance += legDistance;
    previousSupplyPoint = supply;
    assert.strictEqual(typeof supply.name, 'string', `${level} supplies include names`);
    assert.strictEqual(supply.collected, false, `${level} supplies include collection state`);
    assert(supply.distM >= 0, `${level} supplies include runner distance`);
    assert(Math.abs(supply.bearingDeg - bearingDeg(51.4416, 5.4697, supply.lat, supply.lon)) < 0.001,
      `${level} supplies include compass bearing`);
    assert.strictEqual(supply.relativeBearingDeg, null, `${level} supply relative bearing is null without a heading`);
  }
  assert(Math.abs(routeDistance - distance) < 0.1, `${level} total supply route distance matches its difficulty`);

  const safehouseRun = new ChaseManager();
  safehouseRun.start(level);
  const safehouseSnap = safehouseRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
  assert.strictEqual(safehouseSnap.gameMode, 'SAFEHOUSE', `${level} default mode is named SAFEHOUSE`);
  assert(Math.abs(safehouseSnap.target.distM - distance) < 0.1,
    `${level} safehouse is placed ${distance} m from the start`);

  const chosenRun = new ChaseManager();
  chosenRun.start(level, 'SUPPLY_RUN', { supplyCount: 2 });
  const chosenSnap = chosenRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
  assert.strictEqual(chosenSnap.supplies.length, 2, `${level} player-selected supply count`);
  const chosenRouteDistance = chosenSnap.supplies.reduce((total, supply, i) => {
    const previous = i === 0 ? { lat: 51.4416, lon: 5.4697 } : chosenSnap.supplies[i - 1];
    return total + distanceM(previous.lat, previous.lon, supply.lat, supply.lon);
  }, 0);
  assert(Math.abs(chosenRouteDistance - distance) < 0.1,
    `${level} selected supply count preserves the total supply route distance`);
}

const cappedRun = new ChaseManager();
cappedRun.start('EASY', 'SUPPLY_RUN', { supplyCount: 10 });
assert.strictEqual(cappedRun.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 }).supplies.length, 5,
  'supply count cannot exceed five');

const origin = { lat: 51.4416, lon: 5.4697 };
const closeCatchRun = new ChaseManager({ tactics: ['DIRECT'] });
closeCatchRun.start('MEDIUM');
closeCatchRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
assert.strictEqual(closeCatchRun.catchRadiusM(), 1, 'catch radius is fixed at one meter');
const twentyMetersAway = destination(origin.lat, origin.lon, 0, 20);
for (const zombie of closeCatchRun.zombies) {
  zombie.lat = twentyMetersAway.lat;
  zombie.lon = twentyMetersAway.lon;
  zombie.state = 'AGGRO';
  zombie.tactic = 'DIRECT';
  zombie.touchCount = 0;
  zombie.reported = true;
}
const twentyMeterSnap = closeCatchRun.update({ ...origin, t: 2000, accuracyM: 8, speedKmH: 0 });
assert(!twentyMeterSnap.events.some(event => event.type === 'caught'),
  'zombies 20 m away do not trigger a catch');
assert.strictEqual(twentyMeterSnap.lives, 3);

const endlessHoldRun = new ChaseManager({ tactics: ['DIRECT'] });
endlessHoldRun.start('MEDIUM', 'ENDLESS');
endlessHoldRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
assert(Number.isFinite(endlessHoldRun.cfg.maxZombies), 'Endless zombie cap is finite');
assert.strictEqual(endlessHoldRun.cfg.maxZombies, 25, 'Endless zombie cap is 25');
const idleZombie = endlessHoldRun.zombies[0];
endlessHoldRun.zombies = [idleZombie];
endlessHoldRun.spawnCount = 3;
const idlePoint = destination(origin.lat, origin.lon, 0, 100);
idleZombie.lat = idlePoint.lat;
idleZombie.lon = idlePoint.lon;
idleZombie.state = 'IDLE';
endlessHoldRun.stillS = SAFE.STOPPED_AFTER_S;
endlessHoldRun.activeS = endlessHoldRun.cfg.spawnEveryS;
const idleStartDistance = idleZombie.distTo(endlessHoldRun.player);
endlessHoldRun.update({ ...origin, t: 2000, accuracyM: 8, speedKmH: 0 });
assert.strictEqual(endlessHoldRun.zombies.length, 1, 'spawning pauses while the runner is stationary');
assert(Math.abs(idleZombie.distTo(endlessHoldRun.player) - idleStartDistance) < 0.1,
  'IDLE zombies hold their position while the runner is stationary');

const endlessCapRun = new ChaseManager({ tactics: ['DIRECT'] });
endlessCapRun.start('MEDIUM', 'ENDLESS');
endlessCapRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
endlessCapRun.zombies = [];
endlessCapRun.spawnCount = 0;
endlessCapRun.activeS = 10000;
const endlessCapSnap = endlessCapRun.update({ ...origin, t: 2000, accuracyM: 8, speedKmH: 0 });
assert.strictEqual(endlessCapRun.zombies.length, endlessCapRun.cfg.maxZombies,
  'Endless spawning stops at the configured cap');
assert(endlessCapSnap.zombies.length <= 25, 'Endless snapshot respects the finite cap');

const outdoorRun = new ChaseManager({ tactics: ['DIRECT'] });
outdoorRun.start('MEDIUM');
let outdoorSnap = outdoorRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
const holdPoint = destination(origin.lat, origin.lon, 0, 100);
for (const zombie of outdoorRun.zombies) {
  zombie.lat = holdPoint.lat;
  zombie.lon = holdPoint.lon;
  zombie.state = 'IDLE';
  zombie.touchCount = 0;
}
let outdoorPreHoldDistance = null;
for (const t of [2000, 4000, 6000, 8000]) {
  outdoorSnap = outdoorRun.update({ ...origin, t, accuracyM: 8, speedKmH: 0 });
  if (t === 4000) outdoorPreHoldDistance = outdoorRun.zombies[0].distTo(outdoorRun.player);
}
assert(Math.abs(outdoorRun.zombies[0].distTo(outdoorRun.player) - outdoorPreHoldDistance) < 0.1,
  'IDLE zombies stop advancing once stationary hold starts');
assert.strictEqual(outdoorSnap.lives, 3, 'outdoor hold does not cause a catch');

const catchPoint = destination(origin.lat, origin.lon, 0, 0.5);
for (const zombie of outdoorRun.zombies) {
  zombie.lat = catchPoint.lat;
  zombie.lon = catchPoint.lon;
  zombie.touchCount = 0;
}
const firstOutdoorContact = outdoorRun.update({ ...origin, t: 10000, accuracyM: 8, speedKmH: 0 });
assert(!firstOutdoorContact.events.some(event => event.type === 'caught'),
  'outdoor catches still require consecutive confirmations');
const confirmedOutdoorContact = outdoorRun.update({ ...origin, t: 12000, accuracyM: 8, speedKmH: 0 });
assert(confirmedOutdoorContact.events.some(event => event.type === 'caught'),
  'outdoor catch occurs after the configured confirmation count');

const relativeRun = new ChaseManager();
relativeRun.start('MEDIUM', 'SUPPLY_RUN', {
  checkpoints: [
    { ...destination(origin.lat, origin.lon, 0, 100), name: 'North supply' },
    { ...destination(origin.lat, origin.lon, 90, 120), name: 'East supply' },
    { ...destination(origin.lat, origin.lon, 180, 140), name: 'South supply' },
  ],
});
relativeRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
const eastOfOrigin = destination(origin.lat, origin.lon, 90, 10);
const relativeSnap = relativeRun.update({ ...eastOfOrigin, t: 2000, accuracyM: 8, speedKmH: 10 });
assert(Math.abs(relativeSnap.player.heading - 90) < 1, 'runner heading is east');
assert.strictEqual(relativeSnap.target.name, 'North supply');
assert(relativeSnap.target.relativeBearingDeg < 0,
  'target left of the runner has a negative relative bearing');
assert(relativeSnap.supplies.find(supply => supply.name === 'South supply').relativeBearingDeg > 0,
  'supply right of the runner has a positive relative bearing');
for (const point of [...relativeSnap.supplies, relativeSnap.target]) {
  assert(point.distM >= 0, 'supply and target include distance');
  assert(point.bearingDeg >= 0 && point.bearingDeg < 360, 'supply and target include compass bearing');
  assert(point.relativeBearingDeg >= -180 && point.relativeBearingDeg <= 180,
    'supply and target relative bearings are normalized');
}

const warehouseRun = new ChaseManager();
const northSupply = destination(origin.lat, origin.lon, 0, 100);
const warehouseLocation = destination(northSupply.lat, northSupply.lon, 0, 100);
warehouseRun.start('MEDIUM', 'SUPPLY_RUN', {
  checkpoints: [
    { ...origin, name: 'First supply' },
    { ...northSupply, name: 'Final supply' },
  ],
  warehouse: warehouseLocation,
});
const firstSupplySnap = warehouseRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
assert.strictEqual(firstSupplySnap.warehouse, null, 'warehouse stays hidden until all supplies are collected');
const nearFinalSupply = destination(origin.lat, origin.lon, 0, 10);
const straightAheadSnap = warehouseRun.update({ ...nearFinalSupply, t: 2000, accuracyM: 8, speedKmH: 10 });
assert.strictEqual(straightAheadSnap.target.name, 'Final supply');
assert(Math.abs(straightAheadSnap.target.relativeBearingDeg) < 1e-6,
  'target straight ahead of the runner has a zero relative bearing');
assert.strictEqual(straightAheadSnap.warehouse, null, 'warehouse remains hidden while a supply remains');
const warehouseSnap = warehouseRun.update({ ...northSupply, t: 20000, accuracyM: 8, speedKmH: 10 });
assert(warehouseSnap.warehouse, 'revealed warehouse is included in the snapshot');
assert.strictEqual(warehouseSnap.warehouse.name, 'Safehouse');
assert.strictEqual(warehouseSnap.warehouse.collected, false);
assert(Math.abs(warehouseSnap.warehouse.distM - 100) < 0.1, 'warehouse includes runner distance');
assert(Math.abs(warehouseSnap.warehouse.bearingDeg) < 1e-6, 'warehouse includes compass bearing');
assert(Math.abs(warehouseSnap.warehouse.relativeBearingDeg) < 1e-6,
  'warehouse straight ahead of the runner has a zero relative bearing');
assert.strictEqual(warehouseSnap.navigation.kind, 'safehouse');
assert(warehouseSnap.supplies.every(supply => supply.collected),
  'warehouse is revealed after every supply is collected');
assert.strictEqual(warehouseSnap.target.relativeBearingDeg, warehouseSnap.warehouse.relativeBearingDeg,
  'active warehouse target and warehouse marker share relative bearing');

const generatedSafehouseRun = new ChaseManager();
generatedSafehouseRun.start('EASY', 'SUPPLY_RUN', { checkpoints: [{ ...origin, name: 'Supply 1' }] });
const generatedSafehouseSnap = generatedSafehouseRun.update({ ...origin, t: 0, accuracyM: 8, speedKmH: 0 });
assert(Math.abs(generatedSafehouseSnap.warehouse.distM - 300) < 0.1,
  'Supply Run safehouse is 300 m from the last collected supply');
assert.strictEqual(generatedSafehouseSnap.target.name, 'Safehouse');

const safehouse = new ChaseManager();
safehouse.start('MEDIUM', 'DISTANCE');
let safehouseSnap = safehouse.update({ lat: 51.4416, lon: 5.4697, t: 0, accuracyM: 8, speedKmH: 0 });
assert.strictEqual(safehouseSnap.gameMode, 'SAFEHOUSE', 'legacy DISTANCE mode normalizes to SAFEHOUSE');
assert.strictEqual(safehouseSnap.target.name, 'Safehouse');
assert(Math.abs(safehouseSnap.target.distM - DIFFICULTY.MEDIUM.goalM) < 0.1,
  'medium safehouse is placed at its configured goal distance');
assert.strictEqual(safehouseSnap.target.relativeBearingDeg, null, 'safehouse target relative bearing is null without a heading');

let t = 0;
const targetBearing = safehouseSnap.target.bearingDeg;
const awayBearing = (targetBearing + 180) % 360;
for (let i = 1; i <= 5; i++) {
  const p = destination(51.4416, 5.4697, awayBearing, i * 20);
  t += 10000;
  safehouseSnap = safehouse.update({ lat: p.lat, lon: p.lon, t, accuracyM: 8, speedKmH: 7.2 });
  safehouse.zombies = [];
}
assert.notStrictEqual(safehouseSnap.target.relativeBearingDeg, null,
  'safehouse target relative bearing is available after runner heading is known');
assert(safehouseSnap.target.relativeBearingDeg >= -180 && safehouseSnap.target.relativeBearingDeg <= 180,
  'safehouse target relative bearing is normalized');
assert.notStrictEqual(safehouseSnap.mode, 'COMPLETE', 'distance traveled in the wrong direction does not win');

for (let i = 1; i <= 5; i++) {
  const p = destination(51.4416, 5.4697, awayBearing, (5 - i) * 20);
  t += 10000;
  safehouseSnap = safehouse.update({ lat: p.lat, lon: p.lon, t, accuracyM: 8, speedKmH: 7.2 });
  safehouse.zombies = [];
}

for (let i = 1; i <= Math.ceil(DIFFICULTY.MEDIUM.goalM / 20) && safehouseSnap.mode !== 'COMPLETE'; i++) {
  const p = destination(51.4416, 5.4697, targetBearing, i * 20);
  t += 10000;
  safehouseSnap = safehouse.update({ lat: p.lat, lon: p.lon, t, accuracyM: 8, speedKmH: 7.2 });
  safehouse.zombies = [];
}
assert.strictEqual(safehouseSnap.mode, 'COMPLETE', 'reaching the safehouse target wins');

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
