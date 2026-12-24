// Winging It icon scene: the approved quilt glider (dev/art/glider.bbmodel) level as the game flies it, seen from a
// little below, with the user's pilot hanging straight-armed from the bar (drawn larger than life so it reads small),
// keyframed in Blockbench. Run in a tab holding the glider (global WIICON), see icon_scene.sh:
//   eval(require('fs').readFileSync('<this file>', 'utf8')); window.WIICON = WI; WI.load()   // then: WI.build(); WI.animate()
//   WI.render({res: 128, view: 68, elev: -14, az: 0, roll: 0, cy: -8, dir: 'frames/128/', from: 0, to: 179})
(function () {
  const fs = require('fs');
  const DIR = '/home/emppu/Projects/Minecraft Datapacks/mods/WingingIt/dev/icon/';
  const FPS = 60, LEN = 3, RAD = Math.PI / 180, DYE = 0xF2E2C0;
  const S = 1.34, HEAD_S = 1.15; // pilot and head size over life
  const DROOP = { 1: 0, 2: -2, 3: -4 };
  const WI = { DIR, FPS, LEN };

  WI.load = function () {
    let t = Texture.all.find(x => x.name === 'skin.png');
    if (!t) {
      const url = 'data:image/png;base64,' + fs.readFileSync(DIR + 'sprites/skin.png').toString('base64');
      t = new Texture({ name: 'skin.png' }).fromDataURL(url).add(false);
    }
    t.uv_width = 64;
    t.uv_height = 64;
    return Texture.all.map(x => x.name).join();
  };

  function group(name, origin, parent, rotation) {
    const g = new Group({ name, origin, rotation: rotation || [0, 0, 0] });
    g.addTo(parent);
    g.init();
    return g;
  }

  // vanilla box UV for a w x h x d part whose front faces north (-z)
  function boxUV(u, v, w, h, d) {
    return {
      north: [u + d, v + d, u + d + w, v + d + h], south: [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h],
      east: [u, v + d, u + d, v + d + h], west: [u + d + w, v + d, u + 2 * d + w, v + d + h],
      up: [u + d + w, v + d, u + d, v], down: [u + d + 2 * w, v, u + d + w, v + d],
    };
  }

  function part(name, parent, from, size, uv, over, inflate, origin) {
    const skin = Texture.all.find(x => x.name === 'skin.png');
    const to = [from[0] + size[0], from[1] + size[1], from[2] + size[2]];
    for (const [suffix, at, grow] of [['', uv, 0], ['_outer', over, inflate]]) {
      const c = new Cube({ name: name + suffix, from, to, origin, box_uv: false, inflate: grow });
      c.addTo(parent);
      c.init();
      const faces = boxUV(at[0], at[1], size[0], size[1], size[2]);
      for (const f in faces) c.faces[f].extend({ texture: skin.uuid, uv: faces[f] });
    }
  }

  // pilot coordinates: life size with the hands' plane at z = 0, then grown about the bar
  const DY = -1.9, DZ = 6; // hanging from the bar: a little under it, the bar in front of the hands
  const P = (x, y, z) => [x * S, y * S + DY, (z - 5) * S + DZ];

  WI.build = function () {
    Animation.all.slice().forEach(a => a.remove(false));
    if (Group.all.find(g => g.name === 'rig')) return 'already built';
    const roots = Outliner.root.slice();
    const rig = group('rig', [0, 0, 0]);
    const canopy = group('canopy', [0, 14, 0], rig);
    roots.forEach(n => n.addTo(n.name === 'bar' ? rig : canopy));
    const pilot = group('pilot', [0, 0, 0], rig);
    const box = (name, parent, centreX, y0, z0, size, uv, over, grow, pivot, k) => {
      const skin = Texture.all.find(x => x.name === 'skin.png');
      const [w, h, d] = size.map(v => v * S * (k || 1));
      const from = [centreX * S - w / 2, y0 * S + DY, (z0 - 5) * S + DZ - (k ? d * (k - 1) / (2 * k) : 0)];
      for (const [suffix, at, inflate] of [['', uv, 0], ['_outer', over, grow * S]]) {
        const c = new Cube({ name: name + suffix, from, to: [from[0] + w, from[1] + h, from[2] + d], origin: pivot, box_uv: false, inflate });
        c.addTo(parent);
        c.init();
        const faces = boxUV(at[0], at[1], size[0], size[1], size[2]);
        for (const f in faces) c.faces[f].extend({ texture: skin.uuid, uv: faces[f] });
      }
    };
    const torso = group('torso', P(0, -7.5, 5), pilot, [3, 0, 0]);
    box('torso', torso, 0, -19.5, 3, [8, 12, 4], [16, 16], [16, 32], 0.25, P(0, -7.5, 5));
    const head = group('head', P(0, -7.5, 4.4), pilot, [-4, 0, 0]);
    box('head', head, 0, -7.45, 0.6, [8, 8, 8], [0, 0], [32, 0], 0.45, P(0, -7.5, 4.4), HEAD_S);
    for (const [side, s, uv, over] of [['left', -1, [32, 48], [48, 48]], ['right', 1, [40, 16], [40, 32]]]) {
      const arm = group('arm_' + side, P(s * 6.65, -9, 5), pilot, [180, 0, 0]);
      box('arm_' + side, arm, s * 6.65, -19, 3, [4, 12, 4], uv, over, 0.25, P(s * 6.65, -9, 5));
    }
    for (const [side, s, uv, over] of [['left', -1, [16, 48], [0, 48]], ['right', 1, [0, 16], [0, 32]]]) {
      const leg = group('leg_' + side, P(s * 2.1, -19.3, 5), pilot);
      box('leg_' + side, leg, s * 2.1, -31.3, 3, [4, 12, 4], uv, over, s < 0 ? 0.25 : 0.21, P(s * 2.1, -19.3, 5));
    }
    Canvas.updateAll();
    return Cube.all.length + ' cubes';
  };

  // one loop: hang, sink (to 0.62), the gust catches (0.9), a small overshoot, a soft settle
  const BOB = [[0, 0], [0.3, -1.6], [0.62, -3.6], [0.74, -3.2], [0.95, 3.8], [1.2, 2.2], [1.5, 2.9], [2.1, 1.4], [2.6, 0.3], [3, 0]];
  const PITCHED = [[0, 0], [0.62, -2], [0.98, 5], [1.35, -1], [1.75, 1.5], [2.4, 0], [3, 0]];
  const FLEX = {
    1: [[0, 0], [0.62, -2], [0.92, 4], [1.18, -0.5], [1.45, 1.5], [2.0, 0], [3, 0]],
    2: [[0, 0], [0.65, -4], [0.96, 7], [1.22, -1], [1.5, 2.5], [2.05, 0], [3, 0]],
    3: [[0, 0], [0.68, -6], [1.0, 14], [1.28, -2], [1.58, 5], [1.95, 0], [2.4, 1], [3, 0]],
  };
  // legs: degrees forward; they start apart, trail on the catch, swing through and come to rest apart
  // [time, forward, out]: front-on a forward swing barely shows, so the legs also open and close under the body
  const LEG = {
    left: [[0, 40, 12], [0.62, 20, 6], [0.95, -20, 24], [1.3, 48, 14], [1.7, 24, 5], [2.1, 44, 16], [2.55, 38, 11], [3, 40, 12]],
    right: [[0, -16, 12], [0.66, -6, 6], [1.0, -34, 26], [1.36, 30, 8], [1.76, -26, 18], [2.16, -10, 9], [2.6, -18, 13], [3, -16, 12]],
  };
  const SWING = [[0, 0], [0.62, 3], [1.02, -9], [1.4, 8], [1.8, -4], [2.25, 2], [3, 0]];
  const SWAY = [[0, 0], [0.62, -2], [1.02, 9], [1.42, -6], [1.85, 4], [2.35, -1.5], [3, 0]];
  const HEAD = [[0, 0], [0.62, -6], [1.05, 8], [1.5, 1], [2.3, 2], [3, 0]];

  WI.animate = function () {
    Animation.all.slice().forEach(a => a.remove(false));
    const a = new Animation({ name: 'lift', length: LEN, loop: 'loop', snapping: FPS }).add(false);
    a.select();
    const G = name => Group.all.find(g => g.name === name);
    const key = (name, channel, t, x, y, z) => a.getBoneAnimator(G(name)).addKeyframe({ channel, time: Math.round(t * FPS) / FPS, interpolation: 'catmullrom', data_points: [{ x, y, z }] });
    BOB.forEach(([t, v]) => key('rig', 'position', t, 0, v, 0));
    PITCHED.forEach(([t, v]) => key('rig', 'rotation', t, v, 0, 0));
    for (const n of [1, 2, 3]) FLEX[n].forEach(([t, v]) => {
      const up = v + DROOP[n];
      key('left' + n, 'rotation', t, 0, 0, -up);
      key('right' + n, 'rotation', t, 0, 0, up);
    });
    for (const name of ['keel_flap', 'left1_flap', 'left2_flap', 'left3_flap', 'right1_flap', 'right2_flap', 'right3_flap']) {
      const off = name === 'keel_flap' ? 0 : +name.replace(/\D/g, '') * 0.9;
      for (let f = 0; f <= LEN * FPS; f += 5) {
        const t = f / FPS, gust = Math.exp(-Math.pow((t - 1.0) / 0.35, 2));
        key(name, 'rotation', t, (4 + 12 * gust) * (Math.sin(Math.PI * 2 * (6 * t / LEN) - off) - Math.sin(-off)), 0, 0);
      }
    }
    [...new Set([...SWING, ...SWAY].map(p => p[0]))].sort((p, q) => p - q).forEach(t => {
      const at = list => {
        const i = list.findIndex(p => p[0] >= t);
        if (list[i][0] === t) return list[i][1];
        const [t0, v0] = list[i - 1], [t1, v1] = list[i], u = (t - t0) / (t1 - t0);
        return v0 + (v1 - v0) * u * u * (3 - 2 * u);
      };
      key('pilot', 'rotation', t, at(SWING), 0, at(SWAY));
    });
    LEG.left.forEach(([t, v, out]) => key('leg_left', 'rotation', t, v, 0, -out));
    LEG.right.forEach(([t, v, out]) => key('leg_right', 'rotation', t, v, 0, out));
    HEAD.forEach(([t, v]) => key('head', 'rotation', t, v, 0, 0));
    Animator.preview();
    return Object.keys(a.animators).length + ' bones keyed';
  };
  const DIRS = { east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0], south: [0, 0, 1], north: [0, 0, -1] };
  // one tone per side, the same left and right so the wing shades as a mirror image
  const shade = n => Math.min(1, n.x * n.x * 0.74 + n.z * n.z * 0.93 + n.y * n.y * (n.y > 0 ? 1 : 0.62));

  WI.render = async function (o) {
    const tex = {};
    for (const t of Texture.all) {
      const img = await new Promise(res => { const i = new Image(); i.onload = () => res(i); i.src = t.getDataURL ? t.getDataURL() : t.source; });
      const m = new THREE.Texture(img);
      m.magFilter = m.minFilter = THREE.NearestFilter;
      m.generateMipmaps = false;
      m.needsUpdate = true;
      tex[t.uuid] = { map: m, dye: t.name.startsWith('cloth') ? DYE : 0xffffff };
    }
    const mats = {};
    const mat = id => mats[id] || (mats[id] = new THREE.MeshBasicMaterial({ map: tex[id].map, color: tex[id].dye, alphaTest: 0.5, side: THREE.DoubleSide, vertexColors: true }));
    const renderer = new THREE.WebGLRenderer({ alpha: true, antialias: false, preserveDrawingBuffer: true });
    renderer.setPixelRatio(1);
    renderer.setClearColor(0x000000, 0);
    const w = o.res, h = o.h || o.res, half = o.view / 2;
    renderer.setSize(w, h);
    const cam = new THREE.OrthographicCamera(-half, half, half * h / w, -half * h / w, 1, 2000);
    const e = o.elev * RAD, az = (o.az || 0) * RAD, cy = o.cy;
    cam.position.set(500 * Math.cos(e) * Math.sin(az), cy + 500 * Math.sin(e), -500 * Math.cos(e) * Math.cos(az));
    cam.lookAt(0, cy, 0);
    cam.rotateZ((o.roll || 0) * RAD);
    const dir = DIR + o.dir;
    fs.mkdirSync(dir, { recursive: true });
    for (let f = o.from; f <= o.to; f += o.step || 1) {
      Timeline.setTime(f / FPS);
      Animator.preview();
      Project.model_3d.updateMatrixWorld(true);
      const bucket = {};
      for (const c of Cube.all) {
        const g = c.mesh.geometry, pos = g.attributes.position, uv = g.attributes.uv, q = new THREE.Quaternion();
        c.mesh.getWorldQuaternion(q);
        const index = g.index.array;
        Canvas.face_order.forEach((face, k) => {
          const id = c.faces[face].texture;
          if (!id) return;
          const b = bucket[id] || (bucket[id] = { p: [], u: [], c: [], i: [] });
          const n = new THREE.Vector3(...DIRS[face]).applyQuaternion(q);
          const under = tex[id].dye !== 0xffffff && n.y < -0.5;
          const l = under ? 0.8 : shade(n), base = b.p.length / 3;
          for (let v = 0; v < 4; v++) {
            const p = new THREE.Vector3().fromBufferAttribute(pos, k * 4 + v).applyMatrix4(c.mesh.matrixWorld);
            b.p.push(p.x, p.y, p.z);
            b.u.push(uv.getX(k * 4 + v), uv.getY(k * 4 + v));
            b.c.push(l, l, l);
          }
          b.i.push(base, base + 2, base + 1, base + 2, base + 3, base + 1);
        });
      }
      const scene = new THREE.Scene();
      for (const id in bucket) {
        const b = bucket[id], g = new THREE.BufferGeometry();
        g.setAttribute('position', new THREE.Float32BufferAttribute(b.p, 3));
        g.setAttribute('uv', new THREE.Float32BufferAttribute(b.u, 2));
        g.setAttribute('color', new THREE.Float32BufferAttribute(b.c, 3));
        g.setIndex(b.i);
        scene.add(new THREE.Mesh(g, mat(id)));
      }
      renderer.render(scene, cam);
      const name = o.name || 'frame_' + String(f).padStart(3, '0') + '.png';
      fs.writeFileSync(dir + name, Buffer.from(renderer.domElement.toDataURL('image/png').split(',')[1], 'base64'));
      scene.children.forEach(m => m.geometry.dispose());
    }
    renderer.dispose();
    renderer.forceContextLoss();
    Timeline.setTime(0);
    Animator.preview();
    return 'rendered ' + o.from + '..' + o.to;
  };
  window.WIICON = WI;
  return 'ok';
})();
