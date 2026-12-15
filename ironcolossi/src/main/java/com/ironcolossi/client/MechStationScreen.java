package com.ironcolossi.client;

import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.MechParts;
import com.ironcolossi.network.ModNetwork;
import com.ironcolossi.network.StationPacket;
import com.ironcolossi.registry.ModEntities;
import com.ironcolossi.registry.ModItems;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;

import java.util.List;

/**
 * The Mech Assembly Station: a holo bay with the live, rotatable build on the left; the four part slots (with icons,
 * a description of the part), presets, the name, stat bars that show what the last change gained or lost, and the cost.
 * Panel art: textures/gui/station.png (tools/gen_station.py).
 */
public class MechStationScreen extends Screen {
    private static final ResourceLocation TEX = new ResourceLocation(IronColossi.MODID, "textures/gui/station.png");
    private static final int W = 380, H = 250, TW = 512, TH = 256;
    private static final int RX = 178;                              // right column

    private final BlockPos pos;
    private int parts = MechParts.preset(0), prevParts = parts, lastSlot = 0;
    private int extra = MechParts.defaultExtra(), prevExtra = extra;
    private int tab = 0;                                            // 0 parts, 1 paint
    private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> partsWidgets = new java.util.ArrayList<>(),
            paintWidgets = new java.util.ArrayList<>();
    private int changeTicks = 0, scanTicks = 0, ticks = 0;
    private MechEntity preview;
    private EditBox name;
    private float spin = 200, spinVel = 0, dragFrom = Float.NaN, zoom = 1f;
    private SpriteButton build;

    public MechStationScreen(BlockPos pos) {
        super(Component.translatable("screen.ironcolossi.station"));
        this.pos = pos;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    /** Button drawn from the GUI sheet: u/v for normal, hover below/right per {@code du,dv}; optional disabled frame. */
    private class SpriteButton extends Button {
        final int u, v, du, dv, disabledV;
        String label;

        SpriteButton(int x, int y, int w, int h, int u, int v, int du, int dv, int disabledV, String label, OnPress press) {
            super(x, y, w, h, Component.literal(label), press, DEFAULT_NARRATION);
            this.u = u; this.v = v; this.du = du; this.dv = dv; this.disabledV = disabledV; this.label = label;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hov = isHoveredOrFocused() && active;
            int uu = u + (hov ? du : 0), vv = !active && disabledV >= 0 ? disabledV : v + (hov ? dv : 0);
            g.blit(TEX, getX(), getY(), uu, vv, width, height, TW, TH);
            if (!label.isEmpty()) {
                int col = !active ? 0x6a737b : hov ? 0xFFFFFF : 0xCFF7EC;
                g.drawCenteredString(font, label, getX() + width / 2, getY() + (height - 8) / 2, col);
            }
        }
    }

    private static final int ROW_H = 21, ROW_Y = 24;

    @Override
    protected void init() {
        int x0 = left(), y0 = top();
        partsWidgets.clear();
        paintWidgets.clear();
        addRenderableWidget(new SpriteButton(x0 + RX + 98, y0 + 4, 46, 14, 384, 60, 0, 14, -1, "PARTS", b -> setTab(0)));
        addRenderableWidget(new SpriteButton(x0 + RX + 148, y0 + 4, 46, 14, 384, 60, 0, 14, -1, "PAINT", b -> setTab(1)));
        for (int slot = 0; slot < 5; slot++) {
            final int s = slot;
            int y = y0 + ROW_Y + slot * ROW_H + 1;
            partsWidgets.add(addRenderableWidget(new SpriteButton(x0 + 200, y, 12, 18, 384, 100, 12, 0, -1, "", b -> change(s, -1))));
            partsWidgets.add(addRenderableWidget(new SpriteButton(x0 + 360, y, 12, 18, 408, 100, 12, 0, -1, "", b -> change(s, 1))));
        }
        String[] presets = {"Bastion", "Ironroot", "Skylance", "Emberclad"};
        for (int i = 0; i < 4; i++) {
            final int p = i;
            partsWidgets.add(addRenderableWidget(new SpriteButton(x0 + RX + 2 + i * 48, y0 + 145, 46, 14, 384, 60, 0, 14, -1, presets[i],
                    b -> setParts(MechParts.preset(p), -1))));
        }
        for (int i = 0; i < MechParts.SCHEMES.length; i++) {
            final int k = i;
            paintWidgets.add(addRenderableWidget(new SpriteButton(x0 + RX + 2 + (i % 4) * 48, y0 + 126 + (i / 4) * 16, 46, 14, 384, 60, 0, 14, -1,
                    MechParts.SCHEME_NAMES[i], b -> setExtra(MechParts.scheme(extra, k)))));
        }
        name = new EditBox(font, x0 + RX + 5, y0 + 166, 186, 10, Component.literal("Name"));
        name.setBordered(false);
        name.setMaxLength(24);
        name.setTextColor(0xEFFFFB);
        name.setHint(Component.literal("Name your mech...").withStyle(s -> s.withColor(0x4f6662)));
        addRenderableWidget(name);
        build = addRenderableWidget(new SpriteButton(x0 + 304, y0 + 224, 70, 20, 384, 0, 0, 20, 40, "ASSEMBLE", b -> assemble()));
        if (minecraft != null && minecraft.level != null) preview = ModEntities.CUSTOM_MECH.get().create(minecraft.level);
        setTab(tab);
    }

    private void setTab(int t) {
        tab = t;
        for (var w : partsWidgets) w.visible = w.active = t == 0;
        for (var w : paintWidgets) w.visible = w.active = t == 1;
    }

    private void setExtra(int e) {
        if (e == extra) return;
        prevExtra = extra;
        prevParts = parts;
        extra = e;
        changeTicks = 50;
        scanTicks = 22;
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BUCKET_EMPTY, 1.4f, 0.4f));
    }

    /** Paint tab: click a swatch. */
    private int[] swatchAt(double mx, double my) {
        int x0 = left(), y0 = top();
        for (int ch = 0; ch < 3; ch++) {
            int y = y0 + 36 + ch * 30;
            if (my < y || my >= y + 12) continue;
            int i = (int) Math.floor((mx - (x0 + RX + 4)) / 11);
            if (i >= 0 && i <= MechParts.PAINT_RGB.length && mx < x0 + RX + 4 + i * 11 + 10) return new int[]{ch, i};
        }
        return null;
    }

    private void change(int slot, int d) {
        if (slot == MechParts.BACK) {
            prevParts = parts;
            int e = MechParts.withBack(extra, MechParts.back(extra) + d);
            lastSlot = slot;
            setExtra(e);
            return;
        }
        setParts(MechParts.with(parts, slot, MechParts.get(parts, slot) + d), slot);
    }

    private void setParts(int p, int slot) {
        if (p == parts) return;
        prevParts = parts;
        prevExtra = extra;
        parts = p;
        changeTicks = 50;
        scanTicks = 22;
        if (slot >= 0) lastSlot = slot;
        if (minecraft != null)
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARMOR_EQUIP_IRON, 0.8f + 0.1f * (slot < 0 ? 0 : slot), 0.6f));
    }

    private void assemble() {
        ModNetwork.CHANNEL.sendToServer(new StationPacket(pos, parts, extra, name.getValue().trim()));
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ANVIL_USE, 1.1f, 0.5f));
        onClose();
    }

    @Override
    public void tick() {
        name.tick();
        ticks++;
        if (preview != null) preview.tickCount++;
        if (Float.isNaN(dragFrom)) { spin += 0.5f + spinVel; spinVel *= 0.9f; }
        if (changeTicks > 0) changeTicks--;
        if (scanTicks > 0) scanTicks--;
        build.active = canAfford();
    }

    private int have(Item item) { return minecraft.player == null ? 0 : minecraft.player.getInventory().countItem(item); }

    private boolean creative() { return minecraft.player != null && minecraft.player.getAbilities().instabuild; }

    private boolean canAfford() {
        if (creative()) return true;
        int[] c = MechParts.cost(parts, extra);
        return have(ModItems.TITAN_ALLOY.get()) >= c[0] && have(Items.IRON_INGOT) >= c[1] && have(ModItems.REACTOR_CORE.get()) >= c[2];
    }

    private boolean inBay(double mx, double my) {
        return mx >= left() + 6 && mx < left() + 172 && my >= top() + 22 && my < top() + 244;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (inBay(mx, my)) { dragFrom = (float) mx; return true; }
        if (tab == 1) {
            int[] sw = swatchAt(mx, my);
            if (sw != null) {
                setExtra(MechParts.withPaint(extra, sw[0], sw[1] == 0 ? MechParts.FACTORY : sw[1] - 1));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!Float.isNaN(dragFrom)) { spin += (float) dx * 1.5f; spinVel = (float) dx * 0.6f; return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragFrom = Float.NaN;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (inBay(mx, my)) { zoom = Mth.clamp(zoom + (float) delta * 0.12f, 0.7f, 1.8f); return true; }
        return super.mouseScrolled(mx, my, delta);
    }

    // ---------------------------------------------------------------- stats

    /** name, value text, normalised value (0..1). */
    private record Stat(String name, String text, float norm) {}

    private static Stat[] stats(int p, int e) {
        double hull = MechParts.hull(p, e);
        double spd = MechParts.speed(p, e);
        float mel = MechParts.melee(p), grd = 1 - MechParts.guard(p), sen = MechParts.sensors(p, e);
        int grip = MechParts.grip(p);
        return new Stat[]{
                new Stat("HULL", String.valueOf((int) hull), (float) ((hull - 560) / 700)),
                new Stat("SPEED", Math.round(spd / 0.35 * 100) + "%", (float) ((spd - 0.2) / 0.28)),
                new Stat("MELEE", Math.round(mel * 100) + "%", (mel - 0.8f) / 0.55f),
                new Stat("GUARD", Math.round(grd * 100) + "%", (grd - 0.6f) / 0.28f),
                new Stat("GRIP", (grip >= 0 ? "+" : "") + grip / 20f + "s", (grip + 15) / 50f),
                new Stat("SENSE", Math.round(sen * 100) + "%", (sen - 0.9f) / 1.1f)};
    }

    private static String weightClass(double hull) {
        return hull >= 1000 ? "SUPER-HEAVY" : hull >= 880 ? "HEAVY" : hull >= 780 ? "MEDIUM" : "LIGHT";
    }

    private static String describe(int slot, String v) {
        return switch (slot) {
            case MechParts.HEAD -> switch (v) {
                case "sentinel" -> "Wide-band sensor crown: +50% lock-on range";
                case "hunter" -> "Light tracker head: +25% lock range, low armour";
                case "ironroot_goliath" -> "Armoured dome: extra hull";
                case "skylance" -> "Swept visor: +10% lock range";
                case "oracle" -> "Three-lens sensor dome: +60% lock range";
                case "warlord" -> "Horned command helm: heavy armour, short sight";
                case "emberclad" -> "Crested heat-plated helm";
                default -> "Standard command head, balanced";
            };
            case MechParts.TORSO -> switch (v) {
                case "ironroot_goliath" -> "Siege chassis: highest hull, heavy loadout";
                case "skylance" -> "Light frame: low hull, agile loadout";
                case "emberclad" -> "Reactor-hot chassis: thermal loadout";
                case "citadel" -> "Fortress chest: the most hull of any torso";
                case "vector" -> "Interceptor frame: lightest torso, agile loadout";
                default -> "Bastion chassis: balanced hull and weapons";
            };
            case MechParts.ARMS -> switch (v) {
                case "vanguard" -> "Shield arms: best guard, high armour";
                case "breaker" -> "Clawed crushers: +30% melee, +1.5s grip";
                case "ironroot_goliath" -> "Hammer arms: strong hits, good grip";
                case "skylance" -> "Blade arms: twin blades, weak grip";
                case "emberclad" -> "Furnace fists: +10% melee";
                case "lancer" -> "Pile drivers: +40% melee, Pile Driver weapon";
                case "gunner" -> "Rotary cannons: Rotary Cannon weapon, weak grip";
                default -> "Standard arms, balanced";
            };
            case MechParts.LEGS -> switch (v) {
                case "strider" -> "Digitigrade striders: very fast, light";
                case "bulwark" -> "Tracked bulwark: slowest, toughest";
                case "ironroot_goliath" -> "Pillar legs: slow and heavy";
                case "skylance" -> "Runner legs: fastest walker";
                case "emberclad" -> "Plated legs: a bit slow";
                case "sabre" -> "Duelist legs with knee blades: fast";
                case "colossus" -> "Pillar legs: slow, very tough";
                default -> "Standard legs, balanced";
            };
            default -> switch (v) {
                case "thrusters" -> "Thruster Pack: +10% speed, dodges recharge faster";
                case "missile_rack" -> "Missile Rack: +25% ranged damage";
                case "radar" -> "Radar Mast: +40% lock-on range";
                case "aegis" -> "Aegis Plate: +150 hull, a little slower";
                case "reactor" -> "Overcharge Reactor: weapons cool down 20% faster";
                default -> "No back module";
            };
        };
    }

    // ---------------------------------------------------------------- render

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x0 = left(), y0 = top();
        g.blit(TEX, x0, y0, 0, 0, W, H, TW, TH);
        g.drawString(font, title, x0 + 8, y0 + 7, 0x5DFFCF, false);
        double hull = MechParts.hull(parts, extra);
        g.drawString(font, weightClass(hull) + " CLASS", x0 + 10, y0 + 26, 0x5DFFCF, false);
        String nm = name.getValue().isBlank() ? "Custom Colossus" : name.getValue().trim();
        g.drawString(font, nm, x0 + 10, y0 + 36, 0xB8CFCA, false);
        g.drawString(font, "drag / scroll", x0 + 168 - font.width("drag / scroll"), y0 + 234, 0x3f5450, false);

        if (preview != null) {                                            // live preview on the holo pad
            preview.previewParts(parts, extra);
            preview.yBodyRot = preview.yBodyRotO = 0;
            preview.setYRot(0);
            preview.yHeadRot = preview.yHeadRotO = 0;
            g.enableScissor(x0 + 7, y0 + 23, x0 + 171, y0 + 243);
            Quaternionf pose = Axis.ZP.rotationDegrees(180).mul(Axis.YP.rotationDegrees(spin + pt * 0.5f));
            Quaternionf cam = Axis.XP.rotationDegrees(-8);
            pose.mul(cam);
            int scale = Math.max(1, Math.round(2 * zoom));
            InventoryScreen.renderEntityInInventory(g, x0 + 89, y0 + 222 + (int) ((zoom - 1) * 60), scale, pose, cam, preview);
            // hologram scanlines and the sweep that follows a part change
            for (int y = y0 + 24 + (ticks % 3); y < y0 + 243; y += 3) g.fill(x0 + 7, y, x0 + 171, y + 1, 0x105DFFCF);
            if (scanTicks > 0) {
                int sy = y0 + 243 - (int) ((22 - scanTicks + pt) / 22f * 220);
                g.fillGradient(x0 + 7, sy, x0 + 171, sy + 14, 0x005DFFCF, 0x705DFFCF);
                g.fill(x0 + 7, sy + 14, x0 + 171, sy + 15, 0xC0D8FFF4);
            }
            g.disableScissor();
        }

        if (tab == 0) {                                                   // part rows
            for (int slot = 0; slot < 5; slot++) {
                int y = y0 + ROW_Y + slot * ROW_H;
                boolean back = slot == MechParts.BACK;
                g.fill(x0 + RX + 1, y, x0 + 374 - 1, y + 20, 0xFF232A31);
                g.fill(x0 + RX + 1, y, x0 + RX + 3, y + 20, 0x905DFFCF);
                g.fill(x0 + RX + 4, y + 2, x0 + RX + 20, y + 18, 0xFF0D1114);
                g.fill(x0 + 214, y + 1, x0 + 358, y + 19, 0xFF08100F);
                g.blit(TEX, x0 + RX + 4, y + 2, 384 + slot * 16, 120, 16, 16, TW, TH);
                int v = back ? MechParts.back(extra) : MechParts.get(parts, slot), n = MechParts.count(slot);
                boolean hot = slot == lastSlot && changeTicks > 0;
                g.drawString(font, MechParts.SLOT_NAMES[slot].toUpperCase(), x0 + 218, y + 2, hot ? 0xFFB347 : 0x6F8F89, false);
                g.drawString(font, MechParts.partName(slot, v), x0 + 218, y + 11, 0xEFFFFB, false);
                String idx = (v + 1) + "/" + n;
                g.drawString(font, idx, x0 + 355 - font.width(idx), y + 11, 0x4f6662, false);
                if (mx >= x0 + 214 && mx < x0 + 358 && my >= y && my < y + 20) lastSlotHover = slot;
            }
            int ds = lastSlotHover >= 0 ? lastSlotHover : lastSlot;
            lastSlotHover = -1;
            int dv = ds == MechParts.BACK ? MechParts.back(extra) : MechParts.get(parts, ds);
            String desc = describe(ds, MechParts.variants(ds)[dv]);
            g.drawString(font, font.plainSubstrByWidth(desc, 192), x0 + RX + 4, y0 + 131, 0x9FE8D6, false);
        } else {                                                          // paint: three layers of swatches + schemes
            String[] layer = {"PRIMARY", "SECONDARY", "ACCENT"};
            int[] hover = swatchAt(mx, my);
            for (int ch = 0; ch < 3; ch++) {
                int y = y0 + 26 + ch * 30;
                int cur = MechParts.paint(extra, ch);
                String curName = cur >= MechParts.PAINT_RGB.length ? "Factory" : MechParts.PAINT_NAMES[cur];
                if (hover != null && hover[0] == ch)
                    curName = hover[1] == 0 ? "Factory" : MechParts.PAINT_NAMES[hover[1] - 1];
                g.drawString(font, layer[ch], x0 + RX + 4, y, 0x6F8F89, false);
                g.drawString(font, curName, x0 + 372 - font.width(curName), y, 0xEFFFFB, false);
                for (int i = 0; i <= MechParts.PAINT_RGB.length; i++) {
                    int sx = x0 + RX + 4 + i * 11, sy = y + 10;
                    boolean sel = i == 0 ? cur >= MechParts.PAINT_RGB.length : cur == i - 1;
                    g.fill(sx - 1, sy - 1, sx + 11, sy + 11, sel ? 0xFFFFFFFF : 0xFF0B0E11);
                    if (i == 0) {                                         // factory: a split swatch
                        g.fill(sx, sy, sx + 10, sy + 10, 0xFF6E7A87);
                        g.fill(sx, sy, sx + 5, sy + 5, 0xFFC9B27F);
                        g.fill(sx + 5, sy + 5, sx + 10, sy + 10, 0xFFC9B27F);
                    } else g.fill(sx, sy, sx + 10, sy + 10, 0xFF000000 | MechParts.PAINT_RGB[i - 1]);
                }
            }
            g.drawString(font, "SCHEMES", x0 + RX + 4, y0 + 116, 0x4f6662, false);
        }

        // stats with change deltas
        Stat[] now = stats(parts, extra), before = stats(prevParts, prevExtra);
        float fade = changeTicks / 50f;
        for (int i = 0; i < now.length; i++) {
            int sx = x0 + 180 + (i % 2) * 98, sy = y0 + 184 + (i / 2) * 12;
            g.drawString(font, now[i].name, sx + 2, sy + 1, 0x86A39E, false);
            int bx = sx + 34, bw = 40;
            int a = Math.round(Mth.clamp(now[i].norm, 0.03f, 1f) * bw), b = Math.round(Mth.clamp(before[i].norm, 0.03f, 1f) * bw);
            g.fill(bx, sy + 3, bx + Math.min(a, b), sy + 7, 0xFF5DFFCF);
            if (fade > 0 && a != b) {
                int al = (int) (255 * fade) << 24;
                if (a > b) g.fill(bx + b, sy + 3, bx + a, sy + 7, al | 0x8CFF9A);
                else g.fill(bx + a, sy + 3, bx + b, sy + 7, al | 0xFF5A4A);
            } else if (a > b) g.fill(bx + b, sy + 3, bx + a, sy + 7, 0xFF5DFFCF);
            g.fill(bx, sy + 3, bx + Math.min(a, b), sy + 4, 0x60FFFFFF);
            int col = fade > 0 && a != b ? (a > b ? 0x8CFF9A : 0xFF7A6A) : 0xC8D8D4;
            g.drawString(font, now[i].text, sx + 77, sy + 1, col, false);
        }

        // cost
        int[] c = MechParts.cost(parts, extra);
        Item[] items = {ModItems.TITAN_ALLOY.get(), Items.IRON_INGOT, ModItems.REACTOR_CORE.get()};
        int cx = x0 + 182;
        Item hoverItem = null;
        int hoverIdx = -1;
        for (int i = 0; i < 3; i++) {
            g.renderItem(new ItemStack(items[i]), cx, y0 + 226);
            boolean ok = creative() || have(items[i]) >= c[i];
            g.drawString(font, "x" + c[i], cx + 17, y0 + 231, ok ? 0x8CFF9A : 0xFF6A5A, false);
            if (mx >= cx && mx < cx + 36 && my >= y0 + 226 && my < y0 + 242) { hoverItem = items[i]; hoverIdx = i; }
            cx += 38;
        }
        super.render(g, mx, my, pt);
        if (hoverItem != null)
            g.renderComponentTooltip(font, List.of(new ItemStack(hoverItem).getHoverName(),
                    Component.literal("Need " + c[hoverIdx] + ", have " + have(hoverItem)).withStyle(s -> s.withColor(0x86A39E))), mx, my);
        else if (!build.active && build.isHovered())
            g.renderTooltip(font, Component.literal("Not enough materials"), mx, my);
    }

    private int lastSlotHover = -1;

    @Override public boolean isPauseScreen() { return false; }
}
