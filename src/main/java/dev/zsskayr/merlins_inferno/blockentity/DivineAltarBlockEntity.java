package dev.zsskayr.merlins_inferno.blockentity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import dev.zsskayr.merlins_inferno.Config;
import dev.zsskayr.merlins_inferno.block.SacredAltarBlock;
import dev.zsskayr.merlins_inferno.celestial.CelestialRewardHandler;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Angel;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Outcome;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarSettings;
import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModParticles;

/**
 * The divine altar's heart: it keeps the encounter with the angel it calls, since the angel itself is never saved.
 * <ol>
 *     <li><b>Asleep:</b> the altar is cold (the shared model's cold clip, no glow).</li>
 *     <li><b>Invoked</b> ({@link #invoke}): the halo floats above it, the altar wakes (awaken clip), the ritual plays (activate
 *     clip): light rising, then a silence, then the trumpet, and the angel descends before the altar
 *     ({@link #SPAWN_TICKS} into the ritual). Revelation 8:1-2.</li>
 *     <li><b>The encounter:</b> the angel is leashed to the altar ({@code CelestialBossEntity#keepToAltar}). Every second the
 *     altar checks it is still there, and that its participants (the invoker and whoever hurt the angel) are near and alive.</li>
 *     <li><b>The end</b> ({@link #close}): a victory (the angel fell, and some player had a hand in it) gives the halo back and
 *     rests the altar a full day; a failure (the angel lost to an unload or a restart, the fight abandoned, every participant
 *     dead, an angel dead with no player's hand in it, the altar broken) sends the angel up, gives back the halo and the
 *     offering, and rests it briefly. Either way the altar falls asleep again.</li>
 * </ol>
 * The world's pursuit is never read or written here beyond {@code DivineAltarBlock}'s check that the halo's angel already fell.
 */
public class DivineAltarBlockEntity extends BlockEntity implements CelestialAltarPose {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.celestial_altar.idle");
    private static final RawAnimation ACTIVATE = RawAnimation.begin().thenPlay("animation.celestial_altar.activate");
    private static final RawAnimation COLD = RawAnimation.begin().thenLoop("animation.celestial_altar.cold");
    private static final RawAnimation POWER_DOWN = RawAnimation.begin().thenPlay("animation.celestial_altar.power_down");
    private static final RawAnimation AWAKEN = RawAnimation.begin().thenPlay("animation.celestial_altar.awaken");
    /** The shared model's clip lengths (see {@link SacredAltarBlockEntity}). */
    private static final int IDLE_TICKS = SacredAltarBlockEntity.IDLE_TICKS;
    private static final int ACTIVATE_TICKS = SacredAltarBlockEntity.ACTIVATE_TICKS;
    private static final int SPAWN_TICKS = SacredAltarBlockEntity.SPAWN_TICKS;
    private static final int POWER_DOWN_TICKS = SacredAltarBlockEntity.POWER_DOWN_TICKS;
    private static final int AWAKEN_TICKS = SacredAltarBlockEntity.AWAKEN_TICKS;
    /** The ritual's silence, before the trumpet: no light rises. */
    private static final int SILENCE_FROM = SPAWN_TICKS - 70;
    /** Lets every nearby client learn of a clip before it starts. */
    private static final int LEAD_TICKS = 20;
    private static final int CHECK_INTERVAL = 20;
    /** How long a missing angel is waited for (an entity briefly between chunks) before the encounter is given up. */
    private static final int MISSING_GRACE = 100;
    /** How far from the altar its invoker may be to get the halo straight into their hands. */
    private static final double HAND_OVER_REACH = 48.0;

    /** What the model plays. */
    public enum Clip { COLD, AWAKEN, ACTIVATE, IDLE, POWER_DOWN }

    // --- the encounter (saved) ---
    private long readyAt;
    private boolean awake;
    /** The tick the awaken clip starts on; the ritual follows it, then the idle. */
    private long wakeAt = -1L;
    /** The tick the power-down clip starts on, once the encounter is over. */
    private long sleepAt = -1L;
    private ItemStack halo = ItemStack.EMPTY;
    private ItemStack offering = ItemStack.EMPTY;
    @Nullable
    private Angel angel;
    @Nullable
    private UUID invoker;
    @Nullable
    private UUID angelId;
    private boolean descended;
    private final Set<UUID> participants = new HashSet<>();
    private long lastPresence;

    // --- not saved ---
    private long angelMissingSince = -1L;
    private boolean partsChecked;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private float crossYaw;
    private long crossClock;

    public DivineAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.DIVINE_ALTAR.get(), pos, state);
    }

    public static DivineAltarSettings settings() {
        return Config.divineAltar;
    }

    // --- invocation ---

    /** The altar is calling or fighting an angel, or still powering down from the last. */
    public boolean isBusy(long now) {
        return this.awake || (this.sleepAt >= 0L && now < this.sleepAt + POWER_DOWN_TICKS);
    }

    public long readyAt() {
        return this.readyAt;
    }

    public int remainingMinutes(long now) {
        return (int) Math.max(1L, (this.readyAt - now + 1199L) / 1200L);
    }

    /** The free space the fight needs: the settings' box around the altar, its own footprint aside, holds nothing solid. */
    public boolean roomClear(ServerLevel level) {
        DivineAltarSettings settings = settings();
        int half = settings.clearWidth() / 2;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy < settings.clearHeight(); dy++) {
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    if (dy <= 1 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                        continue; // the altar itself
                    }
                    p.set(this.worldPosition.getX() + dx, this.worldPosition.getY() + dy, this.worldPosition.getZ() + dz);
                    if (!level.isInWorldBounds(p) || !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Starts the ritual: {@code halo} is laid on the altar (and kept by it), {@code offering} was already consumed. */
    public void invoke(ServerLevel level, Angel which, ItemStack halo, ItemStack offering, ServerPlayer player) {
        long now = level.getGameTime();
        this.angel = which;
        this.halo = halo.copyWithCount(1);
        this.offering = offering.copy();
        this.invoker = player.getUUID();
        this.participants.clear();
        this.participants.add(player.getUUID());
        this.angelId = null;
        this.descended = false;
        this.awake = true;
        this.wakeAt = now + LEAD_TICKS;
        this.sleepAt = -1L;
        this.lastPresence = now;
        this.angelMissingSince = -1L;
        level.playSound(null, this.worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.7F);
        this.sync();
    }

    private long activationStart() {
        return this.wakeAt + AWAKEN_TICKS; // the awaken clip ends on the idle's first frame, where the ritual begins
    }

    // --- server tick ---

    public void serverTick(ServerLevel level) {
        if (!this.partsChecked) {
            this.partsChecked = true;
            SacredAltarBlock.placeParts(level, this.worldPosition);
        }
        if (!this.awake) {
            return;
        }
        long now = level.getGameTime();
        long t = now - this.activationStart();
        if (!this.descended) {
            this.ritual(level, t);
            return;
        }
        if (now % CHECK_INTERVAL == 0L) {
            this.watch(level, now);
        }
    }

    private void ritual(ServerLevel level, long t) {
        if (t < 0L) {
            return;
        }
        double cx = this.worldPosition.getX() + 0.5;
        double cy = this.worldPosition.getY() + 1.7;
        double cz = this.worldPosition.getZ() + 0.5;
        if (t < SILENCE_FROM && t % 4L == 0L) {
            level.sendParticles(ModParticles.SANCTIFIED.get(), cx, cy, cz, 1 + (int) (t / 40L), 0.5, 0.6, 0.5, 0.02);
        }
        if (t == SILENCE_FROM) {
            level.playSound(null, this.worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6F, 0.5F);
        }
        if (t >= SPAWN_TICKS) {
            this.descend(level);
        }
    }

    /** The trumpet, and the angel before the altar. */
    private void descend(ServerLevel level) {
        this.descended = true;
        EntityType<? extends CelestialBossEntity> type = this.angel == Angel.GEVRIEL ? ModEntityTypes.GEVRIEL.get() : ModEntityTypes.MIKHAEL.get();
        CelestialBossEntity boss = type.create(level);
        BlockPos ground = boss == null ? null : this.arrivalGround(level, boss);
        if (boss == null || ground == null) {
            this.close(level, Outcome.FAILURE);
            return;
        }
        Direction facing = this.getBlockState().getValue(SacredAltarBlock.FACING);
        boss.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, facing.getOpposite().toYRot(), 0.0F);
        boss.bindToAltar(this.worldPosition, ground);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.MOB_SUMMONED, null);
        if (!level.addFreshEntity(boss)) {
            this.close(level, Outcome.FAILURE);
            return;
        }
        this.angelId = boss.getUUID();
        this.lastPresence = level.getGameTime();
        level.playSound(null, this.worldPosition, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), SoundSource.HOSTILE, 4.0F, 0.8F);
        level.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 6.0, boss.getZ(), 120, 0.3, 4.0, 0.3, 0.02);
        level.sendParticles(ModParticles.SANCTIFIED.get(), boss.getX(), boss.getY() + 1.0, boss.getZ(), 60, 0.8, 1.0, 0.8, 0.1);
        this.sync();
    }

    /** Solid, dry ground before the altar (three blocks out along its facing, then around it) where the angel fits. */
    @Nullable
    private BlockPos arrivalGround(ServerLevel level, CelestialBossEntity boss) {
        Direction facing = this.getBlockState().getValue(SacredAltarBlock.FACING);
        List<BlockPos> tries = new ArrayList<>();
        tries.add(this.worldPosition.relative(facing, 3));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side != facing) {
                tries.add(this.worldPosition.relative(side, 3));
            }
        }
        for (BlockPos column : tries) {
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos feet = column.above(dy);
                BlockPos below = feet.below();
                if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || !level.getFluidState(feet).isEmpty()) {
                    continue;
                }
                boss.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
                if (level.noCollision(boss)) {
                    return feet;
                }
            }
        }
        return null;
    }

    /** Once a second during the fight: is the angel still here, and is anyone still fighting it? */
    private void watch(ServerLevel level, long now) {
        Entity found = this.angelId == null ? null : level.getEntity(this.angelId);
        CelestialBossEntity boss = found instanceof CelestialBossEntity celestial && celestial.isAlive() ? celestial : null;
        if (boss == null) {
            if (this.angelMissingSince < 0L) {
                this.angelMissingSince = now;
            } else if (now - this.angelMissingSince >= MISSING_GRACE) {
                this.close(level, Outcome.FAILURE); // lost to an unload, a restart or a crash
            }
            return;
        }
        this.angelMissingSince = -1L;
        this.participants.addAll(boss.rewardClaimants());

        DivineAltarSettings settings = settings();
        Vec3 centre = Vec3.atCenterOf(this.worldPosition);
        double reach = settings.leashRadius();
        int online = 0;
        int dead = 0;
        boolean present = false;
        for (UUID id : this.participants) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player == null || player.isSpectator()) {
                continue;
            }
            online++;
            if (player.isDeadOrDying()) {
                dead++;
            } else if (player.serverLevel() == level && player.distanceToSqr(centre) <= reach * reach) {
                present = true;
            }
        }
        if (present) {
            this.lastPresence = now;
        }
        if (DivineAltarRules.allFallen(online, dead) || DivineAltarRules.abandoned(this.lastPresence, now, settings)) {
            boss.ascend();
            this.close(level, Outcome.FAILURE);
        }
    }

    /** Called by an altar angel as it dies (see {@code CelestialBossEntity#die}). */
    public static void onAngelDied(ServerLevel level, BlockPos altarPos, CelestialBossEntity boss, boolean rewardsEarned) {
        if (level.isLoaded(altarPos) && level.getBlockEntity(altarPos) instanceof DivineAltarBlockEntity altar
                && boss.getUUID().equals(altar.angelId)) {
            altar.participants.addAll(boss.rewardClaimants());
            altar.close(level, DivineAltarRules.outcome(true, rewardsEarned));
        }
    }

    /** The altar is being broken: an encounter under way fails, and what it holds goes back to the invoker. */
    public void onBroken(ServerLevel level) {
        if (!this.awake) {
            return;
        }
        Entity found = this.angelId == null ? null : level.getEntity(this.angelId);
        if (found instanceof CelestialBossEntity boss && boss.isAlive()) {
            boss.ascend();
        }
        this.close(level, Outcome.FAILURE);
    }

    /** Ends the encounter: the halo (and, after a failure, the offering) back to the invoker; the altar rests, and sleeps. */
    private void close(ServerLevel level, Outcome outcome) {
        if (!this.awake) {
            return;
        }
        List<ItemStack> back = new ArrayList<>();
        back.add(this.halo);
        if (DivineAltarRules.returnsOffering(outcome)) {
            back.add(this.offering);
        }
        if (this.invoker != null) {
            CelestialRewardHandler.handOver(level, this.invoker, back, this.worldPosition, HAND_OVER_REACH);
        }
        long now = level.getGameTime();
        this.readyAt = now + DivineAltarRules.cooldownAfter(outcome, settings());
        this.awake = false;
        this.sleepAt = now + LEAD_TICKS;
        this.halo = ItemStack.EMPTY;
        this.offering = ItemStack.EMPTY;
        this.angel = null;
        this.invoker = null;
        this.angelId = null;
        this.descended = false;
        this.participants.clear();
        this.angelMissingSince = -1L;
        level.playSound(null, this.worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        this.sync();
    }

    // --- the halo on display ---

    /** The halo floating above the altar while it is awake (client and server). */
    public ItemStack displayedHalo() {
        return this.awake ? this.halo : ItemStack.EMPTY;
    }

    private void sync() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    // --- client side: animation (the shared celestial altar model) ---

    public Clip currentClip(double now) {
        if (!this.awake) {
            if (this.sleepAt >= 0L && now >= this.sleepAt && now < this.sleepAt + POWER_DOWN_TICKS) {
                return Clip.POWER_DOWN;
            }
            return this.sleepAt >= 0L && now < this.sleepAt ? Clip.IDLE : Clip.COLD;
        }
        if (now < this.wakeAt) {
            return Clip.COLD;
        }
        if (now < this.activationStart()) {
            return Clip.AWAKEN;
        }
        if (now < this.activationStart() + ACTIVATE_TICKS) {
            return Clip.ACTIVATE;
        }
        return Clip.IDLE;
    }

    private double idlePhaseTicks(double now) {
        double epoch = this.activationStart() + ACTIVATE_TICKS;
        return (((now - epoch) % IDLE_TICKS) + IDLE_TICKS) % IDLE_TICKS;
    }

    @Override
    public double clipSeconds(float partialTick) {
        if (this.level == null) {
            return 0.0;
        }
        double now = this.level.getGameTime() + partialTick;
        return switch (this.currentClip(now)) {
            case AWAKEN -> (now - this.wakeAt) / 20.0;
            case ACTIVATE -> (now - this.activationStart()) / 20.0;
            case POWER_DOWN -> (now - this.sleepAt) / 20.0;
            case COLD -> 0.0;
            case IDLE -> this.idlePhaseTicks(now) / 20.0;
        };
    }

    @Override
    public boolean isInActivation(float partialTick) {
        return this.level != null && this.currentClip(this.level.getGameTime() + partialTick) == Clip.ACTIVATE;
    }

    @Override
    public boolean isAwakeClip(float partialTick) {
        if (this.level == null) {
            return false;
        }
        Clip clip = this.currentClip(this.level.getGameTime() + partialTick);
        return clip == Clip.IDLE || clip == Clip.ACTIVATE;
    }

    /** Dark while it sleeps; lit while it is awake, fading in and out with the awaken and power-down clips. */
    @Override
    public double glowScale(float partialTick) {
        if (this.level == null) {
            return 0.0;
        }
        double now = this.level.getGameTime() + partialTick;
        return switch (this.currentClip(now)) {
            case COLD -> 0.0;
            case AWAKEN -> smooth(((now - this.wakeAt) / 20.0 - 3.4) / 1.0);
            case POWER_DOWN -> 1.0 - smooth((now - this.sleepAt) / 20.0);
            default -> 1.0;
        };
    }

    private static double smooth(double x) {
        x = Math.max(0.0, Math.min(1.0, x));
        return x * x * (3 - 2 * x);
    }

    @Override public float crossYaw() { return this.crossYaw; }
    @Override public void setCrossYaw(float yaw) { this.crossYaw = yaw; }
    @Override public long crossClock() { return this.crossClock; }
    @Override public void setCrossClock(long clock) { this.crossClock = clock; }

    private static class AltarController extends AnimationController<DivineAltarBlockEntity> {
        private boolean idleAligned;

        AltarController(DivineAltarBlockEntity altar) {
            super(altar, "altar", 0, AltarController::animate);
        }

        private static PlayState animate(AnimationState<DivineAltarBlockEntity> state) {
            DivineAltarBlockEntity altar = state.getAnimatable();
            AltarController controller = (AltarController) state.getController();
            if (altar.level == null) {
                return state.setAndContinue(COLD);
            }
            double now = altar.level.getGameTime() + state.getPartialTick();
            Clip clip = altar.currentClip(now);
            if (clip != Clip.IDLE) {
                controller.idleAligned = false;
                return state.setAndContinue(switch (clip) {
                    case AWAKEN -> AWAKEN;
                    case ACTIVATE -> ACTIVATE;
                    case POWER_DOWN -> POWER_DOWN;
                    default -> COLD;
                });
            }
            PlayState play = state.setAndContinue(IDLE);
            if (!controller.idleAligned && controller.getAnimationState() == State.RUNNING && IDLE.equals(controller.getCurrentRawAnimation())) {
                controller.tickOffset = state.getAnimationTick() - altar.idlePhaseTicks(now);
                controller.idleAligned = true;
            }
            return play;
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AltarController(this));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // --- persistence and sync ---

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("ReadyAt", this.readyAt);
        tag.putBoolean("Awake", this.awake);
        tag.putLong("WakeAt", this.wakeAt);
        tag.putLong("SleepAt", this.sleepAt);
        if (!this.halo.isEmpty()) {
            tag.put("Halo", this.halo.save(registries));
        }
        if (!this.offering.isEmpty()) {
            tag.put("Offering", this.offering.save(registries));
        }
        if (this.angel != null) {
            tag.putString("Angel", this.angel.name());
        }
        if (this.invoker != null) {
            tag.putUUID("Invoker", this.invoker);
        }
        if (this.angelId != null) {
            tag.putUUID("AngelId", this.angelId);
        }
        tag.putBoolean("Descended", this.descended);
        ListTag who = new ListTag();
        for (UUID id : this.participants) {
            who.add(NbtUtils.createUUID(id));
        }
        tag.put("Participants", who);
        tag.putLong("LastPresence", this.lastPresence);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.readyAt = tag.getLong("ReadyAt");
        this.awake = tag.getBoolean("Awake");
        this.wakeAt = tag.contains("WakeAt") ? tag.getLong("WakeAt") : -1L;
        this.sleepAt = tag.contains("SleepAt") ? tag.getLong("SleepAt") : -1L;
        this.halo = tag.contains("Halo") ? ItemStack.parse(registries, tag.getCompound("Halo")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        this.offering = tag.contains("Offering") ? ItemStack.parse(registries, tag.getCompound("Offering")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        this.angel = null;
        if (tag.contains("Angel")) {
            try {
                this.angel = Angel.valueOf(tag.getString("Angel"));
            } catch (IllegalArgumentException ignored) {
                this.angel = Angel.MIKHAEL;
            }
        }
        this.invoker = tag.hasUUID("Invoker") ? tag.getUUID("Invoker") : null;
        this.angelId = tag.hasUUID("AngelId") ? tag.getUUID("AngelId") : null;
        this.descended = tag.getBoolean("Descended");
        this.participants.clear();
        for (Tag id : tag.getList("Participants", Tag.TAG_INT_ARRAY)) {
            this.participants.add(NbtUtils.loadUUID(id));
        }
        this.lastPresence = tag.getLong("LastPresence");
    }
}
