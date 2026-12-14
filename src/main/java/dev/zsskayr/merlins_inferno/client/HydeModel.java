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

    @Override public void setCustomAnimations(HydeEntity entity, long id, AnimationState<HydeEntity> state) {
        float partial = state.getPartialTick();
        float turn = entity.motion().turn(partial);
        float load = entity.motion().load(partial);
        float open = entity.getPatagiumOpen(partial);
        float bank = turn * (2 + 10 * open) * Mth.DEG_TO_RAD;
        // All affected channels have explicit keys, including at rest.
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
