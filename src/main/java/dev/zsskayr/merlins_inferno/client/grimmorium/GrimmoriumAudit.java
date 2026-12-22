package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * {@code /grimmorium_audit}: what the book does not cover yet. The mod's items no entry covers, its creatures with no
 * page in the Bestiary, and the entries held back (draft, hidden). A summary goes to the chat, the whole list to
 * {@code <game>/merlins_inferno/grimmorium/audit.txt}.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class GrimmoriumAudit {
    private GrimmoriumAudit() {}

    @SubscribeEvent static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("grimmorium_audit").executes(ctx -> run()));
    }

    private static int run() {
        String mod = Merlins_inferno.MODID;
        Set<ResourceLocation> covered = new HashSet<>(), creatures = new HashSet<>();
        List<String> held = new ArrayList<>();
        for (Entry e : EntryRegistry.all()) {
            if (e.status() != Entry.Status.PUBLISHED) held.add(e.id() + " (" + e.status().name().toLowerCase() + ")");
            covered.addAll(e.items());
            if (e.discover().kind() == Entry.Discover.Kind.ENTITY) creatures.addAll(e.discover().ids());
        }
        List<String> items = new ArrayList<>(), mobs = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet())
            if (id.getNamespace().equals(mod) && !covered.contains(id)) items.add(id.toString());
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id.getNamespace().equals(mod) && type.getCategory() != MobCategory.MISC && !creatures.contains(id)) mobs.add(id.toString());
        }
        items.sort(null);
        mobs.sort(null);
        held.sort(null);

        Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("merlins_inferno/grimmorium/audit.txt");
        List<String> lines = new ArrayList<>();
        lines.add("# Items with no entry (" + items.size() + ")");
        lines.addAll(items);
        lines.add("");
        lines.add("# Creatures with no Bestiary page (" + mobs.size() + ")");
        lines.addAll(mobs);
        lines.add("");
        lines.add("# Entries held back (" + held.size() + ")");
        lines.addAll(held);
        String where;
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);
            where = file.toString();
        } catch (IOException e) {
            where = "(could not write the file: " + e.getMessage() + ")";
        }
        var chat = Minecraft.getInstance().gui.getChat();
        chat.addMessage(Component.literal("Grimmorium audit: " + EntryRegistry.all().size() + " entries").withStyle(ChatFormatting.GOLD));
        chat.addMessage(Component.literal(items.size() + " items with no entry, " + mobs.size() + " creatures with no page, "
                + held.size() + " entries held back"));
        chat.addMessage(Component.literal(where).withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
