export const GUIDE_DATA = {
  title: 'Shang-Chi Ten Rings — Modpack & Abilities Guide',
  subtitle: 'Minecraft 26.2 · Fabric >= 0.20.1 · Fabric API 0.161.0+26.2 · Java 25+',
  repoUrl: 'https://github.com/jai1aiger/shang-chi-ten-rings',
  releasesUrl: 'https://github.com/jai1aiger/shang-chi-ten-rings/releases',
  awakeningRule:
    'All Ten Rings abilities awaken ONLY when 5 Rings are placed in Hotbar Slot 1 (Main Hand, index 0) AND 5 Rings are placed in your Offhand (Totem Slot). Active attacks (Abilities 2–5) require currently selecting Slot 1; Auto-Defense works on any slot once paired.',
  abilities: [
    {
      name: '1. Auto-Defense Dome',
      badge: 'Passive · Always Active',
      trigger: 'Automatic when HP drops < 6 hearts (12.0 HP), or intercepts a hit pushing HP < 12.0',
      stats: 'Duration: 10s (200 ticks, ends early >= 3s if >= 17.5 HP) · Cooldown: 15s (300 ticks)',
      description:
        'Deploys a spinning 10-ring half-circle dome, blocks all incoming physical and magic damage (except /kill), cleanses all harmful effects and fire, grants Regeneration III, and repels attackers + hostile projectiles (3.4-block radius).',
      previewMode: 'defense',
      previewLabel: 'Preview Dome in 3D',
    },
    {
      name: '2. Long-Range Ring Launch',
      badge: 'Active · Slot 1 Selected',
      trigger: 'Left-Click aiming at a distant mob or player (beyond melee range, up to 36 blocks)',
      stats: 'Damage: 4.0 True HP (2 hearts, ignores armor & Protection) · Cooldown: 18 ticks (0.9s) · Max 5 rings out',
      description:
        'Launches a homing armor-piercing ring at 2.25 speed that strikes the target with cyan sparks and curves back to your forearm.',
      previewMode: 'forearms',
      previewLabel: 'Preview 5+5 Rings in 3D',
    },
    {
      name: '3. Close-Range Combat Punch',
      badge: 'Melee · Slot 1 Selected',
      trigger: 'Melee Left-Click on an entity within melee reach',
      stats: 'Damage: 11.0 Base (Sharpness V Netherite Sword parity) · Fire Aspect II (8s) · Knockback II',
      description:
        'Delivers rapid martial-arts punches matching a maxed Netherite Sword, ignites foes for 8 seconds, knocks them back, and deals 6.0 Sweeping Edge splash damage within 1.6 blocks.',
      previewMode: 'single',
      previewLabel: 'Preview Single Ring',
    },
    {
      name: '4. God Mode Awakening (Slam -> Dust -> Halo)',
      badge: 'Awakening · Slot 1 Selected',
      trigger: 'Simultaneous Left-Click + Right-Click (220 ms window)',
      stats: 'Slam: 14.0 AoE DMG (5.5b) · Dust Veil: 10s · God Mode: 6m (7200 ticks) · Cooldown: 5m',
      description:
        'Phase A slams both ringed hands down, cracking blocks in a 5-block radius and shaking cameras (44b). Phase B shrouds you in a 10s dark dust veil with orbiting glowing rings. Phase C unlocks 6m Empowered God Mode with a vertical rear ring halo.',
      previewMode: 'goddust',
      previewLabel: 'Preview Dust Orbits in 3D',
    },
    {
      name: '4C. Silent Wind-Burst Leap',
      badge: 'God Mode Mobility',
      trigger: 'Right-Click (Use) on Slot 1 during Empowered God Mode',
      stats: 'Cooldown: 14 ticks (0.7s) · Fall-Damage Grace: 6s (120 ticks)',
      description:
        'Fires 1 ring straight downward beneath your feet and rockets you upward (1.32 Y + 0.42 forward) with zero wind-charge sound or gust burst. Pairs directly into Density VI Smash.',
      previewMode: 'godhalo',
      previewLabel: 'Preview Back Halo in 3D',
    },
    {
      name: '4D. Density VI Mace Smash',
      badge: 'God Mode Aerial Slam',
      trigger: 'Falling Melee Left-Click (fallDistance > 1.5 blocks) on Slot 1 during God Mode',
      stats: 'Damage: Base 11.0 + Mace Fall Scaling + Density VI (+3.0 / block fallen) · 45% Splash AoE',
      description:
        'Turns any falling God Mode punch into a heavy Mace smash with shockwave bounce, 40-block camera shake, and sweeping splash damage.',
      previewMode: 'godhalo',
      previewLabel: 'Preview God Mode Halo',
    },
    {
      name: '5. Final Barrage',
      badge: 'Finisher · Empowered God Mode',
      trigger: 'Press Left Ctrl (key.shang_chi_ten_rings.final_barrage) on Slot 1 (up to 52-block lock)',
      stats: 'Damage: Up to 2000.0 HP (1000 hearts) True Piercing · Cooldown: 4s (80 ticks)',
      description:
        'Launches all 10 rear halo rings forward in a supersonic spiral (2.85 speed) with Warden sonic boom + thunder + 64-block tremor and wraps the victim in a 30-tick constricting ring cage. If the target holds a Totem of Undying, pops the Totem cleanly and crushes worn armor to ~2% durability.',
      previewMode: 'barrage',
      previewLabel: 'Preview Spiral Barrage in 3D',
    },
  ],
  combatFlow: [
    'Equip 5 Rings in Hotbar Slot 1 and 5 Rings in Offhand (Totem Slot) until "[Ten Rings] 10/10 Rings Awakened" appears.',
    'Select Slot 1: snipe distant mobs with Left-Click (Long-Range) or punch up close (Max Netherite Sword parity).',
    'Press Left + Right Click together to trigger the God Mode ground slam -> 10s dust veil -> 6m rear halo.',
    'During Empowered God Mode, Right-Click to leap silently (4C), Left-Click while falling for Density VI Smash (4D), and press Left Ctrl for Final Barrage (5).',
  ],
  modpackSteps: [
    'Install Fabric Loader >= 0.20.1 for Minecraft 26.2 and configure Java 25+.',
    'Download shang_chi_ten_rings-1.0.0.jar from GitHub Releases and place it with Fabric API (0.161.0+26.2) inside .minecraft/mods/ (or your launcher instance mods/ folder).',
    'Recommended 26.2 Modpack Stack: Sodium 0.9.2, Iris 1.11.4, Lithium 0.25.3, FerriteCore 9.0.0, ImmediatelyFast 1.16.5, EntityCulling 1.11.3, Cloth Config 26.2.155, Mod Menu 20.0.3, Gamma Utils 3.1.3.',
    'Compatible with companion 26.2 mods (Water Wheel Battle Axe & Nether Spear) in the same mods/ folder.',
    'Multiplayer: Install the mod + Fabric API on both server and clients so 3D ring animations and cages synchronize.',
  ],
  commands: [
    '/give @s shang_chi_ten_rings:ten_rings_right',
    '/give @s shang_chi_ten_rings:ten_rings_left',
  ],
  recipes: [
    {
      title: 'Main-Arm Five Rings (Slot 1)',
      note: '3x3 Crafting Table — fill all 9 slots with Netherite Ingots -> shang_chi_ten_rings:ten_rings_right',
      grid: ['N', 'N', 'N', 'N', 'N', 'N', 'N', 'N', 'N'],
      legend: 'N = Netherite Ingot (minecraft:netherite_ingot)',
    },
    {
      title: 'Off-Arm Five Rings (Totem Slot)',
      note: 'Shapeless 1:1 Swap — place 1x Main-Arm Rings anywhere in a crafting grid to convert to Off-Arm Rings (and vice versa).',
      grid: ['R', '', '', '', '', '', '', '', ''],
      legend: 'R = Ten Rings (Main Arm) <-> Ten Rings (Off-Arm)',
    },
  ],
};
