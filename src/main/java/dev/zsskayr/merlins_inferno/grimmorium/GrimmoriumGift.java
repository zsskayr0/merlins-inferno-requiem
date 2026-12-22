package dev.zsskayr.merlins_inferno.grimmorium;

import com.mojang.serialization.Codec;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Every player is handed a Grimmorium the first time they join a world, once. A lost one is crafted again.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class GrimmoriumGift {
    public static final AttachmentType<Boolean> GIVEN = AttachmentType.builder(() -> false)
            .serialize(Codec.BOOL)
            .copyOnDeath()
            .build();

    private GrimmoriumGift() {}

    @SubscribeEvent static void register(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_given"), () -> GIVEN);
    }

    @SubscribeEvent static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getData(GIVEN)) return;
        player.setData(GIVEN, true);
        ItemStack book = new ItemStack(ModItems.GRIMMORIUM.get());
        if (!player.getInventory().add(book)) player.drop(book, false);
    }
}
