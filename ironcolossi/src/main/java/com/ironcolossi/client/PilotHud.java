package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.AirliftEntity;
import com.ironcolossi.entity.KaijuCarcassEntity;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Vector3f;

import java.util.List;

/**
 * The pilot's HUD, kept small and out of the way: a thin compass strip, a light reticle with lock brackets, a compact
 * status block (hull, boost, dodges), a slim weapon strip, a clean round radar, and prompts that only appear when they
 * matter (incoming attack, pinned, holding a kaiju, something to grab).
 */
public class PilotHud implements IGuiOverlay {
    private static ResourceLocation tex(String n) { return new ResourceLocation(IronColossi.MODID, "textures/gui/" + n + ".png"); }
    private static final ResourceLocation RADAR = tex("hud_radar"), BLIP = tex("hud_blip"), RING = tex("hud_ring"),
            VIGNETTE = tex("hud_vignette"), RETICLE = tex("hud_reticle"), ICONS = tex("hud_weapons");
    private static final int CYAN = 0xFF5DFFCF, CYAN_DIM = 0x995DFFCF, CYAN_FAINT = 0x335DFFCF, AMBER = 0xFFFFB347,
            RED = 0xFFFF4A3A, WHITE = 0xFFEFFFFB, GREY = 0xFF86A39E, SHADE = 0x66000000;

    private float hpTrail = -1, lastHp = -1;
    private long lastHitTime = -100;
    private final int[] lastCooldown = new int[MechEntity.SLOTS];
    private final long[] readyFlash = new long[MechEntity.SLOTS];
    private int boardedId = -1;
    private long boardedTime = -1000;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui) return;
        Font font = mc.font;
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        if (!(p.getVehicle() instanceof MechEntity mech)) {
            boardedId = -1;
            boardHint(g, font, p, w, h);
            return;
        }
        long time = mc.level.getGameTime();
        if (boardedId != mech.getId()) { boardedId = mech.getId(); boardedTime = time; }
        float hp = Mth.clamp(mech.getHealth() / mech.getMaxHealth(), 0, 1);
        if (lastHp >= 0 && hp < lastHp - 0.002f) lastHitTime = time;
        lastHp = hp;
        hpTrail = hpTrail < 0 ? hp : Math.max(hp, hpTrail - 0.004f);
        List<KaijuEntity> kaiju = mc.level.getEntitiesOfClass(KaijuEntity.class, mech.getBoundingBox().inflate(mech.lockRange()),
                k -> k.isAlive() && !k.isDeadOrDying());
        KaijuEntity lock = TargetLock.target(mc), soft = TargetLock.soft(mc);

        screenFx(g, mech, hp, w, h, time, pt);
        compass(g, font, mc, mech, kaiju, lock, w, time);
        markers(g, font, mc, mech, kaiju, lock, soft, w, h, time);
        reticle(g, mc, mech, lock, soft, w, h, time);
        status(g, font, mc, mech, hp, h, time);
        weapons(g, font, mech, w, h, time);
        radar(g, mc, p, mech, kaiju, lock, w, h, time);
        context(g, font, mech, w, h, time);
        prompt(g, font, mech, w, h, time, pt);
        bannerText(g, font, w, h, pt);
        warnings(g, font, mech, hp, w, time);
        if (time - boardedTime < 200) controlsCard(g, font, w, h, time - boardedTime);
    }

    // ------------------------------------------------------------------ helpers
    private static void text(GuiGraphics g, Font f, String s, int x, int y, int col) { g.drawString(f, s, x, y, col, false); }

    private static void scaled(GuiGraphics g, Font f, String s, float x, float y, float scale, int col) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(f, s, 0, 0, col, false);
        g.pose().popPose();
    }

    private static void small(GuiGraphics g, Font f, String s, float x, float y, int col) { scaled(g, f, s, x, y, 0.75f, col); }
    private static void tiny(GuiGraphics g, Font f, String s, float x, float y, int col) { scaled(g, f, s, x, y, 0.6f, col); }
    private static void centered(GuiGraphics g, Font f, String s, float cx, float y, float scale, int col) {
        scaled(g, f, s, cx - f.width(s) * scale / 2f, y, scale, col);
    }

    private static int alpha(int rgb, float a) { return (int) (Mth.clamp(a, 0, 1) * 255) << 24 | (rgb & 0xFFFFFF); }

    private static void tint(GuiGraphics g, int argb) {
        g.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
    }

    private static void blitTinted(GuiGraphics g, ResourceLocation t, float cx, float cy, float size, int texSize, int argb) {
        tint(g, argb);
        g.pose().pushPose();
        g.pose().translate(cx - size / 2f, cy - size / 2f, 0);
        g.pose().scale(size / texSize, size / texSize, 1f);
        g.blit(t, 0, 0, 0, 0, texSize, texSize, texSize, texSize);
        g.pose().popPose();
        g.setColor(1, 1, 1, 1);
    }

    /** World point -> screen {x, y, depth}; depth <= 0 means behind the camera. */
    private static double[] project(Minecraft mc, Vec3 p, int w, int h) {
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 v = p.subtract(cam.getPosition());
        Vector3f f = cam.getLookVector(), up = cam.getUpVector(), left = cam.getLeftVector();
        double depth = v.x * f.x() + v.y * f.y() + v.z * f.z();
        double focal = (h / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        double sx = w / 2.0 - (v.x * left.x() + v.y * left.y() + v.z * left.z()) / Math.max(depth, 0.01) * focal;
        double sy = h / 2.0 - (v.x * up.x() + v.y * up.y() + v.z * up.z()) / Math.max(depth, 0.01) * focal;
        return new double[]{sx, sy, depth};
    }

    private static void corners(GuiGraphics g, int x, int y, int s, int l, int col) {
        g.fill(x - s, y - s, x - s + l, y - s + 1, col); g.fill(x - s, y - s, x - s + 1, y - s + l, col);
        g.fill(x + s - l, y - s, x + s, y - s + 1, col); g.fill(x + s - 1, y - s, x + s, y - s + l, col);
        g.fill(x - s, y + s - 1, x - s + l, y + s, col); g.fill(x - s, y + s - l, x - s + 1, y + s, col);
        g.fill(x + s - l, y + s - 1, x + s, y + s, col); g.fill(x + s - 1, y + s - l, x + s, y + s, col);
    }

    private static String key(net.minecraft.client.KeyMapping k) { return k.getTranslatedKeyMessage().getString().toUpperCase(); }

    // ------------------------------------------------------------------ on foot
    private void boardHint(GuiGraphics g, Font font, LocalPlayer p, int w, int h) {
        if (p.getVehicle() != null) return;
        MechEntity near = MechEntity.nearestEmpty(p, 48);
        if (near == null) return;
        String t = Component.translatable("hud.ironcolossi.board", ModKeys.BOARD.getTranslatedKeyMessage(),
                Component.literal(near.getSpec().displayName())).getString();
        float tw = font.width(t) * 0.75f;
        g.fill((int) (w / 2f - tw / 2 - 4), h - 70, (int) (w / 2f + tw / 2 + 4), h - 60, SHADE);
        small(g, font, t, w / 2f - tw / 2, h - 68, CYAN);
    }

    // ------------------------------------------------------------------ screen-edge effects (soft vignette, no bands)
    private void screenFx(GuiGraphics g, MechEntity mech, float hp, int w, int h, long time, float pt) {
        float a = 0;
        int col = 0xFF2010;
        float hit = (time - lastHitTime + pt) / 10f;
        if (hit >= 0 && hit < 1) a = Math.max(a, (1 - hit) * 0.55f * Math.min(1.4f, 0.6f + FightFx.hitStrength()));
        if (mech.getPinned() > 0) a = Math.max(a, 0.35f + 0.15f * Mth.sin((time + pt) * 0.5f));
        else if (hp < 0.2f) a = Math.max(a, 0.18f + 0.1f * Mth.sin((time + pt) * 0.25f));
        float pd = FightFx.sincePerfect(pt), pa = FightFx.sinceParry(pt);
        if (pd >= 0 && pd < 16) { a = (1 - pd / 16f) * 0.6f; col = 0x5DFFEF; }
        else if (pa >= 0 && pa < 16) { a = (1 - pa / 16f) * 0.6f; col = 0xFFC060; }
        if (a <= 0.01f) return;
        tint(g, alpha(col, a));
        g.blit(VIGNETTE, 0, 0, w, h, 0, 0, 256, 256, 256, 256);
        g.setColor(1, 1, 1, 1);
    }

    // ------------------------------------------------------------------ compass strip (top)
    private void compass(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, List<KaijuEntity> kaiju, KaijuEntity lock, int w, long time) {
        float heading = Mth.wrapDegrees(mc.gameRenderer.getMainCamera().getYRot() + 180f);
        if (heading < 0) heading += 360;
        int cx = w / 2, y = 5, half = 75;
        float ppd = 1.25f;                                     // pixels per degree
        g.enableScissor(cx - half, y - 4, cx + half, y + 14);
        for (int deg = 0; deg < 360; deg += 15) {
            float dx = Mth.wrapDegrees(deg - heading) * ppd;
            if (Math.abs(dx) > half) continue;
            int x = (int) (cx + dx);
            boolean major = deg % 90 == 0;
            float fade = 1f - Math.abs(dx) / half;
            g.fill(x, y, x + 1, y + (major ? 4 : 2), alpha(0x5DFFCF, 0.25f + 0.6f * fade));
            if (deg % 45 == 0) {
                String s = new String[]{"N", "NE", "E", "SE", "S", "SW", "W", "NW"}[deg / 45];
                tiny(g, font, s, x - font.width(s) * 0.3f, y + 5, alpha(deg == 0 ? 0xFFB347 : 0xEFFFFB, 0.35f + 0.65f * fade));
            }
        }
        for (KaijuEntity k : kaiju) {                           // threat bearings
            float b = (float) (Mth.atan2(k.getZ() - mech.getZ(), k.getX() - mech.getX()) * Mth.RAD_TO_DEG) - 90f + 180f;
            float dx = Mth.wrapDegrees(b - heading) * ppd;
            if (Math.abs(dx) > half) continue;
            int x = (int) (cx + dx);
            int c = k == lock ? AMBER : RED;
            g.fill(x - 1, y - 3, x + 2, y - 1, c);
        }
        g.disableScissor();
        g.fill(cx, y - 1, cx + 1, y + 5, AMBER);
        String hd = String.format("%03d", Math.round(heading) % 360);
        tiny(g, font, hd, cx - font.width(hd) * 0.3f, y + 12, alpha(0xFFB347, 0.8f));
    }

    // ------------------------------------------------------------------ markers and lock-on
    private void markers(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, List<KaijuEntity> kaiju, KaijuEntity lock,
                         KaijuEntity soft, int w, int h, long time) {
        double focal = (h / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        for (KaijuEntity k : kaiju) {
            if (k == lock) continue;
            double[] s = project(mc, k.getBoundingBox().getCenter(), w, h);
            if (s[2] <= 1 || s[0] < 0 || s[0] > w || s[1] < 0 || s[1] > h) continue;
            int x = (int) s[0], y = (int) s[1];
            if (k == soft) {
                int sz = (int) Mth.clamp(k.getBbHeight() / s[2] * focal * 0.4, 10, 70);
                corners(g, x, y, sz, Math.max(4, sz / 5), CYAN_DIM);
                tiny(g, font, "[" + key(ModKeys.BOARD) + "] LOCK", x - sz, y + sz + 2, CYAN_DIM);
            } else {
                g.fill(x - 1, y - 1, x + 2, y + 2, 0xAAFF4A3A);
            }
        }
        if (lock == null) return;
        double[] s = project(mc, lock.getBoundingBox().getCenter(), w, h);
        int dist = (int) mech.distanceTo(lock);
        if (s[2] > 1 && s[0] > 0 && s[0] < w && s[1] > 0 && s[1] < h) {
            int x = (int) s[0], y = (int) s[1];
            float a = TargetLock.lockAnim();
            int base = (int) Mth.clamp(lock.getBbHeight() / s[2] * focal * 0.45, 14, 110);
            int sz = (int) (base * (1 + (1 - a) * 1.2));
            int col = a < 1 ? WHITE : lock.isEnraged() && (time / 6) % 2 == 0 ? RED : AMBER;
            corners(g, x, y, sz, Math.max(6, sz / 4), col);
            String name = lock.getDisplayName().getString().toUpperCase();
            small(g, font, name, x - sz, y + sz + 3, col);
            String d = dist + "m";
            small(g, font, d, x + sz - font.width(d) * 0.75f, y + sz + 3, alpha(col, 0.7f));
            float hp = lock.getHealth() / lock.getMaxHealth();
            int bw = sz * 2, by = y + sz + 11;
            g.fill(x - sz, by, x - sz + bw, by + 2, 0x55000000);
            g.fill(x - sz, by, x - sz + (int) (bw * hp), by + 2, hp < 0.4f ? RED : 0xFFFF7A5A);
            if (lock.isStaggered() || lock.isFlailing()) tiny(g, font, "STAGGERED", x - sz, by + 4, CYAN);
            double[] wp = project(mc, TargetLock.aimPoint(lock), w, h);          // weak point
            if (wp[2] > 1) {
                int wx = (int) wp[0], wy = (int) wp[1], r = 4 + (int) (Math.sin(time * 0.5) * 1.2);
                g.fill(wx - r, wy, wx - 1, wy + 1, AMBER); g.fill(wx + 2, wy, wx + r + 1, wy + 1, AMBER);
                g.fill(wx, wy - r, wx + 1, wy - 1, AMBER); g.fill(wx, wy + 2, wx + 1, wy + r + 1, AMBER);
            }
        } else {                                                            // off-screen pointer
            double ax = s[0] - w / 2.0, ay = s[1] - h / 2.0;
            if (s[2] <= 1) { ax = -ax; ay = -ay; }
            double len = Math.max(1e-3, Math.hypot(ax, ay));
            int r = Math.min(w, h) / 2 - 24;
            float px = (float) (w / 2.0 + ax / len * r), py = (float) (h / 2.0 + ay / len * r);
            blitTinted(g, BLIP, px, py, 9, 16, AMBER);
            small(g, font, dist + "m", px - 6, py + 6, AMBER);
        }
    }

    private void reticle(GuiGraphics g, Minecraft mc, MechEntity mech, KaijuEntity lock, KaijuEntity soft, int w, int h, long time) {
        int cx = w / 2, cy = h / 2;
        int col = lock != null ? AMBER : soft != null ? WHITE : CYAN;
        float spin = mech.getActiveSlot() >= 0 || mech.isBusy() ? time * 9f : 0f;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(spin));
        blitTinted(g, RETICLE, 0, 0, 18, 64, alpha(col, 0.85f));
        g.pose().popPose();
        g.fill(cx, cy, cx + 1, cy + 1, col);
        if (mech.clientGuard || mech.isBlocking()) {                         // guard: two bars across the reticle
            g.fill(cx - 12, cy - 6, cx - 10, cy + 7, alpha(0x5DFFCF, 0.8f));
            g.fill(cx + 11, cy - 6, cx + 13, cy + 7, alpha(0x5DFFCF, 0.8f));
        }
    }

    // ------------------------------------------------------------------ status (bottom left, compact)
    private void status(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, float hp, int h, long time) {
        int x0 = 6, bw = 92, y = h - 30;
        String name = mech.getSpec().displayName().toUpperCase();
        tiny(g, font, name, x0, y, alpha(0xEFFFFB, 0.75f));
        String[] stage = {"", "DAMAGED", "BATTERED", "CRITICAL"};
        int st = mech.damageStage();
        if (st > 0) tiny(g, font, stage[st], x0 + bw - font.width(stage[st]) * 0.6f, y, st >= 3 && (time / 5) % 2 == 0 ? RED : AMBER);
        y += 7;
        int hcol = hp > 0.45f ? CYAN : hp > 0.2f ? AMBER : RED;                    // hull
        g.fill(x0, y, x0 + bw, y + 3, 0x40000000);
        g.fill(x0, y, x0 + (int) (bw * hpTrail), y + 3, 0xAAFFFFFF);
        g.fill(x0, y, x0 + (int) (bw * hp), y + 3, hcol);
        for (int i = 1; i < 10; i++) g.fill(x0 + bw * i / 10, y, x0 + bw * i / 10 + 1, y + 3, 0x55000000);
        small(g, font, Math.round(hp * 100) + "%", x0 + bw + 4, y - 2, hcol);
        y += 5;
        float e = mech.boostEnergy / 100f;                                         // boost
        int bcol = mech.boostLocked ? RED : mech.boostRamp > 0.05f ? WHITE : AMBER;
        g.fill(x0, y, x0 + bw, y + 2, 0x40000000);
        g.fill(x0, y, x0 + (int) (bw * e), y + 2, bcol);
        if (mech.boostLocked) g.fill(x0 + (int) (bw * 0.35f), y - 1, x0 + (int) (bw * 0.35f) + 1, y + 3, 0xAAFFFFFF);
        tiny(g, font, mech.boostLocked ? "RECHARGE" : "BOOST", x0 + bw + 4, y - 1, alpha(bcol, 0.8f));
        y += 4;
        float jump = mc.player.getJumpRidingScale();                               // jump jet charge
        if (jump > 0) {
            g.fill(x0, y, x0 + bw, y + 1, 0x40000000);
            g.fill(x0, y, x0 + (int) (bw * jump), y + 1, CYAN);
        }
        y += 3;
        for (int i = 0; i < MechEntity.MAX_DODGES; i++) {                         // dodge charges
            int px = x0 + i * 9;
            g.fill(px, y, px + 7, y + 3, i < mech.getDodges() ? CYAN : CYAN_FAINT);
        }
        int tx = x0 + MechEntity.MAX_DODGES * 9 + 3;
        if (mech.getCounter() > 0 && (time / 3) % 2 == 0) { tiny(g, font, "COUNTER", tx, y - 1, AMBER); tx += 30; }
        if (mech.getFortified() > 0) { tiny(g, font, "FORTIFIED", tx, y - 1, AMBER); tx += 36; }
        if (mech.getLost() != 0) tiny(g, font, mech.armsLeft() == 0 ? "NO ARMS" : mech.armLost(0) ? "L ARM LOST" : "R ARM LOST", tx, y - 1, RED);
        if (mech.isNpc()) tiny(g, font, "NPC CO-PILOT", x0, y - 37, alpha(0x5DFFCF, 0.7f));
    }

    // ------------------------------------------------------------------ weapon strip (bottom centre)
    private void weapons(GuiGraphics g, Font font, MechEntity mech, int w, int h, long time) {
        int s = 16, gap = 3, n = MechEntity.SLOTS;
        int x0 = w / 2 - (n * s + (n - 1) * gap) / 2, y0 = h - s - 6;
        int active = mech.getActiveSlot();
        boolean locked = mech.clientGuard || mech.getHeldId() >= 0 || mech.getPinned() > 0;
        for (int i = 0; i < n; i++) {
            WeaponType wpn = mech.getWeapon(i);
            int x = x0 + i * (s + gap);
            int cd = mech.getCooldown(i);
            if (lastCooldown[i] > 0 && cd == 0) readyFlash[i] = time;
            lastCooldown[i] = cd;
            boolean act = active == i, ready = cd == 0 && !locked;
            g.fill(x, y0, x + s, y0 + s, 0x55000000);
            int edge = act ? AMBER : ready ? CYAN_DIM : 0x332A4A46;
            g.fill(x, y0 + s - 1, x + s, y0 + s, edge);
            if (time - readyFlash[i] < 6) g.fill(x, y0, x + s, y0 + s, 0x305DFFCF);
            tint(g, act ? AMBER : ready ? WHITE : 0xFF5F7A76);
            g.blit(ICONS, x + 2, y0 + 2, 12, 12, wpn.ordinal() * 32, 0, 32, 32, 512, 32);
            g.setColor(1, 1, 1, 1);
            if (cd > 0) {
                float f = Math.min(1f, cd / (float) Math.max(1, wpn.cooldown));
                g.fill(x, y0, x + s, y0 + (int) ((s - 1) * f), 0x99000000);
            }
            tiny(g, font, key(ModKeys.WEAPONS[i]), x + 1, y0 + 1, ready ? alpha(0x5DFFCF, 0.9f) : GREY);
        }
        if (active >= 0) {
            String nm = mech.getWeapon(active).displayName.toUpperCase();
            tiny(g, font, nm, w / 2f - font.width(nm) * 0.3f, y0 - 7, AMBER);
        }
    }

    // ------------------------------------------------------------------ radar (bottom right): clean disc, soft blips
    private void radar(GuiGraphics g, Minecraft mc, LocalPlayer p, MechEntity mech, List<KaijuEntity> kaiju,
                       KaijuEntity lock, int w, int h, long time) {
        int R = 30;
        float cx = w - 6 - R, cy = h - 6 - R;
        double range = 300;
        g.blit(RADAR, (int) cx - R, (int) cy - R, 2 * R, 2 * R, 0, 0, 128, 128, 128, 128);
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        List<Entity> others = mc.level.getEntitiesOfClass(Entity.class, mech.getBoundingBox().inflate(range),
                e -> e != mech && (e instanceof MechEntity || e instanceof KaijuCarcassEntity || e instanceof AirliftEntity));
        for (Entity e : others) {
            float[] s = blip(e, mech, fx, fz, rx, rz, range, R);
            int c = e instanceof MechEntity ? CYAN : e instanceof AirliftEntity ? AMBER : 0xAA9A9A9A;
            blitTinted(g, BLIP, cx + s[0], cy + s[1], e instanceof KaijuCarcassEntity ? 4 : 5, 16, c);
        }
        for (KaijuEntity k : kaiju) {
            float[] s = blip(k, mech, fx, fz, rx, rz, range, R);
            float pulse = 6 + 1.5f * Mth.sin(time * 0.3f);
            blitTinted(g, BLIP, cx + s[0], cy + s[1], k == lock ? 8 : pulse, 16, k == lock ? AMBER : RED);
        }
        int ix = (int) cx, iy = (int) cy;                                  // you, facing up
        g.fill(ix, iy - 2, ix + 1, iy + 2, WHITE);
        g.fill(ix - 1, iy, ix + 2, iy + 2, WHITE);
    }

    private static float[] blip(Entity e, MechEntity mech, double fx, double fz, double rx, double rz, double range, int R) {
        double dx = e.getX() - mech.getX(), dz = e.getZ() - mech.getZ();
        double sx = (dx * rx + dz * rz) / range * R, sy = -(dx * fx + dz * fz) / range * R;
        double d = Math.hypot(sx, sy);
        if (d > R - 3) { sx *= (R - 3) / d; sy *= (R - 3) / d; }
        return new float[]{(float) sx, (float) sy};
    }

    // ------------------------------------------------------------------ context prompts (only when relevant)
    private void context(GuiGraphics g, Font font, MechEntity mech, int w, int h, long time) {
        int y = h - 40;
        if (mech.getHeldId() >= 0) {
            int hits = mech.getClinchHits();
            String t = hits < 4 ? "MASH LMB  PUNCH" : "LMB  PUNCH     RMB  SLAM     MMB  THROW";
            centered(g, font, t, w / 2f, y, 0.75f, hits < 4 && (time / 4) % 2 == 0 ? WHITE : AMBER);
            if (hits > 0) centered(g, font, hits + " HITS", w / 2f, h / 2f - 26, 0.9f, AMBER);
            int bw = 60, cx = w / 2, by = h / 2 + 14;                       // how long until it wriggles free
            float s = mech.getStrain() / 100f;
            g.fill(cx - bw / 2, by, cx + bw / 2, by + 2, 0x55000000);
            g.fill(cx - bw / 2, by, cx - bw / 2 + (int) (bw * s), by + 2, s > 0.7f ? RED : AMBER);
            centered(g, font, "HOLDING", cx, by + 4, 0.6f, alpha(0xFFB347, 0.8f));
            return;
        }
        if (mech.getPinned() > 0) return;
        if (time % 4 == 0) finishCached = mech.finisherCandidate() != null;
        if (finishCached && !mech.isBusy()) {
            centered(g, font, "MMB  FINISH IT", w / 2f, y, 0.9f, (time / 6) % 2 == 0 ? 0xFFFFB347 : WHITE);
            return;
        }
        if (mech.getGrabCooldown() <= 0 && time % 4 == 0) grabCached = mech.grabCandidate() != null;
        if (grabCached && mech.getGrabCooldown() <= 0 && !mech.isBusy())
            centered(g, font, "MMB  GRAB  (it's reeling)", w / 2f, y, 0.75f, (time / 8) % 2 == 0 ? CYAN : WHITE);
    }

    private boolean grabCached, finishCached;

    // ------------------------------------------------------------------ quick-time prompt / pinned
    private void prompt(GuiGraphics g, Font font, MechEntity mech, int w, int h, long time, float pt) {
        float cx = w / 2f, cy = h / 2f + 40;
        if (mech.getPinned() > 0) {
            float pulse = 1 + 0.08f * Mth.sin((time + pt) * 0.9f);
            blitTinted(g, RING, cx, cy, 30 * pulse, 64, alpha(0xFF4A3A, 0.9f));
            centered(g, font, "LMB", cx, cy - 3, 0.75f, WHITE);
            centered(g, font, "BREAK FREE", cx, cy + 18, 0.75f, RED);
            int bw = 70;
            float m = mech.getMashProgress() / 100f;
            g.fill((int) cx - bw / 2, (int) cy + 27, (int) cx + bw / 2, (int) cy + 30, 0x66000000);
            g.fill((int) cx - bw / 2, (int) cy + 27, (int) cx - bw / 2 + (int) (bw * m), (int) cy + 30, CYAN);
            float left = Mth.clamp(mech.getPinned() / (float) FightFx.pinnedTotal(), 0, 1);
            g.fill((int) cx - bw / 2, (int) cy + 31, (int) cx - bw / 2 + (int) (bw * left), (int) cy + 32, alpha(0xFF4A3A, 0.7f));
            return;
        }
        FightFx.Prompt p = FightFx.prompt();
        if (p == null) return;
        float left = p.impact() - time - pt;
        float k = Mth.clamp(left / p.total(), 0, 1);
        boolean now = FightFx.inWindow(p, time);
        float fade = p.answered() > 0 ? Math.max(0, 1 - (time - p.answered() + pt) / 10f) : 1f;
        if (fade <= 0) return;
        int col = p.answered() > 0 ? CYAN : now ? ((time / 2) % 2 == 0 ? 0xFF8CFFE6 : CYAN) : AMBER;
        blitTinted(g, RING, cx, cy, 22 + 26 * k, 64, alpha(col, 0.9f * fade));          // shrinks onto the impact
        blitTinted(g, RING, cx, cy, 22, 64, alpha(0xFFFFFF, 0.25f * fade));
        String[] keys = {key(Minecraft.getInstance().options.keyLeft) + " " + key(Minecraft.getInstance().options.keyLeft),
                key(Minecraft.getInstance().options.keyRight) + " " + key(Minecraft.getInstance().options.keyRight),
                key(Minecraft.getInstance().options.keyDown) + " " + key(Minecraft.getInstance().options.keyDown), "RMB"};
        String[] label = {"DODGE LEFT", "DODGE RIGHT", "DODGE BACK", "GUARD", "COUNTER GRAB"};
        keys = new String[]{keys[0], keys[1], keys[2], keys[3], "MMB"};
        int hint = Mth.clamp(p.hint(), 0, 4);
        boolean show = p.showHint() || hint == 4;
        centered(g, font, show ? keys[hint] : "!", cx, cy - 3, 0.75f, alpha(0xEFFFFB, fade));
        centered(g, font, p.answered() > 0 ? "" : now ? "NOW" : show ? label[hint] : "", cx, cy + 16, 0.75f, alpha(col, fade));
        if (hint < 3 && p.answered() == 0 && show) centered(g, font, "or RMB to guard", cx, cy + 24, 0.6f, alpha(0x86A39E, 0.8f * fade));
        if (hint == 4 && p.answered() == 0) centered(g, font, "or it tears an arm off", cx, cy + 24, 0.6f, alpha(0xFF4A3A, 0.8f * fade));
    }

    private void bannerText(GuiGraphics g, Font font, int w, int h, float pt) {
        String b = FightFx.banner();
        float age = FightFx.bannerAge(pt);
        if (b == null || age < 0 || age > 30) return;
        float a = age < 3 ? age / 3f : age > 20 ? 1 - (age - 20) / 10f : 1;
        float scale = 1.0f + (age < 3 ? (3 - age) * 0.08f : 0);
        centered(g, font, b, w / 2f, h / 2f - 34 - age * 0.3f, scale, alpha(FightFx.bannerColor(), a));
    }

    // ------------------------------------------------------------------ warnings (one small line)
    private void warnings(GuiGraphics g, Font font, MechEntity mech, float hp, int w, long time) {
        String s = null;
        int col = AMBER;
        if (mech.isCarried()) { s = "IN TRANSIT"; col = CYAN; }
        else if (hp < 0.2f && (time / 6) % 2 == 0) { s = "HULL CRITICAL"; col = RED; }
        if (s == null) return;
        centered(g, font, s, w / 2f, 24, 0.75f, col);
    }

    /** For the first few seconds after climbing in: the controls, then it fades away. */
    private void controlsCard(GuiGraphics g, Font font, int w, int h, long age) {
        float a = age < 160 ? 1f : 1f - (age - 160) / 40f;
        String[] lines = {
                "LMB combo   RMB guard (tap just before a hit to parry)   MMB counter a kaiju's grab, or grab one that's reeling",
                "Double-tap A / D / S dodge   CTRL boost   SPACE jump jets   " + key(ModKeys.BOARD) + " lock on   " + key(ModKeys.LOCK) + " next target",
                key(ModKeys.WEAPONS[0]) + "-" + key(ModKeys.WEAPONS[4]) + " weapons   " + key(ModKeys.INTERIOR) + " cockpit menu   "
                        + key(ModKeys.CAMERA) + " camera   " + key(ModKeys.FREE_LOOK) + " free look"};
        int y = h - 70;
        for (String l : lines) {
            centered(g, font, l, w / 2f, y, 0.6f, alpha(0xC8D8D4, 0.85f * a));
            y += 7;
        }
    }
}
