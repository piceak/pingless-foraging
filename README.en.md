# Pingless Foraging

Minecraft **26.2** · Fabric Loader **0.19.5** · Fabric API **0.161.0+26.2** · Java **25**

Client-side visual prediction for Hypixel Galatea foraging. Handles **Fig / Mangrove / Helix** only.

> Prefers the game language: any Chinese locale gets Simplified Chinese, everything else gets English.

---

## 1. The mechanics first

Sweep does not only decide "how many blocks", it also decides **how long a break takes**. Both
formulas come from Hypixel's official wording (the wiki `Sweep` page quotes staff member `mrkeith`
on Discord):

**Break duration**

```
seconds = 1 / ((1.1 × sweep) / toughness)
        = toughness / (1.1 × sweep)
```

**Blocks per swing** (excluding the block you actually hit)

```
if (toughness <= 1) return min(35, (int) sweep);

x      = (sweep + sqrt(sweep) - toughness) / pow(toughness, 0.511);
blocks = 4 * log10(1 + pow(x, 1.9));
return min(20, blocks);          // Galatea cap is 20 (lowered from 35 on 2026-08-24)
```

**Toughness** (wiki `Toughness` page)

| Tree | Branch | Trunk / root |
|---|---|---|
| Fig | 5 | 10 |
| Mangrove | 25 | 50 |
| Helix | 150 | 150 |

Examples: Sweep 200 on Helix → `150 / 220 = 0.68s`, 1 + 8 = 9 blocks per swing.
Sweep 200 on a Fig trunk → `10 / 220 = 0.045s`, 1 + 15 = 16 blocks.

---

## 2. What it actually does

1. You left-click wood → the tree type is identified;
2. The formulas above give "how long until it breaks" and "how many blocks this swing covers";
3. A BFS from the hit point collects the nearest N connected blocks of that tree;
4. **Only blocks with the same block ID are collected**: white and red Helix are different blocks
   and the game never propagates Sweep from one to the other, so the BFS stops at a different ID
   and never spills into a neighbouring tree;
5. The breaking cracks are drawn on those blocks immediately, and the progress advances over
   "formula duration + ping compensation";
6. When the progress finishes the cracks are removed. **The blocks themselves are never touched** —
   whether they disappear is entirely up to the server.

The duration in step 2 is not taken straight from the Sweep you entered; a **ping compensation**
sits in between: visual duration = formula duration + one ping, which is solved backwards into a
smaller Sweep (the **calculated value**) used for the animation. Without it, at ping 300 you would
see "broken" 300 ms before the server agrees, while the block is still there. See section 6.

It **does not change blocks, does not change rendering, sends no packets, does not touch hitboxes
or collision, and does not automate anything**. The only visible effect is that the breaking cracks
start slightly before the server confirms.

---

## 3. Installation

1. Minecraft 26.2 + Fabric Loader ≥ 0.19.5;
2. Drop these three into `mods/`:
   `fabric-api-0.161.0+26.2.jar`, `fabric-language-kotlin-1.14.2+kotlin.2.4.21.jar`,
   `pingless-foraging-1.18.0.jar`;
   **delete any older `pingless-foraging-*.jar`** — two versions with the same mod id will clash;
3. Java 25 is required (a hard requirement of 26.2).

MoulConfig and libninepatch are **bundled into the jar** — do not install them separately.

---

## 4. First setup (~10 seconds)

**The block IDs are built in, nothing to bind** (captured in-game on Galatea, 2026-11):

| Tree | Block ID |
|---|---|
| Fig | `minecraft:stripped_spruce_wood` |
| Mangrove | `minecraft:mangrove_wood` |
| Helix (white) | `minecraft:stripped_birch_wood` |
| Helix (red) | `minecraft:stripped_mangrove_wood` |

Once you are on the server only one thing is left — enter your Sweep:

```
/pinglessforaging sweep 320
```

A short hint is printed on the first join of a world (3 seconds after the world loads). To see it
again: `/pinglessforaging guide`.

Each tree type only matches its own block ID and the BFS stops at any other ID, which is why the
red Helix next to a white Helix is never pulled in. If Hypixel changes textures or block IDs, run
`/pinglessforaging status` to see how many mappings are currently recognised; if that looks wrong,
edit `blockMap` in the config.

---

## 5. Commands

| Command | Effect |
|---|---|
| `/pinglessforaging` | **open the config screen** (this is the no-argument form) |
| `/pinglessforaging guide` | same as above, opens the config screen on the Guide page |
| `/pinglessforaging help` | all commands as a chat list |
| `/pinglessforaging toggle` | turn visual prediction on / off |
| `/pinglessforaging status` | configured Sweep, ping compensation, calculated values per tree |
| `/pinglessforaging sweep <value>` | enter the real Sweep from your stats panel — the only required value |
| `/pinglessforaging ping` | show current ping, how much is compensated, which 30 ms bin it lands in |
| `/pinglessforaging ping <ms>` | set the fixed ping value (e.g. `ping 180`) |

### 5.1 Config screen (MoulConfig)

The UI is NEU's **MoulConfig** (`org.notenoughupdates.moulconfig:modern-26.2:4.8.0`), shaded into
the jar. **The Kotlin runtime is not bundled — you need `fabric-language-kotlin`** (≥ 1.14.2, i.e.
the kotlin 2.4.21 build, the same one MoulConfig was compiled against).

Two categories in the left column:

- **Guide** — five sections (what this is, set Sweep, set ping, advanced options, commands), each
  rendered as a centred heading plus a body paragraph that wraps to the panel width at a normal
  font size. MoulConfig's stock InfoText card is a fixed-height single line of text squeezed into
  the left third, which crops anything longer; this mod ships its own paragraph renderer instead.
  At the bottom there is an "I've read it" toggle (a marker only).
- **Animation** — in daily use only two fields: **Sweep** (a text box, four-digit values fit) and
  **ping** (a text box, default 60). The "Advanced" accordion below holds: the ping free allowance
  (default 60, higher means a faster breaking animation), extra delay, timeout multiplier, search
  radius and max blocks per swing. Changes apply immediately and stay in sync both ways with
  `config/pingless-foraging.json` (edit the UI → JSON is written; change via command → the UI follows).

The "I've read it" toggle on the Guide page is **purely a marker and does nothing**.

Size: the jar is **~563 KB** (MoulConfig itself is ~522 KB plus this mod's classes); the Kotlin
runtime is left to `fabric-language-kotlin` and is not packaged twice.
This mod is **LGPL-3.0**, MoulConfig is LGPL-3.0 as well. `LICENSE` at the jar root is the full
LGPL-3.0 text; third-party licences live in `licenses/` (libninepatch, MPL-2.0).

**Language follows the game setting**: any Chinese locale (`zh_cn` / `zh_tw` / `zh_hk` / `zh_mo` …)
gets Simplified Chinese, everything else gets English. No restart needed — the next command output
or the next time the config screen opens uses the new language (`Lang.java` for commands,
`GuiText.java` for the config screen).

---

## 6. Sweep and ping compensation

### 6.1 Sweep is entered by hand only

Auto-reading the stats panel was removed (it misread same-named values in item lore). There is a
single entry point:

```
/pinglessforaging sweep 320
```

Enter the **real value** you see in the SkyBlock stats panel; do not pre-subtract anything. The mod
works out the deduction from your ping.

### 6.2 Why deduct at all, and the 60 ms free allowance

The client finishes `t = toughness / (1.1 × sweep)` and considers the block broken, but the server
only learns about it from your packet, and its block update has to travel back. That round trip is
your ping. At ping 300 you are 300 ms early: visually the block is already gone while the server is
still counting.

**Nothing is compensated below 60 ms**: the client's own prediction error and server tick jitter are
in that range anyway, and subtracting it would only make the animation feel sluggish. So 60 ms comes
off first, and only the remainder takes part in the calculation:

```
delay = max(0, ping - 60)
t_visual = toughness / (1.1 × S_set) + delay / 1000
```

Solved backwards, the Sweep actually used for rendering is:

```
1/S_calc = 1/S_set + 1.1 × (delay / 1000) / toughness
S_calc   = S_set × toughness / (toughness + 1.1 × delay/1000 × S_set)
```

**calculated value = set value − deduction**, where deduction = `S_set − S_calc`.
The calculated value is floored at 1, and the deduction is always ≥ 0 and strictly smaller than the
set value, so it can never go negative.

Note that toughness does not cancel out, so the deduction depends on the tree type. With the same
`S_set=1400 / ping=300` (effective delay 240):

| Tree | Deduction | Calculated value |
|---|---|---|
| Helix (T=150) | 996 | 404 |
| Mangrove trunk (T=50) | 1233 | 167 |
| Fig trunk (T=10) | 1363 | 37 |

Fig loses almost everything — at 1400 Sweep it would break in 6.5 ms, so dragging it out to 246 ms
requires exactly that. That is expected, not a bug.

### 6.3 The table

- ping in 0–60: no deduction (the 0 / 30 / 60 rows in the table are all 0).
- Everything above 60 is rounded **up in 30 ms bins** (better slightly slow than early), capped at 520.
- Sweep 0–1400 in steps of 100, 15 columns; ping rows 0, 30, …, 510 plus a final 520 row.
- Full table: `dist/sweep-deduction-table.csv` (one sheet each for fig branch/trunk, mangrove
  branch/trunk and helix).

The ping value is the fixed number you entered in the config — there is no sampling or averaging.

---

## 7. Calibration

Config file: `config/pingless-foraging.json` (the config screen edits this same file, so both stay
consistent). Rows marked "in UI" can be changed from `/pinglessforaging` → Animation instead of
editing JSON by hand.

| Field | Meaning |
|---|---|
| `sweep` | the real Sweep you entered (in UI) |
| `pingOverrideMs` | fixed ping, default 60; change in game with `ping <ms>` (in UI) |
| `pingFreeMs` | how much ping is not compensated, default 60. Higher means a faster breaking animation (in UI) |
| `firstRunTip` | whether the first-run hint still shows; set to false automatically after it is shown |
| `latencyOffsetMs` | extra milliseconds on top of the ping compensation, normally leave at 0 (in UI) |
| `timeoutMultiplier` | drop the progress bar when `duration × this factor` passes without completion (safety net, not normally hit; in UI) |
| `searchRadius` | BFS radius, default 6 (in UI) |
| `maxHideBlocks` | max blocks drawn per swing, default 32, so one hit cannot paint a huge area (in UI) |
| `minPredictMs` / `maxPredictMs` | clamping range for the duration, default 50 / 3000 |
| `blockMap` | block ID → `tree:part`, four entries built in, normally untouched |

---

## 8. Risks (please read)

This mod **does not change how any block renders**: nothing is hidden, no textures are swapped, no
X-ray. It only makes the vanilla breaking overlay start at the moment the client calculated and
disappear when it finishes.

It still belongs to the "client substitutes its own result for server confirmation" family of
modifications. Interpretation of Aesthetic / client-information mods is entirely up to Hypixel —
**whether this counts as allowed is Hypixel's call, not this mod's**. Decide for yourself whether to
use it and where.

---

## 9. Known limitations

- The swing area is "the N nearest blocks with the same ID", so one or two blocks are occasionally
  guessed wrong.
- Only one block ID is matched per tree. If a tree has **different** blocks for trunk and branches,
  the branches are not processed together (but nothing else is hit either — that is exactly why
  white and red Helix never bleed into each other).
- The ping model is "visual duration = formula duration + one ping", which is theoretical; Hypixel
  also settles on its own tick boundary (50 ms granularity), so the real result may be off by half a
  tick. Use `latencyOffsetMs` to fine-tune.
- Only compiled and launched on 26.2 (mixins verified to inject). Real in-game behaviour on Hypixel
  is for you to test.

---

## 10. Building

```bash
# JDK 25 required
./gradlew build
# output: build/libs/pingless-foraging-1.18.0.jar
```

Minecraft 26.x is no longer obfuscated, so there is no `mappings` configuration — official Mojang
class names are used directly.

MoulConfig is pulled from the NEU maven (network required). Its version lives in
`gradle.properties` under `moulconfig_version`, and the Kotlin runtime version under `flk_version`
(provided at runtime by Fabric Language Kotlin). MoulConfig's own `fabric.mod.json` and
accesswidener are excluded at packaging time; the accesswidener rules are merged into this mod's
`pingless_foraging.accesswidener`.
