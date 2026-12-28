package dev.zsskayr.merlins_inferno.entity.wyvern;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.entity.PartEntity;

/** A box of the body beyond its middle: blows and hands on it are the animal's. It never meets the world. */
public final class WyvernPart extends PartEntity<WyvernEntity> {
    /** From the body's core along its own axes, standing and flying. */
    final double ahead, up, side, airAhead, airUp;
    private final EntityDimensions dimensions;

    WyvernPart(WyvernEntity parent, double ahead, double up, double side, double airAhead, double airUp, float width, float height) {
        super(parent);
        this.ahead = ahead;
        this.up = up;
        this.side = side;
        this.airAhead = airAhead;
        this.airUp = airUp;
        dimensions = EntityDimensions.fixed(width, height);
        refreshDimensions();
    }
    @Override public EntityDimensions getDimensions(Pose pose) { return dimensions == null ? super.getDimensions(pose) : dimensions.scale(getParent().getScale()); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean isPickable() { return getParent().isAlive() && !getParent().perched(); }
    @Override public boolean hurt(DamageSource source, float damage) { return !isInvulnerableTo(source) && getParent().hurt(source, damage); }
    @Override public InteractionResult interact(Player player, InteractionHand hand) { return getParent().interact(player, hand); }
    @Override public boolean is(Entity entity) { return this == entity || getParent() == entity; }
    @Override public boolean shouldBeSaved() { return false; }
}
