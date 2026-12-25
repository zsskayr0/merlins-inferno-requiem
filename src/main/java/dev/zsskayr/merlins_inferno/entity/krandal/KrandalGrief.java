package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * What the roll, and the roll key held in lava, do to the blocks in its way: it breaks through them, from its own feet up,
 * so it never digs the ground out from under itself; diving, it goes down through what is under its nose. The mod's config, the world's rules and land claims are all obeyed.
 */
final class KrandalGrief {
    /** How far ahead and to each side of its middle it breaks, in blocks on a body of scale 1. */
    private static final double FRONT = 5.8, HALF_WIDE = 1.5;
    /** Blocks it breaks in one tick at most, and those of them that are heard. */
    private static final int BROKEN = 96, HEARD = 4;

    private KrandalGrief() {}

    /** Its pace and lift are what it is about to move by, in blocks a tick: it reaches that much further. */
    static void plough(KrandalEntity mob, double pace, double lift) {
        if (!Config.krandalRollGriefing || !(mob.level() instanceof ServerLevel level)) return;
        Player rider = mob.rider();
        if (!EventHooks.canEntityGrief(level, mob) || rider != null && !rider.mayBuild()) return;
        double size = mob.getScale(), front = FRONT * size + Math.max(0, pace), half = HALF_WIDE * size;
        float yaw = mob.getYRot() * Mth.DEG_TO_RAD;
        double alongX = -Mth.sin(yaw), alongZ = Mth.cos(yaw);
        Vec3 from = mob.position(), to = from.add(alongX * front, 0, alongZ * front);
        int low = Mth.floor(mob.getY() + .1 + Math.min(0, lift)), high = Mth.floor(mob.getY() + KrandalTuning.HEIGHT * size - .1 + Math.max(0, lift));
        LivingEntity by = rider == null ? mob : rider;
        int broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(Math.min(from.x, to.x) - half), low, Mth.floor(Math.min(from.z, to.z) - half),
                Mth.floor(Math.max(from.x, to.x) + half), Math.max(low, high), Mth.floor(Math.max(from.z, to.z) + half))) {
            double x = pos.getX() + .5 - from.x, z = pos.getZ() + .5 - from.z;
            double ahead = x * alongX + z * alongZ, aside = x * alongZ - z * alongX;
            if (ahead < 0 || ahead > front || Math.abs(aside) > half || !level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!breaks(mob, level, pos, state) || rider != null && !level.mayInteract(rider, pos)) continue;
            BlockPos at = pos.immutable();
            if (!EventHooks.onEntityDestroyBlock(mob, at, state)) continue;
            boolean drop = Config.krandalRollDrops;
            if (broken < HEARD) level.destroyBlock(at, drop, by);
            else { // the same without its sound: a whole wall at once is loud enough
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + .5, at.getY() + .5, at.getZ() + .5, 4, .3, .3, .3, .1);
                if (drop) Block.dropResources(state, level, at, null, by, ItemStack.EMPTY);
                level.setBlock(at, state.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
            }
            if (++broken >= BROKEN) return;
        }
    }

    /** Nothing that holds things or has a mind of its own, nothing unbreakable, and nothing harder than the config lets it. */
    private static boolean breaks(KrandalEntity mob, ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock || state.hasBlockEntity()) return false;
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness <= Config.krandalRollMaxHardness && state.canEntityDestroy(level, pos, mob);
    }
}
