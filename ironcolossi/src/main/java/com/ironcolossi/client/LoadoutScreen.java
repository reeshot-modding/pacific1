package com.ironcolossi.client;

import com.ironcolossi.entity.WeaponType;
import com.ironcolossi.network.LoadoutPacket;
import com.ironcolossi.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Cockpit menu: choose which weapon sits on each of the five weapon keys, and the mech's paint scheme. */
public class LoadoutScreen extends Screen {
    private final int[] slots;
    private final String mechName;
    private final Button[] names = new Button[5];
    private int livery;
    private Button paint;

    public LoadoutScreen(int[] slots, String mechName, int livery) {
        super(Component.translatable("screen.ironcolossi.loadout"));
        this.slots = slots.clone();
        this.mechName = mechName;
        this.livery = livery;
    }

    private boolean custom() { return livery >= 1000; }

    private Component paintLabel() {
        if (custom()) return Component.literal("Paint scheme: " + (livery == 1000 ? "unchanged"
                : com.ironcolossi.entity.MechParts.SCHEME_NAMES[livery - 1001]));
        return Component.translatable("screen.ironcolossi.paint", com.ironcolossi.entity.MechEntity.LIVERIES[Math.floorMod(livery, com.ironcolossi.entity.MechEntity.LIVERIES.length)]);
    }

    @Override
    protected void init() {
        int cx = width / 2, top = height / 2 - 70;
        WeaponType[] all = WeaponType.values();
        for (int i = 0; i < 5; i++) {
            final int slot = i;
            int y = top + 22 + i * 24;
            addRenderableWidget(Button.builder(Component.literal("<"), b -> shift(slot, -1)).bounds(cx - 110, y, 20, 20).build());
            names[i] = addRenderableWidget(Button.builder(label(i), b -> shift(slot, 1)).bounds(cx - 86, y, 172, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> shift(slot, 1)).bounds(cx + 90, y, 20, 20).build());
        }
        paint = addRenderableWidget(Button.builder(paintLabel(), b -> {
            if (custom()) livery = 1001 + Math.floorMod(livery - 1000, com.ironcolossi.entity.MechParts.SCHEMES.length);
            else livery = Math.floorMod(livery + 1, com.ironcolossi.entity.MechEntity.LIVERIES.length);
            paint.setMessage(paintLabel());
        }).bounds(cx - 110, top + 146, 220, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.ironcolossi.apply"), b -> {
            ModNetwork.CHANNEL.sendToServer(new LoadoutPacket(slots, mechName, livery));
            onClose();
        }).bounds(cx - 110, top + 172, 106, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 4, top + 172, 106, 20).build());
    }

    private Component label(int i) {
        WeaponType w = WeaponType.values()[Math.floorMod(slots[i], WeaponType.values().length)];
        String key = ModKeys.WEAPONS[i].getTranslatedKeyMessage().getString().toUpperCase();
        return Component.literal("[" + key + "]  " + w.displayName);
    }

    private void shift(int slot, int d) {
        slots[slot] = Math.floorMod(slots[slot] + d, WeaponType.values().length);
        names[slot].setMessage(label(slot));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int cx = width / 2, top = height / 2 - 70;
        g.fill(cx - 120, top - 8, cx + 120, top + 200, 0xCC0E1418);
        g.drawCenteredString(font, Component.literal(mechName.toUpperCase() + " // COCKPIT"), cx, top, 0x5DFFCF);
        g.drawCenteredString(font, Component.translatable("screen.ironcolossi.loadout_hint"), cx, top + 10, 0x8FB8B0);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
