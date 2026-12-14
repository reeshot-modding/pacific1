# Iron Colossi — Forge 1.20.1 mod (v0.8.0)

Giant mech vs. giant monster combat. Version 0.1 has one pilotable mech and one monster.
Both are original designs, more than 80 blocks tall, animated with GeckoLib.

## What's in it

All titans are original designs.

- **Mechs** (since v0.8) are detailed hard-surface machines with 840-1010 parts each: bevelled, angled armour plates over exposed machinery, round joints and hydraulic pistons, layered pauldrons, vents, thrusters, sensor fins and lights. Their skins have panel seams and rivets, per-panel paint variation, worn edges showing bare metal, grime streaks, scratches, hazard stripes, chrome hydraulics and glowing visors.
- **Kaiju** (since v0.5) are sculpted in a realistic style. Limbs, necks and tails are tapered, angled prisms, and bodies are rounded masses. Horns, claws, teeth and spines curve. Each kaiju has 300-800 parts.
- **Kaiju skins** are painted texel by texel from the model's real 3D surface. Scales, chitin plates, rock fractures, lava seams, membrane veins and countershading therefore flow continuously over the whole body instead of repeating as tiles. Soft shadows in the creases come from a voxelised copy of the model. Crystals, eyes, lures, egg sacs and lava seams glow in the dark.

### Mechs (about 80 blocks tall)
Each mech is deployed with its own Core item. These are the default loadouts; you can change them from the cockpit menu (I).

| Mech | Style | Default weapons (Z / X / C / V / B) |
|---|---|---|
| Bastion Warden | balanced, sand + orange | Hammer Fist, Plasma Lance, Arc Blade, Hornet Missiles, Quake Stomp |
| Ironroot Goliath | slow super-heavy, olive + brass, mossy mantle | Hammer Fist, Seismic Slam, Flak Barrage, Quake Stomp, Fortify |
| Skylance | fast and light, white + violet, thruster wings | Twin Blades, Lance Burst, Jet Dash, Hornet Missiles, Sky Leap |
| Emberclad | brawler, crimson + black, furnace core and smokestacks | Hammer Fist, Flamethrower, Magma Mortar, Inferno Burst, Quake Stomp |

### Kaiju (boss monsters with boss bars)
The **Abyssal Lure** summons a random one. Each also has a spawn egg.

| Kaiju | What it does |
|---|---|
| Gravemaw | Hunched crystal-backed brute: claws, bite, 360° tail sweep, acid barrage, roar, charge |
| Cragback | Quadruped with a crystal rock shell: tusk gore, club-tail swing, rearing slam, crystal eruptions under its target, shard volley, bulldozer charge |
| Skyreaver | Huge storm-winged flyer: circles high above, then dives, blasts a wing gale, breathes a lightning beam, rakes with its talons, shrieks |
| Tidewrath | Sea serpent rearing behind a glowing hood: lunging strike, water geysers under its prey, whirling tail coil, blinding hood pulse. Very fast in water |
| Magmaroth | Volcanic brute: haymakers, overhead smash, lava breath, expanding ring of fire, and back-volcano eruptions that rain magma bombs |
| Broodmother | Six-legged brood horror: pincers, webbing that slows mechs, pounces, and swarms of **Parasites** (small poisonous crawlers that hunt players on foot) |

**All kaiju:**
- When they die they **fall onto the ground** and stay lying there as a carcass (since v0.8 the fall is grounded, so bodies no longer sink into the terrain).
- Nothing can shove a titan: walking into a mech or a kaiju no longer moves it.
- Below 40% health they **enrage**: faster, attacking twice as often, glowing.
- They bleed glowing ichor when hit.
- Projectile hits near the head deal **+60% damage** and show "WEAK POINT HIT".

### Airlift Beacon (v0.7)

An airlifted mech now hangs limp from the cables (it no longer "walks" in the air).

Call your mech to you and it arrives slung on steel cables under a **Skyhaul airlift**: a formation of four heavy-lift crane helicopters.

**Crafting:** lightning rod on top, then iron, redstone, iron, then iron, compass, iron.

**Using it**
- **Use** calls the selected mech to the spot you're looking at, up to 160 blocks away. It never lands right on top of you.
- **Sneak + use** switches between the mechs you've piloted. The action bar shows how far away each one is.
- The beacon remembers every mech you've piloted, even if its chunk isn't loaded. Its chunk is loaded briefly to fetch it.
- After a successful call there's a 30-second cooldown.

**How the delivery works**
- **Mech within about 220 blocks:** the formation flies out to it, lines up over it, lowers four cables and lifts it.
- **Mech further away:** the formation appears over the horizon with the mech already hanging underneath.
- The formation climbs over any hills in between, then lowers the mech gently onto the highest ground at the landing zone. It reels in its cables and flies off.
- The landing zone is marked with red flare smoke and a ring.
- The rotors kick up dust and you can hear them thumping from about 220 blocks away. The sound is synthesized for the mod.

**Limits**
- You can't board a mech while it's hanging from the cables.
- A mech that someone is piloting can't be called.
- The mech must be in the same dimension as you.
- Airlifts can't fly where there's a ceiling, such as the Nether.

### Kaiju carcasses (v0.6)
A dead kaiju no longer vanishes. It collapses and leaves its **body lying where it fell**. The body never despawns; it stays until you clear it yourself, and **all the kaiju loot is inside it**.

- **The body is solid.** You can climb on it and it blocks your path. Mechs and other kaiju wade through it.
- **Hit it to carve it.** Every swing cuts material off and drops loot where you hit:
  - common drops: kaiju meat, hide, bones and crystals;
  - plus one extra item per kaiju: acid slime (Gravemaw), amethyst (Cragback), phantom membrane (Skyreaver), prismarine crystals (Tidewrath), magma cream (Magmaroth) or silk (Broodmother).
- **What you hit with matters.** The action bar shows how much of the body is left.

  | Tool | Cutting speed | Loot |
  |---|---|---|
  | Fist | normal | full |
  | Sword | ×1.3 | full |
  | Axe | ×1.7 | full |
  | **Carcass Cleaver** | ×3 | full |
  | Mech weapon | fast | 60% |
  | Explosion or arrow | — | about 35% |
  | Fire | fastest | none |

  Harvesting by hand wears down your tool.
- **The body changes as you work.** It goes from fresh, to torn open, to gutted with the ribs showing, to bleached bones. Wing membranes and fins tear into holes.
- **The final blow** breaks the remains apart and drops the big prizes: the **Kaiju Heart**, a bundle of crystals and bones, sometimes netherite scrap and sometimes an Abyssal Lure.
- **Fresh corpses:** they drip ichor and their glowing parts fade out. Magmaroth's body smoulders for a few minutes. After a while flies gather.
- **Broodmother:** her egg sac isn't quite dead. Carving her sometimes releases Parasites.
- **Creative mode:** sneak and hit to remove a carcass instantly.

**New items**

| Item | Use |
|---|---|
| Raw Kaiju Meat | Food. Can give you Hunger. |
| Seared Kaiju Steak | Cook raw meat in a furnace, smoker or campfire. Fills 10 hunger points (5 drumsticks). |
| Kaiju Bone | Crafts into 6 bone meal. |
| Carcass Cleaver | 3 iron ingots + 2 kaiju bones (shaped like an axe). Carves carcasses three times faster. |

Loot tables are in `data/ironcolossi/loot_tables/carcass/`:
- `<kaiju>.json` is rolled for each chunk carved;
- `<kaiju>_remains.json` is the final prize.

**Kaiju Breaches:** at nightfall there's a chance a random kaiju surfaces about 140 blocks from a random player, with a 10-second warning. The defaults are 20% per night, starting after day 3. You can change or disable this in `config/ironcolossi-common.toml`.

### Survival progression
Kaiju drop:
- 8-16 **Kaiju Crystals**
- 6-12 **Kaiju Hide**
- a **Kaiju Heart**
- sometimes netherite scrap or another lure

| Item | Recipe |
|---|---|
| Titan Alloy (x2) | iron blocks + diamonds + redstone blocks + netherite scrap, *or* iron blocks + kaiju hide + a kaiju crystal |
| Reactor Core | 4 titan alloy + 4 sea lanterns + heart of the sea, *or* kaiju heart + 2 titan alloy + kaiju crystal |
| Mech Cores | 6 titan alloy + reactor core + 2 themed items (blaze rod & smooth sandstone; anvil & mossy cobblestone; phantom membrane & quartz block; magma block & nether bricks) |
| Abyssal Lure | prismarine shards + bone blocks + eye of ender, *or* 2 kaiju crystals + ender pearl |
| Hangar Kit | 3 titan alloy + 5 iron blocks + map |
| Mech Repair Station | 4 titan alloy + anvil + 3 iron blocks. Heals any mech within 40 blocks. Every hangar has four |

Mechs smoke, spark and finally burn as their hull gets low.

### Piloting controls

| Key | Action |
|---|---|
| R (on foot) | Climb into the nearest empty mech (or right-click it) |
| R (in a mech) | **Lock on** to the kaiju nearest your crosshair; press again to release |
| Y | Switch the lock to the next kaiju |
| Double-tap A / D / S (or W) | **Dodge**: a thruster-assisted dash that way. 2 charges, each recharges in 3.5 s; you can't be hit during the dash. A "Dodge" key can also be bound in Controls |
| I | **Cockpit menu**: weapon loadout and paint scheme |
| Sneak | Get out to the ground |
| W A S D | Walk. Mechs speed up and slow down with momentum |
| Ctrl (sprint) | Boost, which drains the boost meter |
| Space (hold, release) | Charge and fire jump-jets. Landing from height causes a shockwave |
| Left Alt (hold) | Free look: look around without turning the hull (and without the lock-on pulling your view) |
| Z X C V B | Weapons |
| G | Chase camera / cockpit view |
| Mouse wheel | Zoom the chase camera |

**Targeting**
- **Lock-on (R):** the camera and the hull keep facing the kaiju, every weapon aims at its weak point (the head) and leads it as it moves, and missiles home in.
- **Without a lock:** any kaiju near your crosshair is picked up automatically (a thin bracket shows "[R] LOCK"), and your shots are guided to its head.

### Cockpit
You sit in your mech's head. In cockpit view (G) the helmet disappears and you see the cockpit around you: a wide window, a dashboard of screens and switches with two control sticks, angled side consoles, an overhead panel and your seat. The cockpit turns with the mech's body, so you can look around inside it. There is no separate interior dimension any more.

### HUD
- **Compass:** a compass tape showing the bearings of every kaiju.
- **Reticle:** spins while a weapon fires.
- **Targets:** kaiju markers with distances, the soft-target bracket, and lock-on brackets that close in. The weak point is marked, with an off-screen arrow when the target is out of view.
- **Target panel:** name, segmented health bar, enraged warning and distance.
- **Status:** hull (a white bar shows recent damage), boost, dodge charges, speed, altitude and paint scheme.
- **Weapon rack:** an icon for each weapon, cooldown timers, and a flash when a weapon is ready.
- **Radar:** a sweeping radar showing kaiju, other mechs, carcasses and airlifts.
- **Warnings and effects:** HULL CRITICAL, KAIJU PROXIMITY, BOOST DEPLETED, a red flash when you're hit and "EVADED" when you dodge.

### Destruction
Titan fights tear up the world:
- **Craters:** weapon impacts blast irregular craters. Plasma, missile, flak and magma impacts scorch the rim, and fire weapons set it alight. Each impact sends out a shockwave ring.
- **Slams and stomps** dent the ground.
- **Flying debris:** broken blocks fly off as tumbling debris that can hurt people on foot. Some of it settles as rubble.
- **Walking titans** knock walls and trees forward out of their way.
- **Collapses:** anything left without a connection to the ground comes down. Knock out a building's walls and it falls in.

Controlled by `crushBlocks` (and the mobGriefing gamerule), plus the `destruction` section of the config: debris, max debris, collapse and crater size.

### Projectiles
- **Glow:** mech shots are drawn as light, with glowing cores and halos, long streaks along their path and fading ribbon trails.
- **Missiles** are real missiles with fins and an engine flare.
- **Muzzle flashes** go off when a weapon fires.

### Hangars
Two-bay hangars (150 x 64 blocks, 104 tall) generate in plains, savanna, desert, taiga, snowy plains, meadow and badlands. Each has:
- two parked mechs
- gantries at four heights, with boarding bridges at cockpit height
- overhead cranes
- a control room with loot chests

The **Hangar Kit** item builds one in front of you.

## How to build it

You need **JDK 17**. Get Eclipse Temurin 17 if you don't have it.

1. Unzip this folder somewhere.
2. Open a terminal in the folder and run:
   - Windows: `gradlew.bat build`
   - Mac/Linux: `./gradlew build`

   The first build downloads Minecraft, Forge and GeckoLib, so it takes several minutes.
3. The mod jar ends up in `build/libs/ironcolossi-0.8.0.jar`.
4. Put that jar **and GeckoLib for Forge 1.20.1 (4.4.9 or newer)** in your `.minecraft/mods` folder. GeckoLib is on CurseForge and Modrinth.

To test without installing anything, run `gradlew runClient`.

## Restyling and tweaking

- `tools/generate_assets.py` builds every model, animation and texture (needs `pip install numpy pillow`; takes about 90 seconds).
  - Mechs are defined in `gen_models.py`.
  - Kaiju are sculpted in `gen_kaiju_real.py` with the toolkit in `gen_real.py`: `tube`, `blob`, `spike`, `mirror`, and per-material skin shaders.
  - Change a palette, a radius or a horn's curve, then run `python3 tools/generate_assets.py`.
  - It also writes front, three-quarter and side previews to `preview/`.
- Damage, speed and block-crushing settings are in `config/ironcolossi-common.toml` after the first launch.
- Block crushing also respects the `mobGriefing` gamerule.

## Known limits in v0.1

- I wrote this without being able to compile or run it here. If the build fails or anything looks off in-game (an animation turning the wrong way, for example), send me the error or describe it and I'll fix it.
- The Gravemaw despawns on Peaceful difficulty, like other hostile mobs.
