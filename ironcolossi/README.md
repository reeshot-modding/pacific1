# Iron Colossi — Forge 1.20.1 mod (v0.1.0)

Giant mech vs. giant monster combat. Version 0.1 has one pilotable mech and one monster.
Both are original designs, more than 80 blocks tall, animated with GeckoLib.

## What's in it

**Bastion Warden** (pilotable mech, about 81 blocks tall, 800 HP)
- Use a **Bastion Warden Core** on the ground. The mech deploys 16 blocks in front of you.
- **Right-click** the mech to climb into the cockpit. **Sneak** to get out. You're set down on the ground with Slow Falling.
- **W/S** walks, **A/D** strafes slowly, and the hull turns toward where you look.
- While you pilot, hits on you are absorbed by the mech's armour.
- It stomps through trees, leaves, glass and plants. It doesn't break dirt or stone.
- Repair it by right-clicking with an **iron block** (+80 HP) or a **netherite ingot** (full repair).
- Weapons (you can rebind them under Controls → "Iron Colossi"):

| Key | Weapon | What it does |
|---|---|---|
| Z | Hammer Fist | Wind-up haymaker. Heavy damage and knockback in front. |
| X | Plasma Lance | The arm cannon charges and fires a plasma bolt at your crosshair. Big explosion. |
| C | Arc Blade | Pops out the forearm blade for a wide horizontal slash. Highest melee damage. |
| V | Hornet Missiles | Shoulder pods open and fire 12 homing missiles at enemies near your crosshair. |
| B | Quake Stomp | Raises a leg and slams it down. Ground shockwave launches everything nearby. |

- The cockpit HUD shows hull integrity, weapon cooldowns, a targeting reticle, and a tracker that points to the nearest Gravemaw.

**Gravemaw** (boss monster, about 85 blocks tall, 1024 HP, boss bar)
- Summon it with the **Abyssal Lure**. It bursts out of the ground about 70 blocks ahead of you. The spawn egg works too.
- It hunts Bastion Wardens first and players second.
- Attacks:
  - **Claw swipe**
  - **Crushing bite**, which heals it
  - **360° tail sweep**
  - **Acid barrage**: five arcing globs that leave poison clouds
  - **Shockwave roar**: knockback plus Slowness, Weakness and Darkness
  - **Charge** across the battlefield
- Regular-sized attacks (swords, arrows) do 30% damage to titans. Titans hit each other at full strength.

**Effects**
- Glowing parts on both titans: reactor, visor, plasma coils, thrusters, eyes, crystal spines, veins.
- Footsteps throw up dust rings from the actual ground block and shake your camera, scaled by distance.
- Big impacts shake the camera for everyone nearby.
- Both titans have custom death animations: the mech collapses to its knees, the monster topples sideways.

## How to build it

You need **JDK 17**. Get Eclipse Temurin 17 if you don't have it.

1. Unzip this folder somewhere.
2. Open a terminal in the folder and run:
   - Windows: `gradlew.bat build`
   - Mac/Linux: `./gradlew build`

   The first build downloads Minecraft, Forge and GeckoLib, so it takes several minutes.
3. The mod jar ends up in `build/libs/ironcolossi-0.1.0.jar`.
4. Put that jar **and GeckoLib for Forge 1.20.1 (4.4.9 or newer)** in your `.minecraft/mods` folder. GeckoLib is on CurseForge and Modrinth.

To test without installing anything, run `gradlew runClient`.

## Restyling and tweaking

- `tools/generate_assets.py` builds every model, animation and texture. Edit the cube lists, colour palettes or keyframes, then run `python3 tools/generate_assets.py` (needs `pip install numpy pillow`).
  It also writes front and side previews to `preview/`.
- Damage, speed and block-crushing settings are in `config/ironcolossi-common.toml` after the first launch.
- Block crushing also respects the `mobGriefing` gamerule.

## Known limits in v0.1

- First-person view is the cockpit view. Your own helmet hides so you can see out. Third-person (F5) keeps the vanilla camera distance, which sits inside the mech.
- I wrote this without being able to compile or run it here. If the build fails or anything looks off in-game (an animation turning the wrong way, for example), send me the error or describe it and I'll fix it.
- The Gravemaw despawns on Peaceful difficulty, like other hostile mobs.
