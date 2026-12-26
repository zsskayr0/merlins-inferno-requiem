package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import dev.zsskayr.merlins_inferno.item.PandoraBoxItem;

/** Draws the Box in the hand, in the inventory and on the ground with the same model as the placed block. */
public class PandoraBoxItemRenderer extends GeoItemRenderer<PandoraBoxItem> {
    public PandoraBoxItemRenderer() {
        super(new PandoraBoxModel<>());
        this.withScale(PandoraBoxRenderer.MODEL_SCALE);
        addRenderLayer(new PandoraBoxGlowLayer<>(this, item -> PandoraBoxItem.hovered));
    }

    /** Opened from the hand, the Box has left its slot for the screen. */
    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!PandoraView.tookFromHand()) super.renderByItem(stack, context, pose, buffers, light, overlay);
    }
}
