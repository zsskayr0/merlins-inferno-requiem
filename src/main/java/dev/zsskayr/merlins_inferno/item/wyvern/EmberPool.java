package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModParticles;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The fire out of a broken Ember Flask. It burns whoever stands in it and nothing of the land, and water puts it out. */
public class EmberPool extends Entity {
    /** Blocks to each side, ticks it burns, and what it does to whoever is in it, twice a second. */
    public static final double WIDE = 4;
    public static final int LASTS = 160;
    private static final int BEAT = 10;
    private static final float DAMAGE = 4;
    /** Seconds they go on burning, and how far over or under the middle it still reaches. */
    private static final float ALIGHT = 3;
    private static final double TALL = 1.5;

    private UUID by;

    public EmberPool(EntityType<? extends EmberPool> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }
    static void spill(ServerLevel level, Vec3 at, Entity by) {
        // against a wall or in the air over somebody: it runs down to the ground
        HitResult ground = level.clip(new ClipContext(at.add(0, .3, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        Vec3 on = ground.getType() == HitResult.Type.MISS ? at : ground.getLocation();
        if (wet(level, on)) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 12, .3, .2, .3, .05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .7F, 1.2F);
            return;
        }
        EmberPool pool = new EmberPool(ModEntityTypes.EMBER_POOL.get(), level);
        pool.setPos(on);
        pool.by = by == null ? null : by.getUUID();
        level.addFreshEntity(pool);
        level.playSound(null, on.x, on.y, on.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1, .8F);
    }
    private static boolean wet(Level level, Vec3 at) { return level.getFluidState(BlockPos.containing(at.add(0, .1, 0))).is(FluidTags.WATER); }
    /** Whether something that far off, itself {@code half} to each side, stands in it. */
    static boolean reaches(double x, double z, double half) { return Math.hypot(x, z) - half <= WIDE; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            burns();
            return;
        }
        if (tickCount > LASTS || wet(level(), position())) {
            discard();
            return;
        }
        if (tickCount % 30 == 1) playSound(SoundEvents.FIRE_AMBIENT, 1.4F, .8F + random.nextFloat() * .3F);
        if (tickCount % BEAT != 0) return;
        Entity thrower = by == null ? null : ((ServerLevel) level()).getEntity(by);
        var fire = damageSources().source(DamageTypes.IN_FIRE, this, thrower);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WIDE, TALL, WIDE), one -> Foes.fair(thrower, one))) {
            if (victim.fireImmune() || !reaches(victim.getX() - getX(), victim.getZ() - getZ(), victim.getBbWidth() / 2)) continue;
            victim.igniteForSeconds(ALIGHT);
            victim.hurt(fire, DAMAGE);
        }
    }
    private void burns() {
        if (tickCount > LASTS - 8) return;
        for (int i = 0; i < 10; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * WIDE, x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r;
            double y = level().clip(new ClipContext(new Vec3(x, getY() + TALL, z), new Vec3(x, getY() - TALL, z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().y;
            if (Math.abs(y - getY()) >= TALL - .01) continue; // over an edge, or inside a wall
            level().addParticle(i == 9 ? ModParticles.WYVERN_SPARK.get() : i > 6 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, x, y + .08, z, 0, .02 + random.nextDouble() * .04, 0);
        }
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
}
