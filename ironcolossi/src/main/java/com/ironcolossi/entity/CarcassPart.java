package com.ironcolossi.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;

/**
 * One solid chunk of a kaiju carcass. The parts together follow the shape of the collapsed body: you can stand on
 * them, they block movement, and hitting any of them harvests the carcass.
 */
public class CarcassPart extends PartEntity<KaijuCarcassEntity> {
    public final int index;
    private boolean active;

    public CarcassPart(KaijuCarcassEntity parent, int index) {
        super(parent);
        this.index = index;
    }

    void place(AABB box, boolean active) {
        this.active = active;
        double x = (box.minX + box.maxX) / 2, z = (box.minZ + box.maxZ) / 2;
        setPosRaw(x, box.minY, z);
        xo = x; yo = box.minY; zo = z;
        xOld = x; yOld = box.minY; zOld = z;
        setBoundingBox(box);
    }

    public boolean isActive() { return active; }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override public boolean isPickable() { return active; }
    @Override public boolean canBeCollidedWith() { return active; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean is(Entity e) { return this == e || getParent() == e; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return active && !isInvulnerableTo(source) && getParent().hurtPart(this, source, amount);
    }
}
