# Shang-Chi Ten Rings (Fabric 26.2)

[![Minecraft](https://img.shields.io/badge/Minecraft-26.2-3B8526?style=flat-square)](https://www.minecraft.net/)
[![Loader](https://img.shields.io/badge/Fabric-0.20.1+-DBD0B4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-25-ED8B00?style=flat-square)](https://adoptium.net/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square)](./LICENSE)

Equip **5 ancient rings in Hotbar Slot 1** and **5 rings in your Offhand (Totem Slot)** to awaken all Ten Rings abilities with custom Blockbench 3D ring models, animated cyan glyph textures, forearm layers, and full multiplayer synchronization.

> **Interactive Live 3D Studio & In-Page Guide (Safe Browser Sandbox):**
> - **Live Web App:** https://jai1aiger.github.io/shang-chi-ten-rings/
> - Includes an in-page **How to Use & Abilities** guide panel alongside the Three.js **Live Code & 3D Parameters Studio** (`live-preview/`, deployed to GitHub Pages and Vercel-ready via `vercel.json`). Any edits made in the public web studio run strictly inside your browser sandbox (`SANDBOX LIVE`) and **never modify the original mod or compiled `.jar`**.

---

## Requirements

- **Minecraft:** `26.2`
- **Mod Loader:** `Fabric Loader >= 0.20.1`
- **Required Dependency:** `Fabric API` (`0.161.0+26.2`)
- **Java:** `25+`

---

## How to Install & Use the Modpack

### 1. Installing the Mod / Modpack
1. Install **Fabric Loader `0.20.1+`** for **Minecraft `26.2`** in your launcher (Official Minecraft Launcher, Prism Launcher, Modrinth App, or SKlauncher) and configure **Java `25+`**.
2. Download `shang_chi_ten_rings-1.0.0.jar` from [GitHub Releases](../../releases) and place it along with **Fabric API (`0.161.0+26.2`)** into your instance's `.minecraft/mods/` (or `.minecraft/instances/<InstanceName>/mods/`) folder.
3. **Recommended 26.2 Fabric Modpack Stack (Optional Performance & QoL Mods):**
   - `sodium-fabric-0.9.2+mc26.2.jar` + `iris-fabric-1.11.4+mc26.2.jar`
   - `lithium-fabric-0.25.3+mc26.2.jar` + `ferritecore-9.0.0-fabric.jar` + `ImmediatelyFast-Fabric-1.16.5+26.2.jar` + `entityculling-fabric-1.11.3-mc26.2.jar`
   - `cloth-config-26.2.155.jar` + `modmenu-20.0.3.jar` + `Gamma-Utils-Fabric-3.1.3+mc26.2.jar`
4. **Combining with Companion 26.2 Mods:** You can drop `water_wheel_axe-1.0.0.jar` ([water-wheel-battle-axe](https://github.com/jai1aiger/water-wheel-battle-axe)) and `NetherSpearMod-1.0.0.jar` ([nether-spear-mod](https://github.com/jai1aiger/nether-spear-mod)) into the same `26.2` `mods/` folder — all three mods share Fabric API `0.161.0+26.2` without conflicts.
5. **Multiplayer:** Install `shang_chi_ten_rings-1.0.0.jar` + `Fabric API` on **both** the server and every connecting client so custom projectiles, forearm ring layers, cage visuals, and screen shake synchronize across players.

### 2. Getting the Rings In-Game
- **Creative Mode:** Open the **Combat** creative tab and take both **Shang-Chi Five Rings (Main Arm - Slot 1)** and **Shang-Chi Five Rings (Off-Arm - Totem Slot)**.
- **Commands:**
  ```mcfunction
  /give @s shang_chi_ten_rings:ten_rings_right
  /give @s shang_chi_ten_rings:ten_rings_left
  ```
- **Survival Crafting Recipes (3x3 Crafting Table):**
  - **Main Arm (Slot 1 — `shang_chi_ten_rings:ten_rings_right`):** Fill all `9` slots (`3x3`) with **Netherite Ingots**:
    ```text
    N N N
    N N N
    N N N
    ```
    *(where `N` = `minecraft:netherite_ingot`)*
  - **Off-Arm (Totem Slot — `shang_chi_ten_rings:ten_rings_left`):** Shapeless `1:1` conversion — place `1x` Main-Arm Rings in any crafting grid to convert to Off-Arm Rings (and place Off-Arm Rings in any crafting grid to convert back).

### 3. Mandatory Awakening Setup (5 + 5 Pairing)
All Ten Rings abilities unlock **only** when both halves are worn simultaneously in their required slots:
- **Hotbar Slot 1 (inventory index `0`):** `shang_chi_ten_rings:ten_rings_right` (or left variant)
- **Offhand (Totem Slot):** `shang_chi_ten_rings:ten_rings_left` (or right variant)

When paired, you receive the action-bar cue `"[Ten Rings] 10/10 Rings Awakened — Full Mastery Unlocked!"` and a Beacon resonance chime.
- **Passive protection (Auto-Defense Dome)** triggers as long as the 5+5 pairing is worn, even if you are holding another hotbar slot.
- **Active attacks (Abilities 2–5)** require **selecting Hotbar Slot 1**.

---

## Abilities & Controls (Complete Guide)

### Quick Reference Table

| Ability | Exact Trigger | Requirement | Duration / Cooldown | Key Effects |
| :--- | :--- | :--- | :--- | :--- |
| **1. Auto-Defense Dome** | Automatic when HP drops `< 6 hearts` (`12.0 HP`) or an incoming hit would drop HP `< 12.0` | `5+5` Awakened (any hotbar slot selected) | `10s` (`200` ticks) max; ends early after `3s` if healed `>= 17.5 HP`; `15s` (`300` ticks) cooldown | Deploys spinning 10-ring half-circle barrier, blocks all physical & magic damage (except `/kill`), cleanses all harmful effects + fire, grants **Regeneration III**, repels mobs & deflects projectiles (`3.4`-block inflation). |
| **2. Long-Range Ring Launch** | **Left-Click** aiming at a distant mob/player (beyond melee range, up to `36` blocks) | `5+5` Awakened + **Slot 1 selected** | `18` ticks (`0.9s`) cooldown; max `5` rings out at once | Fires a homing piercing ring (`2.25` speed) dealing `4.0` true damage (`2 hearts`, bypassing armor & Protection enchantments) and curves back to your forearm. |
| **3. Close-Range Combat Punch** | **Melee Left-Click** on an entity in melee range | `5+5` Awakened + **Slot 1 selected** | Instant melee attack | `11.0` base damage (Sharpness V Netherite Sword parity), **Fire Aspect II** (`8s` ignite), **Knockback II**, and **Sweeping Edge** splash (`6.0` damage in `1.6`-block radius). |
| **4. God Mode Awakening** | **Simultaneous Left-Click + Right-Click** (`220 ms` combo window) | `5+5` Awakened + **Slot 1 selected** | `0.8s` slam + `10s` Dust Veil + `6m` (`7200` ticks) Empowered God Mode; `5m` (`6000` ticks) cooldown after fade | **Phase A:** Ground slam cracks blocks (`5`-block radius), deals `14.0` AoE damage + knockback, and shakes cameras (`44`-block radius).<br>**Phase B:** `10s` dark dust shroud with randomly orbiting glowing rings.<br>**Phase C:** `6m` vertical clockwise rear ring halo + Boss Bar HUD. |
| **4C. Silent Wind-Burst Leap** | **Right-Click (`Use`)** on Slot 1 | **Empowered God Mode** (after 10s Dust Veil) + **Slot 1 selected** | `14` ticks (`0.7s`) cooldown; `6s` (`120` ticks) fall-damage grace | Fires 1 ring straight downward and launches you upward (`1.32` Y boost + `0.42` forward) with zero wind-charge sound or gust burst. |
| **4D. Density VI Mace Smash** | **Falling Melee Left-Click** (`fallDistance > 1.5` blocks) | **God Mode active** + **Slot 1 selected** | Instant on falling melee hit | Adds vanilla Mace fall scaling + **Density VI** bonus (`+3.0` damage per block fallen), triggers heavy Mace shockwave + camera shake (`40` blocks), `45%` splash AoE, and bounces you upward. |
| **5. Final Barrage** | Press **Left Ctrl** (`key.shang_chi_ten_rings.final_barrage`, rebindable under *Controls -> Shang-Chi Ten Rings*) | **Empowered God Mode** (after 10s Dust Veil) + **Slot 1 selected** (up to `52`-block lock) | `4s` (`80` ticks) cooldown after return | Fires all `10` rear halo rings forward in a supersonic spiral (`2.85` speed) with Warden sonic boom, thunder, earthquake screen shake (`64` blocks), and a `30`-tick constricting 10-ring cage around struck targets.<br>**Damage:** Up to **`2000.0 HP` (`1000 hearts`)** true armor-piercing damage.<br>**Totem Rule:** If the target holds a **Totem of Undying**, pops the Totem cleanly (`1.0 HP` + Totem buffs) and reduces worn armor durability to `~2%`. |

### Recommended Combat Flow
1. **Equip & Awaken:** Keep Five Rings in **Hotbar Slot 1** and **Offhand** so Auto-Defense protects you at all times.
2. **Skirmish:** Select Slot 1 to snipe distant foes with **Long-Range Ring Launch** (`Left-Click`) and finish nearby targets with **Close-Range Punch**.
3. **Awaken God Mode:** Press **Left + Right Click together** on Slot 1 to slam enemies away, vanish inside the `10s` dust veil, and form the `6`-minute rear halo.
4. **Aerial Mace Combo:** In Empowered God Mode, **Right-Click** to launch silently into the air (`4C`), then **Left-Click while falling** onto a target (`4D`) for massive Density VI Mace smash damage and bounce.
5. **Finisher:** Aim at your target (within `52` blocks) and press **Left Ctrl** (`5`) to unleash the 10-ring **Final Barrage** cage.

---

## Live 3D Studio & Parameter Preview (`live-preview/`)

### Hosted Live View (Direct Link + Vercel)
- **Live Deployed Studio (GitHub Pages):** https://jai1aiger.github.io/shang-chi-ten-rings/
- **Vercel One-Click Deploy:** Deploy directly to Vercel using [`vercel.json`](./vercel.json):

[![Deploy with Vercel](https://vercel.com/button)](https://vercel.com/new/clone?repository-url=https://github.com/jai1aiger/shang-chi-ten-rings)

- **In-Page Guide:** Click **How to Use & Abilities** in the 3D Stage HUD to browse modpack setup, crafting recipes, awakening rules, and clickable ability previews directly in the browser.
- **3D Stage Modes:** `1. Single Ring`, `2. Forearm 5+5 Rings`, `3. Defense Half-Circle Dome`, `4. God Mode: Dust Orbits`, `5. God Mode: Vertical Back Halo`, `6. Final Barrage: 10-Ring Spiral`, `7. Final Barrage: Constricting Cage`.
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
