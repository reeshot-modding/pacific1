# Iron Colossi — Forge 1.20.1 mod (v0.2.0)

Giant mech vs. giant monster combat. Version 0.1 has one pilotable mech and one monster.
Both are original designs, more than 80 blocks tall, animated with GeckoLib.

## What's in it

Everything is drawn as Minecraft-style block tiles: plates, bricks, vents, glowing lamps, scaled hide.
Each model pixel is one 16x16 block tile.

**Four pilotable mechs** (all about 80 blocks tall, original designs). Each one is deployed with its own Core item.

| Mech | Style | Weapons (Z / X / C / V / B) |
|---|---|---|
| Bastion Warden | balanced, sandstone + orange | Hammer Fist, Plasma Lance, Arc Blade, Hornet Missiles, Quake Stomp |
| Ironroot Goliath | slow super-heavy, mossy stone + brass | Hammer Fist, Seismic Slam, Flak Barrage, Quake Stomp, Fortify (60% damage reduction for 10s) |
| Skylance | fast and light, white quartz + violet | Twin Blades, Lance Burst, Jet Dash, Hornet Missiles, Sky Leap |
| Emberclad | brawler, nether brick + magma | Hammer Fist, Flamethrower, Magma Mortar, Inferno Burst, Quake Stomp |

**Controls**

| Key | Action |
|---|---|
| R | Board the nearest empty mech (within 48 blocks) |
| Right-click | Board a mech |
| Sneak | Get out (you're set down on the ground with Slow Falling) |
| W / S | Walk. A/D strafe slowly, and the hull turns toward where you look |
| Z X C V B | The mech's five weapons. They hit whatever is under your crosshair, in either camera view |
| G | Switch between the chase camera and the cockpit view |
| Mouse wheel | Zoom the chase camera in and out |

- The chase camera turns on automatically when you board. It stays out of terrain, and your old camera comes back when you get out.
- Titans are solid: you can't walk into them, and you can stand on them.
- Repair a mech by right-clicking it with an iron block (+80 HP) or a netherite ingot (full repair).

**Gravemaw** (boss monster, about 85 blocks tall, 1024 HP, boss bar)
- Summon it with the **Abyssal Lure**, or use the spawn egg.
- Attacks: claw swipe, crushing bite, 360° tail sweep, acid barrage, shockwave roar, charge.

## How to build it

You need **JDK 17**. Get Eclipse Temurin 17 if you don't have it.

1. Unzip this folder somewhere.
2. Open a terminal in the folder and run:
   - Windows: `gradlew.bat build`
   - Mac/Linux: `./gradlew build`

   The first build downloads Minecraft, Forge and GeckoLib, so it takes several minutes.
3. The mod jar ends up in `build/libs/ironcolossi-0.2.0.jar`.
4. Put that jar **and GeckoLib for Forge 1.20.1 (4.4.9 or newer)** in your `.minecraft/mods` folder. GeckoLib is on CurseForge and Modrinth.

To test without installing anything, run `gradlew runClient`.

## Restyling and tweaking

- `tools/generate_assets.py` builds every model, animation and texture. Edit the cube lists, colour palettes or keyframes, then run `python3 tools/generate_assets.py` (needs `pip install numpy pillow`).
  It also writes front and side previews to `preview/`.
- Damage, speed and block-crushing settings are in `config/ironcolossi-common.toml` after the first launch.
- Block crushing also respects the `mobGriefing` gamerule.

## Known limits in v0.1

- I wrote this without being able to compile or run it here. If the build fails or anything looks off in-game (an animation turning the wrong way, for example), send me the error or describe it and I'll fix it.
- The Gravemaw despawns on Peaceful difficulty, like other hostile mobs.
