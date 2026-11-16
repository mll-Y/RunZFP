'use strict';
const SAFE = {
  RUN_MAX_KMH: 22,          // FR-21: faster than this for PAUSE_DEBOUNCE_S = bike/car -> pause
  RESUME_BELOW_KMH: 18,     // hysteresis so it doesn't flicker around the limit
  PAUSE_DEBOUNCE_S: 5,
  ZOMBIE_ABS_MAX_KMH: 16,   // no zombie ever exceeds this, whatever the difficulty
  MIN_SPAWN_DIST_M: 80,     // never spawn on top of the runner
  MAX_SPAWN_DIST_M: 200,
  STOPPED_BELOW_KMH: 1.5,   // runner waiting at a traffic light etc.
  STOPPED_AFTER_S: 5,
  HOLD_DIST_M: 35,          // while the runner stands still zombies stop this far away
  MAX_GPS_ACCURACY_M: 40,   // worse fix -> freeze everything (no unfair catches)
  CATCH_MIN_M: 20,          // NFR-09: catch zone = 2.5 x GPS accuracy, between 20 and 35 m
  CATCH_MAX_M: 35,
  CATCH_ACCURACY_FACTOR: 2.5,
  CATCH_CONFIRM_UPDATES: 2, // inside the zone on 2 consecutive fixes (ignores single GPS jumps)
  GRACE_S: 20,              // FR-07: after a catch, zombies back off this long
  RETREAT_DIST_M: 80,
  LIVES: 3,                 
};

// FR-20. speed(d) = baseKmH + boostPer100m * (distance beyond catch zone)/100, capped (FR-04).
const DIFFICULTY = {
  EASY:   { baseKmH: 5, maxKmH: 9,  boostPer100m: 2, aggroM: 40,  loseMarginM: 25, searchS: 15, startZombies: 1, maxZombies: 3, spawnEveryS: 150, lookaheadS: 4,  minConfidence: 0.6 },
  MEDIUM: { baseKmH: 7, maxKmH: 12, boostPer100m: 4, aggroM: 70,  loseMarginM: 25, searchS: 20, startZombies: 1, maxZombies: 5, spawnEveryS: 100, lookaheadS: 8,  minConfidence: 0.45 },
  HARD:   { baseKmH: 9, maxKmH: 15, boostPer100m: 6, aggroM: 100, loseMarginM: 25, searchS: 30, startZombies: 2, maxZombies: 8, spawnEveryS: 60,  lookaheadS: 15, minConfidence: 0.3 },
};

const IDLE_KMH = 2.5;        // idle zombies shamble toward the runner
const CELL_M = 25;           // prediction grid size
const STEP_M = 20;           // prediction step length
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
  constructor(rng = Math.random, saved = null) {
    this.rng = rng;
    this.cells = saved ? saved.cells : {}; // "row,col" -> 8 counts (N, NE, E, ...)
    this.runs = saved ? saved.runs : 0;
    this.lat0 = saved ? saved.lat0 : null;
  }

  toJSON() { return { cells: this.cells, runs: this.runs, lat0: this.lat0 }; } // store on phone

  _key(lat, lon) {
    const dLat = CELL_M / 111320;
    const dLon = dLat / Math.cos(toRad(this.lat0));
    return [Math.floor(lat / dLat), Math.floor(lon / dLon)];
  }

  // Learn from one finished run: for each step, "from this cell the runner went that way".
  learn(track) {
    if (track.length < 3) return;
    if (this.lat0 === null) this.lat0 = track[0].lat;
    for (let i = 0; i < track.length - 1; i++) {
      const a = track[i], b = track[i + 1];
      const bin = Math.round(bearingDeg(a.lat, a.lon, b.lat, b.lon) / 45) % 8;
      const [r, c] = this._key(a.lat, a.lon);
      const k = `${r},${c}`;
      (this.cells[k] = this.cells[k] || new Array(8).fill(0))[bin]++;
    }
    this.runs++;
  }

  // Counts of past headings around here (own cell weight 1, 8 neighbours weight 0.5).
  _bins(lat, lon) {
    const out = new Array(8).fill(0);
    if (this.lat0 === null) return out;
    const [r, c] = this._key(lat, lon);
    for (let dr = -1; dr <= 1; dr++) {
      for (let dc = -1; dc <= 1; dc++) {
        const cell = this.cells[`${r + dr},${c + dc}`];
        if (!cell) continue;
        const w = dr || dc ? 0.5 : 1;
        for (let b = 0; b < 8; b++) out[b] += w * cell[b];
      }
    }
    return out;
  }

  // Next heading: most common past heading here that does not mean a U-turn (within 100 deg).
  // confidence = share of that heading x how much data we have. Too low -> 'random'.
  _next(lat, lon, heading, minConf) {
    const bins = this._bins(lat, lon);
    let total = 0, best = -1, bestW = 0;
    for (let b = 0; b < 8; b++) {
      if (!bins[b] || Math.abs(angleDiff(b * 45, heading)) > 100) continue;
      total += bins[b];
      if (bins[b] > bestW) { bestW = bins[b]; best = b; }
    }
    if (best >= 0 && total >= MIN_SAMPLES) {
      const confidence = (bestW / total) * Math.min(1, total / 6);
      if (confidence >= minConf) return { source: 'history', heading: best * 45, confidence };
    }
    return { source: 'random', heading, confidence: 0 };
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

// ---------------------------------------------------------------- zombie
class Zombie {
  constructor(id, lat, lon, cfg) {
    this.id = id; this.lat = lat; this.lon = lon; this.cfg = cfg;
    this.state = 'IDLE';
    this.speedKmH = 0;
    this.searchLeftS = 0;
    this.touchCount = 0;
    this.lastTarget = null;
    this.why = 'just spawned';
  }

  distTo(p) { return distanceM(this.lat, this.lon, p.lat, p.lon); }

  _set(state, why, emit) {
    this.state = state; this.touchCount = 0; this.why = why;
    emit('state', { zombieId: this.id, state, why });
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
    const p = ctx.player, d = this.distTo(p), cfg = this.cfg;
    if (ctx.grace && this.state !== 'RETREAT') {
      this._set('RETREAT', 'runner was caught: backing off', emit);
    }
    switch (this.state) {
      case 'IDLE':
        if (d <= cfg.aggroM) {
          this._set('AGGRO', `runner inside aggro radius (${d.toFixed(0)} m <= ${cfg.aggroM} m)`, emit);
          break;
        }
        this.speedKmH = IDLE_KMH;
        this._approach(p, IDLE_KMH, dt, ctx, d);
        this.why = 'IDLE: shambling toward runner';
        break;

      case 'AGGRO':
        if (d > cfg.aggroM + cfg.loseMarginM) {
          this.searchLeftS = cfg.searchS;
          this._set('SEARCH', `runner outpaced us (${d.toFixed(0)} m away)`, emit);
          break;
        }
        this._chase(ctx, d, dt);
        break;

      case 'SEARCH':
        this.searchLeftS -= dt;
        if (d <= cfg.aggroM) {
          this._set('AGGRO', 'found the runner again during search', emit);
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
  }

  _chase(ctx, d, dt) {
    const speed = ctx.speedFor(d, this.cfg);
    let target = ctx.player, how = 'straight at runner (close range)';
    if (d > ctx.directRangeM && ctx.path) {
      const hit = ctx.intercept(this, speed);
      if (hit) { target = hit; how = `cutting off the runner via ${ctx.path.source} prediction`; }
    }
    this.lastTarget = { lat: target.lat, lon: target.lon };
    this.speedKmH = speed;
    this._approach(target, speed, dt, ctx, d);
    this.why = `AGGRO: ${how}; ${speed.toFixed(1)} km/h because runner is ${d.toFixed(0)} m away`;
  }
}

// ---------------------------------------------------------------- manager
class ChaseManager {
  constructor({ predictor = new PathPredictor(), rng = Math.random, onEvent = () => {} } = {}) {
    this.predictor = predictor; this.rng = rng; this.onEvent = onEvent;
    this.cfg = null;
  }

  // FR-20: the difficulty is really used now.
  start(difficulty = 'MEDIUM') {
    const cfg = DIFFICULTY[difficulty];
    if (!cfg) throw new Error(`Unknown difficulty: ${difficulty}`);
    this.difficulty = difficulty; this.cfg = cfg;
    this.zombies = []; this.nextId = 1; this.spawnCount = 0;
    this.lives = SAFE.LIVES; this.over = false;
    this.activeS = 0; this.graceLeftS = 0;
    this.vehiclePaused = false; this.gpsWeak = false;
    this.overS = 0; this.underS = 0; this.stillS = 0;
    this.player = null; this.lastFix = null; this.track = [];
    this.sectorBag = []; this.lastSector = -1;
    this.path = null;
  }

  catchRadiusM() { // NFR-09
    const acc = this.player ? this.player.accuracyM : 10;
    return Math.min(SAFE.CATCH_MAX_M, Math.max(SAFE.CATCH_MIN_M, SAFE.CATCH_ACCURACY_FACTOR * acc));
  }

  // FR-04: farther away = faster, but capped.
  speedFor(d, cfg) {
    const far = Math.max(0, d - this.catchRadiusM());
    return Math.min(cfg.maxKmH, SAFE.ZOMBIE_ABS_MAX_KMH, cfg.baseKmH + (cfg.boostPer100m * far) / 100);
  }

  // First point on the predicted path the zombie can reach no later than the runner.
  _intercept(z, zKmH) {
    const pv = Math.max(this.player.speedKmH / 3.6, 0.8), zv = zKmH / 3.6;
    for (const pt of this.path.points) {
      if (distanceM(z.lat, z.lon, pt.lat, pt.lon) / zv <= pt.alongM / pv) return pt;
    }
    return null; // cannot cut the runner off -> chase directly
  }

  _trackPlayer(fix, dt) {
    const prev = this.lastFix;
    const moved = prev ? distanceM(prev.lat, prev.lon, fix.lat, fix.lon) : 0;
    const raw = Number.isFinite(fix.speedKmH) ? fix.speedKmH : dt > 0 ? (moved / dt) * 3.6 : 0;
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
      this.track.push({ lat: fix.lat, lon: fix.lon });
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
    this.graceLeftS = Math.max(0, this.graceLeftS - dt);
    const grace = this.graceLeftS > 0;

    // prediction of the runner's route (same for all zombies this tick)
    this.path = null;
    if (pl.heading !== null && pl.speedKmH >= 2) {
      const horizon = Math.min(300, Math.max(40, this.cfg.lookaheadS * (pl.speedKmH / 3.6)));
      this.path = this.predictor.predictPath(pl.lat, pl.lon, pl.heading, horizon, this.cfg.minConfidence);
    }

    if (!grace) this._spawnIfNeeded(emit);

    const catchR = this.catchRadiusM();
    const ctx = {
      player: pl, grace, hold, path: this.path,
      directRangeM: 2 * catchR,
      speedFor: (d, cfg) => this.speedFor(d, cfg),
      intercept: (z, kmh) => this._intercept(z, kmh),
    };
    for (const z of this.zombies) z.update(ctx, dt, emit);

    // FR-07 / NFR-09: a catch = inside the catch zone on consecutive fixes
    if (!grace) {
      for (const z of this.zombies) {
        if (z.state !== 'AGGRO') { z.touchCount = 0; continue; }
        z.touchCount = z.distTo(pl) <= catchR ? z.touchCount + 1 : 0;
        if (z.touchCount >= SAFE.CATCH_CONFIRM_UPDATES) { this._caught(z, emit); break; }
      }
    }
    return this._snapshot(events);
  }

  // FR-07: being caught costs a life, starts a grace period, zombies back off. 0 lives = run over.
  _caught(z, emit) {
    this.lives--;
    this.graceLeftS = SAFE.GRACE_S;
    for (const o of this.zombies) o.touchCount = 0;
    emit('caught', { zombieId: z.id, livesLeft: this.lives });
    if (this.lives <= 0) { this.over = true; emit('run-over', { reason: 'caught too many times' }); }
  }

  // FR-09 / FR-10: more zombies over time, each from a different direction.
  _spawnIfNeeded(emit) {
    const cfg = this.cfg;
    const allowed = Math.min(cfg.maxZombies, cfg.startZombies + Math.floor(this.activeS / cfg.spawnEveryS));
    while (this.zombies.length < allowed) {
      const pl = this.player;
      let pos, how;
      // every second spawn is an ambush on the predicted route, but only once we have history
      if (this.predictor.runs >= 2 && this.spawnCount % 2 === 1 && pl.heading !== null) {
        const pr = this.predictor.predictPath(pl.lat, pl.lon, pl.heading, 150, this.cfg.minConfidence);
        if (pr.source === 'history') { pos = pr.points[pr.points.length - 1]; how = 'ambush on predicted route'; }
      }
      if (!pos) {
        const sector = this._nextSector();
        const bearing = norm360((pl.heading ?? 0) + sector * 45 + (this.rng() - 0.5) * 30);
        const dist = SAFE.MIN_SPAWN_DIST_M + this.rng() * (SAFE.MAX_SPAWN_DIST_M - SAFE.MIN_SPAWN_DIST_M);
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
    return {
      mode: this.over ? 'OVER' : this.vehiclePaused ? 'PAUSED_VEHICLE' : this.gpsWeak ? 'GPS_WEAK'
        : this.graceLeftS > 0 ? 'GRACE' : 'RUNNING',
      lives: this.lives,
      predictionSource: this.path ? this.path.source : null,
      catchRadiusM: this.catchRadiusM(),
      zombies: this.zombies.map((z) => ({
        id: z.id, lat: z.lat, lon: z.lon, state: z.state, speedKmH: z.speedKmH,
        distM: pl ? z.distTo(pl) : null, why: z.why,
      })),
      events,
    };
  }

  // Call when the run ends: learns from the track, returns data to save on the phone.
  end() {
    this.predictor.learn(this.track);
    this.cfg = null;
    return this.predictor.toJSON();
  }
}

if (typeof module !== 'undefined') {
  module.exports = { ChaseManager, PathPredictor, Zombie, DIFFICULTY, SAFE, distanceM, bearingDeg, destination };
}

// ---------------------------------------------------------------- demo: node runz-chase-engine.js
if (require.main === module) {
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
    const mgr = new ChaseManager({ predictor: new PathPredictor(rng, saved), rng });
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

const { ChaseManager, PathPredictor } = require('./runz-chase-engine');

const chase = new ChaseManager({ predictor });

function onStartRunPressed(selectedDifficulty) {      // 'EASY' | 'MEDIUM' | 'HARD'
  chase.start(selectedDifficulty);                    // FR-20: this sets the whole config
}

}
