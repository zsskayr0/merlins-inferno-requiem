package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Stream;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.portal.OblivionDimension;

/**
 * Knows whether a save's Oblivion was made by the generator in use. One made by an earlier generator is never touched by
 * the mod itself: its portals stay shut, so that no new land is grown against the old, until the owner decides with
 * {@code /oblivion renew} (the old dimension is moved, whole, into a backup folder the next time the world opens) or
 * {@code /oblivion keep} (play on, with the seam where old land meets new).
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class OblivionGeneration {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String VERSION = "2", MARK = "merlins_inferno_generation.txt", REQUEST = "merlins_inferno_renew_oblivion";

    private static volatile boolean outdated;

    private OblivionGeneration() {
    }

    /** True when this save's Oblivion comes from an earlier generator and its owner has not decided about it yet. */
    public static boolean outdated() {
        return outdated;
    }

    private static Path root(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT);
    }

    private static Path dimension(MinecraftServer server) {
        return root(server).resolve("dimensions").resolve(Merlins_inferno.MODID).resolve("oblivion");
    }

    private static Path mark(MinecraftServer server) {
        return dimension(server).resolve("data").resolve(MARK);
    }

    /** Before any level opens its files: carries out a renewal its owner asked for. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        Path request = root(server).resolve(REQUEST), old = dimension(server);
        if (!Files.exists(request)) {
            return;
        }
        try {
            if (Files.isDirectory(old)) {
                Path backup = root(server).resolve("oblivion_backups").resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")));
                Files.createDirectories(backup.getParent());
                Files.move(old, backup);
                LOGGER.info("The earlier Oblivion was moved to {}", backup);
            }
            Files.delete(request);
        } catch (IOException e) {
            LOGGER.error("Could not move the earlier Oblivion to a backup; it was left as it is", e);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        outdated = false;
        Path mark = mark(server);
        if (Files.exists(mark)) {
            return;
        }
        if (hasLand(dimension(server).resolve("region"))) {
            outdated = true;
            LOGGER.warn("This world's Oblivion was made by an earlier generator. Nothing was changed; its portals stay shut until "
                    + "/oblivion renew (backs it up and starts anew) or /oblivion keep is used");
            return;
        }
        write(mark);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        outdated = false;
    }

    /** Someone who left the game inside an earlier Oblivion comes back to it: they are told before they explore on. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (outdated && event.getEntity().level().dimension() == OblivionDimension.LEVEL) {
            event.getEntity().displayClientMessage(Component.translatable("message.merlins_inferno.oblivion_outdated"), false);
        }
    }

    private static boolean hasLand(Path region) {
        if (!Files.isDirectory(region)) {
            return false;
        }
        try (Stream<Path> files = Files.list(region)) {
            return files.anyMatch(f -> f.toString().endsWith(".mca") && f.toFile().length() > 0);
        } catch (IOException e) {
            LOGGER.error("Could not look at {}; taking it for an earlier Oblivion", region, e);
            return true;
        }
    }

    private static boolean write(Path mark) {
        try {
            Files.createDirectories(mark.getParent());
            Files.writeString(mark, VERSION);
            return true;
        } catch (IOException e) {
            LOGGER.error("Could not write {}", mark, e);
            return false;
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("oblivion")
                .requires(source -> source.hasPermission(4) || source.getServer() != null && source.getServer().isSingleplayer())
                .then(Commands.literal("renew").executes(OblivionGeneration::renew))
                .then(Commands.literal("keep").executes(OblivionGeneration::keep)));
    }

    private static int renew(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        ServerLevel level = server.getLevel(OblivionDimension.LEVEL);
        if (level != null && !level.players().isEmpty()) {
            context.getSource().sendFailure(Component.translatable("command.merlins_inferno.oblivion.occupied"));
            return 0;
        }
        if (!write(root(server).resolve(REQUEST))) {
            context.getSource().sendFailure(Component.translatable("command.merlins_inferno.oblivion.failed"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("command.merlins_inferno.oblivion.renew"), true);
        return 1;
    }

    private static int keep(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        try {
            Files.deleteIfExists(root(server).resolve(REQUEST));
        } catch (IOException e) {
            LOGGER.error("Could not withdraw the renewal of the Oblivion", e);
            context.getSource().sendFailure(Component.translatable("command.merlins_inferno.oblivion.failed"));
            return 0;
        }
        if (!write(mark(server))) {
            context.getSource().sendFailure(Component.translatable("command.merlins_inferno.oblivion.failed"));
            return 0;
        }
        outdated = false;
        context.getSource().sendSuccess(() -> Component.translatable("command.merlins_inferno.oblivion.keep"), true);
        return 1;
    }
}
