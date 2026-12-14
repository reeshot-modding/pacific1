package com.ironcolossi.client;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Battle music: while a living kaiju is within range the battle track fades in (in place of the vanilla music); when
 * one of them enrages it crossfades to the harder track; when the fight is over it fades out. Uses the Music volume.
 */
public final class BattleMusic {
    private static final double RANGE = 320;
    private static Track battle, enraged;
    private static int quiet;

    private BattleMusic() {}

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) { stopAll(); return; }
        List<KaijuEntity> near = mc.level.getEntitiesOfClass(KaijuEntity.class, mc.player.getBoundingBox().inflate(RANGE),
                k -> k.isAlive() && !k.isDeadOrDying());
        boolean fight = !near.isEmpty();
        boolean rage = near.stream().anyMatch(KaijuEntity::isEnraged);
        if (fight) quiet = 0; else quiet++;
        boolean on = fight || quiet < 100;                 // linger a few seconds after the last kaiju falls
        battle = ensure(mc, battle, ModSounds.MUSIC_BATTLE.get(), on && !rage);
        enraged = ensure(mc, enraged, ModSounds.MUSIC_ENRAGED.get(), on && rage);
        if ((battle != null && battle.vol > 0.05f) || (enraged != null && enraged.vol > 0.05f)) mc.getMusicManager().stopPlaying();
    }

    private static Track ensure(Minecraft mc, Track t, SoundEvent ev, boolean want) {
        if (t != null && t.isStopped()) t = null;
        if (want && t == null) {
            t = new Track(ev);
            mc.getSoundManager().play(t);
        }
        if (t != null) t.target = want ? 1f : 0f;
        return t;
    }

    private static void stopAll() {
        if (battle != null) battle.target = 0;
        if (enraged != null) enraged.target = 0;
    }

    static final class Track extends AbstractTickableSoundInstance {
        float vol, target = 1f;

        Track(SoundEvent ev) {
            super(ev, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.001f;
        }

        @Override
        public void tick() {
            vol = Mth.approach(vol, target, target > vol ? 0.02f : 0.012f);   // ~2.5 s fade in, ~4 s fade out
            volume = Math.max(0.001f, vol);
            if (target == 0 && vol <= 0) stop();
        }

        @Override public boolean canStartSilent() { return true; }
    }
}
