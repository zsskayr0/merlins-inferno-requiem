package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/** One rig and animation library for all coats. The entity's locomotion controller selects the animation clip. */
public final class HydeModel extends GeoModel<HydeEntity> {
    private static final ResourceLocation MODEL = asset("geo/hyde.geo.json");
    private static final ResourceLocation BASALT = asset("textures/entity/hyde/hyde.png");
    private static final ResourceLocation QUARTZ = asset("textures/entity/hyde/quartz.png");
    private static final ResourceLocation CARMITE = asset("textures/entity/hyde/carmite.png");
    private static final ResourceLocation ANIMATION = asset("animations/hyde.animation.json");

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }

    @Override public ResourceLocation getModelResource(HydeEntity entity) { return MODEL; }
    @Override public ResourceLocation getTextureResource(HydeEntity entity) {
        return switch (entity.phenotype()) {
            case BASALT -> BASALT;
            case QUARTZ -> QUARTZ;
            case CARMITE -> CARMITE;
        };
    }
    @Override public ResourceLocation getAnimationResource(HydeEntity entity) { return ANIMATION; }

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
        float breath = e.panting(partial), pant = Mth.sin((entity.tickCount + partial) * 1.15F) * breath;
        yaw("neck", e.yaw(partial) * .45F);
        yaw("head", e.yaw(partial) * .55F);
        pitch("neck", e.neck(partial) + e.pitch(partial) * .4F);
        pitch("head", e.head(partial) + e.pitch(partial) * .6F + pant * .8F);
        pitch("jaw", breath * 9 + pant * 4);
        // The rig's _L side is the one on its right.
        pitch("ear_L", e.ears(partial) + e.ear(true, partial));
        pitch("ear_R", e.ears(partial) + e.ear(false, partial));
    }

    @Override public void setCustomAnimations(HydeEntity entity, long id, AnimationState<HydeEntity> state) {
        float partial = state.getPartialTick();
        float turn = entity.motion().turn(partial);
        float load = entity.motion().load(partial);
        float open = entity.getPatagiumOpen(partial);
        float bank = turn * (2 + 10 * open) * Mth.DEG_TO_RAD;
        // All affected channels have explicit keys, including at rest.
        float held = entity.jumpCharge();
        if (held > 0) crouch(held);
        express(entity, partial);
        getBone("body").ifPresent(body -> {
            body.setRotZ(body.getRotZ() + bank);
            body.setRotX(body.getRotX() + load * .031F - entity.motion().pitch(partial));
            body.setPosY(body.getPosY() + entity.motion().height(partial));
            HydeSeat.track(entity, body);
        });
        getBone("head").ifPresent(head -> {
            head.setRotZ(head.getRotZ() - bank * .72F);
            head.setRotY(head.getRotY() + turn * .12F);
        });
        getBone("tail").ifPresent(tail -> {
            tail.setRotY(tail.getRotY() + turn * (.13F + open * .19F));
            tail.setRotX(tail.getRotX() - load * .09F);
        });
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
