export const PARAM_TARGET_FILE = {
  'defenseDome.spinSpeed': 'LivingEntityRendererMixin.java',
  'defenseDome.domeRadius': 'LivingEntityRendererMixin.java',
  'defenseDome.ringYBase': 'LivingEntityRendererMixin.java',
  'defenseDome.ringYAmp': 'LivingEntityRendererMixin.java',
  'defenseDome.scale': 'LivingEntityRendererMixin.java',
  'godDust.speedBase': 'LivingEntityRendererMixin.java',
  'godDust.speedStep': 'LivingEntityRendererMixin.java',
  'godDust.radiusBase': 'LivingEntityRendererMixin.java',
  'godDust.radiusStep': 'LivingEntityRendererMixin.java',
  'godDust.ringSpinSpeed': 'LivingEntityRendererMixin.java',
  'godDust.scale': 'LivingEntityRendererMixin.java',
  'godHalo.yHeight': 'LivingEntityRendererMixin.java',
  'godHalo.zOffset': 'LivingEntityRendererMixin.java',
  'godHalo.angleSpeed': 'LivingEntityRendererMixin.java',
  'godHalo.haloRadius': 'LivingEntityRendererMixin.java',
  'godHalo.selfSpinSpeed': 'LivingEntityRendererMixin.java',
  'godHalo.scale': 'LivingEntityRendererMixin.java',
  'barrageCage.startRadius': 'LivingEntityRendererMixin.java',
  'barrageCage.endRadius': 'LivingEntityRendererMixin.java',
  'launchedRing.barrageSpinRate': 'LaunchedRingRenderer.java',
  'launchedRing.attackSpinRate': 'LaunchedRingRenderer.java',
  'launchedRing.barrageOrbitRadius': 'LaunchedRingRenderer.java',
  'launchedRing.barrageDepthStep': 'LaunchedRingRenderer.java',
  'launchedRing.barrageScale': 'LaunchedRingRenderer.java',
  'launchedRing.windScale': 'LaunchedRingRenderer.java',
  'launchedRing.attackScale': 'LaunchedRingRenderer.java',
  'forearmLayer.rightArmOffsetX': 'TenRingsAvatarLayer.java',
  'forearmLayer.leftArmOffsetX': 'TenRingsAvatarLayer.java',
  'forearmLayer.forearmY': 'TenRingsAvatarLayer.java',
  'forearmLayer.scale': 'TenRingsAvatarLayer.java',
  'particlesAndStats.darkDustColor': 'TenRingsStateManager.java',
  'particlesAndStats.glowDustColor': 'TenRingsStateManager.java',
  'particlesAndStats.barrageEnergyColor': 'TenRingsStateManager.java',
  'particlesAndStats.longRangeTrueDamage': 'TenRingsStateManager.java',
  'particlesAndStats.closePunchDamage': 'TenRingsStateManager.java',
  'particlesAndStats.densityBonusPerBlock': 'TenRingsStateManager.java',
  'particlesAndStats.finalBarrageDamage': 'TenRingsStateManager.java',
};

function findMethodRange(source, methodName) {
  const cleanName = methodName.replace(/\($/, '').replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const declRegex = new RegExp(`\\bvoid\\s+${cleanName}\\s*\\(`);
  const m = declRegex.exec(source);
  if (!m) return null;
  const braceStart = source.indexOf('{', m.index);
  if (braceStart < 0) return null;
  let depth = 0;
  for (let i = braceStart; i < source.length; i++) {
    const ch = source[i];
    if (ch === '{') depth++;
    else if (ch === '}') {
      depth--;
      if (depth === 0) return [braceStart, i + 1];
    }
  }
  return [braceStart, source.length];
}

function extractMethodBody(source, methodName) {
  const range = findMethodRange(source, methodName);
  return range ? source.slice(range[0], range[1]) : '';
}

function replaceInMethod(source, methodName, regex, replacer) {
  const range = findMethodRange(source, methodName);
  if (!range) return null;
  const body = source.slice(range[0], range[1]);
  if (!regex.test(body)) return null;
  const updated = body.replace(regex, replacer);
  return source.slice(0, range[0]) + updated + source.slice(range[1]);
}

function replaceInPatternSection(source, sectionRegex, innerRegex, replacer) {
  const secMatch = source.match(sectionRegex);
  if (!secMatch || secMatch.index === undefined) return null;
  const secText = secMatch[0];
  if (!innerRegex.test(secText)) return null;
  const updatedSec = secText.replace(innerRegex, replacer);
  return source.slice(0, secMatch.index) + updatedSec + source.slice(secMatch.index + secText.length);
}

function formatJavaFloat(num) {
  const n = Number(num);
  if (!Number.isFinite(n)) throw new Error('Invalid float value');
  const s = Number(n.toFixed(3)).toString();
  return s.includes('.') ? `${s}F` : `${s}.0F`;
}

function formatJavaHex(hexStr) {
  const clean = String(hexStr).replace(/^#|^0x/i, '').trim().toUpperCase();
  if (!/^[0-9A-F]{6}$/.test(clean)) throw new Error('Invalid 6-digit hex color');
  return clean;
}

function matchFloat(text, regex, fallback) {
  const m = text.match(regex);
  if (!m) return fallback;
  const parsed = Number.parseFloat(m[1]);
  return Number.isFinite(parsed) ? parsed : fallback;
}

function matchPairFloats(text, regex, fallbackA, fallbackB) {
  const m = text.match(regex);
  if (!m) return [fallbackA, fallbackB];
  const a = Number.parseFloat(m[1]);
  const b = Number.parseFloat(m[2]);
  return [
    Number.isFinite(a) ? a : fallbackA,
    Number.isFinite(b) ? b : fallbackB,
  ];
}

function matchHexColor(text, regex, fallback) {
  const m = text.match(regex);
  return m ? `#${m[1].toUpperCase()}` : fallback;
}

export function parseJavaParamsFromTexts({
  livingMixin = '',
  launchedRenderer = '',
  avatarLayer = '',
  stateManager = '',
  warnings = [],
}) {
  const domeBody = extractMethodBody(livingMixin, 'renderDefenseHalfCircleDome(');
  const dustBody = extractMethodBody(livingMixin, 'renderGodDustRandomOrbits(');
  const haloBody = extractMethodBody(livingMixin, 'renderGodVerticalBackHalo(');
  const cageBody = extractMethodBody(livingMixin, 'renderFinalBarrageCage(');

  const [ringYBase, ringYAmp] = matchPairFloats(
    domeBody,
    /float\s+ringY\s*=\s*(-?[\d.]+)F\s*\+\s*(-?[\d.]+)F/,
    0.85,
    0.55
  );
  const [dustSpeedBase, dustSpeedStep] = matchPairFloats(
    dustBody,
    /float\s+speed\s*=\s*(-?[\d.]+)F\s*\+\s*\(i\s*%\s*3\)\s*\*\s*(-?[\d.]+)F/,
    14.0,
    5.0
  );
  const [dustRadiusBase, dustRadiusStep] = matchPairFloats(
    dustBody,
    /float\s+radius\s*=\s*(-?[\d.]+)F\s*\+\s*\(i\s*%\s*3\)\s*\*\s*(-?[\d.]+)F/,
    1.55,
    0.24
  );
  const [cageStartRadius, cageEndRadius] = matchPairFloats(
    cageBody,
    /Mth\.lerp\([^;]*,\s*(-?[\d.]+)F,\s*(-?[\d.]+)F\)/,
    1.45,
    0.52
  );
  const [barrageSpinRate, attackSpinRate] = matchPairFloats(
    launchedRenderer,
    /MODE_FINAL_BARRAGE\s*\?\s*(-?[\d.]+)F\s*:\s*(-?[\d.]+)F/,
    42.0,
    34.0
  );
  const [rightArmOffsetX, leftArmOffsetX] = matchPairFloats(
    avatarLayer,
    /HumanoidArm\.RIGHT\s*\?\s*(-?[\d.]+)F\s*:\s*(-?[\d.]+)F/,
    -1.0,
    1.0
  );

  const barrageBlock = launchedRenderer.match(/if\s*\(state\.mode\s*==\s*LaunchedRingEntity\.MODE_FINAL_BARRAGE\)\s*\{[\s\S]*?\n\s{8}\}\s*else\s*if/)?.[0] ?? '';
  const windBlock = launchedRenderer.match(/else\s*if\s*\(state\.mode\s*==\s*LaunchedRingEntity\.MODE_WIND_BURST\)\s*\{[\s\S]*?\n\s{8}\}\s*else/)?.[0] ?? '';
  const attackBlock = launchedRenderer.match(/\}\s*else\s*\{[\s\S]*?poseStack\.popPose/)?.[0] ?? '';

  return {
    timestamp: Date.now(),
    warnings,
    defenseDome: {
      spinSpeed: matchFloat(domeBody, /float\s+spin\s*=\s*time\s*\*\s*(-?[\d.]+)F/, 10.0),
      domeRadius: matchFloat(domeBody, /float\s+domeRadius\s*=\s*(-?[\d.]+)F/, 1.48),
      ringYBase,
      ringYAmp,
      scale: matchFloat(domeBody, /poseStack\.scale\(\s*(-?[\d.]+)F/, 0.88),
    },
    godDust: {
      speedBase: dustSpeedBase,
      speedStep: dustSpeedStep,
      radiusBase: dustRadiusBase,
      radiusStep: dustRadiusStep,
      ringSpinSpeed: matchFloat(dustBody, /Axis\.YP\.rotationDegrees\(time\s*\*\s*(-?[\d.]+)F/, 22.0),
      scale: matchFloat(dustBody, /poseStack\.scale\(\s*(-?[\d.]+)F/, 0.85),
    },
    godHalo: {
      yHeight: matchFloat(haloBody, /poseStack\.translate\(\s*0\.0F,\s*(-?[\d.]+)F,\s*0\.0F\)/, 0.94),
      zOffset: matchFloat(haloBody, /poseStack\.translate\(\s*0\.0F,\s*0\.0F,\s*(-?[\d.]+)F\)/, -0.44),
      angleSpeed: matchFloat(haloBody, /haloAngleOffset\s*=\s*-\(time\s*\*\s*(-?[\d.]+)F\)/, 2.2),
      haloRadius: matchFloat(haloBody, /float\s+haloRadius\s*=\s*(-?[\d.]+)F/, 0.86),
      selfSpinSpeed: matchFloat(haloBody, /Axis\.YP\.rotationDegrees\(\(time\s*\*\s*(-?[\d.]+)F/, 4.0),
      scale: matchFloat(haloBody, /poseStack\.scale\(\s*(-?[\d.]+)F/, 0.68),
    },
    barrageCage: {
      startRadius: cageStartRadius,
      endRadius: cageEndRadius,
    },
    launchedRing: {
      barrageSpinRate,
      attackSpinRate,
      barrageOrbitRadius: matchFloat(barrageBlock, /float\s+r\s*=\s*(-?[\d.]+)F/, 0.28),
      barrageDepthStep: matchFloat(barrageBlock, /\(i\s*-\s*4\.5F\)\s*\*\s*(-?[\d.]+)F/, 0.14),
      barrageScale: matchFloat(barrageBlock, /poseStack\.scale\(\s*(-?[\d.]+)F/, 0.95),
      windScale: matchFloat(windBlock, /poseStack\.scale\(\s*(-?[\d.]+)F/, 1.30),
      attackScale: matchFloat(attackBlock, /poseStack\.scale\(\s*(-?[\d.]+)F/, 1.10),
    },
    forearmLayer: {
      rightArmOffsetX,
      leftArmOffsetX,
      forearmY: matchFloat(avatarLayer, /poseStack\.translate\(armOffsetX,\s*(-?[\d.]+)F\s*\/\s*16\.0F/, 6.8),
      scale: matchFloat(avatarLayer, /poseStack\.scale\(\s*(-?[\d.]+)F/, 0.95),
    },
    particlesAndStats: {
      darkDustColor: matchHexColor(stateManager, /DARK_DUST\s*=\s*new\s+DustParticleOptions\(\s*0x([0-9A-Fa-f]{6})/, '#282D36'),
      glowDustColor: matchHexColor(stateManager, /GLOW_DUST\s*=\s*new\s+DustParticleOptions\(\s*0x([0-9A-Fa-f]{6})/, '#3BE8FF'),
      barrageEnergyColor: matchHexColor(stateManager, /BARRAGE_ENERGY\s*=\s*new\s+DustParticleOptions\(\s*0x([0-9A-Fa-f]{6})/, '#5CF2FF'),
      longRangeTrueDamage: matchFloat(stateManager, /LONG_RANGE_TRUE_DAMAGE\s*=\s*(-?[\d.]+)F/, 4.0),
      closePunchDamage: matchFloat(stateManager, /CLOSE_PUNCH_DAMAGE\s*=\s*(-?[\d.]+)F/, 11.0),
      densityBonusPerBlock: matchFloat(stateManager, /DENSITY_VI_BONUS_PER_BLOCK\s*=\s*(-?[\d.]+)F/, 3.0),
      finalBarrageDamage: matchFloat(stateManager, /FINAL_BARRAGE_DAMAGE\s*=\s*(-?[\d.]+)F/, 2000.0),
    },
  };
}

export function applyParamToSourceText(source, key, value) {
  const f = () => formatJavaFloat(value);
  const scaleReplacer = () => `poseStack.scale(${f()}, ${f()}, ${f()})`;

  switch (key) {
    case 'defenseDome.spinSpeed':
      return replaceInMethod(source, 'renderDefenseHalfCircleDome(', /(float\s+spin\s*=\s*time\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'defenseDome.domeRadius':
      return replaceInMethod(source, 'renderDefenseHalfCircleDome(', /(float\s+domeRadius\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    case 'defenseDome.ringYBase':
      return replaceInMethod(source, 'renderDefenseHalfCircleDome(', /(float\s+ringY\s*=\s*)-?[\d.]+F(\s*\+\s*-?[\d.]+F)/, `$1${f()}$2`);
    case 'defenseDome.ringYAmp':
      return replaceInMethod(source, 'renderDefenseHalfCircleDome(', /(float\s+ringY\s*=\s*-?[\d.]+F\s*\+\s*)-?[\d.]+F/, `$1${f()}`);
    case 'defenseDome.scale':
      return replaceInMethod(source, 'renderDefenseHalfCircleDome(', /poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);

    case 'godDust.speedBase':
      return replaceInMethod(source, 'renderGodDustRandomOrbits(', /(float\s+speed\s*=\s*)-?[\d.]+F(\s*\+\s*\(i\s*%\s*3\)\s*\*\s*-?[\d.]+F)/, `$1${f()}$2`);
    case 'godDust.speedStep':
      return replaceInMethod(source, 'renderGodDustRandomOrbits(', /(float\s+speed\s*=\s*-?[\d.]+F\s*\+\s*\(i\s*%\s*3\)\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'godDust.radiusBase':
      return replaceInMethod(source, 'renderGodDustRandomOrbits(', /(float\s+radius\s*=\s*)-?[\d.]+F(\s*\+\s*\(i\s*%\s*3\)\s*\*\s*-?[\d.]+F)/, `$1${f()}$2`);
    case 'godDust.radiusStep':
      return replaceInMethod(source, 'renderGodDustRandomOrbits(', /(float\s+radius\s*=\s*-?[\d.]+F\s*\+\s*\(i\s*%\s*3\)\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'godDust.ringSpinSpeed':
      return replaceInMethod(source, 'renderGodDustRandomOrbits(', /(Axis\.YP\.rotationDegrees\(time\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'godDust.scale':
      return replaceInMethod(source, 'renderGodDustRandomOrbits(', /poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);

    case 'godHalo.yHeight':
      return replaceInMethod(source, 'renderGodVerticalBackHalo(', /(poseStack\.translate\(\s*0\.0F,\s*)-?[\d.]+F(,\s*0\.0F\))/, `$1${f()}$2`);
    case 'godHalo.zOffset':
      return replaceInMethod(source, 'renderGodVerticalBackHalo(', /(poseStack\.translate\(\s*0\.0F,\s*0\.0F,\s*)-?[\d.]+F(\))/, `$1${f()}$2`);
    case 'godHalo.angleSpeed':
      return replaceInMethod(source, 'renderGodVerticalBackHalo(', /(haloAngleOffset\s*=\s*-\(time\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'godHalo.haloRadius':
      return replaceInMethod(source, 'renderGodVerticalBackHalo(', /(float\s+haloRadius\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    case 'godHalo.selfSpinSpeed':
      return replaceInMethod(source, 'renderGodVerticalBackHalo(', /(Axis\.YP\.rotationDegrees\(\(time\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'godHalo.scale':
      return replaceInMethod(source, 'renderGodVerticalBackHalo(', /poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);

    case 'barrageCage.startRadius':
      return replaceInMethod(source, 'renderFinalBarrageCage(', /(Mth\.lerp\([^;]*,\s*)-?[\d.]+F(,\s*-?[\d.]+F\))/, `$1${f()}$2`);
    case 'barrageCage.endRadius':
      return replaceInMethod(source, 'renderFinalBarrageCage(', /(Mth\.lerp\([^;]*,\s*-?[\d.]+F,\s*)-?[\d.]+F(\))/, `$1${f()}$2`);

    case 'launchedRing.barrageSpinRate':
      return source.replace(/(MODE_FINAL_BARRAGE\s*\?\s*)-?[\d.]+F(\s*:\s*-?[\d.]+F)/, `$1${f()}$2`);
    case 'launchedRing.attackSpinRate':
      return source.replace(/(MODE_FINAL_BARRAGE\s*\?\s*-?[\d.]+F\s*:\s*)-?[\d.]+F/, `$1${f()}`);
    case 'launchedRing.barrageOrbitRadius':
      return replaceInPatternSection(source, /if\s*\(state\.mode\s*==\s*LaunchedRingEntity\.MODE_FINAL_BARRAGE\)\s*\{[\s\S]*?\n\s{8}\}\s*else\s*if/, /(float\s+r\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    case 'launchedRing.barrageDepthStep':
      return replaceInPatternSection(source, /if\s*\(state\.mode\s*==\s*LaunchedRingEntity\.MODE_FINAL_BARRAGE\)\s*\{[\s\S]*?\n\s{8}\}\s*else\s*if/, /(\(i\s*-\s*4\.5F\)\s*\*\s*)-?[\d.]+F/, `$1${f()}`);
    case 'launchedRing.barrageScale':
      return replaceInPatternSection(source, /if\s*\(state\.mode\s*==\s*LaunchedRingEntity\.MODE_FINAL_BARRAGE\)\s*\{[\s\S]*?\n\s{8}\}\s*else\s*if/, /poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);
    case 'launchedRing.windScale':
      return replaceInPatternSection(source, /else\s*if\s*\(state\.mode\s*==\s*LaunchedRingEntity\.MODE_WIND_BURST\)\s*\{[\s\S]*?\n\s{8}\}\s*else/, /poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);
    case 'launchedRing.attackScale':
      return replaceInPatternSection(source, /\}\s*else\s*\{[\s\S]*?poseStack\.popPose/, /poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);

    case 'forearmLayer.rightArmOffsetX':
      return source.replace(/(HumanoidArm\.RIGHT\s*\?\s*)-?[\d.]+F(\s*:\s*-?[\d.]+F)/, `$1${f()}$2`);
    case 'forearmLayer.leftArmOffsetX':
      return source.replace(/(HumanoidArm\.RIGHT\s*\?\s*-?[\d.]+F\s*:\s*)-?[\d.]+F/, `$1${f()}`);
    case 'forearmLayer.forearmY':
      return source.replace(/(poseStack\.translate\(armOffsetX,\s*)-?[\d.]+F(\s*\/\s*16\.0F)/, `$1${f()}$2`);
    case 'forearmLayer.scale':
      return source.replace(/poseStack\.scale\(\s*-?[\d.]+F,\s*-?[\d.]+F,\s*-?[\d.]+F\s*\)/, scaleReplacer);

    case 'particlesAndStats.darkDustColor':
      return source.replace(/(DARK_DUST\s*=\s*new\s+DustParticleOptions\(\s*0x)[0-9A-Fa-f]{6}/, `$1${formatJavaHex(value)}`);
    case 'particlesAndStats.glowDustColor':
      return source.replace(/(GLOW_DUST\s*=\s*new\s+DustParticleOptions\(\s*0x)[0-9A-Fa-f]{6}/, `$1${formatJavaHex(value)}`);
    case 'particlesAndStats.barrageEnergyColor':
      return source.replace(/(BARRAGE_ENERGY\s*=\s*new\s+DustParticleOptions\(\s*0x)[0-9A-Fa-f]{6}/, `$1${formatJavaHex(value)}`);
    case 'particlesAndStats.longRangeTrueDamage':
      return source.replace(/(LONG_RANGE_TRUE_DAMAGE\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    case 'particlesAndStats.closePunchDamage':
      return source.replace(/(CLOSE_PUNCH_DAMAGE\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    case 'particlesAndStats.densityBonusPerBlock':
      return source.replace(/(DENSITY_VI_BONUS_PER_BLOCK\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    case 'particlesAndStats.finalBarrageDamage':
      return source.replace(/(FINAL_BARRAGE_DAMAGE\s*=\s*)-?[\d.]+F/, `$1${f()}`);
    default:
      throw new Error(`Unknown param key: ${key}`);
  }
}
