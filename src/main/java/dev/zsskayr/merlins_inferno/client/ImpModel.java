package dev.zsskayr.merlins_inferno.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.ImpEntity;

/**
 * The Imp's GeckoLib model: geometry {@code geo/imp.geo.json}, animations
 * {@code animations/imp.animation.json} (written by {@code scripts/imp/imp_motion.py}; {@code ImpMotion} picks the clip), texture
 * {@code textures/entity/imp/imp.png}. Bone names are the Portuguese ones from the Blockbench
 * source ({@code cabeca}, {@code braco_direito}, ...).
 */
public class ImpModel extends GeoModel<ImpEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/imp.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/imp/imp.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "animations/imp.animation.json");

    @Override
    public ResourceLocation getModelResource(ImpEntity imp) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(ImpEntity imp) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ImpEntity imp) {
        return ANIMATION;
    }

    /** Height (model pixels) the root banks around, so a roll turns the body in place instead of swinging it off its feet. */
    private static final float BANK_CENTRE = 9.0F;

    /**
     * Layers over whatever clip is playing: the bank into turns and the pitch into climbs and drops ({@code ImpMotion}),
     * the free hand clutching stolen loot to its chest, and the head look. Rotations here are the bone's own, whose X
     * and Y turn the other way from the animation file's.
     */
    @Override
    public void setCustomAnimations(ImpEntity imp, long instanceId, AnimationState<ImpEntity> state) {
        super.setCustomAnimations(imp, instanceId, state);
        float partial = state.getPartialTick();
        var motion = imp.motion();
        if (motion.dead()) {
            return;
        }
        float bank = motion.bank(partial) * Mth.DEG_TO_RAD;
        this.getBone("root").ifPresent(root -> {
            root.setRotZ(root.getRotZ() + bank);
            root.setPosX(root.getPosX() - BANK_CENTRE * Mth.sin(bank));
            root.setPosY(root.getPosY() + BANK_CENTRE * (1 - Mth.cos(bank)));
        });
        float lean = motion.lean(partial) * Mth.DEG_TO_RAD;
        this.getBone("corpo").ifPresent(body -> body.setRotX(body.getRotX() - lean));
        // The head holds the horizon through the bank and the lean: the eyes stay on what it wants.
        this.getBone("cabeca").ifPresent(head -> {
            head.setRotZ(head.getRotZ() - bank * .6F);
            head.setRotX(head.getRotX() + lean * .7F);
        });
        this.getBone("cauda").ifPresent(tail -> tail.setRotY(tail.getRotY() + bank * .8F));
        // The loot hand (off hand, braco_esquerdo) hugs the prize to the chest.
        float carry = motion.carry(partial);
        if (carry > .001F) {
            this.getBone("braco_esquerdo").ifPresent(arm -> {
                arm.setRotX(Mth.lerp(carry * .85F, arm.getRotX(), 40 * Mth.DEG_TO_RAD));
                arm.setRotY(Mth.lerp(carry * .85F, arm.getRotY(), 10 * Mth.DEG_TO_RAD));
                arm.setRotZ(Mth.lerp(carry * .85F, arm.getRotZ(), -28 * Mth.DEG_TO_RAD));
            });
        }
        // The head look, eased per imp in ImpMotion (GeckoLib's raw values are unwrapped and unsmoothed).
        float lookYaw = motion.lookYaw(partial) * Mth.DEG_TO_RAD;
        float lookPitch = motion.lookPitch(partial) * Mth.DEG_TO_RAD;
        this.getBone("cabeca").ifPresent(head -> {
            head.setRotX(head.getRotX() - lookPitch);
            head.setRotY(head.getRotY() - lookYaw);
        });
    }
}
