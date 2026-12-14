package com.ironcolossi.client;

import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechParts;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.StationPacket;
import com.ironcolossi.registry.ModEntities;
import com.ironcolossi.registry.ModItems;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;

/**
 * The Mech Assembly Station: a live, rotatable preview of the build on the left; the four part slots, the presets,
 * a name, the build's stats and its cost on the right.
 */
public class MechStationScreen extends Screen {
    private static final int W = 360, H = 216;
    private final BlockPos pos;
    private int parts = MechParts.preset(0);
    private MechEntity preview;
    private EditBox name;
    private float spin = 200, dragFrom = Float.NaN;
    private Button build;

    public MechStationScreen(BlockPos pos) {
        super(Component.translatable("screen.ironcolossi.station"));
        this.pos = pos;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override
    protected void init() {
        int x = left() + 168, y = top() + 26;
        for (int slot = 0; slot < 4; slot++) {
            final int s = slot;
            addRenderableWidget(Button.builder(Component.literal("<"), b -> change(s, -1)).bounds(x + 46, y + slot * 22, 16, 18).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> change(s, 1)).bounds(x + 168, y + slot * 22, 16, 18).build());
        }
        String[] presets = {"Bastion", "Ironroot", "Skylance", "Emberclad"};
        for (int i = 0; i < 4; i++) {
            final int p = i;
            addRenderableWidget(Button.builder(Component.literal(presets[i]), b -> parts = MechParts.preset(p))
                    .bounds(x + i * 47, y + 92, 45, 16).build());
        }
        name = new EditBox(font, x, y + 114, 184, 16, Component.literal("Name"));
        name.setMaxLength(24);
        name.setHint(Component.literal("Name your mech").withStyle(s -> s.withColor(0x667a77)));
        addRenderableWidget(name);
        build = addRenderableWidget(Button.builder(Component.translatable("screen.ironcolossi.station.build"), b -> assemble())
                .bounds(x, top() + H - 26, 184, 18).build());
        if (minecraft != null && minecraft.level != null) preview = ModEntities.CUSTOM_MECH.get().create(minecraft.level);
    }

    private void change(int slot, int d) {
        parts = MechParts.with(parts, slot, MechParts.get(parts, slot) + d);
    }

    private void assemble() {
        ModNetwork.CHANNEL.sendToServer(new StationPacket(pos, parts, name.getValue().trim()));
        onClose();
    }

    @Override
    public void tick() {
        name.tick();
        if (preview != null) preview.tickCount++;
        if (Float.isNaN(dragFrom)) spin += 0.6f;
        build.active = canAfford();
    }

    private int have(Item item) { return minecraft.player == null ? 0 : minecraft.player.getInventory().countItem(item); }

    private boolean canAfford() {
        if (minecraft.player != null && minecraft.player.getAbilities().instabuild) return true;
        int[] c = MechParts.cost(parts);
        return have(ModItems.TITAN_ALLOY.get()) >= c[0] && have(Items.IRON_INGOT) >= c[1] && have(ModItems.REACTOR_CORE.get()) >= c[2];
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= left() && mx < left() + 160 && my >= top() && my < top() + H) { dragFrom = (float) mx; return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!Float.isNaN(dragFrom)) { spin += (float) dx * 1.5f; return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragFrom = Float.NaN;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x0 = left(), y0 = top();
        g.fill(x0, y0, x0 + W, y0 + H, 0xE0101816);
        g.fill(x0, y0, x0 + W, y0 + 1, 0xFF5DFFCF);
        g.fill(x0 + 160, y0 + 8, x0 + 161, y0 + H - 8, 0x405DFFCF);
        g.drawString(font, title, x0 + 8, y0 + 7, 0x5DFFCF, false);
        g.drawString(font, Component.literal("drag to turn").withStyle(s -> s.withColor(0x4f6662)), x0 + 8, y0 + H - 12, 0x4f6662, false);

        if (preview != null) {                                            // live preview
            preview.previewParts(parts);
            preview.yBodyRot = preview.yBodyRotO = 0;
            preview.setYRot(0);
            preview.yHeadRot = preview.yHeadRotO = 0;
            g.enableScissor(x0 + 2, y0 + 16, x0 + 158, y0 + H - 14);
            Quaternionf pose = Axis.ZP.rotationDegrees(180).mul(Axis.YP.rotationDegrees(spin));
            Quaternionf cam = Axis.XP.rotationDegrees(-8);
            pose.mul(cam);
            InventoryScreen.renderEntityInInventory(g, x0 + 80, y0 + H - 22, 2, pose, cam, preview);
            g.disableScissor();
        }

        int x = x0 + 168, y = y0 + 26;
        for (int slot = 0; slot < 4; slot++) {
            int yy = y + slot * 22;
            g.drawString(font, MechParts.SLOT_NAMES[slot], x, yy + 5, 0x86A39E, false);
            String n = MechParts.partName(slot, MechParts.get(parts, slot));
            g.drawCenteredString(font, n, x + 115, yy + 5, 0xEFFFFB);
        }
        g.drawString(font, "Presets", x, y + 82, 0x86A39E, false);

        int sy = y + 136;                                                   // stats
        int p = parts;
        String[] st = {
                "Hull " + (int) MechParts.hull(p),
                "Speed " + Math.round(MechParts.speed(MechParts.variants(3)[MechParts.get(p, 3)]) / 0.35 * 100) + "%",
                "Melee " + Math.round(MechParts.melee(p) * 100) + "%",
                "Guard " + Math.round((1 - MechParts.guard(p)) * 100) + "%",
                "Grip " + (MechParts.grip(p) >= 0 ? "+" : "") + MechParts.grip(p) / 20f + "s",
                "Sensors " + Math.round(MechParts.sensors(p) * 100) + "%"};
        for (int i = 0; i < st.length; i++) g.drawString(font, st[i], x + (i % 3) * 64, sy + (i / 3) * 10, 0xC8D8D4, false);
        int[] c = MechParts.cost(p);                                       // cost
        boolean creative = minecraft.player != null && minecraft.player.getAbilities().instabuild;
        int cy = sy + 24;
        g.drawString(font, "Cost:", x, cy, 0x86A39E, false);
        Item[] items = {ModItems.TITAN_ALLOY.get(), Items.IRON_INGOT, ModItems.REACTOR_CORE.get()};
        int cx = x + 30;
        for (int i = 0; i < 3; i++) {
            g.renderItem(new net.minecraft.world.item.ItemStack(items[i]), cx, cy - 4);
            boolean ok = creative || have(items[i]) >= c[i];
            g.drawString(font, "x" + c[i], cx + 17, cy, ok ? 0x8CFF9A : 0xFF6A5A, false);
            cx += 50;
        }
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
