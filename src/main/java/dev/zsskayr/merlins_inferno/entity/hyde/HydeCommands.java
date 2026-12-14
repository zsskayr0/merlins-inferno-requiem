package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator-only bypass and telemetry. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeCommands {
    private HydeCommands() {}
    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        var spawn = Commands.literal("devspawn").executes(ctx -> spawn(ctx.getSource(), HydePhenotype.BASALT));
        for (HydePhenotype phenotype : HydePhenotype.values()) {
            spawn.then(Commands.literal(phenotype.id()).executes(ctx -> spawn(ctx.getSource(), phenotype)));
        }
        event.getDispatcher().register(Commands.literal("hyde").requires(source -> source.hasPermission(2))
                .then(spawn)
                .then(Commands.literal("status").executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    if (!(player.getVehicle() instanceof HydeEntity hyde)) {
                        ctx.getSource().sendFailure(Component.translatable("command.merlins_inferno.hyde_not_mounted"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                            "Hyde %s | %s | %.2f b/s | traction %.2f | glide %d ticks | membrane %.2f | bond %s | HP %.1f/%.1f",
                            hyde.phenotype().id(), hyde.movementState(), hyde.groundSpeed() * 20, hyde.traction(), hyde.glideTicks(),
                            hyde.getPatagiumOpen(1), hyde.friendship(), hyde.getHealth(), hyde.getMaxHealth())
                            + " | " + hyde.debugStatus()), false);
                    return 1;
                })));
    }

    private static int spawn(CommandSourceStack source, HydePhenotype phenotype) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = source.getLevel();
        var mount = ModEntityTypes.HYDE.get().create(level);
        if (mount == null) return 0;
        var pos = player.position().add(player.getLookAngle().multiply(2.5, 0, 2.5));
        mount.moveTo(pos.x, pos.y, pos.z, player.getYRot(), 0);
        if (!level.noCollision(mount)) {
            source.sendFailure(Component.translatable("command.merlins_inferno.hyde_no_space"));
            return 0;
        }
        mount.setPhenotype(phenotype);
        mount.configureDevelopmentMount(player);
        if (!level.addFreshEntity(mount)) return 0;
        source.sendSuccess(() -> Component.translatable("command.merlins_inferno.hyde_spawned"), false);
        return 1;
    }
}
