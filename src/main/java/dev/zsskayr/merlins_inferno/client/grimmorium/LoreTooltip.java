package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.grimmorium.LoreReading;
import dev.zsskayr.merlins_inferno.item.LoreFragmentItem;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** A faint line on a Lore Fragment the reader has already read. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class LoreTooltip {
    /** Darker than the fragment's own subtitle, so it reads as an aside. */
    private static final int FAINT = 0x4a4540;

    private LoreTooltip() {}

    @SubscribeEvent static void tooltip(ItemTooltipEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null || !(event.getItemStack().getItem() instanceof LoreFragmentItem fragment)) return;
        if (LoreReading.hasRead(player, fragment))
            event.getToolTip().add(Component.translatable("item.merlins_inferno.lore_fragment.read").withStyle(s -> s.withColor(FAINT).withItalic(true)));
    }
}
