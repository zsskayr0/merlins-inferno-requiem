package dev.zsskayr.merlins_inferno.client.mikhael;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.client.CelestialPlaceholderRenderer;
import dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelTuning;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.SocketTrack;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;

/**
 * Mikha'el's stand-in until his own model and clips are in: the shared placeholder, grown to his five blocks, with its
 * arms driven by the very socket tracks the server sweeps for his fists. A blow can therefore be read, and dodged, on
 * the placeholder exactly as it will be on the final animation.
 */
public class MikhaelPlaceholderRenderer extends CelestialPlaceholderRenderer<MikhaelEntity> {
    /** The stand-in's body is two blocks tall. */
    public static final float SCALE = MikhaelTuning.HEIGHT / 2f;

    public MikhaelPlaceholderRenderer(EntityRendererProvider.Context context) {
        super(context, SCALE);
        this.model = new Posed(context.bakeLayer(ModelLayers.ZOMBIE));
    }

    private static final class Posed extends Model<MikhaelEntity> {
        /** Blocks per model pixel, and the shoulder in the body's own frame (right, up, forward). */
        private static final double PIXEL = SCALE / 16.0;
        private static final Vec3 SHOULDER = new Vec3(5 * PIXEL, 22 * PIXEL, 0);
        private static final double ARM = 12 * PIXEL;
        /** How long before and after a window an arm is already on its track: the wind-up and the follow-through. */
        private static final int LEAD = 6, TRAIL = 4;

        Posed(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(MikhaelEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            this.rightArm.yScale = this.leftArm.yScale = 1;
            MoveDef move = entity.move();
            if (move == null) return;
            float t = entity.moveElapsed(ageInTicks - entity.tickCount);
            boolean mirror = move.is(MoveDef.Flag.SIDED) && entity.moveSide() < 0;
            for (Window window : move.windows) {
                if (!(window.volume() instanceof Volume.Sweep sweep) || t < window.from() - LEAD || t > window.to() + TRAIL) continue;
                SocketTrack track = mirror ? sweep.track().mirrored() : sweep.track();
                Vec3 hand = track.at(t);
                double lead = track.at(window.from()).x;
                if (lead >= -.05) reach(this.rightArm, hand, 1);
                if (lead <= .05) reach(this.leftArm, hand, -1);
                return;
            }
        }

        /** Points an arm from its shoulder at {@code hand} and stretches it to arrive there. */
        private static void reach(ModelPart arm, Vec3 hand, int side) {
            Vec3 to = hand.subtract(SHOULDER.x * side, SHOULDER.y, SHOULDER.z);
            double flat = Math.hypot(to.x, to.z);
            arm.xRot = (float) (-Math.PI / 2 - Math.atan2(to.y, flat));
            arm.yRot = (float) Math.atan2(to.x, to.z);
            arm.zRot = 0;
            arm.yScale = (float) Math.clamp(to.length() / ARM, .8, 2.2);
        }
    }
}
