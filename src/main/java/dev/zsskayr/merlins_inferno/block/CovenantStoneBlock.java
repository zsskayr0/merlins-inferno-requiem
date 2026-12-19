package dev.zsskayr.merlins_inferno.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import dev.zsskayr.merlins_inferno.covenant.Covenants;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;

/**
 * One of the three Covenant Stones. Dormant until the world reaches its shrine's Circle; then touching it swears the player to its
 * route, or deepens their oath to the shrine's tier (see {@link Covenants}, {@link CovenantRules}). A player sworn to another route
 * must first break the oath with a Scroll of Forsaken Oath, read before the stones.
 */
public class CovenantStoneBlock extends Block {
    private final Route route;

    public CovenantStoneBlock(Route route, Properties properties) {
        super(properties);
        this.route = route;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        CovenantRules.Result result = evaluate(state, level, server);
        switch (result.verdict()) {
            case DORMANT -> { player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.dormant"), true); return InteractionResult.CONSUME; }
            case WRONG_PLACE -> { player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.wrong_place"), true); return InteractionResult.CONSUME; }
            case ALREADY -> { player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.already"), true); return InteractionResult.CONSUME; }
            case BOUND -> { player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.bound"), true); return InteractionResult.CONSUME; }
            default -> { }
        }
        Covenants.swear(server, route, result.tier());
        level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 0.7F);
        ((ServerLevel) level).sendParticles(particle(), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, 0.4, 0.6, 0.4, 0.05);
        player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.sworn." + route.id), true);
        return InteractionResult.CONSUME;
    }

    /** The Circle of the shrine this stone belongs to. */
    public int stoneCircle(BlockState state) {
        return ProgressionHelper.SECOND_CIRCLE;
    }

    public Route route() {
        return route;
    }

    /** What touching this stone would do for this player, all from server-side state. */
    public CovenantRules.Result evaluate(BlockState state, Level level, ServerPlayer player) {
        Route sworn = Covenants.get(player);
        int circle = stoneCircle(state);
        boolean rightPlace = circle < ProgressionHelper.THIRD_CIRCLE || level.dimension().equals(Covenants.thirdCircleHome(route));
        return CovenantRules.evaluate(sworn != null, sworn == route, Covenants.tier(player), circle, ProgressionHelper.circle(player), rightPlace);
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
