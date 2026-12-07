'use strict';
/*
 * Plays a Distance run and a Supply Run through Denzel's prototype and writes what happened, fix by fix, to
 * distance-trace.txt and supply-trace.txt in chase/src/test/resources/com/runz/chase/. The runner heads straight for
 * the prototype's own target (the safehouse, then the nearest supply). The Distance run reaches the safehouse. The
 * Supply Run loses its last life after 3 supplies: with Denzel's 7 Dec 2026 numbers no run tried reached the warehouse
 * (320 easy runs at 12 to 17 km/h, seeds 1 to 80). PrototypeParityTest plays the same fixes through the Kotlin port
 * with the same random numbers.
 *
 * Run from the repository root:  node chase/prototype/parity/make-goal-traces.js
 */
const fs = require('fs');
const path = require('path');
const { ChaseManager, destination, bearingDeg } = require('../zombie-ai-js/runz-chase-engine.js');

// The prototype's own seeded random numbers (mulberry32). The Kotlin test has the same generator.
const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

const qTable = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'zombie-ai-js', 'qtable.json'), 'utf8'));
const out = path.join(__dirname, '..', '..', 'src', 'test', 'resources', 'com', 'runz', 'chase');

/** One run: [difficulty, game mode, seed, km/h, seconds heading east before following the target, fix limit]. */
function play(name, difficulty, gameMode, seed, kmh, offRouteS, maxFixes) {
  const mgr = new ChaseManager({ qTable, rng: mulberry(seed) });
  mgr.start(difficulty, gameMode);
  const lines = [`# Denzel's prototype, ${gameMode} on ${difficulty}, seed ${seed}, made by chase/prototype/parity/make-goal-traces.js`,
    '# F t lat lon accuracyM speedMps | S lives frozen over won zombies caught supplies | T (every 5th fix) lat lon name | Z (every 5th fix) id lat lon ...'];
  let lat = 51.4416, lon = 5.4697, t = 0, i = 0, s = null;
  const mps = Math.fround(kmh / 3.6); // the Kotlin Fix keeps speed as a Float
  while (!mgr.over && i < maxFixes) {
    if (i > 0) { // one second on: east at first, then toward the target
      const target = s && s.target;
      const bearing = i <= offRouteS || !target ? 90 : bearingDeg(lat, lon, target.lat, target.lon);
      const p = destination(lat, lon, bearing, kmh / 3.6);
      lat = p.lat; lon = p.lon;
    }
    lines.push(`F ${t} ${lat} ${lon} 8 ${i === 0 ? 0 : mps}`);
    s = mgr.update({ lat, lon, t, accuracyM: 8, speedKmH: i === 0 ? 0 : mps * 3.6 });
    const caught = s.events.some((e) => e.type === 'caught') ? 1 : 0;
    lines.push(`S ${mgr.lives} ${mgr.vehiclePaused ? 1 : 0} ${mgr.over ? 1 : 0} ${mgr.won ? 1 : 0} ${mgr.zombies.length} ${caught} ${mgr.suppliesCollected}`);
    if (i % 5 === 0 || mgr.over) {
      lines.push(s.target ? `T ${s.target.lat} ${s.target.lon} ${s.target.name}` : 'T -');
      lines.push('Z ' + mgr.zombies.map((z) => `${z.id} ${z.lat} ${z.lon}`).join(' '));
    }
    i++; t += 1000;
  }
  fs.writeFileSync(path.join(out, name), lines.join('\n') + '\n');
  console.log(`${name}: fixes ${i}, won ${!!mgr.won}, lives ${mgr.lives}, supplies ${mgr.suppliesCollected}, max zombies ${Math.max(...lines.filter((l) => l.startsWith('S ')).map((l) => +l.split(' ')[5]))}`);
}

play('distance-trace.txt', 'MEDIUM', 'DISTANCE', 26, 9, 60, 3000); // the safehouse reached, after 2 catches
play('supply-trace.txt', 'EASY', 'SUPPLY_RUN', 63, 14, 0, 8000); // 3 supplies, then the last life lost
