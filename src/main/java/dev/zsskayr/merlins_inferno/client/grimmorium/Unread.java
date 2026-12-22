package dev.zsskayr.merlins_inferno.client.grimmorium;

import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.grimmorium.knowledge.Knowledge;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * The pages found but not yet opened, marked with a red dot on their bookmark and in the index. Kept on this computer
 * alone, one file per world or server, as the pages opened. The first time a world is seen, everything already found
 * counts as read, so an old world does not open on a book full of dots.
 */
public final class Unread {
    private static final Logger LOG = LogUtils.getLogger();
    private static Set<String> opened;
    private static Path file;

    private Unread() {}

    /** The knowledge arrived; the first arrival in a world reads its file, or starts one. */
    static void arrived(Knowledge knowledge) {
        if (opened != null) return;
        file = file();
        opened = new HashSet<>();
        if (file != null && Files.exists(file)) {
            try {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) if (!line.isBlank()) opened.add(line.trim());
            } catch (IOException e) {
                LOG.warn("Grimmorium: could not read {}: {}", file, e.getMessage());
            }
        } else {
            for (Entry e : EntryRegistry.shown()) if (Known.found(e)) opened.add(e.id().toString());
            save();
        }
    }

    static void forget() {
        opened = null;
        file = null;
    }

    public static boolean unread(Entry e) {
        return opened != null && Known.found(e) && !Known.sealed(e) && !opened.contains(e.id().toString());
    }

    /** Whether any page of a chapter waits to be read. */
    public static boolean unread(Entry.Chapter chapter) {
        if (opened == null) return false;
        for (Entry e : EntryRegistry.shown()) if (e.chapter() == chapter && Known.listed(e) && unread(e)) return true;
        return false;
    }

    public static void open(ResourceLocation id) {
        if (opened != null && opened.add(id.toString())) save();
    }

    private static void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, opened, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Grimmorium: could not write {}: {}", file, e.getMessage());
        }
    }

    /** {@code <game>/merlins_inferno/grimmorium/<world or server>.txt}. */
    private static Path file() {
        var mc = Minecraft.getInstance();
        String name;
        if (mc.getSingleplayerServer() != null) name = "world_" + mc.getSingleplayerServer().getWorldData().getLevelName();
        else if (mc.getCurrentServer() != null) name = "server_" + mc.getCurrentServer().ip;
        else return null;
        name = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return mc.gameDirectory.toPath().resolve("merlins_inferno/grimmorium/" + name + ".txt");
    }
}
