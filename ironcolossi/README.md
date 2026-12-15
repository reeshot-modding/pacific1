# Iron Colossi — Forge 1.20.1 mod (v0.10.0)

Giant mech vs. giant monster combat. Version 0.1 has one pilotable mech and one monster.
Both are original designs, more than 80 blocks tall, animated with GeckoLib.

## What's in it

All titans are original designs.

- **Mechs** (since v0.8) are detailed hard-surface machines with 840-1010 parts each: bevelled, angled armour plates over exposed machinery, round joints and hydraulic pistons, layered pauldrons, vents, thrusters, sensor fins and lights. Their skins have panel seams and rivets, per-panel paint variation, worn edges showing bare metal, grime streaks, scratches, hazard stripes, chrome hydraulics and glowing visors.
- **Hands and feet** (v0.9) were rebuilt: a flat palm with an armoured back and a knuckle bar, four tapered two-segment fingers with armour caps, and a jointed thumb; feet have a thin tread, an ankle guard, armoured toe caps and a heel spur.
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

### Damage stages (v0.9)
Mechs fall apart as they take damage. At 70%, 45% and 20% hull, armour plates blow off (pauldron shells, thigh and shin plates, arm sleeves, chest plates) with a burst of sparks, smoke and tumbling scrap. This exposes the frames, cables and conduits underneath. The paint also picks up soot and scorch marks, gouges down to bare metal, chipped paint, and finally torn holes with glowing edges. At critical hull the mech limps with a dragging leg. Repairing it with iron blocks or netherite brings the plates back.

### Piloting controls

| Key | Action |
|---|---|
| **Left click** | **Melee combo**: jab, cross, rising uppercut. Click again during a swing to chain the next blow. The uppercut staggers the kaiju |
| **Right click (hold)** | **Guard**: hits from the front do 30% damage. Raise it just before a blow lands to **parry**: no damage, the kaiju reels, and your next hit is a counter |
| **Middle click** | **Grab** the kaiju in front of you and lift it. While holding it: **left click slams** it into the ground, **middle click throws** it. It breaks free after a few seconds |
| R (on foot) | Climb into the nearest empty mech (or right-click it) |
| R (in a mech) | **Lock on** to the kaiju nearest your crosshair; press again to release |
| Y | Switch the lock to the next kaiju |
| Double-tap A / D / S (or W) | **Dodge**: a thruster-assisted dash that way. 2 charges, each recharges in 3.5 s; you can't be hit during the dash. A "Dodge" key can also be bound in Controls |
| I | **Cockpit menu**: weapon loadout and paint scheme |
| Sneak | Get out to the ground |
| W A S D | Walk. Mechs speed up and slow down with momentum |
| Ctrl (sprint) | Boost. It eases in and out, and if you run the tank dry it stays off until it has refilled to a third |
| Space (hold, release) | Charge and fire jump-jets. Landing from height causes a shockwave |
| Left Alt (hold) | Free look: look around without turning the hull (and without the lock-on pulling your view) |
| Z X C V B | Weapons |
| G | Chase camera / cockpit view |
| Mouse wheel | Zoom the chase camera |

**Targeting**
- **Lock-on (R):** the camera and the hull keep facing the kaiju, every weapon aims at its weak point (the head) and leads it as it moves, and missiles home in.
- **Without a lock:** any kaiju near your crosshair is picked up automatically (a thin bracket shows "[R] LOCK"), and your shots are guided to its head.

### Kaiju fights (v0.9)
- **Incoming-attack prompts:** when a kaiju winds up an attack on your mech, a ring appears under the reticle and closes in on the moment of impact. It suggests an answer: double-tap a direction to dodge, or hold right click to guard. Dodge just as it lands (the ring turns cyan: **NOW**) for a **perfect dodge**: the charge is refunded and your next blow is a counter. The prompts can be turned off with `quickTimeEvents` in the config.
- **Counters:** after a perfect dodge, a parry or breaking free, your next hit does 60% more damage and staggers.
- **Grapples:** Gravemaw's bite, Tidewrath's coil and Broodmother's pincers can pin your mech. **Mash left click** to break free before it crushes your hull. Breaking free knocks the kaiju back. Turn this off with `kaijuGrapples`.
- **Reactions:** kaiju flinch from light hits, stagger from heavy ones, and get knocked down when thrown or slammed: they fall on their side and climb back up. A held kaiju thrashes in your grip.
- **Feel:** heavy hits rock the cockpit, landed blows punch the view in, and big hits make the mech flinch.

### Sound design (v0.9)
Every sound is synthesised by `tools/gen_sounds.py` (no samples): mech footsteps, servos, swings, impacts, the guard clang and the parry ring, tearing armour, thruster ignition and a boost roar that swells and fades, dodges, grabs and throws, power-up, alarms, plasma, missiles, explosions, flamethrower, beam, blades and flak. Kaiju get roars, growls, snarls, pain shrieks, footsteps, a death roar and the crash of a body hitting the ground. Each kaiju species pitches the shared voice differently. Cockpit cues mark incoming attacks, perfect timing, lock-on and struggling.

### Mech Assembly Station (v0.10)
Build your own mech from parts. Craft the **Mech Assembly Station** (titan alloy, crafting table, iron blocks, redstone block) and right-click it:
- Choose a **head, torso, arms and legs**. Each part comes from one of the four preset mechs, or is one of six new parts: **Sentinel** and **Hunter** heads, **Vanguard** arms (shield-plated forearms) and **Breaker** arms (three-pronged hydraulic claws), **Strider** legs (digitigrade) and **Bulwark** legs (crawler tracks under the feet).
- A live 3D preview turns as you change parts (drag to rotate). The four presets load a complete mech that you can then change.
- Parts set the stats: the torso gives the base hull, the legs give speed, the arms give melee damage, guard strength and grip, the head gives sensor range.
- Give the mech a name and press **Assemble**. It costs titan alloy, iron and a reactor core (free in creative), and you get a **Custom Mech Core**. Use it on the ground to deploy the mech.

### NPC pilots (v0.10)
- A **Pilot Contract** (paper, gold ingot, titan alloy, iron helmet) used on one of your empty mechs puts an NPC pilot in it. It guards the spot where it was hired (it no longer follows you), fights any kaiju it sees with combos, weapons and grabs, and dodges, guards and counters some attacks (`npcSkill` in the config sets how well). Sneak-click the mech with an empty hand to send the pilot home. Climbing in yourself pauses the NPC.
- One bay of every hangar has a pilot on standby who defends the area (`hangarNpcPilots`).

### Kaiju events (v0.10)
Every kaiju arrival (breaches and the Abyssal Lure) is an event, announced on screen:
- **Double events:** a 20% chance (`doubleEventChance`) that a second kaiju of another kind surfaces too.
- **Random modifiers** (`eventModifierChance`): **Storm Front** (thunderstorm and lightning around the fight), **Brood Swarm** (parasites), **Blood Frenzy** (arrives enraged), **Titan-Class** (+50% health), **Reinforcements** (NPC-piloted mechs are airlifted in to help) and **Tremors** (the ground caves in around the fight).
- **Event cleared:** kill every kaiju in it for a bounty of titan alloy and experience.

### Kaiju grabs and clinches (v0.10)
- Every kaiju can **seize** a mech: it rears back and lunges. The prompt says **MMB, COUNTER GRAB**. Press middle click in time and you catch it in a **clinch**. Miss it, and the kaiju **tears one of your arms off**: no fist on that side, a weaker guard, and with both arms gone no melee, guard or grab. Repairs rebuild lost arms once the hull is back above 60%. Dodging also avoids it.
- **Clinch:** mash left click to hammer the kaiju with punches (every sixth hits harder). After a few hits, right click slams it into the ground and middle click throws it.
- Free grabs now only work on a kaiju that's **reeling** (staggered by an uppercut, a parry or a counter). "MMB GRAB" shows when one is in reach.
- **QTE difficulty** (`qteDifficulty`: EASY, NORMAL, HARD, EXTREME) sets the dodge, parry and counter timing windows and how much you have to mash to break free. On EXTREME the prompt no longer suggests the answer.

### Film look and atmosphere (v0.15)
- **Colour grade:** a full-screen film look fades in while you pilot, when a kaiju is near and fully during cutscenes and the cinematic camera: filmic contrast, teal shadows and warm highlights, soft bloom on glowing things, vignette and fine grain. Big hits, roars and quakes kick a chromatic-aberration jolt. As your hull fails the picture drains of colour, and below a quarter (or when a kaiju has you in its grip) the edges pulse red.
- **Kaiju weather:** when a kaiju is near, the air darkens and the fog closes in; kaiju events roll in with a storm (`kaijuStorms`).
- **Cinematic sound:** cutscenes have trailer-style hits on their title cards, whooshes on every cut and a riser before a kaiju's name comes up.
- **Boot-up:** climbing into a mech plays a systems check: relays clunk and the reactor spins up while the cockpit screens type out reactor, neural handshake, servos, weapons and hull status, then "PILOT, YOU HAVE CONTROL".
- Turn the look off with `cinematicLook` in the config (it also switches itself off if your graphics setup can't load it).

### Cutscenes (v0.14)
Short cinematic sequences play at big moments: letterbox bars slide in, the HUD hides, the camera cuts between a few eased shots that track the action live, and a title card fades in. Your controls are held while one plays (the game keeps running); press **Jump** to skip. Turn them off with `cutscenes` in the config.
- **Kaiju arrival:** a low shot in the dust looking up as it emerges, a close-up on its head as it roars, then a crane shot pulling up and away with its name and category ("VOLTSPINE · CATEGORY IV"). The kaiju holds back for a moment afterwards so the scene never costs you a hit.
- **Finisher:** a low side profile as the mech seizes the kaiju, a tight cut behind the kaiju's shoulder for the hit (with a lens punch), then a wide, high shot as it falls.
- **Kaiju down:** a slow orbit around the kaiju as it collapses.
- **Mech drop:** when you call in your mech, a ground-level shot of the airlift lowering it in, then a low hero angle at its feet with its name.
- **City alert:** an aerial flyover of the city while the sirens wail, with the city's name.
### Cinematic camera (v0.14)
Press **H** to cycle a free cinematic camera around you or your mech while you play: slow orbit, low tracking shot, high flyby, off. The HUD hides and letterbox bars come on, for screenshots and videos.

### Voltspine, the seventh kaiju (v0.13)
A fast storm lizard: long, low and sprawling, with a hammer-crested head, a double row of conductor spines that crackle with stored lightning and a whip tail ending in a forked prong. Attacks:
- **Bite** and a **tail whip** that sparks.
- **Arc:** it rears its head and pours a beam of lightning along a line for a second, with a bolt striking where it ends. Get out of the line.
- **Discharge:** it hunkers down and releases everything: lightning strikes all around and every mech caught in the blast has its **weapons knocked offline** for a few seconds ("SYSTEMS OVERLOADED"). Dodge back out of it.
It also has the charge, quake, frenzy and seize every kaiju has, its own electric voice, a carcass to harvest and a spawn egg, and it turns up in breaches, events and city attacks.
### Finishers (v0.13)
When a kaiju is below 15% health and reeling (or held), "MMB FINISH IT" appears. Press middle click and the mech seizes its head, wrenches it back and drives a fist through its chest. Both are locked in the animation until the kaiju falls. NPC pilots use finishers too.
### Paint for every mech (v0.13)
The four original mechs now have paint masks too, so any mech can be repainted from the cockpit menu with the paint schemes (the old flat tints remain as the "Factory" look).
### Living glow (v0.13)
Kaiju crystals, veins and eyes now breathe: a slow pulse, faster and hotter when the kaiju is enraged, fading as it dies.

### Parts, back modules and paint (v0.12)
- **Eight new parts:** **Oracle** head (three-lens sensor dome, +60% lock-on range), **Warlord** head (horned command helm, armoured), **Citadel** torso (fortress chest with searchlights, the most hull), **Vector** torso (light interceptor frame), **Lancer** arms (forearm pile drivers, +40% melee), **Gunner** arms (six-barrel rotary cannons with ammo drums), **Sabre** legs (fast, with knee blades and ankle thrusters) and **Colossus** legs (massive pillars with shock dampers).
- **Back modules**, a fifth slot: **Thruster Pack** (+10% speed, dodges recharge faster), **Missile Rack** (+25% ranged damage), **Radar Mast** (spinning dish, +40% lock-on range), **Aegis Plate** (a tower shield on the back, +150 hull) and **Overcharge Reactor** (weapons cool down 20% faster).
- **Paint:** the station has a Paint tab. Pick a colour from 16 for the primary, secondary and accent layers, or one of 8 schemes. The paint keeps every panel line, scuff and streak (it is applied through paint masks, not a tint). Repaint in the field from the cockpit menu.
- Head sensors now really set the lock-on range.
### New weapons (v0.12)
**Railgun** (charged hitscan slug that pierces everything in line), **Rotary Cannon** (Gunner arms), **Pile Driver** (Lancer arms: a huge hit that staggers), **EMP Pulse** (stuns every kaiju close by and interrupts their attacks) and **Cluster Salvo** (a spread of micro-missiles). All can be fitted to any weapon key from the cockpit menu.
### New kaiju attacks (v0.12)
Every kaiju can now also:
- **Charge:** it lowers its head and paws the ground, then thunders across the battlefield in a straight line, smashing through everything. Sidestep it.
- **Quake:** it rears up and pounds the ground; a shockwave ring rolls outward. Dodge as the ring reaches you (or be in the air).
- **Frenzy** (enraged only): a claw, claw, bite flurry at close range with a warning before each hit. Guard it.
### Sound design (v0.12)
- Every kaiju has its own voice: Gravemaw's deep roar, Cragback's grinding rock bellow, Skyreaver's raptor screech, Tidewrath's bubbling whale moan, Magmaroth's sub-bass bellow over steam and embers, Broodmother's mandible chittering and rasp.
- New sounds for all new weapons, the charge's rolling footfalls, the quake's ground boom, hydraulics hissing in the mechs' legs as they walk, and buildings collapsing with rumble, rubble and breaking glass.

### Cities (v0.11)
Large cities now generate on flat land in plains, savanna, meadow, snowy plains, desert and forest biomes (`/locate structure ironcolossi:city`).
- 272 x 272 blocks: a 3 x 3 grid of city blocks with **40-block-wide avenues** so mechs and kaiju fit, a ring road, zebra crossings, lane markings, traffic lights, streetlights, street trees, benches, hydrants and parked cars.
- Six building styles: glass skyscrapers (setbacks, helipads, antenna masts), office blocks, brick apartments (rooftop water towers, chimneys), brutalist concrete, gilded art-deco towers with stepped crowns and spires, and low shopping streets with awnings and storefronts. Floors every 4 blocks with lit ceilings, desks, bedrooms and a ladder shaft; the tallest towers are around the central plaza.
- A central plaza with a park, a fountain and a copper statue of a guardian mech, plus a sign with the city's name. Villagers and iron golems live there.
### City attacks (v0.11)
- While you are in a city, a kaiju can attack it (`cityAttacks`, `cityAttackChance`, `cityAttackCooldownMinutes`). The air-raid sirens sound and a "KAIJU ALERT" goes up; ten seconds later the kaiju comes in from outside the city.
- **Defence pilots** (`cityDefenders`, default 2) are flown in by airlift to the avenue intersections in mechs built from **random parts**, with random names and liveries, and they fight it. The attack counts as a kaiju event (double events, modifiers, bounty).
- The Reinforcements modifier now also sends random part builds.
- Ops can start one with `/ironcolossi cityattack` while standing in a city.
### Grab cinematics (v0.11)
- **Seize gets through:** the kaiju clamps onto one arm, wrenches it one way and then the other while the mech struggles and pounds at it with the free fist, then rips the arm off at the shoulder and rears up with it. You are locked in its grip until the arm goes ("SEIZED").
- **Counter grab:** the mech catches the lunge by the throat, knees it in the gut and settles into the clinch. In the clinch the left hand keeps hold and the right fist does the hammering; the kaiju reels from each blow.
### Smoother piloting and smarter NPCs (v0.11)
- Turning now has momentum (it eases in and out instead of snapping at a fixed rate) and is interpolated between ticks. Slowdowns from guarding, weapons and holding blend in gradually.
- NPC pilots hold the striking distance (where the fists actually land) instead of walking into the kaiju, only swing when facing it, back off when too close, and turn before walking. They no longer follow the player: they guard the spot where they were hired or landed and return to it after a fight.
### Assembly Station overhaul (v0.11)
- New screen: a holo bay with a scanline sweep on each change, scroll to zoom, a weight class readout, part icons, a description of each part, stat bars that flash green or red to show what the last change gained or lost, and cost tooltips showing what you have.
- New block model: a sculpted console with a sloped control desk, a monitor tower and an emitter, with crisp new pixel-art textures (`tools/gen_station.py`).

### Battle music (v0.10)
Two synthesised orchestral-percussion tracks (`tools/gen_music.py`): a battle theme fades in when a kaiju is nearby and crossfades into a harder enraged track when one enrages. Uses the Music volume slider.

### Item sprites (v0.10)
Every item icon was redrawn at 32x32 with shading, rim light, glows and clean outlines (`tools/gen_icons.py`).

### Cockpit
You sit in your mech's head. In cockpit view (G) the helmet disappears and you see the cockpit around you: a wide window, a dashboard of screens and switches with two control sticks, angled side consoles, an overhead panel and your seat. The cockpit turns with the mech's body, so you can look around inside it. There is no separate interior dimension any more.

### HUD
Compact, and only shows what matters (v0.9):
- **Top:** a thin compass strip with kaiju bearings.
- **Centre:** a light reticle (with guard bars while you block), lock-on brackets with the target's name, health and distance, and the weak point. Prompts appear here only when needed: an incoming attack, BREAK FREE when you're pinned, the grip timer while you hold a kaiju, and feedback such as PERFECT DODGE, PARRY or COUNTER.
- **Bottom left:** hull, boost (RECHARGE when the tank has run dry), jump-jet charge, dodge charges and the damage stage, in a small block.
- **Bottom centre:** a slim strip of weapon icons with cooldowns. "MMB GRAB" appears when a kaiju is within reach.
- **Bottom right:** a clean round radar (heading-up, with a view cone) with soft blips.
- **Effects:** soft screen-edge flashes: red when you're hit or pinned, cyan on a perfect dodge, amber on a parry.
- The controls are shown for the first few seconds after you climb in. While piloting, the vanilla hotbar, hearts and crosshair are hidden.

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
