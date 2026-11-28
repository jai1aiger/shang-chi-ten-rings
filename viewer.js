import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import {
  PARAM_TARGET_FILE,
  applyParamToSourceText,
  parseJavaParamsFromTexts,
} from './shared-params.js';

const appShell = document.getElementById('app-shell');
const canvasHost = document.getElementById('canvas-host');
const modeButtons = document.getElementById('mode-buttons');
const btnPlay = document.getElementById('btn-play');
const btnResetCam = document.getElementById('btn-reset-cam');
const btnGrid = document.getElementById('btn-grid');
const btnToggleEditor = document.getElementById('btn-toggle-editor');
const speedSlider = document.getElementById('speed-slider');
const speedVal = document.getElementById('speed-val');
const paramControlsEl = document.getElementById('param-controls');
const chkWriteJava = document.getElementById('chk-write-java');
const writeToggleLabel = document.getElementById('write-toggle-label');
const sandboxNote = document.getElementById('sandbox-note');
const editorTitle = document.getElementById('editor-title');
const fileSelect = document.getElementById('file-select');
const btnResetFile = document.getElementById('btn-reset-file');
const btnDownloadFile = document.getElementById('btn-download-file');
const codeEditor = document.getElementById('code-editor');
const editorStatus = document.getElementById('editor-status');
const editorLines = document.getElementById('editor-lines');
const toastEl = document.getElementById('toast');
const connBadge = document.getElementById('conn-badge');
const connText = document.getElementById('conn-text');
const lastEventTime = document.getElementById('last-event-time');

const renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' });
renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
canvasHost.appendChild(renderer.domElement);

const scene = new THREE.Scene();
scene.background = new THREE.Color(0x0b1018);

const camera = new THREE.PerspectiveCamera(48, 1, 0.02, 120);
camera.position.set(1.3, 1.25, 1.85);

const controls = new OrbitControls(camera, renderer.domElement);
controls.enableDamping = true;
controls.dampingFactor = 0.08;
controls.target.set(0, 0.45, 0);

function resizeViewport() {
  const w = Math.max(100, canvasHost.clientWidth);
  const h = Math.max(100, canvasHost.clientHeight);
  camera.aspect = w / h;
  camera.updateProjectionMatrix();
  renderer.setSize(w, h);
}

scene.add(new THREE.AmbientLight(0xdcebff, 1.15));
const keyLight = new THREE.DirectionalLight(0xffffff, 2.2);
keyLight.position.set(3.5, 5.5, 4.0);
scene.add(keyLight);
const rimLight = new THREE.DirectionalLight(0x3be8ff, 1.25);
rimLight.position.set(-4.0, 2.5, -3.5);
scene.add(rimLight);
const fillLight = new THREE.DirectionalLight(0xffd7a3, 0.55);
fillLight.position.set(0, -3, 2);
scene.add(fillLight);

const gridHelper = new THREE.GridHelper(10, 20, 0x26445e, 0x162233);
scene.add(gridHelper);
const axesHelper = new THREE.AxesHelper(0.6);
axesHelper.position.set(-2.2, 0.01, -2.2);
scene.add(axesHelper);

let isSandboxMode = true;
let currentMode = 'single';
let isPlaying = true;
let simSpeed = 1.0;
let simTimeSec = 0;
let showGrid = true;
let toastTimer = null;

const modelCache = new Map();
const originalModelCache = new Map();
const sandboxSources = new Map();
const originalSources = new Map();
const texRegistry = new Map();
let liveParams = null;
let editorDirty = false;
let editorSaveTimer = null;
const paramWriteTimers = new Map();

const TEXTURE_FILE_MAP = {
  '0': 'shang_chi_ring.png',
  '1': 'shang_chi_ring_glow.png',
  '2': 'shang_chi_sparks.png',
};

const stageRoot = new THREE.Group();
scene.add(stageRoot);

const MAX_PARTICLES = 180;
const particlePositions = new Float32Array(MAX_PARTICLES * 3);
const particleColors = new Float32Array(MAX_PARTICLES * 3);
const particleGeom = new THREE.BufferGeometry();
particleGeom.setAttribute('position', new THREE.BufferAttribute(particlePositions, 3));
particleGeom.setAttribute('color', new THREE.BufferAttribute(particleColors, 3));
const particleMat = new THREE.PointsMaterial({
  size: 0.065,
  vertexColors: true,
  transparent: true,
  opacity: 0.85,
  depthWrite: false,
});
const particlePoints = new THREE.Points(particleGeom, particleMat);
particlePoints.frustumCulled = false;

const PARAM_SCHEMA = [
  { group: 'Defense Dome', items: [
    { key: 'defenseDome.domeRadius', label: 'Dome Radius', type: 'range', min: 0.5, max: 3.5, step: 0.02 },
    { key: 'defenseDome.spinSpeed', label: 'Spin Speed', type: 'range', min: 0, max: 30, step: 0.5 },
    { key: 'defenseDome.ringYBase', label: 'Ring Y Base', type: 'range', min: 0.1, max: 2.0, step: 0.02 },
    { key: 'defenseDome.ringYAmp', label: 'Ring Y Wave', type: 'range', min: 0, max: 1.2, step: 0.02 },
    { key: 'defenseDome.scale', label: 'Ring Scale', type: 'range', min: 0.3, max: 1.8, step: 0.02 },
  ]},
  { group: 'God Mode: Halo & Dust', items: [
    { key: 'godHalo.haloRadius', label: 'Halo Radius', type: 'range', min: 0.35, max: 2.2, step: 0.02 },
    { key: 'godHalo.yHeight', label: 'Halo Height Y', type: 'range', min: 0.2, max: 2.0, step: 0.02 },
    { key: 'godHalo.zOffset', label: 'Halo Back Z', type: 'range', min: -1.5, max: 0.5, step: 0.02 },
    { key: 'godHalo.angleSpeed', label: 'Halo Spin', type: 'range', min: 0, max: 15, step: 0.2 },
    { key: 'godHalo.scale', label: 'Halo Ring Scale', type: 'range', min: 0.3, max: 1.6, step: 0.02 },
    { key: 'godDust.radiusBase', label: 'Dust Orbit Base', type: 'range', min: 0.6, max: 3.2, step: 0.02 },
    { key: 'godDust.speedBase', label: 'Dust Orbit Speed', type: 'range', min: 2, max: 35, step: 0.5 },
  ]},
  { group: 'Forearms & Barrage', items: [
    { key: 'forearmLayer.forearmY', label: 'Forearm Y (px)', type: 'range', min: 0, max: 14, step: 0.1 },
    { key: 'forearmLayer.scale', label: 'Forearm Scale', type: 'range', min: 0.5, max: 1.5, step: 0.02 },
    { key: 'launchedRing.attackScale', label: 'Single Scale', type: 'range', min: 0.4, max: 2.2, step: 0.02 },
    { key: 'launchedRing.attackSpinRate', label: 'Single Spin', type: 'range', min: 0, max: 90, step: 1 },
    { key: 'launchedRing.barrageOrbitRadius', label: 'Barrage Spread', type: 'range', min: 0.05, max: 1.2, step: 0.02 },
    { key: 'launchedRing.barrageDepthStep', label: 'Barrage Spacing', type: 'range', min: 0.02, max: 0.5, step: 0.01 },
    { key: 'barrageCage.startRadius', label: 'Cage Start Rad', type: 'range', min: 0.5, max: 3.0, step: 0.02 },
    { key: 'barrageCage.endRadius', label: 'Cage End Rad', type: 'range', min: 0.25, max: 1.5, step: 0.02 },
  ]},
  { group: 'Particles & Stats', items: [
    { key: 'particlesAndStats.glowDustColor', label: 'Glow Dust Color', type: 'color' },
    { key: 'particlesAndStats.darkDustColor', label: 'Dark Dust Color', type: 'color' },
    { key: 'particlesAndStats.barrageEnergyColor', label: 'Barrage Color', type: 'color' },
    { key: 'particlesAndStats.closePunchDamage', label: 'Punch Damage', type: 'range', min: 1, max: 40, step: 0.5 },
    { key: 'particlesAndStats.finalBarrageDamage', label: 'Barrage Damage', type: 'range', min: 50, max: 2000, step: 10 },
  ]},
];

function getNested(obj, pathStr) {
  return pathStr.split('.').reduce((acc, k) => (acc ? acc[k] : undefined), obj);
}

function setNested(obj, pathStr, val) {
  const parts = pathStr.split('.');
  let cur = obj;
  for (let i = 0; i < parts.length - 1; i++) {
    cur = cur[parts[i]];
    if (!cur) return;
  }
  cur[parts[parts.length - 1]] = val;
}

function showToast(msg) {
  toastEl.textContent = msg;
  toastEl.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove('show'), 2200);
}

function loadImage(url) {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = (e) => reject(e);
    img.src = url;
  });
}

async function loadTextureSlot(slotKey) {
  const fileName = TEXTURE_FILE_MAP[slotKey];
  const bust = Date.now();
  const [img, mcmeta] = await Promise.all([
    loadImage(`./api/texture/${fileName}?t=${bust}`),
    fetch(`./api/mcmeta/${fileName}.mcmeta?t=${bust}`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .catch(() => null),
  ]);

  const frameW = img.width;
  const frameH = mcmeta && mcmeta.animation ? img.width : img.height;
  const frameCount = Math.max(1, Math.floor(img.height / frameH));

  let entry = texRegistry.get(slotKey);
  if (!entry) {
    const canvas = document.createElement('canvas');
    canvas.width = frameW;
    canvas.height = frameH;
    const ctx = canvas.getContext('2d');
    const tex = new THREE.CanvasTexture(canvas);
    tex.magFilter = THREE.NearestFilter;
    tex.minFilter = THREE.NearestFilter;
    tex.generateMipmaps = false;
    tex.colorSpace = THREE.SRGBColorSpace;
    entry = { file: fileName, img, mcmeta, canvas, ctx, tex, frameW, frameH, frameCount, lastSig: '' };
    texRegistry.set(slotKey, entry);
  } else {
    entry.img = img;
    entry.mcmeta = mcmeta;
    entry.frameW = frameW;
    entry.frameH = frameH;
    entry.frameCount = frameCount;
    if (entry.canvas.width !== frameW || entry.canvas.height !== frameH) {
      entry.canvas.width = frameW;
      entry.canvas.height = frameH;
    }
    entry.lastSig = '';
  }

  drawTextureFrame(entry, 0);
}

function drawTextureFrame(entry, mcTicks) {
  const { img, mcmeta, ctx, tex, frameW, frameH, frameCount } = entry;
  if (!img) return;
  if (frameCount <= 1) {
    if (entry.lastSig !== 'static') {
      ctx.clearRect(0, 0, frameW, frameH);
      ctx.drawImage(img, 0, 0, frameW, frameH, 0, 0, frameW, frameH);
      tex.needsUpdate = true;
      entry.lastSig = 'static';
    }
    return;
  }

  const anim = (mcmeta && mcmeta.animation) || {};
  const frametime = Math.max(1, anim.frametime || 1);
  const interpolate = Boolean(anim.interpolate);
  const pos = mcTicks / frametime;
  const f0 = Math.floor(pos) % frameCount;
  const frac = pos - Math.floor(pos);
  const f1 = (f0 + 1) % frameCount;
  const sig = interpolate ? `${f0}:${frac.toFixed(2)}` : `${f0}`;
  if (entry.lastSig === sig) return;
  entry.lastSig = sig;

  ctx.clearRect(0, 0, frameW, frameH);
  ctx.globalAlpha = 1.0;
  ctx.drawImage(img, 0, f0 * frameH, frameW, frameH, 0, 0, frameW, frameH);
  if (interpolate && frac > 0.02) {
    ctx.globalAlpha = frac;
    ctx.drawImage(img, 0, f1 * frameH, frameW, frameH, 0, 0, frameW, frameH);
    ctx.globalAlpha = 1.0;
  }
  tex.needsUpdate = true;
}

function getMaterialForSlot(slotKey) {
  const entry = texRegistry.get(slotKey);
  const map = entry ? entry.tex : null;
  if (slotKey === '1' || slotKey === '2') {
    return new THREE.MeshBasicMaterial({ map, transparent: true, alphaTest: 0.04, side: THREE.FrontSide });
  }
  return new THREE.MeshStandardMaterial({ map, metalness: 0.55, roughness: 0.35, alphaTest: 0.05 });
}

function rotateUvCorners(corners, deg) {
  const steps = ((((deg || 0) / 90) % 4) + 4) % 4;
  if (steps === 0) return corners;
  const out = [...corners];
  for (let i = 0; i < 4; i++) out[i] = corners[(i - steps + 4) % 4];
  return out;
}

function getFacePositions(faceName, x0, x1, y0, y1, z0, z1) {
  switch (faceName) {
    case 'south': return [[x0, y1, z1], [x0, y0, z1], [x1, y0, z1], [x1, y1, z1]];
    case 'north': return [[x1, y1, z0], [x1, y0, z0], [x0, y0, z0], [x0, y1, z0]];
    case 'east':  return [[x1, y1, z1], [x1, y0, z1], [x1, y0, z0], [x1, y1, z0]];
    case 'west':  return [[x0, y1, z0], [x0, y0, z0], [x0, y0, z1], [x0, y1, z1]];
    case 'up':    return [[x0, y1, z0], [x0, y1, z1], [x1, y1, z1], [x1, y1, z0]];
    case 'down':  return [[x0, y0, z1], [x0, y0, z0], [x1, y0, z0], [x1, y0, z1]];
    default: return null;
  }
}

function getFaceNormal(faceName) {
  switch (faceName) {
    case 'south': return [0, 0, 1];
    case 'north': return [0, 0, -1];
    case 'east':  return [1, 0, 0];
    case 'west':  return [-1, 0, 0];
    case 'up':    return [0, 1, 0];
    case 'down':  return [0, -1, 0];
    default: return [0, 1, 0];
  }
}

function buildMinecraftModelGroup(modelJson) {
  const buckets = {
    '0': { pos: [], norm: [], uv: [], idx: [] },
    '1': { pos: [], norm: [], uv: [], idx: [] },
    '2': { pos: [], norm: [], uv: [], idx: [] },
  };
  const vTmp = new THREE.Vector3();
  const nTmp = new THREE.Vector3();
  const mat = new THREE.Matrix4();
  const rotMat = new THREE.Matrix4();
  const tPre = new THREE.Matrix4();
  const tPost = new THREE.Matrix4();
  const scaleMat = new THREE.Matrix4();
  const normMat = new THREE.Matrix3();

  for (const el of modelJson.elements || []) {
    const [fx, fy, fz] = el.from;
    const [tx, ty, tz] = el.to;
    const x0 = (fx - 8) / 16, y0 = (fy - 8) / 16, z0 = (fz - 8) / 16;
    const x1 = (tx - 8) / 16, y1 = (ty - 8) / 16, z1 = (tz - 8) / 16;

    let hasRot = false;
    if (el.rotation && Math.abs(el.rotation.angle || 0) > 1e-6) {
      hasRot = true;
      const [ox, oy, oz] = el.rotation.origin || [8, 8, 8];
      const px = (ox - 8) / 16, py = (oy - 8) / 16, pz = (oz - 8) / 16;
      const rad = THREE.MathUtils.degToRad(el.rotation.angle);
      tPre.makeTranslation(-px, -py, -pz);
      tPost.makeTranslation(px, py, pz);
      if (el.rotation.axis === 'x') rotMat.makeRotationX(rad);
      else if (el.rotation.axis === 'y') rotMat.makeRotationY(rad);
      else rotMat.makeRotationZ(rad);
      mat.copy(tPost).multiply(rotMat);
      if (el.rotation.rescale) {
        const s = 1 / Math.cos(Math.abs(rad));
        if (el.rotation.axis === 'x') scaleMat.makeScale(1, s, s);
        else if (el.rotation.axis === 'y') scaleMat.makeScale(s, 1, s);
        else scaleMat.makeScale(s, s, 1);
        mat.multiply(scaleMat);
      }
      mat.multiply(tPre);
      normMat.getNormalMatrix(mat);
    }

    for (const [faceName, faceData] of Object.entries(el.faces || {})) {
      const texSlot = (faceData.texture || '#0').replace('#', '');
      const bucket = buckets[texSlot] || buckets['0'];
      const corners = getFacePositions(faceName, x0, x1, y0, y1, z0, z1);
      if (!corners) continue;

      const nVec = getFaceNormal(faceName);
      nTmp.set(nVec[0], nVec[1], nVec[2]);
      if (hasRot) nTmp.applyMatrix3(normMat).normalize();

      const uvArr = faceData.uv || [0, 0, 16, 16];
      const uMin = uvArr[0] / 16, vTop = 1 - uvArr[1] / 16;
      const uMax = uvArr[2] / 16, vBot = 1 - uvArr[3] / 16;
      const uvs = rotateUvCorners(
        [[uMin, vTop], [uMin, vBot], [uMax, vBot], [uMax, vTop]],
        faceData.rotation
      );

      const baseIdx = bucket.pos.length / 3;
      for (let i = 0; i < 4; i++) {
        vTmp.set(corners[i][0], corners[i][1], corners[i][2]);
        if (hasRot) vTmp.applyMatrix4(mat);
        bucket.pos.push(vTmp.x, vTmp.y, vTmp.z);
        bucket.norm.push(nTmp.x, nTmp.y, nTmp.z);
        bucket.uv.push(uvs[i][0], uvs[i][1]);
      }
      bucket.idx.push(baseIdx, baseIdx + 1, baseIdx + 2, baseIdx, baseIdx + 2, baseIdx + 3);
    }
  }

  const group = new THREE.Group();
  for (const slot of ['0', '1', '2']) {
    const b = buckets[slot];
    if (b.idx.length === 0) continue;
    const geom = new THREE.BufferGeometry();
    geom.setAttribute('position', new THREE.Float32BufferAttribute(b.pos, 3));
    geom.setAttribute('normal', new THREE.Float32BufferAttribute(b.norm, 3));
    geom.setAttribute('uv', new THREE.Float32BufferAttribute(b.uv, 2));
    geom.setIndex(b.idx);
    group.add(new THREE.Mesh(geom, getMaterialForSlot(slot)));
  }
  return group;
}

function createPlayerMannequin(tint = 0x324660, opacity = 0.72) {
  const root = new THREE.Group();
  const bodyMat = new THREE.MeshStandardMaterial({
    color: tint, roughness: 0.75, metalness: 0.1, transparent: opacity < 1, opacity,
  });
  const wireMat = new THREE.LineBasicMaterial({ color: 0x5cc4ff, transparent: true, opacity: 0.35 });
  const addPart = (w, h, d, x, y, z) => {
    const geom = new THREE.BoxGeometry(w, h, d);
    const mesh = new THREE.Mesh(geom, bodyMat);
    mesh.position.set(x, y, z);
    mesh.add(new THREE.LineSegments(new THREE.EdgesGeometry(geom), wireMat));
    root.add(mesh);
  };
  addPart(0.25, 0.75, 0.25, -0.125, 0.375, 0);
  addPart(0.25, 0.75, 0.25, 0.125, 0.375, 0);
  addPart(0.5, 0.75, 0.25, 0, 1.125, 0);
  addPart(0.5, 0.5, 0.5, 0, 1.75, 0);
  addPart(0.25, 0.75, 0.25, -0.375, 1.125, 0);
  addPart(0.25, 0.75, 0.25, 0.375, 1.125, 0);
  return root;
}

function applyPoseRotations(obj, ops) {
  const q = new THREE.Quaternion();
  const tmp = new THREE.Quaternion();
  const axX = new THREE.Vector3(1, 0, 0);
  const axY = new THREE.Vector3(0, 1, 0);
  const axZ = new THREE.Vector3(0, 0, 1);
  for (const [axis, deg] of ops) {
    const rad = THREE.MathUtils.degToRad(deg);
    if (axis === 'x') tmp.setFromAxisAngle(axX, rad);
    else if (axis === 'y') tmp.setFromAxisAngle(axY, rad);
    else tmp.setFromAxisAngle(axZ, rad);
    q.multiply(tmp);
  }
  obj.quaternion.copy(q);
}

let activeUpdater = null;

function disposeGroup(group) {
  while (group.children.length > 0) {
    const child = group.children.pop();
    child.traverse((node) => {
      if (node.geometry) node.geometry.dispose();
      if (node.material) {
        if (Array.isArray(node.material)) node.material.forEach((m) => m.dispose());
        else node.material.dispose();
      }
    });
  }
}

function resetCameraForMode(mode) {
  if (mode === 'single') {
    camera.position.set(1.15, 0.95, 1.45);
    controls.target.set(0, 0.15, 0);
  } else if (mode === 'forearms') {
    camera.position.set(1.55, 1.35, 2.0);
    controls.target.set(0, 1.0, 0);
  } else if (mode === 'godhalo') {
    camera.position.set(-1.35, 1.45, -2.5);
    controls.target.set(0, 1.0, 0);
  } else if (mode === 'barrage') {
    camera.position.set(2.3, 1.35, 2.4);
    controls.target.set(0, 0.5, 0);
  } else {
    camera.position.set(2.6, 1.85, 3.1);
    controls.target.set(0, 1.0, 0);
  }
  controls.update();
}

function rebuildStage() {
  disposeGroup(stageRoot);
  activeUpdater = null;

  const singleJson = modelCache.get('ten_ring_single');
  const rightJson = modelCache.get('ten_rings_right');
  const leftJson = modelCache.get('ten_rings_left');
  if (!singleJson || !liveParams) return;

  if (currentMode === 'single') {
    const holder = new THREE.Group();
    const ring = buildMinecraftModelGroup(singleJson);
    holder.add(ring);
    holder.position.set(0, 0.25, 0);
    stageRoot.add(holder);

    activeUpdater = (mcTicks) => {
      const p = liveParams;
      const spinDeg = (mcTicks * p.launchedRing.attackSpinRate) % 360;
      const rollDeg = 10.0 * Math.sin(THREE.MathUtils.degToRad(spinDeg * 0.5));
      applyPoseRotations(ring, [['z', rollDeg], ['y', spinDeg]]);
      ring.scale.setScalar(p.launchedRing.attackScale);
    };
  } else if (currentMode === 'forearms') {
    stageRoot.add(createPlayerMannequin());
    const rightModel = rightJson ? buildMinecraftModelGroup(rightJson) : buildMinecraftModelGroup(singleJson);
    const leftModel = leftJson ? buildMinecraftModelGroup(leftJson) : buildMinecraftModelGroup(singleJson);
    stageRoot.add(rightModel);
    stageRoot.add(leftModel);

    activeUpdater = () => {
      const p = liveParams;
      rightModel.position.set(-0.375 + p.forearmLayer.rightArmOffsetX / 16, 1.5 - p.forearmLayer.forearmY / 16, 0);
      rightModel.scale.setScalar(p.forearmLayer.scale);
      leftModel.position.set(0.375 + p.forearmLayer.leftArmOffsetX / 16, 1.5 - p.forearmLayer.forearmY / 16, 0);
      leftModel.scale.setScalar(p.forearmLayer.scale);
    };
  } else if (currentMode === 'defense') {
    stageRoot.add(createPlayerMannequin());
    const baseRing = buildMinecraftModelGroup(singleJson);
    const rings = Array.from({ length: 10 }, () => baseRing.clone(true));
    rings.forEach((r) => stageRoot.add(r));
    stageRoot.add(particlePoints);

    activeUpdater = (mcTicks) => {
      const p = liveParams;
      const glowCol = new THREE.Color(p.particlesAndStats.glowDustColor);
      const spin = mcTicks * p.defenseDome.spinSpeed;
      for (let i = 0; i < 10; i++) {
        const theta = i * (Math.PI / 5) + THREE.MathUtils.degToRad(spin);
        const arcPitch = (i % 5) * 28.0 - 56.0;
        const domeRadius = p.defenseDome.domeRadius;
        const ringY = p.defenseDome.ringYBase + p.defenseDome.ringYAmp * Math.sin(theta * 1.5 + i);

        const r = rings[i];
        r.position.set(Math.cos(theta) * domeRadius, ringY, Math.sin(theta) * domeRadius);
        applyPoseRotations(r, [
          ['y', -THREE.MathUtils.RAD2DEG * theta + 90.0],
          ['x', 72.0 + arcPitch],
          ['z', spin * 1.4],
        ]);
        r.scale.setScalar(p.defenseDome.scale);
      }

      for (let k = 0; k < MAX_PARTICLES; k++) {
        const idx3 = k * 3;
        if (k < 48) {
          const ang = mcTicks * 0.25 + (Math.PI * 2 * k) / 48;
          const rad = p.defenseDome.domeRadius + 0.08 * Math.sin(k + mcTicks * 0.15);
          particlePositions[idx3] = Math.cos(ang) * rad;
          particlePositions[idx3 + 1] = 0.4 + 1.05 * Math.abs(Math.sin(mcTicks * 0.12 + k * 0.4));
          particlePositions[idx3 + 2] = Math.sin(ang) * rad;
          particleColors[idx3] = glowCol.r;
          particleColors[idx3 + 1] = glowCol.g;
          particleColors[idx3 + 2] = glowCol.b;
        } else {
          particlePositions[idx3 + 1] = -999;
        }
      }
      particleGeom.attributes.position.needsUpdate = true;
      particleGeom.attributes.color.needsUpdate = true;
    };
  } else if (currentMode === 'goddust') {
    stageRoot.add(createPlayerMannequin());
    const baseRing = buildMinecraftModelGroup(singleJson);
    const orbitGroups = Array.from({ length: 10 }, () => {
      const tiltPivot = new THREE.Group();
      const spinPivot = new THREE.Group();
      const mesh = baseRing.clone(true);
      spinPivot.add(mesh);
      tiltPivot.add(spinPivot);
      stageRoot.add(tiltPivot);
      return { tiltPivot, spinPivot, mesh };
    });
    stageRoot.add(particlePoints);

    activeUpdater = (mcTicks) => {
      const p = liveParams;
      const darkCol = new THREE.Color(p.particlesAndStats.darkDustColor);
      const glowCol = new THREE.Color(p.particlesAndStats.glowDustColor);
      for (let i = 0; i < 10; i++) {
        const speed = p.godDust.speedBase + (i % 3) * p.godDust.speedStep;
        const phase = i * 0.628318 + THREE.MathUtils.degToRad(mcTicks * speed);
        const tiltX = ((i * 37) % 180) - 90.0;
        const tiltZ = ((i * 53) % 140) - 70.0;
        const radius = p.godDust.radiusBase + (i % 3) * p.godDust.radiusStep;

        const { tiltPivot, spinPivot, mesh } = orbitGroups[i];
        tiltPivot.position.set(0, 1.05, 0);
        applyPoseRotations(tiltPivot, [['x', tiltX], ['z', tiltZ]]);
        spinPivot.rotation.set(0, phase, 0);
        mesh.position.set(radius, 0, 0);
        applyPoseRotations(mesh, [['x', 90.0], ['y', mcTicks * p.godDust.ringSpinSpeed + i * 36.0]]);
        mesh.scale.setScalar(p.godDust.scale);
      }

      for (let k = 0; k < MAX_PARTICLES; k++) {
        const idx3 = k * 3;
        const a = (k * 2.39996) + mcTicks * (k % 2 === 0 ? 0.04 : -0.03);
        const rad = 0.6 + ((k * 17) % 100) / 100 * 1.45;
        const y = 0.15 + ((k * 31 + Math.floor(mcTicks * 0.35)) % 100) / 100 * 1.95;
        particlePositions[idx3] = Math.cos(a) * rad;
        particlePositions[idx3 + 1] = y;
        particlePositions[idx3 + 2] = Math.sin(a) * rad;
        const c = k % 5 === 0 ? glowCol : darkCol;
        particleColors[idx3] = c.r;
        particleColors[idx3 + 1] = c.g;
        particleColors[idx3 + 2] = c.b;
      }
      particleGeom.attributes.position.needsUpdate = true;
      particleGeom.attributes.color.needsUpdate = true;
    };
  } else if (currentMode === 'godhalo') {
    stageRoot.add(createPlayerMannequin());
    const baseRing = buildMinecraftModelGroup(singleJson);
    const haloAnchor = new THREE.Group();
    stageRoot.add(haloAnchor);
    const rings = Array.from({ length: 10 }, () => {
      const m = baseRing.clone(true);
      haloAnchor.add(m);
      return m;
    });

    activeUpdater = (mcTicks) => {
      const p = liveParams;
      haloAnchor.position.set(0, p.godHalo.yHeight, p.godHalo.zOffset);
      const haloAngleOffset = -(mcTicks * p.godHalo.angleSpeed) % 360.0;
      const haloRadius = p.godHalo.haloRadius;
      for (let i = 0; i < 10; i++) {
        const theta = THREE.MathUtils.degToRad(i * 36.0 + haloAngleOffset);
        const r = rings[i];
        r.position.set(Math.cos(theta) * haloRadius, Math.sin(theta) * haloRadius, 0);
        applyPoseRotations(r, [['x', 90.0], ['y', (mcTicks * p.godHalo.selfSpinSpeed + i * 36.0) % 360.0]]);
        r.scale.setScalar(p.godHalo.scale);
      }
    };
  } else if (currentMode === 'barrage') {
    const baseRing = buildMinecraftModelGroup(singleJson);
    const spiralRoot = new THREE.Group();
    spiralRoot.position.set(0, 0.65, 0);
    stageRoot.add(spiralRoot);
    const rings = Array.from({ length: 10 }, () => {
      const m = baseRing.clone(true);
      spiralRoot.add(m);
      return m;
    });
    stageRoot.add(particlePoints);

    activeUpdater = (mcTicks) => {
      const p = liveParams;
      const energyCol = new THREE.Color(p.particlesAndStats.barrageEnergyColor);
      const spinDeg = (mcTicks * p.launchedRing.barrageSpinRate) % 360.0;
      const r = p.launchedRing.barrageOrbitRadius;
      const step = p.launchedRing.barrageDepthStep;
      for (let i = 0; i < 10; i++) {
        const a = (Math.PI * 2 * i) / 10 + THREE.MathUtils.degToRad(spinDeg * 0.65);
        const depthOffset = (i - 4.5) * step;
        const ring = rings[i];
        ring.position.set(Math.cos(a) * r, Math.sin(a) * r, depthOffset);
        applyPoseRotations(ring, [
          ['x', 90.0 + Math.sin(a) * 14.0],
          ['y', spinDeg + i * 36.0],
        ]);
        ring.scale.setScalar(p.launchedRing.barrageScale);
      }

      for (let k = 0; k < MAX_PARTICLES; k++) {
        const idx3 = k * 3;
        if (k < 60) {
          const z = ((k / 60) - 0.5) * 2.4 - ((mcTicks * 0.14) % 0.6);
          const ang = k * 1.1 + mcTicks * 0.3;
          particlePositions[idx3] = Math.cos(ang) * 0.38;
          particlePositions[idx3 + 1] = 0.65 + Math.sin(ang) * 0.38;
          particlePositions[idx3 + 2] = z;
          particleColors[idx3] = energyCol.r;
          particleColors[idx3 + 1] = energyCol.g;
          particleColors[idx3 + 2] = energyCol.b;
        } else {
          particlePositions[idx3 + 1] = -999;
        }
      }
      particleGeom.attributes.position.needsUpdate = true;
      particleGeom.attributes.color.needsUpdate = true;
    };
  } else if (currentMode === 'cage') {
    stageRoot.add(createPlayerMannequin(0x523139, 0.78));
    const baseRing = buildMinecraftModelGroup(singleJson);
    const rings = Array.from({ length: 10 }, () => {
      const m = baseRing.clone(true);
      stageRoot.add(m);
      return m;
    });

    activeUpdater = (mcTicks) => {
      const p = liveParams;
      const progress = (mcTicks % 40) / 40;
      const t = Math.min(1.0, progress * 2.2);
      const constrictRadius = THREE.MathUtils.lerp(p.barrageCage.startRadius, p.barrageCage.endRadius, t);
      const spinAngle = (mcTicks * 28.0) % 360.0;
      const centerHeight = 0.94;
      for (let i = 0; i < 10; i++) {
        const yOff = ((i / 9.0) - 0.5) * 1.71;
        const thetaDeg = spinAngle * (i % 2 === 0 ? 1.0 : -1.0) + i * 36.0;
        const ring = rings[i];
        ring.position.set(0, centerHeight + yOff, 0);
        applyPoseRotations(ring, [['y', thetaDeg], ['z', ((i % 3) - 1) * 18.0]]);
        ring.scale.set(constrictRadius, 1.05, constrictRadius);
      }
    };
  }
}

function buildInteractiveParamControls() {
  paramControlsEl.innerHTML = '';
  for (const grp of PARAM_SCHEMA) {
    const box = document.createElement('div');
    box.className = 'param-group';
    box.innerHTML = `<div class="section-label">${grp.group}</div>`;

    for (const item of grp.items) {
      const row = document.createElement('div');
      row.className = 'param-row';
      const top = document.createElement('div');
      top.className = 'param-top';

      const lbl = document.createElement('span');
      lbl.textContent = item.label;
      top.appendChild(lbl);

      if (item.type === 'color') {
        const colorInput = document.createElement('input');
        colorInput.type = 'color';
        colorInput.dataset.paramKey = item.key;
        colorInput.addEventListener('input', () => handleParamEdit(item.key, colorInput.value));
        top.appendChild(colorInput);
        row.appendChild(top);
      } else {
        const numInput = document.createElement('input');
        numInput.type = 'number';
        numInput.step = String(item.step);
        numInput.dataset.paramKey = item.key;

        const rangeInput = document.createElement('input');
        rangeInput.type = 'range';
        rangeInput.min = String(item.min);
        rangeInput.max = String(item.max);
        rangeInput.step = String(item.step);
        rangeInput.dataset.paramRange = item.key;

        rangeInput.addEventListener('input', () => {
          const val = Number.parseFloat(rangeInput.value);
          numInput.value = String(val);
          handleParamEdit(item.key, val);
        });
        numInput.addEventListener('input', () => {
          const val = Number.parseFloat(numInput.value);
          if (!Number.isFinite(val)) return;
          rangeInput.value = String(val);
          handleParamEdit(item.key, val);
        });

        top.appendChild(numInput);
        row.appendChild(top);
        row.appendChild(rangeInput);
      }
      box.appendChild(row);
    }
    paramControlsEl.appendChild(box);
  }
}

function syncParamControlsFromLive() {
  if (!liveParams) return;
  for (const el of paramControlsEl.querySelectorAll('[data-param-key]')) {
    const val = getNested(liveParams, el.dataset.paramKey);
    if (val !== undefined) el.value = String(val);
  }
  for (const el of paramControlsEl.querySelectorAll('[data-param-range]')) {
    const val = getNested(liveParams, el.dataset.paramRange);
    if (val !== undefined) el.value = String(val);
  }
}

function recomputeParamsFromSandbox() {
  liveParams = parseJavaParamsFromTexts({
    livingMixin: sandboxSources.get('LivingEntityRendererMixin.java') || '',
    launchedRenderer: sandboxSources.get('LaunchedRingRenderer.java') || '',
    avatarLayer: sandboxSources.get('TenRingsAvatarLayer.java') || '',
    stateManager: sandboxSources.get('TenRingsStateManager.java') || '',
  });
  syncParamControlsFromLive();
}

function handleParamEdit(key, val) {
  if (!liveParams) return;
  setNested(liveParams, key, val);

  if (!chkWriteJava.checked) return;

  if (isSandboxMode) {
    const fileId = PARAM_TARGET_FILE[key];
    if (fileId && sandboxSources.has(fileId)) {
      const updated = applyParamToSourceText(sandboxSources.get(fileId), key, val);
      if (updated) {
        sandboxSources.set(fileId, updated);
        if (!editorDirty && fileSelect.value === fileId) {
          const scrollTop = codeEditor.scrollTop;
          codeEditor.value = updated;
          codeEditor.scrollTop = scrollTop;
        }
        lastEventTime.textContent = `Sandbox: ${fileId}`;
      }
    }
    return;
  }

  clearTimeout(paramWriteTimers.get(key));
  paramWriteTimers.set(
    key,
    setTimeout(async () => {
      paramWriteTimers.delete(key);
      try {
        const res = await fetch('./api/update-param', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ key, value: val }),
        });
        const data = await res.json();
        if (data.ok && data.changed) {
          lastEventTime.textContent = `Wrote ${data.file}`;
          if (!editorDirty && data.file === fileSelect.value) {
            await loadSourceIntoEditor(fileSelect.value);
          }
        }
      } catch (err) {
        showToast(`Write error: ${err.message}`);
      }
    }, 90)
  );
}

async function fetchSourcePayload(fileId) {
  if (isSandboxMode) {
    const res = await fetch(`./api/source/${encodeURIComponent(fileId)}.json`, { cache: 'no-store' });
    return res.json();
  }
  const res = await fetch(`./api/source?file=${encodeURIComponent(fileId)}&t=${Date.now()}`, { cache: 'no-store' });
  return res.json();
}

async function loadSourceIntoEditor(fileId) {
  let content;
  if (isSandboxMode && sandboxSources.has(fileId)) {
    content = sandboxSources.get(fileId);
  } else {
    const data = await fetchSourcePayload(fileId);
    if (!data.ok) return;
    content = data.content;
    if (isSandboxMode) {
      sandboxSources.set(fileId, content);
      if (!originalSources.has(fileId)) originalSources.set(fileId, content);
    }
  }
  const scrollTop = codeEditor.scrollTop;
  codeEditor.value = content;
  codeEditor.scrollTop = scrollTop;
  editorDirty = false;
  editorLines.textContent = `${content.split('\n').length} lines`;
  editorStatus.textContent = isSandboxMode ? 'Sandbox live (in-browser)' : 'Synced to disk & VS Code';
  editorStatus.style.color = isSandboxMode ? '#3be8ff' : '#34d399';
}

async function saveEditorChange() {
  const fileId = fileSelect.value;
  const content = codeEditor.value;

  if (isSandboxMode) {
    try {
      sandboxSources.set(fileId, content);
      if (fileId.endsWith('.json')) {
        const parsed = JSON.parse(content);
        modelCache.set(fileId.replace('.json', ''), parsed);
        rebuildStage();
      } else {
        recomputeParamsFromSandbox();
      }
      editorDirty = false;
      editorStatus.textContent = 'Sandbox updated live (3D synced)';
      editorStatus.style.color = '#3be8ff';
      lastEventTime.textContent = `${fileId} (sandbox)`;
    } catch (err) {
      editorStatus.textContent = `JSON wait: ${err.message}`;
      editorStatus.style.color = '#f59e0b';
    }
    return;
  }

  try {
    const res = await fetch(`./api/source?file=${encodeURIComponent(fileId)}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ content }),
    });
    const data = await res.json();
    if (!data.ok) {
      editorStatus.textContent = `Parse wait: ${data.error}`;
      editorStatus.style.color = '#f59e0b';
      return;
    }
    editorDirty = false;
    if (data.params) {
      liveParams = data.params;
      syncParamControlsFromLive();
    }
    editorStatus.textContent = 'Live synced to 3D + VS Code';
    editorStatus.style.color = '#34d399';
    lastEventTime.textContent = `${fileId} (live)`;
  } catch (err) {
    editorStatus.textContent = `Error: ${err.message}`;
    editorStatus.style.color = '#f87171';
  }
}

async function fetchModelsAndParams() {
  const bust = Date.now();
  const [single, right, left, params] = await Promise.all([
    fetch(`./api/model/ten_ring_single.json?t=${bust}`, { cache: 'no-store' }).then((r) => r.json()),
    fetch(`./api/model/ten_rings_right.json?t=${bust}`, { cache: 'no-store' }).then((r) => r.json()),
    fetch(`./api/model/ten_rings_left.json?t=${bust}`, { cache: 'no-store' }).then((r) => r.json()),
    fetch(`./api/live-params.json?t=${bust}`, { cache: 'no-store' }).then((r) => r.json()),
  ]);
  modelCache.set('ten_ring_single', single);
  modelCache.set('ten_rings_right', right);
  modelCache.set('ten_rings_left', left);
  originalModelCache.set('ten_ring_single', JSON.stringify(single));
  liveParams = params;
  syncParamControlsFromLive();
  rebuildStage();
}

async function detectServerMode() {
  try {
    const res = await fetch('./api/mode', { cache: 'no-store' });
    if (!res.ok) return false;
    const data = await res.json();
    return data && data.mode === 'local-2way';
  } catch {
    return false;
  }
}

async function init() {
  resizeViewport();
  buildInteractiveParamControls();

  const local2Way = await detectServerMode();
  isSandboxMode = !local2Way;

  if (isSandboxMode) {
    connBadge.style.color = '#3be8ff';
    connBadge.style.borderColor = 'rgba(59, 232, 255, 0.45)';
    connBadge.style.background = 'rgba(59, 232, 255, 0.14)';
    connText.textContent = 'SANDBOX LIVE';
    editorTitle.textContent = 'Live Code Editor (Browser Sandbox)';
    writeToggleLabel.textContent = 'Sync Sliders ↔ Sandbox Code';
    sandboxNote.style.display = 'block';
  } else {
    editorTitle.textContent = 'Live Code Editor (2-Way ↔ VS Code)';
  }

  await Promise.all(['0', '1', '2'].map((k) => loadTextureSlot(k)));
  await fetchModelsAndParams();

  if (isSandboxMode) {
    const allEditable = [
      'LivingEntityRendererMixin.java',
      'LaunchedRingRenderer.java',
      'TenRingsAvatarLayer.java',
      'TenRingsStateManager.java',
      'ten_ring_single.json',
    ];
    await Promise.all(
      allEditable.map(async (f) => {
        const data = await fetchSourcePayload(f);
        if (data && data.ok) {
          sandboxSources.set(f, data.content);
          originalSources.set(f, data.content);
        }
      })
    );
  }

  await loadSourceIntoEditor(fileSelect.value);
  resetCameraForMode(currentMode);

  if (!isSandboxMode) {
    const evt = new EventSource('./api/events');
    evt.addEventListener('connected', () => {
      connBadge.style.color = '#34d399';
      connText.textContent = 'LIVE';
    });
    evt.onerror = () => {
      connBadge.style.color = '#f59e0b';
      connText.textContent = 'RECONNECTING';
    };
    evt.addEventListener('change', async (msg) => {
      const data = JSON.parse(msg.data);
      const t0 = performance.now();
      try {
        if (data.kind === 'texture') {
          await Promise.all(['0', '1', '2'].map((k) => loadTextureSlot(k)));
          rebuildStage();
        } else if (data.kind === 'model') {
          await fetchModelsAndParams();
        } else if (data.kind === 'java') {
          liveParams = await fetch(`./api/live-params.json?t=${Date.now()}`, { cache: 'no-store' }).then((r) => r.json());
          syncParamControlsFromLive();
        }
        const shortName = data.file.split('/').pop();
        if (data.source === 'external' && shortName === fileSelect.value && !editorDirty) {
          await loadSourceIntoEditor(fileSelect.value);
        }
        const ms = Math.max(1, Math.round(performance.now() - t0));
        lastEventTime.textContent = `${shortName} (${ms} ms)`;
        showToast(`Live updated: ${shortName}`);
      } catch (err) {
        showToast(`Waiting on edit: ${err.message}`);
      }
    });
  }
}

codeEditor.addEventListener('input', () => {
  editorDirty = true;
  editorLines.textContent = `${codeEditor.value.split('\n').length} lines`;
  editorStatus.textContent = isSandboxMode ? 'Updating 3D sandbox...' : 'Typing... auto-syncing';
  editorStatus.style.color = '#f59e0b';
  clearTimeout(editorSaveTimer);
  editorSaveTimer = setTimeout(saveEditorChange, isSandboxMode ? 100 : 180);
});

codeEditor.addEventListener('keydown', (e) => {
  if (e.key === 'Tab') {
    e.preventDefault();
    const start = codeEditor.selectionStart;
    const end = codeEditor.selectionEnd;
    codeEditor.value = codeEditor.value.slice(0, start) + '    ' + codeEditor.value.slice(end);
    codeEditor.selectionStart = codeEditor.selectionEnd = start + 4;
    codeEditor.dispatchEvent(new Event('input'));
  }
});

fileSelect.addEventListener('change', () => loadSourceIntoEditor(fileSelect.value));

btnResetFile.addEventListener('click', async () => {
  const fileId = fileSelect.value;
  if (isSandboxMode && originalSources.has(fileId)) {
    const orig = originalSources.get(fileId);
    sandboxSources.set(fileId, orig);
    codeEditor.value = orig;
    editorDirty = false;
    if (fileId.endsWith('.json') && originalModelCache.has('ten_ring_single')) {
      modelCache.set('ten_ring_single', JSON.parse(originalModelCache.get('ten_ring_single')));
      rebuildStage();
    } else {
      recomputeParamsFromSandbox();
    }
    showToast(`Reset ${fileId} to original`);
  } else {
    await loadSourceIntoEditor(fileId);
    showToast(`Reloaded ${fileId}`);
  }
});

btnDownloadFile.addEventListener('click', () => {
  const fileId = fileSelect.value;
  const blob = new Blob([codeEditor.value], { type: 'text/plain;charset=utf-8' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = fileId;
  a.click();
  URL.revokeObjectURL(a.href);
  showToast(`Exported ${fileId}`);
});

btnToggleEditor.addEventListener('click', () => {
  const hidden = appShell.classList.toggle('editor-hidden');
  btnToggleEditor.textContent = hidden ? 'Show Code' : 'Hide Code';
  resizeViewport();
});

modeButtons.addEventListener('click', (e) => {
  const btn = e.target.closest('button[data-mode]');
  if (!btn) return;
  currentMode = btn.dataset.mode;
  for (const b of modeButtons.querySelectorAll('button')) b.classList.toggle('active', b === btn);
  rebuildStage();
  resetCameraForMode(currentMode);
});

btnPlay.addEventListener('click', () => {
  isPlaying = !isPlaying;
  btnPlay.textContent = isPlaying ? 'Pause' : 'Play';
});

btnResetCam.addEventListener('click', () => resetCameraForMode(currentMode));

btnGrid.addEventListener('click', () => {
  showGrid = !showGrid;
  gridHelper.visible = showGrid;
  axesHelper.visible = showGrid;
  btnGrid.textContent = `Grid: ${showGrid ? 'On' : 'Off'}`;
});

speedSlider.addEventListener('input', () => {
  simSpeed = Number.parseFloat(speedSlider.value);
  speedVal.textContent = `${simSpeed.toFixed(1)}x`;
});

window.addEventListener('resize', resizeViewport);

let lastFrameMs = performance.now();
function animate(nowMs) {
  requestAnimationFrame(animate);
  const dt = Math.min(0.1, (nowMs - lastFrameMs) / 1000);
  lastFrameMs = nowMs;

  if (isPlaying) simTimeSec += dt * simSpeed;
  const mcTicks = simTimeSec * 20.0;
  for (const entry of texRegistry.values()) drawTextureFrame(entry, mcTicks);
  if (activeUpdater) activeUpdater(mcTicks);
  controls.update();
  renderer.render(scene, camera);
}

init().then(() => requestAnimationFrame(animate));
