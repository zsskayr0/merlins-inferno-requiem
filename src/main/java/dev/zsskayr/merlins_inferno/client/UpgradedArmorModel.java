package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;

/** A Circle 2 armour as it is, or with what the piece being drawn was upgraded with: another model, that of the metal with the new parts on it, and a painted texture. */
final class UpgradedArmorModel<T extends GeoItem> extends GeoModel<T> {
    private final String metal;
    private final ResourceLocation model, texture;

    /** {@code metal}: ebony, eldren or luminite. */
    UpgradedArmorModel(String metal) {
        this.metal = metal;
        model = CoatPaint.at("geo/" + metal + "_armour.geo.json");
        texture = CoatPaint.at("textures/entity/" + metal + "_armour.png");
    }

    @Nullable static ArmorUpgrade drawn(@Nullable GeoRenderer<?> renderer) { return renderer instanceof GeoArmorRenderer<?> armour ? UpgradePreview.of(armour.getCurrentStack()) : null; }

    @Override public ResourceLocation getModelResource(T item, @Nullable GeoRenderer<T> renderer) {
        ArmorUpgrade upgrade = drawn(renderer);
        return upgrade == null ? model : UpgradePaint.model(metal, upgrade.material());
    }
    @Override public ResourceLocation getTextureResource(T item, @Nullable GeoRenderer<T> renderer) {
        ArmorUpgrade upgrade = drawn(renderer);
        return upgrade == null ? texture : UpgradePaint.texture(metal, upgrade);
    }
    @Override public ResourceLocation getModelResource(T item) { return model; }
    @Override public ResourceLocation getTextureResource(T item) { return texture; }
    @Override public ResourceLocation getAnimationResource(T item) { return null; }
}
