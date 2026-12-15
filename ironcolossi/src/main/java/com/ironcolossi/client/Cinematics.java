package com.ironcolossi.client;

import com.ironcolossi.Config;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.network.CinematicPacket;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;

import java.lang.reflect.Field;

/**
 * Cutscenes and the cinematic camera.
 * <p>
 * Cutscenes are short camera sequences the server starts at big moments (a kaiju's arrival, a finisher, a kaiju going
 * down, your mech being dropped off, a city's sirens). Each is a few hard-cut shots; inside a shot the camera glides
 * along an eased path that is computed every frame from the live (interpolated) positions of the entities, so it
 * tracks them smoothly. Letterbox bars slide in, the HUD hides, a title card fades in, and your controls are held
 * (jump skips). The game keeps running underneath.
 * <p>
 * The cinematic camera (key H) is a free mode you can fly around in while playing: slow orbit, low tracking shot,
 * or a high flyby, around you or your mech, with the HUD hidden and letterbox on.
 */
public final class Cinematics {
    private Cinematics() {}

    // ---------------------------------------------------------------- state
    private static int type = -1, a = -1, b = -1, age, length, waitForEntity;
    private static Vec3 at = Vec3.ZERO;
    private static String title = "", subtitle = "";
    private static CameraType before;
    private static float lockYaw, lockPitch;
    private static float bars, barsO;                    // letterbox amount 0..1 (eased)
    private static int freeMode;                          // 0 off, 1 orbit, 2 low tracking, 3 flyby
    private static float freeAngle;
    private static int lastShot = -1, cutFlash;
    private static Field positionField, blockPosField;

    public static boolean active() { return type >= 0; }

    // ---------------------------------------------------------------- boot-up sequence when you climb in
    private static int bootAge = -1;
    private static boolean wasPiloting;
    public static boolean booting() { return bootAge >= 0 && bootAge < 60; }

    private static void play(net.minecraft.sounds.SoundEvent e, float pitch, float vol) {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(e, pitch, vol));
    }
    public static boolean anyCamera() { return type >= 0 || freeMode > 0; }

    // ---------------------------------------------------------------- start / stop
    public static void start(CinematicPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (!Config.CUTSCENES.get() || mc.player == null) return;
        if (active() && p.type != CinematicPacket.FINISHER) return;   // don't interrupt one cutscene with another (finishers win)
        boolean resume = active();
        type = p.type; a = p.a; b = p.b; at = new Vec3(p.x, p.y, p.z);
        title = p.title; subtitle = p.subtitle;
        age = 0;
        waitForEntity = 20;
        lastShot = -1;
        length = switch (type) {
            case CinematicPacket.KAIJU_ARRIVAL -> 120;
            case CinematicPacket.FINISHER -> 62;
            case CinematicPacket.KAIJU_DOWN -> 90;
            case CinematicPacket.MECH_DROP -> 72;
            case CinematicPacket.CITY_ALERT -> 150;
            default -> 80;
        };
        play(com.ironcolossi.registry.ModSounds.CINE_WHOOSH.get(), 0.9f, 0.6f);
        if (type == CinematicPacket.CITY_ALERT || type == CinematicPacket.KAIJU_DOWN)
            play(com.ironcolossi.registry.ModSounds.CINE_BRAAM.get(), type == CinematicPacket.KAIJU_DOWN ? 0.8f : 1f, 0.9f);
        if (!resume) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);       // so you (and your mech) are drawn
            lockYaw = mc.player.getYRot();
            lockPitch = mc.player.getXRot();
        }
    }

    public static void stop() {
        if (!active()) return;
        type = -1;
        Minecraft mc = Minecraft.getInstance();
        if (before != null && freeMode == 0) mc.options.setCameraType(before);
        before = null;
    }

    public static void toggleFree(Minecraft mc) {
        freeMode = (freeMode + 1) % 4;
        if (freeMode == 1 && !active()) { before = mc.options.getCameraType(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
        if (freeMode == 0 && !active() && before != null) { mc.options.setCameraType(before); before = null; }
        String[] names = {"Cinematic camera off", "Cinematic camera: orbit", "Cinematic camera: low tracking", "Cinematic camera: flyby"};
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(names[freeMode]), true);
    }

    // ---------------------------------------------------------------- tick
    public static void tick(Minecraft mc) {
        barsO = bars;
        bars = Mth.approach(bars, anyCamera() ? 1f : 0f, active() ? 0.08f : 0.12f);
        freeAngle += 0.004f;
        if (cutFlash > 0) cutFlash--;
        boolean piloting = mc.player != null && mc.player.getVehicle() instanceof MechEntity;
        if (piloting && !wasPiloting && !active()) {
            bootAge = 0;
            play(com.ironcolossi.registry.ModSounds.MECH_BOOT.get(), 1f, 0.9f);
        }
        if (!piloting) bootAge = -1;
        wasPiloting = piloting;
        if (bootAge >= 0 && bootAge < 80) bootAge++;
        if (!active()) return;
        if (mc.player == null || mc.level == null) { type = -1; return; }
        if (subject(mc) == null && type != CinematicPacket.CITY_ALERT) {      // the entity may arrive a tick after the packet
            if (--waitForEntity <= 0) stop();
            return;
        }
        if (++age >= length) { stop(); return; }
        int titleAt = switch (type) {
            case CinematicPacket.KAIJU_ARRIVAL -> 78; case CinematicPacket.FINISHER -> 34; case CinematicPacket.MECH_DROP -> 46; default -> -1;
        };
        if (age == titleAt - 12 && type == CinematicPacket.KAIJU_ARRIVAL) play(com.ironcolossi.registry.ModSounds.CINE_RISER.get(), 1f, 0.7f);
        if (age == titleAt) {
            play(com.ironcolossi.registry.ModSounds.CINE_BRAAM.get(), type == CinematicPacket.MECH_DROP ? 1.15f : 1f, 1f);
            CinematicLook.kick(type == CinematicPacket.FINISHER ? 1.6f : 0.9f);
        }
        while (mc.options.keyJump.consumeClick()) { stop(); return; }         // jump skips
        mc.player.setYRot(lockYaw);
        mc.player.setXRot(lockPitch);
        mc.player.yRotO = lockYaw;
        mc.player.xRotO = lockPitch;
    }

    private static Entity subject(Minecraft mc) { return a >= 0 ? mc.level.getEntity(a) : null; }

    /** Hold the player's movement (and dismount) while a cutscene plays. */
    public static void input(MovementInputUpdateEvent e) {
        if (!active()) return;
        var in = e.getInput();
        in.forwardImpulse = 0; in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false; in.shiftKeyDown = false;
    }

    // ---------------------------------------------------------------- camera
    private record Shot(Vec3 pos, Vec3 look, float fov, float roll, int id) {}

    private static float ease(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    private static float seg(float t, float from, float to) { return ease((t - from) / (to - from)); }

    private static Vec3 pos(Entity e, float pt) {
        return new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
    }

    /** Offset in the entity's own frame: side (+ = its left), up, forward. */
    private static Vec3 rel(Entity e, float pt, double side, double up, double fwd) {
        float yaw = e instanceof net.minecraft.world.entity.LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : e.getYRot();
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        Vec3 left = new Vec3(f.z, 0, -f.x);
        return pos(e, pt).add(left.scale(side)).add(0, up, 0).add(f.scale(fwd));
    }

    private static Vec3 orbit(Vec3 c, double radius, double height, double angleDeg) {
        double r = Math.toRadians(angleDeg);
        return c.add(Math.cos(r) * radius, height, Math.sin(r) * radius);
    }

    private static Vec3 mix(Vec3 p, Vec3 q, float t) { return p.add(q.subtract(p).scale(t)); }

    private static Shot shot(Minecraft mc, float pt) {
        float t = age + pt;
        Entity A = subject(mc), B = b >= 0 ? mc.level.getEntity(b) : null;
        switch (type) {
            case CinematicPacket.KAIJU_ARRIVAL -> {
                double H = A.getBbHeight();
                Vec3 body = pos(A, pt).add(0, H * 0.45, 0);
                Vec3 head = A instanceof KaijuEntity k ? k.headPoint() : body.add(0, H * 0.4, 0);
                if (t < 50) {                                                // low, in the dust, looking up as it rises
                    float u = seg(t, 0, 50);
                    Vec3 p = rel(A, pt, H * 0.25, 2.5 + 6 * u, H * (1.05 - 0.2 * u));
                    return new Shot(p, mix(body, head, 0.3f * u), 62 - 6 * u, -4 + 4 * u, 0);
                }
                if (t < 85) {                                                // close on the head as it roars
                    float u = seg(t, 50, 85);
                    Vec3 p = rel(A, pt, H * (0.5 - 0.15 * u), H * 0.8, H * (0.55 + 0.05 * u));
                    return new Shot(p, head, 46 - 4 * u, 2 * u, 1);
                }
                float u = seg(t, 85, 120);                                    // crane up and away: the whole thing
                Vec3 p = mix(rel(A, pt, -H * 0.35, H * 0.55, H * 1.25), rel(A, pt, -H * 0.8, H * 1.25, H * 1.9), u);
                return new Shot(p, body, 60 + 8 * u, 0, 2);
            }
            case CinematicPacket.FINISHER -> {
                Entity K = B != null ? B : A;
                double H = Math.max(A.getBbHeight(), K.getBbHeight());
                Vec3 pa = pos(A, pt), pk = pos(K, pt);
                Vec3 mid = pa.add(pk).scale(0.5).add(0, H * 0.6, 0);
                Vec3 line = pk.subtract(pa); line = new Vec3(line.x, 0, line.z).normalize();
                Vec3 perp = new Vec3(-line.z, 0, line.x);
                if (t < 30) {                                                 // low side profile, creeping in
                    float u = seg(t, 0, 30);
                    return new Shot(mid.add(perp.scale(H * (1.25 - 0.25 * u))).add(0, -H * 0.4, 0), mid, 58 - 6 * u, 0, 0);
                }
                if (t < 44) {                                                 // the hit: tight, behind the kaiju's shoulder
                    float u = seg(t, 30, 44);
                    Vec3 p = pk.add(line.scale(K.getBbWidth() * 0.6)).add(perp.scale(H * 0.35)).add(0, H * 0.75, 0);
                    float punch = t >= 34 && t < 38 ? (38 - t) * 3f : 0f;
                    return new Shot(p, mid.add(line.scale(-H * 0.15)), 40 + punch - 4 * u, -3, 1);
                }
                float u = seg(t, 44, 62);                                     // wide and high as it falls
                Vec3 c = pk.add(0, H * 0.3, 0);
                return new Shot(mix(mid.add(perp.scale(-H * 1.2)).add(0, H * 0.4, 0), c.add(perp.scale(-H * 1.7)).add(line.scale(-H * 0.6)).add(0, H * 1.0, 0), u),
                        c, 62 + 6 * u, 0, 2);
            }
            case CinematicPacket.KAIJU_DOWN -> {
                double H = A.getBbHeight();
                Vec3 c = pos(A, pt).add(0, H * 0.3, 0);
                float u = seg(t, 0, 90);
                float yaw = (A instanceof net.minecraft.world.entity.LivingEntity l ? l.yBodyRot : A.getYRot()) + 50;
                return new Shot(orbit(c, H * (1.5 - 0.15 * u), H * (0.45 - 0.2 * u), yaw + 70 * u), c, 60, 0, 0);
            }
            case CinematicPacket.MECH_DROP -> {
                double H = Math.max(40, A.getBbHeight());
                Vec3 m = pos(A, pt);
                if (t < 42) {                                                 // from the ground: the airlift lowering it in
                    Vec3 me = mc.player.position();
                    Vec3 dir = new Vec3(me.x - at.x, 0, me.z - at.z);
                    dir = dir.lengthSqr() < 1 ? new Vec3(1, 0, 0) : dir.normalize();
                    Vec3 p = at.add(dir.scale(H * 1.1)).add(new Vec3(-dir.z, 0, dir.x).scale(H * 0.3)).add(0, 3, 0);
                    return new Shot(p, m.add(0, H * 0.6, 0), 64, 0, 0);
                }
                float u = seg(t, 42, 72);                                     // hero angle: low at its feet, looking up
                Vec3 p = rel(A, pt, H * (0.45 + 0.1 * u), 4 + 2 * u, H * (0.75 + 0.1 * u));
                return new Shot(p, m.add(0, H * 0.75, 0), 58, -3, 1);
            }
            case CinematicPacket.CITY_ALERT -> {
                float u = seg(t, 0, 150);
                double ang = 200 + 70 * u;
                Vec3 p = orbit(at, 170 - 50 * u, 120 - 55 * u, ang);
                return new Shot(p, at.add(0, 20, 0), 66, 4 * Mth.sin(u * Mth.PI), 0);
            }
        }
        return null;
    }

    private static Shot freeShot(Minecraft mc, float pt) {
        Entity e = mc.player.getVehicle() != null ? mc.player.getVehicle() : mc.player;
        double H = Math.max(2, e.getBbHeight());
        Vec3 c = pos(e, pt).add(0, H * 0.6, 0);
        float t = (mc.player.tickCount + pt);
        return switch (freeMode) {
            case 1 -> new Shot(orbit(c, H * 1.6 + 6, H * 0.15, t * 0.25), c, 60, 0, 0);
            case 2 -> new Shot(rel(e, pt, H * 0.7 + 3, -H * 0.55 + 1.5, H * 0.9 + 4), c.add(0, H * 0.1, 0), 55, -2, 0);
            default -> new Shot(orbit(c, H * 2.4 + 12, H * 1.1 + 6, t * 0.12 + 40), c, 66, 3, 0);
        };
    }

    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = (float) event.getPartialTick();
        Shot s;
        if (active()) {
            if (subject(mc) == null && type != CinematicPacket.CITY_ALERT) return;
            s = shot(mc, pt);
        } else if (freeMode > 0) s = freeShot(mc, pt);
        else return;
        if (s == null) return;
        if (s.id != lastShot) {
            if (lastShot >= 0) { cutFlash = 2; play(com.ironcolossi.registry.ModSounds.CINE_WHOOSH.get(), 1.1f, 0.35f); }
            lastShot = s.id;
        }
        // never inside terrain: pull the camera toward what it looks at if a block is in the way
        Vec3 p = s.pos;
        var hit = mc.level.clip(new ClipContext(s.look, p, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) p = hit.getLocation().add(s.look.subtract(p).normalize().scale(1.0));
        Vec3 d = s.look.subtract(p);
        if (d.lengthSqr() < 1e-4) return;
        d = d.normalize();
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (Math.asin(Mth.clamp(-d.y, -1, 1)) * Mth.RAD_TO_DEG);
        event.setYaw(yaw);
        event.setPitch(pitch);
        event.setRoll(s.roll);
        setPosition(event.getCamera(), p);
        fov = s.fov;
    }

    private static float fov = 70;

    public static void fov(ViewportEvent.ComputeFov event) {
        if (anyCamera()) event.setFOV(fov);
    }

    // ---------------------------------------------------------------- overlay: letterbox, title card, skip hint
    public static void render(GuiGraphics g, float pt) {
        if (booting() && !anyCamera()) renderBoot(g, pt);
        float lb = Mth.lerp(pt, barsO, bars);
        if (lb <= 0.001f) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        int bh = (int) (h * 0.12f * ease(lb));
        g.fill(0, 0, w, bh, 0xFF000000);
        g.fill(0, h - bh, w, h, 0xFF000000);
        if (cutFlash > 0) g.fill(0, 0, w, h, (cutFlash * 40) << 24);
        if (!active()) return;
        Font font = mc.font;
        float t = age + pt;
        float showFrom = switch (type) {
            case CinematicPacket.KAIJU_ARRIVAL -> 78; case CinematicPacket.FINISHER -> 44; case CinematicPacket.KAIJU_DOWN -> 20;
            case CinematicPacket.MECH_DROP -> 46; default -> 20;
        };
        float alpha = Mth.clamp((t - showFrom) / 10f, 0, 1) * Mth.clamp((length - t) / 10f, 0, 1);
        if (alpha > 0.02f && !title.isEmpty()) {
            int col = ((int) (alpha * 255) << 24);
            float scale = 3.2f;
            String spaced = space(title.toUpperCase());
            g.pose().pushPose();
            g.pose().translate(w / 2f, h * 0.68f, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, spaced, -font.width(spaced) / 2, 0, col | 0xFFFFFF, true);
            g.pose().popPose();
            int lineW = (int) (Math.min(w * 0.4f, font.width(spaced) * scale * 0.9f) * ease(alpha));
            int ly = (int) (h * 0.68f + font.lineHeight * scale + 3);
            g.fill(w / 2 - lineW / 2, ly, w / 2 + lineW / 2, ly + 1, col | accent());
            if (!subtitle.isEmpty()) {
                String sub = space(subtitle.toUpperCase());
                g.pose().pushPose();
                g.pose().translate(w / 2f, ly + 5, 0);
                g.pose().scale(1.3f, 1.3f, 1);
                g.drawString(font, sub, -font.width(sub) / 2, 0, col | 0xCFD8DC, true);
                g.pose().popPose();
            }
        }
        String skip = mc.options.keyJump.getTranslatedKeyMessage().getString().toUpperCase() + "  SKIP";
        g.drawString(font, skip, w - font.width(skip) - 8, h - bh + (bh - 8) / 2, 0x80FFFFFF, false);
    }

    /** Systems check typed out over the first three seconds in the seat. */
    private static void renderBoot(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.player.getVehicle() instanceof MechEntity mech)) return;
        Font font = mc.font;
        float t = bootAge + pt;
        int w = g.guiWidth(), h = g.guiHeight();
        float fade = Mth.clamp((60 - t) / 10f, 0, 1);
        if (t < 8) g.fill(0, 0, w, h, ((int) ((1 - t / 8f) * 200) << 24));       // screens flicker on out of black
        String[] lines = {
                "IRON COLOSSI COMBAT FRAME  -  " + mech.getSpec().displayName().toUpperCase(),
                "REACTOR CORE ............ ONLINE",
                "NEURAL HANDSHAKE ........ SYNCED " + (96 + mech.getId() % 4) + "%",
                "SERVOS / HYDRAULICS ..... NOMINAL",
                "WEAPON SYSTEMS .......... ARMED",
                "HULL INTEGRITY .......... " + Math.round(mech.getHealth() / mech.getMaxHealth() * 100) + "%"};
        int x = (int) (w * 0.08f), y = (int) (h * 0.3f);
        for (int i = 0; i < lines.length; i++) {
            float start = 4 + i * 6;
            if (t < start) break;
            int chars = Math.min(lines[i].length(), (int) ((t - start) * 4));
            int a = (int) (fade * 230);
            if (a < 8) continue;
            String shown = lines[i].substring(0, chars);
            boolean done = chars == lines[i].length();
            g.drawString(font, shown, x, y + i * 12, (a << 24) | (i == 0 ? 0xFFB347 : done && i > 0 ? 0x5DFFCF : 0xCFF7EC), false);
            if (!done && ((int) t / 2) % 2 == 0) g.fill(x + font.width(shown) + 1, y + i * 12, x + font.width(shown) + 6, y + i * 12 + 8, (a << 24) | 0x5DFFCF);
        }
        if (t > 42) {
            int a = (int) (Mth.clamp((t - 42) / 4f, 0, 1) * fade * 255);
            if (a > 8) {
                String go = "PILOT, YOU HAVE CONTROL";
                g.pose().pushPose();
                g.pose().translate(w / 2f, h * 0.62f, 0);
                g.pose().scale(2f, 2f, 1);
                g.drawString(font, go, -font.width(go) / 2, 0, (a << 24) | 0xFFFFFF, true);
                g.pose().popPose();
            }
        }
    }

    private static int accent() {
        return switch (type) {
            case CinematicPacket.KAIJU_ARRIVAL, CinematicPacket.CITY_ALERT -> 0xFF4A3A;
            case CinematicPacket.FINISHER, CinematicPacket.KAIJU_DOWN -> 0xFFB347;
            default -> 0x5DFFCF;
        };
    }

    private static String space(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) { if (i > 0) sb.append(' '); sb.append(s.charAt(i)); }
        return sb.toString();
    }

    private static void setPosition(Camera cam, Vec3 pos) {
        try {
            if (positionField == null) {
                for (Field f : Camera.class.getDeclaredFields()) {
                    if (f.getType() == Vec3.class) { f.setAccessible(true); positionField = f; }
                    if (f.getType() == BlockPos.MutableBlockPos.class) { f.setAccessible(true); blockPosField = f; }
                }
            }
            if (positionField == null) return;
            positionField.set(cam, pos);
            if (blockPosField != null) ((BlockPos.MutableBlockPos) blockPosField.get(cam)).set(pos.x, pos.y, pos.z);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            positionField = null;
        }
    }
}
