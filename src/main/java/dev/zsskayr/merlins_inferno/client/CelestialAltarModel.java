package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.Util;
import net.minecraft.world.level.block.entity.BlockEntity;

import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.SacredAltarBlock;
import dev.zsskayr.merlins_inferno.blockentity.CelestialAltarPose;

/**
 * The celestial altar's GeckoLib model: {@code geo/celestial_altar.geo.json}, one atlas texture for altar and crystal. The
 * Sacred Altar and the Virtue Altar share the geometry and the animations and differ only in the texture
 * ({@code textures/block/<name>.png}, with the glow masks {@code <name>_glow_*.png}, see {@link CelestialAltarGlowLayer}).
 */
public class CelestialAltarModel<T extends BlockEntity & CelestialAltarPose> extends GeoModel<T> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/celestial_altar.geo.json");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "animations/celestial_altar.animation.json");

    /** The cross turns to a player this close (blocks), at this speed (radians per second). */
    private static final double CROSS_RANGE = 12.0;
    private static final float CROSS_TURN_SPEED = 3.0F;

    private final ResourceLocation texture;

    /** @param textureName the atlas texture under {@code textures/block/}, without the extension */
    public CelestialAltarModel(String textureName) {
        this.texture = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/block/" + textureName + ".png");
    }

    /** The cross faces the player: its flat side is turned towards them, whatever way the altar itself faces. */
    @Override
    public void setCustomAnimations(T altar, long instanceId, AnimationState<T> state) {
        var cross = getAnimationProcessor().getBone("cross");
        LocalPlayer player = Minecraft.getInstance().player;
        if (cross == null || player == null || altar.getLevel() == null) {
            return;
        }
        double dx = player.getX() - (altar.getBlockPos().getX() + 0.5);
        double dz = player.getZ() - (altar.getBlockPos().getZ() + 0.5);
        float target = 0.0F;
        if (altar.isAwakeClip(state.getPartialTick()) && dx * dx + dz * dz <= CROSS_RANGE * CROSS_RANGE) {
            float blockYaw = (float) Math.toRadians(CelestialAltarRenderer.blockYawDegrees(altar.getBlockState().getValue(SacredAltarBlock.FACING)));
            target = (float) Math.atan2(dx, dz) - blockYaw;
        }
        long now = Util.getMillis();
        float dt = altar.crossClock() == 0L ? 0.0F : Math.min((now - altar.crossClock()) / 1000.0F, 0.1F);
        altar.setCrossClock(now);
        float diff = Mth.wrapDegrees((float) Math.toDegrees(target - altar.crossYaw()));
        float step = CROSS_TURN_SPEED * dt;
        altar.setCrossYaw(altar.crossYaw() + Mth.clamp((float) Math.toRadians(diff), -step, step));
        cross.setRotY(altar.crossYaw());
    }

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return this.texture;
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return ANIMATION;
    }
}
