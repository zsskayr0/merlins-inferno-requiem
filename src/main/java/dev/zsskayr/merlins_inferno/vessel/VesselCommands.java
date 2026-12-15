package dev.zsskayr.merlins_inferno.vessel;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator tools for when something has gone wrong. Nothing here deletes a record. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class VesselCommands {
    private VesselCommands() {}

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("soulvessel").requires(source -> source.hasPermission(2))
                .then(Commands.literal("list").executes(VesselCommands::list))
                .then(Commands.literal("check").executes(VesselCommands::check))
                .then(Commands.literal("recover").then(creature().executes(context -> recover(context, false))
                        .then(Commands.argument("force", BoolArgumentType.bool())
                                .executes(context -> recover(context, BoolArgumentType.getBool(context, "force")))))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, UUID> creature() {
        return Commands.argument("creature", UuidArgument.uuid()).suggests((context, builder) -> {
            try {
                return SharedSuggestionProvider.suggest(
                        CreatureVessels.ledger(context.getSource().getServer()).creatures().stream().map(UUID::toString), builder);
            } catch (IOException unreadable) {
                return builder.buildFuture();
            }
        });
    }

    private static void say(CommandContext<CommandSourceStack> context, Component line) {
        context.getSource().sendSuccess(() -> line, false);
    }

    private static Component describe(CommandContext<CommandSourceStack> context, VesselLedger ledger, UUID id) {
        try {
            var entry = ledger.get(id);
            var server = context.getSource().getServer();
            var profile = server.getProfileCache() == null ? null : server.getProfileCache().get(entry.owner()).orElse(null);
            boolean loaded = CreatureVessels.loaded(server, id) != null;
            String text = entry.state() + (entry.unconfirmed() ? " (unconfirmed)" : "") + " seal " + entry.seal() + " | "
                    + entry.label() + " | " + (profile == null ? entry.owner() : profile.getName())
                    + (entry.place().isEmpty() ? "" : " | last set down at " + entry.place()) + (loaded ? " | loaded" : "");
            return Component.literal(text + " ").append(copyable(id));
        } catch (IOException unreadable) {
            return Component.literal("UNREADABLE: " + unreadable.getMessage() + " ").append(copyable(id));
        }
    }

    private static Component copyable(UUID id) {
        return Component.literal("[" + id.toString().substring(0, 8) + "]").withStyle(style -> style.withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, id.toString())));
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        var ledger = CreatureVessels.ledger(context.getSource().getServer());
        try {
            var all = ledger.creatures();
            say(context, Component.literal(all.size() + " Soul Vessel record(s)"));
            for (UUID id : all) say(context, describe(context, ledger, id));
            return all.size();
        } catch (IOException failure) {
            context.getSource().sendFailure(Component.literal(failure.toString()));
            return 0;
        }
    }

    /** Only the records that need a look: unreadable, lost to a crash, or stored while also standing in the world. */
    private static int check(CommandContext<CommandSourceStack> context) {
        var server = context.getSource().getServer();
        var ledger = CreatureVessels.ledger(server);
        int problems = 0;
        try {
            for (UUID id : ledger.creatures()) {
                boolean wrong;
                try {
                    var entry = ledger.get(id);
                    wrong = ledger.lost(entry)
                            || entry.state() == VesselLedger.State.STORED && CreatureVessels.loaded(server, id) != null;
                } catch (IOException unreadable) {
                    wrong = true;
                }
                if (wrong) {
                    problems++;
                    say(context, describe(context, ledger, id));
                }
            }
        } catch (IOException failure) {
            context.getSource().sendFailure(Component.literal(failure.toString()));
        }
        say(context, Component.literal(problems == 0 ? "Soul Vessel records are consistent." : problems + " record(s) to look at."));
        return problems;
    }

    /**
     * Gives the owner a vessel that holds the creature again; older vessels for it go hollow. A creature that was out
     * in the world, or that died, needs "true": what comes out is the creature as it was when last stored.
     */
    private static int recover(CommandContext<CommandSourceStack> context, boolean force) {
        var source = context.getSource();
        var server = source.getServer();
        var ledger = CreatureVessels.ledger(server);
        UUID id = UuidArgument.getUuid(context, "creature");
        try {
            var entry = ledger.get(id);
            if (entry == null) return fail(source, "No record for " + id);
            var owner = server.getPlayerList().getPlayer(entry.owner());
            if (owner == null) return fail(source, "The owner has to be online.");
            if (CreatureVessels.loaded(server, id) != null) return fail(source, "The creature is loaded in the world right now.");
            if (entry.state() != VesselLedger.State.STORED && !force) {
                return fail(source, "It is " + entry.state() + ", not stored. It may only be in an unloaded area. "
                        + "Run again with 'true' to bring back the last stored state and discard the other copy.");
            }
            var picture = SoulContents.CODEC.parse(owner.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    entry.summary()).getOrThrow();
            ItemStack vessel = new ItemStack(ModItems.SOUL_VESSEL.get());
            vessel.set(ModDataComponents.SOUL_CONTENTS.get(), picture.withTicket(ledger.recover(id)));
            owner.getInventory().placeItemBackInInventory(vessel);
            say(context, Component.literal("Recovered into a Soul Vessel for " + owner.getGameProfile().getName()));
            return 1;
        } catch (IOException | IllegalStateException failure) {
            return fail(source, failure.getMessage());
        }
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
