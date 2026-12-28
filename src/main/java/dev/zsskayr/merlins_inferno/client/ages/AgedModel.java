package dev.zsskayr.merlins_inferno.client.ages;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.model.GeoModel;

/**
 * A model with a body for every age. The clips are all played on the bones as they are written, for the adult, and then
 * set down on the body it has: see {@link AgeStand}.
 */
public abstract class AgedModel<T extends GeoAnimatable> extends GeoModel<T> {
    private final ResourceLocation adult;
    private final MountAges ages;
    private BakedGeoModel active;

    protected AgedModel(ResourceLocation adult, MountAges ages) {
        this.adult = adult;
        this.ages = ages;
    }

    /** The body it has, or null for the model's own. */
    public abstract Aged aged(T animal);
    final Map<GeoCube, Aged.Eye> eyes(T animal) {
        Aged aged = aged(animal);
        return aged == null ? ages.eyes() : aged.eyes;
    }

    @Override public final ResourceLocation getModelResource(T animal) {
        Aged aged = aged(animal);
        return aged == null ? adult : aged.model;
    }
    /** The one drawn has its bones moved. A saddle or anything else asked for here is only handed over. */
    @Override public final BakedGeoModel getBakedModel(ResourceLocation where) {
        Aged aged = ages.at(where);
        BakedGeoModel model = aged != null ? aged.baked : GeckoLibCache.getBakedModels().get(where.getPath().startsWith("geo/aged/") ? adult : where);
        if (model == null) throw new IllegalStateException("Unable to find model " + where);
        if ((aged != null || where.equals(adult)) && model != active) {
            getAnimationProcessor().setActiveModel(model);
            active = model;
        }
        return model;
    }

    @Override public final void setCustomAnimations(T animal, long id, AnimationState<T> state) {
        Aged aged = aged(animal);
        if (aged != null && aged.baked != active) aged = null;
        before(animal, aged, state);
        if (aged != null) fit(aged, lift(animal, state.getPartialTick()));
        after(animal, aged, state);
        // Every bone was moved here, also those no clip has: GeckoLib is to put them back before the next.
        if (aged != null) for (GeoBone bone : aged.bones) bone.resetStateChanges();
    }
    /** What it does over its clip, as the adult would. */
    protected abstract void before(T animal, Aged aged, AnimationState<T> state);
    /** What is done with the whole of it once it stands. */
    protected abstract void after(T animal, Aged aged, AnimationState<T> state);
    /** 0 with the ground under it, 1 where nothing holds its feet. */
    protected abstract double lift(T animal, float partial);

    static void fit(Aged aged, double lift) {
        GeoBone[] bones = aged.bones;
        double[][] pose = new double[bones.length][12];
        for (int i = 0; i < bones.length; i++) {
            GeoBone b = bones[i];
            System.arraycopy(Turn.of(b.getRotX(), b.getRotY(), b.getRotZ()), 0, pose[i], 0, 9);
            pose[i][9] = -b.getPosX();
            pose[i][10] = b.getPosY();
            pose[i][11] = b.getPosZ();
        }
        AgeStand stand = AgeStand.of(aged.body, pose, lift);
        for (int i = 0; i < bones.length; i++) {
            GeoBone b = bones[i];
            double[] o = stand.bone(i), r = Turn.angles(o, b.getRotX(), b.getRotY(), b.getRotZ());
            b.updateRotation((float) r[0], (float) r[1], (float) r[2]);
            b.updatePosition((float) -o[9], (float) o[10], (float) o[11]);
        }
        // the ears of a new-born hang
        double flop = aged.body.flop;
        if (flop > 0) for (int side = -1; side <= 1; side += 2) {
            int e = aged.body.rig.bone(side > 0 ? "ear_L" : "ear_R");
            if (e < 0) continue;
            GeoBone b = bones[e];
            double[] m = Turn.mul(Turn.of(b.getRotX(), b.getRotY(), b.getRotZ()), Turn.of(26 * flop * Mth.DEG_TO_RAD, -side * 10 * flop * Mth.DEG_TO_RAD, -side * 34 * flop * Mth.DEG_TO_RAD)),
                    r = Turn.angles(m, b.getRotX(), b.getRotY(), b.getRotZ());
            b.updateRotation((float) r[0], (float) r[1], (float) r[2]);
        }
    }
}
