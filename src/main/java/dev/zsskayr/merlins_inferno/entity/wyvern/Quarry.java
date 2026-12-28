package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * An animal that a wyvern of a nest has killed: between its teeth on the way home, and then on the floor of the bed until it is
 * eaten. Whoever strikes it as it lies there has what is left of it.
 */
public final class Quarry extends Entity {
    /** Bites there are in one. */
    public static final int BITES = 4;
    /** Ticks it lies there before it is gone. */
    private static final int LASTS = 6000;
    private static final int NOBODY = -1;
    private static final EntityDataAccessor<CompoundTag> ANIMAL = SynchedEntityData.defineId(Quarry.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(Quarry.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LEFT = SynchedEntityData.defineId(Quarry.class, EntityDataSerializers.INT);
    /** What only the game itself makes use of. */
    private static final String[] NEEDLESS = {"UUID", "Pos", "Motion", "Rotation", "Brain", "attributes", "active_effects", "Passengers", "leash"};

    private int lies;

    public Quarry(EntityType<? extends Quarry> type, Level level) { super(type, level); }

    /** That animal in its jaws, dead; null when it cannot be had. */
    static Quarry take(WyvernEntity by, LivingEntity animal) {
        CompoundTag tag = new CompoundTag();
        if (!animal.saveAsPassenger(tag)) return null;
        for (String key : NEEDLESS) tag.remove(key);
        animal.hurt(by.damageSources().mobAttack(by), .01F); // for its cry
        if (animal.isRemoved()) return null;
        animal.ejectPassengers();
        animal.discard();
        Quarry made = new Quarry(ModEntityTypes.QUARRY.get(), by.level());
        made.entityData.set(ANIMAL, tag);
        made.taken(by);
        by.level().addFreshEntity(made);
        return made;
    }
    void taken(WyvernEntity by) {
        entityData.set(HOLDER, by.getId());
        lies = 0;
        setPos(by.teeth());
    }
    /** Out of its jaws, to fall from there. */
    void letGo(Vec3 at) {
        if (holder() instanceof WyvernEntity by) setYRot(by.getYRot());
        entityData.set(HOLDER, NOBODY);
        setPos(at);
        setDeltaMovement(Vec3.ZERO);
    }
    /** Who has it between its teeth, or null. */
    public WyvernEntity holder() { return entityData.get(HOLDER) != NOBODY && level().getEntity(entityData.get(HOLDER)) instanceof WyvernEntity by ? by : null; }
    public CompoundTag animal() { return entityData.get(ANIMAL); }
    /** Bites that are left of it. */
    public int left() { return entityData.get(LEFT); }
    boolean lies() { return entityData.get(HOLDER) == NOBODY && onGround() && isAlive(); }
    /** One bite less; true when that was the last of it. */
    boolean bitten() {
        playSound(ModSounds.WYVERN_EAT.get(), 1, .9F + random.nextFloat() * .2F);
        if (level() instanceof ServerLevel server) server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BEEF)), getX(), getY() + .5, getZ(), 12, .3, .2, .3, .05);
        entityData.set(LEFT, left() - 1);
        if (left() > 0) return false;
        discard();
        return true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ANIMAL, new CompoundTag()).define(HOLDER, NOBODY).define(LEFT, BITES);
    }
    @Override protected double getDefaultGravity() { return .06; }
    @Override public void tick() {
        super.tick();
        WyvernEntity by = holder();
        if (by != null) {
            by.quarry = this;
            setDeltaMovement(Vec3.ZERO);
            setPos(by.teeth());
            if (!level().isClientSide && !by.behaviour().watch().carries(this)) letGo(by.teeth());
            return;
        }
        if (level().isClientSide && entityData.get(HOLDER) != NOBODY) return; // whoever has it is out of sight
        if (!level().isClientSide) entityData.set(HOLDER, NOBODY);
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(onGround() ? .5 : .98, .98, onGround() ? .5 : .98));
        if (level().isClientSide) return;
        if (isInLava() || animal().isEmpty() || ++lies > LASTS) discard();
    }

    @Override public boolean isPickable() { return isAlive() && entityData.get(HOLDER) == NOBODY; }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(source.getEntity() instanceof Player by) || !isPickable()) return false;
        if (!(level() instanceof ServerLevel server)) return true;
        if (!by.isCreative()) gives(server, source, by);
        playSound(net.minecraft.sounds.SoundEvents.SLIME_BLOCK_BREAK, .8F, .8F);
        discard();
        return true;
    }
    /** What the animal would have left, less what is eaten of it. */
    private void gives(ServerLevel level, DamageSource source, Player by) {
        if (!(EntityType.create(animal(), level).orElse(null) instanceof LivingEntity one)) return;
        one.setPos(position());
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, one).withParameter(LootContextParams.ORIGIN, position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source).withOptionalParameter(LootContextParams.ATTACKING_ENTITY, by)
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity()).create(LootContextParamSets.ENTITY);
        level.getServer().reloadableRegistries().getLootTable(one.getLootTable()).getRandomItems(params, stack -> {
            stack.setCount(Math.round(stack.getCount() * left() / (float) BITES));
            if (!stack.isEmpty()) spawnAtLocation(stack);
        });
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Animal", animal());
        tag.putInt("Left", left());
        tag.putInt("Lies", lies);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(ANIMAL, tag.getCompound("Animal"));
        entityData.set(LEFT, Math.clamp(tag.getInt("Left"), 1, BITES));
        lies = tag.getInt("Lies");
    }
}
