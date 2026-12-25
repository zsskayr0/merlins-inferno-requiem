package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** A Boreal's cold, carried in either hand: still water freezes ahead of its bearer's feet, and what hunts them slows as it comes near. */
public final class FrostLantern {
    public static final double SLOWS = 4;
    private static final int WIDE = 2, BEAT = 10;
    private FrostLantern() {}

    public static boolean held(Player player) { return player.isHolding(ModItems.FROST_LANTERN.get()); }

    /** Server, once a tick. */
    static void tick(ServerLevel level, Player player) {
        if (player.isSpectator() || !held(player)) return;
        if (player.onGround() && !player.isPassenger() && player.mayBuild()) freeze(level, player);
        if (player.tickCount % BEAT != 0) return;
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SLOWS), one -> Foes.hostile(player, one) && player.distanceToSqr(one) <= SLOWS * SLOWS)) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3 * BEAT, 1, false, false), player);
            level.sendParticles(ParticleTypes.SNOWFLAKE, foe.getX(), foe.getY(.5), foe.getZ(), 2, foe.getBbWidth() / 3, foe.getBbHeight() / 4, foe.getBbWidth() / 3, .01);
        }
    }
    /** The ice melts by itself, as that of Frost Walker does. */
    private static void freeze(ServerLevel level, Player player) {
        BlockPos under = BlockPos.containing(player.getX(), player.getY() - .5, player.getZ());
        var ice = Blocks.FROSTED_ICE.defaultBlockState();
        for (BlockPos near : BlockPos.betweenClosed(under.offset(-WIDE, 0, -WIDE), under.offset(WIDE, 0, WIDE))) {
            if (near.distSqr(under) > WIDE * WIDE + 1 || !level.isLoaded(near)) continue;
            var was = level.getBlockState(near);
            if (!was.is(Blocks.WATER) || was.getFluidState().getType() != Fluids.WATER || !level.getBlockState(near.above()).isAir()) continue;
            BlockPos at = near.immutable();
            if (!level.mayInteract(player, at) || !level.isUnobstructed(ice, at, CollisionContext.empty())
                    || EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, at), Direction.UP)) continue;
            level.setBlockAndUpdate(at, ice);
        }
    }
}
