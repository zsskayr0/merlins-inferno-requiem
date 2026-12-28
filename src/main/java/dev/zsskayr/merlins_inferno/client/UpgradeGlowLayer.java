package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** What shines on an upgraded armour: embers, sparks, and the metal's own light where nothing covers it. Without an upgrade, the metal's as it was. */
final class UpgradeGlowLayer<T extends GeoItem> extends AutoGlowingGeoLayer<T> {
    private final String metal;
    @Nullable private final String light;

    /** {@code light}: the texture of the metal's own light, null for one that has none. */
    UpgradeGlowLayer(GeoRenderer<T> renderer, String metal, @Nullable String light) {
        super(renderer);
        this.metal = metal;
        this.light = light;
    }

    @Nullable @Override protected RenderType getRenderType(T item, @Nullable MultiBufferSource buffers) {
        ArmorUpgrade upgrade = UpgradedArmorModel.drawn(getRenderer());
        if (upgrade == null) return light == null ? null : super.getRenderType(item, buffers);
        ResourceLocation glow = UpgradePaint.glow(metal, light, upgrade);
        return glow == null ? null : RenderType.entityTranslucentEmissive(glow);
    }
}
