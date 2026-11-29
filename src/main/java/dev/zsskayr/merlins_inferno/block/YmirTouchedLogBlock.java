package dev.zsskayr.merlins_inferno.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;

import dev.zsskayr.merlins_inferno.registry.ModEnchantments;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * Ymir-Touched Log and Wood: as tough as {@code ModBlocks} makes them, and twice as slow to break unless the tool is an
 * axe with Druid's Touch or a Paragon Axe, the same two tools its loot table asks for (see
 * {@code data/merlins_inferno/loot_table/blocks/ymir_touched_log.json}). Same rule as {@link RowanwoodLogBlock}.
 */
public class YmirTouchedLogBlock extends RotatedPillarBlock {
    private static final float TOUGHNESS_MULTIPLIER_WITHOUT_TOOL = 2.0F;

    public YmirTouchedLogBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness == -1.0F) {
            return 0.0F;
        }
        var tool = player.getMainHandItem();
        if (!tool.is(ModItems.PARAGON_AXE.get()) && ModEnchantments.getDruidsTouchLevel(player.level(), tool) <= 0) {
            hardness *= TOUGHNESS_MULTIPLIER_WITHOUT_TOOL;
        }
        int divisor = EventHooks.doPlayerHarvestCheck(player, state, level, pos) ? 30 : 100;
        return player.getDigSpeed(state, pos) / hardness / divisor;
    }
}
