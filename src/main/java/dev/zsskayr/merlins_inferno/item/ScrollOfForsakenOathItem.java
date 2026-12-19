package dev.zsskayr.merlins_inferno.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import dev.zsskayr.merlins_inferno.covenant.Covenants;

/** Breaks the reader's Covenant, so another Covenant Stone can be sworn. Only read before the stones: anywhere else it does nothing. */
public class ScrollOfForsakenOathItem extends Item {
    public ScrollOfForsakenOathItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Covenants.get(player) == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("item.merlins_inferno.scroll_of_forsaken_oath.none"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!Covenants.nearShrine(level, player.blockPosition())) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("item.merlins_inferno.scroll_of_forsaken_oath.far"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (player instanceof ServerPlayer server) {
            Covenants.forsake(server);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.6F);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 0.8F);
            player.displayClientMessage(Component.translatable("item.merlins_inferno.scroll_of_forsaken_oath.broken"), true);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
