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
 * A scrap of someone's Grimmorium. Read, it gives part of one entry the reader has not written, chosen at random among those
 * of the world's Circle and the ones before it; what it does not hold stays struck through or torn away, and {@link #NOTES}
 * notes of the same entry make its page whole. The client chooses and shows the scrap ({@code GrimmoriumNetwork.ReadNote}).
 */
public class TornNoteItem extends Item {
    /** Notes of the same entry that make its page whole. */
    public static final int NOTES = 3;

    public TornNoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.merlins_inferno.torn_note.tooltip").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide && !dev.zsskayr.merlins_inferno.client.grimmorium.TornNote.read(hand))
            return InteractionResultHolder.fail(stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
