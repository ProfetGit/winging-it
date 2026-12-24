// Sheet 2 renders: reads what the game reads (meshes/glider.json, textures, item model) with vanilla entity lighting.
(function () {
  const fs = require('fs');
  const ROOT = '/home/emppu/Projects/Minecraft Datapacks/mods/WingingIt/';
  const RES = ROOT + 'src/main/resources/assets/wingingit/', OUT = ROOT + 'dev/art/looks/renders/';
  const SKIN = '/home/emppu/Projects/Minecraft Datapacks/media/Glider/dev/tex/skin.png';
  const VANILLA = ROOT + 'dev/art/looks/renders/ref_';
  const DYE = { cream: 0xF2E2C0, red: 0xB02E26, black: 0x1D1D21 };
  const SKY = 0x9dc1fa, SLOT = 0x8b8b8b;
  const load = file => new Promise(res => {
    const img = new Image();
    img.onload = () => { const t = new THREE.Texture(img); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.needsUpdate = true; res(t); };
    img.src = 'data:image/png;base64,' + fs.readFileSync(file).toString('base64');
  });
  const L0 = new THREE.Vector3(0.2, 1, -0.7).normalize(), L1 = new THREE.Vector3(-0.2, 1, 0.7).normalize();
  const shade = n => Math.min(1, 0.4 + 0.6 * (Math.max(0, n.dot(L0)) + Math.max(0, n.dot(L1))));
  const mats = new Map();
  const mat = (tex, tint) => {
    const k = tex.uuid + ':' + tint;
    if (!mats.has(k)) mats.set(k, new THREE.MeshBasicMaterial({ map: tex, color: tint, alphaTest: 0.5, side: THREE.DoubleSide, vertexColors: true }));
    return mats.get(k);
  };
  function quad(scene, pts, uvs, normal, tex, tint, flat) {
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(pts.flatMap(p => [p.x, p.y, p.z]), 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(uvs.flat(), 2));
    g.setAttribute('color', new THREE.Float32BufferAttribute(Array(12).fill(flat ? 1 : shade(normal)), 3));
    g.setIndex([0, 2, 1, 2, 3, 1]);
    scene.add(new THREE.Mesh(g, mat(tex, tint)));
  }
  const DIRS = { east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0], south: [0, 0, 1], north: [0, 0, -1] };
  // player parts, vanilla box UV; verts in the order top-left, top-right, bottom-left, bottom-right seen from outside
  function playerBox(scene, tex, uv, size, centre, m, inflate) {
    const [w, h, d] = size, [u, v] = uv;
    const x = w / 2 + inflate, y = h / 2 + inflate, z = d / 2 + inflate;
    const rect = (a, b, c, e) => [[a / 64, 1 - b / 64], [(a + c) / 64, 1 - b / 64], [a / 64, 1 - (b + e) / 64], [(a + c) / 64, 1 - (b + e) / 64]];
    // the player faces -z
    const F = {
      north: [[[x, y, -z], [-x, y, -z], [x, -y, -z], [-x, -y, -z]], rect(u + d, v + d, w, h)],
      south: [[[-x, y, z], [x, y, z], [-x, -y, z], [x, -y, z]], rect(u + 2 * d + w, v + d, w, h)],
      west: [[[-x, y, -z], [-x, y, z], [-x, -y, -z], [-x, -y, z]], rect(u + d + w, v + d, d, h)],
      east: [[[x, y, z], [x, y, -z], [x, -y, z], [x, -y, -z]], rect(u, v + d, d, h)],
      up: [[[-x, y, z], [x, y, z], [-x, y, -z], [x, y, -z]], rect(u + d, v, w, d)],
      down: [[[-x, -y, -z], [x, -y, -z], [-x, -y, z], [x, -y, z]], rect(u + d + w, v, w, d)],
    };
    const q = new THREE.Quaternion().setFromRotationMatrix(m);
    for (const f in F) {
      const pts = F[f][0].map(p => new THREE.Vector3(p[0] + centre[0], p[1] + centre[1], p[2] + centre[2]).applyMatrix4(m));
      quad(scene, pts, F[f][1], new THREE.Vector3(...DIRS[f]).applyQuaternion(q), tex, 0xffffff);
    }
  }

  function pilot(scene, tex, standing) {
    const at = (x, y, z, rx) => new THREE.Matrix4().makeTranslation(x, y, z).multiply(new THREE.Matrix4().makeRotationX(rx || 0));
    const part = (uv, ov, size, centre, m) => { playerBox(scene, tex, uv, size, centre, m, 0); playerBox(scene, tex, ov, size, centre, m, 0.3); };
    part([0, 0], [32, 0], [8, 8, 8], [0, 4, 0], at(0, -7.5, 5.2, 0.05));
    part([16, 16], [16, 32], [8, 12, 4], [0, -6, 0], at(0, -7.5, 5, 0.06));
    const ang = Math.PI - Math.atan2(5, 9);
    for (const [uv, ov, s] of [[[32, 48], [48, 48], -1], [[40, 16], [40, 32], 1]]) part(uv, ov, [4, 12, 4], [0, -4, 0], at(s * 6, -9, 5, standing ? 0 : ang));
    for (const [uv, ov, s] of [[[16, 48], [0, 48], -1], [[0, 16], [0, 32], 1]]) part(uv, ov, [4, 12, 4], [0, -6, 0], at(s * 2, -19.3, 5.7, standing ? 0 : s < 0 ? -0.16 : -0.08));
  }
  function wing(scene, parts, cloth, frame, tint) {
    for (const part of parts) for (const q of part.quads) {
      const pts = [], uvs = [];
      // the file's order is top-left, top-right, bottom-right, bottom-left
      for (const k of [0, 1, 3, 2]) {
        pts.push(new THREE.Vector3(q.v[k * 5], q.v[k * 5 + 1], q.v[k * 5 + 2]).multiplyScalar(16));
        uvs.push([q.v[k * 5 + 3], 1 - q.v[k * 5 + 4]]);
      }
      const n = new THREE.Vector3().subVectors(pts[2], pts[0]).cross(new THREE.Vector3().subVectors(pts[1], pts[0])).normalize();
      const isCloth = q.t === 'cloth';
      quad(scene, pts, uvs, isCloth && n.y < -0.5 ? new THREE.Vector3(0, 1, 0) : n, isCloth ? cloth : frame, isCloth ? tint : 0xffffff);
    }
  }
  // the item model's boxes (16 units), placed by matrix m
  function item(scene, model, tex, tint, m) {
    for (const e of model.elements) {
      const [x0, y0, z0] = e.from, [x1, y1, z1] = e.to;
      const F = {
        north: [[x1, y1, z0], [x0, y1, z0], [x1, y0, z0], [x0, y0, z0]], south: [[x0, y1, z1], [x1, y1, z1], [x0, y0, z1], [x1, y0, z1]],
        east: [[x1, y1, z1], [x1, y1, z0], [x1, y0, z1], [x1, y0, z0]], west: [[x0, y1, z0], [x0, y1, z1], [x0, y0, z0], [x0, y0, z1]],
        up: [[x0, y1, z0], [x1, y1, z0], [x0, y1, z1], [x1, y1, z1]], down: [[x0, y0, z1], [x1, y0, z1], [x0, y0, z0], [x1, y0, z0]] };
      for (const f in e.faces) {
        const face = e.faces[f], [u0, v0, u1, v1] = face.uv.map(v => v / 16);
        let uv = [[u0, 1 - v0], [u1, 1 - v0], [u0, 1 - v1], [u1, 1 - v1]];
        for (let i = 0; i < (face.rotation || 0) / 90; i++) uv = [uv[2], uv[0], uv[3], uv[1]];
        const pts = F[f].map(p => new THREE.Vector3(p[0] - 8, p[1] - 8, p[2] - 8).applyMatrix4(m));
        const n = new THREE.Vector3(...DIRS[f]).transformDirection(m);
        quad(scene, pts, uv, n, tex[face.texture.slice(1)], face.tintindex === 0 ? tint : 0xffffff);
      }
    }
  }
  window.WINGSHEET = async function () {
    const parts = JSON.parse(fs.readFileSync(RES + 'meshes/glider.json', 'utf8')).parts;
    const E = RES + 'textures/entity/', I = RES + 'textures/item/';
    const cloth = await load(E + 'glider_cloth.png'), torn = await load(E + 'glider_cloth_torn.png'), frame = await load(E + 'glider_frame.png'), skin = await load(SKIN);
    const bundle = JSON.parse(fs.readFileSync(RES + 'models/item/glider_bundle.json', 'utf8'));
    const itex = { cloth: await load(I + 'glider_bundle_cloth.png'), frame: await load(I + 'glider_bundle_frame.png') };
    const ttex = { cloth: await load(I + 'glider_bundle_cloth_torn.png'), frame: itex.frame };
    const renderer = new THREE.WebGLRenderer({ alpha: false, antialias: false, preserveDrawingBuffer: true });
    const shot = (scene, name, w, h, cam, bg) => {
      renderer.setSize(w, h);
      renderer.setClearColor(bg === undefined ? SKY : bg, 1);
      renderer.render(scene, cam);
      fs.writeFileSync(OUT + name + '.png', Buffer.from(renderer.domElement.toDataURL('image/png').split(',')[1], 'base64'));
    };
    const eye = (w, h, fov, pos, at, up) => {
      const cam = new THREE.PerspectiveCamera(fov, w / h, 0.5, 3000);
      cam.position.set(...pos);
      if (up) cam.up.set(...up);
      cam.lookAt(...at);
      return cam;
    };
    const orbit = (az, el, dist, at) => {
      const a = az * Math.PI / 180, e = el * Math.PI / 180;
      return [at[0] + dist * Math.cos(e) * Math.sin(a), at[1] + dist * Math.sin(e), at[2] + dist * Math.cos(e) * Math.cos(a)];
    };
    const flying = (c, dye) => { const s = new THREE.Scene(); wing(s, parts, c, frame, DYE[dye]); pilot(s, skin, false); return s; };
    const at = [0, -3, 1];
    const view = (scene, name, az, el, dist, fov, target, up) => shot(scene, name, 640, 480, eye(640, 480, fov, orbit(az, el, dist, target), target, up));
    for (const dye of ['cream', 'red', 'black']) {
      // the game's view: 70 degrees up and down on a 1080 px screen, cut to the middle
      for (const b of [4, 10, 30]) view(flying(cloth, dye), 'f_' + dye + '_' + b, 0, -24, b * 16, 2 * Math.atan(Math.tan(35 * Math.PI / 180) * 480 / 1080) * 180 / Math.PI, at);
    }
    view(flying(cloth, 'cream'), 'f_front', 145, 18, 118, 36, at);
    view(flying(cloth, 'cream'), 'f_top', 0, 89.5, 112, 36, [0, 12, 0]);
    view(flying(cloth, 'cream'), 'f_behind', 0, -33, 112, 36, at);
    view(flying(cloth, 'cream'), 'f_above', 30, 40, 112, 36, at);
    view(flying(cloth, 'black'), 'f_above_black', 30, 40, 112, 36, at);
    view(flying(torn, 'cream'), 'f_torn', 0, -33, 112, 36, at);
    view(flying(torn, 'red'), 'f_torn_red', 22, -30, 112, 36, at);
    // the bundle in the third person, placed as ItemInHandLayer does (hand frame: item y forward, z up), then its display
    const d = bundle.display.thirdperson_righthand, rad = Math.PI / 180;
    const euler = r => new THREE.Matrix4().makeRotationFromEuler(new THREE.Euler(r[0] * rad, r[1] * rad, r[2] * rad, 'XYZ'));
    const hand = new THREE.Matrix4().makeTranslation(6, -19.5, 5)
      .multiply(new THREE.Matrix4().set(-1, 0, 0, 0, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 1))
      .multiply(new THREE.Matrix4().makeTranslation(1, 2, -0.5))
      .multiply(new THREE.Matrix4().makeTranslation(...d.translation)).multiply(euler(d.rotation)).multiply(new THREE.Matrix4().makeScale(...d.scale));
    for (const [name, t, az] of [['h_third', itex, 120], ['h_third_back', itex, 40], ['h_third_torn', ttex, 120]]) {
      const s = new THREE.Scene(); pilot(s, skin, true); item(s, bundle, t, DYE.cream, hand);
      view(s, name, az, 14, 100, 30, [0, -15, 3]);
    }
    // first person: the right hand's rest place (0.56, -0.52, -0.72 blocks) plus the model's display
    const f = bundle.display.firstperson_righthand;
    const s = new THREE.Scene();
    item(s, bundle, itex, DYE.cream, new THREE.Matrix4().makeTranslation(0.56 * 16 + f.translation[0], -0.52 * 16 + f.translation[1], -0.72 * 16 + f.translation[2])
      .multiply(euler(f.rotation)).multiply(new THREE.Matrix4().makeScale(...f.scale)));
    shot(s, 'h_first', 640, 480, eye(640, 480, 70, [0, 0, 0], [0, 0, -1]));
    for (const [name, t] of [['b_whole', itex], ['b_torn', ttex]]) {
      const s2 = new THREE.Scene(); item(s2, bundle, t, DYE.cream, new THREE.Matrix4());
      view(s2, name, 48, 24, 44, 30, [0, 0, 0]);
    }
    // the icon as the slot shows it: layer0 dyed, layer1 as painted, at 8x, 4x and 1x
    const layers = { whole: await load(I + 'glider.png'), torn: await load(I + 'glider_torn.png'), over: await load(I + 'glider_overlay.png'), dark: await load(I + 'glider_overlay_black.png') };
    const flat = (scene, tex, tint, x, size, z) => {
      const p = [[x, size, z], [x + size, size, z], [x, 0, z], [x + size, 0, z]].map(v => new THREE.Vector3(...v));
      quad(scene, p, [[0, 1], [1, 1], [0, 0], [1, 0]], null, tex, tint, true);
    };
    const slots = [['icon_1_undyed', 'whole', DYE.cream], ['icon_2_red', 'whole', DYE.red], ['icon_3_black', 'whole', DYE.black], ['icon_4_torn', 'torn', DYE.cream]];
    for (const n of ['lead', 'saddle', 'bundle', 'elytra']) {
      const file = VANILLA + n + '.png';
      if (fs.existsSync(file)) { layers[n] = await load(file); slots.push(['icon_5_vanilla_' + n, n, 0xffffff]); }
    }
    for (const [name, key, tint] of slots) {
      const sc = new THREE.Scene();
      for (const [x, size] of [[8, 128], [148, 64], [228, 16]]) {
        flat(sc, layers[key], tint, x, size, 0);
        if (key === 'whole' || key === 'torn') flat(sc, name.endsWith('black') ? layers.dark : layers.over, 0xffffff, x, size, 0.1);
      }
      const cam = new THREE.OrthographicCamera(0, 252, 136, -8, -10, 10);
      shot(sc, name, 504, 288, cam, SLOT);
    }
    renderer.dispose(); renderer.forceContextLoss();
    return 'rendered ' + slots.length + ' icons';
  };
  return 'ok';
})();
