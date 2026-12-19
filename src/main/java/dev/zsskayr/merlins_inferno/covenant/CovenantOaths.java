package dev.zsskayr.merlins_inferno.covenant;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.CovenantStoneBlock;
import dev.zsskayr.merlins_inferno.network.CovenantScreenPayload;
import dev.zsskayr.merlins_inferno.network.CovenantSwornPayload;

/**
 * The server's side of swearing at a stone. Touching a stone shows its oath ({@link #show}); nothing is sworn until the player
 * confirms, and the confirmation is checked again from scratch ({@link #swear}): the player alive and near, the block a stone,
 * the stone awake and in its place, the rules allowing it, and no second oath within a second.
 */
public final class CovenantOaths {
    /** How near the stone's middle block the player must be to swear, in blocks. */
    public static final double REACH = 6;
    private static final long COOLDOWN_TICKS = 20;
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private CovenantOaths() {
    }

    /** Grants one of the Covenant's advancements; granting one already held does nothing. */
    public static void award(ServerPlayer player, String path) {
        AdvancementHolder holder = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path));
        if (holder != null) player.getAdvancements().award(holder, "done");
    }

    /** The stone at {@code middle} was touched: tells the player what it says (a line for a sleeping or strayed stone, else the screen). */
    public static void show(ServerPlayer player, CovenantStoneBlock stone, BlockState state, BlockPos middle) {
        CovenantRules.Result result = stone.evaluate(state, player.level(), player);
        switch (result.verdict()) {
            case DORMANT -> player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.dormant"), true);
            case WRONG_PLACE -> player.displayClientMessage(Component.translatable("block.merlins_inferno.covenant_stone.wrong_place"), true);
            default -> PacketDistributor.sendToPlayer(player, new CovenantScreenPayload(middle, stone.route().ordinal(), stone.stoneCircle(state),
                    result.verdict().ordinal(), result.tier()));
        }
    }

    /** The player confirmed the oath of the stone at {@code pos}. Returns whether it was sworn. */
    public static boolean swear(ServerPlayer player, BlockPos pos) {
        if (!player.isAlive() || player.isSpectator()) return false;
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CovenantStoneBlock stone)) return false;
        BlockPos middle = CovenantStoneBlock.middle(state, pos);
        state = stone.refresh(level, middle, level.getBlockState(middle));
        if (!state.is(stone)) return false;
        if (player.distanceToSqr(middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5) > REACH * REACH) return false;
        long now = level.getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS && now >= last) return false;
        CovenantRules.Result result = stone.evaluate(state, level, player);
        if (!result.verdict().grants()) return false;
        LAST.put(player.getUUID(), now);
        boolean deepened = result.verdict() == CovenantRules.Verdict.REAPPLY;
        Covenants.swear(player, stone.route(), result.tier());
        stone.onSworn(level, middle, player, deepened);
        award(player, "covenant_sworn");
        if (result.tier() >= CovenantRules.TIER_III) award(player, "covenant_deepened");
        PacketDistributor.sendToPlayer(player, new CovenantSwornPayload(stone.route().ordinal(), result.tier(), deepened));
        return true;
    }
}
