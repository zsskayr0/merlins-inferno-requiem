package dev.zsskayr.merlins_inferno.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import dev.zsskayr.merlins_inferno.covenant.CovenantOaths;
import dev.zsskayr.merlins_inferno.covenant.Covenants;
import dev.zsskayr.merlins_inferno.registry.ModSounds;

/** Breaks the reader's Covenant, so another Covenant Stone can be sworn. Only read before the stones: anywhere else it does nothing. */
public class ScrollOfForsakenOathItem extends Item {
    public ScrollOfForsakenOathItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.merlins_inferno.scroll_of_forsaken_oath.tooltip").withStyle(ChatFormatting.GRAY));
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
            level.playSound(null, player.blockPosition(), ModSounds.COVENANT_FORSAKE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            CovenantOaths.award(server, "covenant_forsaken");
            player.displayClientMessage(Component.translatable("item.merlins_inferno.scroll_of_forsaken_oath.broken"), true);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
