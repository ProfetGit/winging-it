// The three glider looks, built in Blockbench (state in window.WINGLOOKS). Run through tools/Assets/bb.py.
// Axes: grip bar centre at the origin, nose -z, up +y, 1 px = 1/16 block. left* = -x (the pilot's own left).
(function () {
  const fs = require('fs');
  const DIR = '/home/emppu/Projects/Minecraft Datapacks/mods/WingingIt/dev/art/looks/';
  const G = window.WINGLOOKS = window.WINGLOOKS || { tabs: {} };
  G.DIR = DIR;

  G.open = function (look) {
    newProject(Formats.free);
    Project.name = 'glider_' + look; Project.texture_width = 128; Project.texture_height = 128;
    const tex = {};
    for (const k of ['cloth', 'frame']) {
      const file = DIR + k + '_' + look + '.png';
      const t = new Texture({ name: k + '_' + look + '.png' }).fromDataURL('data:image/png;base64,' + fs.readFileSync(file).toString('base64')).add(false);
      t.uv_width = 128; t.uv_height = 128; t.path = file;
      tex[k] = t;
    }
    G.tabs[look] = { uuid: Project.uuid, tex };
    return Project.uuid;
  };

  // ---------- face mappings: (face, w, h, from, to, key) -> {uv, rot} ----------
  const hash = s => { let h = 7; for (const c of s) h = (h * 31 + c.charCodeAt(0)) >>> 0; return h; };
  const strip = (ox, oy, W, H) => (f, w, h, from, to, key) => {
    let a = w, b = h, rot = 0;
    if (w > W || h > H) { a = h; b = w; rot = 90; }
    if (a > W || b > H) throw new Error('strip too small ' + key + ' ' + f + ' ' + w + 'x' + h);
    const n = hash(key + f);
    const u = ox + (n % (W - a + 1)), v = oy + ((n >>> 8) % (H - b + 1));
    return { uv: [u, v, u + a, v + b], rot };
  };
  const fixed = (u, v) => (f, w, h) => ({ uv: [u, v, u + w, v + h], rot: 0 });
  const M = {
    light: strip(0, 40, 48, 48), shade: strip(88, 40, 40, 48), mid: strip(48, 40, 40, 48), core: strip(0, 0, 128, 40),
    wood: strip(0, 40, 16, 48), leather: strip(16, 40, 16, 48), rope: strip(32, 40, 8, 48), iron: strip(40, 40, 8, 8), grain: fixed(40, 48),
  };
  // the plan atlas: up face at (0,0), down face at (64,0) mirrored in z
  M.plan = (side) => (f, w, h, from, to, key) => {
    if (f === 'up') return { uv: [from[0] + 32, from[2] + 20, to[0] + 32, to[2] + 20], rot: 0 };
    if (f === 'down') return { uv: [96 + from[0], 20 - to[2], 96 + to[0], 20 - from[2]], rot: 0 };
    return side(f, w, h, from, to, key);
  };
  const ROW = { north: 0, up: 8, south: 16, down: 24 };
  M.rollX = (ox, oy) => (f, w, h, from, to, key) => {
    if (!(f in ROW)) return M.shade(f, w, h, from, to, key);
    return { uv: [ox + from[0] + 32, oy + ROW[f], ox + to[0] + 32, oy + ROW[f] + h], rot: 0 };
  };
  M.rollZ = (ox, oy, spiral) => (f, w, h, from, to, key) => {
    if (f === 'north' || f === 'south') {
      // one 6 x 6 spiral spread over the boxes that make the round end
      const x = Math.abs(from[0] + to[0]) / 2, c = spiral.cx;
      const lx = Math.round(Math.min(Math.abs(from[0]), Math.abs(to[0])) - (c - 4)), ly = spiral.top - to[1];
      return { uv: [48 + lx, 120 + ly, 48 + lx + w, 120 + ly + h], rot: 0 };
    }
    const u0 = ox + from[2] + 32, u1 = ox + to[2] + 32;
    const row = f === 'up' ? 8 : f === 'down' ? 24 : f === 'east' ? 0 : 16;
    if (f === 'east' || f === 'west') return { uv: [u0, oy + row, u1, oy + row + h], rot: 0 };
    return { uv: [u0, oy + row, u1, oy + row + w], rot: 90 };
  };

  // ---------- builder ----------
  function Builder(tex) {
    let count = 0;
    const self = {
      group(name, origin, parent, rotation) {
        const g = new Group({ name, origin, rotation: rotation || [0, 0, 0] });
        g.addTo(parent || 'root'); g.init(); g.isOpen = true;
        return g;
      },
      // box given by two corners; side +1 keeps it, -1 mirrors it in x
      box(g, side, a, b, mat, t, o) {
        o = o || {};
        const from = [side < 0 ? -b[0] : a[0], a[1], a[2]], to = [side < 0 ? -a[0] : b[0], b[1], b[2]];
        const key = o.key || [g.name.replace('right', 'left'), a, b].join();
        const d = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
        const size = { north: [d[0], d[1]], south: [d[0], d[1]], east: [d[2], d[1]], west: [d[2], d[1]], up: [d[0], d[2]], down: [d[0], d[2]] };
        const faces = {};
        for (const f in size) {
          const [w, h] = size[f];
          if (!w || !h || (o.only && !o.only.includes(f))) { faces[f] = { texture: null, uv: [0, 0, 0, 0] }; continue; }
          const m = mat(f, w, h, from, to, key);
          faces[f] = { texture: tex[t].uuid, uv: m.uv, rotation: m.rot };
        }
        const spec = { name: g.name + '_' + (count++), from, to, origin: [0, 0, 0], faces, box_uv: false, inflate: o.inflate || 0 };
        if (o.rotation) { spec.rotation = side < 0 ? [o.rotation[0], -o.rotation[1], -o.rotation[2]] : o.rotation; spec.origin = side < 0 ? [-o.origin[0], o.origin[1], o.origin[2]] : o.origin; }
        const c = new Cube(spec);
        c.addTo(g); c.init();
        return c;
      },
    };
    return self;
  }

  // chain of groups: keel plus left1..3 / right1..3, each with a flap
  function chain(B, spec) {
    const out = { keel: B.group('keel', [0, spec.mid, 0]) };
    out.keel_flap = B.group('keel_flap', [0, spec.mid, spec.rear[0]], out.keel);
    for (const [name, s] of [['left', -1], ['right', 1]]) {
      let parent = null;
      for (let i = 1; i <= 3; i++) {
        const x = spec.cols[i - 1];
        const g = B.group(name + i, [s * x, spec.mid, 0], parent, [0, 0, -s * spec.roll[i - 1]]);
        out[name + i] = g; parent = g;
        out[name + i + '_flap'] = B.group(name + i + '_flap', [s * x, spec.mid, spec.rear[i]], g);
      }
    }
    return out;
  }
  const SIDES = [['left', -1], ['right', 1]];

  function bar(B, extra) {
    const g = B.group('bar', [0, 0, 0]);
    B.box(g, 1, [-9, -1, -1], [9, 1, 1], M.wood, 'frame');
    for (const s of [-1, 1]) {
      B.box(g, s, [4, -1, -1], [8, 1, 1], M.leather, 'frame', { inflate: 0.3 });
      B.box(g, s, [9, -2, -2], [10, 2, 2], M.wood, 'frame');
    }
    extra(g);
    return g;
  }
  // a straight strut or rope from a to b (in the x/y plane at z), t px thick
  function strut(B, g, s, a, b, t, mat, key) {
    const dx = b[0] - a[0], dy = b[1] - a[1], len = Math.round(Math.hypot(dx, dy));
    const ang = -Math.atan2(dx, dy) * 180 / Math.PI;
    B.box(g, s, [a[0] - t / 2, a[1], a[2] - t / 2], [a[0] + t / 2, a[1] + len, a[2] + t / 2], mat, 'frame',
      { rotation: [0, 0, ang], origin: a, key });
  }

  // ============ A: the quilt ============
  function lookA(B) {
    const cols = [4, 12, 19, 25], mid = 14;
    const nose = [-10, -10, -10, -9], rear = [8, 8, 7, 5];
    bar(B, g => {
      for (const s of [-1, 1]) {
        strut(B, g, s, [8, 0, 0], [2, 12, 0], 2, M.rope, 'ropeA');
        B.box(g, s, [7, -1, -1], [9, 1, 1], M.rope, 'frame', { inflate: 0.45 });
      }
      B.box(g, 1, [-3, 11, -1], [3, 13, 1], M.wood, 'frame', { inflate: 0.2 });
      B.box(g, 1, [-1, 11, -9], [1, 13, -1], M.wood, 'frame');
    });
    const C = chain(B, { cols, mid, rear, roll: [4, 6, 9] });
    const panel = (g, flap, s, x0, x1, zf, zr, i) => {
      const keel = s === 0;
      const S = s || 1;
      B.box(g, S, [x0, 13, zf], [x1, 15, zr], M.plan(M.shade), 'cloth');
      // puffy quilt squares, above and below
      const zs = [[zf + 2, -4], [-2, 2], [3, zr]];
      for (const [z0, z1] of zs) {
        if (z1 - z0 < 1) continue;
        B.box(g, S, [x0 + 1, 15, z0], [x1 - 1, 16, z1], M.plan(M.mid), 'cloth');
        B.box(g, S, [x0 + 1, 12, z0], [x1 - 1, 13, z1], M.plan(M.mid), 'cloth');
      }
      B.box(g, S, [x0, 15.15, zf], [x1, 15.15, zr], M.plan(M.light), 'frame', { only: ['up'] });
      B.box(g, S, [x0, 12.85, zf], [x1, 12.85, zr], M.plan(M.light), 'frame', { only: ['down'] });
      // fat rolled leading edge
      const r = M.rollX(0, 88);
      const rf = zf - 3;
      B.box(g, S, [x0, 12, rf], [x1, 17, zf + 1], r, 'cloth');
      B.box(g, S, [x0, 13, rf - 1], [x1, 16, rf], r, 'cloth');
      if (i === 2) B.box(g, S, [x0, 12, rf], [x0 + 2, 17, zf + 1], M.leather, 'frame', { inflate: 0.35 });
      // hinge tongue, hidden inside the neighbour
      if (!keel) B.box(g, S, [x0 - 1, 13, zf + 1], [x0, 15, zr], M.shade, 'cloth', { inflate: -0.15 });
      // scalloped hem
      const w = x1 - x0;
      B.box(flap, S, [x0, 13, zr], [x1, 15, zr + 1], M.plan(M.mid), 'cloth', { inflate: -0.02 });
      B.box(flap, S, [x0 + 1, 13, zr + 1], [x1 - 1, 15, zr + 2], M.plan(M.mid), 'cloth');
      B.box(flap, S, [x0 + 2, 13, zr + 2], [x1 - 2, 15, zr + 3], M.plan(M.mid), 'cloth');
      // leather binding round the scallop
      B.box(flap, S, [x0 + 2, 13, zr + 3], [x1 - 2, 15, zr + 4], M.leather, 'frame', { inflate: -0.1 });
      for (const [a, b, z] of [[x0, x0 + 1, zr + 1], [x1 - 1, x1, zr + 1], [x0 + 1, x0 + 2, zr + 2], [x1 - 2, x1 - 1, zr + 2]])
        B.box(flap, S, [a, 13, z], [b, 15, z + 1], M.leather, 'frame', { inflate: -0.1 });
    };
    panel(C.keel, C.keel_flap, 0, -4, 4, nose[0], rear[0], 0);
    for (const [n, s] of SIDES) for (let i = 1; i <= 3; i++) panel(C[n + i], C[n + i + '_flap'], s, cols[i - 1], cols[i], nose[i], rear[i], i);
    // rounded wing tips
    for (const [n, s] of SIDES) {
      const g = C[n + '3'];
      B.box(g, s, [25, 13, -8], [27, 15, 3], M.plan(M.shade), 'cloth');
      B.box(g, s, [27, 13, -6], [28, 15, 1], M.plan(M.shade), 'cloth');
      B.box(g, s, [25, 13, -11], [27, 16, -8], M.rollX(0, 88), 'cloth');
      B.box(g, s, [25, 13, -8], [28, 16, -6], M.leather, 'frame', { inflate: 0.1 });
      B.box(g, s, [26, 11, 0], [27, 13, 1], M.rope, 'frame', { inflate: 0.1 });
      B.box(g, s, [26, 8, 0], [28, 11, 2], M.mid, 'cloth', { inflate: -0.1 });
    }
  }

  // ============ B: the feather wing ============
  function lookB(B) {
    const cols = [4, 11, 18, 24], mid = 14, off = [0, 0, 2, 4];
    const rear = off.map(o => 4 + o);
    bar(B, g => {
      for (const s of [-1, 1]) {
        strut(B, g, s, [8, 0, 0], [2, 12, 0], 2, M.wood, 'yoke');
        B.box(g, s, [7, -1, -1], [9, 1, 1], M.leather, 'frame', { inflate: 0.45 });
      }
      B.box(g, 1, [-3, 10, -1], [3, 12, 1], M.wood, 'frame', { inflate: 0.15 });
      B.box(g, 1, [-1, 11, -7], [1, 13, -1], M.wood, 'frame');
    });
    const C = chain(B, { cols, mid, rear, roll: [-3, -4, -13] });
    // one tone per row of feathers, the rounded tip a step darker so every row keeps its outline
    const ROWTONE = [[M.light, 96, 88], [M.mid, 96, 96], [M.light, 96, 104]];
    const tone = k => ROWTONE[k][0];
    const tip = k => (f, w, h, from, to, key) => (w <= 8 && h <= 4) ? { uv: [ROWTONE[k][1], ROWTONE[k][2], ROWTONE[k][1] + w, ROWTONE[k][2] + h], rot: 0 } : M.shade(f, w, h, from, to, key);
    const stitch = (g, s, x, y, z) => B.box(g, s, [x, y, z], [x + 1, y + 1, z + 1], M.leather, 'frame', { inflate: 0.08 });
    // one broad rounded feather across [x0,x1]
    const row = (g, s, x0, x1, y0, y1, z0, len, k) => {
      B.box(g, s, [x0, y0, z0], [x1, y1, z0 + len], tone(k), 'cloth', { inflate: -0.06 });
      B.box(g, s, [x0 + 1, y0, z0 + len], [x1 - 1, y1, z0 + len + 1], tip(k), 'cloth', { inflate: -0.06 });
    };
    const panel = (g, flap, s, x0, x1, o, i) => {
      const S = s || 1, keel = s === 0;
      const zf = -7 + o;
      B.box(g, S, [x0, 13, zf], [x1, 15, 5 + o], M.core, 'cloth', { inflate: -0.05 });
      // thick rolled wool leading edge, thinner towards the tip
      const r = M.rollX(0, 88), R = [6, 6, 5, 4][i], y0 = 14 - Math.floor(R / 2);
      B.box(g, S, [x0, y0, zf - 4], [x1, y0 + R, zf + 1], r, 'cloth');
      B.box(g, S, [x0, y0 + 1, zf - 5], [x1, y0 + R - 1, zf - 4], r, 'cloth');
      B.box(g, S, [x0, y0 + R, zf - 3], [x1, y0 + R + 1, zf], r, 'cloth');
      if (i === 2) for (const [a, b] of [[x0, x0 + 2]])
        B.box(g, S, [a, y0, zf - 4], [b, y0 + R, zf + 1], M.leather, 'frame', { inflate: 0.4 });
      // feathers above and below, stepping back and down towards the middle of the wing
      const split = keel ? [[-4, 0], [0, 4]] : [[x0, x1]];
      for (const [a, b] of split) {
        row(g, S, a, b, 15, 17, zf + 1, 4, 0);
        row(g, S, a, b, 11, 13, zf + 1, 4, 0);
        row(g, S, a, b, 15, 16, zf + 6, 4, 1);
        row(g, S, a, b, 12, 13, zf + 6, 4, 1);
      }
      if (!keel) B.box(g, S, [x0 - 1, 13, zf + 1], [x0, 15, 5 + o], M.shade, 'cloth', { inflate: -0.2 });
      // flight feathers: the fluttering hem, long rounded tongues
      // flight feathers: two pointed tongues per panel with a slot between them
      const zr = 4 + o, w = x1 - x0, a = Math.floor((w - 1) / 2);
      for (const [p, q, len] of [[x0, x0 + a, 4], [x0 + a + 1, x1, 4]]) {
        B.box(flap, S, [p, 13, zr], [q, 15, zr + len - 1], M.light, 'cloth', { inflate: -0.04 });
        B.box(flap, S, [p, 13, zr + len - 1], [q - 1, 15, zr + len], tip(0), 'cloth', { inflate: -0.04 });
        B.box(flap, S, [p + 1, 13, zr + len], [q - 1, 15, zr + len + 1], tip(0), 'cloth', { inflate: -0.04 });
      }
    };
    panel(C.keel, C.keel_flap, 0, -4, 4, 0, 0);
    for (const [n, s] of SIDES) for (let i = 1; i <= 3; i++) panel(C[n + i], C[n + i + '_flap'], s, cols[i - 1], cols[i], off[i], i);
    // splayed finger feathers at the lifting tips
    for (const [n, s] of SIDES) {
      const g = C[n + '3'], r = M.rollX(0, 88);
      B.box(g, s, [24, 13, -7], [27, 16, -3], r, 'cloth');
      B.box(g, s, [27, 13, -6], [28, 15, -4], r, 'cloth');
      B.box(g, s, [23, 12, -7], [25, 16, -2], M.leather, 'frame', { inflate: 0.3 });
      [[-2, 4, 0], [3, 3, 1], [7, 2, 0]].forEach(([z, len, k], j) => {
        B.box(g, s, [23, 13, z], [23 + len, 15, z + 4], tone(k), 'cloth', { inflate: -0.04 * j });
        B.box(g, s, [23 + len, 13, z + 1], [24 + len, 15, z + 3], tip(k), 'cloth', { inflate: -0.04 * j });
        stitch(g, s, 23 + len - 2, 13.5, z + 1);
      });
    }
  }

  // ============ C: the rolled picnic rug ============
  function lookC(B) {
    const cols = [4, 10, 16, 20], mid = 14, zf = -8, zr = 8;
    bar(B, g => {
      for (const s of [-1, 1]) {
        strut(B, g, s, [8, 0, 0], [3, 13, 0], 2, M.rope, 'ropeC');
        B.box(g, s, [7, -1, -1], [9, 1, 1], M.rope, 'frame', { inflate: 0.45 });
        B.box(g, s, [2, 11, -1], [4, 13, 1], M.rope, 'frame', { inflate: 0.35 });
      }
      B.box(g, 1, [-6, 11, -1], [6, 13, 1], M.wood, 'frame');
    });
    const C = chain(B, { cols, mid, rear: [zr, zr, zr, zr], roll: [2, 4, 6] });
    const panel = (g, flap, s, x0, x1, i) => {
      const S = s || 1, keel = s === 0;
      B.box(g, S, [x0, 13, zf], [x1, 15, zr], M.plan(M.shade), 'cloth');
      // folded hem along the front
      B.box(g, S, [x0, 12, zf - 3], [x1, 16, zf], M.rollX(0, 88), 'cloth');
      B.box(g, S, [x0, 13, zf - 4], [x1, 15, zf - 3], M.rollX(0, 88), 'cloth');
      if (!keel) B.box(g, S, [x0 - 1, 13, zf], [x0, 15, zr], M.shade, 'cloth', { inflate: -0.15 });
      // leather tape along the rear and the knotted fringe
      B.box(flap, S, [x0, 13, zr], [x1, 15, zr + 1], M.leather, 'frame', { inflate: 0.15 });
      for (let x = x0; x + 1 <= x1; x += 2) {
        const a = x + (x1 - x0 === 7 && x === x1 - 1 ? 0 : 0);
        if (a + 1 > x1) break;
        const long = (x - x0) % 4 === 0 ? 1 : 0;
        B.box(flap, S, [a, 13, zr + 1], [a + 1, 15, zr + 2], M.rope, 'frame', { inflate: 0.2 });
        B.box(flap, S, [a, 14, zr + 2], [a + 1, 15, zr + 4 + long], M.light, 'cloth', { inflate: -0.05 });
      }
    };
    panel(C.keel, C.keel_flap, 0, -4, 4, 0);
    for (const [n, s] of SIDES) for (let i = 1; i <= 3; i++) panel(C[n + i], C[n + i + '_flap'], s, cols[i - 1], cols[i], i);
    // the two rolls, wound up at the wing tips and buckled
    const roll = M.rollZ(64, 88, { cx: 23, top: 18 });
    for (const [n, s] of SIDES) {
      const g = C[n + '3'];
      B.box(g, s, [20, 10, -12], [26, 18, 9], roll, 'cloth');
      B.box(g, s, [19, 11, -12], [20, 17, 9], roll, 'cloth');
      B.box(g, s, [26, 11, -12], [27, 17, 9], roll, 'cloth');
      for (const z of [-8, 3]) {
        B.box(g, s, [20, 10, z], [26, 18, z + 2], M.leather, 'frame', { inflate: 0.4 });
        B.box(g, s, [19, 11, z], [20, 17, z + 2], M.leather, 'frame', { inflate: 0.35 });
        B.box(g, s, [26, 11, z], [27, 17, z + 2], M.leather, 'frame', { inflate: 0.35 });
        B.box(g, s, [22, 8, z], [24, 10, z + 2], M.iron, 'frame', { inflate: -0.1 });
      }
    }
  }

  // boxes that touch get different inflates, so no two of their faces share a plane (as dev/art/glider.py does)
  function separate() {
    const v = new THREE.Vector3();
    Project.model_3d.updateMatrixWorld(true);
    const boxes = Cube.all.map(c => {
      const lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9], pos = c.mesh.geometry.attributes.position;
      for (let i = 0; i < pos.count; i++) {
        v.fromBufferAttribute(pos, i).applyMatrix4(c.mesh.matrixWorld);
        [v.x, v.y, v.z].forEach((n, k) => { lo[k] = Math.min(lo[k], n); hi[k] = Math.max(hi[k], n); });
      }
      return { lo, hi };
    });
    const near = boxes.map((a, i) => boxes.map((b, j) => j).filter(j => j !== i && [0, 1, 2].every(k => a.lo[k] <= boxes[j].hi[k] + 0.3 && boxes[j].lo[k] <= a.hi[k] + 0.3)));
    const done = new Set();
    for (const i of boxes.map((b, i) => i).sort((x, y) => near[y].length - near[x].length)) {
      const c = Cube.all[i], base = c.inflate;
      if (c.from[1] === c.to[1]) { done.add(i); continue; }
      let k = 0, value = base;
      while (near[i].some(j => done.has(j) && Math.abs(Cube.all[j].inflate - value) < 0.025)) {
        k++;
        value = Math.round((base + (k % 2 ? 1 : -1) * Math.ceil(k / 2) * 0.03) * 1000) / 1000;
      }
      c.inflate = value;
      done.add(i);
    }
  }

  G.build = function (look) {
    const t = G.tabs[look];
    const p = ModelProject.all.find(x => x.uuid === t.uuid);
    if (Project !== p) p.select();
    Outliner.root.slice().forEach(n => n.remove(false));
    ({ a: lookA, b: lookB, c: lookC })[look](Builder(t.tex));
    Canvas.updateAll();
    separate();
    Canvas.updateAll();
    fs.writeFileSync(DIR + look + '.bbmodel', Codecs.project.compile());
    let min = [99, 99, 99], max = [-99, -99, -99];
    const THREE_ = THREE, v = new THREE_.Vector3();
    Project.model_3d.updateMatrixWorld(true);
    for (const c of Cube.all) {
      const pos = c.mesh.geometry.attributes.position;
      for (let i = 0; i < pos.count; i++) {
        v.fromBufferAttribute(pos, i).applyMatrix4(c.mesh.matrixWorld);
        [v.x, v.y, v.z].forEach((n, k) => { min[k] = Math.min(min[k], n); max[k] = Math.max(max[k], n); });
      }
    }
    return JSON.stringify({ look, cubes: Cube.all.length, groups: Group.all.length, min: min.map(n => Math.round(n * 10) / 10), max: max.map(n => Math.round(n * 10) / 10) });
  };
  return 'ok';
})();
