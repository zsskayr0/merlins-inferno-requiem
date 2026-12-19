package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Grimmorium: the reader's own sheet and the mod's guide in one book. The server reads the world first and sends
 * the sheet with it, which opens the book on the client (see {@link GrimmoriumNetwork}); the book itself computes
 * nothing.
 */
public class GrimmoriumItem extends Item {
    public GrimmoriumItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer reader) GrimmoriumNetwork.open(reader);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
