package dev.zsskayr.merlins_inferno.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.covenant.Covenants;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;

/**
 * One of the three Covenant Stones. Dormant in Circle 1; from Circle 2 on, touching it swears the player to its route
 * (see {@link Covenants}). A player already sworn must first break the oath with a Scroll of Forsaken Oath.
 */
public class CovenantStoneBlock extends Block {
    private final Route route;

    public CovenantStoneBlock(Route route, Properties properties) {
        super(properties);
        this.route = route;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!ProgressionHelper.hasReached(player, ProgressionHelper.SECOND_CIRCLE)) {
            player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.dormant"), true);
            return InteractionResult.CONSUME;
        }
        Route sworn = Covenants.get(player);
        if (sworn == route) {
            player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.already"), true);
            return InteractionResult.CONSUME;
        }
        if (sworn != null) {
            player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.bound"), true);
            return InteractionResult.CONSUME;
        }
        Covenants.set(player, route);
        level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 0.7F);
        ((ServerLevel) level).sendParticles(particle(), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.4, 0.6, 0.4, 0.05);
        player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.sworn." + route.id), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (ProgressionHelper.clientCircle() < ProgressionHelper.SECOND_CIRCLE || random.nextInt(3) != 0) return;
        level.addParticle(particle(), pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
    }

    private ParticleOptions particle() {
        return switch (route) {
            case INFERNAL -> ParticleTypes.SOUL_FIRE_FLAME;
            case MUNDANE -> ParticleTypes.HAPPY_VILLAGER;
            case ANGELICAL -> ParticleTypes.END_ROD;
        };
    }
}
