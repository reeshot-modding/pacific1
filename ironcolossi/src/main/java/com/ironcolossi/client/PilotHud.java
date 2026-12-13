package com.ironcolossi.client;

import com.ironcolossi.entity.BastionWardenEntity;
import com.ironcolossi.entity.GravemawEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.Comparator;

/** Cockpit HUD: hull integrity, weapon readiness, reticle and nearest-threat tracker. */
public class PilotHud implements IGuiOverlay {
    private static final int CYAN = 0xFF5DFFCF, DIM = 0x995DFFCF, AMBER = 0xFFE2702A, RED = 0xFFFF4A3A, PANEL = 0x88101418;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !(p.getVehicle() instanceof BastionWardenEntity mech) || mc.options.hideGui) return;
        Font font = mc.font;

        // hull integrity panel
        float hp = mech.getHealth() / mech.getMaxHealth();
        int col = hp > 0.5f ? CYAN : hp > 0.25f ? AMBER : RED;
        g.fill(6, 6, 176, 40, PANEL);
        g.drawString(font, Component.translatable("hud.ironcolossi.title"), 11, 10, CYAN, false);
        g.drawString(font, Component.translatable("hud.ironcolossi.integrity", Mth.ceil(mech.getHealth()), Mth.ceil(mech.getMaxHealth())), 11, 21, DIM, false);
        g.fill(11, 32, 171, 36, 0xFF1C2A2A);
        g.fill(11, 32, 11 + (int) (160 * hp), 36, col);

        // weapons panel
        BastionWardenEntity.Weapon[] ws = BastionWardenEntity.Weapon.values();
        int px = w - 176, py = h - 24 - ws.length * 14 - 14;
        g.fill(px - 4, py - 4, w - 6, py + ws.length * 14 + 2, PANEL);
        for (int i = 0; i < ws.length; i++) {
            BastionWardenEntity.Weapon wpn = ws[i];
            int cd = mech.getCooldown(wpn);
            int y = py + i * 14;
            String key = ModKeys.WEAPONS[i].getTranslatedKeyMessage().getString().toUpperCase();
            g.drawString(font, "[" + key + "] " + wpn.displayName, px, y, cd > 0 ? DIM : CYAN, false);
            float ready = 1f - cd / (float) wpn.cooldown;
            g.fill(px + 120, y + 3, px + 166, y + 7, 0xFF1C2A2A);
            g.fill(px + 120, y + 3, px + 120 + (int) (46 * ready), y + 7, cd > 0 ? AMBER : CYAN);
        }

        // targeting reticle
        int cx = w / 2, cy = h / 2, r = 14, l = 5;
        g.fill(cx - r, cy - r, cx - r + l, cy - r + 1, CYAN); g.fill(cx - r, cy - r, cx - r + 1, cy - r + l, CYAN);
        g.fill(cx + r - l, cy - r, cx + r, cy - r + 1, CYAN); g.fill(cx + r - 1, cy - r, cx + r, cy - r + l, CYAN);
        g.fill(cx - r, cy + r - 1, cx - r + l, cy + r, CYAN); g.fill(cx - r, cy + r - l, cx - r + 1, cy + r, CYAN);
        g.fill(cx + r - l, cy + r - 1, cx + r, cy + r, CYAN); g.fill(cx + r - 1, cy + r - l, cx + r, cy + r, CYAN);

        // nearest hostile titan
        mc.level.getEntitiesOfClass(GravemawEntity.class, mech.getBoundingBox().inflate(400), GravemawEntity::isAlive).stream()
                .min(Comparator.comparingDouble(mech::distanceToSqr)).ifPresent(threat -> {
                    int dist = (int) Math.sqrt(mech.distanceToSqr(threat));
                    float want = (float) (Mth.atan2(threat.getZ() - p.getZ(), threat.getX() - p.getX()) * Mth.RAD_TO_DEG) - 90f;
                    float rel = Mth.wrapDegrees(want - p.getYRot());
                    String arrow = Math.abs(rel) < 20 ? "▲" : rel < 0 ? "◀" : "▶";
                    Component text = Component.translatable("hud.ironcolossi.threat", threat.getDisplayName(), dist, arrow);
                    int tw = font.width(text);
                    g.fill(cx - tw / 2 - 5, 44, cx + tw / 2 + 5, 58, PANEL);
                    g.drawString(font, text, cx - tw / 2, 47, (mc.level.getGameTime() / 10) % 2 == 0 ? RED : AMBER, false);
                });
    }
}
