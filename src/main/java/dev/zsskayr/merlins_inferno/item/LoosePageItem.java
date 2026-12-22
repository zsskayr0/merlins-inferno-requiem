package dev.zsskayr.merlins_inferno.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A page torn from someone's Grimmorium. Read, it fills in one entry the reader has not written yet, chosen at random among
 * those of the world's Circle and the ones before it. The book's entries live on the client, so the client chooses and
 * tells the server which ({@code GrimmoriumNetwork.ReadPage}); the server takes the page and keeps what was learned.
 */
public class LoosePageItem extends Item {
    public LoosePageItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.merlins_inferno.loose_page.tooltip").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide && !dev.zsskayr.merlins_inferno.client.grimmorium.LoosePage.read(hand))
            return InteractionResultHolder.fail(stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
