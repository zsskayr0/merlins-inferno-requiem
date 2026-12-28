package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.ages.Aged;
import dev.zsskayr.merlins_inferno.client.ages.AgedModel;
import dev.zsskayr.merlins_inferno.client.ages.MountAges;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;

/** One rig and animation library for all coats and ages. The entity's locomotion controller selects the animation clip. */
public final class HydeModel extends AgedModel<HydeEntity> {
    private static final ResourceLocation MODEL = asset("geo/hyde.geo.json");
    private static final ResourceLocation ANIMATION = asset("animations/hyde.animation.json"), YOUNG = asset("animations/hyde_young.animation.json");

    public HydeModel() { super(MODEL, MountAges.HYDE); }

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }

    @Override public Aged aged(HydeEntity entity) { return MountAges.HYDE.of(entity.ageDays(), entity.female()); }
    @Override public ResourceLocation getTextureResource(HydeEntity entity) {
        Aged aged = aged(entity);
        ResourceLocation coat = HydePaint.body(entity.coat());
        return aged == null ? coat : aged.skin(coat, entity.coat().pigment());
    }
    @Override public ResourceLocation getAnimationResource(HydeEntity entity) { return ANIMATION; }
    @Override public ResourceLocation[] getAnimationResourceFallbacks(HydeEntity entity) { return new ResourceLocation[]{YOUNG}; }
    @Override protected double lift(HydeEntity entity, float partial) { return entity.motion().lift(partial); }

    /** Gathering for a bound: the deepest frame of the landing animation, as far as the jump is charged. */
    private void crouch(float held) {
        float depth = 1.25F * held;
        getBone("body").ifPresent(body -> body.setPosY(body.getPosY() - 2.05F * depth));
        pitch("body", 4.8F * depth);
        for (String side : new String[]{"_L", "_R"}) {
            pitch("front" + side, .9F * depth);
            pitch("forearm" + side, -28.8F * depth);
            pitch("hand" + side, 23.1F * depth);
            pitch("hind" + side, 5.1F * depth);
            pitch("shin" + side, 17F * depth);
            pitch("hock" + side, 5.1F * depth);
            pitch("foot" + side, -29.6F * depth);
        }
    }

    /** Degrees as written in the animation file, whose X turns the other way from the bone's. */
    private void pitch(String name, float degrees) {
        getBone(name).ifPresent(bone -> bone.setRotX(bone.getRotX() - degrees * Mth.DEG_TO_RAD));
    }

    /** Likewise for Y: positive turns towards its right. */
    private void yaw(String name, float degrees) {
        getBone(name).ifPresent(bone -> bone.setRotY(bone.getRotY() - degrees * Mth.DEG_TO_RAD));
    }

    /** Where it looks, how it carries its head, its ears and its breath: over whatever clip is playing. */
    private void express(HydeEntity entity, float partial) {
        var e = entity.motion().expression();
        var says = HydeSigns.of(entity, partial);
        // what it means to say goes before whatever it was looking at
        float own = 1 - (float) says.toward();
        float breath = e.panting(partial), pant = Mth.sin((entity.tickCount + partial) * 1.15F) * breath;
        yaw("neck", e.yaw(partial) * .45F * own);
        yaw("head", e.yaw(partial) * .55F * own);
        pitch("neck", e.neck(partial) + e.pitch(partial) * .4F * own);
        pitch("head", e.head(partial) + e.pitch(partial) * .6F * own + pant * .8F);
        pitch("jaw", breath * 9 + pant * 4);
        // The rig's _L side is the one on its right.
        pitch("ear_L", e.ears(partial) + e.ear(true, partial));
        pitch("ear_R", e.ears(partial) + e.ear(false, partial));
        HydeSigns.lay(says, name -> getBone(name).orElse(null));
    }

    private static float bank(HydeEntity entity, float partial) { return entity.motion().turn(partial) * (2 + 10 * entity.getPatagiumOpen(partial)) * Mth.DEG_TO_RAD; }

    @Override protected void before(HydeEntity entity, Aged aged, AnimationState<HydeEntity> state) {
        float partial = state.getPartialTick();
        float turn = entity.motion().turn(partial);
        float load = entity.motion().load(partial);
        float open = entity.getPatagiumOpen(partial);
        float bank = bank(entity, partial);
        // All affected channels have explicit keys, including at rest.
        float held = entity.jumpCharge();
        if (held > 0) crouch(held);
        express(entity, partial);
        getBone("body").ifPresent(body -> {
            body.setRotZ(body.getRotZ() + bank);
            body.setRotX(body.getRotX() + load * .031F);
        });
        getBone("head").ifPresent(head -> {
            head.setRotZ(head.getRotZ() - bank * .72F);
            head.setRotY(head.getRotY() + turn * .12F);
        });
        getBone("tail").ifPresent(tail -> {
            tail.setRotY(tail.getRotY() + turn * (.13F + open * .19F));
            tail.setRotX(tail.getRotX() - load * .09F);
        });
    }

    /** Its legs, hip, knee and paw, in the order the footing counts its paws: the rig's _L side is the one on its right. */
    private static final String[][] LEGS = {{"front_L", "forearm_L", "hand_L"}, {"front_R", "forearm_R", "hand_R"},
            {"hind_L", "shin_L", "foot_L"}, {"hind_R", "shin_R", "foot_R"}};
    /** The most a paw is bent up or down from the clip, in blocks. */
    private static final float BENT_UP = .7F, BENT_DOWN = .3F;

    /**
     * The body lies to the slope it stands on, the neck giving most of it back so the head stays level; then each paw
     * finds its own block under it, and the tail the ground behind.
     */
    private void stand(HydeEntity entity, Aged aged, float partial) {
        var footing = entity.footing();
        float pitch = (float)footing.pitch(partial), roll = (float)footing.roll(partial), plant = (float)footing.plant(partial);
        // the model is drawn at the Hyde's own scale: model units to the block
        float units = 16 / Math.max(.05F, entity.getScale());
        GeoBone[][] legs = new GeoBone[LEGS.length][3];
        Vector3f[] flat = new Vector3f[LEGS.length];
        for (int i = 0; i < LEGS.length; i++) {
            for (int j = 0; j < 3; j++) legs[i][j] = getBone(LEGS[i][j]).orElse(null);
            if (legs[i][2] != null) flat[i] = HydeLegs.joint(legs[i][2]);
        }
        getBone("body").ifPresent(body -> {
            body.setRotX(body.getRotX() + pitch);
            body.setRotZ(body.getRotZ() + roll);
            body.setPosY(body.getPosY() + (float)footing.up(partial) * units);
            HydeSeat.track(entity, aged, body);
        });
        turn("neck", -pitch * .55F, -roll * .6F);
        turn("head", -pitch * .25F, -roll * .3F);
        float tail = (float)footing.tail(partial) / 3;
        for (String joint : new String[]{"tail", "tail_2", "tail_3"}) turn(joint, -tail, 0);
        for (int i = 0; i < LEGS.length; i++) {
            if (flat[i] == null || legs[i][0] == null || legs[i][1] == null) continue;
            Vector3f now = HydeLegs.joint(legs[i][2]);
            // where the paw is drawn is where its ground is read next
            footing.paw(i, now.x / units, -now.z / units);
            if (plant <= .01F) continue;
            float rise = flat[i].y + (float)footing.ground(i, partial) * units - now.y;
            HydeLegs.reach(legs[i][0], legs[i][1], legs[i][2], Mth.clamp(rise, -BENT_DOWN * units, BENT_UP * units) * plant);
            // the paw lies level on its block, not along the back
            legs[i][2].setRotX(legs[i][2].getRotX() - pitch * plant);
            legs[i][2].setRotZ(legs[i][2].getRotZ() - roll * plant);
        }
    }

    private void turn(String name, float pitch, float roll) {
        getBone(name).ifPresent(bone -> {
            bone.setRotX(bone.getRotX() + pitch);
            bone.setRotZ(bone.getRotZ() + roll);
        });
    }

    @Override protected void after(HydeEntity entity, Aged aged, AnimationState<HydeEntity> state) {
        float partial = state.getPartialTick();
        stand(entity, aged, partial);
        // Round after its own tail: no clip turns the root, so it is set and never added to.
        float spin = entity.motion().spin(partial) * Mth.DEG_TO_RAD;
        if (aged != null || spin != 0) getBone("root").ifPresent(root -> root.setRotY(spin));
        MountActing.pose(entity, partial, name -> getBone(name).orElse(null));
        // Both the arm and the membrane follow the same spread joint. Preserve
        // transition snapshots, but tension the skin only after the wrist moves.
        for (String side : new String[]{"_L", "_R"}) {
            getBone("spread" + side).ifPresent(arm -> {
                float extension = Math.min(1, Math.abs(arm.getRotZ()) / Mth.HALF_PI);
                float tension = extension * extension;
                getBone("patagium" + side).ifPresent(skin -> {
                    skin.setScaleY(1 + 19.44F * tension);
                    skin.setScaleZ(1 + .49F * tension);
                });
            });
        }
    }
}
