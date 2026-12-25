package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** The Config button of the mod list: NeoForge's own screen over every config of the mod. Its names are {@code merlins_inferno.configuration.*}. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class ModConfigScreen {
    private ModConfigScreen() {}

    @SubscribeEvent static void setup(FMLClientSetupEvent event) {
        ModList.get().getModContainerById(Merlins_inferno.MODID).orElseThrow().registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
