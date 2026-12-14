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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/**
 * The pilot's holographic HUD: compass tape with threat bearings, a reticle that reacts to targets, kaiju markers,
 * soft-target and lock-on brackets (with the weak point marked), a target panel, hull / boost / dodge status,
 * the weapon rack with icons and cooldowns, a sweeping radar, warnings and a hit flash.
 */
public class PilotHud implements IGuiOverlay {
    private static final ResourceLocation RADAR = new ResourceLocation(IronColossi.MODID, "textures/gui/hud_radar.png");
    private static final ResourceLocation RETICLE = new ResourceLocation(IronColossi.MODID, "textures/gui/hud_reticle.png");
    private static final ResourceLocation ICONS = new ResourceLocation(IronColossi.MODID, "textures/gui/hud_weapons.png");
    private static final int CYAN = 0xFF5DFFCF, CYAN_DIM = 0xB05DFFCF, CYAN_FAINT = 0x445DFFCF, AMBER = 0xFFFFB347,
            RED = 0xFFFF4A3A, WHITE = 0xFFEFFFFB, GREY = 0xFF86A39E, PANEL = 0xA0061210, EDGE = 0xFF1F5A50;

    private float hpTrail = -1;
    private float lastHp = -1;
    private long lastHitTime = -100;
    private final int[] lastCooldown = new int[MechEntity.SLOTS];
    private final long[] readyFlash = new long[MechEntity.SLOTS];

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui) return;
        Font font = mc.font;
        if (!(p.getVehicle() instanceof MechEntity mech)) {
            boardHint(g, font, p, w, h);
            return;
        }
        long time = mc.level.getGameTime();
        float hp = Mth.clamp(mech.getHealth() / mech.getMaxHealth(), 0, 1);
        if (lastHp >= 0 && hp < lastHp - 0.002f) lastHitTime = time;
        lastHp = hp;
        hpTrail = hpTrail < 0 ? hp : Math.max(hp, hpTrail - 0.004f);
        List<KaijuEntity> kaiju = mc.level.getEntitiesOfClass(KaijuEntity.class, mech.getBoundingBox().inflate(450),
                k -> k.isAlive() && !k.isDeadOrDying());
        KaijuEntity lock = TargetLock.target(mc), soft = TargetLock.soft(mc);

        hitFlash(g, w, h, time, pt);
        if (mc.options.getCameraType().isFirstPerson()) scanlines(g, w, h);
        compass(g, font, mc, mech, kaiju, lock, w, time);
        markers(g, font, mc, mech, kaiju, lock, soft, w, h, time);
        reticle(g, font, mc, mech, lock, soft, w, h, time);
        if (lock != null || soft != null) targetPanel(g, font, mech, lock != null ? lock : soft, lock != null, w, time);
        status(g, font, mc, mech, hp, h, time);
        weapons(g, font, mech, w, h, time);
        radar(g, font, mc, p, mech, kaiju, lock, w, h, time, pt);
        warnings(g, font, mech, hp, kaiju, w, time);
        controls(g, font, w, h);
    }

    // ------------------------------------------------------------------ helpers
    private static void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, PANEL);
        g.fill(x0, y0, x1, y0 + 1, EDGE);
        g.fill(x0, y1 - 1, x1, y1, EDGE);
        g.fill(x0, y0, x0 + 6, y0 + 2, CYAN); g.fill(x1 - 6, y1 - 2, x1, y1, CYAN);       // corner accents
    }

    private static void text(GuiGraphics g, Font f, String s, int x, int y, int col) { g.drawString(f, s, x, y, col, false); }

    private static void small(GuiGraphics g, Font f, String s, int x, int y, int col) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(f, s, 0, 0, col, false);
        g.pose().popPose();
    }

    private static int lerpColor(int a, int b, float t) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
        return 0xFF000000 | (int) Mth.lerp(t, ar, br) << 16 | (int) Mth.lerp(t, ag, bg) << 8 | (int) Mth.lerp(t, ab, bb);
    }

    private static void tint(GuiGraphics g, int argb) {
        g.setColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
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

    private static void brackets(GuiGraphics g, int x, int y, int s, int l, int t, int col) {
        g.fill(x - s, y - s, x - s + l, y - s + t, col); g.fill(x - s, y - s, x - s + t, y - s + l, col);
        g.fill(x + s - l, y - s, x + s, y - s + t, col); g.fill(x + s - t, y - s, x + s, y - s + l, col);
        g.fill(x - s, y + s - t, x - s + l, y + s, col); g.fill(x - s, y + s - l, x - s + t, y + s, col);
        g.fill(x + s - l, y + s - t, x + s, y + s, col); g.fill(x + s - t, y + s - l, x + s, y + s, col);
    }

    // ------------------------------------------------------------------ on foot
    private void boardHint(GuiGraphics g, Font font, LocalPlayer p, int w, int h) {
        if (p.getVehicle() != null) return;
        MechEntity near = MechEntity.nearestEmpty(p, 48);
        if (near == null) return;
        Component t = Component.translatable("hud.ironcolossi.board", ModKeys.BOARD.getTranslatedKeyMessage(), Component.literal(near.getSpec().displayName()));
        int tw = font.width(t);
        panel(g, w / 2 - tw / 2 - 6, h - 78, w / 2 + tw / 2 + 6, h - 64);
        g.drawString(font, t, w / 2 - tw / 2, h - 75, CYAN, false);
    }

    // ------------------------------------------------------------------ screen effects
    private void hitFlash(GuiGraphics g, int w, int h, long time, float pt) {
        float t = (time - lastHitTime + pt) / 8f;
        if (t >= 1 || t < 0) return;
        int a = (int) ((1 - t) * 110);
        for (int i = 0; i < 6; i++) {
            int c = (a * (6 - i) / 6) << 24 | 0xFF2010;
            int m = i * 6;
            g.fill(m, m, w - m, m + 6, c); g.fill(m, h - m - 6, w - m, h - m, c);
            g.fill(m, m + 6, m + 6, h - m - 6, c); g.fill(w - m - 6, m + 6, w - m, h - m - 6, c);
        }
    }

    private void scanlines(GuiGraphics g, int w, int h) {
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, 0x0A5DFFCF);
    }

    // ------------------------------------------------------------------ compass tape
    private void compass(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, List<KaijuEntity> kaiju, KaijuEntity lock, int w, long time) {
        float heading = Mth.wrapDegrees(mc.gameRenderer.getMainCamera().getYRot() + 180f);
        if (heading < 0) heading += 360;
        int cx = w / 2, y = 8, half = 130;
        panel(g, cx - half - 6, y - 4, cx + half + 6, y + 22);
        g.enableScissor(cx - half, y - 4, cx + half, y + 22);
        for (int d = -70; d <= 70; d++) {
            int deg = Math.floorMod((int) Math.floor(heading) + d, 360);
            float x = cx + (deg - heading + (d < 0 && deg > heading ? -360 : 0)) * 2f;
            x = cx + (Mth.wrapDegrees(deg - heading)) * 2f;
            if (deg % 5 != 0) continue;
            boolean major = deg % 45 == 0;
            g.fill((int) x, y + (major ? 0 : 4), (int) x + 1, y + 8, major ? CYAN : CYAN_DIM);
            if (major) {
                String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
                String s = names[deg / 45];
                text(g, font, s, (int) x - font.width(s) / 2, y + 10, deg == 0 ? AMBER : WHITE);
            } else if (deg % 15 == 0) {
                small(g, font, String.valueOf(deg), (int) x - 5, y + 11, GREY);
            }
        }
        for (KaijuEntity k : kaiju) {                           // threat bearings
            float b = (float) (Mth.atan2(k.getZ() - mech.getZ(), k.getX() - mech.getX()) * Mth.RAD_TO_DEG) - 90f + 180f;
            float dx = Mth.wrapDegrees(b - heading) * 2f;
            if (Math.abs(dx) > half) continue;
            int col = k == lock ? ((time / 4) % 2 == 0 ? AMBER : RED) : RED;
            int x = (int) (cx + dx);
            g.fill(x - 2, y - 3, x + 3, y - 1, col);
            g.fill(x - 1, y - 1, x + 2, y + 1, col);
        }
        g.disableScissor();
        String hd = String.format("%03d", Math.round(heading) % 360);
        g.fill(cx - 13, y + 20, cx + 13, y + 31, PANEL);
        g.fill(cx, y - 4, cx + 1, y + 20, AMBER);
        text(g, font, hd, cx - font.width(hd) / 2, y + 22, AMBER);
    }

    // ------------------------------------------------------------------ world markers, soft target and lock-on
    private void markers(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, List<KaijuEntity> kaiju, KaijuEntity lock,
                         KaijuEntity soft, int w, int h, long time) {
        for (KaijuEntity k : kaiju) {
            if (k == lock) continue;
            double[] s = project(mc, k.getBoundingBox().getCenter(), w, h);
            if (s[2] <= 1 || s[0] < 0 || s[0] > w || s[1] < 0 || s[1] > h) continue;
            int x = (int) s[0], y = (int) s[1];
            if (k == soft) {                                   // aim assist target
                int sz = (int) Mth.clamp(k.getBbHeight() / s[2] * ((h / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2)) * 0.45, 12, 90);
                brackets(g, x, y, sz, Math.max(5, sz / 4), 1, CYAN_DIM);
                String t = "[" + ModKeys.BOARD.getTranslatedKeyMessage().getString().toUpperCase() + "] LOCK";
                small(g, font, t, x - font.width(t) * 3 / 8, y + sz + 3, CYAN);
            } else {
                g.fill(x - 2, y - 2, x + 3, y + 3, 0x99FF4A3A);
                small(g, font, (int) mech.distanceTo(k) + "m", x + 5, y - 3, 0xCCFF8A7A);
            }
        }
        if (lock == null) return;
        double focal = (h / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        double[] s = project(mc, lock.getBoundingBox().getCenter(), w, h);
        int dist = (int) mech.distanceTo(lock);
        if (s[2] > 1 && s[0] > 0 && s[0] < w && s[1] > 0 && s[1] < h) {
            int x = (int) s[0], y = (int) s[1];
            float a = TargetLock.lockAnim();
            int base = (int) Mth.clamp(lock.getBbHeight() / s[2] * focal * 0.5, 16, 130);
            int sz = (int) (base * (1 + (1 - a) * 1.5));                   // closes in on a fresh lock
            int col = a < 1 ? WHITE : (time / 5) % 2 == 0 ? AMBER : RED;
            brackets(g, x, y, sz, Math.max(7, sz / 3), 2, col);
            g.fill(x - sz, y - 1, x - sz + 4, y + 1, col); g.fill(x + sz - 4, y - 1, x + sz, y + 1, col);
            String t = (a < 1 ? "LOCKING" : "LOCKED") + "  " + dist + "m";
            text(g, font, t, x - font.width(t) / 2, y + sz + 4, col);
            float hp = lock.getHealth() / lock.getMaxHealth();
            int bw = Math.max(40, sz);
            g.fill(x - bw / 2, y + sz + 14, x + bw / 2, y + sz + 17, 0xAA000000);
            g.fill(x - bw / 2, y + sz + 14, x - bw / 2 + (int) (bw * hp), y + sz + 17, RED);
            double[] wp = project(mc, TargetLock.aimPoint(lock), w, h);          // weak point
            if (wp[2] > 1) {
                int wx = (int) wp[0], wy = (int) wp[1], r = 5 + (int) (Math.sin(time * 0.5) * 1.5);
                g.fill(wx - r, wy, wx - 2, wy + 1, AMBER); g.fill(wx + 2, wy, wx + r, wy + 1, AMBER);
                g.fill(wx, wy - r, wx + 1, wy - 2, AMBER); g.fill(wx, wy + 2, wx + 1, wy + r, AMBER);
                small(g, font, "WEAK POINT", wx + 6, wy - 9, AMBER);
            }
        } else {                                                            // off-screen arrow
            double ax = s[0] - w / 2.0, ay = s[1] - h / 2.0;
            if (s[2] <= 1) { ax = -ax; ay = -ay; }
            double len = Math.max(1e-3, Math.hypot(ax, ay));
            int r = Math.min(w, h) / 2 - 30;
            int x = (int) (w / 2.0 + ax / len * r), y = (int) (h / 2.0 + ay / len * r);
            int col = (time / 4) % 2 == 0 ? AMBER : RED;
            g.fill(x - 4, y - 4, x + 4, y + 4, col);
            String t = dist + "m";
            text(g, font, t, x - font.width(t) / 2, y + 7, col);
        }
    }

    private void reticle(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, KaijuEntity lock, KaijuEntity soft, int w, int h, long time) {
        int cx = w / 2, cy = h / 2;
        int col = lock != null ? AMBER : soft != null ? WHITE : CYAN;
        float spin = mech.getActiveSlot() >= 0 ? time * 9f : 0f;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(spin));
        tint(g, col);
        g.blit(RETICLE, -16, -16, 0, 0, 32, 32, 32, 32);
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, col);
        if (mech.getDodgeTime() > 0) {
            String t = "EVADED";
            text(g, font, t, cx - font.width(t) / 2, cy - 30, WHITE);
        }
    }

    private void targetPanel(GuiGraphics g, Font font, MechEntity mech, KaijuEntity k, boolean locked, int w, long time) {
        int x1 = w - 8, x0 = x1 - 200, y0 = 40, y1 = y0 + 54;
        panel(g, x0, y0, x1, y1);
        String name = k.getDisplayName().getString().toUpperCase();
        text(g, font, name, x0 + 6, y0 + 5, locked ? AMBER : WHITE);
        String tag = locked ? "LOCKED" : "IN SIGHT";
        small(g, font, tag, x1 - 6 - font.width(tag) * 3 / 4, y0 + 6, locked ? AMBER : GREY);
        if (k.isEnraged() && (time / 6) % 2 == 0) small(g, font, "ENRAGED", x1 - 6 - font.width("ENRAGED") * 3 / 4, y0 + 15, RED);
        float hp = k.getHealth() / k.getMaxHealth();
        int bx0 = x0 + 6, bx1 = x1 - 6, by = y0 + 24;
        int segs = 20, sw = (bx1 - bx0) / segs;
        for (int i = 0; i < segs; i++) {
            boolean on = (i + 0.5f) / segs <= hp;
            g.fill(bx0 + i * sw, by, bx0 + (i + 1) * sw - 1, by + 6, on ? (hp < 0.4f ? RED : 0xFFFF7A5A) : 0x40FF4A3A);
        }
        small(g, font, (int) k.getHealth() + " / " + (int) k.getMaxHealth(), bx0, by + 9, GREY);
        String d = (int) mech.distanceTo(k) + "m  //  WEAK POINT: HEAD";
        small(g, font, d, bx0, by + 18, CYAN_DIM);
    }

    // ------------------------------------------------------------------ status (bottom left)
    private void status(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, float hp, int h, long time) {
        int x0 = 8, y1 = h - 8, y0 = y1 - 86, x1 = x0 + 196;
        panel(g, x0, y0, x1, y1);
        text(g, font, mech.getSpec().displayName().toUpperCase(), x0 + 6, y0 + 5, WHITE);
        small(g, font, MechEntity.LIVERIES[mech.getLivery()].toUpperCase(), x1 - 6 - font.width(MechEntity.LIVERIES[mech.getLivery()].toUpperCase()) * 3 / 4, y0 + 6, GREY);
        // hull: segmented, with a trailing white bar for recent damage
        int bx0 = x0 + 6, by = y0 + 18, segs = 25, sw = 7;
        int hcol = hp > 0.5f ? CYAN : hp > 0.25f ? AMBER : ((time / 4) % 2 == 0 ? RED : 0xFF801010);
        for (int i = 0; i < segs; i++) {
            float f = (i + 0.5f) / segs;
            int c = f <= hp ? hcol : f <= hpTrail ? WHITE : 0x3043A598;
            g.fill(bx0 + i * sw, by, bx0 + (i + 1) * sw - 1, by + 7, c);
        }
        small(g, font, "HULL " + Math.round(hp * 100) + "%", bx0, by + 10, hcol);
        // boost
        int boy = by + 22;
        g.fill(bx0, boy, bx0 + 120, boy + 4, 0x40FFB347);
        g.fill(bx0, boy, bx0 + (int) (120 * mech.boostEnergy / 100f), boy + 4, mech.isBoosting() ? WHITE : AMBER);
        small(g, font, "BOOST", bx0 + 126, boy - 1, AMBER);
        // dodge charges
        int dy = boy + 10;
        small(g, font, "DODGE", bx0, dy, CYAN_DIM);
        for (int i = 0; i < MechEntity.MAX_DODGES; i++) {
            int px = bx0 + 34 + i * 14;
            g.fill(px, dy, px + 11, dy + 6, i < mech.getDodges() ? CYAN : 0x405DFFCF);
        }
        if (mech.getFortified() > 0) small(g, font, "FORTIFIED", bx0 + 70, dy, AMBER);
        // speed and altitude
        double spd = Math.hypot(mech.getX() - mech.xo, mech.getZ() - mech.zo) * 20;
        int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, mech.getBlockX(), mech.getBlockZ());
        int alt = (int) Math.max(0, mech.getY() - ground);
        String line = String.format("SPD %3.0f m/s   ALT %3d m   Y %d", spd, alt, (int) mech.getY());
        small(g, font, line, bx0, dy + 12, GREY);
    }

    // ------------------------------------------------------------------ weapon rack (bottom centre)
    private void weapons(GuiGraphics g, Font font, MechEntity mech, int w, int h, long time) {
        int cw = 60, ch = 46, gap = 4, n = MechEntity.SLOTS;
        int x0 = w / 2 - (n * cw + (n - 1) * gap) / 2, y0 = h - ch - 30;
        int active = mech.getActiveSlot();
        for (int i = 0; i < n; i++) {
            WeaponType wpn = mech.getWeapon(i);
            int x = x0 + i * (cw + gap);
            int cd = mech.getCooldown(i);
            if (lastCooldown[i] > 0 && cd == 0) readyFlash[i] = time;
            lastCooldown[i] = cd;
            boolean act = active == i, ready = cd == 0;
            g.fill(x, y0, x + cw, y0 + ch, PANEL);
            int edge = act ? AMBER : ready ? CYAN : 0xFF2A4A46;
            g.fill(x, y0, x + cw, y0 + 1, edge); g.fill(x, y0 + ch - 1, x + cw, y0 + ch, edge);
            g.fill(x, y0, x + 1, y0 + ch, edge); g.fill(x + cw - 1, y0, x + cw, y0 + ch, edge);
            if (time - readyFlash[i] < 6) g.fill(x + 1, y0 + 1, x + cw - 1, y0 + ch - 1, 0x405DFFCF);
            tint(g, act ? AMBER : ready ? WHITE : 0xFF6F8A86);
            g.blit(ICONS, x + cw / 2 - 12, y0 + 6, 24, 24, wpn.ordinal() * 32, 0, 32, 32, 512, 32);
            g.setColor(1, 1, 1, 1);
            String key = ModKeys.WEAPONS[i].getTranslatedKeyMessage().getString().toUpperCase();
            g.fill(x + 2, y0 + 2, x + 4 + font.width(key), y0 + 12, 0xCC000000);
            text(g, font, key, x + 3, y0 + 3, ready ? CYAN : GREY);
            if (!ready) {
                float f = Math.min(1f, cd / (float) Math.max(1, wpn.cooldown));
                g.fill(x + 1, y0 + ch - 1 - (int) ((ch - 2) * f), x + cw - 1, y0 + ch - 1, 0x99000000);
                String sec = String.format("%.1f", cd / 20f);
                text(g, font, sec, x + cw - 3 - font.width(sec), y0 + 3, AMBER);
            }
            String nm = wpn.displayName.toUpperCase();
            small(g, font, nm, x + cw / 2 - font.width(nm) * 3 / 8, y0 + ch - 9, act ? AMBER : ready ? WHITE : GREY);
        }
    }

    // ------------------------------------------------------------------ radar (bottom right)
    private void radar(GuiGraphics g, Font font, Minecraft mc, LocalPlayer p, MechEntity mech, List<KaijuEntity> kaiju,
                       KaijuEntity lock, int w, int h, long time, float pt) {
        int R = 50, cx = w - 8 - R, cy = h - 8 - R;
        double range = 320;
        g.fill(cx - R - 2, cy - R - 2, cx + R + 2, cy + R + 2, 0x00000000);
        tint(g, 0xC05DFFCF);
        g.blit(RADAR, cx - R, cy - R, 2 * R, 2 * R, 0, 0, 128, 128, 128, 128);
        g.setColor(1, 1, 1, 1);
        double sweep = (time + pt) * 0.08;                              // rotating sweep line
        for (int i = 0; i < R; i += 2) {
            for (int k = 0; k < 6; k++) {
                double a = sweep - k * 0.05;
                g.fill(cx + (int) (Math.sin(a) * i), cy - (int) (Math.cos(a) * i), cx + (int) (Math.sin(a) * i) + 1,
                        cy - (int) (Math.cos(a) * i) + 1, (0x50 - k * 8) << 24 | 0x5DFFCF);
            }
        }
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), rx = -Mth.cos(yaw), rz = -Mth.sin(yaw);
        List<Entity> others = mc.level.getEntitiesOfClass(Entity.class, mech.getBoundingBox().inflate(range),
                e -> e != mech && (e instanceof MechEntity || e instanceof KaijuCarcassEntity || e instanceof AirliftEntity));
        for (Entity e : others) {
            int[] s = blip(e, mech, fx, fz, rx, rz, range, R);
            if (s == null) continue;
            int c = e instanceof MechEntity ? CYAN : e instanceof AirliftEntity ? AMBER : 0xFF8A8A8A;
            g.fill(cx + s[0] - 1, cy + s[1] - 1, cx + s[0] + 2, cy + s[1] + 2, c);
        }
        for (KaijuEntity k : kaiju) {
            int[] s = blip(k, mech, fx, fz, rx, rz, range, R);
            if (s == null) continue;
            int sz = k == lock ? 3 : 2 + (int) ((time / 6) % 2);
            g.fill(cx + s[0] - sz, cy + s[1] - sz, cx + s[0] + sz + 1, cy + s[1] + sz + 1, k == lock ? AMBER : RED);
        }
        g.fill(cx - 1, cy - 3, cx + 2, cy + 3, WHITE);                  // you, facing up
        g.fill(cx - 3, cy + 1, cx + 4, cy + 3, WHITE);
        small(g, font, (int) range + "m", cx + R - 22, cy + R - 7, GREY);
    }

    private static int[] blip(Entity e, MechEntity mech, double fx, double fz, double rx, double rz, double range, int R) {
        double dx = e.getX() - mech.getX(), dz = e.getZ() - mech.getZ();
        double sx = (dx * rx + dz * rz) / range * R, sy = -(dx * fx + dz * fz) / range * R;
        double d = Math.hypot(sx, sy);
        if (d > R - 3) { sx *= (R - 3) / d; sy *= (R - 3) / d; }
        return new int[]{(int) sx, (int) sy};
    }

    // ------------------------------------------------------------------ warnings and controls
    private void warnings(GuiGraphics g, Font font, MechEntity mech, float hp, List<KaijuEntity> kaiju, int w, long time) {
        int y = 46;
        boolean blink = (time / 5) % 2 == 0;
        if (hp < 0.25f && blink) y = warn(g, font, "HULL CRITICAL", RED, w, y);
        KaijuEntity near = kaiju.stream().min(Comparator.comparingDouble(k -> k.distanceToSqr(mech))).orElse(null);
        if (near != null && near.distanceTo(mech) < 70) y = warn(g, font, "KAIJU PROXIMITY", blink ? AMBER : RED, w, y);
        if (mech.boostEnergy < 5) y = warn(g, font, "BOOST DEPLETED", AMBER, w, y);
        if (mech.isCarried()) warn(g, font, "IN TRANSIT", CYAN, w, y);
    }

    private static int warn(GuiGraphics g, Font font, String s, int col, int w, int y) {
        int tw = font.width(s);
        g.fill(w / 2 - tw / 2 - 6, y - 2, w / 2 + tw / 2 + 6, y + 10, 0xB0000000);
        g.fill(w / 2 - tw / 2 - 6, y - 2, w / 2 - tw / 2 - 4, y + 10, col);
        g.drawString(font, s, w / 2 - tw / 2, y, col, false);
        return y + 14;
    }

    private void controls(GuiGraphics g, Font font, int w, int h) {
        String s = "[" + key(ModKeys.BOARD) + "] Lock   [" + key(ModKeys.LOCK) + "] Next target   Double-tap A/D/S: Dodge   ["
                + key(ModKeys.INTERIOR) + "] Cockpit   [" + key(ModKeys.CAMERA) + "] Camera   [" + key(ModKeys.FREE_LOOK) + "] Free look";
        small(g, font, s, w / 2 - font.width(s) * 3 / 8, h - 12, 0x996F8A86);
    }

    private static String key(net.minecraft.client.KeyMapping k) { return k.getTranslatedKeyMessage().getString().toUpperCase(); }
}
