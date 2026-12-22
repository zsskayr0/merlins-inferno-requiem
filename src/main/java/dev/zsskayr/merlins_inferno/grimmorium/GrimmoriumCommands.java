package dev.zsskayr.merlins_inferno.grimmorium;

import com.mojang.brigadier.arguments.BoolArgumentType;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData;
import dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeTracker;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /grimmorium reveal <players> [true|false]}: opens every published page to them, or closes it again (what they
 * found by playing stays found). Pages of a Circle the world has not reached stay sealed. The audit of what the book
 * lacks is a client command, {@code /grimmorium_audit}, since only the client reads the entries.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class GrimmoriumCommands {
    private GrimmoriumCommands() {}

    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("grimmorium").requires(source -> source.hasPermission(2))
                .then(Commands.literal("reveal").then(Commands.argument("players", EntityArgument.players())
                        .executes(ctx -> reveal(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"), true))
                        .then(Commands.argument("revealed", BoolArgumentType.bool())
                                .executes(ctx -> reveal(ctx.getSource(), EntityArgument.getPlayers(ctx, "players"),
                                        BoolArgumentType.getBool(ctx, "revealed")))))));
    }

    private static int reveal(CommandSourceStack source, Collection<ServerPlayer> players, boolean revealed) {
        for (ServerPlayer player : players) {
            KnowledgeData.reveal(player, revealed);
            KnowledgeTracker.touch(player);
        }
        source.sendSuccess(() -> Component.literal((revealed ? "Opened" : "Closed") + " the Grimmorium for " + players.size()
                + (players.size() == 1 ? " player" : " players")), true);
        return players.size();
    }
}
