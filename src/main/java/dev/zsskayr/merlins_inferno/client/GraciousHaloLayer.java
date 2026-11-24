package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;

/**
 * Draws the Gracious Halo above the head, bobbing gently, wherever it is worn (helmet slot or Curios). It is a separate
 * three-plane model (ring, flares, star, see {@code models/item/gracious_halo_worn.json}, built from
 * {@code src/Models/Refactored Armors/Halo}), tilted back like the Blessed Gold halo. The item's own model switches off
 * the vanilla head display, so a halo in the helmet slot is not drawn twice. Its brightness follows its charge.
 */
public final class GraciousHaloLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** How far over the top of the head the halo floats (blocks), how big it is drawn, and how it bobs. */
    private static final float HEIGHT = 0.1875F;
    private static final float BOB = 0.02F;
    /** The halo leans so its front rises (degrees), like the bbmodel's 15 degrees. */
    private static final float TILT = -15.0F;
    private static final ModelResourceLocation RING = part("ring");
    private static final ModelResourceLocation FLARES = part("flares");
    private static final ModelResourceLocation STAR = part("star");

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "item/gracious_halo_" + name));
    }

    private GraciousHaloLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack halo = GraciousHaloItem.findVisible(player);
        if (halo.isEmpty() || player.isInvisible()) return;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        renderAtHead(pose, buffer, halo, ageInTicks);
        pose.popPose();
    }

    /**
     * Draws the halo with the pose already at the head's origin (the neck, head rotation applied). The vanilla layer gets
     * there through the head model part; Epic Fight's patched layer gets there through its animated head joint.
     */
    public static void renderAtHead(PoseStack pose, MultiBufferSource buffer, ItemStack halo, float t) {
        pose.pushPose();
        // the head's top is half a block up from its origin (y points down in model space)
        pose.translate(0.0F, -0.5F - HEIGHT + Mth.sin(t * 0.08F) * BOB, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.scale(1.0F, -1.0F, -1.0F); // item models are y-up, entity space is y-down
        // The charge shows on the halo itself: full it shines at full strength and its flares are wide open, as it runs
        // low it dims and its flares and star draw in, and in its last tenth it flickers.
        float charge = GraciousHaloItem.charge(halo) / (float) GraciousHaloItem.MAX_CHARGE;
        float glow = charge;
        if (GraciousHaloItem.charge(halo) < GraciousHaloItem.LOW_CHARGE) {
            glow *= 0.55F + 0.45F * Mth.sin(t * 0.9F) * Mth.sin(t * 0.37F);
        }
        int light = LightTexture.pack(Math.round(2.0F + 13.0F * glow), Math.round(2.0F + 13.0F * glow));
        float reach = 0.7F + 0.3F * charge;
        // The ring breathes; the flares and the star spin in quick, eased bursts and then settle, each at its own pace and
        // in its own direction, so the halo moves like something alive and a little playful, never like a turntable.
        drawPart(pose, buffer, halo, RING, light, 0.0F, Mth.sin(t * 0.05F) * 1.5F, Mth.cos(t * 0.043F) * 1.5F, 1.0F + Mth.sin(t * 0.06F) * 0.02F);
        drawPart(pose, buffer, halo, FLARES, light, burst(t, 96.0F, 0.0F, 0.34F, 300.0F),
                Mth.sin(t * 0.07F + 1.0F) * 2.5F, Mth.cos(t * 0.06F) * 2.5F, reach);
        drawPart(pose, buffer, halo, STAR, light, -burst(t, 74.0F, 0.45F, 0.42F, 420.0F),
                Mth.cos(t * 0.09F) * 3.0F, Mth.sin(t * 0.075F + 2.0F) * 3.0F, reach * (1.0F + Mth.sin(t * 0.11F) * 0.04F));
        pose.popPose();
    }

    private static void drawPart(PoseStack pose, MultiBufferSource buffer, ItemStack halo, ModelResourceLocation location, int light,
                                 float yaw, float pitch, float roll, float scale) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(scale, 1.0F, scale);
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(location);
        Minecraft.getInstance().getItemRenderer().render(halo, ItemDisplayContext.NONE, false, pose, buffer, light,
                OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    /**
     * An angle that keeps adding {@code turn} degrees once per {@code period} ticks: a quick start, a soft stop with a
     * touch of overshoot, then a rest until the next turn. {@code burstShare} is the part of the period spent turning.
     */
    private static float burst(float t, float period, float phase, float burstShare, float turn) {
        float cycles = t / period + phase;
        float whole = (float) Math.floor(cycles);
        float x = Mth.clamp((cycles - whole) / burstShare, 0.0F, 1.0F);
        float c1 = 1.1F;
        float c3 = c1 + 1.0F;
        float eased = 1.0F + c3 * (x - 1.0F) * (x - 1.0F) * (x - 1.0F) + c1 * (x - 1.0F) * (x - 1.0F); // easeOutBack
        return (whole + eased) * turn;
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent static void registerModel(ModelEvent.RegisterAdditional event) {
            event.register(RING);
            event.register(FLARES);
            event.register(STAR);
        }

        @SubscribeEvent static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new GraciousHaloLayer(renderer));
                }
            }
        }
    }
}
