package com.ironcolossi.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ironcolossi.IronColossi;
import com.ironcolossi.entity.KaijuEntity;
import com.ironcolossi.entity.MechEntity;
import com.ironcolossi.entity.TitanUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Makes titans solid for the local player, using box shapes that follow the actual model
 * (exported by tools/generate_assets.py). You can't walk into them, and you can stand on them.
 */
public final class TitanCollision {
    private static final Map<String, double[][]> SHAPES = new HashMap<>();

    private TitanCollision() {}

    public static void apply(Player p) {
        if (p.isSpectator() || p.noPhysics || p.getAbilities().flying) return;
        List<LivingEntity> titans = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(110),
                e -> TitanUtil.isTitan(e) && e.isAlive() && !e.isDeadOrDying() && p.getVehicle() != e
                        && !(e instanceof KaijuEntity k && k.getEmerging() > 0));
        for (LivingEntity titan : titans) {
            for (AABB box : worldBoxes(titan)) resolve(p, box);
        }
    }

    private static void resolve(Player p, AABB box) {
        AABB pb = p.getBoundingBox();
        if (!box.intersects(pb)) return;
        double up = box.maxY - pb.minY, down = pb.maxY - box.minY;
        double east = box.maxX - pb.minX, west = pb.maxX - box.minX;
        double south = box.maxZ - pb.minZ, north = pb.maxZ - box.minZ;
        double side = Math.min(Math.min(east, west), Math.min(south, north));
        Vec3 v = p.getDeltaMovement();
        if (up <= 1.1 || up <= side) {                       // land on top / step up onto it
            p.setPos(p.getX(), box.maxY, p.getZ());
            p.setDeltaMovement(v.x, Math.max(0, v.y), v.z);
            p.setOnGround(true);
            p.fallDistance = 0;
        } else if (down < side) {                            // bonk from below
            p.setPos(p.getX(), box.minY - pb.getYsize() - 0.01, p.getZ());
            p.setDeltaMovement(v.x, Math.min(0, v.y), v.z);
        } else if (side == east) {
            p.setPos(p.getX() + east, p.getY(), p.getZ()); p.setDeltaMovement(Math.max(0, v.x), v.y, v.z);
        } else if (side == west) {
            p.setPos(p.getX() - west, p.getY(), p.getZ()); p.setDeltaMovement(Math.min(0, v.x), v.y, v.z);
        } else if (side == south) {
            p.setPos(p.getX(), p.getY(), p.getZ() + south); p.setDeltaMovement(v.x, v.y, Math.max(0, v.z));
        } else {
            p.setPos(p.getX(), p.getY(), p.getZ() - north); p.setDeltaMovement(v.x, v.y, Math.min(0, v.z));
        }
    }

    /** The titan's rest-pose boxes in world space, rotated to its facing. */
    public static List<AABB> worldBoxes(LivingEntity titan) {
        String id = titan instanceof MechEntity m ? m.getSpec().id() : titan instanceof KaijuEntity k ? k.kaijuId() : "gravemaw";
        double[][] boxes = SHAPES.computeIfAbsent(id, TitanCollision::load);
        float yaw = titan.yBodyRot * Mth.DEG_TO_RAD;
        double c = Math.abs(Mth.cos(yaw)), s = Math.abs(Mth.sin(yaw));
        double k = TitanUtil.K;
        List<AABB> out = new ArrayList<>(boxes.length);
        for (double[] b : boxes) {
            Vec3 center = TitanUtil.local(titan, b[0] + b[3] / 2, b[1] + b[4] / 2, b[2] + b[5] / 2);
            double hx = b[3] / 2 * k, hy = b[4] / 2 * k, hz = b[5] / 2 * k;
            double ex = c * hx + s * hz, ez = s * hx + c * hz;
            out.add(new AABB(center.x - ex, center.y - hy, center.z - ez, center.x + ex, center.y + hy, center.z + ez));
        }
        return out;
    }

    private static double[][] load(String id) {
        ResourceLocation rl = new ResourceLocation(IronColossi.MODID, "collision/" + id + ".json");
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(rl);
            if (res.isEmpty()) return new double[0][];
            try (Reader r = res.get().openAsReader()) {
                JsonObject obj = JsonParser.parseReader(r).getAsJsonObject();
                JsonArray arr = obj.getAsJsonArray("boxes");
                double[][] out = new double[arr.size()][6];
                for (int i = 0; i < arr.size(); i++) {
                    JsonArray b = arr.get(i).getAsJsonArray();
                    for (int j = 0; j < 6; j++) out[i][j] = b.get(j).getAsDouble();
                }
                return out;
            }
        } catch (Exception e) {
            return new double[0][];
        }
    }
}
