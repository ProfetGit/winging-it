// Winging It banner scene: the approved quilt glider (dev/art/glider.bbmodel) with the user's pilot hanging from
// the bar, keyframed in Blockbench and rendered with an orthographic camera, one flat shade per face side, no smoothing.
// Run in a tab holding the glider (global WINGICON):
//   eval(require('fs').readFileSync('<this file>', 'utf8')); window.WINGICON = WI; WI.load()      // then, in later calls:
//   WI.build(); WI.animate()
//   WI.render({res: 512, elev: 16, view: 64, cy: -7, dir: 'frames/', from: 0, to: 179})
(function () {
  const fs = require('fs');
  const DIR = '/home/emppu/Projects/Minecraft Datapacks/mods/WingingIt/dev/icon/';
  const FPS = 60, LEN = 3, RAD = Math.PI / 180, DYE = 0xF2E2C0, CANOPY = -28, DROOP = { 1: 0, 2: -3, 3: -5 };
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

  WI.build = function () {
    Animation.all.slice().forEach(a => a.remove(false));
    const old = Group.all.find(g => g.name === 'rig');
    if (old) return 'already built';
    const roots = Outliner.root.slice();
    const rig = group('rig', [0, 0, 0]);
    // the canopy tips its nose down a little, so the patched top shows while the pilot faces the viewer
    const canopy = group('canopy', [0, 14, 0], rig, [CANOPY, 0, 0]);
    roots.forEach(n => n.addTo(n.name === 'bar' ? rig : canopy));
    const pilot = group('pilot', [0, 0, 0], rig);
    const torso = group('torso', [0, -7.5, 5], pilot, [3, 0, 0]);
    part('torso', torso, [-4, -19.5, 3], [8, 12, 4], [16, 16], [16, 32], 0.25, [0, -7.5, 5]);
    const head = group('head', [0, -7.5, 5.2], pilot, [6, 0, 0]);
    part('head', head, [-4, -7.45, 1.2], [8, 8, 8], [0, 0], [32, 0], 0.5, [0, -7.5, 5.2]);
    for (const [side, s, uv, over] of [['left', -1, [32, 48], [48, 48]], ['right', 1, [40, 16], [40, 32]]]) {
      const arm = group('arm_' + side, [s * 6.11, -9, 5], pilot, [151, 0, 0]);
      part('arm_' + side, arm, [s * 6.11 - 2, -19, 3], [4, 12, 4], uv, over, 0.25, [s * 6.11, -9, 5]);
    }
    for (const [side, s, uv, over, rx] of [['left', -1, [16, 48], [0, 48], -7], ['right', 1, [0, 16], [0, 32], -7]]) {
      const leg = group('leg_' + side, [s * 2.03, -19.3, 5.7], pilot, [rx, 0, s * 1.5]);
      part('leg_' + side, leg, [s * 2.03 - 2, -31.3, 3.7], [4, 12, 4], uv, over, s < 0 ? 0.25 : 0.22, [s * 2.03, -19.3, 5.7]);
    }
    Canvas.updateAll();
    return Cube.all.length + ' cubes';
  };

  // [time, value] pairs for one loop: hover, sink, the gust catches, overshoot, settle
  const BOB = [[0, 0], [0.35, -0.6], [0.72, -3.0], [0.9, 0.6], [1.08, 4.6], [1.3, 3.2], [1.55, 3.9], [2.0, 2.6], [2.5, 0.9], [3, 0]];
  const PITCHED = [[0, 0], [0.7, -3], [1.02, 6], [1.35, 1], [1.7, 2.5], [2.4, 0.5], [3, 0]];
  const FLEX = { // degrees each panel's outer end goes up, inner to outer
    1: [[0, 0], [0.72, -2], [1.0, 3.5], [1.24, 0.4], [1.48, 1.8], [2.1, 0.6], [3, 0]],
    2: [[0, 0], [0.75, -3], [1.05, 5], [1.3, 0.2], [1.55, 2.6], [2.15, 0.8], [3, 0]],
    3: [[0, 0], [0.8, -5], [1.1, 9], [1.36, -1], [1.62, 4], [1.95, 0.5], [2.4, 1.4], [3, 0]],
  };
  const SWING = [[0, 0], [0.45, 2], [0.8, 5], [1.12, -13], [1.45, 9], [1.8, -5], [2.15, 3], [2.55, -1], [3, 0]];
  const LEGS = [[0, 0], [0.8, 8], [1.2, -20], [1.52, 16], [1.88, -8], [2.25, 4], [2.65, -1], [3, 0]];
  const SPREAD = [[0, 0], [0.75, -0.5], [1.1, 6], [1.45, 1], [1.75, 2.5], [2.3, 0.5], [3, 0]];
  const HEAD = [[0, 0], [0.7, -7], [1.1, 9], [1.5, 3], [2.3, 4], [3, 0]];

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
    // the loose hems flutter: whole beats per loop, faster while the gust is on them
    const flaps = ['keel_flap', 'left1_flap', 'left2_flap', 'left3_flap', 'right1_flap', 'right2_flap', 'right3_flap'];
    for (const name of flaps) {
      const off = name === 'keel_flap' ? 0 : +name.replace(/\D/g, '') * 0.9;
      for (let f = 0; f <= LEN * FPS; f += 5) {
        const t = f / FPS, gust = Math.exp(-Math.pow((t - 1.15) / 0.38, 2));
        const phase = Math.PI * 2 * (6 * t / LEN) - off;
        key(name, 'rotation', t, (5 + 11 * gust) * (Math.sin(phase) - Math.sin(-off)), 0, 0);
      }
    }
    SWING.forEach(([t, v]) => key('pilot', 'rotation', t, v * 0.8, 0, 0));
    for (const [side, s, k] of [['left', -1, 1], ['right', 1, 0.75]]) {
      const spread = new Map(SPREAD), legs = new Map(LEGS);
      const times = [...new Set([...spread.keys(), ...legs.keys()])].sort((p, q) => p - q);
      const at = (list, t) => {
        const i = list.findIndex(p => p[0] >= t);
        if (list[i][0] === t) return list[i][1];
        const [t0, v0] = list[i - 1], [t1, v1] = list[i], u = (t - t0) / (t1 - t0);
        return v0 + (v1 - v0) * u * u * (3 - 2 * u);
      };
      times.forEach(t => key('leg_' + side, 'rotation', t, at(LEGS, t) * k, 0, s * at(SPREAD, t)));
    }
    HEAD.forEach(([t, v]) => key('head', 'rotation', t, v, 0, 0));
    Animator.preview();
    return a.animators ? Object.keys(a.animators).length + ' bones keyed' : 'keyed';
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
    const e = o.elev * RAD, cy = o.cy;
    cam.position.set(0, cy + 500 * Math.sin(e), -500 * Math.cos(e));
    cam.lookAt(0, cy, 0);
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
          const l = shade(n), base = b.p.length / 3;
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
  window.WINGICON = WI;
  return 'ok';
})();
