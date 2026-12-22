package dev.zsskayr.merlins_inferno.client.mikhael;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.client.combat.GlowPainter;
import dev.zsskayr.merlins_inferno.entity.celestial.LightBoltEntity;

/**
 * Conjured light, drawn as light and nothing else, pale blue about white: a blade is a sword of it with a short guard
 * across, an orb a bright heart inside two turning rings. Both are born in a flash and swell into being while they
 * hang, so the eye catches them before they fly, and both drag light behind them once loosed.
 */
public class LightBoltRenderer extends EntityRenderer<LightBoltEntity> {
    public LightBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LightBoltEntity bolt, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float age = bolt.tickCount + partialTick;
        float born = Mth.clamp(age / 6f, 0, 1);
        float grown = born * born * (3 - 2 * born);
        float pulse = 1 + .12f * Mth.sin(age * .9f);
        Vec3 eye = this.entityRenderDispatcher.camera.getPosition().subtract(bolt.getPosition(partialTick));
        GlowPainter paint = new GlowPainter(poseStack.last().pose(), buffer.getBuffer(GlowPainter.type()), Vec3.ZERO, eye);
        Vec3 at = new Vec3(0, bolt.getBbHeight() / 2, 0);
        float speed = (float) bolt.getDeltaMovement().length();
        // The flash it is born from, gone as it takes its shape.
        if (born < 1) {
            paint.disk(at, 1.6f * (1 - grown) + .2f, GlowPainter.PALE, .8f * (1 - grown));
            paint.flare(at, 2.2f * (1 - grown), .1f, 2, 0, GlowPainter.WHITE, .8f * (1 - grown));
        }
        if (bolt.kind() == LightBoltEntity.Kind.ORB) {
            paint.disk(at, 1.05f * grown * pulse, GlowPainter.AZURE, .4f);
            paint.disk(at, .6f * grown * pulse, GlowPainter.PALE, .8f);
            paint.disk(at, .28f * grown, GlowPainter.WHITE, 1);
            paint.ring(at, new Vec3(Mth.sin(age * .11f), 1.2, Mth.cos(age * .11f)), .55f * grown, .07f, GlowPainter.PALE, .7f, age * .25f);
            paint.ring(at, new Vec3(Mth.cos(age * .08f), .4, -Mth.sin(age * .08f)), .72f * grown, .05f, GlowPainter.SKY, .5f, -age * .2f);
            paint.flare(at, .95f * grown * pulse, .08f, 2, age * .04f, GlowPainter.WHITE, .7f);
            if (speed > .02f) {
                Vec3 behind = at.subtract(bolt.getDeltaMovement().normalize().scale(Math.min(3, .6 + speed * 6)));
                paint.beam(at, behind, .7f, .1f, GlowPainter.SKY, .5f, 0);
                paint.beam(at, behind, .3f, .05f, GlowPainter.WHITE, .8f, 0);
            }
        } else {
            Vec3 along = Vec3.directionFromRotation(Mth.lerp(partialTick, bolt.xRotO, bolt.getXRot()), Mth.rotLerp(partialTick, bolt.yRotO, bolt.getYRot()));
            Vec3 pommel = at.subtract(along.scale(1.5 * grown)), guard = at.subtract(along.scale(.7 * grown));
            Vec3 waist = at.add(along.scale(.25 * grown)), point = at.add(along.scale(1.7 * grown));
            // A sword of light: a pale glow about a white blade that swells to its waist and runs out to a point.
            paint.beam(pommel, point, 1.5f * pulse, .7f * pulse, GlowPainter.AZURE, .4f, .3f);
            paint.beam(guard, point, .75f, .3f, GlowPainter.SKY, .65f, .5f);
            paint.ribbon(pommel, guard, .07f, .09f, GlowPainter.PALE, .8f, GlowPainter.WHITE, 1);
            paint.ribbon(guard, waist, .16f, .24f, GlowPainter.WHITE, 1, GlowPainter.WHITE, 1);
            paint.ribbon(waist, point, .24f, 0, GlowPainter.WHITE, 1, GlowPainter.WHITE, 1);
            // The guard: what makes it a sword and not a needle.
            Vec3 across = along.cross(guard.subtract(eye));
            if (across.lengthSqr() > 1e-8) {
                across = across.normalize().scale(.6 * grown);
                paint.ribbon(guard.subtract(across), guard.add(across), .13f, GlowPainter.WHITE, 1, 1);
                paint.beam(guard.subtract(across.scale(1.3)), guard.add(across.scale(1.3)), .45f, .45f, GlowPainter.SKY, .6f, .6f);
            }
            paint.disk(guard, .42f * grown * pulse, GlowPainter.PALE, .9f);
            paint.flare(guard, .9f * grown * pulse, .07f, 2, 0, GlowPainter.WHITE, .6f);
            if (speed > .02f) {
                // Loosed: the faster it goes, the longer the light it drags.
                Vec3 behind = pommel.subtract(along.scale(Math.min(9, speed * 4.5)));
                paint.beam(pommel, behind, .9f, .15f, GlowPainter.SKY, .55f, 0);
                paint.beam(pommel, behind, .32f, .04f, GlowPainter.WHITE, .9f, 0);
            }
        }
        super.render(bolt, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    protected int getBlockLightLevel(LightBoltEntity bolt, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(LightBoltEntity bolt) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
