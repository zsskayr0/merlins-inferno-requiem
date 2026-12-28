package dev.zsskayr.merlins_inferno.nest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** An egg on its way down, out of the arms that had it. It sinks in water, nothing harms it, and it plants itself where it comes to rest. */
public class LooseEgg extends Entity {
    private static final EntityDataAccessor<ItemStack> EGG = SynchedEntityData.defineId(LooseEgg.class, EntityDataSerializers.ITEM_STACK);

    public LooseEgg(EntityType<? extends LooseEgg> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }
    static LooseEgg at(Level level, Vec3 where, ItemStack egg) {
        LooseEgg loose = new LooseEgg(NestContent.LOOSE_EGG.get(), level);
        loose.entityData.set(EGG, egg);
        loose.setPos(where);
        return loose;
    }
    public ItemStack egg() { return entityData.get(EGG); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(EGG, ItemStack.EMPTY); }
    @Override protected double getDefaultGravity() { return isInWater() || isInLava() ? .01 : .04; }
    @Override public void tick() {
        super.tick();
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(isInWater() || isInLava() ? .85 : .98).multiply(onGround() ? .5 : 1, 1, onGround() ? .5 : 1));
        if (!(level() instanceof ServerLevel here)) return;
        if (egg().isEmpty()) discard();
        else if (onGround() && tickCount % 5 == 0) plant(here);
    }
    private void plant(ServerLevel level) {
        BlockPos at = BlockPos.containing(getX(), getY() + .2, getZ());
        for (int far = 0; far <= 3; far++)
            for (BlockPos p : BlockPos.withinManhattan(at, far, far, far)) if (stands(level, p)) {
                put(level, p.immutable());
                return;
            }
    }
    private static boolean stands(Level level, BlockPos pos) {
        BlockState there = level.getBlockState(pos);
        return level.isInWorldBounds(pos) && there.canBeReplaced() && (there.getFluidState().isEmpty() || there.getBlock() instanceof LiquidBlock)
                && !net.minecraft.world.level.block.FallingBlock.isFree(level.getBlockState(pos.below()));
    }
    private void put(ServerLevel level, BlockPos pos) {
        if (!(egg().getItem() instanceof WyvernEggItem) || put(level, pos, egg(), this, getSoundSource())) discard();
    }
    /** Has an egg lie there from now on. */
    static boolean put(ServerLevel level, BlockPos pos, ItemStack stack, Entity by, net.minecraft.sounds.SoundSource source) {
        if (!(stack.getItem() instanceof WyvernEggItem item)) return false;
        BlockState state = item.getBlock().defaultBlockState().setValue(WyvernEggBlock.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return false;
        if (level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg) egg.set(EggData.of(stack, item.species()));
        level.playSound(null, pos, dev.zsskayr.merlins_inferno.registry.ModSounds.EGG_SET.get(), source, .6F, 1);
        return true;
    }
    /** Out of the world, it is back where it was last planted; or, when that is in another, on the land over there. */
    @Override protected void onBelowWorld() {
        if (!(level() instanceof ServerLevel level)) return;
        GlobalPos home = egg().getItem() instanceof WyvernEggItem item ? EggData.of(egg(), item.species()).home().orElse(null) : null;
        BlockPos to = home != null && home.dimension() == level.dimension() ? home.pos().above() : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, level.getSharedSpawnPos());
        setDeltaMovement(Vec3.ZERO);
        teleportTo(to.getX() + .5, to.getY() + .1, to.getZ() + .5);
    }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean canUsePortal(boolean passenger) { return false; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { if (!egg().isEmpty()) tag.put("Egg", egg().save(registryAccess())); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { entityData.set(EGG, ItemStack.parseOptional(registryAccess(), tag.getCompound("Egg"))); }
}
