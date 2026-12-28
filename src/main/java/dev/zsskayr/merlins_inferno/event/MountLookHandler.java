package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.item.CollectorsLensItem;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The page of a mount that is wild or somebody else's opens as one's own does, crouching and with an empty hand, once they can read its blood; and a lens in hand is used on any. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class MountLookHandler {
    private MountLookHandler() { }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void looks(PlayerInteractEvent.EntityInteract event) {
        Entity hit = event.getTarget() instanceof PartEntity<?> part ? part.getParent() : event.getTarget();
        if (event.getHand() == InteractionHand.MAIN_HAND && hit instanceof CreatureMount mount && event.getItemStack().is(ModItems.COLLECTORS_LENS.get())) {
            if (event.getEntity() instanceof ServerPlayer player) CollectorsLensItem.look(player, mount, event.getItemStack());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty() || !(event.getEntity() instanceof ServerPlayer player)
                || !player.isSecondaryUseActive() || !(hit instanceof CreatureMount mount) || mount.mayRide(player) || !CreatureProfileMenu.look(player, mount)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
