package dev.zsskayr.merlins_inferno.entity.creature;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** For testing: /mountbond get and add, on the mount ridden or else the nearest tamed one within 16 blocks. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class BondCommands {
    private BondCommands() {}

    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mountbond").requires(source -> source.hasPermission(2))
                .then(Commands.literal("get").executes(ctx -> on(ctx.getSource(), one -> {})))
                .then(Commands.literal("add").then(Commands.argument("points", DoubleArgumentType.doubleArg(-100, 100))
                        .executes(ctx -> on(ctx.getSource(), one -> one.bond().add(DoubleArgumentType.getDouble(ctx, "points")))))));
    }
    /** The mount a command is about: the one ridden, or else the nearest tamed one within 16 blocks; null when there is none. */
    public static CreatureMount meant(CommandSourceStack source) {
        var by = source.getEntity();
        CreatureMount one = by != null && by.getVehicle() instanceof CreatureMount ridden ? ridden
                : source.getLevel().getEntitiesOfClass(CreatureMount.class, new net.minecraft.world.phys.AABB(source.getPosition(), source.getPosition()).inflate(16), CreatureMount::owned)
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(source.getPosition()))).orElse(null);
        return one != null && one.owned() ? one : null;
    }
    private static int on(CommandSourceStack source, Consumer<CreatureMount> does) {
        CreatureMount one = meant(source);
        if (one == null) {
            source.sendFailure(Component.literal("No tamed mount ridden or within 16 blocks."));
            return 0;
        }
        does.accept(one);
        var bond = one.bond();
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "%s | %s | %.2f of 100 points | %d %% to the next | manner %s%s", one.getDisplayName().getString(), bond.friendship(),
                bond.points(), one.bondProgress(), bond.manner() == null ? "none yet" : bond.manner(), one.favourite() ? " | favourite" : "")), false);
        return 1;
    }
}
