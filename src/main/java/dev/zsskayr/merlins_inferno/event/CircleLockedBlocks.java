package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Blocks in {@link ModTags.Blocks#CIRCLE_3_LOCKED} are bedrock until the world reaches Circle 3, for players and machines alike,
 * and from then on yield only to the tools in {@link ModTags.Items#CIRCLE_3_TOOLS}:
 * <ul>
 *   <li>their hardness reads -1 ({@code BlockStateBaseMixin}), which is what drills, planes, quarries and miners check before
 *       breaking a block (Create, AE2, Mekanism...), and what keeps pistons off;</li>
 *   <li>break speed is zero, so a player's dig never starts, whatever bonus other handlers add;</li>
 *   <li>a break event is cancelled, for machines that dig with a fake player and skip the hardness check, and for tools that
 *       break whole areas or veins at once;</li>
 *   <li>{@code Level.destroyBlock} refuses them ({@code LevelMixin}), for whatever breaks blocks with no player at all.</li>
 * </ul>
 * Explosions and boss griefing are kept out by the blocks' own blast resistance and the wither/dragon immune tags.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CircleLockedBlocks {
    private CircleLockedBlocks() {}

    /** Whether this state is still locked in the world it sits in. Cheap: a tag test first, the Circle only for tagged blocks. */
    public static boolean isLocked(BlockState state, BlockGetter getter) {
        if (!state.is(ModTags.Blocks.CIRCLE_3_LOCKED)) return false;
        int circle;
        if (getter instanceof Level level) {
            circle = level.isClientSide ? ProgressionHelper.clientCircle()
                    : level.getServer() != null ? ProgressionHelper.circle(level.getServer()) : ProgressionHelper.anySideCircle();
        } else {
            circle = ProgressionHelper.anySideCircle();
        }
        return circle < ProgressionHelper.THIRD_CIRCLE;
    }

    /** Whether this player may not break this block now: the Circle first, then what is in the hand. Creative builders are free. */
    public static boolean refuses(BlockState state, Player player) {
        if (!state.is(ModTags.Blocks.CIRCLE_3_LOCKED) || player.isCreative() && !player.isFakePlayer()) return false;
        return isLocked(state, player.level()) || !player.getMainHandItem().is(ModTags.Items.CIRCLE_3_TOOLS);
    }

    /** Last, so no speed bonus (RouteHome, enchantments from other mods) lifts it back above zero. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (refuses(event.getState(), event.getEntity())) {
            event.setNewSpeed(0.0F);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level && refuses(event.getState(), event.getPlayer())) {
            event.setCanceled(true);
        }
    }
}
