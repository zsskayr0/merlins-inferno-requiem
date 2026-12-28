package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.mixin.ArrowAccessor;
import dev.zsskayr.merlins_inferno.mixin.ProjectileAccessor;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;

/**
 * The spikes of ice a Boreal's held breath raises. They grow for as long as it is held, throw up what stands where they come out, are solid for all
 * but the Boreal and whoever is on it, hurt whatever its breath would hurt when it touches them, and come down by themselves. About something
 * small they only hold it. No block is changed by them.
 */
public final class BorealSpikes extends Entity implements IEntityWithComplexSpawn {
    /** The ticks at which they stop growing, for how many they have not grown before that, and at which they come down. */
    private static final EntityDataAccessor<Integer> ENDS = SynchedEntityData.defineId(BorealSpikes.class, EntityDataSerializers.INT), RESTED = SynchedEntityData.defineId(BorealSpikes.class, EntityDataSerializers.INT), FALLS = SynchedEntityData.defineId(BorealSpikes.class, EntityDataSerializers.INT);
    /** Ticks that they crack before they come down. */
    static final int CRACKS = 28;
    /** Ticks that those about something small take to stand. */
    private static final int CLOSES = 9;
    /** Ticks they go on growing after the breath, so that those who see it hear of the end before it comes. */
    private static final int LATE = 2;
    /** Ticks until they can hurt the same one again, and how near is a touch, in blocks. */
    private static final int AGAIN = 20;
    private static final double TOUCH = .12;
    /** How far what they hold can be from their middle and still be in there. */
    private static final double HELD = 1.3;
    /** How far something is moved out of them in a tick, and how high it is lifted by what comes up under it. */
    private static final double SHOVES = .3, LIFTS = .8;

    private boolean cage, dropped;
    private int before, full = CLOSES, maker;
    private float wayX, wayZ;
    private IceGrowth ice;
    private AABB room;

    // the server's
    /** Where the breath struck. */
    Vec3 at = Vec3.ZERO;
    private WyvernEntity mob;
    private LivingEntity held;
    private int breathed;
    private final Set<Integer> thrown = new HashSet<>();
    private final Map<Integer, Integer> hurt = new HashMap<>();

    public BorealSpikes(EntityType<? extends BorealSpikes> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Those that its breath raises where it strikes. {@code corner}: of the block that all of them are measured from. */
    static BorealSpikes thicket(WyvernEntity mob, BlockPos corner, IceGrowth ice) {
        BorealSpikes one = of(mob, corner);
        one.ice = ice;
        one.full = IceGrowth.full(ice.size);
        one.entityData.set(ENDS, one.full);
        one.entityData.set(FALLS, one.full + WyvernTuning.SPIKES_LAST);
        return one;
    }
    /** A ring of them about something small. */
    static BorealSpikes cage(WyvernEntity mob, LivingEntity held, double floor, int lasts, IceGrowth.Ground ground) {
        BorealSpikes one = of(mob, BlockPos.containing(held.getX(), floor, held.getZ()));
        one.cage = true;
        one.held = held;
        // where it is between the edges of a block, on which all of the ice stands
        one.wayX = (float) (held.getX() - one.getX());
        one.wayZ = (float) (held.getZ() - one.getZ());
        one.ice = IceGrowth.cage(mob.getRandom().nextInt(1 << 16), one.wayX, one.wayZ, held.getBbWidth(), held.getBbHeight(), (x, z) -> {
            int high = ground.at(one.getX() + x, one.getZ() + z);
            return high == IceGrowth.NOWHERE ? high : high - one.getBlockY();
        });
        one.entityData.set(ENDS, CLOSES);
        one.entityData.set(FALLS, lasts);
        return one;
    }
    private static BorealSpikes of(WyvernEntity mob, BlockPos corner) {
        BorealSpikes one = new BorealSpikes(ModEntityTypes.BOREAL_SPIKES.get(), mob.level());
        one.mob = mob;
        one.maker = mob.getId();
        one.setPos(corner.getX(), corner.getY(), corner.getZ());
        return one;
    }

    /** Whether ice can stand on it, or is stopped by it: water bears it as well, and ice of its own does neither. */
    public static boolean firm(BlockState state) {
        return !state.isAir() && !state.is(ModBlocks.BOREAL_ICE) && (state.blocksMotion() || state.getFluidState().is(FluidTags.WATER));
    }

    public IceGrowth ice() { return ice; }
    /** All that they take up, in the world. */
    private AABB room() {
        if (room == null) {
            AABB all = null;
            for (IceSpike one : ice.spikes()) all = all == null ? one.room() : all.minmax(one.room());
            room = (all == null ? new AABB(0, 0, 0, 1, 1, 1) : all.inflate(.5)).move(position());
        }
        return room;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ENDS, CLOSES);
        builder.define(RESTED, 0);
        builder.define(FALLS, WyvernTuning.SPIKES_LAST);
    }
    @Override public void writeSpawnData(RegistryFriendlyByteBuf out) {
        out.writeBoolean(cage);
        out.writeVarInt(maker);
        out.writeVarInt(age());
        out.writeVarInt(full);
        ice.write(out);
    }
    @Override public void readSpawnData(RegistryFriendlyByteBuf in) {
        cage = in.readBoolean();
        maker = in.readVarInt();
        before = in.readVarInt();
        full = in.readVarInt();
        ice = IceGrowth.read(in);
    }
    @Override public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!cage && ice != null) IceSolid.all(level().isClientSide).add(this);
    }
    @Override public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        IceSolid.all(level().isClientSide).remove(this);
    }

    // ---- its time

    private int age() { return before + tickCount; }
    /** How much of all of it is out, from 0 to 1: the points break out at once, and the rest follows. */
    public double grown(float partial) {
        double t = Math.min(age() + partial, entityData.get(ENDS)) - entityData.get(RESTED);
        t /= full;
        return t <= 0 ? 0 : Math.min(1, .03 + .97 * t);
    }
    /** How much of it there is ever going to be, as far as is known. */
    public double grows() { return Math.min(1, .03 + .97 * (entityData.get(ENDS) - entityData.get(RESTED)) / full); }
    /** It does not grow any more. */
    public boolean ended() { return age() >= entityData.get(ENDS); }
    /** Seconds since they began to come down; below nothing before that. */
    public double falling(float partial) { return (age() + partial - entityData.get(FALLS)) / 20.0; }
    /** How far they have cracked, from 0 to 1. */
    public double cracked(float partial) { return Math.clamp(1 + falling(partial) * 20 / CRACKS, 0, 1); }
    /** Ticks until the last of them is down. */
    private int lasts() { return (int) (20 * (2.2 + 1.6 * Math.sqrt(Math.max(1, ice.size)))); }
    /** They come down now, if they do not already. */
    void fall() {
        if (entityData.get(FALLS) > age()) entityData.set(FALLS, age());
    }
    /** The breath still goes there. */
    void breathed() { breathed = age(); }
    private void ends(int age) {
        entityData.set(ENDS, age);
        entityData.set(FALLS, age + WyvernTuning.SPIKES_LAST);
    }
    /** The breath is there again: what is not out yet goes on growing. False when nothing is left to. */
    boolean resumes() {
        int rested = entityData.get(RESTED), ends = entityData.get(ENDS), age = age();
        if (!ended() || ends - rested >= full || age >= entityData.get(FALLS) - CRACKS) return false;
        entityData.set(RESTED, rested + age - ends);
        entityData.set(ENDS, rested + age - ends + full);
        entityData.set(FALLS, rested + age - ends + full + WyvernTuning.SPIKES_LAST);
        breathed();
        return true;
    }
    boolean holding() { return cage && stands(); }
    boolean stands() { return !isRemoved() && entityData.get(FALLS) > age(); }

    @Override public void tick() {
        if (ice == null) {
            if (!level().isClientSide) discard();
            return;
        }
        int age = age(), falls = entityData.get(FALLS);
        if (!cage && age < falls) {
            shove();
            catches();
        } else if (!cage && !dropped) {
            dropped = true;
            drops();
        }
        if (level().isClientSide) {
            chips();
            return;
        }
        if (age >= falls + lasts() || ice.roots().isEmpty()) {
            discard();
            return;
        }
        if (!cage && !ended() && age > breathed + 1 && age + LATE < entityData.get(ENDS)) ends(age + LATE);
        if (age == falls - CRACKS) heard(ModSounds.BOREAL_ICE_CRACK.get(), 1.4F);
        if (age == falls) heard(ModSounds.BOREAL_ICE_CRACK.get(), 2.2F);
        if (age >= falls) return;
        if (mob == null || mob.isRemoved() || cage && !holds()) fall();
        else if (!cage) strike(age);
    }
    private void heard(SoundEvent sound, float loud) { level().playSound(null, getX(), getY() + 1, getZ(), sound, SoundSource.NEUTRAL, loud, .85F + random.nextFloat() * .2F); }
    private boolean holds() {
        return held != null && held.isAlive() && held.hasEffect(ModEffects.PARALYSIS) && held.position().subtract(getX() + wayX, 0, getZ() + wayZ).horizontalDistance() < HELD;
    }

    // ---- as something in the way

    /** Whether this one is stopped by it. */
    boolean stops(Entity self) {
        if (cage || isRemoved() || self == this || self.level() != level() || entityData.get(FALLS) <= age()) return false;
        Entity on = self.getRootVehicle();
        return on.getId() != maker && self.getId() != maker;
    }
    /** Adds what of it is within there, in the world. */
    void within(AABB there, List<AABB> to) {
        if (!room().intersects(there)) return;
        AABB here = there.move(-getX(), -getY(), -getZ());
        double all = grown(0);
        int was = to.size();
        for (IceSpike one : ice.spikes()) one.within(here, one.grown(all), to);
        for (int i = was; i < to.size(); i++) to.set(i, to.get(i).move(position()));
    }
    /** Whether any of it is in there. */
    boolean meets(AABB there) {
        List<AABB> all = new ArrayList<>();
        within(there, all);
        return !all.isEmpty();
    }

    /** What is in it, since it came up there, is lifted or moved out. */
    private void shove() {
        List<AABB> ice = new ArrayList<>();
        for (Entity one : level().getEntities(this, room(), one -> IceSolid.moves(one) && !(one instanceof Projectile) && !one.isPassenger() && stops(one))) {
            AABB body = one.getBoundingBox();
            ice.clear();
            within(body.deflate(.03), ice);
            if (ice.isEmpty()) continue;
            double top = -1, x = 0, z = 0;
            for (AABB box : ice) {
                top = Math.max(top, box.maxY - body.minY);
                x += body.getCenter().x - box.getCenter().x;
                z += body.getCenter().z - box.getCenter().z;
            }
            if (top <= LIFTS && level().noBlockCollision(one, body.move(0, top, 0))) {
                one.setPos(one.getX(), one.getY() + top + 1e-4, one.getZ());
                if (one.getDeltaMovement().y < 0) one.setDeltaMovement(one.getDeltaMovement().multiply(1, 0, 1));
                one.resetFallDistance();
                continue;
            }
            double far = Math.sqrt(x * x + z * z);
            Vec3 out = far < .01 ? new Vec3(SHOVES, 0, 0) : new Vec3(x / far * SHOVES, 0, z / far * SHOVES);
            if (level().noBlockCollision(one, body.move(out))) one.setPos(one.position().add(out));
        }
    }
    /** Arrows stick in it, and whatever else is thrown breaks on it. */
    private void catches() {
        List<AABB> ice = new ArrayList<>();
        for (Projectile one : level().getEntitiesOfClass(Projectile.class, room().inflate(4), one -> one.isAlive() && !one.noPhysics)) {
            Vec3 from = one.position(), go = one.getDeltaMovement();
            if (go.lengthSqr() < 1e-4 || one instanceof AbstractArrow arrow && ((ArrowAccessor) arrow).merlins_inferno$stuck()) continue;
            ice.clear();
            within(new AABB(from, from.add(go)).inflate(.1), ice);
            if (ice.isEmpty()) continue;
            var met = AABB.clip(ice, from, from.add(go), BlockPos.ZERO);
            Vec3 at = met != null ? met.getLocation() : ice.stream().anyMatch(box -> box.contains(from)) ? from : null;
            if (at == null || level().clip(new ClipContext(from, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, one)).getType() != HitResult.Type.MISS) continue;
            // whoever stands before it is struck first
            if (ProjectileUtil.getEntityHitResult(level(), one, from, at, new AABB(from, at).inflate(1), body -> body.isPickable() && body.isAlive() && one.getOwner() != body) != null) continue;
            if (one instanceof AbstractArrow arrow) {
                arrow.setPos(at.subtract(go.normalize().scale(.05)));
                arrow.setDeltaMovement(Vec3.ZERO);
                ((ArrowAccessor) arrow).merlins_inferno$stick(true);
                ((ArrowAccessor) arrow).merlins_inferno$in(level().getBlockState(arrow.blockPosition()));
                arrow.shakeTime = 7;
                arrow.playSound(SoundEvents.GLASS_HIT, 1, 1.2F);
            } else if (!level().isClientSide) {
                one.setPos(at);
                ((ProjectileAccessor) one).merlins_inferno$strike(new BlockHitResult(at, met == null ? Direction.UP : met.getDirection(), BlockPos.containing(at), false));
            }
        }
    }

    /** It holds no arrow any more. */
    private void drops() {
        for (AbstractArrow arrow : level().getEntitiesOfClass(AbstractArrow.class, room(), one -> ((ArrowAccessor) one).merlins_inferno$stuck() && one.getInBlockState().isAir())) ((ArrowAccessor) arrow).merlins_inferno$in(null);
    }

    // ---- what it does to whom

    private void strike(int age) {
        boolean rising = age <= entityData.get(ENDS);
        double all = grown(0);
        List<AABB> ice = new ArrayList<>();
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, room(), one -> mob.fairGame(one))) {
            if (age - hurt.getOrDefault(victim.getId(), -AGAIN) < AGAIN) continue;
            AABB body = victim.getBoundingBox().inflate(TOUCH).move(position().scale(-1));
            for (IceSpike one : this.ice.spikes()) {
                double up = one.grown(all);
                ice.clear();
                one.within(body, up, ice);
                if (ice.isEmpty()) continue;
                hurt.put(victim.getId(), age);
                if (rising && up < 1 && thrown.add(victim.getId())) rises(victim, one);
                else touched(victim, one, ice.getFirst().getCenter());
                break;
            }
        }
    }
    /** It came up right under them. */
    private void rises(LivingEntity victim, IceSpike one) {
        mob.blown(victim, WyvernTuning.SPIKES, 0);
        double free = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        push(victim, one.dir[0] * free, .75 * free, one.dir[2] * free);
    }
    private void touched(LivingEntity victim, IceSpike one, Vec3 at) {
        if (!mob.blown(victim, WyvernTuning.SPIKE_TOUCH, 0)) return;
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WyvernTuning.SPIKE_SLOWS, 1), mob);
        double free = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        Vec3 out = WyvernEntity.away(at.add(position()), victim.getBoundingBox().getCenter(), new Vec3(-one.dir[0], 0, -one.dir[2]));
        push(victim, out.x * .55 * free, .25 * free, out.z * .55 * free);
    }
    private static void push(LivingEntity victim, double x, double y, double z) {
        victim.push(x, y, z);
        victim.hurtMarked = true;
    }

    // ---- what flies off it, where it is seen

    private void chips() {
        int age = age(), falls = entityData.get(FALLS);
        double all = grown(0), wide = Math.sqrt(Math.max(1, ice.size));
        if (age <= entityData.get(ENDS)) for (IceSpike one : ice.roots()) {
            double up = one.grown(all);
            if (up <= 0 || up >= 1 || random.nextInt(4) > 0) continue;
            double way = random.nextDouble() * Math.PI * 2, fast = (.1 + random.nextDouble() * .15) * wide, far = one.thick * (.3 + .7 * up);
            chip(one, random.nextDouble(), one.at[0] + one.out[0] * .2 + Math.cos(way) * far, one.at[1] + one.out[1] * .2 + .1, one.at[2] + one.out[2] * .2 + Math.sin(way) * far,
                    Math.cos(way) * fast + one.out[0] * .15, .15 + random.nextDouble() * .25, Math.sin(way) * fast + one.out[2] * .15);
        }
        if (age < falls) return;
        for (IceSpike one : ice.roots()) {
            double since = age - falls - one.gone * 20, up = one.grown(all);
            if (since < 0 || since > 22 * wide || up <= 0) continue;
            double[] off = one.down(up);
            int many = 1 + (int) (one.length / 5);
            for (int i = 0; i < many; i++) {
                double s = random.nextDouble();
                double[] at = one.along(s);
                double y = one.at[1] + at[1] + off[1] - one.floor;
                if (y > 0) chip(one, s, one.at[0] + at[0] + off[0] + spread(one), one.floor + Math.max(.1, y * (1 - since / (26 * wide))), one.at[2] + at[2] + off[2] + spread(one), 0, 0, 0);
            }
        }
    }
    private double spread(IceSpike one) { return (random.nextDouble() - .5) * 2 * one.thick; }
    private void chip(IceSpike one, double s, double x, double y, double z, double vx, double vy, double vz) {
        level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, made(s)), getX() + x, getY() + y, getZ() + z, vx, vy, vz);
    }
    /** What it is made of so far along it. */
    private static BlockState made(double s) { return (s > .8 ? Blocks.SNOW_BLOCK : s > .48 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState(); }

    // ---- as things of the world go

    @Override public AABB getBoundingBoxForCulling() { return ice == null ? getBoundingBox() : room(); }
    @Override public boolean shouldRenderAtSqrDistance(double far) { return far < 160 * 160; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean isIgnoringBlockTriggers() { return true; }
    @Override public boolean isAttackable() { return false; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
