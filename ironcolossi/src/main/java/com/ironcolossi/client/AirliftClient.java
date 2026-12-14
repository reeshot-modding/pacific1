package com.ironcolossi.client;

import com.ironcolossi.entity.AirliftEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Client-side airlift effects: the rotor sound that follows the formation, and dust blown off the ground. */
public final class AirliftClient {
    private AirliftClient() {}

    public static void tick(AirliftEntity e) {
        if (e.clientSound == null) {
            RotorSound s = new RotorSound(e);
            e.clientSound = s;
            Minecraft.getInstance().getSoundManager().play(s);
        }
        Level level = e.level();
        RandomSource r = level.getRandom();
        float yaw = e.getYRot() * Mth.DEG_TO_RAD;
        for (double[] hub : AirliftEntity.HUBS) {               // rotor downwash
            double fwd = -hub[1], right = -hub[0];
            double x = e.getX() - Mth.sin(yaw) * fwd - Mth.cos(yaw) * right;
            double z = e.getZ() + Mth.cos(yaw) * fwd - Mth.sin(yaw) * right;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            double h = e.getY() - ground;
            if (h > 70 || h < 0) continue;
            int n = h < 30 ? 4 : 1;
            for (int i = 0; i < n; i++) {
                double a = r.nextDouble() * Math.PI * 2, sp = 0.6 + r.nextDouble() * 0.6;
                level.addAlwaysVisibleParticle(ParticleTypes.CLOUD, x + Math.cos(a) * 3, ground + 0.3, z + Math.sin(a) * 3,
                        Math.cos(a) * sp, 0.02, Math.sin(a) * sp);
            }
        }
        Entity m = level.getEntity(e.mechEntityId());
        if (m instanceof MechEntity mech && e.phase() == AirliftEntity.Phase.DESCEND) {   // dust kicked up under the mech
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, mech.getBlockX(), mech.getBlockZ());
            if (mech.getY() - ground < 12) {
                for (int i = 0; i < 6; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, mech.getX() + Math.cos(a) * 8, ground + 0.5,
                            mech.getZ() + Math.sin(a) * 8, Math.cos(a) * 0.2, 0.03, Math.sin(a) * 0.2);
                }
            }
        }
    }

    /** Looping rotor thump that rides along with the formation and fades with distance. */
    static class RotorSound extends AbstractTickableSoundInstance {
        private final AirliftEntity airlift;

        RotorSound(AirliftEntity airlift) {
            super(ModSounds.AIRLIFT_ROTOR.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.airlift = airlift;
            this.looping = true;
            this.delay = 0;
            this.volume = 1f;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            follow();
        }

        private void follow() {
            this.x = airlift.getX();
            this.y = airlift.getY() - 6;
            this.z = airlift.getZ();
        }

        @Override
        public void tick() {
            if (airlift.isRemoved()) {
                stop();
                return;
            }
            follow();
        }

        @Override
        public boolean canStartSilent() { return true; }
    }
}
