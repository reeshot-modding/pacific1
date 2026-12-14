package com.ironcolossi.client;

import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.WeaponType;
import com.ironcolossi.interior.MechInteriors;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/**
 * Cockpit HUD: compass strip with threat markers, hull / speed / altitude / boost panel, weapon rack,
 * radar, targeting reticle, lock-on brackets that follow the target, target health panel and warnings.
 */
public class PilotHud implements IGuiOverlay {
    private static final int CYAN = 0xFF5DFFCF, DIM = 0x995DFFCF, FAINT = 0x445DFFCF, AMBER = 0xFFE2702A, RED = 0xFFFF4A3A,
            WHITE = 0xFFE8F6FF, PANEL = 0x99101418, PANEL_EDGE = 0xFF2A4A44;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui) return;
        Font font = mc.font;
        if (!(p.getVehicle() instanceof MechEntity mech)) {
            hints(g, font, mc, p, w, h);
            return;
        }
        long time = mc.level.getGameTime();
        List<KaijuEntity> kaiju = mc.level.getEntitiesOfClass(KaijuEntity.class, mech.getBoundingBox().inflate(450), KaijuEntity::isAlive);
        LivingEntity lock = TargetLock.target(mc);

        compass(g, font, p, mech, kaiju, lock, w);
        statusPanel(g, font, mc, mech, time);
        weapons(g, font, mech, w, h);
        radar(g, font, mc, p, mech, kaiju, lock, h, time);
        reticle(g, mc, mech, w, h);
        if (lock != null) lockOn(g, font, mc, mech, lock, w, h, pt, time);
        warnings(g, font, mech, kaiju, w, time);
    }

    // ------------------------------------------------------------------ outside a mech: helpful prompts
    private void hints(GuiGraphics g, Font font, Minecraft mc, LocalPlayer p, int w, int h) {
        Component t = null;
        if (p.level().dimension().equals(MechInteriors.DIMENSION)) {
            t = Component.translatable("hud.ironcolossi.inside", ModKeys.BOARD.getTranslatedKeyMessage(), ModKeys.INTERIOR.getTranslatedKeyMessage());
        } else if (p.getVehicle() == null) {
            MechEntity near = MechEntity.nearestEmpty(p, 48);
            if (near != null) t = Component.translatable("hud.ironcolossi.board", ModKeys.BOARD.getTranslatedKeyMessage(),
                    Component.literal(near.getSpec().displayName()), ModKeys.INTERIOR.getTranslatedKeyMessage());
        }
        if (t != null) {
            int tw = font.width(t);
            g.fill(w / 2 - tw / 2 - 4, h - 76, w / 2 + tw / 2 + 4, h - 64, PANEL);
            g.drawString(font, t, w / 2 - tw / 2, h - 74, CYAN, false);
        }
    }

    private void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, PANEL);
        g.fill(x0, y0, x1, y0 + 1, PANEL_EDGE); g.fill(x0, y1 - 1, x1, y1, PANEL_EDGE);
        g.fill(x0, y0, x0 + 4, y0 + 2, CYAN); g.fill(x1 - 4, y0, x1, y0 + 2, CYAN);
    }

    // ------------------------------------------------------------------ compass
    private void compass(GuiGraphics g, Font font, LocalPlayer p, MechEntity mech, List<KaijuEntity> kaiju, LivingEntity lock, int w) {
        int cw = 240, x0 = w / 2 - cw / 2, y0 = 4;
        panel(g, x0, y0, x0 + cw, y0 + 22);
        float yaw = Mth.wrapDegrees(p.getYRot());
        for (int deg = -180; deg < 540; deg += 15) {
            float rel = Mth.wrapDegrees(deg - yaw);
            if (Math.abs(rel) > 60) continue;
            int x = w / 2 + (int) (rel * 2);
            boolean card = deg % 90 == 0;
            g.fill(x, y0 + 2, x + 1, y0 + (card ? 9 : 6), card ? CYAN : DIM);
            if (card) {
                String n = switch (Math.floorMod(deg, 360)) { case 0 -> "S"; case 90 -> "W"; case 180 -> "N"; default -> "E"; };
                g.drawString(font, n, x - font.width(n) / 2 + 1, y0 + 11, CYAN, false);
            }
        }
        g.fill(w / 2, y0, w / 2 + 1, y0 + 22, WHITE);
        for (KaijuEntity k : kaiju) {
            float want = (float) (Mth.atan2(k.getZ() - p.getZ(), k.getX() - p.getX()) * Mth.RAD_TO_DEG) - 90f;
            float rel = Mth.clamp(Mth.wrapDegrees(want - yaw), -60, 60);
            int x = w / 2 + (int) (rel * 2);
            int c = k == lock ? AMBER : RED;
            g.fill(x - 2, y0 + 18, x + 3, y0 + 21, c);
            g.fill(x - 1, y0 + 16, x + 2, y0 + 18, c);
        }
        String hd = String.format("%03d", Math.floorMod((int) yaw + 180, 360));
        g.drawString(font, hd, w / 2 - font.width(hd) / 2, y0 + 24, DIM, false);
    }

    // ------------------------------------------------------------------ status: hull, speed, altitude, boost
    private void statusPanel(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, long time) {
        int x0 = 6, y0 = 6, x1 = 196;
        panel(g, x0, y0, x1, y0 + 70);
        g.drawString(font, mech.getSpec().displayName().toUpperCase(), x0 + 5, y0 + 5, CYAN, false);
        String paint = MechEntity.LIVERIES[mech.getLivery()].toUpperCase();
        g.drawString(font, paint, x1 - 5 - font.width(paint), y0 + 5, DIM, false);
        float hp = mech.getHealth() / mech.getMaxHealth();
        int col = hp > 0.5f ? CYAN : hp > 0.25f ? AMBER : RED;
        int segs = 24, sw = 7;
        for (int i = 0; i < segs; i++) {
            boolean on = i < Math.ceil(hp * segs);
            g.fill(x0 + 5 + i * sw, y0 + 17, x0 + 5 + i * sw + sw - 1, y0 + 24, on ? col : 0xFF1C2A2A);
        }
        g.drawString(font, Component.translatable("hud.ironcolossi.integrity", Mth.ceil(mech.getHealth()), Mth.ceil(mech.getMaxHealth()),
                (int) (hp * 100)), x0 + 5, y0 + 27, DIM, false);
        double speed = Math.hypot(mech.getX() - mech.xo, mech.getZ() - mech.zo) * 20;
        int alt = (int) mech.getY();
        g.drawString(font, String.format("SPD %3.0f m/s   ALT %d", speed, alt), x0 + 5, y0 + 38, DIM, false);
        // boost energy
        g.drawString(font, "BOOST", x0 + 5, y0 + 50, mech.isBoosting() ? AMBER : DIM, false);
        g.fill(x0 + 40, y0 + 51, x1 - 6, y0 + 56, 0xFF1C2A2A);
        g.fill(x0 + 40, y0 + 51, x0 + 40 + (int) ((x1 - 46 - x0) * mech.boostEnergy / 100f), y0 + 56, mech.isBoosting() ? AMBER : CYAN);
        String flags = (mech.getFortified() > 0 ? "FORTIFIED " + (mech.getFortified() / 20 + 1) + "s  " : "")
                + (mech.freeLook ? "FREE LOOK  " : "") + (TargetLock.id() >= 0 ? "LOCKED" : "");
        g.drawString(font, flags, x0 + 5, y0 + 60, AMBER, false);
        Component ctl = Component.translatable("hud.ironcolossi.controls", ModKeys.LOCK.getTranslatedKeyMessage(),
                ModKeys.CAMERA.getTranslatedKeyMessage(), ModKeys.INTERIOR.getTranslatedKeyMessage());
        g.drawString(font, ctl, x0, y0 + 74, FAINT | 0xAA000000, false);
    }

    // ------------------------------------------------------------------ weapons
    private void weapons(GuiGraphics g, Font font, MechEntity mech, int w, int h) {
        int rows = MechEntity.SLOTS, x0 = w - 196, y0 = h - 30 - rows * 15;
        panel(g, x0 - 4, y0 - 16, w - 6, y0 + rows * 15 + 2);
        g.drawString(font, "WEAPONS", x0, y0 - 12, CYAN, false);
        for (int i = 0; i < rows; i++) {
            WeaponType wpn = mech.getWeapon(i);
            int cd = mech.getCooldown(i);
            boolean active = mech.getActiveSlot() == i;
            int y = y0 + i * 15;
            String key = ModKeys.WEAPONS[i].getTranslatedKeyMessage().getString().toUpperCase();
            if (active) g.fill(x0 - 2, y - 2, w - 8, y + 11, 0x44E2702A);
            g.fill(x0, y, x0 + 12, y + 10, cd > 0 ? 0xFF1C2A2A : 0xFF1F3F3A);
            g.drawString(font, key, x0 + 6 - font.width(key) / 2, y + 1, cd > 0 ? DIM : WHITE, false);
            g.drawString(font, wpn.displayName, x0 + 16, y + 1, active ? AMBER : cd > 0 ? DIM : CYAN, false);
            float ready = 1f - cd / (float) wpn.cooldown;
            if (cd > 0) {
                g.fill(x0 + 132, y + 3, x0 + 182, y + 7, 0xFF1C2A2A);
                g.fill(x0 + 132, y + 3, x0 + 132 + (int) (50 * ready), y + 7, AMBER);
            } else {
                g.drawString(font, "READY", x0 + 182 - font.width("READY"), y + 1, CYAN, false);
            }
        }
    }

    // ------------------------------------------------------------------ radar
    private void radar(GuiGraphics g, Font font, Minecraft mc, LocalPlayer p, MechEntity mech, List<KaijuEntity> kaiju,
                       LivingEntity lock, int h, long time) {
        int r = 46, cx = 6 + r + 4, cy = h - r - 30;
        double range = 300;
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, 0x88101418);
        }
        for (int i = 0; i < 96; i++) {
            double a = i / 96.0 * Math.PI * 2;
            g.fill(cx + (int) (Math.cos(a) * r), cy + (int) (Math.sin(a) * r), cx + (int) (Math.cos(a) * r) + 1, cy + (int) (Math.sin(a) * r) + 1, DIM);
            if (i % 2 == 0)
                g.fill(cx + (int) (Math.cos(a) * r / 2), cy + (int) (Math.sin(a) * r / 2), cx + (int) (Math.cos(a) * r / 2) + 1, cy + (int) (Math.sin(a) * r / 2) + 1, FAINT);
        }
        double sweep = (time % 40) / 40.0 * Math.PI * 2;
        for (int i = 0; i < r; i += 2) g.fill(cx + (int) (Math.cos(sweep) * i), cy + (int) (Math.sin(sweep) * i), cx + (int) (Math.cos(sweep) * i) + 1, cy + (int) (Math.sin(sweep) * i) + 1, DIM);
        g.fill(cx - 1, cy - 3, cx + 2, cy + 3, WHITE);
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        double cos = Math.cos(-yaw), sin = Math.sin(-yaw);
        List<Entity> others = mc.level.getEntitiesOfClass(Entity.class, mech.getBoundingBox().inflate(range),
                e -> e != mech && e != p && (e instanceof MechEntity || e instanceof Player || e instanceof KaijuEntity));
        for (Entity e : others) {
            double dx = e.getX() - p.getX(), dz = e.getZ() - p.getZ();
            if (dx * dx + dz * dz > range * range) continue;
            // rotate so that "forward" is up on the radar
            double rx = dx * cos - dz * sin, rz = dx * sin + dz * cos;
            int px = cx - (int) (rx / range * r), py = cy - (int) (rz / range * r);
            int s = e instanceof KaijuEntity ? 2 : 1;
            int c = e == lock ? AMBER : e instanceof KaijuEntity ? RED : e instanceof MechEntity ? CYAN : WHITE;
            g.fill(px - s, py - s, px + s + 1, py + s + 1, c);
        }
        g.drawString(font, "300m", cx + r - 18, cy + r - 2, FAINT | 0xAA000000, false);
    }

    // ------------------------------------------------------------------ reticle
    private void reticle(GuiGraphics g, Minecraft mc, MechEntity mech, int w, int h) {
        int cx = w / 2, cy = h / 2, r = 14, l = 5;
        int c = CYAN;
        if (mc.crosshairPickEntity instanceof KaijuEntity) c = RED;
        g.fill(cx - r, cy - r, cx - r + l, cy - r + 1, c); g.fill(cx - r, cy - r, cx - r + 1, cy - r + l, c);
        g.fill(cx + r - l, cy - r, cx + r, cy - r + 1, c); g.fill(cx + r - 1, cy - r, cx + r, cy - r + l, c);
        g.fill(cx - r, cy + r - 1, cx - r + l, cy + r, c); g.fill(cx - r, cy + r - l, cx - r + 1, cy + r, c);
        g.fill(cx + r - l, cy + r - 1, cx + r, cy + r, c); g.fill(cx + r - 1, cy + r - l, cx + r, cy + r, c);
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, c);
        g.fill(cx - 24, cy, cx - 18, cy + 1, DIM); g.fill(cx + 18, cy, cx + 24, cy + 1, DIM);
    }

    // ------------------------------------------------------------------ lock-on
    private void lockOn(GuiGraphics g, Font font, Minecraft mc, MechEntity mech, LivingEntity lock, int w, int h, float pt, long time) {
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 c = lock.getBoundingBox().getCenter();
        Vec3 v = c.subtract(cam.getPosition());
        Vector3f f = cam.getLookVector(), up = cam.getUpVector(), left = cam.getLeftVector();
        double depth = v.x * f.x() + v.y * f.y() + v.z * f.z();
        double fov = Math.toRadians(mc.options.fov().get());
        double focal = (h / 2.0) / Math.tan(fov / 2);
        int dist = (int) mech.distanceTo(lock);
        if (depth > 1) {
            double sx = w / 2.0 - (v.x * left.x() + v.y * left.y() + v.z * left.z()) / depth * focal;
            double sy = h / 2.0 - (v.x * up.x() + v.y * up.y() + v.z * up.z()) / depth * focal;
            if (sx > 0 && sx < w && sy > 0 && sy < h) {
                int x = (int) sx, y = (int) sy;
                int size = (int) Mth.clamp(lock.getBbHeight() / depth * focal * 0.5, 14, 120);
                int pulse = (int) (Math.sin(time * 0.4) * 2);
                int s = size + pulse, l = Math.max(6, s / 3);
                int col = (time / 4) % 2 == 0 ? AMBER : RED;
                g.fill(x - s, y - s, x - s + l, y - s + 2, col); g.fill(x - s, y - s, x - s + 2, y - s + l, col);
                g.fill(x + s - l, y - s, x + s, y - s + 2, col); g.fill(x + s - 2, y - s, x + s, y - s + l, col);
                g.fill(x - s, y + s - 2, x - s + l, y + s, col); g.fill(x - s, y + s - l, x - s + 2, y + s, col);
                g.fill(x + s - l, y + s - 2, x + s, y + s, col); g.fill(x + s - 2, y + s - l, x + s, y + s, col);
                g.fill(x - 2, y - 2, x + 2, y + 2, col);
                String tag = "LOCK " + dist + "m";
                g.drawString(font, tag, x - font.width(tag) / 2, y + s + 4, col, true);
            } else edgeArrow(g, w, h, sx, sy);
        } else {
            edgeArrow(g, w, h, w / 2.0 - (v.x * left.x() + v.z * left.z()) * 1000, h / 2.0);
        }
        // target panel
        int x0 = w - 196, y0 = 34;
        panel(g, x0 - 4, y0, w - 6, y0 + 38);
        g.drawString(font, lock.getDisplayName().getString().toUpperCase(), x0, y0 + 5, RED, false);
        String d = dist + "m";
        g.drawString(font, d, w - 10 - font.width(d), y0 + 5, AMBER, false);
        float hp = lock.getHealth() / lock.getMaxHealth();
        g.fill(x0, y0 + 18, w - 10, y0 + 24, 0xFF2A1414);
        g.fill(x0, y0 + 18, x0 + (int) ((w - 10 - x0) * hp), y0 + 24, RED);
        g.drawString(font, (int) (hp * 100) + "%", x0, y0 + 27, DIM, false);
    }

    private void edgeArrow(GuiGraphics g, int w, int h, double sx, double sy) {
        double dx = sx - w / 2.0, dy = sy - h / 2.0;
        double len = Math.max(1, Math.hypot(dx, dy));
        int x = (int) (w / 2.0 + dx / len * Math.min(w, h) * 0.38), y = (int) (h / 2.0 + dy / len * Math.min(w, h) * 0.38);
        for (int i = 0; i < 6; i++) g.fill(x - i, y - i, x + i + 1, y + i + 1, i < 2 ? AMBER : 0x66E2702A);
    }

    // ------------------------------------------------------------------ warnings
    private void warnings(GuiGraphics g, Font font, MechEntity mech, List<KaijuEntity> kaiju, int w, long time) {
        String warn = null;
        int col = RED;
        if (mech.getHealth() < mech.getMaxHealth() * 0.25f) warn = "!! HULL CRITICAL !!";
        else {
            KaijuEntity near = kaiju.stream().min(Comparator.comparingDouble(mech::distanceToSqr)).orElse(null);
            if (near != null && mech.distanceTo(near) < 120) { warn = "KAIJU PROXIMITY  " + (int) mech.distanceTo(near) + "m"; col = AMBER; }
        }
        if (warn == null || (time / 8) % 2 == 1) return;
        int tw = font.width(warn);
        g.fill(w / 2 - tw / 2 - 6, 40, w / 2 + tw / 2 + 6, 54, 0xAA2A0A0A);
        g.drawString(font, warn, w / 2 - tw / 2, 43, col, false);
    }
}
