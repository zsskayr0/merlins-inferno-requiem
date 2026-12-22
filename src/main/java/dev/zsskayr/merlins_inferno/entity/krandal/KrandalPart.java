package dev.zsskayr.merlins_inferno.entity.krandal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * One box of the long body, as the Cinder has them: head, neck, hips and tail each take the blows that land on them and
 * pass them to the animal. The middle of the body is the entity's own box, the only one that meets the world.
 */
public final class KrandalPart extends PartEntity<KrandalEntity> {
    /** Blocks ahead of the body's middle (negative is towards the tail), and above its feet. */
    public final double ahead, above;
    private final EntityDimensions dimensions;

    public KrandalPart(KrandalEntity parent, double ahead, double above, float width, float height) {
        super(parent);
        this.ahead = ahead;
        this.above = above;
        dimensions = EntityDimensions.scalable(width, height);
        refreshDimensions();
    }

    @Override public EntityDimensions getDimensions(Pose pose) {
        return dimensions == null ? super.getDimensions(pose) : dimensions.scale(getParent().getScale());
    }
    /** Its height on an animal the size the model is drawn. */
    public double drawnHeight() { return dimensions.height(); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean isPickable() { return getParent().isAlive(); }
    @Override public boolean hurt(DamageSource source, float damage) { return !isInvulnerableTo(source) && getParent().hurt(source, damage); }
    /** A hand on its head or tail is a hand on the animal: feeding, mounting and the rest. */
    @Override public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player,
                                                                    net.minecraft.world.InteractionHand hand) {
        return getParent().interact(player, hand);
    }
    @Override public boolean is(Entity entity) { return this == entity || getParent() == entity; }
    @Override public boolean shouldBeSaved() { return false; }
}
