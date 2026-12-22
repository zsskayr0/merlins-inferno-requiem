package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.HydeCloak;

/**
 * Draws the Hyde Cloak on the player's back: a mantle of fur that sits still on the shoulders, and the cloak below
 * it, which trails behind as its wearer moves the way the vanilla cape does. The mesh is {@link HydeCloakMesh}.
 */
public final class HydeCloakLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/curios/hyde_cloak.png");
    /** Degrees the cloak may trail out behind, at most. */
    private static final float TRAIL_MOST = 55;
    /** Blocks the cloak is set back when a chestplate is under it. */
    private static final float OVER_ARMOUR_OUT = 1.75F / 16;

    private HydeCloakLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        renderCloak(pose, buffer, light, player, partialTick, ageInTicks, false, 0);
    }

    public void renderCloak(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float partialTick,
                            float ageInTicks, boolean atChestJoint, float cloakBack) {
        if (player.isSpectator() || player.isInvisible() || !HydeCloak.shown(player)) return;
        pose.pushPose();
        if (!atChestJoint) getParentModel().body.translateAndRotate(pose);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        // Over a chestplate it is let out: the mantle wider and deeper to clear the shoulders (never higher: the head is there), the cloak further off the back.
        boolean armoured = !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        pose.pushPose();
        if (armoured) {
            pose.scale(1.2F, 1.15F, 1.25F);
        }
        quads(pose, consumer, light, HydeCloakMesh.MANTLE);
        pose.popPose();
        pose.translate(0, 0, (armoured ? OVER_ARMOUR_OUT : 0) + cloakBack);
        pose.translate(0, HydeCloakMesh.HINGE_Y, HydeCloakMesh.HINGE_Z);
        pose.mulPose(Axis.XP.rotationDegrees(trail(player, partialTick, ageInTicks)));
        pose.translate(0, -HydeCloakMesh.HINGE_Y, -HydeCloakMesh.HINGE_Z);
        quads(pose, consumer, light, HydeCloakMesh.CLOAK);
        pose.popPose();
    }

    /** How far it streams out: the cape's own reckoning, from how fast its wearer leaves the place the cloak still is. */
    private static float trail(AbstractClientPlayer player, float partialTick, float ageInTicks) {
        double dx = Mth.lerp(partialTick, player.xCloakO, player.xCloak) - Mth.lerp(partialTick, player.xo, player.getX());
        double dz = Mth.lerp(partialTick, player.zCloakO, player.zCloak) - Mth.lerp(partialTick, player.zo, player.getZ());
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        float behind = (float) (dx * Mth.sin(yaw) - dz * Mth.cos(yaw)) * 100;
        return Mth.clamp(behind / 2, 0, TRAIL_MOST) + Mth.sin(ageInTicks * .06F) * 1.2F;
    }

    private static void quads(PoseStack pose, VertexConsumer consumer, int light, float[] mesh) {
        PoseStack.Pose last = pose.last();
        for (int q = 0; q + HydeCloakMesh.QUAD <= mesh.length; q += HydeCloakMesh.QUAD) {
            float nx = mesh[q + 20], ny = mesh[q + 21], nz = mesh[q + 22];
            for (int v = q; v < q + 20; v += 5) {
                consumer.addVertex(last, mesh[v], mesh[v + 1], mesh[v + 2]).setColor(-1).setUv(mesh[v + 3], mesh[v + 4])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, nx, ny, nz);
            }
        }
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new HydeCloakLayer(renderer));
            }
        }
    }
}
