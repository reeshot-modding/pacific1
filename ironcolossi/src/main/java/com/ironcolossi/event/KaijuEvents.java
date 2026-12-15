package com.ironcolossi.event;

import net.minecraft.core.BlockPos;
import com.ironcolossi.entity.MechParts;

import com.ironcolossi.Config;
import com.ironcolossi.entity.AirliftEntity;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechSpec;
import com.ironcolossi.entity.ParasiteEntity;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.registry.ModEntities;
import com.ironcolossi.registry.ModItems;
import com.ironcolossi.world.Airlifts;
import com.ironcolossi.world.Destruction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Kaiju arrivals (breaches and the Abyssal Lure) become events. Each one can roll a double event (a second kaiju of
 * another kind surfaces too) and a random modifier. Players near it get a title card, and clearing it pays out.
 */
public final class KaijuEvents {
    public enum Modifier {
        STORM_FRONT("Storm Front", "Lightning lashes the battlefield"),
        BROOD_SWARM("Brood Swarm", "Parasites pour out alongside it"),
        BLOOD_FRENZY("Blood Frenzy", "It arrives already enraged"),
        TITAN_CLASS("Titan-Class", "Half again as tough as usual"),
        REINFORCEMENTS("Reinforcements", "Allied mechs are being airlifted in"),
        TREMORS("Tremors", "The ground heaves and buildings come down");

        public final String title, line;
        Modifier(String title, String line) { this.title = title; this.line = line; }
    }

    private record Active(ServerLevel level, List<UUID> kaiju, Modifier mod, Vec3 center, long started) {}

    private static final List<Active> ACTIVE = new ArrayList<>();
    private static final UUID TITAN_HP = UUID.fromString("6c1f3a8e-2b4d-4f0a-9c51-7d2e8b3a1f64");

    private KaijuEvents() {}

    /** A kaiju has just arrived near {@code focus}: roll the event. */
    public static void begin(ServerLevel level, KaijuEntity first, Player focus) {
        List<KaijuEntity> ks = new ArrayList<>(List.of(first));
        if (Config.KAIJU_STORMS.get() && level.dimensionType().hasSkyLight() && !level.isThundering())
            level.setWeatherParameters(0, 7200, true, level.random.nextFloat() < 0.6f);      // they come with the storm
        Modifier mod = null;
        if (Config.RANDOM_EVENTS.get()) {
            if (level.random.nextDouble() < Config.DOUBLE_EVENT_CHANCE.get()) {
                List<EntityType<? extends KaijuEntity>> types = new ArrayList<>(KaijuBreaches.types());
                types.remove(first.getType());
                KaijuEntity second = types.get(level.random.nextInt(types.size())).create(level);
                if (second != null) {
                    second.arriveNear(level, focus);
                    ks.add(second);
                }
            }
            if (level.random.nextDouble() < Config.EVENT_MODIFIER_CHANCE.get()) {
                List<Modifier> mods = new ArrayList<>(List.of(Modifier.values()));
                if (!Config.NPC_REINFORCEMENTS.get()) mods.remove(Modifier.REINFORCEMENTS);
                mod = mods.get(level.random.nextInt(mods.size()));
                apply(level, mod, ks, focus);
            }
        }
        String names = ks.stream().map(k -> k.getDisplayName().getString()).reduce((a, b) -> a + " & " + b).orElse("");
        Component title = Component.literal(ks.size() > 1 ? "DOUBLE EVENT" : "KAIJU EVENT").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        Component sub = Component.literal(names + (mod != null ? "  ·  " + mod.title : "")).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(focus) > 600 * 600) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            if (mod != null) p.sendSystemMessage(Component.literal(mod.title + ": " + mod.line).withStyle(ChatFormatting.GOLD));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 1f, ks.size() > 1 ? 0.5f : 0.7f);
        }
        ACTIVE.add(new Active(level, ks.stream().map(KaijuEntity::getUUID).toList(), mod, focus.position(), level.getGameTime()));
    }

    private static void apply(ServerLevel level, Modifier mod, List<KaijuEntity> ks, Player focus) {
        switch (mod) {
            case STORM_FRONT -> level.setWeatherParameters(0, 6000, true, true);
            case BROOD_SWARM -> {
                for (KaijuEntity k : ks) for (int i = 0; i < 6; i++) {
                    ParasiteEntity p = ModEntities.PARASITE.get().create(level);
                    if (p == null) continue;
                    double a = level.random.nextDouble() * Math.PI * 2, r = 18 + level.random.nextDouble() * 16;
                    double x = k.getX() + Math.cos(a) * r, z = k.getZ() + Math.sin(a) * r;
                    p.moveTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z), z, 0, 0);
                    p.setTarget(focus);
                    level.addFreshEntity(p);
                }
            }
            case BLOOD_FRENZY -> ks.forEach(KaijuEntity::forceEnrage);
            case TITAN_CLASS -> {
                for (KaijuEntity k : ks) {
                    var hp = k.getAttribute(Attributes.MAX_HEALTH);
                    if (hp != null && hp.getModifier(TITAN_HP) == null)
                        hp.addPermanentModifier(new AttributeModifier(TITAN_HP, "Titan-class", 0.5, AttributeModifier.Operation.MULTIPLY_BASE));
                    k.setHealth(k.getMaxHealth());
                    k.setCustomName(Component.literal("Titan-Class " + k.getType().getDescription().getString()));
                }
            }
            case REINFORCEMENTS -> reinforcements(level, focus, ks.size() > 1 ? 2 : 1);
            case TREMORS -> {}
        }
    }

    private static final String[] BUILD_NAMES = {"Rampart", "Breakwater", "Sentinel", "Iron Verdict", "Longshore", "Bulwark Nine",
            "Cinder Saint", "Stormhold", "Copper Widow", "Atlas Mk II", "Grey Tide", "Lantern", "Harrow", "Old Faithful", "Tin Lion"};

    /** A mech built from random parts, with an NPC pilot. */
    public static MechEntity randomBuild(ServerLevel level, BlockPos home) {
        MechEntity m = ModEntities.CUSTOM_MECH.get().create(level);
        if (m == null) return null;
        var r = level.random;
        int packed = MechParts.pack(r.nextInt(MechParts.count(MechParts.HEAD)), r.nextInt(MechParts.count(MechParts.TORSO)),
                r.nextInt(MechParts.count(MechParts.ARMS)), r.nextInt(MechParts.count(MechParts.LEGS)));
        int extra = MechParts.scheme(MechParts.withBack(0, r.nextInt(MechParts.count(MechParts.BACK))), 1 + r.nextInt(MechParts.SCHEMES.length - 1));
        m.setParts(packed, extra, BUILD_NAMES[r.nextInt(BUILD_NAMES.length)]);
        m.setLivery(r.nextInt(MechEntity.LIVERIES.length));
        m.setNpc(true, null, home);
        return m;
    }

    /** NPC pilots in random part builds, flown in by airlift to land near {@code focus}. */
    public static void reinforcements(ServerLevel level, Player focus, int count) {
        for (int i = 0; i < count; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            airliftDefender(level, focus.position().add(Math.cos(a) * (45 + i * 30), 0, Math.sin(a) * (45 + i * 30)), a);
        }
    }

    public static MechEntity airliftDefender(ServerLevel level, Vec3 target, double a) {
        {
            double ground = Airlifts.landingHeight(level, target);
            target = new Vec3(target.x, ground, target.z);
            MechEntity m = randomBuild(level, BlockPos.containing(target));
            if (m == null) return null;
            target = new Vec3(target.x, ground, target.z);
            Vec3 start = target.add(Math.cos(a + 1.2) * 320, 140, Math.sin(a + 1.2) * 320);
            m.moveTo(start.x, start.y - 75, start.z, 0, 0);
            level.addFreshEntity(m);
            AirliftEntity.launch(level, m, start, target, ground, ground + 120, false, null);
            return m;
        }
    }

    public static boolean activeNear(ServerLevel level, Vec3 pos, double r) {
        for (Active a : ACTIVE) if (a.level == level && a.center.distanceToSqr(pos) < r * r) return true;
        return false;
    }

    public static void tick(MinecraftServer server) {
        for (Iterator<Active> it = ACTIVE.iterator(); it.hasNext(); ) {
            Active a = it.next();
            List<KaijuEntity> alive = new ArrayList<>();
            for (UUID id : a.kaiju) if (a.level.getEntity(id) instanceof KaijuEntity k && k.isAlive() && !k.isDeadOrDying()) alive.add(k);
            long age = a.level.getGameTime() - a.started;
            if (!alive.isEmpty() && a.mod != null && age % 40 == 0) {
                KaijuEntity k = alive.get(a.level.random.nextInt(alive.size()));
                if (a.mod == Modifier.STORM_FRONT && a.level.random.nextInt(2) == 0) {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(a.level);
                    if (bolt != null) {
                        double x = k.getX() + a.level.random.nextGaussian() * 40, z = k.getZ() + a.level.random.nextGaussian() * 40;
                        bolt.moveTo(x, a.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z), z);
                        a.level.addFreshEntity(bolt);
                    }
                } else if (a.mod == Modifier.TREMORS && age % 80 == 0) {
                    double x = k.getX() + a.level.random.nextGaussian() * 50, z = k.getZ() + a.level.random.nextGaussian() * 50;
                    Vec3 at = new Vec3(x, a.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z), z);
                    Destruction.crater(a.level, at, 4 + a.level.random.nextInt(3), k, 0.5f, false, false);
                    ModNetwork.shake(a.level, at, 1.0f, 160);
                }
            }
            if (alive.isEmpty() && age > 100) {
                cleared(a);
                it.remove();
            } else if (age > 20 * 60 * 25) {
                it.remove();                                   // abandoned (unloaded / wandered off)
            }
        }
    }

    private static void cleared(Active a) {
        int n = a.kaiju.size();
        for (ServerPlayer p : a.level.players()) {
            if (p.position().distanceToSqr(a.center) > 500 * 500) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 30));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("EVENT CLEARED").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Bounty paid: " + (3 * n) + " Titan Alloy").withStyle(ChatFormatting.GRAY)));
            ItemStack bounty = new ItemStack(ModItems.TITAN_ALLOY.get(), 3 * n);
            if (!p.getInventory().add(bounty)) p.drop(bounty, false);
            p.giveExperiencePoints(150 * n);
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        }
    }
}
