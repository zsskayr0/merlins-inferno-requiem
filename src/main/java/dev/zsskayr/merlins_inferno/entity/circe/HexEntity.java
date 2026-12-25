package dev.zsskayr.merlins_inferno.entity.circe;

import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.effect.HexedEffect;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Circe's spell in the air: a knot of violet light that flies straight and slowly enough to step out of its way. */
public class HexEntity extends Projectile {
    /** Blocks a tick: 9 m/s. */
    public static final double SPEED = .45;
    private static final int LIFE = 70;
    private static final float DAMAGE = 3;
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(.62F, .25F, .80F), 1.1F), PALE = new DustParticleOptions(new Vector3f(.93F, .74F, 1F), .7F);

    public HexEntity(EntityType<? extends HexEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static void loose(CirceEntity by, Vec3 from, Vec3 along) {
        if (along.lengthSqr() < 1e-6) return;
        HexEntity hex = new HexEntity(ModEntityTypes.CIRCE_HEX.get(), by.level());
        hex.setOwner(by);
        hex.setPos(from);
        hex.setDeltaMovement(along.normalize().scale(SPEED));
        by.level().addFreshEntity(hex);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        Vec3 pace = getDeltaMovement();
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                double a = (this.tickCount + i / 4.0) * 1.3, r = .16;
                Vec3 at = position().add(pace.scale(i / 4.0)).add(Math.cos(a) * r, .15 + Math.sin(a) * r, Math.sin(a * .7) * r);
                level().addParticle(i % 2 == 0 ? VIOLET : PALE, at.x, at.y, at.z, 0, 0, 0);
            }
            if (this.tickCount % 3 == 0) level().addParticle(ParticleTypes.WITCH, getX(), getY() + .15, getZ(), 0, 0, 0);
        } else {
            if (this.tickCount > LIFE) { fade(); return; }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) hitTargetOrDeflectSelf(hit);
            if (isRemoved()) return;
        }
        setPos(position().add(getDeltaMovement()));
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && !(target instanceof CirceEntity) && !(target instanceof GroveBeast);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (hit.getEntity() instanceof LivingEntity victim) {
            if (victim.hasEffect(ModEffects.DRUIDIC_TRANCE)) {
                playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.3F); // it finds nothing to hold on to
            } else {
                victim.hurt(damageSources().indirectMagic(this, getOwner()), DAMAGE);
                if (victim.isAlive()) HexedEffect.hex(victim, getOwner() == null ? this : getOwner());
            }
        }
        fade();
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        fade();
    }

    private void fade() {
        if (level() instanceof ServerLevel world) {
            world.sendParticles(VIOLET, getX(), getY() + .15, getZ(), 18, .25, .25, .25, .02);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, getSoundSource(), .7F, 1.5F);
        }
        discard();
    }

    @Override public boolean shouldBeSaved() { return false; }
}
