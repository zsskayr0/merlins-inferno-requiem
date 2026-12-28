package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.ages.Aged;
import dev.zsskayr.merlins_inferno.client.ages.AgedModel;
import dev.zsskayr.merlins_inferno.client.ages.MountAges;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;

/**
 * One rig and one animation library (Motion 01, 87 clips, the young ones' own and what it does fallen) for all coats and ages. Nothing is
 * posed in code but what it does with another mount: the entity's controller picks the clip and the clip is played as authored, on the body of its age.
 */
public final class KrandalModel extends AgedModel<KrandalEntity> {
    private static final ResourceLocation MODEL = asset("geo/krandal.geo.json");
    private static final ResourceLocation ANIMATION = asset("animations/krandal.animation.json"), YOUNG = asset("animations/krandal_young.animation.json"),
            FALLEN = asset("animations/krandal_fallen.animation.json");

    public KrandalModel() { super(MODEL, MountAges.KRANDAL); }

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }

    @Override public Aged aged(KrandalEntity entity) { return MountAges.KRANDAL.of(entity.ageDays(), entity.female()); }
    @Override public ResourceLocation getTextureResource(KrandalEntity entity) {
        Aged aged = aged(entity);
        ResourceLocation coat = KrandalPaint.body(entity.coat());
        return aged == null ? coat : aged.skin(coat, entity.coat().pigment());
    }
    @Override public ResourceLocation getAnimationResource(KrandalEntity entity) { return ANIMATION; }
    @Override public ResourceLocation[] getAnimationResourceFallbacks(KrandalEntity entity) { return new ResourceLocation[]{YOUNG, FALLEN}; }
    @Override protected double lift(KrandalEntity entity, float partial) { return entity.motion().lift(partial); }

    /** Added to what the clip gives the bone this frame. Only for bones every clip keys: nothing is left behind on those. */
    private void add(String name, float pitch) {
        getBone(name).ifPresent(bone -> bone.setRotX(bone.getRotX() + pitch));
    }

    @Override protected void before(KrandalEntity entity, Aged aged, AnimationState<KrandalEntity> state) {
        var body = getBone("body").orElse(null);
        var mc = net.minecraft.client.Minecraft.getInstance();
        // Seen from its own back through the rider's eyes, the roll is not turned: the animal stays level under the
        // view, for that one player. Everyone else, and the same player from outside, sees it go round.
        if (body != null && mc.player != null && mc.player.getVehicle() == entity && mc.options.getCameraType().isFirstPerson())
            body.setRotZ(0);
        // Fallen in the lava with somebody on its back, it only lists: all the way over it would hold them under.
        else if (body != null) {
            float over = entity.motion().over(state.getPartialTick());
            if (over < 1) body.setRotZ(body.getRotZ() * over);
        }
    }

    /** The clips are played as authored. The whole of it goes with its line and the ground, and the riders are told where the body has gone. */
    @Override protected void after(KrandalEntity entity, Aged aged, AnimationState<KrandalEntity> state) {
        var root = getBone("root").orElse(null);
        var body = getBone("body").orElse(null);
        var thorax = getBone("thorax").orElse(null);
        if (root != null && body != null) {
            // The whole animal is tipped to the line it is really swimming. Whatever tilt the clip gives the body is
            // taken back out, so the two never add up; turned on the root, a roll still turns about its own length.
            // Set outright, never added to what the bone holds: no clip keys the root's tilt or its place, so nothing
            // puts them back between frames and an added value would pile up, frame after frame.
            float line = entity.pitch(state.getPartialTick());
            float turn = line == 0 ? 0 : line - body.getRotX() * Math.min(1, Math.abs(line) * 6);
            // And leant into its turns, as far as it is turning and going. The same rule: set, never added.
            // Negative on the bone: that is the side that drops the shoulder on the inside of the turn.
            float bank = -entity.bank(state.getPartialTick()) * (float) (Math.PI / 180);
            // On land it lies to the ground it is on: tipped to the slope between hips and shoulders and set down
            // onto it, the neck and the tail let down, or held up, to what is under them.
            float partial = state.getPartialTick(), size = Math.max(.1F, entity.getScale());
            float snout = entity.ground(0, partial), chest = entity.ground(1, partial), hips = entity.ground(2, partial),
                    rump = entity.ground(3, partial), fin = entity.ground(4, partial), drop = 0;
            if (snout != 0 || chest != 0 || hips != 0 || rump != 0 || fin != 0) {
                double[] at = KrandalEntity.GROUND_AT;
                float span = (float) (at[1] - at[2]) * size, rise = (chest - hips) / span, most = .7F;
                turn += Mth.clamp((float) Math.atan2(chest - hips, span), -.6F, .6F);
                drop = hips + rise * (float) (-3 / 16.0 - at[2]) * size;
                float nod = Mth.clamp((float) Math.atan2(snout - (hips + rise * (float) (at[0] - at[2]) * size), (at[0] - at[1]) * size), -most, most);
                float sag = Mth.clamp((float) Math.atan2(hips + rise * (float) (at[3] - at[2]) * size - rump, (at[2] - at[3]) * size), -most, most);
                float end = Mth.clamp((float) Math.atan2(rump + (rump - hips) - fin, (at[3] - at[4]) * size), -most, most);
                // Belly up, what bends it to the ground is the other way round.
                if (entity.motion().turnsOver()) {
                    float up = Mth.cos(body.getRotZ());
                    nod *= up;
                    sag *= up;
                    end *= up;
                }
                add("thorax", nod * .4F);
                add("neck", nod * .6F);
                add("tail_01", sag * .5F);
                add("tail_02", sag * .5F);
                add("tail_04", (end - sag) * .5F);
                add("tail_05", (end - sag) * .5F);
            }
            float y = body.getPivotY(), z = body.getPivotZ(), cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
            float up = y * cos - z * sin, along = y * sin + z * cos;
            root.setRotX(turn);
            root.setRotZ(bank);
            // About the middle of the body, not the ground under it.
            root.setPosX(-up * (float) Math.sin(bank));
            root.setPosY(y - up * (float) Math.cos(bank) + drop / size * 16);
            root.setPosZ(z - along);
            // Round after its own tail, a young one.
            root.setRotY(entity.motion().spin(state.getPartialTick()) * Mth.DEG_TO_RAD);
        }
        if (entity.mood() == dev.zsskayr.merlins_inferno.entity.krandal.KrandalMood.REST && !entity.isVehicle()) {
            // Lying flat out, the tail stirs now and then: a slow sweep to one side and back, at no set time. Added
            // to what the resting clip gives these bones, which it keys every frame, so nothing is left behind.
            float time = entity.tickCount + state.getPartialTick() + entity.getId() * 37;
            int turn = (int) (time / 90);
            long luck = (turn * 0x9E3779B97F4A7C15L + entity.getId()) >>> 40;
            if (luck % 4 == 0) {
                float through = time % 90 / 90, swell = (float) Math.sin(Math.PI * through);
                float sweep = swell * swell * (float) Math.sin(through * Math.PI * (2 + luck % 3)) * ((luck & 8) == 0 ? 1 : -1);
                for (int i = 2; i <= 8; i++) {
                    final float turnBy = sweep * .035F * i;
                    getBone("tail_0" + i).ifPresent(bone -> bone.setRotY(bone.getRotY() + turnBy));
                }
            }
        }
        MountActing.pose(entity, state.getPartialTick(), name -> getBone(name).orElse(null));
        KrandalWake.drawn(entity, state.getPartialTick(), name -> getBone(name).orElse(null));
        if (!entity.isVehicle()) return;
        if (root != null && body != null && thorax != null) KrandalSeat.track(entity, aged, root, body, thorax);
    }
}
