// Renders one look on a hanging pilot with its own three.js scene (game-like face shading, dye multiplied onto cloth).
(function () {
  const fs = require('fs');
  const G = window.WINGLOOKS, DIR = G.DIR;
  const SKIN = '/home/emppu/Projects/Minecraft Datapacks/media/Glider/dev/tex/skin.png';
  const DYE = { cream: 0xE9DCC3, red: 0xB02E26, blue: 0x3C44AA, black: 0x1D1D21 };
  const load = file => new Promise(res => {
    const img = new Image();
    img.onload = () => { const t = new THREE.Texture(img); t.magFilter = t.minFilter = THREE.NearestFilter; t.generateMipmaps = false; t.needsUpdate = true; res(t); };
    img.src = 'data:image/png;base64,' + fs.readFileSync(file).toString('base64');
  });
  const shade = n => { const y = n.y; const side = 0.84 * Math.abs(n.z) + 0.7 * Math.abs(n.x); const l = y > 0 ? y * 1.0 : -y * 0.72; return Math.min(1, l + side); };
  const mats = {};
  const mat = (tex, tint) => {
    const k = tex.uuid + ':' + tint;
    return mats[k] || (mats[k] = new THREE.MeshBasicMaterial({ map: tex, color: tint, alphaTest: 0.5, side: THREE.DoubleSide, vertexColors: true }));
  };
  function quad(scene, pts, uvs, normal, tex, tint) {
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(pts.flatMap(p => [p.x, p.y, p.z]), 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(uvs.flat(), 2));
    const s = shade(normal);
    g.setAttribute('color', new THREE.Float32BufferAttribute(Array(12).fill(s), 3));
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
  function hands(scene, tex) {
    const at = (x, y, z, rx) => new THREE.Matrix4().makeTranslation(x, y, z).multiply(new THREE.Matrix4().makeRotationX(rx));
    const ang = Math.PI - Math.atan2(5, 9);
    for (const [uv, s] of [[[32, 48], -1], [[40, 16], 1]]) playerBox(scene, tex, uv, [4, 6, 4], [0, -7, 0], at(s * 6, -9, 5, ang), 0);
  }
  function pilot(scene, tex, head) {
    const at = (x, y, z, rx) => new THREE.Matrix4().makeTranslation(x, y, z).multiply(new THREE.Matrix4().makeRotationX(rx || 0));
    const part = (uv, ov, size, centre, m) => { playerBox(scene, tex, uv, size, centre, m, 0); playerBox(scene, tex, ov, size, centre, m, 0.3); };
    if (head) part([0, 0], [32, 0], [8, 8, 8], [0, 4, 0], at(0, -7.5, 5.2, 0.05));
    part([16, 16], [16, 32], [8, 12, 4], [0, -6, 0], at(0, -7.5, 5, 0.06));
    // arms reach up and forward to the bar
    const ang = Math.PI - Math.atan2(5, 9);
    for (const [uv, ov, s] of [[[32, 48], [48, 48], -1], [[40, 16], [40, 32], 1]]) part(uv, ov, [4, 12, 4], [0, -4, 0], at(s * 6, -9, 5, ang));
    for (const [uv, ov, s] of [[[16, 48], [0, 48], -1], [[0, 16], [0, 32], 1]]) part(uv, ov, [4, 12, 4], [0, -6, 0], at(s * 2, -19.3, 5.7, s < 0 ? -0.16 : -0.08));
  }
  G.render = async function (look, out, views) {
    const t = G.tabs[look];
    const p = ModelProject.all.find(x => x.uuid === t.uuid);
    if (Project !== p) p.select();
    Canvas.updateAll();
    Project.model_3d.updateMatrixWorld(true);
    const cloth = await load(DIR + 'cloth_' + look + '.png'), frame = await load(DIR + 'frame_' + look + '.png'), skin = await load(SKIN);
    const renderer = new THREE.WebGLRenderer({ alpha: true, antialias: true, preserveDrawingBuffer: true });
    renderer.setPixelRatio(1);
    const done = [];
    for (const view of views) {
      const scene = new THREE.Scene(), v = new THREE.Vector3();
      const tint = DYE[view.dye];
      for (const c of Cube.all) {
        const g = c.mesh.geometry, pos = g.attributes.position, uv = g.attributes.uv, q = new THREE.Quaternion();
        c.mesh.getWorldQuaternion(q);
        Canvas.face_order.forEach((f, k) => {
          const face = c.faces[f];
          if (!face.texture) return;
          const isCloth = face.texture === t.tex.cloth.uuid;
          const pts = [0, 1, 2, 3].map(i => new THREE.Vector3().fromBufferAttribute(pos, k * 4 + i).applyMatrix4(c.mesh.matrixWorld));
          const uvs = [0, 1, 2, 3].map(i => [uv.getX(k * 4 + i), uv.getY(k * 4 + i)]);
          quad(scene, pts, uvs, new THREE.Vector3(...DIRS[f]).applyQuaternion(q), isCloth ? cloth : frame, isCloth ? tint : 0xffffff);
        });
      }
      if (view.hands) hands(scene, skin);
      else if (view.pilot !== false) pilot(scene, skin, view.head !== false);
      renderer.setSize(view.w, view.h);
      const cam = new THREE.PerspectiveCamera(view.fov, view.w / view.h, 0.5, 2000);
      cam.position.set(...view.eye);
      if (view.up) cam.up.set(...view.up);
      cam.lookAt(...view.at);
      renderer.render(scene, cam);
      const file = out + look + '_' + view.name + '.png';
      fs.writeFileSync(file, Buffer.from(renderer.domElement.toDataURL('image/png').split(',')[1], 'base64'));
      done.push(view.name);
    }
    renderer.dispose(); renderer.forceContextLoss();
    return look + ': ' + done.join(' ');
  };
  G.views = function () {
    const orbit = (name, az, el, dist, fov, at, dye, o) => {
      const a = az * Math.PI / 180, e = el * Math.PI / 180;
      return Object.assign({ name, dye, w: 640, h: 480, fov, at, eye: [at[0] + dist * Math.cos(e) * Math.sin(a), at[1] + dist * Math.sin(e), at[2] + dist * Math.cos(e) * Math.cos(a)] }, o || {});
    };
    const at = [0, -4, 1];
    return [
      orbit('behind', 0, -33, 118, 36, at, 'cream'),
      orbit('front', 145, 18, 118, 36, at, 'cream'),
      orbit('top', 0, 89.5, 110, 34, [0, 12, 0], 'cream'),
      { name: 'fp', dye: 'cream', w: 640, h: 480, fov: 84, eye: [0, -5, 13], at: [0, 4, -4], hands: true },
      orbit('far', 12, -18, 170, 60, [0, 0, 0], 'cream'),
      orbit('red', 0, -33, 118, 36, at, 'red'),
      orbit('blue', 28, -36, 118, 36, at, 'blue'),
      orbit('black', -28, 24, 118, 36, at, 'black'),
    ];
  };
  return 'ok';
})();
