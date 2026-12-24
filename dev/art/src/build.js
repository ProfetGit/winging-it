// The final glider (wing) and the held bundle, built in Blockbench (state in window.WINGFINAL). Run by run.sh.
// Wing axes: grip bar centre at the origin, nose -z, up +y, 1 px = 1/16 block. left* = -x (the pilot's own left).
(function () {
  const fs = require('fs');
  const ROOT = '/home/emppu/Projects/Minecraft Datapacks/mods/WingingIt/';
  const ART = ROOT + 'dev/art/', SRC = ART + 'src/', RES = ROOT + 'src/main/resources/assets/wingingit/';
  const G = window.WINGFINAL = window.WINGFINAL || {};

  const texture = (file, name, uv) => {
    const t = new Texture({ name }).fromDataURL('data:image/png;base64,' + fs.readFileSync(file).toString('base64')).add(false);
    t.uv_width = uv; t.uv_height = uv; t.path = file;
    return t;
  };
  G.open = function () {
    newProject(Formats.free);
    Project.name = 'glider'; Project.texture_width = 128; Project.texture_height = 128;
    G.uuid = Project.uuid;
    G.tex = { cloth: texture(SRC + 'cloth.png', 'cloth.png', 128), frame: texture(SRC + 'frame.png', 'frame.png', 128) };
    return G.uuid;
  };

  // ---------- face mappings ----------
  const hash = s => { let h = 7; for (const c of s) h = (h * 31 + c.charCodeAt(0)) >>> 0; return h; };
  const strip = (ox, oy, W, H) => (f, w, h, from, to, key) => {
    let a = w, b = h, rot = 0;
    if (w > W || h > H) { a = h; b = w; rot = 90; }
    const n = hash(key + f);
    const u = ox + (n % Math.max(1, Math.floor(W - a + 1))), v = oy + ((n >>> 8) % Math.max(1, Math.floor(H - b + 1)));
    return { uv: [u, v, u + a, v + b], rot };
  };
  const M = { seam: strip(88, 40, 40, 48), wood: strip(0, 40, 16, 48), leather: strip(16, 40, 16, 48), thread: strip(48, 40, 8, 8) };
  M.plan = (f, w, h, from, to, key) => {
    if (f === 'up') return { uv: [from[0] + 32, from[2] + 20, to[0] + 32, to[2] + 20], rot: 0 };
    if (f === 'down') return { uv: [96 + from[0], 20 - to[2], 96 + to[0], 20 - from[2]], rot: 0 };
    return M.seam(f, w, h, from, to, key);
  };
  // a patch's sides take the stitched gap beside it, so a hole that runs off the patch takes its side wall with it
  M.pad = (f, w, h, from, to, key) => {
    const x0 = from[0] + 32, x1 = to[0] + 32, z0 = from[2] + 20, z1 = to[2] + 20;
    if (f === 'north') return { uv: [x0, z0 - 1, x1, z0], rot: 0 };
    if (f === 'south') return { uv: [x0, z1, x1, z1 + 1], rot: 0 };
    if (f === 'east') return { uv: [x1, z0, x1 + 1, z1], rot: 90 };
    if (f === 'west') return { uv: [x0 - 1, z0, x0, z1], rot: 90 };
    return M.plan(f, w, h, from, to, key);
  };
  const ROW = { north: 0, up: 8, south: 16, down: 24 };
  M.roll = (f, w, h, from, to, key) => (f in ROW)
    ? { uv: [from[0] + 32, 88 + ROW[f], to[0] + 32, 88 + ROW[f] + h], rot: 0 }
    : M.seam(f, w, h, from, to, key);
  // the hem: u follows the span, v the distance behind the panel, so a tear shows on every face at the same place
  M.hem = zr => (f, w, h, from, to) => {
    const v0 = 120 + from[2] - zr, v1 = 120 + to[2] - zr, u0 = from[0] + 32, u1 = to[0] + 32;
    if (f === 'up') return { uv: [u0, v0, u1, v1], rot: 0 };
    if (f === 'down') return { uv: [u0, v1, u1, v0], rot: 0 };
    if (f === 'south') return { uv: [u0, v1 - 1, u1, v1], rot: 0 };
    if (f === 'north') return { uv: [u0, v0, u1, v0 + 1], rot: 0 };
    const u = f === 'east' ? u1 - 1 : u0;
    return { uv: [u, v0, u + 1, v1], rot: 90 };
  };

  // ---------- builder ----------
  function Builder(tex) {
    let count = 0;
    return {
      group(name, origin, parent, rotation) {
        const g = new Group({ name, origin, rotation: rotation || [0, 0, 0] });
        g.addTo(parent || 'root'); g.init(); g.isOpen = true;
        return g;
      },
      box(g, side, a, b, mat, t, o) {
        o = o || {};
        const from = [side < 0 ? -b[0] : a[0], a[1], a[2]], to = [side < 0 ? -a[0] : b[0], b[1], b[2]];
        const key = o.key || [g.name.replace('right', 'left'), a, b].join();
        const d = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
        const size = { north: [d[0], d[1]], south: [d[0], d[1]], east: [d[2], d[1]], west: [d[2], d[1]], up: [d[0], d[2]], down: [d[0], d[2]] };
        const faces = {};
        for (const f in size) {
          const [w, h] = size[f];
          const m = mat(f, w, h, from, to, key);
          faces[f] = { texture: tex[t].uuid, uv: m.uv, rotation: m.rot };
        }
        for (const f of o.skip || []) faces[side < 0 && f === 'east' ? 'west' : side < 0 && f === 'west' ? 'east' : f] = { texture: null, uv: [0, 0, 0, 0] };
        const spec = { name: g.name + (o.seam ? '_seam' : '_') + (count++), from, to, origin: [0, 0, 0], faces, box_uv: false, inflate: o.inflate || 0 };
        if (o.rotation) { spec.rotation = side < 0 ? [o.rotation[0], -o.rotation[1], -o.rotation[2]] : o.rotation; spec.origin = side < 0 ? [-o.origin[0], o.origin[1], o.origin[2]] : o.origin; }
        const c = new Cube(spec);
        c.addTo(g); c.init();
        return c;
      },
    };
  }

  // panel edges from the middle out, front and rear of each (the outer two sit back), droop added at each hinge
  const COLS = [4, 12, 19, 25], MID = 14, NOSE = [-10, -10, -9, -7], REAR = [8, 8, 7, 7], BACK = [0, 0, 1, 2], ROLL = [5, 4, -7];
  const SIDES = [['left', -1], ['right', 1]];

  function wing(B) {
    const bar = B.group('bar', [0, 0, 0]);
    B.box(bar, 1, [-9, -1, -1], [9, 1, 1], M.wood, 'frame');
    for (const s of [-1, 1]) {
      B.box(bar, s, [4, -1, -1], [8, 1, 1], M.leather, 'frame', { inflate: 0.3 });
      B.box(bar, s, [9, -2, -2], [10, 2, 2], M.wood, 'frame');
      // plain wooden struts
      const len = 13, ang = -Math.atan2(-6, 12) * 180 / Math.PI;
      B.box(bar, s, [7, 0, -1], [9, len, 1], M.wood, 'frame', { rotation: [0, 0, ang], origin: [8, 0, 0], key: 'strut' });
      B.box(bar, s, [7, -1, -1], [9, 1, 1], M.leather, 'frame', { inflate: 0.45 });
    }
    B.box(bar, 1, [-3, 11, -1], [3, 13, 1], M.wood, 'frame', { inflate: 0.2 });

    const C = { keel: B.group('keel', [0, MID, 0]) };
    C.keel_flap = B.group('keel_flap', [0, MID, REAR[0]], C.keel);
    for (const [name, s] of SIDES) {
      let parent = null;
      for (let i = 1; i <= 3; i++) {
        const x = COLS[i - 1];
        const g = B.group(name + i, [s * x, MID, 0], parent, [0, 0, -s * ROLL[i - 1]]);
        C[name + i] = g; parent = g;
        C[name + i + '_flap'] = B.group(name + i + '_flap', [s * x, MID, REAR[i]], g);
      }
    }

    const panel = (g, flap, s, x0, x1, i) => {
      const S = s || 1, keel = i === 0, zf = NOSE[i], zr = REAR[i], o = BACK[i];
      // the cloth; its inner edge is the stitched seam, two px of thread and two of cloth in turn
      const inner = keel ? x0 : x0 + 1;
      B.box(g, S, [inner, 13, zf], [x1, 15, zr], M.plan, 'cloth', { skip: keel ? [] : ['west'] });
      if (!keel) {
        for (let z = zf, k = 0; z < zr; z += 2, k++) {
          const end = Math.min(z + 2, zr), thread = k % 2 === 1;
          B.box(g, S, [x0, 13, z], [x0 + 1, 15, end], thread ? M.thread : M.plan, thread ? 'frame' : 'cloth', { skip: ['east'], seam: true, inflate: thread ? 0.03 : 0.06 });
        }
      }
      // raised quilt squares, on top only: underneath the wing is smooth
      const a = keel ? -3 : x0 + 1, b = keel ? 3 : x1 - 1;
      for (const [z0, z1] of [[zf + 3, -4 + o], [-2 + o, 1 + o], [3 + o, zr]])
        if (z1 - z0 >= 1) B.box(g, S, [a, 14.5, z0], [b, 15.5, z1], M.pad, 'cloth', { skip: ['down'] });
      // fat rolled leading edge, one strap on each side
      const rf = zf - 3;
      B.box(g, S, [x0, 12, rf], [x1, 17, zf + 1], M.roll, 'cloth', { inflate: i % 2 ? 0.06 : 0 });
      B.box(g, S, [x0, 13, rf - 1], [x1, 16, rf], M.roll, 'cloth', { inflate: i % 2 ? 0.09 : 0.03 });
      if (i === 2) B.box(g, S, [x0, 12, rf], [x0 + 2, 17, zf + 1], M.leather, 'frame', { inflate: 0.35 });
      // hinge tongue, hidden inside the neighbour
      if (!keel) B.box(g, S, [x0 - 1, 13, zf + 1], [x0, 15, zr], M.plan, 'cloth', { inflate: -0.15 });
      // thin soft scallop, one px of wool
      const hem = M.hem(zr);
      B.box(flap, S, [x0, 13.5, zr], [x1, 14.5, zr + 2], hem, 'cloth', { inflate: 0.06 });
      B.box(flap, S, [x0 + 1, 13.5, zr + 2], [x1 - 1, 14.5, zr + 3], hem, 'cloth', { inflate: 0.03 });
      B.box(flap, S, [x0 + 2, 13.5, zr + 3], [x1 - 2, 14.5, zr + 4], hem, 'cloth', { inflate: 0.06 });
    };
    panel(C.keel, C.keel_flap, 0, -4, 4, 0);
    for (const [n, s] of SIDES) for (let i = 1; i <= 3; i++) panel(C[n + i], C[n + i + '_flap'], s, COLS[i - 1], COLS[i], i);
    // rounded wing tips
    for (const [n, s] of SIDES) {
      const g = C[n + '3'];
      B.box(g, s, [25, 13, -6], [27, 15, 5], M.plan, 'cloth', { inflate: 0.06 });
      B.box(g, s, [27, 13, -4], [28, 15, 3], M.plan, 'cloth', { inflate: 0.09 });
      B.box(g, s, [25, 13, -9], [27, 16, -6], M.roll, 'cloth');
      B.box(g, s, [25, 13, -6], [28, 16, -4], M.leather, 'frame', { inflate: 0.1 });
    }
  }

  function boxes() {
    const v = new THREE.Vector3();
    Project.model_3d.updateMatrixWorld(true);
    return Cube.all.map(c => {
      const lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9], pos = c.mesh.geometry.attributes.position;
      for (let i = 0; i < pos.count; i++) {
        v.fromBufferAttribute(pos, i).applyMatrix4(c.mesh.matrixWorld);
        [v.x, v.y, v.z].forEach((n, k) => { lo[k] = Math.min(lo[k], n); hi[k] = Math.max(hi[k], n); });
      }
      return { lo, hi };
    });
  }
  // boxes that run into each other get different inflates, so no two of their faces share a plane: at rest and with
  // the outer panels bent at their hinges. Only ever outwards, so no joint opens.
  const POSES = [[], [[3, 12]], [[3, -12]], [[2, 12], [3, 12]], [[2, -12], [3, -12]]];
  function bend(pose, way) {
    for (const [step, deg] of pose) for (const [name, s] of SIDES) Group.all.find(g => g.name === name + step).rotation[2] += way * s * deg;
    Canvas.updateAll();
  }
  function separate() {
    const near = Cube.all.map(() => new Set());
    for (const pose of POSES) {
      bend(pose, 1);
      const all = boxes();
      all.forEach((a, i) => all.forEach((b, j) => { if (i !== j && [0, 1, 2].every(k => Math.min(a.hi[k], b.hi[k]) - Math.max(a.lo[k], b.lo[k]) > -0.06)) near[i].add(j); }));
      bend(pose, -1);
    }
    const done = new Set(Cube.all.map((c, i) => i).filter(i => Cube.all[i].name.includes('_seam')));
    for (const i of Cube.all.map((c, i) => i).filter(i => !done.has(i)).sort((x, y) => near[y].size - near[x].size)) {
      const c = Cube.all[i], base = c.inflate;
      let k = 0, value = base;
      while ([...near[i]].some(j => done.has(j) && Math.abs(Cube.all[j].inflate - value) < 0.022)) value = Math.round((base + ++k * 0.025) * 1000) / 1000;
      c.inflate = value;
      done.add(i);
    }
    return Math.max(...Cube.all.map(c => c.inflate));
  }

  G.build = function () {
    const p = ModelProject.all.find(x => x.uuid === G.uuid);
    if (Project !== p) p.select();
    Outliner.root.slice().forEach(n => n.remove(false));
    wing(Builder(G.tex));
    Canvas.updateAll();
    const most = separate();
    Canvas.updateAll();
    fs.writeFileSync(ART + 'glider.bbmodel', Codecs.project.compile());
    const all = boxes();
    const lo = [0, 1, 2].map(k => Math.round(Math.min(...all.map(b => b.lo[k])) * 10) / 10);
    const hi = [0, 1, 2].map(k => Math.round(Math.max(...all.map(b => b.hi[k])) * 10) / 10);
    return JSON.stringify({ cubes: Cube.all.length, groups: Group.all.length, most, lo, hi });
  };

  // ---------- the rolled bundle (item model, 16 units, roll along z) ----------
  // uv in texels of a 32 x 32 sheet
  G.bundleSpec = function () {
    const out = [];
    const cloth = (from, to, faces) => out.push({ from, to, tex: 'cloth', faces });
    const frame = (from, to, faces) => out.push({ from, to, tex: 'frame', faces });
    const end = (x0, x1, y0, y1) => ({ uv: [x0 - 5, 11 - y1, x1 - 5, 11 - y0] });
    const longE = (y0, y1) => ({ uv: [0, 8 + 11 - y1, 13, 8 + 11 - y0] });
    const longU = w => ({ uv: [0, 16, 13, 16 + w], rotation: 90 });
    // the roll: a middle box and a slimmer one on each side, so the end is round
    cloth([6, 5, 2], [10, 11, 15], { north: end(6, 10, 5, 11), south: end(6, 10, 5, 11), east: longE(5, 11), west: longE(5, 11), up: longU(4), down: longU(4) });
    cloth([5, 6, 2], [6, 10, 15], { north: end(5, 6, 6, 10), south: end(10, 11, 6, 10), west: longE(6, 10), up: longU(1), down: longU(1) });
    cloth([10, 6, 2], [11, 10, 15], { north: end(10, 11, 6, 10), south: end(5, 6, 6, 10), east: longE(6, 10), up: longU(1), down: longU(1) });
    const all = (w, h, d, u, v) => ({
      north: { uv: [u, v, u + w, v + h] }, south: { uv: [u, v, u + w, v + h] }, east: { uv: [u, v, u + d, v + h] },
      west: { uv: [u, v, u + d, v + h] }, up: { uv: [u, v, u + w, v + d] }, down: { uv: [u, v, u + w, v + d] } });
    const strap = (a, b) => frame(a, b, all(b[0] - a[0], b[1] - a[1], b[2] - a[2], 0, 0));
    for (const z of [4, 11]) {
      strap([6, 11, z], [7, 12, z + 2]);
      strap([9, 11, z], [10, 12, z + 2]);
      strap([6, 4, z], [10, 5, z + 2]);
      strap([4, 6, z], [5, 10, z + 2]);
      strap([11, 6, z], [12, 10, z + 2]);
      for (const [x, y] of [[5, 10], [10, 10], [5, 5], [10, 5]]) strap([x, y, z], [x + 1, y + 1, z + 2]);
      strap([7, 13, z], [9, 14, z + 2]);
    }
    // the glider's bar, strapped along the top
    frame([7, 11, 0], [9, 13, 16], {
      north: { uv: [16, 8, 18, 10] }, south: { uv: [16, 8, 18, 10] }, east: { uv: [0, 8, 16, 10] }, west: { uv: [0, 8, 16, 10] },
      up: { uv: [0, 9, 16, 11], rotation: 90 }, down: { uv: [0, 10, 16, 12], rotation: 90 } });
    return out;
  };
  const DISPLAY = {
    thirdperson_righthand: { rotation: [90, 0, 0], translation: [-1.5, 1, -3], scale: [0.95, 0.95, 0.95] },
    firstperson_righthand: { rotation: [8, 22, 0], translation: [-1.5, 4, 0], scale: [0.5, 0.5, 0.5] },
    head: { translation: [0, 9, 0] },
  };
  G.bundle = function () {
    newProject(Formats.java_block);
    Project.name = 'glider_bundle'; Project.texture_width = 32; Project.texture_height = 32;
    const uuid = Project.uuid;
    const spec = G.bundleSpec();
    const tex = {
      cloth: texture(RES + 'textures/item/glider_bundle_cloth.png', 'glider_bundle_cloth.png', 16),
      frame: texture(RES + 'textures/item/glider_bundle_frame.png', 'glider_bundle_frame.png', 16),
    };
    const elements = spec.map((e, n) => {
      const from = e.from, to = e.to;
      const faces = {}, cube = {};
      for (const f in e.faces) {
        const uv = e.faces[f].uv.map(v => v / 2);
        faces[f] = Object.assign({ uv, texture: '#' + e.tex }, e.faces[f].rotation ? { rotation: e.faces[f].rotation } : {}, e.tex === 'cloth' ? { tintindex: 0 } : {});
        cube[f] = { texture: tex[e.tex].uuid, uv, rotation: e.faces[f].rotation || 0, tint: e.tex === 'cloth' ? 0 : -1 };
      }
      for (const f of ['north', 'south', 'east', 'west', 'up', 'down']) if (!cube[f]) cube[f] = { texture: null, uv: [0, 0, 0, 0] };
      const c = new Cube({ name: e.tex + '_' + n, from, to, faces: cube, box_uv: false, autouv: 0 });
      c.addTo('root'); c.init();
      return { from, to, faces };
    });
    Canvas.updateAll();
    for (const k in DISPLAY) Project.display_settings[k] = new DisplaySlot(k, DISPLAY[k]);
    fs.writeFileSync(ART + 'glider_bundle.bbmodel', Codecs.project.compile());
    const model = {
      gui_light: 'side',
      textures: { particle: 'wingingit:item/glider_bundle_cloth', cloth: 'wingingit:item/glider_bundle_cloth', frame: 'wingingit:item/glider_bundle_frame' },
      elements, display: DISPLAY,
    };
    fs.writeFileSync(RES + 'models/item/glider_bundle.json', JSON.stringify(model, null, 1) + '\n');
    const torn = { parent: 'wingingit:item/glider_bundle', textures: { particle: 'wingingit:item/glider_bundle_cloth_torn', cloth: 'wingingit:item/glider_bundle_cloth_torn' } };
    fs.writeFileSync(RES + 'models/item/glider_bundle_torn.json', JSON.stringify(torn, null, 1) + '\n');
    const p = ModelProject.all.find(x => x.uuid === uuid);
    p.saved = true; p.close(true);
    return JSON.stringify({ bundle: elements.length });
  };
  return 'ok';
})();
