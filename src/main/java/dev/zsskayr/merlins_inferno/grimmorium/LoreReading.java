package dev.zsskayr.merlins_inferno.grimmorium;

import com.mojang.serialization.Codec;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Lore Fragments a player has read, in the order read. Written by the server when a fragment is opened, kept through
 * death, and synced to its owner alone so the Grimmorium's Lore chapter and the item's tooltip can read it.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class LoreReading {
    public static final AttachmentType<List<String>> READ = AttachmentType.<List<String>>builder(() -> List.of())
            .serialize(Codec.STRING.listOf())
            .copyOnDeath()
            .sync((holder, to) -> holder == to, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()))
            .build();

    private LoreReading() {}

    @SubscribeEvent static void register(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "lore_read"), () -> READ);
    }

    public static List<String> read(Player player) { return player.getData(READ); }

    public static boolean hasRead(Player player, Item fragment) {
        return read(player).contains(BuiltInRegistries.ITEM.getKey(fragment).toString());
    }

    /** Notes a fragment as read; reading it again changes nothing. */
    public static void markRead(ServerPlayer player, Item fragment) {
        String id = BuiltInRegistries.ITEM.getKey(fragment).toString();
        List<String> read = read(player);
        if (read.contains(id)) return;
        List<String> more = new ArrayList<>(read);
        more.add(id);
        player.setData(READ, List.copyOf(more));
    }
}
