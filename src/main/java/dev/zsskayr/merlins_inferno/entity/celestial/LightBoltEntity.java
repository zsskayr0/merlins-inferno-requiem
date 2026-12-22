package dev.zsskayr.merlins_inferno.entity.celestial;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatActor;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatHost;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatRules;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;

/**
 * Light an archangel conjures and looses. It first hangs by its maker, in plain sight, turned on whoever it is meant
 * for; that wait is its warning. Then it flies:
 * <ul>
 *     <li>a <b>blade</b> goes straight at where its prey stood the moment it was loosed, slowly at first and then
 *     faster than the eye likes, so whoever keeps moving is missed;</li>
 *     <li>an <b>orb</b> follows its prey at about the pace of a sprint, but turns wide: it can be led into a wall,
 *     sidestepped at the last moment, or struck out of the air.</li>
 * </ul>
 * Both stop at the first block and never break one. A maker that is staggered, or that starts something else, loses
 * whatever was still hanging.
 */
public class LightBoltEntity extends Projectile {
    public enum Kind { BLADE, ORB }

    public static final double BLADE_SPEED = 1.5, ORB_SPEED = .3, ORB_TURN_DEGREES = 4.5;
    /** A blade leaves at a share of {@link #BLADE_SPEED} and gathers speed every tick, up to a share above it. */
    public static final double BLADE_START = .16, BLADE_QUICKEN = 1.42, BLADE_TOP = 1.5;
    public static final int BLADE_LIFE = 40, ORB_LIFE = 140, ORB_WAKE = 10;
    private static final byte BURST = 3;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(LightBoltEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> HOVER = SynchedEntityData.defineId(LightBoltEntity.class, EntityDataSerializers.INT);
    /** Where it hangs, in its maker's own frame: to the right, up from the feet, ahead. */
    private static final EntityDataAccessor<Vector3f> PERCH = SynchedEntityData.defineId(LightBoltEntity.class, EntityDataSerializers.VECTOR3);

    @Nullable
    private LivingEntity prey;
    private float damage;
    private int cast = -1, flown;

    public LightBoltEntity(EntityType<? extends LightBoltEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /**
     * Conjures one by {@code maker}, hanging at {@code perch} of its body for {@code hover} ticks before it goes for
     * {@code prey} (straight ahead of its maker when there is none).
     */
    public static LightBoltEntity conjure(Mob maker, Kind kind, Vec3 perch, int hover, @Nullable LivingEntity prey, float damage) {
        LightBoltEntity bolt = new LightBoltEntity(ModEntityTypes.LIGHT_BOLT.get(), maker.level());
        bolt.setOwner(maker);
        bolt.entityData.set(KIND, (byte) kind.ordinal());
        bolt.entityData.set(HOVER, Math.max(1, hover));
        bolt.entityData.set(PERCH, new Vector3f((float) perch.x, (float) perch.y, (float) perch.z));
        bolt.prey = prey;
        bolt.damage = damage;
        if (maker instanceof CombatActor actor) bolt.cast = actor.moveSerial();
        bolt.setPos(bolt.perch(maker));
        bolt.face(maker);
        maker.level().addFreshEntity(bolt);
        return bolt;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
        builder.define(HOVER, 0);
        builder.define(PERCH, new Vector3f());
    }

    public Kind kind() {
        return this.entityData.get(KIND) == 1 ? Kind.ORB : Kind.BLADE;
    }

    public boolean hanging() {
        return this.entityData.get(HOVER) > 0;
    }

    private Vec3 perch(Entity maker) {
        Vector3f at = this.entityData.get(PERCH);
        float yaw = (maker instanceof LivingEntity living ? living.yBodyRot : maker.getYRot()) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        return new Vec3(maker.getX() - cos * at.x - sin * at.z, maker.getY() + at.y, maker.getZ() - sin * at.x + cos * at.z);
    }

    /** Turns towards its prey, or the way its maker faces. */
    private void face(Entity maker) {
        Vec3 to = this.prey != null && this.prey.isAlive() ? this.prey.getBoundingBox().getCenter().subtract(position())
                : Vec3.directionFromRotation(0, maker instanceof LivingEntity living ? living.yBodyRot : maker.getYRot());
        point(to);
    }

    private void point(Vec3 along) {
        if (along.lengthSqr() < 1e-6) return;
        setYRot((float) (Mth.atan2(-along.x, along.z) * Mth.RAD_TO_DEG));
        setXRot((float) (-Mth.atan2(along.y, along.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @Override
    public void tick() {
        super.tick();
        Entity maker = getOwner();
        boolean server = !level().isClientSide;
        if (server && (!(maker instanceof Mob mob) || !mob.isAlive())) {
            discard();
            return;
        }
        int hover = this.entityData.get(HOVER);
        if (hover > 0) {
            setDeltaMovement(Vec3.ZERO);
            if (!server) {
                // It hangs on him, not on the last word from the server: no trailing behind as he turns.
                if (maker != null) setPos(perch(maker));
                return;
            }
            // Still his to lose: a stagger, or anything else he starts, lets it go out.
            if (this.cast >= 0 && maker instanceof CombatActor actor && actor.moveSerial() != this.cast) {
                burst();
                return;
            }
            setPos(perch(maker));
            face(maker);
            this.entityData.set(HOVER, hover - 1);
            if (hover == 1) loose(maker);
            return;
        }
        Vec3 velocity = getDeltaMovement();
        if (kind() == Kind.BLADE && velocity.lengthSqr() > 1e-6) {
            // Slow off the perch, then faster and faster: both sides count it the same way, so it never jumps.
            double speed = Math.min(velocity.length() * BLADE_QUICKEN, BLADE_SPEED * BLADE_TOP);
            velocity = velocity.normalize().scale(speed);
            setDeltaMovement(velocity);
        }
        if (server) {
            if (++this.flown > (kind() == Kind.ORB ? ORB_LIFE : BLADE_LIFE)) {
                burst();
                return;
            }
            if (kind() == Kind.ORB) {
                velocity = seek(velocity);
                setDeltaMovement(velocity);
                this.hasImpulse = true;
            }
            if (collide(velocity)) return;
        } else if (velocity.lengthSqr() > 1e-4) {
            level().addParticle(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
        }
        setPos(position().add(velocity));
        point(velocity);
    }

    private void loose(Entity maker) {
        Vec3 from = position();
        Vec3 to = this.prey != null && this.prey.isAlive() ? this.prey.getBoundingBox().getCenter().subtract(from)
                : Vec3.directionFromRotation(0, maker instanceof LivingEntity living ? living.yBodyRot : maker.getYRot());
        if (to.lengthSqr() < 1e-4) to = new Vec3(0, -1, 0);
        boolean orb = kind() == Kind.ORB;
        setDeltaMovement(to.normalize().scale(orb ? ORB_SPEED / 3 : BLADE_SPEED * BLADE_START));
        this.hasImpulse = true;
        level().playSound(null, getX(), getY(), getZ(), orb ? SoundEvents.ALLAY_THROW : SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE,
                orb ? .9f : .7f, orb ? .6f : 1.7f);
    }

    /** An orb's next heading: towards its prey, by no more than its turn, gathering speed as it wakes. */
    private Vec3 seek(Vec3 velocity) {
        double speed = ORB_SPEED * Math.min(1, (this.flown + ORB_WAKE / 3.0) / ORB_WAKE);
        Vec3 heading = velocity.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : velocity.normalize();
        if (this.prey == null || !this.prey.isAlive() || this.prey.level() != level()) return heading.scale(speed);
        Vec3 wish = this.prey.getBoundingBox().getCenter().subtract(position());
        if (wish.lengthSqr() < 1e-4) return heading.scale(speed);
        wish = wish.normalize();
        double angle = Math.acos(Mth.clamp(heading.dot(wish), -1, 1)), most = Math.toRadians(ORB_TURN_DEGREES);
        if (angle <= most) return wish.scale(speed);
        double share = most / angle;
        Vec3 turned = heading.scale(1 - share).add(wish.scale(share));
        // Straight behind it there is no way round to prefer: any side will do.
        if (turned.lengthSqr() < 1e-4) turned = heading.add(0, .1, 0);
        return turned.normalize().scale(speed);
    }

    /** Whether the bolt ended on this tick's path. */
    private boolean collide(Vec3 velocity) {
        Vec3 from = position(), to = from.add(velocity);
        BlockHitResult wall = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
        EntityHitResult struck = ProjectileUtil.getEntityHitResult(level(), this, from, to, getBoundingBox().expandTowards(velocity).inflate(1),
                this::canHitEntity, .25f);
        if (struck != null && struck.getEntity() instanceof LivingEntity victim && getOwner() instanceof Mob maker) {
            CombatRules rules = maker instanceof CombatHost host && host.brain() != null ? host.brain().rules() : null;
            DamageSource source = rules != null ? rules.source(maker, Hit.Kind.CELESTIAL, this) : damageSources().mobProjectile(this, maker);
            victim.hurt(source, rules != null ? rules.damageAgainst(victim, this.damage) : this.damage);
            setPos(struck.getLocation());
            burst();
            return true;
        }
        if (wall.getType() != HitResult.Type.MISS) {
            setPos(wall.getLocation());
            burst();
            return true;
        }
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!(target instanceof LivingEntity living) || !living.isAlive() || target == getOwner() || target.isSpectator()) return false;
        if (getOwner() instanceof Mob maker && maker instanceof CombatHost host && host.brain() != null) return host.brain().rules().canStrike(maker, living);
        return true;
    }

    private void burst() {
        level().broadcastEntityEvent(this, BURST);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, .8f, kind() == Kind.ORB ? .7f : 1.5f);
        discard();
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id != BURST) {
            super.handleEntityEvent(id);
            return;
        }
        int sparks = kind() == Kind.ORB ? 16 : 8;
        for (int i = 0; i < sparks; i++) {
            level().addParticle(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() / 2, getZ(),
                    (this.random.nextDouble() - .5) * .3, (this.random.nextDouble() - .5) * .3, (this.random.nextDouble() - .5) * .3);
        }
    }

    // --- an orb can be struck out of the air ---

    @Override
    public boolean isPickable() {
        return kind() == Kind.ORB && !hanging();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !isPickable() || source.getEntity() == null || source.getEntity() == getOwner()) return false;
        burst();
        return true;
    }

    // --- it is nothing that lasts ---

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }
}
