package dev.zsskayr.merlins_inferno.celestial;

import java.util.Map;
import java.util.UUID;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;

/**
 * Operator tools (permission level 2) for the Sin Counter and the celestial pursuit. Plain English, unlocalised, like the
 * mod's other debug commands; nothing here is part of play.
 * <pre>
 * /celestial status                      the whole world state
 * /celestial sins add &lt;player&gt; &lt;amount&gt;   sins in that player's name (may switch the pursuit on)
 * /celestial sins clear                  count and shares to 0 (an enabled pursuit stays enabled)
 * /celestial evaluate [days]             runs that many daily rolls now, as if that many days had passed
 * /celestial manifest &lt;player&gt;          sends the current angel to that player now (only a spot is required)
 * /celestial end                         interrupts the current manifestation, as an escape would (pending again, cooldown)
 * /celestial reset                       the world back to before its first sin
 * </pre>
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CelestialCommands {
    private CelestialCommands() {
    }

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("celestial").requires(source -> source.hasPermission(2))
                .then(Commands.literal("status").executes(CelestialCommands::status))
                .then(Commands.literal("sins")
                        .then(Commands.literal("add").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(CelestialCommands::addSins))))
                        .then(Commands.literal("clear").executes(CelestialCommands::clearSins)))
                .then(Commands.literal("evaluate").executes(context -> evaluate(context, 1))
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 365))
                                .executes(context -> evaluate(context, IntegerArgumentType.getInteger(context, "days")))))
                .then(Commands.literal("manifest").then(Commands.argument("player", EntityArgument.player()).executes(CelestialCommands::manifest)))
                .then(Commands.literal("end").executes(CelestialCommands::end))
                .then(Commands.literal("defeat")
                        .then(Commands.literal("gevriel").executes(context -> defeat(context, CelestialStage.GEVRIEL)))
                        .then(Commands.literal("mikhael").executes(context -> defeat(context, CelestialStage.MIKHAEL))))
                .then(Commands.literal("reset").executes(CelestialCommands::reset)));
    }

    private static void say(CommandContext<CommandSourceStack> context, String line) {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        CelestialPursuit p = SinCounterData.get(server).pursuit();
        PursuitSettings settings = CelestialPursuitHandler.settings();
        say(context, "Circle open: " + CelestialPursuitHandler.isOpen(server) + " | enabled: " + p.enabled()
                + " | sins: " + p.sins() + "/" + settings.sinThreshold());
        say(context, "Current target: " + p.stage().getSerializedName() + " | days since reset: " + p.quietDays()
                + " | today's chance: " + Math.round(p.currentChance(settings) * 1000.0) / 10.0 + "%");
        say(context, "Today: " + CelestialPursuitHandler.today(server) + " | last evaluated: "
                + (p.lastEvaluatedDay() == CelestialPursuit.NEVER ? "never" : p.lastEvaluatedDay()));
        long now = server.overworld().getGameTime();
        say(context, "Pending: " + p.pending() + (p.pending() ? " (since " + p.pendingSince() + (p.retryAfter() > now
                ? ", cooldown " + (p.retryAfter() - now) + " ticks left" : "") + ")" : "")
                + " | hunter: " + p.hunter().map(id -> id + (CelestialPursuitHandler.findHunter(server, id) != null ? " (loaded)" : " (not found)")).orElse("none")
                + " | hunted: " + p.hunted().map(id -> name(server, id)).orElse("none"));
        say(context, "Defeated: Gevri'el " + p.gevrielDefeated() + ", Mikha'el " + p.mikhaelDefeated());
        RewardEscrow<net.minecraft.world.item.ItemStack> escrow = SinCounterData.get(server).escrow();
        if (!escrow.isEmpty()) {
            for (RewardEscrow.Parcel<net.minecraft.world.item.ItemStack> parcel : escrow.parcels()) {
                say(context, "Rewards in custody: " + parcel.rewards().size() + " stacks for "
                        + String.join(", ", parcel.claimants().stream().map(id -> name(server, id)).toList()));
            }
        }
        StringBuilder shares = new StringBuilder("Sinners:");
        for (Map.Entry<UUID, Integer> entry : p.contributions().entrySet()) {
            shares.append(' ').append(name(server, entry.getKey())).append('=').append(entry.getValue());
        }
        say(context, p.contributions().isEmpty() ? "Sinners: none" : shares.toString());
        return 1;
    }

    private static String name(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        return server.getProfileCache() == null ? id.toString()
                : server.getProfileCache().get(id).map(profile -> profile.getName()).orElse(id.toString());
    }

    private static int addSins(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        int amount = IntegerArgumentType.getInteger(context, "amount");
        CelestialPursuitHandler.addSins(context.getSource().getServer(), player, amount);
        CelestialPursuit p = SinCounterData.get(context.getSource().getServer()).pursuit();
        say(context, "Added " + amount + " sins for " + player.getGameProfile().getName() + ". World: " + p.sins()
                + ", enabled: " + p.enabled() + (CelestialPursuitHandler.isOpen(context.getSource().getServer()) ? "" : " (world is below Circle II: the pursuit stays dormant)"));
        return amount;
    }

    private static int clearSins(CommandContext<CommandSourceStack> context) {
        SinCounterData data = SinCounterData.get(context.getSource().getServer());
        data.pursuit().clearSins();
        data.changed();
        say(context, "Sins cleared. Enabled stays " + data.pursuit().enabled() + ".");
        return 1;
    }

    private static int evaluate(CommandContext<CommandSourceStack> context, int days) {
        MinecraftServer server = context.getSource().getServer();
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit p = data.pursuit();
        PursuitSettings settings = CelestialPursuitHandler.settings();
        long day = Math.max(CelestialPursuitHandler.today(server), p.lastEvaluatedDay() == CelestialPursuit.NEVER ? 0L : p.lastEvaluatedDay());
        long now = server.overworld().getGameTime();
        for (int i = 0; i < days; i++) {
            day++;
            double chance = p.currentChance(settings);
            double roll = server.overworld().random.nextDouble();
            CelestialPursuit.DayResult result = p.evaluateDay(day, roll, now, settings);
            say(context, "Day " + day + ": chance " + Math.round(chance * 1000.0) / 10.0 + "%, roll "
                    + Math.round(roll * 1000.0) / 10.0 + " -> " + result);
            if (result == CelestialPursuit.DayResult.MANIFEST || result == CelestialPursuit.DayResult.DISABLED
                    || result == CelestialPursuit.DayResult.DONE) {
                break;
            }
        }
        data.changed();
        return 1;
    }

    private static int manifest(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        MinecraftServer server = context.getSource().getServer();
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit p = data.pursuit();
        if (!p.stage().isNamed()) {
            context.getSource().sendFailure(Component.literal("Both named angels have fallen in this world."));
            return 0;
        }
        if (p.hunter().isPresent()) {
            context.getSource().sendFailure(Component.literal("An angel is already out; /celestial end first."));
            return 0;
        }
        p.forcePending(server.overworld().getGameTime());
        data.changed();
        CelestialBossEntity angel = CelestialPursuitHandler.tryManifest(server, player);
        if (angel == null) {
            context.getSource().sendFailure(Component.literal("No fair spot near " + player.getGameProfile().getName()
                    + "; the manifestation stays pending."));
            return 0;
        }
        say(context, angel.getName().getString() + " descended at " + angel.blockPosition().toShortString() + ".");
        return 1;
    }

    /** Playtesting aid: records the angel's defeat as if the pursuit had won it (unlocking its halo at the divine altar). */
    private static int defeat(CommandContext<CommandSourceStack> context, CelestialStage which) {
        MinecraftServer server = context.getSource().getServer();
        SinCounterData data = SinCounterData.get(server);
        if (data.pursuit().hunter().isPresent()) {
            context.getSource().sendFailure(Component.literal("An angel is already out; /celestial end first."));
            return 0;
        }
        data.pursuit().onDefeated(which);
        data.changed();
        say(context, which.name() + " recorded as defeated. Stage now: " + data.pursuit().stage());
        return 1;
    }

    private static int end(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit p = data.pursuit();
        CelestialBossEntity hunter = CelestialPursuitHandler.findHunter(server, p.hunter().orElse(null));
        boolean had = p.interruptHunt(server.overworld().getGameTime(), CelestialPursuitHandler.settings().retryCooldownTicks());
        data.changed();
        if (hunter != null) {
            hunter.ascend();
        }
        say(context, had ? "Manifestation interrupted: the angel is pending again (cooldown " + CelestialPursuitHandler.settings().retryCooldownTicks() + " ticks)."
                : "No manifestation was under way.");
        return had ? 1 : 0;
    }

    private static int reset(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        SinCounterData data = SinCounterData.get(server);
        CelestialBossEntity hunter = CelestialPursuitHandler.findHunter(server, data.pursuit().hunter().orElse(null));
        data.pursuit().reset();
        data.changed();
        if (hunter != null) {
            hunter.ascend();
        }
        say(context, "Celestial progression reset for this world.");
        return 1;
    }
}
