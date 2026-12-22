package dev.zsskayr.merlins_inferno.client.mikhael;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

import dev.zsskayr.merlins_inferno.client.combat.clip.Skeleton;
import dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity;

/**
 * Mikha'el's geometry and texture, posed by {@link MikhaelAnimator} rather than by GeckoLib's controllers: every frame
 * each bone is set to where the clip of the server's move has it at the move's own tick.
 */
public class MikhaelModel extends GeoModel<MikhaelEntity> {
    private GeoBone[] bones;
    private GeoBone anchor;
    private MikhaelRig boundTo;

    @Override
    public ResourceLocation getModelResource(MikhaelEntity entity) {
        return MikhaelRig.MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(MikhaelEntity entity) {
        return MikhaelRig.TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(MikhaelEntity entity) {
        return MikhaelRig.ANIMATION;
    }

    @Override
    public void setCustomAnimations(MikhaelEntity entity, long instanceId, AnimationState<MikhaelEntity> state) {
        MikhaelRig rig = MikhaelRig.get();
        if (rig == null) return;
        GeoBone[] bones = bones(rig);
        float[] pose = MikhaelAnimator.of(entity, rig).frame(entity, state.getPartialTick());
        for (int i = 0; i < bones.length; i++) {
            GeoBone bone = bones[i];
            if (bone == null) continue;
            BoneSnapshot rest = bone.getInitialSnapshot();
            if (rest == null) continue;
            int at = i * Skeleton.CHANNELS;
            // An animation file's angles reach a bone with X and Y turned about, over the angle the model rests at.
            bone.setRotX(rest.getRotX() - pose[at] * Mth.DEG_TO_RAD);
            bone.setRotY(rest.getRotY() - pose[at + 1] * Mth.DEG_TO_RAD);
            bone.setRotZ(rest.getRotZ() + pose[at + 2] * Mth.DEG_TO_RAD);
            bone.setPosX(pose[at + 3]);
            bone.setPosY(pose[at + 4]);
            bone.setPosZ(pose[at + 5]);
        }
    }

    /** GeckoLib's bones in the rig's order; looked up again whenever either side has been reloaded. */
    private GeoBone[] bones(MikhaelRig rig) {
        GeoBone root = getAnimationProcessor().getBone("root");
        if (this.bones == null || this.boundTo != rig || this.anchor != root) {
            this.bones = new GeoBone[rig.skeleton.size()];
            for (int i = 0; i < this.bones.length; i++) this.bones[i] = getAnimationProcessor().getBone(rig.skeleton.name(i));
            this.anchor = root;
            this.boundTo = rig;
        }
        return this.bones;
    }
}
