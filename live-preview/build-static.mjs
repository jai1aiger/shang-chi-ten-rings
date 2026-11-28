import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { EDITABLE_FILES, parseLiveJavaParams } from './server.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const MOD_ROOT = path.resolve(__dirname, '..');
const ASSETS_DIR = path.join(MOD_ROOT, 'src', 'main', 'resources', 'assets', 'shang_chi_ten_rings');
const PUBLIC_DIR = path.join(__dirname, 'public');
const THREE_DIR = path.join(__dirname, 'node_modules', 'three');
const DIST_DIR = path.join(__dirname, 'dist');

function copyDirRecursive(src, dest) {
  fs.mkdirSync(dest, { recursive: true });
  for (const entry of fs.readdirSync(src, { withFileTypes: true })) {
    const s = path.join(src, entry.name);
    const d = path.join(dest, entry.name);
    if (entry.isDirectory()) copyDirRecursive(s, d);
    else fs.copyFileSync(s, d);
  }
}

fs.rmSync(DIST_DIR, { recursive: true, force: true });
fs.mkdirSync(DIST_DIR, { recursive: true });

// 1. Copy web app shell & shared parser
copyDirRecursive(PUBLIC_DIR, DIST_DIR);

// 2. Copy Three.js build & OrbitControls addon
if (!fs.existsSync(THREE_DIR)) {
  throw new Error('Missing node_modules/three. Run `npm install` inside live-preview first.');
}
copyDirRecursive(path.join(THREE_DIR, 'build'), path.join(DIST_DIR, 'vendor', 'three', 'build'));
copyDirRecursive(path.join(THREE_DIR, 'examples', 'jsm'), path.join(DIST_DIR, 'vendor', 'three', 'examples', 'jsm'));

// 3. Emit static API snapshots (non-destructive browser sandbox for Vercel)
const apiDir = path.join(DIST_DIR, 'api');
fs.mkdirSync(path.join(apiDir, 'model'), { recursive: true });
fs.mkdirSync(path.join(apiDir, 'texture'), { recursive: true });
fs.mkdirSync(path.join(apiDir, 'mcmeta'), { recursive: true });
fs.mkdirSync(path.join(apiDir, 'source'), { recursive: true });

fs.writeFileSync(path.join(apiDir, 'live-params.json'), JSON.stringify(parseLiveJavaParams(), null, 2));

for (const modelName of ['ten_ring_single.json', 'ten_rings_right.json', 'ten_rings_left.json']) {
  fs.copyFileSync(
    path.join(ASSETS_DIR, 'models', 'item', modelName),
    path.join(apiDir, 'model', modelName)
  );
}

for (const texFile of fs.readdirSync(path.join(ASSETS_DIR, 'textures', 'item'))) {
  const srcTex = path.join(ASSETS_DIR, 'textures', 'item', texFile);
  if (texFile.endsWith('.png')) {
    fs.copyFileSync(srcTex, path.join(apiDir, 'texture', texFile));
  } else if (texFile.endsWith('.mcmeta')) {
    fs.copyFileSync(srcTex, path.join(apiDir, 'mcmeta', texFile));
  }
}

// Provide null stub for static texture without .mcmeta
fs.writeFileSync(path.join(apiDir, 'mcmeta', 'shang_chi_ring.png.mcmeta'), 'null\n');
fs.writeFileSync(path.join(DIST_DIR, '.nojekyll'), '');

for (const [fileId, meta] of Object.entries(EDITABLE_FILES)) {
  const content = fs.readFileSync(meta.path, 'utf8');
  fs.writeFileSync(
    path.join(apiDir, 'source', `${fileId}.json`),
    JSON.stringify({ ok: true, file: fileId, kind: meta.kind, content })
  );
}

console.log(`[build-static] Built Vercel static bundle into ${DIST_DIR}`);
