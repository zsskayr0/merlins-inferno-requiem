package dev.zsskayr.merlins_inferno.client;

import java.io.IOException;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import software.bernie.geckolib.cache.object.GeoCube;

/** Bakes the sculpted leather surfaces for GeckoLib's existing creature vertex format. */
final class HydeSaddleLeather {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Merlins_inferno.MODID, "geometry/hyde_saddle_leather.json");
    private static GeoCube mesh;

    private HydeSaddleLeather() {}

    static GeoCube mesh() { return mesh; }

    static void reload(ResourceManager manager) {
        try (var reader = manager.openAsReader(MODEL)) {
            mesh = EquipmentMesh.bake(GsonHelper.parse(reader)).get("body");
        } catch (IOException | RuntimeException error) {
            mesh = null;
            LogUtils.getLogger().error("Unable to load the Hyde saddle leather mesh {}", MODEL, error);
        }
    }

}
