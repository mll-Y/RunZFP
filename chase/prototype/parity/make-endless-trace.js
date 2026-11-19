'use strict';
/*
 * Plays one scripted run through Denzel's prototype in endless mode and writes what happened, fix by fix, to
 * chase/src/test/resources/com/runz/chase/endless-trace.txt. PrototypeParityTest plays the same fixes through the
 * Kotlin port (ZombieChaseEngine) with the same random numbers and checks it does exactly the same.
 *
 * Run from the repository root:  node chase/prototype/parity/make-endless-trace.js
 */
const fs = require('fs');
const path = require('path');
const { ChaseManager, destination } = require('../zombie-ai-js/runz-chase-engine.js');

// The prototype's own seeded random numbers (mulberry32), seed 7. The Kotlin test has the same generator.
const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

// The route: [bearing, km/h, seconds, GPS accuracy in m], one fix a second.
const legs = [
  [90, 10, 120, 8],   // jog east
  [0, 8, 90, 8],      // north
  [0, 0, 40, 8],      // stand still: the zombies hold 35 m away
  [270, 11, 60, 8],   // west
  [270, 11, 1, 45],   // one bad fix: the chase freezes for it
  [270, 11, 59, 8],
  [270, 30, 20, 8],   // a bike: the chase freezes after 5 s (FR-21)
  [180, 5, 60, 8],    // walking again: it goes on after 5 s
  'glitch',           // one fix 500 m away: ignored
  [180, 9, 300, 12],  // jog south, worse GPS: a bigger catch zone
  [135, 4, 400, 8],   // a slow walk: the zombies catch up
];

const root = path.join(__dirname, '..', '..', '..');
const qTable = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'zombie-ai-js', 'qtable.json'), 'utf8'));
const mgr = new ChaseManager({ qTable, rng: mulberry(7) });
mgr.start('MEDIUM', 'ENDLESS');

const out = ['# Denzel\'s prototype in endless mode, seed 7, made by chase/prototype/parity/make-endless-trace.js',
  '# F t lat lon accuracyM speedMps | S lives frozen over zombies caught | Z (every 5th fix) id lat lon ...'];
let lat = 51.4416, lon = 5.4697, t = 0, i = 0;

function play(fixLat, fixLon, acc, kmh) {
  const mps = Math.fround(kmh / 3.6); // the Kotlin Fix keeps speed as a Float
  out.push(`F ${t} ${fixLat} ${fixLon} ${acc} ${mps}`);
  const s = mgr.update({ lat: fixLat, lon: fixLon, t, accuracyM: acc, speedKmH: mps * 3.6 });
  const caught = s.events.some((e) => e.type === 'caught') ? 1 : 0;
  out.push(`S ${mgr.lives} ${mgr.vehiclePaused ? 1 : 0} ${mgr.over ? 1 : 0} ${mgr.zombies.length} ${caught}`);
  if (i % 5 === 0) out.push('Z ' + mgr.zombies.map((z) => `${z.id} ${z.lat} ${z.lon}`).join(' '));
  i++; t += 1000;
}

play(lat, lon, 8, 0); // the start
for (const leg of legs) {
  if (leg === 'glitch') { const g = destination(lat, lon, 90, 500); play(g.lat, g.lon, 8, 5); continue; }
  const [bearing, kmh, seconds, acc] = leg;
  for (let k = 0; k < seconds; k++) {
    const p = destination(lat, lon, bearing, kmh / 3.6);
    lat = p.lat; lon = p.lon;
    play(lat, lon, acc, kmh);
  }
}
const file = path.join(root, 'chase', 'src', 'test', 'resources', 'com', 'runz', 'chase', 'endless-trace.txt');
fs.writeFileSync(file, out.join('\n') + '\n');
const states = out.filter((l) => l.startsWith('S ')).map((l) => l.split(' ').map(Number));
console.log(`fixes ${i}, catches ${states.filter((s) => s[5]).length}, frozen fixes ${states.filter((s) => s[2]).length}, over ${mgr.over}, lives ${mgr.lives}, max zombies ${Math.max(...states.map((s) => s[4]))}`);
