package dev.zsskayr.merlins_inferno.item.wyvern;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

/** What a stroke of the Gale Fan does to the land before it. */
final class GaleWorld {
    private GaleWorld() {}

    static void stroke(ServerLevel level, Player player, boolean pull) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        double reach = GaleStroke.REACH;
        for (Entity one : level.getEntities(player, player.getBoundingBox().inflate(reach))) {
            if (!before(one.getBoundingBox().getCenter().subtract(eye), look, reach)) continue;
            if (one instanceof AreaEffectCloud) one.discard();
            else if (one instanceof ItemEntity || one instanceof Boat && !one.isVehicle() || one instanceof AbstractMinecart || one instanceof FallingBlockEntity) {
                Vec3 way = look.scale(pull ? -.8 : .8);
                one.setDeltaMovement(one.getDeltaMovement().add(way.x, Math.max(way.y, .2), way.z));
                one.hurtMarked = true;
            }
        }
        boolean burning = !level.getEntitiesOfClass(EmberPool.class, player.getBoundingBox().inflate(reach),
                pool -> before(pool.position().subtract(eye), look, reach)).isEmpty(), lava = false;
        if (!player.mayBuild()) return;
        BlockPos middle = BlockPos.containing(eye);
        int far = (int) reach;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-far, -3, -far), middle.offset(far, 3, far))) {
            if (!before(Vec3.atCenterOf(pos).subtract(eye), look, reach) || !level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA)) lava = true;
            if (state.isAir() || !level.mayInteract(player, pos)) continue;
            BlockPos at = pos.immutable();
            if (state.is(BlockTags.FIRE)) level.removeBlock(at, false);
            else if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) level.setBlockAndUpdate(at, state.setValue(CampfireBlock.LIT, false));
            else if (state.getBlock() instanceof CropBlock crop) {
                if (crop.isMaxAge(state) && breaks(level, player, at, state)) level.setBlockAndUpdate(at, crop.getStateForAge(0));
            } else if (state.getBlock() instanceof LeavesBlock) {
                // only what grew there: built leaves stay
                if (!state.getValue(LeavesBlock.PERSISTENT) && level.random.nextInt(3) == 0 && breaks(level, player, at, state)) level.destroyBlock(at, false, player);
            } else if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
                    || state.is(BlockTags.FLOWERS) || state.is(Blocks.COBWEB) || state.is(Blocks.SNOW)) {
                if (breaks(level, player, at, state)) level.destroyBlock(at, true, player);
            } else if (state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand()) {
                if (state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)
                    door.setOpen(player, level, state, at, !state.getValue(DoorBlock.OPEN));
            } else if (state.getBlock() instanceof TrapDoorBlock && state.is(BlockTags.WOODEN_TRAPDOORS)) level.setBlockAndUpdate(at, state.cycle(TrapDoorBlock.OPEN));
        }
        // drawn in, flames would come to the bearer: they are only carried off
        if (!pull && (burning || lava) && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) spread(level, player, look);
    }
    private static boolean before(Vec3 to, Vec3 look, double reach) {
        double far = to.length();
        return far <= reach && (far < 2 || to.scale(1 / far).dot(look) > .76);
    }
    private static boolean breaks(ServerLevel level, Player player, BlockPos at, BlockState state) {
        return player instanceof ServerPlayer server && !CommonHooks.fireBlockBreak(level, server.gameMode.getGameModeForPlayer(), server, at, state).isCanceled();
    }
    /** Fire or lava caught in the wind is carried on. */
    private static void spread(ServerLevel level, Player player, Vec3 look) {
        for (int i = 0; i < 6; i++) {
            Vec3 to = player.getEyePosition().add(look.scale(3 + level.random.nextDouble() * 5)).add(level.random.nextGaussian(), -level.random.nextDouble() * 2, level.random.nextGaussian());
            BlockPos at = BlockPos.containing(to);
            if (level.isEmptyBlock(at) && level.mayInteract(player, at) && BaseFireBlock.canBePlacedAt(level, at, player.getDirection()))
                level.setBlockAndUpdate(at, BaseFireBlock.getState(level, at));
        }
    }
}
