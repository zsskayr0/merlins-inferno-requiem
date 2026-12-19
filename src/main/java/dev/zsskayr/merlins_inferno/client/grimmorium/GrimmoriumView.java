package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.LoreFragmentScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** While the Grimmorium or a Lore Fragment is open only the world is left behind it, as the bestiary leaves it: no hand, no HUD, no block outline. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class GrimmoriumView {
    private GrimmoriumView() {}

    private static boolean reading() { return Minecraft.getInstance().screen instanceof GrimmoriumScreen || Minecraft.getInstance().screen instanceof LoreFragmentScreen; }

    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hand(RenderHandEvent event) { if (reading()) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hud(RenderGuiEvent.Pre event) { if (reading()) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void outline(RenderHighlightEvent.Block event) { if (reading()) event.setCanceled(true); }
}
