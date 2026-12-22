package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import java.util.Comparator;
import java.util.List;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;

/**
 * Operator tools (permission level 2) for any boss on the combat engine; each acts on the nearest one within 64 blocks.
 * Plain English and unlocalised, like the mod's other debug commands.
 * <pre>
 * /combat status                 the move, the phase, poise, pressure and the last choice weighed
 * /combat move &lt;name&gt;            the next move, whatever the director would have chosen
 * /combat phase &lt;1-3&gt;            the phase, without touching health
 * /combat dummy &lt;true|false&gt;    a dummy never chooses or chains by itself: it only does what it is told
 * /combat pause &lt;true|false&gt;    holds the fight's time still
 * /combat step [ticks]           walks a paused fight forward
 * /combat poise &lt;value&gt;          sets the poise left
 * /combat overlay &lt;true|false&gt;  shows you the volumes that hurt and a status line
 * /combat trace &lt;true|false&gt;    tells you every choice and why
 * </pre>
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CombatCommands {
    private CombatCommands() {
    }

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("combat").requires(source -> source.hasPermission(2))
                .then(Commands.literal("status").executes(CombatCommands::status))
                .then(Commands.literal("move").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((context, builder) -> {
                            CombatBrain brain = nearest(context);
                            return brain == null ? builder.buildFuture()
                                    : SharedSuggestionProvider.suggest(brain.moves().all().stream().map(move -> move.name), builder);
                        })
                        .executes(CombatCommands::move)))
                .then(Commands.literal("phase").then(Commands.argument("phase", IntegerArgumentType.integer(1, 3)).executes(context -> with(context, brain -> {
                    brain.forcePhase(IntegerArgumentType.getInteger(context, "phase"));
                    return "Phase " + brain.phase() + ".";
                }))))
                .then(Commands.literal("dummy").then(Commands.argument("on", BoolArgumentType.bool()).executes(context -> with(context, brain -> {
                    brain.debug().dummy(BoolArgumentType.getBool(context, "on"));
                    return "Dummy " + brain.debug().dummy() + ".";
                }))))
                .then(Commands.literal("pause").then(Commands.argument("on", BoolArgumentType.bool()).executes(context -> with(context, brain -> {
                    brain.debug().pause(BoolArgumentType.getBool(context, "on"));
                    return "Paused " + brain.debug().paused() + ".";
                }))))
                .then(Commands.literal("step").executes(context -> step(context, 1))
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 200))
                                .executes(context -> step(context, IntegerArgumentType.getInteger(context, "ticks")))))
                .then(Commands.literal("poise").then(Commands.argument("value", IntegerArgumentType.integer(0, 180)).executes(context -> with(context, brain -> {
                    brain.poise().set(IntegerArgumentType.getInteger(context, "value"));
                    return "Poise " + Math.round(brain.poise().value()) + "/" + Math.round(brain.poise().capacity()) + ".";
                }))))
                .then(Commands.literal("overlay").then(Commands.argument("on", BoolArgumentType.bool()).executes(context -> watch(context, true))))
                .then(Commands.literal("trace").then(Commands.argument("on", BoolArgumentType.bool()).executes(context -> watch(context, false)))));
    }

    private interface Action {
        String run(CombatBrain brain);
    }

    private static void say(CommandContext<CommandSourceStack> context, String line) {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
    }

    private static CombatBrain nearest(CommandContext<CommandSourceStack> context) {
        Vec3 at = context.getSource().getPosition();
        List<Mob> near = context.getSource().getLevel().getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(64),
                mob -> mob.isAlive() && mob instanceof CombatHost host && host.brain() != null);
        return near.stream().min(Comparator.comparingDouble(mob -> mob.distanceToSqr(at))).map(mob -> ((CombatHost) mob).brain()).orElse(null);
    }

    private static int with(CommandContext<CommandSourceStack> context, Action action) {
        CombatBrain brain = nearest(context);
        if (brain == null) {
            say(context, "No boss on the combat engine within 64 blocks.");
            return 0;
        }
        say(context, action.run(brain));
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CombatBrain brain = nearest(context);
        if (brain == null) {
            say(context, "No boss on the combat engine within 64 blocks.");
            return 0;
        }
        say(context, brain.boss().getName().getString() + " " + Math.round(brain.boss().getHealth()) + "/" + Math.round(brain.boss().getMaxHealth()));
        for (String line : brain.report(context.getSource().getLevel().getGameTime())) say(context, line);
        return 1;
    }

    private static int move(CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "name");
        return with(context, brain -> {
            MoveDef move = brain.moves().find(name);
            if (move == null || !brain.force(name)) return "No move called " + name + ".";
            return "Next: " + move.name + " (" + move.end + " ticks, lock " + move.lock + ").";
        });
    }

    private static int step(CommandContext<CommandSourceStack> context, int ticks) {
        return with(context, brain -> {
            brain.debug().step(ticks);
            return "Stepping " + ticks + ".";
        });
    }

    private static int watch(CommandContext<CommandSourceStack> context, boolean overlay) {
        boolean on = BoolArgumentType.getBool(context, "on");
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            say(context, "Only a player can watch.");
            return 0;
        }
        return with(context, brain -> {
            if (overlay) brain.debug().overlay(player, on);
            else brain.debug().trace(player, on);
            return (overlay ? "Overlay " : "Trace ") + on + ".";
        });
    }
}
