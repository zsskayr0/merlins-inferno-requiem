package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastEdits;
import dev.zsskayr.merlins_inferno.network.BeastSheetPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Creative tool: rewrites a Hyde, a Krandal or a wyvern. Nothing in the world gives one. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class BeastEditorItem extends Item {
    public BeastEditorItem(Properties properties) { super(properties); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.AQUA));
    }

    // Before mobInteract can mount it, feed it or open anything else.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getItemStack().getItem() instanceof BeastEditorItem editor)) return;
        var target = event.getTarget() instanceof PartEntity<?> part ? part.getParent() : event.getTarget();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isCreative()) player.displayClientMessage(Component.translatable(editor.getDescriptionId() + ".creative"), true);
        else if (!(target instanceof CreatureMount beast)) player.displayClientMessage(Component.translatable(editor.getDescriptionId() + ".unsupported"), true);
        else if (BeastEdits.may(player, beast)) PacketDistributor.sendToPlayer(player, BeastSheetPayload.of(beast, -1, player));
    }
}
