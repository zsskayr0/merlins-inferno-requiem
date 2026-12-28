package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.courser.CourserAge.Stage;
import dev.zsskayr.merlins_inferno.entity.courser.CourserClip;
import dev.zsskayr.merlins_inferno.entity.courser.CourserCoat;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserKind;
import dev.zsskayr.merlins_inferno.entity.courser.CourserPoise;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * A body of its own for each breed, sex and age, all on the same bones, and a set of clips for a grown male, a grown female and each of the three ages of the
 * young. The clips are played as authored; over them only what {@link CourserPoise} says, and what it does with another mount.
 */
public final class CourserModel extends GeoModel<CourserEntity> {
    private static final ResourceLocation[] CLIPS = {clips("male"), clips("female"), clips("baby"), clips("child"), clips("teen")};
    /** By breed, sex and stage. */
    private static final ResourceLocation[][][] BODIES = new ResourceLocation[CourserKind.values().length][2][Stage.values().length];
    static {
        for (CourserKind kind : CourserKind.values()) for (int sex = 0; sex < 2; sex++) for (Stage stage : Stage.values())
            BODIES[kind.ordinal()][sex][stage.ordinal()] = CoatPaint.at("geo/courser/" + kind.id() + (sex == 1 ? "_female_" : "_male_") + stage.body + ".geo.json");
    }
    private static ResourceLocation clips(String of) { return CoatPaint.at("animations/courser_" + of + ".animation.json"); }

    @Override public ResourceLocation getModelResource(CourserEntity courser) { return BODIES[courser.coat().breed.ordinal()][courser.female() ? 1 : 0][Stage.of(courser.ageDays()).ordinal()]; }
    @Override public ResourceLocation getTextureResource(CourserEntity courser) {
        CourserCoat coat = courser.coat();
        return CourserPaint.body(coat, courser.female(), Stage.of(courser.ageDays()));
    }
    @Override public ResourceLocation getAnimationResource(CourserEntity courser) { return CLIPS[CourserClip.set(courser.ageDays(), courser.female())]; }

    /** How much of a look each joint of the neck takes, and the head. */
    private static final String[] NECK = {"neck_1", "neck_2", "neck_3", "neck_4", "head"};
    private static final float[] LOOKS = {.10F, .14F, .18F, .22F, .36F};
    /** What an eyelid does as it comes down, as the clips have it. */
    private static final float LID_OUT = .248F, LID_DOWN = -.024F, LID_BACK = -.067F;

    @Override public void setCustomAnimations(CourserEntity courser, long id, AnimationState<CourserEntity> state) {
        float partial = state.getPartialTick();
        CourserPoise poise = courser.poise();
        float yaw = poise.yaw(partial) * Mth.DEG_TO_RAD, pitch = poise.pitch(partial) * Mth.DEG_TO_RAD, bank = poise.bank(partial) * Mth.DEG_TO_RAD;
        for (int i = 0; i < NECK.length; i++) {
            GeoBone bone = bone(NECK[i]);
            if (bone == null) continue;
            bone.setRotY(bone.getRotY() - yaw * LOOKS[i]);
            bone.setRotX(bone.getRotX() + pitch * LOOKS[i]);
            bone.setRotZ(bone.getRotZ() + bank * .14F); // its head stays the more level of the two
        }
        for (int i = 1; i <= 5; i++) {
            GeoBone tail = bone("tail_" + i);
            if (tail != null) tail.setRotY(tail.getRotY() + bank * .22F);
        }
        GeoBone root = bone("root");
        if (root != null) {
            // no clip has the root: it is set outright, never added to
            root.setRotX(poise.slope(partial));
            root.setRotZ(-bank);
        }
        MountActing.pose(courser, partial, name -> getBone(name).orElse(null));
        if (poise.shut()) for (int side = -1; side <= 1; side += 2) {
            GeoBone lid = bone(side < 0 ? "lid_R" : "lid_L");
            if (lid == null || Math.abs(lid.getPosX()) > .01F) continue; // the clip has them
            lid.setPosX(side * LID_OUT); // they lie inside the eye, and come out over it
            lid.setPosY(LID_DOWN);
            lid.setPosZ(LID_BACK);
        }
        boolean saddle = courser.hasSaddle(), great = courser.twoSeats();
        for (GeoBone bone : getAnimationProcessor().getRegisteredBones()) {
            String name = bone.getName();
            // the Monster Saddle lies further back than the Great one, clear of the neck
            if (name.startsWith("under_saddle_neck")) bone.setHidden(great);
            else if (name.startsWith("under_saddle")) bone.setHidden(saddle);
            else if (name.startsWith("under_great")) bone.setHidden(great);
            // Moved here, also those no clip has: GeckoLib is to put them back before the next.
            bone.resetStateChanges();
        }
        if (courser.isVehicle()) CourserSeat.track(courser, root, bone("body"), bone("saddle_anchor"), bone("saddle_anchor_2"));
    }
    private GeoBone bone(String name) { return getAnimationProcessor().getBone(name); }
}
