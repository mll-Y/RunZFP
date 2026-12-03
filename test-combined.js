'use strict';
/*
 * All three ideas together.   Run:  node test-combined.js
 * Same simulated players, four kinds of zombie brain:
 *   Direct only      = no AI (baseline: always run straight at the runner)
 *   Prediction only  = idea 1 (sequence model predicts the route, zombie cuts it off)
 *   Q-policy only    = idea 3 (Q-learning policy trained by train-rl.js)
 *   Combined         = idea 2: the bandit chooses between Direct / Intercept / Ambush / Q-policy per chase
 * Each player does 25 runs in a row; models are saved between runs like on the phone.
 * Score = catch rate (catches / (catches + escapes)) and average survival time per run (max 800 s).
 */
const fs = require('fs');
const { ChaseManager, destination, distanceM, bearingDeg } = require('./zombiesnew-gamemode');
const qTable = JSON.parse(fs.readFileSync('qtable.json', 'utf8'));
const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
const ORIGIN = { lat: 51.4416, lon: 5.4697 };
const LOOP = [[90, 400], [0, 400], [270, 400], [180, 400]];

// simulated players: fix every 2 s
function makeBot(type, rng) {
  const kmh = 10 + rng() * 3;                     // 10-13 km/h: faster than a zombie that is close by
  let lat = ORIGIN.lat, lon = ORIGIN.lon, heading = 90, leg = 0, legDone = 0, t = 0;
  return (snap) => {
    const step = (kmh / 3.6) * 2;
    if (type === 'wanderer') heading += (rng() - 0.5) * 50;
    else { heading = LOOP[leg][0]; legDone += step; if (legDone >= LOOP[leg][1]) { leg = (leg + 1) % 4; legDone = 0; } }
    if (type === 'dodger' && snap) {                                    // runs away from a zombie that is close
      const near = snap.zombies.filter((z) => z.state === 'AGGRO' && z.distM < 80).sort((a, b) => a.distM - b.distM)[0];
      if (near) heading = bearingDeg(near.lat, near.lon, lat, lon);
    }
    const p = destination(lat, lon, heading, step); lat = p.lat; lon = p.lon; t += 2000;
    return { lat, lon, t, accuracyM: 8, speedKmH: kmh };
  };
}

function simulate(botType, tactics, seed) {
  const rng = mulberry(seed);
  let model = null, caught = 0, escaped = 0, lastStats = null, survived = 0;
  for (let run = 0; run < 25; run++) {
    const chase = new ChaseManager({ model, qTable, tactics, rng });
    chase.start('MEDIUM', 'ENDLESS');
    const bot = makeBot(botType, rng);
    let snap = null;
    for (let i = 0; i < 400; i++) {
      snap = chase.update(bot(snap));
      for (const e of snap.events) {
        if (e.type === 'caught') caught++;
        if (e.type === 'state' && e.state === 'SEARCH' && e.why.startsWith('runner outpaced')) escaped++;
      }
      if (snap.mode === 'OVER') break;
    }
    lastStats = snap.tactics; survived += snap.survivedS;
    model = JSON.parse(JSON.stringify(chase.end()));
  }
  return { caught, escaped, rate: caught / Math.max(1, caught + escaped), survived: survived / 25, stats: lastStats };
}

const BRAINS = [['Direct only (no AI)', ['DIRECT']], ['Prediction only', ['INTERCEPT']], ['Q-policy only', ['LEARNED']], ['Combined (bandit)', null]];
const PLAYERS = [['habit', 'Creature of habit (same loop every run)'], ['wanderer', 'Wanderer (random turns)'], ['dodger', 'Dodger (runs away from close zombies)']];
const SEEDS = [11, 22, 33];   // repeat with 3 seeds and average

console.log('Catch rate / average survival per run (s), 25 runs per player, average of 3 seeds. Lower survival = zombies better.\n');
console.log('Player'.padEnd(42) + BRAINS.map(([n]) => n.padEnd(21)).join(''));
let combinedStats = {};
for (const [type, label] of PLAYERS) {
  let row = label.padEnd(42);
  for (const [name, tactics] of BRAINS) {
    const rs = SEEDS.map((sd) => simulate(type, tactics, sd));
    const rate = rs.reduce((a, r) => a + r.rate, 0) / rs.length;
    const surv = rs.reduce((a, r) => a + r.survived, 0) / rs.length;
    row += `${(rate * 100).toFixed(0)}% / ${surv.toFixed(0)} s`.padEnd(21);
    if (!tactics) combinedStats[type] = rs[0].stats;
  }
  console.log(row);
}
console.log('\nWhat the bandit believed after 25 runs (seed 11): estimated catch rate per tactic (tries)');
for (const [type, label] of PLAYERS) {
  console.log(label.padEnd(42) + combinedStats[type].map((s) => `${s.tactic} ${(s.catchRate * 100).toFixed(0)}% (${s.tries})`).join('   '));
}
