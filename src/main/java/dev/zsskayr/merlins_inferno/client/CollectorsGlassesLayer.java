package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.CollectorsGlassesItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * The Collector's Glasses on the nose of whoever wears them, in the helmet slot or in Curios. Their own model switches off the vanilla head display, as the
 * halo's does, so they are not drawn twice.
 */
public final class CollectorsGlassesLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "item/collectors_glasses_worn"));

    private CollectorsGlassesLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    @Override public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTick,
            float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack glasses = CollectorsGlassesItem.visible(player);
        if (glasses.isEmpty() || player.isInvisible()) return;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        renderAtHead(pose, buffer, glasses, light);
        pose.popPose();
    }

    /** With the pose at the neck and turned as the head is: the model has its neck at the bottom of its block and its face to the south. */
    public static void renderAtHead(PoseStack pose, MultiBufferSource buffer, ItemStack glasses, int light) {
        pose.pushPose();
        pose.scale(1, -1, -1); // item models are y-up, entity space is y-down
        pose.translate(0, .5F, 0);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().render(glasses, ItemDisplayContext.NONE, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, mc.getModelManager().getModel(MODEL));
        pose.popPose();
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent static void registerModel(ModelEvent.RegisterAdditional event) { event.register(MODEL); }
        @SubscribeEvent static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new CollectorsGlassesLayer(renderer));
        }
    }
}
