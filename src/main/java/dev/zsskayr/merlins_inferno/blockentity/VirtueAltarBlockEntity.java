package dev.zsskayr.merlins_inferno.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import dev.zsskayr.merlins_inferno.block.SacredAltarBlock;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModParticles;

/**
 * The Virtue Altar's heart: it is always awake (it plays the celestial altar's idle clip forever, with no ritual), and every
 * half second it feeds the {@link GraciousHaloItem Gracious Halos} of the players standing close to it, slowly.
 * It keeps no state of its own, so nothing is saved or synced.
 */
public class VirtueAltarBlockEntity extends BlockEntity implements CelestialAltarPose {
    /** How close (blocks, from the crystal) a player must be for their halos to be fed. */
    public static final double RADIUS = 10.0;
    /** How often the altar feeds, in ticks; each pulse gives {@link GraciousHaloItem#ALTAR_RECHARGE_PER_TICK} times this. */
    private static final int PULSE_TICKS = 10;
    /** The idle clip's length (9.6 s): the model and the glow are both pinned to the game clock so every client shows the same moment. */
    private static final int IDLE_TICKS = 192;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.celestial_altar.idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Not saved: the parts are re-checked once each time the altar loads. */
    private boolean partsChecked;
    /** Client only: where the cross looks (see {@link CelestialAltarPose}). */
    private float crossYaw;
    private long crossClock;

    public VirtueAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.VIRTUE_ALTAR.get(), pos, state);
    }

    /** Run by the altar block's ticker on the server. */
    public void serverTick(ServerLevel level) {
        if (!this.partsChecked) {
            // an altar whose parts were lost to a half-generated chunk, or placed by a command, gets them back (free cells only)
            this.partsChecked = true;
            SacredAltarBlock.placeParts(level, this.worldPosition);
        }
        if (level.getGameTime() % PULSE_TICKS != 0L) {
            return;
        }
        double cx = this.worldPosition.getX() + 0.5;
        double cy = this.worldPosition.getY() + 1.7;
        double cz = this.worldPosition.getZ() + 0.5;
        AABB range = new AABB(cx, cy, cz, cx, cy, cz).inflate(RADIUS);
        for (Player player : level.getEntitiesOfClass(Player.class, range, p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(cx, cy, cz) <= RADIUS * RADIUS)) {
            boolean fed = GraciousHaloItem.recharge(player, (int) Math.round(GraciousHaloItem.ALTAR_RECHARGE_PER_TICK * PULSE_TICKS));
            if (fed && level.getGameTime() % (PULSE_TICKS * 2L) == 0L) {
                level.sendParticles(ModParticles.SANCTIFIED.get(), player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.35, 0.5, 0.35, 0.01);
            }
        }
    }

    // --- client side: animation (the shared celestial altar model, always idle) ---

    private double idlePhaseTicks(double now) {
        return ((now % IDLE_TICKS) + IDLE_TICKS) % IDLE_TICKS;
    }

    @Override
    public double clipSeconds(float partialTick) {
        return this.level == null ? 0.0 : this.idlePhaseTicks(this.level.getGameTime() + partialTick) / 20.0;
    }

    @Override public boolean isInActivation(float partialTick) { return false; }
    @Override public boolean isAwakeClip(float partialTick) { return true; }
    @Override public double glowScale(float partialTick) { return 1.0; }
    @Override public float crossYaw() { return this.crossYaw; }
    @Override public void setCrossYaw(float yaw) { this.crossYaw = yaw; }
    @Override public long crossClock() { return this.crossClock; }
    @Override public void setCrossClock(long clock) { this.crossClock = clock; }

    /** The idle clip, pinned once to the game clock (see {@link #IDLE_TICKS}). */
    private static class IdleController extends AnimationController<VirtueAltarBlockEntity> {
        private boolean aligned;

        IdleController(VirtueAltarBlockEntity altar) {
            super(altar, "altar", 0, IdleController::animate);
        }

        private static PlayState animate(AnimationState<VirtueAltarBlockEntity> state) {
            PlayState play = state.setAndContinue(IDLE);
            IdleController controller = (IdleController) state.getController();
            VirtueAltarBlockEntity altar = state.getAnimatable();
            if (!controller.aligned && altar.level != null && controller.getAnimationState() == State.RUNNING
                    && IDLE.equals(controller.getCurrentRawAnimation())) {
                controller.tickOffset = state.getAnimationTick() - altar.idlePhaseTicks(altar.level.getGameTime() + state.getPartialTick());
                controller.aligned = true;
            }
            return play;
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new IdleController(this));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
