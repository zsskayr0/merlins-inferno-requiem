package dev.zsskayr.merlins_inferno.compat.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightLanternBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.DawnLighting;
import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;

/**
 * Witchlight Lantern on the Curios belt: the hanging lantern, small, on the right hip, swinging a little as the player walks.
 * Lit at full brightness like the placed block. Loaded only with Curios.
 */
public final class CuriosLanternRenderer implements ICurioRenderer {
    private static final float SCALE = 0.42F;

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> CuriosRendererRegistry.register(WitchlightCollection.WITCHLIGHT_LANTERN_ITEM.get(), CuriosLanternRenderer::new));
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slotContext, PoseStack poseStack,
            RenderLayerParent<T, M> parent, MultiBufferSource buffer, int light, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(parent.getModel() instanceof HumanoidModel<?> humanoid)) return;
        boolean lit = slotContext.entity().getData(ModAttachments.WITCHLIGHT_HAND_LIGHT) > 0;
        BlockState state = WitchlightCollection.WITCHLIGHT_LANTERN.get().defaultBlockState()
                .setValue(WitchlightLanternBlock.FACE, AttachFace.CEILING).setValue(DawnLighting.LIT, lit);

        poseStack.pushPose();
        humanoid.body.translateAndRotate(poseStack);
        // Body space: y grows downwards, the right hip is at -x. Hang from the belt line (y = 11px).
        poseStack.translate(-5.0F / 16.0F, 11.0F / 16.0F, -0.5F / 16.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(limbSwing * 0.6662F) * 18.0F * limbSwingAmount));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(-0.5F, -1.0F, -0.5F); // block origin -> ring at the belt
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, poseStack, buffer, lit ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
