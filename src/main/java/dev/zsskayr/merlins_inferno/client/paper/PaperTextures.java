package dev.zsskayr.merlins_inferno.client.paper;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Whether a cutting of Humble Pixel's pack is there. They are made locally (scripts/import_paper_ui.py) and kept out of
 * the repository, so a build may lack them and must draw plain parchment instead. Asked every frame, so it is remembered
 * until the next resource reload.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class PaperTextures {
    private static final Map<ResourceLocation, Boolean> PRESENT = new HashMap<>();

    private PaperTextures() {}

    public static boolean present(ResourceLocation texture) {
        Boolean known = PRESENT.get(texture);
        if (known == null) PRESENT.put(texture, known = Minecraft.getInstance().getResourceManager().getResource(texture).isPresent());
        return known;
    }

    @SubscribeEvent static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> PRESENT.clear());
    }
}
