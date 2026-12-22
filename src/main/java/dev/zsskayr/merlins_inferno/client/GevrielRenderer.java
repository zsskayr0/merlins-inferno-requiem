package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.gevriel.GevrielModel;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

public final class GevrielRenderer extends MobRenderer<GevrielEntity, GevrielModel> {
    private static final ResourceLocation BODY = texture("entity/gevriel");
    private static final ResourceLocation WING = texture("entity/wings/seraph_wings");
    private static final ResourceLocation HALO = texture("item/gracious_halo_worn_blue");

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/" + name + ".png");
    }

    public GevrielRenderer(EntityRendererProvider.Context context) {
        super(context, new GevrielModel(context.getResourceManager()), .85f);
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack stack, MultiBufferSource buffers, int light, GevrielEntity entity,
                               float swing, float amount, float partial, float age, float yaw, float pitch) {
                // Where the palm was drawn, so the light leaves the hand itself (the stack is camera-relative).
                var palm = getParentModel().palm(stack);
                var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                entity.renderedPalm = new net.minecraft.world.phys.Vec3(camera.x + palm.x, camera.y + palm.y, camera.z + palm.z);
                entity.renderedPalmTick = entity.tickCount;
                if (entity.isInvisible()) return;
                int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0);
                getParentModel().wing.renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(WING)),
                        light, overlay, -1);
                getParentModel().halo.renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(HALO)),
                        LightTexture.FULL_BRIGHT, overlay, -1);
            }
        });
    }

    @Override
    protected void scale(GevrielEntity entity, PoseStack stack, float partial) {
        stack.scale(GevrielMotion.SCALE, GevrielMotion.SCALE, GevrielMotion.SCALE);
    }

    @Override
    protected float getFlipDegrees(GevrielEntity entity) { return 0; }

    @Override
    public ResourceLocation getTextureLocation(GevrielEntity entity) { return BODY; }
}
