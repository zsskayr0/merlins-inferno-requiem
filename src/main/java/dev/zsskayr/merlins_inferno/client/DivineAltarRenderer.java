package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import dev.zsskayr.merlins_inferno.blockentity.DivineAltarBlockEntity;

/**
 * The divine altar: the celestial altar model, and while it is awake the halo laid on it, turning slowly above the crystal,
 * lit by its own light.
 */
public class DivineAltarRenderer extends CelestialAltarRenderer<DivineAltarBlockEntity> {
    /** Above the crystal (whose top is about 2.75 blocks up) and below the cross (6). */
    private static final double HALO_HEIGHT = 3.3;

    public DivineAltarRenderer(BlockEntityRendererProvider.Context context, String textureName) {
        super(textureName);
    }

    @Override
    public void render(DivineAltarBlockEntity altar, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
            int packedLight, int packedOverlay) {
        super.render(altar, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        ItemStack halo = altar.displayedHalo();
        if (halo.isEmpty() || altar.getLevel() == null) {
            return;
        }
        double time = altar.getLevel().getGameTime() + partialTick;
        poseStack.pushPose();
        poseStack.translate(0.5, HALO_HEIGHT + Math.sin(time / 20.0) * 0.08, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees((float) (time * 1.5 % 360.0)));
        poseStack.scale(1.4F, 1.4F, 1.4F);
        Minecraft.getInstance().getItemRenderer().renderStatic(halo, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, poseStack, bufferSource, altar.getLevel(), 0);
        poseStack.popPose();
    }
}
