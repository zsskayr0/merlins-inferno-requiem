package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** On an upgraded piece, what it was upgraded with and how many of those the player wears. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class UpgradeTooltip {
    private UpgradeTooltip() {}

    @SubscribeEvent static void tooltip(ItemTooltipEvent event) {
        ArmorUpgrade upgrade = ArmorUpgrade.of(event.getItemStack());
        var player = Minecraft.getInstance().player;
        if (upgrade == null || player == null) return;
        event.getToolTip().add(1, Component.translatable("tooltip.merlins_inferno.upgrade", upgrade.material().title(), ArmorUpgrade.worn(player, upgrade.material())).withStyle(ChatFormatting.GRAY));
    }
}
