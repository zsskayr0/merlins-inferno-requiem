package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Draws the wings on the player's back, wherever they are worn. The vanilla elytra layer only
 * handles the real elytra (chest slot), so it never doubles up with this one.
 */
public final class WingsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private WingsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        renderWings(pose, buffer, light, player, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch, false);
    }

    public void renderWings(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                            float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch,
                            boolean atChestJoint) {
        ItemStack stack = WingsItem.findVisible(player);
        if (!(stack.getItem() instanceof WingsItem wings) || player.isSpectator() || player.isInvisible()) {
            AnimatedWingsModel.forget(player);
            return;
        }
        pose.pushPose();
        if (!atChestJoint) getParentModel().body.translateAndRotate(pose);
        var type = RenderType.entityCutout(wings.texture());
        AnimatedWingsModel.render(player, partialTick, pose,
                ItemRenderer.getArmorFoilBuffer(buffer, type, stack.hasFoil()), light, atChestJoint);
        pose.popPose();
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent static void reload(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) AnimatedWingsModel::reload);
        }
        @SubscribeEvent static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new WingsLayer(renderer));
                }
            }
        }
    }
}
