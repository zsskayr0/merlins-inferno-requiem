package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.network.VineStatePayload;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A vine to swing by. The swing itself is its bearer's own machine's (client.wyvern.VineSwing); here it fetches, picks and
 * pulls levers from afar, and keeps count of its vigor while somebody hangs by it. It has no upgrade.
 */
public class VerdantVineItem extends CharmItem {
    public static final double REACH = 24, REACH_GREEN = 32;
    private static final float SWING = .1F, PULL = 12;
    private static final String ANCHOR = "merlins_inferno_vine";

    public VerdantVineItem(Properties properties) { super(properties); }

    @Override public WyvernSpecies species() { return WyvernSpecies.VERDANT; }
    @Override public boolean upgrades() { return false; }

    @Override protected void passes(ItemStack stack, Level level, Entity bearer, long ticks) {
        if (bearer.getPersistentData().contains(ANCHOR)) return;
        var at = bearer.blockPosition();
        float rate = level.isRainingAt(at.above()) || CharmEnv.amidGreen(level, at) || CharmEnv.onSoil(level, at) ? 1 : .4F;
        set(stack, state(stack).fill() + rate * ticks, 0);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!tempered(stack)) return InteractionResultHolder.pass(stack);
        player.getCooldowns().addCooldown(this, 6);
        if (level.isClientSide) dev.zsskayr.merlins_inferno.client.wyvern.VineSwing.thrown(player, stack);
        else fetch((ServerLevel) level, (ServerPlayer) player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
    /** Whatever loose or small is at the end of the vine comes of it. */
    private static void fetch(ServerLevel level, ServerPlayer player) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VINE_THROW.get(), SoundSource.PLAYERS, .7F, 1);
        Vec3 eye = player.getEyePosition();
        var hit = CharmAim.block(player, REACH, ClipContext.Fluid.NONE);
        boolean pulled = false;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(eye, hit.getLocation()).inflate(1.5))) {
            if (item.getBoundingBox().inflate(.6).clip(eye, hit.getLocation().add(player.getLookAngle())).isEmpty()) continue;
            item.setDeltaMovement(player.position().add(0, 1, 0).subtract(item.position()).scale(.16).add(0, .15, 0));
            item.hurtMarked = true;
            item.setNoPickUpDelay();
            pulled = true;
        }
        if (hit.getType() == HitResult.Type.BLOCK && player.mayBuild()) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (level.mayInteract(player, pos)) {
                if (state.getBlock() instanceof LeverBlock || state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof SweetBerryBushBlock || state.getBlock() instanceof CaveVines) {
                    pulled |= state.useWithoutItem(level, player, hit).consumesAction();
                } else if (state.getDestroySpeed(level, pos) == 0 && !state.isAir()
                        && !CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled()) {
                    level.destroyBlock(pos, true, player);
                    pulled = true;
                }
            }
        }
        if (pulled) level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VINE_PULL.get(), SoundSource.PLAYERS, .7F, 1);
    }

    private static ItemStack in(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof VerdantVineItem && tempered(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }
    /** Server: their machine has caught hold of something, or starts to pull itself to it. */
    public static void latch(ServerPlayer player, Vec3 anchor, boolean pull) {
        ItemStack stack = in(player);
        if (stack.isEmpty() || anchor.distanceToSqr(player.getEyePosition()) > (REACH_GREEN + 4) * (REACH_GREEN + 4)
                || pull && !spend(player, stack, PULL)) {
            release(player);
            return;
        }
        var data = player.getPersistentData();
        data.putDouble(ANCHOR, anchor.x);
        data.putDouble(ANCHOR + "y", anchor.y);
        data.putDouble(ANCHOR + "z", anchor.z);
        player.level().playSound(null, anchor.x, anchor.y, anchor.z, (pull ? ModSounds.VINE_PULL : ModSounds.VINE_LATCH).get(), SoundSource.PLAYERS, .8F, 1);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new VineStatePayload(player.getId(), true, anchor.x, anchor.y, anchor.z));
    }
    public static void release(ServerPlayer player) {
        var data = player.getPersistentData();
        if (data.contains(ANCHOR)) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VINE_RELEASE.get(), SoundSource.PLAYERS, .6F, 1);
        data.remove(ANCHOR);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new VineStatePayload(player.getId(), false, 0, 0, 0));
    }
    private static final String FALLS = "merlins_inferno_vine_falls";
    /** Server, each tick. */
    static void hanging(ServerPlayer player) {
        if (!player.getPersistentData().contains(ANCHOR)) return;
        ItemStack stack = in(player);
        if (stack.isEmpty() || !spend(player, stack, SWING)) {
            release(player);
            return;
        }
        player.resetFallDistance();
        // hanging still is not flying
        ((dev.zsskayr.merlins_inferno.mixin.ServerConnectionAccessor) player.connection).merlins_inferno$setAboveGroundTicks(0);
        // the air is heard as it goes through the bottom of the swing
        Vec3 pace = player.getKnownMovement();
        var data = player.getPersistentData();
        if (pace.y < -.08) data.putBoolean(FALLS, true);
        else if (pace.y > -.02 && data.getBoolean(FALLS)) {
            data.remove(FALLS);
            double fast = pace.horizontalDistance();
            if (fast > .2) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VINE_SWING.get(), SoundSource.PLAYERS, (float) Math.min(.9, .3 + fast * .6), 1);
        }
    }
}
