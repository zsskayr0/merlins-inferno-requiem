package dev.zsskayr.merlins_inferno.entity.wyvern.spring;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** {@code /verdant spring [radius]}: spring where an operator stands, as fast as a held breath brings it. Never needed to play. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class SpringCommands {
    private static final List<Run> RUNS = new ArrayList<>();

    private SpringCommands() {}

    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("verdant").requires(s -> s.hasPermission(2))
                .then(Commands.literal("spring").executes(c -> spring(c.getSource(), (int) SpringGrowth.WIDEST))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(4, (int) SpringGrowth.WIDEST)).executes(c -> spring(c.getSource(), IntegerArgumentType.getInteger(c, "radius"))))));
    }
    private static int spring(CommandSourceStack source, int wide) {
        WorldGround ground = new WorldGround(source.getLevel(), source.getEntity(), source.getPlayer());
        if (!ground.allowed()) {
            source.sendFailure(Component.literal("mobGriefing is off here, so nothing may grow"));
            return 0;
        }
        RUNS.add(new Run(source, ground, new SpringGrowth(ground, BlockPos.containing(source.getPosition()), wide, source.getLevel().random.nextLong()), wide * 1.15));
        return 1;
    }
    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        for (Iterator<Run> all = RUNS.iterator(); all.hasNext(); ) if (all.next().over()) all.remove();
    }
    @SubscribeEvent static void stopped(ServerStoppedEvent event) { RUNS.clear(); }

    private static final class Run {
        final CommandSourceStack source;
        final WorldGround ground;
        final SpringGrowth growth;
        final double creeps;
        double reach = SpringGrowth.START;
        int blocks, still;
        long slowest;

        Run(CommandSourceStack source, WorldGround ground, SpringGrowth growth, double creeps) {
            this.source = source;
            this.ground = ground;
            this.growth = growth;
            this.creeps = creeps;
        }
        boolean over() {
            long from = System.nanoTime();
            int now = ground.allowed() ? growth.grow(reach = Math.min(creeps, reach + SpringGrowth.QUICK / 20), SpringGrowth.PACE) : 0;
            slowest = Math.max(slowest, System.nanoTime() - from);
            blocks += now;
            still = reach < creeps || now > 0 ? 0 : still + 1;
            if (!growth.done() && still < 20) return false;
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Spring: %d blocks, slowest tick %.1f ms", blocks, slowest / 1e6)), false);
            return true;
        }
    }
}
