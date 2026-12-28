package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.recipe.ScaleRecipe;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** What a scale, a scute, fur or a pelt keeps of its animal: the names of its colours. On an upgraded piece, those of its upgrade, what that is of and how many of those the player wears. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class UpgradeTooltip {
    private UpgradeTooltip() {}

    /** Of a scale from before they kept colours, none. */
    static List<String> names(ItemStack stack) {
        if (ArmorUpgrade.of(stack) instanceof ArmorUpgrade upgrade) return upgrade.names();
        if (stack.is(ModItems.KRANDAL_SCUTE.get())) return stack.getOrDefault(ModDataComponents.SCUTE_COLOURS.get(), ScuteColours.PLAIN).names();
        if (stack.is(ModItems.HYDE_FUR.get()) || stack.is(ModItems.HYDE_PELT.get())) return List.of(stack.getOrDefault(ModDataComponents.FUR_COLOURS.get(), FurColours.PLAIN).name());
        return stack.is(ScaleRecipe.SCALES) && stack.get(ModDataComponents.SCALE_COLOURS.get()) instanceof ScaleColours scale ? scale.names() : List.of();
    }

    @SubscribeEvent static void tooltip(ItemTooltipEvent event) {
        List<String> names = names(event.getItemStack());
        if (!names.isEmpty()) event.getToolTip().add(1, ComponentUtils.formatList(names, Component.literal(" · "), Component::translatable).copy().withStyle(ChatFormatting.GRAY));
        ArmorUpgrade upgrade = ArmorUpgrade.of(event.getItemStack());
        var player = Minecraft.getInstance().player;
        if (upgrade == null || player == null) return;
        event.getToolTip().add(1, Component.translatable("tooltip.merlins_inferno.upgrade", upgrade.material().title(), ArmorUpgrade.worn(player, upgrade.material())).withStyle(ChatFormatting.GRAY));
    }
}
