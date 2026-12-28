package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.entity.wyvern.Quarry;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** The animal a wyvern caught, drawn as the game draws it alive: limp across its jaws, and on its side in the nest. As in the approved preview, merlins_inferno_docs/docs/wyvern/wild_nests. */
public final class QuarryRenderer extends EntityRenderer<Quarry> {
    /** How big it still looks after each bite. */
    private static final float[] LEFT = {.3F, .3F, .55F, .8F, 1};
    /** How far it hangs under the teeth that have it by the back, as a share of its height; and its head, in degrees. */
    private static final float HANGS = .85F, DROOPS = 40;
    private record Shown(CompoundTag tag, LivingEntity animal) {}
    private static final Map<Quarry, Shown> SHOWN = new WeakHashMap<>();

    public QuarryRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(Quarry one) { return TextureAtlas.LOCATION_BLOCKS; }

    /** In its jaws it is drawn with whoever has it. */
    @Override public void render(Quarry one, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        WyvernEntity by = one.holder();
        LivingEntity animal = by == null ? animal(one) : null;
        if (animal == null) return;
        float size = LEFT[Math.clamp(one.left(), 0, LEFT.length - 1)];
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-one.getYRot() + 75));
        pose.scale(size, size, size);
        pose.translate(animal.getBbHeight() / 2, animal.getBbWidth() * .4, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(86));
        draw(animal, pose, buffers, light);
        pose.popPose();
    }
    static void held(WyvernEntity mob, WyvernAnimator animator, PoseStack pose, MultiBufferSource buffers, int light) {
        Quarry one = mob.quarry();
        LivingEntity animal = one == null ? null : animal(one);
        if (animal == null) return;
        Vec3 at = animator.jaws();
        double[] h = animator.headTurn();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        // across: its back to the sky of the head that has it, and its length from one side of that to the other
        pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f((float) -h[2], (float) -h[5], (float) -h[8], (float) h[1], (float) h[4], (float) h[7], (float) h[0], (float) h[3], (float) h[6])));
        pose.translate(-.25 * mob.getScale(), -animal.getBbHeight() * HANGS, 0);
        draw(animal, pose, buffers, light);
        pose.popPose();
    }
    private static void draw(LivingEntity animal, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(animal).render(animal, 0, 0, pose, buffers, light);
    }
    private static LivingEntity animal(Quarry one) {
        Shown shown = SHOWN.get(one);
        if (shown == null || shown.tag != one.animal()) {
            LivingEntity animal = !one.animal().isEmpty() && EntityType.create(one.animal(), one.level()).orElse(null) instanceof LivingEntity made ? made : null;
            if (animal != null) {
                animal.setYRot(0);
                animal.yRotO = animal.yBodyRot = animal.yBodyRotO = animal.yHeadRot = animal.yHeadRotO = 0;
                animal.setXRot(DROOPS);
                animal.xRotO = DROOPS;
                animal.setOnGround(true);
            }
            SHOWN.put(one, shown = new Shown(one.animal(), animal));
        }
        return shown.animal;
    }
}
