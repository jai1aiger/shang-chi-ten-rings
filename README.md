# Shang-Chi Ten Rings (Fabric 26.2)

[![Minecraft](https://img.shields.io/badge/Minecraft-26.2-3B8526?style=flat-square)](https://www.minecraft.net/)
[![Loader](https://img.shields.io/badge/Fabric-0.20.1+-DBD0B4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-25-ED8B00?style=flat-square)](https://adoptium.net/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square)](./LICENSE)

Equip **5 ancient rings in Hotbar Slot 1** and **5 rings in your Offhand (Totem Slot)** to awaken all five Ten Rings abilities with custom Blockbench 3D ring models, animated cyan glyph textures, forearm layers, and full multiplayer synchronization.

> **Interactive Live 3D Studio (Safe Browser Sandbox):**
> - **Live Web App:** https://jai1aiger.github.io/shang-chi-ten-rings/
> - This repository includes a Three.js **Live Code & 3D Parameters Studio** (`live-preview/`, deployed to GitHub Pages and Vercel-ready via `vercel.json`). Any code or slider edits made in the public web studio run strictly inside your browser sandbox (`SANDBOX LIVE`) and **never modify the original mod or compiled `.jar`**.

---

## Requirements

- **Minecraft:** `26.2`
- **Mod Loader:** `Fabric Loader >= 0.20.1`
- **Dependencies:** `Fabric API` (`0.161.0+26.2`)
- **Java:** `25+`

---

## How to Use the Mod

### 1. Awakening Rule (5 + 5 Pairing)
All Ten Rings abilities unlock **only** when:
- `shang_chi_ten_rings:ten_rings_right` is placed in **Hotbar Slot 1** (Main Hand, index `0`), **and**
- `shang_chi_ten_rings:ten_rings_left` is placed in your **Offhand (Totem Slot)**.

### 2. Crafting Recipes
- **Five Rings (Main Arm — Slot 1):** Craft with **9 Netherite Ingots** filling a full `3x3` crafting grid (`shang_chi_ten_rings:ten_rings_right`).
- **Five Rings (Off-Arm — Totem Slot):** Place `1x` Main-Arm Rings in any crafting grid to swap `1:1` (`shang_chi_ten_rings:ten_rings_left`, and vice versa).

### 3. Abilities & Controls

| Ability | Trigger | Effect |
| :--- | :--- | :--- |
| **1. Auto-Defense Dome** | Automatic when HP drops `< 6 hearts` (`12.0 HP`) | Deploys a 10-ring half-circle dome, cleanses all harmful effects, blocks physical & magic damage, repels attackers/projectiles, and grants Regeneration (`10s` duration, `15s` cooldown). |
| **2. Long-Range Ring Launch** | **Left-Click** while aiming at a distant mob/player (Slot 1 selected) | Launches a homing piercing ring dealing `4.0` true damage (`~2 hearts` bypassing armor & Protection) and curves back to hand (`18`-tick axe cooldown). |
| **3. Close-Range Combat Punch** | **Melee Left-Click** (Slot 1 selected) | Fast punch matching a max-enchanted Netherite Sword (`11.0` base damage, Fire Aspect II, Knockback II, Sweeping Edge splash). |
| **4. God Mode Awakening** | **Simultaneous Left + Right Click** (Slot 1 selected, `5m` cooldown) | Slams both ringed hands into the ground cracking blocks, shrouds the user in a `10s` dark dust veil with random orbiting glowing rings, then activates `6m` empowered God Mode with a slow clockwise vertical rear halo. |
| **4C. Silent Wind-Burst Leap** | **Right-Click / Use** on Slot 1 during God Mode | Launches upward with a silent downward ring strike and fall-damage grace (zero wind-charge sound or gust burst). |
| **4D. Density VI Mace Smash** | **Falling Melee Left-Click** on Slot 1 during God Mode | Deals falling Mace smash + Density VI bonus damage (`+3.0 / block` fallen) with ground shockwave & bounce. |
| **5. Final Barrage** | **Left Ctrl** (or bound `key.shang_chi_ten_rings.final_barrage`) in God Mode | Fires all 10 rings forward in a supersonic spiral dealing up to `2000.0 HP` (`1000 hearts`) piercing damage with a constricting 10-ring cage. If the target holds a Totem of Undying, pops the Totem cleanly and reduces armor durability to `~2%`. |

---

## Installation (Players & Modpacks)

1. Install **Fabric Loader `0.20.1+`** for **Minecraft `26.2`** and place **Fabric API** into your `.minecraft/mods/` folder.
2. Download `shang_chi_ten_rings-1.0.0.jar` from [GitHub Releases](../../releases) and drop it into `.minecraft/mods/`.
3. Launch with **Java 25+**.

---

## Live 3D Studio & Parameter Preview (`live-preview/`)

### Hosted Live View (Direct Link + Vercel)
- **Live Deployed Studio (GitHub Pages):** https://jai1aiger.github.io/shang-chi-ten-rings/
- **Vercel One-Click Deploy:** Deploy directly to Vercel using [`vercel.json`](./vercel.json):

[![Deploy with Vercel](https://vercel.com/button)](https://vercel.com/new/clone?repository-url=https://github.com/jai1aiger/shang-chi-ten-rings)

- **Modes:** `1. Single Ring`, `2. Forearm 5+5 Rings`, `3. Defense Half-Circle Dome`, `4. God Mode: Dust Orbits`, `5. God Mode: Vertical Back Halo`, `6. Final Barrage: 10-Ring Spiral`, `7. Final Barrage: Constricting Cage`.
- **Safe Editing:** Edits to Java constants, JSON models, or sliders on the hosted web view stay in browser memory (`SANDBOX LIVE`) with **Export** and **Reset** controls — original repository files and mod JARs remain untouched.

### Run Locally (2-Way Sync with VS Code)
```bash
cd live-preview
npm install
node server.js
```
Open `http://127.0.0.1:4173` — changes made in VS Code (`src/main/java/...` or `src/main/resources/assets/...`) or in the studio UI update the 3D viewport via SSE in real time.

---

## Building the Mod from Source

```bash
gradle build
```
Compiled JARs are output to `build/libs/`.
