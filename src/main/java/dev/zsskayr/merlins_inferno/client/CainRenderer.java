package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.cain.CainModel;
import dev.zsskayr.merlins_inferno.entity.CainEntity;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class CainRenderer extends MobRenderer<CainEntity, CainModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/cain/cain.png");

    public CainRenderer(EntityRendererProvider.Context context) {
        super(context, new CainModel(context.getResourceManager()), 0.6F);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack stack, MultiBufferSource buffers, int light, CainEntity entity,
                               float swing, float amount, float partial, float age, float yaw, float pitch) {
                draw(entity, entity.getMainHandItem(), false, stack, buffers, light);
                draw(entity, entity.getOffhandItem(), true, stack, buffers, light);
            }

            private void draw(CainEntity entity, ItemStack item, boolean offHand,
                              PoseStack stack, MultiBufferSource buffers, int light) {
                if (item.isEmpty()) return;
                stack.pushPose();
                getParentModel().toSocket(stack, offHand);
                ItemDisplayContext display;
                if (item.is(ModItems.DARK_COVEN_VII.get())) {
                    // The BB socket already animates the blade. Align the 36px sprite's grip (6,30)
                    // and diagonal blade with local -Z, without adding the player hand transform.
                    stack.translate(0, 0, -Math.sqrt(.5));
                    stack.mulPose(Axis.YP.rotationDegrees(90));
                    stack.mulPose(Axis.ZP.rotationDegrees(-45));
                    stack.scale(1.5f, 1.5f, 2f/3);
                    display = ItemDisplayContext.NONE;
                } else {
                    display = offHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                }
                context.getItemInHandRenderer().renderItem(entity, item, display, offHand, stack, buffers, light);
                stack.popPose();
            }
        });
    }

    @Override
    protected void setupRotations(CainEntity entity, PoseStack stack, float age, float bodyYaw, float partial, float scale) {
        var action = entity.motion().action(age, partial, entity.hurtTime, entity.deathTime, entity.isDeadOrDying());
        if (action != null && action.clip().equals("attack")) {
            float heading = Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot);
            bodyYaw = Mth.rotLerp(action.weight(), bodyYaw, heading);
        }
        super.setupRotations(entity, stack, age, bodyYaw, partial, scale);
    }

    @Override
    protected float getFlipDegrees(CainEntity entity) {
        return 0; // The death clip already performs the collapse.
    }

    @Override
    protected void scale(CainEntity entity, PoseStack stack, float partial) {
        stack.scale(1.2F, 1.2F, 1.2F);
    }

    @Override
    public ResourceLocation getTextureLocation(CainEntity entity) {
        return TEXTURE;
    }
}
