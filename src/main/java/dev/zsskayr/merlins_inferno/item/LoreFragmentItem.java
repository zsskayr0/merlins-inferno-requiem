package dev.zsskayr.merlins_inferno.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Infernal Lore Fragment: optional collectible dropped (50%) by each infernal boss. Using it opens a
 * read-only page whose title is the item name and whose passage lives in the lang key "<item key>.text". Reading
 * one notes it in {@link dev.zsskayr.merlins_inferno.grimmorium.LoreReading}, for the Grimmorium's Lore chapter.
 */
public class LoreFragmentItem extends Item {
    public LoreFragmentItem(Properties properties) {
        super(properties.stacksTo(16).rarity(Rarity.UNCOMMON));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            dev.zsskayr.merlins_inferno.client.LoreFragmentScreen.open(stack);
        } else if (player instanceof net.minecraft.server.level.ServerPlayer reader) {
            dev.zsskayr.merlins_inferno.grimmorium.LoreReading.markRead(reader, this);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.merlins_inferno.lore_fragment.subtitle").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
