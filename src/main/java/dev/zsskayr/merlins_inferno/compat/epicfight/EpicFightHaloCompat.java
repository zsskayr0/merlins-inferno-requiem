package dev.zsskayr.merlins_inferno.compat.epicfight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

import dev.zsskayr.merlins_inferno.client.GraciousHaloLayer;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;

/**
 * Epic Fight skips every vanilla layer it has no patched counterpart for, so the Gracious Halo vanished. This registers a
 * patched {@link GraciousHaloLayer} that puts the same halo model on the animated head joint, the way Epic Fight's own
 * patched head layer places a helmet. Only loaded when Epic Fight is present.
 */
public final class EpicFightHaloCompat {
    /** The armature's head joint in the pose array, as Epic Fight's patched head layer uses it. */
    private static final int HEAD_JOINT = 9;

    private EpicFightHaloCompat() {}

    public static void register() {
        EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(event -> {
            if (event.get(EntityType.PLAYER) instanceof PPlayerRenderer renderer) {
                renderer.addPatchedLayer(GraciousHaloLayer.class, new PatchedHaloLayer());
            }
        });
    }

    private static final class PatchedHaloLayer extends PatchedLayer<AbstractClientPlayer,
            AbstractClientPlayerPatch<AbstractClientPlayer>, PlayerModel<AbstractClientPlayer>, GraciousHaloLayer> {
        @Override
        protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch, AbstractClientPlayer player,
                                   GraciousHaloLayer layer, PoseStack pose, MultiBufferSource buffer, int light, OpenMatrix4f[] poses,
                                   float ageInTicks, float netHeadYaw, float headPitch, float partialTick) {
            ItemStack halo = GraciousHaloItem.findVisible(player);
            if (halo.isEmpty() || player.isInvisible()) return;
            OpenMatrix4f transform = new OpenMatrix4f()
                    .scale(new Vec3f(-1.0F, -1.0F, 1.0F))
                    .mulFront(poses[HEAD_JOINT])
                    .translate(0.0F, 0.02F, 0.0F);
            pose.pushPose();
            MathUtils.mulStack(pose, transform);
            GraciousHaloLayer.renderAtHead(pose, buffer, halo, ageInTicks, GraciousHaloLayer.isBlue(player, halo), player.getUUID());
            pose.popPose();
        }
    }
}
