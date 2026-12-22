package dev.zsskayr.merlins_inferno.compat.epicfight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EntityType;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

import dev.zsskayr.merlins_inferno.client.HydeCloakLayer;

/**
 * The Hyde Cloak under Epic Fight's skinned player, which skips every vanilla layer it has no patched counterpart for.
 * Hung on the chest joint as the wings are: see {@link EpicFightWingsCompat}. Only loaded when Epic Fight is present.
 */
public final class EpicFightCloakCompat {
    private static final int CHEST_JOINT = 8;
    /** From the chest joint up to the neck line the mesh is built on, blocks (negative is up). The wings use -.5; the mantle sat in the head at that. */
    private static final float RISE = -.43F;
    /** Along the back, blocks (positive is behind). The wings use -.1; the mantle sits a little behind that, and the cloak alone further back, clear of the armour. */
    private static final float BACK = -.05F, CLOAK_BACK = .08F;

    private EpicFightCloakCompat() {}

    public static void register() {
        EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(event -> {
            if (event.get(EntityType.PLAYER) instanceof PPlayerRenderer renderer) {
                renderer.addPatchedLayer(HydeCloakLayer.class, new PatchedCloakLayer());
            }
        });
    }

    private static final class PatchedCloakLayer extends PatchedLayer<AbstractClientPlayer,
            AbstractClientPlayerPatch<AbstractClientPlayer>, PlayerModel<AbstractClientPlayer>, HydeCloakLayer> {
        @Override
        protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch, AbstractClientPlayer player,
                                   HydeCloakLayer layer, PoseStack pose, MultiBufferSource buffer, int light, OpenMatrix4f[] poses,
                                   float ageInTicks, float netHeadYaw, float headPitch, float partialTick) {
            // The wings' own placement on this joint: the layer's space is the vanilla body's, upside down to the armature's.
            OpenMatrix4f transform = new OpenMatrix4f()
                    .scale(new Vec3f(-1F, -1F, 1F))
                    .translate(new Vec3f(0.0F, RISE, BACK))
                    .mulFront(poses[CHEST_JOINT]);
            pose.pushPose();
            MathUtils.mulStack(pose, transform);
            layer.renderCloak(pose, buffer, light, player, partialTick, ageInTicks, true, CLOAK_BACK);
            pose.popPose();
        }
    }
}
