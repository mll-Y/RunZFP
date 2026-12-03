'use strict';
/*
 * Idea 3: Q-learning for the zombies.   Run:  node train-rl.js
 * The zombie learns by trial and error in a small simulator how to aim while chasing a runner.
 *   state  = (distance bin, runner heading relative to the line zombie->runner)   [rlState in the engine]
 *   action = aim offset from the runner: -60, -30, 0, +30, +60 degrees
 *   reward = +50 for a catch, shaped by distance closed (potential-based), -0.02 per second
 * (the runner's speed is part of the state too: a slow runner needs a different tactic than a fast one)
 * Writes qtable.json (loaded by the game) and rl-learning-curve.csv (for the report).
 */
const fs = require('fs');
const { RL, rlState } = require('./zombiesnew-gamemode');

const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
const rad = (a) => (a * Math.PI) / 180;
const norm = (a) => ((a % 360) + 360) % 360;
const brg = (ax, ay, bx, by) => norm((Math.atan2(bx - ax, by - ay) * 180) / Math.PI);   // clockwise from north

const N_STATES = (RL.DIST_BINS.length + 1) * RL.ANGLE_BINS * (RL.SPEED_BINS_KMH.length + 1), N_ACT = RL.ACTIONS_DEG.length;
const CATCH_M = 20, MAX_STEPS = 180, GAMMA = 0.97;
const EPISODES = 80000, EVAL_EVERY = 5000, EVAL_EPISODES = 500;
const alphaAt = (ep) => Math.max(0.02, 0.2 * (1 - ep / EPISODES));   // learn fast at first, then settle
const TYPES = ['straight', 'wander', 'loop', 'evader'];

// zombie speed: same rule as the engine (MEDIUM): faster the further away (FR-04)
const zombieMS = (d) => Math.min(12, 7 + (4 * Math.max(0, d - CATCH_M)) / 100) / 3.6;

function newRunner(type, rng) {
  const kmh = type === 'evader' ? 5 + rng() * 4 : 5 + rng() * 9;   // runners from 5 to 14 km/h
  return { type, speed: kmh / 3.6, heading: rng() * 360, turn: (rng() < 0.5 ? -1 : 1) * (2 + rng() * 4), x: 0, y: 0 };
}
function stepRunner(r, z, rng) {
  if (r.type === 'wander') r.heading += (rng() - 0.5) * 40;
  else if (r.type === 'loop') r.heading += r.turn;
  else if (r.type === 'evader' && Math.hypot(z.x - r.x, z.y - r.y) < 80) r.heading = brg(z.x, z.y, r.x, r.y) + (rng() - 0.5) * 40;
  r.heading = norm(r.heading);
  r.x += Math.sin(rad(r.heading)) * r.speed; r.y += Math.cos(rad(r.heading)) * r.speed;
}

// One chase. choose(state) -> action index.  learn(s, a, reward, s2, done) is optional.
function episode(rng, type, choose, learn, alpha) {
  const r = newRunner(type, rng), startB = rng() * 360, startD = 40 + rng() * 110;
  const z = { x: Math.sin(rad(startB)) * startD, y: Math.cos(rad(startB)) * startD };
  for (let t = 0; t < MAX_STEPS; t++) {
    const d = Math.hypot(r.x - z.x, r.y - z.y), los = brg(z.x, z.y, r.x, r.y);
    const s = rlState(d, r.heading, los, r.speed * 3.6), a = choose(s);
    const aim = rad(los + RL.ACTIONS_DEG[a]), v = zombieMS(d);
    z.x += Math.sin(aim) * v; z.y += Math.cos(aim) * v;
    stepRunner(r, z, rng);
    const d2 = Math.hypot(r.x - z.x, r.y - z.y), caught = d2 <= CATCH_M, escaped = d2 > 400;
    // potential-based shaping (0.05 * (d - gamma*d2)): closing distance is rewarded without changing the best policy
    if (learn) learn(s, a, 0.05 * (d - GAMMA * d2) - 0.02 + (caught ? 50 : 0), rlState(d2, r.heading, brg(z.x, z.y, r.x, r.y), r.speed * 3.6), caught || escaped);
    if (caught) return { caught: true, steps: t + 1 };
    if (escaped) break;
  }
  return { caught: false, steps: MAX_STEPS };
}

const Q = Array.from({ length: N_STATES }, () => new Array(N_ACT).fill(0));
const greedy = (s) => { let b = 2; for (let a = 0; a < N_ACT; a++) if (Q[s][a] > Q[s][b]) b = a; return b; };

// same scenarios every time (fixed seed) so policies are compared fairly
function evaluate(choose) {
  const rng = mulberry(999), byType = {};
  for (const ty of TYPES) byType[ty] = { n: 0, caught: 0, steps: 0 };
  for (let i = 0; i < EVAL_EPISODES; i++) {
    const ty = TYPES[i % TYPES.length], res = episode(rng, ty, choose, null);
    byType[ty].n++; if (res.caught) { byType[ty].caught++; byType[ty].steps += res.steps; }
  }
  let n = 0, c = 0;
  for (const ty of TYPES) { n += byType[ty].n; c += byType[ty].caught; }
  return { rate: c / n, byType };
}

// ---- training
const rng = mulberry(2026), curve = [['episodes', 'catch_rate_greedy']];
for (let ep = 0; ep <= EPISODES; ep++) {
  if (ep % EVAL_EVERY === 0) { const e = evaluate(greedy); curve.push([ep, e.rate.toFixed(3)]); console.log(`episode ${String(ep).padStart(6)}  catch rate ${(e.rate * 100).toFixed(1)}%`); }
  const eps = Math.max(0.05, 1 - ep / (EPISODES * 0.8));                  // explore a lot at first, less later
  const type = TYPES[Math.floor(rng() * TYPES.length)];
  episode(rng, type,
    (s) => (rng() < eps ? Math.floor(rng() * N_ACT) : greedy(s)),
    (s, a, reward, s2, done) => { Q[s][a] += alphaAt(ep) * ((done ? reward : reward + GAMMA * Math.max(...Q[s2])) - Q[s][a]); });
}

// ---- results
const direct = evaluate(() => 2);
const randomPol = (() => { const rr = mulberry(5); return evaluate(() => Math.floor(rr() * N_ACT)); })();
const learned = evaluate(greedy);
console.log('\nCatch rate on 500 fixed test chases (same scenarios for every policy):');
console.log('Policy        | all    | ' + TYPES.map((t) => t.padEnd(8)).join(' | '));
for (const [name, e] of [['Random', randomPol], ['Direct chase', direct], ['Q-learned', learned]]) {
  console.log(`${name.padEnd(13)} | ${(e.rate * 100).toFixed(1).padStart(5)}% | ` + TYPES.map((t) => `${((e.byType[t].caught / e.byType[t].n) * 100).toFixed(0).padStart(6)}% `).join(' | '));
}
fs.writeFileSync('qtable.json', JSON.stringify(Q.map((row) => row.map((v) => +v.toFixed(4)))));
fs.writeFileSync('rl-learning-curve.csv', curve.map((r) => r.join(',')).join('\n'));
console.log('\nWrote qtable.json and rl-learning-curve.csv');
