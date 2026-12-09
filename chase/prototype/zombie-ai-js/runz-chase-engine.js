'use strict';
/*
 * RunZ chase engine. Plain JS, no dependencies, runs entirely on the phone (FR-08).
 *
 *  - PathPredictor: learns where the runner went on earlier runs (grid + 8 compass bins).
 *      First runs: no data -> zombies aim at a random-walk guess of the runner's path.
 *      Later runs: zombies aim at the path the runner has historically taken from that spot.
 *  - Zombie: state machine IDLE -> AGGRO -> SEARCH -> IDLE (+ RETREAT after a catch).
 *  - ChaseManager: spawning (FR-09/10), difficulty (FR-20), vehicle pause (FR-21),
 *      catch rules (FR-07, NFR-09), safe limits.
 */

// ---------------------------------------------------------------- tuning
const SAFE = {
  RUN_MAX_KMH: 22,          // FR-21: faster than this for PAUSE_DEBOUNCE_S = bike/car -> pause
  RESUME_BELOW_KMH: 18,     // hysteresis so it doesn't flicker around the limit
  PAUSE_DEBOUNCE_S: 5,
  ZOMBIE_ABS_MAX_KMH: 16,   // no zombie ever exceeds this, whatever the difficulty
  MIN_SPAWN_DIST_M: 80,     // never spawn on top of the runner
  MAX_SPAWN_DIST_M: 200,
  INITIAL_SPAWN_MIN_M: 50,  // the opening wave is closer; later waves keep the regular range
  INITIAL_SPAWN_MAX_M: 120,
  STOPPED_BELOW_KMH: 1.5,   // runner waiting at a traffic light etc.
  STOPPED_AFTER_S: 5,
  HOLD_DIST_M: 55,          // while the runner stands still zombies stop this far away
  MAX_JUMP_M: 50,           // a fix this far from the previous one AND implying > MAX_JUMP_KMH is a glitch
  MAX_JUMP_KMH: 40,
  JUMP_ACCEPT_FIXES: 3,     // glitch is accepted as real after this many consecutive fixes agree
  MAX_GPS_ACCURACY_M: 40,   // worse fix -> freeze everything (no unfair catches)
  CATCH_MIN_M: 20,          // catch zone clamped to 20-35 m
  CATCH_MAX_M: 35,
  CATCH_ACCURACY_FACTOR: 2.5,
  CATCH_CONFIRM_UPDATES: 2, // inside the zone on 2 consecutive fixes (ignores single GPS jumps)
  RETREAT_DIST_M: 80,
  LIVES: 3,
  FAR_DESPAWN_M: 400,       // zombies this far behind are removed (new ones keep coming from other sides)
  SUPPLY_SAFEHOUSE_DISTANCE_M: 300,
  PICKUP_MIN_M: 25,         // pickup radius = 2.5 x GPS accuracy, clamped to this range
  PICKUP_MAX_M: 40,                 // FR-07: 3 catches end the run
};

// FR-20. speed(d) = baseKmH + boostPer100m * (distance beyond catch zone)/100, capped (FR-04).
const DIFFICULTY = {
  EASY:   { surviveS: 600,  goalM: 1000, supplyDistanceM: 1000, graceS: 30, baseKmH: 8, maxKmH: 14,  boostPer100m: 2, aggroM: 30,  loseMarginM: 30, searchS: 15, startZombies: 2, openingBonus: 1, maxZombies: 10, spawnEveryS: 60, lookaheadS: 4,  minConfidence: 0.6 },
  MEDIUM: { surviveS: 1200, goalM: 2000, supplyDistanceM: 2000, graceS: 20, baseKmH: 10, maxKmH: 16, boostPer100m: 4, aggroM: 80,  loseMarginM: 20, searchS: 20, startZombies: 3, openingBonus: 1, maxZombies: 20, spawnEveryS: 30, lookaheadS: 8, minConfidence: 0.45 },
  HARD:   { surviveS: 1800, goalM: 5000, supplyDistanceM: 5000, graceS: 5, baseKmH: 12, maxKmH: 20, boostPer100m: 6, aggroM: 130, loseMarginM: 20, searchS: 30, startZombies: 4, openingBonus: 1, maxZombies: 30, spawnEveryS: 15, lookaheadS: 15, minConfidence: 0.3 },
};
const SUPPLY_COUNT_MAX = { EASY: 5, MEDIUM: 5, HARD: 5 };

// Endless has no difficulty choice and no timer: one fixed setup that gets harder the longer you survive
const ENDLESS_CONFIG = { graceS: 60, baseKmH: 10, maxKmH: 18, boostPer100m: 4, aggroM: 30, loseMarginM: 25, searchS: 20,
  startZombies: 2, openingBonus: 1, maxZombies: 25, spawnEveryS: 30, lookaheadS: 15, minConfidence: 0.4, goalM: Infinity, surviveS: Infinity };
const GAME_MODES = ['SAFEHOUSE', 'ENDLESS', 'SUPPLY_RUN'];
const LEGACY_GAME_MODES = { DISTANCE: 'SAFEHOUSE' };
const IDLE_KMH = 4.5;        // idle zombies shamble toward the runner
const CELL_M = 35;           // prediction grid size
const STEP_M = 40;           // prediction step length
const RANDOM_TURN_DEG = 40;  // random-walk wobble per step when there is no history
const MIN_SAMPLES = 2;       // fewer past passes than this in a cell -> not enough to trust

// ---------------------------------------------------------------- geo helpers
const R = 6371000;
const toRad = (a) => (a * Math.PI) / 180;
const toDeg = (a) => (a * 180) / Math.PI;
const norm360 = (a) => ((a % 360) + 360) % 360;
const angleDiff = (a, b) => ((norm360(a) - norm360(b) + 540) % 360) - 180;

function distanceM(lat1, lon1, lat2, lon2) {
  const dLat = toRad(lat2 - lat1), dLon = toRad(lon2 - lon1);
  const a = Math.sin(dLat / 2) ** 2 +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function bearingDeg(lat1, lon1, lat2, lon2) {
  const y = Math.sin(toRad(lon2 - lon1)) * Math.cos(toRad(lat2));
  const x = Math.cos(toRad(lat1)) * Math.sin(toRad(lat2)) -
    Math.sin(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.cos(toRad(lon2 - lon1));
  return norm360(toDeg(Math.atan2(y, x)));
}

function destination(lat, lon, bearing, meters) {
  const d = meters / R, b = toRad(bearing), p1 = toRad(lat), l1 = toRad(lon);
  const p2 = Math.asin(Math.sin(p1) * Math.cos(d) + Math.cos(p1) * Math.sin(d) * Math.cos(b));
  const l2 = l1 + Math.atan2(Math.sin(b) * Math.sin(d) * Math.cos(p1),
    Math.cos(d) - Math.sin(p1) * Math.sin(p2));
  return { lat: toDeg(p2), lon: toDeg(l2) };
}

function blendAngle(oldA, newA, w) { // w = weight of the new angle
  const x = (1 - w) * Math.cos(toRad(oldA)) + w * Math.cos(toRad(newA));
  const y = (1 - w) * Math.sin(toRad(oldA)) + w * Math.sin(toRad(newA));
  return norm360(toDeg(Math.atan2(y, x)));
}

// ---------------------------------------------------------------- path prediction
class PathPredictor {
  // order 2 = context is (cell, heading you arrived with); order 1 = cell only. Order 2 backs off to order 1.
  constructor(rng = Math.random, saved = null, order = 2) {
    this.rng = rng; this.order = order;
    this.cells2 = saved && saved.cells2 ? saved.cells2 : {}; // "row,col|prevBin" -> 8 counts
    this.cells = saved ? saved.cells : {}; // "row,col" -> 8 counts (N, NE, E, ...)
    this.runs = saved ? saved.runs : 0;
    this.lat0 = saved ? saved.lat0 : null;
  }

  toJSON() { return { cells: this.cells, cells2: this.cells2, runs: this.runs, lat0: this.lat0 }; } // store on phone

  _key(lat, lon) {
    const dLat = CELL_M / 111320;
    const dLon = dLat / Math.cos(toRad(this.lat0));
    return [Math.floor(lat / dLat), Math.floor(lon / dLon)];
  }

  // Learn one accepted movement immediately, without waiting for the run to end.
  learnSegment(a, b, previous = null) {
    if (!a || !b || distanceM(a.lat, a.lon, b.lat, b.lon) > 60) return;
    if (this.lat0 === null) this.lat0 = a.lat;
    const bin = Math.round(bearingDeg(a.lat, a.lon, b.lat, b.lon) / 45) % 8;
    const [r, c] = this._key(a.lat, a.lon);
    const k = `${r},${c}`;
    (this.cells[k] = this.cells[k] || new Array(8).fill(0))[bin]++;
    if (previous && distanceM(previous.lat, previous.lon, a.lat, a.lon) <= 60) {
      const pb = Math.round(bearingDeg(previous.lat, previous.lon, a.lat, a.lon) / 45) % 8;
      const k2 = `${k}|${pb}`;
      (this.cells2[k2] = this.cells2[k2] || new Array(8).fill(0))[bin]++;
    }
  }

  // Learn from one finished run: for each step, "from this cell the runner went that way".
  learn(track) {
    if (track.length < 3) return;
    if (this.lat0 === null) this.lat0 = track[0].lat;
    for (let i = 0; i < track.length - 1; i++) {
      const a = track[i], b = track[i + 1];
      this.learnSegment(a, b, i > 0 ? track[i - 1] : null);
    }
    this.runs++;
  }

  finishRun() {
    this.runs++;
  }

  // Counts of past headings around here (own cell weight 1, 8 neighbours weight 0.5).
  _bins(lat, lon, table = this.cells, suffix = '', spread = true) {
    const out = new Array(8).fill(0);
    if (this.lat0 === null) return out;
    const [r, c] = this._key(lat, lon);
    const reach = spread ? 1 : 0; // spread = also look at the 8 neighbouring cells (weight 0.5)
    for (let dr = -reach; dr <= reach; dr++) {
      for (let dc = -reach; dc <= reach; dc++) {
        const cell = table[`${r + dr},${c + dc}${suffix}`];
        if (!cell) continue;
        const w = dr || dc ? 0.5 : 1;
        for (let b = 0; b < 8; b++) out[b] += w * cell[b];
      }
    }
    return out;
  }

  _pick(bins, heading, minConf) { // most common past heading; heading != null filters out U-turns (> 100 deg)
    let total = 0, best = -1, bestW = 0;
    for (let b = 0; b < 8; b++) {
      if (!bins[b] || (heading !== null && Math.abs(angleDiff(b * 45, heading)) > 100)) continue;
      total += bins[b];
      if (bins[b] > bestW) { bestW = bins[b]; best = b; }
    }
    if (best >= 0 && total >= MIN_SAMPLES) {
      const confidence = (bestW / total) * Math.min(1, total / 6);
      if (confidence >= minConf) return { source: 'history', heading: best * 45, confidence };
    }
    return null;
  }

  // Next heading. Order 2 first: what did the runner do here after arriving with THIS heading?
  // Not enough data -> back off to order 1 (cell only). Still nothing -> 'random' (keep heading + wobble).
  _next(lat, lon, heading, minConf) {
    if (this.order >= 2) {
      const pb = Math.round(norm360(heading) / 45) % 8;
      const hit = this._pick(this._bins(lat, lon, this.cells2, `|${pb}`, false), null, minConf); // exact cell only
      if (hit) return hit;
    }
    return this._pick(this._bins(lat, lon), heading, minConf) || { source: 'random', heading, confidence: 0 };
  }

  // Predicted route from the runner's position/heading, `horizonM` long.
  predictPath(lat, lon, heading, horizonM, minConf) {
    const points = [];
    let h = heading, la = lat, lo = lon, used = 0;
    for (let along = STEP_M; along <= horizonM; along += STEP_M) {
      const n = this._next(la, lo, h, minConf);
      if (n.source === 'history') { h = n.heading; used++; }
      else h = norm360(h + (this.rng() - 0.5) * RANDOM_TURN_DEG);
      const p = destination(la, lo, h, STEP_M);
      la = p.lat; lo = p.lon;
      points.push({ lat: la, lon: lo, alongM: along });
    }
    const source = points.length && used / points.length >= 0.5 ? 'history' : 'random';
    return { points, source };
  }
}

// ---------------------------------------------------------------- learning: tactic bandit + Q-policy
const TACTICS = ['DIRECT', 'INTERCEPT', 'AMBUSH'];
const TACTICS_WITH_Q = [...TACTICS, 'LEARNED'];

// Idea 2: multi-armed bandit (Thompson sampling). Every tactic has a Beta(1+catches, 1+escapes) belief about
// how often it catches THIS player. A zombie samples one value per tactic and uses the highest, so good tactics
// get used more, but unproven ones still get tried. Stored on the phone with the player's model.
class TacticBandit {
  constructor(rng = Math.random, saved = null) {
    this.rng = rng;
    this.stats = saved ? saved.stats : {};
    for (const t of TACTICS_WITH_Q) if (!this.stats[t]) this.stats[t] = { wins: 0, losses: 0 };
  }
  _gamma(k) { let g = 0; for (let i = 0; i < k; i++) g -= Math.log(1 - this.rng()); return g; } // Gamma(k), integer k
  _beta(a, b) { const x = this._gamma(a), y = this._gamma(b); return x / (x + y); }
  choose(options) {
    let best = options[0], bestV = -1;
    for (const t of options) {
      const v = this._beta(1 + this.stats[t].wins, 1 + this.stats[t].losses);
      if (v > bestV) { bestV = v; best = t; }
    }
    return best;
  }
  report(tactic, caught) { // caught = the chase ended in a catch; false = the runner escaped
    const s = this.stats[tactic];
    if (!s) return;
    if (caught) s.wins++; else s.losses++;
    if (s.wins + s.losses > 100) { s.wins = Math.round(s.wins / 2); s.losses = Math.round(s.losses / 2); } // keep adapting
  }
  summary() {
    return Object.keys(this.stats).map((t) => {
      const { wins, losses } = this.stats[t];
      return { tactic: t, tries: wins + losses, catchRate: (wins + 1) / (wins + losses + 2) };
    });
  }
  toJSON() { return { stats: this.stats }; }
}

// Idea 3: tabular Q-learning. State = (distance bin, runner heading relative to the line from zombie to runner).
// Action = how far to aim left/right of the runner. The Q-table is trained offline by train-rl.js.
const RL = { DIST_BINS: [25, 50, 100, 200], ANGLE_BINS: 8, SPEED_BINS_KMH: [7, 10, 12], ACTIONS_DEG: [-60, -30, 0, 30, 60] };
function rlState(distM, runnerHeadingDeg, losDeg, runnerKmH = 8) {
  let d = 0, sp = 0;
  while (d < RL.DIST_BINS.length && distM > RL.DIST_BINS[d]) d++;
  while (sp < RL.SPEED_BINS_KMH.length && runnerKmH > RL.SPEED_BINS_KMH[sp]) sp++;
  const a = Math.round(norm360(runnerHeadingDeg - losDeg) / 45) % RL.ANGLE_BINS;
  return (d * RL.ANGLE_BINS + a) * (RL.SPEED_BINS_KMH.length + 1) + sp;
}
class QPolicy {
  constructor(table) { this.q = table; }
  best(state) { // ties (unvisited states) -> aim straight at the runner
    const row = this.q[state];
    let best = 2;
    for (let a = 0; a < row.length; a++) if (row[a] > row[best]) best = a;
    return best;
  }
  aim(z, pl, d) { // point the zombie should walk toward
    if (pl.heading === null) return pl;
    const los = bearingDeg(z.lat, z.lon, pl.lat, pl.lon);
    const a = this.best(rlState(d, pl.heading, los, pl.speedKmH));
    return destination(z.lat, z.lon, norm360(los + RL.ACTIONS_DEG[a]), Math.min(d, 50));
  }
}

// ---------------------------------------------------------------- zombie
class Zombie {
  constructor(id, lat, lon, cfg) {
    this.id = id; this.lat = lat; this.lon = lon; this.cfg = cfg;
    this.state = 'IDLE';
    this.speedKmH = 0;
    this.searchLeftS = 0;
    this.touchCount = 0;
    this.lastTarget = null;
    this.motion = null;
    this.tactic = 'INTERCEPT'; this.reported = true; // reported = result of this chase already given to the bandit
    this.why = 'just spawned';
  }

  distTo(p) { return distanceM(this.lat, this.lon, p.lat, p.lon); }

  _set(state, why, emit) {
    this.state = state; this.touchCount = 0; this.why = why;
    emit('state', { zombieId: this.id, state, why });
  }

  _engage(ctx, why, emit) { // a new chase starts: the bandit picks the tactic
    this.tactic = ctx.chooseTactic();
    this.reported = false;
    this._set('AGGRO', `${why}; tactic ${this.tactic}`, emit);
    emit('tactic-chosen', { zombieId: this.id, tactic: this.tactic });
  }

  // Move toward target; never step past it, never inside HOLD_DIST_M of a standing runner.
  _approach(target, kmh, dt, ctx, distToPlayer) {
    let m = Math.min((kmh / 3.6) * dt, distanceM(this.lat, this.lon, target.lat, target.lon));
    if (ctx.hold) m = Math.min(m, Math.max(0, distToPlayer - SAFE.HOLD_DIST_M));
    if (m <= 0) return;
    const p = destination(this.lat, this.lon, bearingDeg(this.lat, this.lon, target.lat, target.lon), m);
    this.lat = p.lat; this.lon = p.lon;
  }

  update(ctx, dt, emit) {
    const from = { lat: this.lat, lon: this.lon };
    const p = ctx.player, d = this.distTo(p), cfg = this.cfg;
    if (ctx.grace && this.state !== 'RETREAT') {
      this._set('RETREAT', 'runner was caught: backing off', emit);
    }
    switch (this.state) {
      case 'IDLE':
        if (d <= cfg.aggroM) {
          this._engage(ctx, `runner inside aggro radius (${d.toFixed(0)} m <= ${cfg.aggroM} m)`, emit);
          break;
        }
        this.speedKmH = IDLE_KMH;
        if (!ctx.hold) this._approach(p, IDLE_KMH, dt, ctx, d);
        this.why = ctx.hold ? 'IDLE: holding position while runner is stationary' : 'IDLE: shambling toward runner';
        break;

      case 'AGGRO':
        if (d > cfg.aggroM + cfg.loseMarginM) {
          this.searchLeftS = cfg.searchS;
          if (!this.reported) { ctx.report(this.tactic, false); this.reported = true; } // runner escaped
          this._set('SEARCH', `runner outpaced us (${d.toFixed(0)} m away)`, emit);
          break;
        }
        this._chase(ctx, d, dt);
        break;

      case 'SEARCH':
        this.searchLeftS -= dt;
        if (d <= cfg.aggroM) {
          this._engage(ctx, 'found the runner again during search', emit);
        } else if (this.searchLeftS <= 0) {
          this._set('IDLE', 'lost the runner completely', emit);
        } else {
          this.speedKmH = cfg.baseKmH;
          if (this.lastTarget) this._approach(this.lastTarget, cfg.baseKmH, dt, ctx, d);
          this.why = `SEARCH: heading to last known target, ${this.searchLeftS.toFixed(0)} s left`;
        }
        break;

      case 'RETREAT':
        if (!ctx.grace) { this._set('IDLE', 'grace period over', emit); break; }
        this.speedKmH = cfg.baseKmH;
        if (d < SAFE.RETREAT_DIST_M) {
          const away = destination(this.lat, this.lon, bearingDeg(p.lat, p.lon, this.lat, this.lon), 50);
          this._approach(away, cfg.baseKmH, dt, { hold: false }, d);
        }
        this.why = 'RETREAT: giving the runner room after a catch';
        break;
    }
    this.motion = {
      from,
      to: { lat: this.lat, lon: this.lon },
      durationMs: Math.max(0, dt * 1000),
    };
  }

  _chase(ctx, d, dt) {
    const speed = ctx.speedFor(d, this.cfg);
    let target = ctx.player, how = 'straight at runner';
    if (this.tactic === 'LEARNED' && ctx.qPolicy) {
      target = ctx.qPolicy.aim(this, ctx.player, d);
      how = 'following the learned Q-policy';
    } else if (this.tactic !== 'DIRECT' && d > ctx.directRangeM && ctx.path) {
      const ambush = this.tactic === 'AMBUSH';
      const hit = ctx.intercept(this, speed, ambush ? 'last' : 'first');
      if (hit) { target = hit; how = `${ambush ? 'ambushing far ahead on' : 'cutting off via'} ${ctx.path.source} prediction`; }
    }
    this.lastTarget = { lat: target.lat, lon: target.lon };
    this.speedKmH = speed;
    this._approach(target, speed, dt, ctx, d);
    this.why = `AGGRO [${this.tactic}]: ${how}; ${speed.toFixed(1)} km/h because runner is ${d.toFixed(0)} m away`;
  }
}

class ChaseManager {
  // model = what end() returned last time (predictor + bandit); an old predictor-only save still works.
  constructor({ predictor, bandit, model = null, qTable = null, tactics = null, rng = Math.random, onEvent = () => {} } = {}) {
    this.tacticOptions = tactics; // e.g. ['DIRECT'] forces one tactic (for experiments); null = bandit chooses from all
    const savedPredictor = model ? (model.predictor || (model.cells ? model : null)) : null;
    this.predictor = predictor || new PathPredictor(rng, savedPredictor);
    this.bandit = bandit || new TacticBandit(rng, model ? model.bandit : null);
    this.qPolicy = qTable ? new QPolicy(qTable) : null;
    this.rng = rng; this.onEvent = onEvent;
    this.cfg = null;
  }

  setQPolicy(table) { this.qPolicy = table ? new QPolicy(table) : null; } // adds the 'LEARNED' tactic

  // FR-20: the difficulty is really used now.
  // gameMode: 'SAFEHOUSE' | 'ENDLESS' | 'SUPPLY_RUN' ('DISTANCE' remains a legacy alias)
  // opts (supply run, optional): { supplyCount, checkpoints, warehouse }
  start(difficulty = 'MEDIUM', gameMode = 'SAFEHOUSE', opts = {}) {
    const selectedMode = LEGACY_GAME_MODES[gameMode] || gameMode;
    if (!GAME_MODES.includes(selectedMode)) throw new Error(`Unknown game mode: ${gameMode}`);
    const cfg = selectedMode === 'ENDLESS' ? ENDLESS_CONFIG : DIFFICULTY[difficulty];   // endless: no difficulty
    if (!cfg) throw new Error(`Unknown difficulty: ${difficulty}`);
    this.difficulty = selectedMode === 'ENDLESS' ? null : difficulty; this.cfg = cfg;
    this.zombies = []; this.nextId = 1; this.spawnCount = 0;
    this.lives = SAFE.LIVES; this.over = false; this.won = false; this.distanceM = 0; this.lastMovedM = 0;
    this.activeS = 0; this.graceLeftS = 0;
    this.vehiclePaused = false; this.gpsWeak = false;
    this.overS = 0; this.underS = 0; this.stillS = 0;
    this.player = null; this.lastFix = null; this.track = [];
    this.runRecorded = false;
    this.sectorBag = []; this.lastSector = -1;
    this.path = null; this.jump = null;
    this.gameMode = selectedMode;
    this.safehouseTarget = null;
    const maxSupplies = SUPPLY_COUNT_MAX[difficulty];
    const requestedSupplies = opts.supplyCount == null ? maxSupplies : Number(opts.supplyCount);
    if (selectedMode === 'SUPPLY_RUN' && (!Number.isInteger(requestedSupplies) || requestedSupplies < 1)) {
      throw new Error('Supply count must be a positive whole number');
    }
    this.supplyCount = selectedMode === 'SUPPLY_RUN' ? Math.min(requestedSupplies, maxSupplies) : 0;
    this.checkpoints = opts.checkpoints
      ? opts.checkpoints.slice(0, this.supplyCount).map((c, i) => ({ lat: c.lat, lon: c.lon, name: c.name || `Supply ${i + 1}`, collected: false }))
      : null; // null = generated around the runner at the first fix
    this.warehouse = opts.warehouse || null;
    this.warehouseRevealed = false;
    this.suppliesCollected = 0;
  }

  catchRadiusM() { // NFR-09
    const acc = this.player ? this.player.accuracyM : 10;
    return Math.min(SAFE.CATCH_MAX_M, Math.max(SAFE.CATCH_MIN_M, SAFE.CATCH_ACCURACY_FACTOR * acc));
  }

  // FR-04: farther away = faster, but capped.
  speedFor(d, cfg) {
    const far = Math.max(0, d - this.catchRadiusM());
    const ramp = this.gameMode === 'ENDLESS' ? Math.min(3, this.activeS / 600) : 0; // +1 km/h per 10 min, max +3
    return Math.min(cfg.maxKmH + ramp, SAFE.ZOMBIE_ABS_MAX_KMH, cfg.baseKmH + ramp + (cfg.boostPer100m * far) / 100);
  }

  // First point on the predicted path the zombie can reach no later than the runner.
  // which = 'first': nearest point we can reach first (cut off); 'last': farthest such point (ambush).
  _intercept(z, zKmH, which = 'first') {
    const pv = Math.max(this.player.speedKmH / 3.6, 0.8), zv = zKmH / 3.6;
    let last = null;
    for (const pt of this.path.points) {
      if (distanceM(z.lat, z.lon, pt.lat, pt.lon) / zv <= pt.alongM / pv) {
        if (which === 'first') return pt;
        last = pt;
      }
    }
    return last; // null = cannot cut the runner off -> chase directly
  }

  // True if the fix is plausible. A teleport is ignored until JUMP_ACCEPT_FIXES fixes in a row agree.
  _acceptFix(fix, emit) {
    const prev = this.lastFix;
    const moved = distanceM(prev.lat, prev.lon, fix.lat, fix.lon);
    const secs = (fix.t - prev.t) / 1000;
    const kmh = secs > 0 ? (moved / secs) * 3.6 : Infinity;
    if (moved <= SAFE.MAX_JUMP_M || kmh <= SAFE.MAX_JUMP_KMH) { this.jump = null; return true; }
    const same = this.jump && distanceM(this.jump.lat, this.jump.lon, fix.lat, fix.lon) <= SAFE.MAX_JUMP_M;
    this.jump = { lat: fix.lat, lon: fix.lon, n: same ? this.jump.n + 1 : 1 };
    if (this.jump.n === 1) emit('gps-jump', { movedM: Math.round(moved) });
    if (this.jump.n >= SAFE.JUMP_ACCEPT_FIXES) { // runner really is somewhere new: re-anchor
      this.jump = null; this.lastFix = fix;
      this.player.lat = fix.lat; this.player.lon = fix.lon; this.player.heading = null;
      emit('gps-relocated');
    }
    return false; // this fix is not used for movement
  }

  _trackPlayer(fix, dt) {
    const prev = this.lastFix;
    const moved = prev ? distanceM(prev.lat, prev.lon, fix.lat, fix.lon) : 0;
    // Without a GPS speed: the distance over the real time between the fixes. dt is capped at 10 s, so after a longer
    // gap it would make a jogger look like a bike and freeze the chase (RunZ bug fix, 8 Dec 2026).
    const secs = prev ? (fix.t - prev.t) / 1000 : 0;
    const raw = Number.isFinite(fix.speedKmH) ? fix.speedKmH : secs > 0 ? (moved / secs) * 3.6 : 0;
    this.lastMovedM = moved;
    const old = this.player;
    const speedKmH = old ? 0.5 * old.speedKmH + 0.5 * raw : raw;
    let heading = old ? old.heading : null;
    if (prev && moved >= 4 && raw >= 2) {
      const b = bearingDeg(prev.lat, prev.lon, fix.lat, fix.lon);
      heading = heading === null ? b : blendAngle(heading, b, 0.6);
    }
    this.player = { lat: fix.lat, lon: fix.lon, speedKmH, heading, accuracyM: fix.accuracyM ?? 10 };
    const last = this.track[this.track.length - 1];
    if (!last || distanceM(last.lat, last.lon, fix.lat, fix.lon) >= 10) {
      const point = { lat: fix.lat, lon: fix.lon };
      const previous = this.track.length >= 2 ? this.track[this.track.length - 2] : null;
      this.track.push(point);
      if (last) this.predictor.learnSegment(last, point, previous);
    }
  }

  update(fix) {
    if (!this.cfg || this.over) return this._snapshot([]);
    const events = [];
    const emit = (type, data = {}) => { const e = { type, ...data }; events.push(e); this.onEvent(e); };
    const dt = this.lastFix ? Math.min(Math.max((fix.t - this.lastFix.t) / 1000, 0), 10) : 0;

    // safe limit: bad GPS -> freeze, no catches
    const weak = (fix.accuracyM ?? 10) > SAFE.MAX_GPS_ACCURACY_M;
    if (weak !== this.gpsWeak) { this.gpsWeak = weak; emit(weak ? 'gps-weak' : 'gps-ok'); }
    if (weak) return this._snapshot(events);

    // safe limit: sudden teleport (laptop Wi-Fi positioning, tunnels) -> ignore until it settles
    if (this.lastFix && !this._acceptFix(fix, emit)) return this._snapshot(events);

    this._trackPlayer(fix, dt);
    this.lastFix = fix;
    const pl = this.player;

    // FR-21: runner faster than running speed (bike, car) -> pause the whole chase
    if (pl.speedKmH > SAFE.RUN_MAX_KMH) { this.overS += dt; this.underS = 0; }
    else if (pl.speedKmH < SAFE.RESUME_BELOW_KMH) { this.underS += dt; this.overS = 0; }
    if (!this.vehiclePaused && this.overS >= SAFE.PAUSE_DEBOUNCE_S) {
      this.vehiclePaused = true; emit('paused', { reason: 'moving faster than running speed' });
    } else if (this.vehiclePaused && this.underS >= SAFE.PAUSE_DEBOUNCE_S) {
      this.vehiclePaused = false; emit('resumed');
    }
    if (this.vehiclePaused) return this._snapshot(events);

    // runner standing still -> zombies hold at a distance
    this.stillS = pl.speedKmH < SAFE.STOPPED_BELOW_KMH ? this.stillS + dt : 0;
    const hold = this.stillS >= SAFE.STOPPED_AFTER_S;

    this.activeS += dt;
    if (this.lastMovedM < 60) this.distanceM += this.lastMovedM;   // ignore teleports
    if (this._goalReached(emit)) {                                 // run completed
      this.over = true; this.won = true;
      emit('run-complete', { gameMode: this.gameMode, distanceM: Math.round(this.distanceM), timeS: Math.round(this.activeS) });
      return this._snapshot(events);
    }
    this.graceLeftS = Math.max(0, this.graceLeftS - dt);
    const grace = this.graceLeftS > 0;

    // prediction of the runner's route (same for all zombies this tick)
    this.path = null;
    if (pl.heading !== null && pl.speedKmH >= 2) {
      const horizon = Math.min(300, Math.max(40, this.cfg.lookaheadS * (pl.speedKmH / 3.6)));
      this.path = this.predictor.predictPath(pl.lat, pl.lon, pl.heading, horizon, this.cfg.minConfidence);
    }

    for (const z of this.zombies) {
      if (z.distTo(pl) > SAFE.FAR_DESPAWN_M) emit('despawned', { zombieId: z.id });
    }
    this.zombies = this.zombies.filter((z) => z.distTo(pl) <= SAFE.FAR_DESPAWN_M);

    if (!grace && !hold) this._spawnIfNeeded(emit);

    const catchR = this.catchRadiusM();
    const ctx = {
      player: pl, grace, hold, path: this.path,
      directRangeM: 2 * catchR,
      speedFor: (d, cfg) => this.speedFor(d, cfg),
      intercept: (z, kmh, which) => this._intercept(z, kmh, which),
      qPolicy: this.qPolicy,
      chooseTactic: () => this.bandit.choose(this.tacticOptions || (this.qPolicy ? TACTICS_WITH_Q : TACTICS)),
      report: (tactic, caught) => this.bandit.report(tactic, caught),
    };
    for (const z of this.zombies) z.update(ctx, dt, emit);

    // FR-07 / NFR-09: a catch = inside the catch zone on consecutive fixes. Not while the zombies hold back from a
    // runner who stands still: a zombie waiting at HOLD_DIST_M can be inside the widest catch zone (RunZ bug fix, 8 Dec 2026).
    if (hold) {
      for (const z of this.zombies) z.touchCount = 0;
    } else if (!grace) {
      for (const z of this.zombies) {
        if (z.state !== 'AGGRO') { z.touchCount = 0; continue; }
        z.touchCount = z.distTo(pl) <= catchR ? z.touchCount + 1 : 0;
        if (z.touchCount >= SAFE.CATCH_CONFIRM_UPDATES) { this._caught(z, emit); break; }
      }
    }
    return this._snapshot(events);
  }

  _goalReached(emit) {
    switch (this.gameMode) {
      case 'ENDLESS': return false;                               // never ends: only dying ends it
      case 'SUPPLY_RUN': return this._supplyProgress(emit);
      default: return this._safehouseProgress();
    }
  }

  _safehouseProgress() {
    if (!this.safehouseTarget) {
      const bearing = this.rng() * 360;
      this.safehouseTarget = destination(this.player.lat, this.player.lon, bearing, this.cfg.goalM);
    }
    return distanceM(this.player.lat, this.player.lon, this.safehouseTarget.lat, this.safehouseTarget.lon) <= this._pickupRadiusM();
  }

  _pickupRadiusM() {
    return Math.min(SAFE.PICKUP_MAX_M, Math.max(SAFE.PICKUP_MIN_M, SAFE.CATCH_ACCURACY_FACTOR * this.player.accuracyM));
  }

  // Supply run: take all supplies (any order) -> safehouse is revealed -> reach it to win.
  _supplyProgress(emit) {
    const pl = this.player;
    if (!this.checkpoints) {
      const minDistance = Math.min(100, this.cfg.supplyDistanceM);
      const distanceRange = this.cfg.supplyDistanceM - minDistance;
      this.checkpoints = [];
      for (let i = 0; i < this.supplyCount; i++) {
        const bearing = this.rng() * 360;
        const distance = minDistance + Math.sqrt(this.rng()) * distanceRange;
        const p = destination(pl.lat, pl.lon, bearing, distance);
        this.checkpoints.push({ lat: p.lat, lon: p.lon, name: `Supply ${i + 1}`, collected: false });
      }
      emit('checkpoints-ready', { count: this.checkpoints.length });
    }
    const r = this._pickupRadiusM();
    if (!this.warehouseRevealed) {
      for (const c of this.checkpoints) {
        if (!c.collected && distanceM(pl.lat, pl.lon, c.lat, c.lon) <= r) {
          c.collected = true; this.suppliesCollected++;
          emit('supply-collected', { name: c.name, collected: this.suppliesCollected, total: this.checkpoints.length });
        }
      }
      if (this.suppliesCollected >= this.checkpoints.length) {
        if (!this.warehouse) {
          this.warehouse = destination(pl.lat, pl.lon, this.rng() * 360, SAFE.SUPPLY_SAFEHOUSE_DISTANCE_M);
        }
        this.warehouseRevealed = true;
        emit('warehouse-revealed', { lat: this.warehouse.lat, lon: this.warehouse.lon });
      }
      return false;
    }
    return distanceM(pl.lat, pl.lon, this.warehouse.lat, this.warehouse.lon) <= r;
  }

  // The destination the UI should point the runner at.
  _target() {
    if (!this.player) return null;
    if (this.gameMode === 'SAFEHOUSE') return this.safehouseTarget && { name: 'Safehouse', ...this.safehouseTarget };
    if (this.gameMode !== 'SUPPLY_RUN') return null;
    if (this.warehouseRevealed) return { name: 'Safehouse', lat: this.warehouse.lat, lon: this.warehouse.lon };
    let best = null, bd = Infinity;
    for (const c of this.checkpoints || []) {
      const d = distanceM(this.player.lat, this.player.lon, c.lat, c.lon);
      if (!c.collected && d < bd) { bd = d; best = c; }
    }
    return best;
  }

  _objective() {
    if (!this.cfg) return null;
    const mmss = (s) => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, '0')}`;
    if (this.gameMode === 'ENDLESS') return `Endless - survived ${mmss(this.activeS)} | ${Math.round(this.distanceM)} m`;
    if (this.gameMode === 'SAFEHOUSE') {
      const remaining = this.safehouseTarget
        ? Math.round(distanceM(this.player.lat, this.player.lon, this.safehouseTarget.lat, this.safehouseTarget.lon))
        : this.cfg.goalM;
      return `Reach safehouse: ${remaining} m`;
    }
    if (this.gameMode === 'SUPPLY_RUN') {
      const total = this.checkpoints ? this.checkpoints.length : this.supplyCount;
      return this.warehouseRevealed ? 'All supplies taken: reach the safehouse!' : `Collect supplies: ${this.suppliesCollected}/${total}`;
    }
    return `Reach safehouse: ${this.cfg.goalM} m`;
  }

  // FR-07: being caught costs a life, starts a grace period, zombies back off. 0 lives = run over.
  _caught(z, emit) {
    this.lives--;
    this.graceLeftS = this.cfg.graceS;
    for (const o of this.zombies) o.touchCount = 0;
    if (!z.reported) { this.bandit.report(z.tactic, true); z.reported = true; } // this tactic caught the runner
    emit('caught', { zombieId: z.id, livesLeft: this.lives, tactic: z.tactic });
    if (this.lives <= 0) { this.over = true; emit('run-over', { reason: 'caught too many times', gameMode: this.gameMode, survivedS: Math.round(this.activeS), distanceM: Math.round(this.distanceM) }); }
  }

  // FR-09 / FR-10: more zombies over time, each from a different direction.
  _spawnIfNeeded(emit) {
    const cfg = this.cfg;
    const regularAllowed = cfg.startZombies + Math.floor(this.activeS / cfg.spawnEveryS);
    const openingCount = cfg.startZombies + (cfg.openingBonus || 0);
    const allowed = Math.min(cfg.maxZombies, Math.max(regularAllowed, this.spawnCount < openingCount ? openingCount : 0));
    while (this.zombies.length < allowed) {
      const pl = this.player;
      const initialWave = this.spawnCount < openingCount;
      let pos, how;
      // every second spawn is an ambush on the predicted route, but only once we have history
      if (!initialWave && this.predictor.runs >= 2 && this.spawnCount % 2 === 1 && pl.heading !== null) {
        const pr = this.predictor.predictPath(pl.lat, pl.lon, pl.heading, 150, this.cfg.minConfidence);
        if (pr.source === 'history') { pos = pr.points[pr.points.length - 1]; how = 'ambush on predicted route'; }
      }
      if (!pos) {
        const sector = this._nextSector();
        const bearing = norm360((pl.heading ?? 0) + sector * 45 + (this.rng() - 0.5) * 30);
        const minDist = initialWave ? SAFE.INITIAL_SPAWN_MIN_M : SAFE.MIN_SPAWN_DIST_M;
        const maxDist = initialWave ? SAFE.INITIAL_SPAWN_MAX_M : SAFE.MAX_SPAWN_DIST_M;
        const dist = minDist + this.rng() * (maxDist - minDist);
        pos = destination(pl.lat, pl.lon, bearing, dist);
        how = `sector ${sector} (${sector * 45} deg relative to runner heading)`;
      }
      const z = new Zombie(this.nextId++, pos.lat, pos.lon, cfg);
      this.zombies.push(z); this.spawnCount++;
      emit('spawned', { zombieId: z.id, how, distM: Math.round(z.distTo(pl)) });
    }
  }

  _nextSector() { // shuffled bag of 8 sectors, never the same one twice in a row
    if (!this.sectorBag.length) {
      const bag = [0, 1, 2, 3, 4, 5, 6, 7];
      for (let i = bag.length - 1; i > 0; i--) {
        const j = Math.floor(this.rng() * (i + 1));
        [bag[i], bag[j]] = [bag[j], bag[i]];
      }
      if (bag[bag.length - 1] === this.lastSector) bag.unshift(bag.pop());
      this.sectorBag = bag;
    }
    return (this.lastSector = this.sectorBag.pop());
  }

  _snapshot(events) {
    const pl = this.player;
    const target = this._target();
    const metricsFor = (location) => {
      if (!pl) return {};
      const bearing = bearingDeg(pl.lat, pl.lon, location.lat, location.lon);
      return {
        distM: distanceM(pl.lat, pl.lon, location.lat, location.lon),
        bearingDeg: bearing,
        relativeBearingDeg: pl.heading === null ? null : angleDiff(bearing, pl.heading),
      };
    };
    const targetBearing = target && pl
      ? bearingDeg(pl.lat, pl.lon, target.lat, target.lon)
      : null;
    const targetDistance = target && pl
      ? distanceM(pl.lat, pl.lon, target.lat, target.lon)
      : null;
    return {
      mode: this.won ? 'COMPLETE' : this.over ? 'OVER' : this.vehiclePaused ? 'PAUSED_VEHICLE' : this.gpsWeak ? 'GPS_WEAK'
        : this.graceLeftS > 0 ? 'GRACE' : 'RUNNING',
      lives: this.lives,
      tactics: this.bandit.summary(),
      gameMode: this.gameMode,
      objective: this._objective(),
      player: pl ? { lat: pl.lat, lon: pl.lon, heading: pl.heading } : null,
      survivedS: this.activeS,
      supplies: this.checkpoints
        ? this.checkpoints.map((c) => ({ ...c, ...metricsFor(c) }))
        : null,
      warehouse: this.warehouseRevealed
        ? { name: 'Safehouse', lat: this.warehouse.lat, lon: this.warehouse.lon, collected: this.won, ...metricsFor(this.warehouse) }
        : null,
      target: target && pl
        ? { name: target.name, lat: target.lat, lon: target.lon, distM: targetDistance, bearingDeg: targetBearing,
            relativeBearingDeg: pl.heading === null ? null : angleDiff(targetBearing, pl.heading) }
        : null,
      navigation: target && pl
        ? {
            name: target.name,
            kind: this.gameMode === 'SUPPLY_RUN'
              ? (this.warehouseRevealed ? 'safehouse' : 'supply')
              : 'safehouse',
            lat: target.lat,
            lon: target.lon,
            distanceM: targetDistance,
            bearingDeg: targetBearing,
            relativeBearingDeg: pl.heading === null ? null : angleDiff(targetBearing, pl.heading),
          }
        : null,
      distanceM: this.distanceM, goalM: this.cfg && Number.isFinite(this.cfg.goalM) ? this.cfg.goalM : null,
      predictionSource: this.path ? this.path.source : null,
      catchRadiusM: this.catchRadiusM(),
      zombies: this.zombies.map((z) => ({
        id: z.id, lat: z.lat, lon: z.lon, state: z.state, tactic: z.tactic, speedKmH: z.speedKmH,
        distM: pl ? z.distTo(pl) : null, why: z.why,
        motion: z.motion,
      })),
      events,
    };
  }

  // Call when the run ends: learns from the track, returns data to save on the phone.
  end() {
    if (!this.runRecorded && this.track.length >= 3) {
      this.predictor.finishRun();
      this.runRecorded = true;
    }
    this.cfg = null;
    return { predictor: this.predictor.toJSON(), bandit: this.bandit.toJSON() };
  }
}

if (typeof module !== 'undefined') module.exports = { TacticBandit, QPolicy, RL, rlState, ChaseManager, PathPredictor, Zombie, DIFFICULTY, SAFE, distanceM, bearingDeg, destination };

// ---------------------------------------------------------------- demo: node runz-chase-engine.js
if (typeof require !== 'undefined' && require.main === module) {
  const mulberry = (s) => () => { s |= 0; s = (s + 0x6d2b79f5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

  // a square loop of 4 x 400 m at ~10 km/h, one GPS fix every 2 s
  function loopFixes() {
    const fixes = []; let lat = 51.4416, lon = 5.4697, t = 0;
    for (const bearing of [90, 0, 270, 180]) {
      for (let i = 0; i < 72; i++) { // 72 x 5.6 m = 400 m
        const p = destination(lat, lon, bearing, 5.56);
        lat = p.lat; lon = p.lon; t += 2000;
        fixes.push({ lat, lon, t, accuracyM: 8, speedKmH: 10 });
      }
    }
    return fixes;
  }

  let saved = null;
  for (const run of [1, 2, 3]) {
    const rng = mulberry(run);
    const mgr = new ChaseManager({ model: saved, rng });
    mgr.start('MEDIUM');
    const stats = { history: 0, random: 0 };
    const log = [];
    for (const fix of loopFixes()) {
      const s = mgr.update(fix);
      if (s.predictionSource) stats[s.predictionSource]++;
      for (const e of s.events) if (e.type !== 'state') log.push(`${((fix.t) / 1000).toFixed(0)}s ${e.type} ${JSON.stringify(e)}`);
    }
    console.log(`\n=== Run ${run}: prediction used 'history' ${stats.history}x, 'random' ${stats.random}x, lives left ${mgr.lives}`);
    console.log(log.slice(0, 6).join('\n'));
    saved = JSON.parse(JSON.stringify(mgr.end())); // survives a save/load like on the phone
  }

  // FR-21: cyclist at 30 km/h -> paused
  const m = new ChaseManager(); m.start('HARD');
  let lat = 51.4416, lon = 5.4697, last;
  for (let i = 0; i < 12; i++) { const p = destination(lat, lon, 90, 16.7); lat = p.lat; lon = p.lon; last = m.update({ lat, lon, t: i * 2000, accuracyM: 8, speedKmH: 30 }); }
  console.log(`\nFR-21 check at 30 km/h -> mode: ${last.mode}`);
}
