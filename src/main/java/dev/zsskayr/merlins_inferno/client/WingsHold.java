package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip;
import dev.zsskayr.merlins_inferno.item.WingsCruise;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/** The use button held with an empty hand in a glide holds the wings open (WingsCruise). With something in reach it is still the button to use that. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WingsHold {
    private static boolean holding;
    static { WingsCruise.held = player -> holding && player == Minecraft.getInstance().player; }

    private WingsHold() {}

    @SubscribeEvent static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        boolean may = player != null && mc.screen == null && mc.options.keyUse.isDown() && player.isFallFlying() && !player.isSpectator() && !player.isUsingItem()
                && player.getMainHandItem().isEmpty() && idle(player.getOffhandItem()) && WingsItem.usesModWings(player);
        holding = holds(holding, may, mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS);
        if (!holding) {
            WingsCruise.along = Double.MAX_VALUE;
            return;
        }
        // those who follow are cruised with here too
        if (player.tickCount % 5 == 0) WingsCruise.along = WyvernTrip.along(player) / 20;
    }
    /** It begins with nothing in reach, and goes on whatever comes by. */
    static boolean holds(boolean holding, boolean may, boolean clear) { return may && (holding || clear); }
    private static boolean idle(ItemStack other) { return other.isEmpty() || other.getUseAnimation() == UseAnim.NONE; }

    @SubscribeEvent(priority = EventPriority.HIGH) static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!holding || !event.isUseItem()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }
}
