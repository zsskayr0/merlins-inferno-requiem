package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.HydeCloud.Kind;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGale;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

/**
 * The charge of one Hyde as it is seen: it chars, fire breaks out of the cracks in its coat, its skull stands in flames, those of
 * its back lie down in the wind and its paws set the ground alight ({@link HydeStride}). Out of breath it burns its own blood, red,
 * and bleeds as it runs. A low fire is less of all that. When it lets go the fire dies on it where it is. Told from what the server
 * says of it alone. Lengths are a grown one's, in blocks, and paces in blocks a second.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class HydeCharge {
    private static final Map<HydeEntity, HydeCharge> ALL = new WeakHashMap<>();
    /** What is left of its colours as it chars. */
    private static final float RED = .22F, GREEN = .14F, BLUE = .11F;
    private static final ResourceLocation WHITE = CoatPaint.at("textures/particle/white.png");
    private static final ResourceLocation[] GORE = java.util.stream.IntStream.range(0, 16).mapToObj(i -> at("gore_" + i)).toArray(ResourceLocation[]::new);
    /** What burns on it, of fire and of blood. */
    private record Look(ResourceLocation edge, ResourceLocation[] shades, ResourceLocation[] cracks, int haze, int glint) {
        private static Look of(String name, int haze, int glint) { return new Look(at(name + "edge"), eight(name + "shade_"), eight(name + "crack_"), haze, glint); }
        private static ResourceLocation[] eight(String name) { return java.util.stream.IntStream.range(0, 8).mapToObj(i -> at(name + i)).toArray(ResourceLocation[]::new); }
    }
    private static ResourceLocation at(String name) { return CoatPaint.at("textures/entity/hyde/charge/" + name + ".png"); }
    private static final Look FIRE = Look.of("", 0xFF6B14, 0xFFF2B3), BLOOD = Look.of("blood_", 0xB30D0F, 0xFF7552);
    /** Texels a side of its edge and shades, which repeat, and of the coat. */
    private static final float TILE = 64, COAT_WIDE = 256, COAT_HIGH = 128;
    /** How far behind each echo is, how far gone, and how dark. */
    private static final float[] ECHO = {.5F, 1.1F}, DEEP = {1, .83F};
    private static final int[] GONE = {4, 5};
    /** Ticks for which the light of its eyes hangs in the air where they were: some four blocks at the pace of a charge, and nothing where it stands. */
    static final double GAZE = 1.4;
    /** How far that is drawn outwards and upwards for each block of it, or it would run through its shoulders. */
    private static final double GAZE_OUT = .29, GAZE_UP = .075;
    /** Ticks after it for which its cloud is still about. */
    private static final int LINGERS = 30;
    /** Beyond this many blocks from the eye none of it is made. */
    static final double FAR = 96;

    /** Where an eye was in the world, the way out from its head on that side, and when, in ticks. */
    record Glint(Vec3 at, Vec3 out, double time) {}
    /** A place of the line that it draws, and how much of its light is left there. */
    record Gaze(Vec3 at, float left) {}

    /** What this frame has of it, as the eye is at nought; and what the last ticks had, as it is at nought itself. */
    private final HydeSilhouette now = new HydeSilhouette();
    private final ArrayDeque<HydeSilhouette> past = new ArrayDeque<>();
    private final List<ArrayDeque<Glint>> glints = List.of(new ArrayDeque<>(), new ArrayDeque<>());
    private final Map<Integer, Integer> struck = new HashMap<>();
    private final double[] due = new double[Part.values().length];
    private enum Part { SKULL, MANE, SMOKE, BANK, DRIP, EMBERS, EARTH, TREAD }
    private Vec3 pace = Vec3.ZERO, ahead = new Vec3(0, 0, 1);
    private boolean charging, fresh, low, bled;
    /** From nought, for fire, to 1, for blood; and how much of all of it is made at that distance from the eye. */
    private float blood, share = 1;
    private HydeSilhouette.Hearths hearths;
    private int found = -1;
    private float dark, darkBefore, flare, flareBefore;
    private int kept = -1, over;
    /** The way it ran, as it last did. */
    private Vec3 ran = new Vec3(0, 0, 1);

    private HydeCharge() {}

    /** The one there is something to show of, or null. */
    static HydeCharge of(HydeEntity hyde) { return ALL.get(hyde); }
    static void forgetAll() { ALL.clear(); }

    // ---- by the tick

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof HydeEntity hyde) || !(hyde.level() instanceof ClientLevel level)) return;
        boolean on = hyde.flame() != HydeFlame.Burn.OFF && hyde.isAlive() && !hyde.isInvisible();
        HydeCharge charge = on ? ALL.computeIfAbsent(hyde, h -> new HydeCharge()) : ALL.get(hyde);
        if (charge == null) return;
        charge.tick(level, hyde, on);
        if (!on && charge.over > LINGERS) ALL.remove(hyde);
    }

    private void tick(ClientLevel level, HydeEntity hyde, boolean on) {
        Vec3 went = hyde.position().subtract(hyde.xo, hyde.yo, hyde.zo);
        pace = went.lengthSqr() > 64 ? Vec3.ZERO : went; // farther in a tick than it can run: it was put there
        ahead = pace.horizontalDistanceSqr() > .04 ? pace.normalize() : Vec3.directionFromRotation(0, hyde.yBodyRot);
        darkBefore = dark;
        flareBefore = flare;
        boolean was = low;
        low = on && hyde.flame() == HydeFlame.Burn.LOW;
        dark = Mth.approach(dark, on ? low ? .74F : 1 : 0, on ? .3F : .075F);
        flare *= .74F;
        float size = hyde.getScale();
        RandomSource random = level.random;
        double off = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(hyde.position());
        boolean near = off < FAR, bleeds = on && hyde.bleeding();
        share = off < 32 ? 1 : off < 64 ? .5F : .25F;
        if (on && !charging) {
            flare = 1;
            blood = 0;
            if (near) burst(level, hyde.position().add(0, .35 * size, 0), low ? 14 : 34, low ? 5 : 8, 0, size, random);
        } else if (was && on && !low) flare = .6F;
        if (bleeds && !bled && near) torn(level, hyde, size, random);
        // what dies on it dies in the colour that it burned in
        if (on) blood = Mth.approach(blood, bleeds ? 1 : 0, .175F);
        if (!on && charging) let(level, hyde, near, size, random);
        charging = on;
        bled = bleeds;
        over = on ? 0 : over + 1;
        if (on) ran = ahead;
        if (near && dark > .05F) burn(level, hyde, size, random);
        if (near && hyde.charging()) strikes(level, hyde, size, random);
    }

    /** How much of its fire its skull stands in at so many blocks a second: less while it stands still, all of it from a trot. */
    static double skull(double speed) { return Mth.lerp(HydeCloud.smooth(speed / 14), .68, 1); }
    /** How much fire there is: half of it when it burns low, and less and less once it is let go. */
    double much() { return dark * (charging ? low ? .5 : 1 : .7); }
    /** Whether its paws set the ground alight. */
    boolean treads() { return dark > .3F; }

    /** Tongues that the wind lays flat as it runs and that stand up as soon as it stops, and what else comes off it. */
    private void burn(ClientLevel level, HydeEntity hyde, float size, RandomSource random) {
        Vec3 at = hyde.position(), back = ahead.scale(-1), right = right(), body = Vec3.directionFromRotation(0, hyde.yBodyRot);
        double much = much(), w = Math.min(1.2, pace.horizontalDistance() / 3);
        HydeSilhouette skin = past.peekFirst();
        if (skin != null && skin.faces() > 0 && hyde.tickCount - kept < 5) {
            if (found != kept) {
                hearths = skin.hearths(body.toVector3f(), new Vector3f((float) -body.z, 0, (float) body.x), size);
                found = kept;
            }
            // its skull stands in flames of its own, which keep up with it whatever the wind does
            double full = skull(pace.horizontalDistance() * 20);
            for (int i = some(Part.SKULL, 13 * much * full); i > 0; i--) {
                Vec3 on = pick(skin, hearths.skull(), random);
                double side = on.dot(right) < 0 ? -1 : 1;
                HydeCloud tongue = puff(level, Kind.RAG, at.add(on).add(way(right, back, side * .06, between(random, 0, .14), between(random, -.05, .2), size)),
                        way(right, back, side * between(random, .1, .9), between(random, 2, 4.6) * full, between(random, 1, 4.5) * w, size), between(random, .32, .55) * full, between(random, .45, .8) * full, between(random, .16, .32), .12, size).hot();
                if (random.nextFloat() < .45F) tongue.over();
            }
            // the rest lies low along its back and leaves by the sides, or whoever rides it would see nothing
            for (int i = some(Part.MANE, 6.5 * much); i > 0; i--) {
                Vec3 on = pick(skin, hearths.back(), random);
                double side = random.nextBoolean() ? 1 : -1, flat = on.dot(body) < .8 * size ? w : 0;
                puff(level, Kind.RAG, at.add(on).add(way(right, back, side * .22 * flat, .02, 0, size)),
                        way(right, back, between(random, -.7, .7) + side * 2.2 * flat, between(random, 1.6, 3.4) * (1.25 - .55 * w) * (1 - .6 * Math.min(1, flat)), between(random, 5, 11) * w, size),
                        between(random, .34, .56), between(random, .55, 1), between(random, .18, .36), .8, size).hot();
            }
            for (int i = some(Part.SMOKE, 1.7 * much * (.35 + .65 * w)); i > 0; i--) {
                double side = random.nextBoolean() ? 1 : -1;
                puff(level, Kind.BILLOW, at.add(pick(skin, hearths.back(), random)).add(way(right, back, side * .5 * w, .1, .9 * w, size)),
                        way(right, back, side * between(random, .8, 2.4) * w, between(random, .5, 1.6), between(random, 6, 12) * w, size), between(random, .35, .55), between(random, .9, 1.5), between(random, .35, .6), 1, size).start(.55F);
            }
            for (int i = blood > .5F ? some(Part.DRIP, 9.5 * much) : 0; i > 0; i--) {
                Vec3 on = new Vec3(skin.corner(random));
                drop(level, at.add(on), way(right, back, between(random, -.9, .9) + on.dot(right) / size * 1.4, between(random, -.2, 1.6), between(random, 1, 9) * w, size), between(random, .036, .1), size, random);
            }
            for (int i = some(Part.EMBERS, 4.25 * much); i > 0; i--) {
                Vec3 on = pick(skin, random.nextFloat() < .4F ? hearths.skull() : hearths.back(), random);
                ember(level, at.add(on), way(right, back, between(random, -1.4, 1.4) + on.dot(right) / size * 2, between(random, 1, 4.5), between(random, 3, 10) * w, size), between(random, .036, .09), between(random, .35, .9), 1.1, -1.5, size, random.nextFloat() < .45F);
            }
        }
        if (w > .5 && !low) for (int i = some(Part.BANK, 3 * much); i > 0; i--) {
            double side = random.nextBoolean() ? 1 : -1;
            puff(level, random.nextBoolean() ? Kind.RAG : Kind.BILLOW, at.add(way(right, back, side * between(random, .5, .95), between(random, .12, .4), between(random, -.9, 1.4), size)).subtract(pace.scale(random.nextDouble() * .3)),
                    way(right, back, side * between(random, 1, 2.6), between(random, .3, 1.2), between(random, 8, 15), size), between(random, .45, .7), between(random, 1, 1.7), between(random, .28, .5), 1.1, size).hot();
        }
        if (charging && w > .13) for (int i = some(Part.EARTH, 1.5); i > 0; i--)
            WyvernGale.hoofs(level, at.add(way(right, back, between(random, -.45, .45), .1, between(random, -.7, .9), size)).subtract(pace.scale(random.nextDouble())), back, size);
    }
    private static Vec3 pick(HydeSilhouette skin, int[] of, RandomSource random) { return new Vec3(of.length == 0 ? skin.corner(random) : skin.corner(of[random.nextInt(of.length)])); }

    /** A paw comes down there, on that side of it: fire bursts out from under it, and blood if it is that which burns. */
    void lands(ClientLevel level, Vec3 paw, double side, float size) {
        RandomSource random = level.random;
        Vec3 back = ahead.scale(-1), right = right(), still = back.scale(pace.length() * 11);
        for (int i = (int) Math.round(9 * much() * share() * share); i > 0; i--) {
            double a = random.nextDouble() * Math.PI * 2, c = Math.cos(a), s = Math.sin(a);
            puff(level, Kind.RAG, paw.add(way(right, back, c * .15, .1, s * .15, size)), way(right, back, c * 2.6 + side, between(random, 1.4, 3.4), s * 2.6, size).add(still),
                    between(random, .3, .45), between(random, .6, 1.05), between(random, .2, .34), 2, size).hot();
        }
        if (blood > .5F) gush(level, paw.add(0, .3 * size, 0), 12, 4.2, pace.length() * 5, size, random);
    }
    /** And stays there for a tick. */
    void stands(ClientLevel level, Vec3 paw, double side, float size) {
        RandomSource random = level.random;
        Vec3 back = ahead.scale(-1), right = right();
        for (int i = some(Part.TREAD, 7.5 * much()); i > 0; i--)
            puff(level, Kind.RAG, paw.add(way(right, back, between(random, -.12, .12), between(random, .06, .2), 0, size)).subtract(pace.scale(random.nextDouble())),
                    way(right, back, side * between(random, 0, 1.5), between(random, 1, 2.8), 0, size).add(back.scale(pace.length() * 20 * between(random, .55, .9))), between(random, .28, .46), between(random, .5, .95), between(random, .18, .34), 2.4, size).hot();
    }

    /** Its breath is gone: it tears open, and the fire goes over to its blood. */
    private void torn(ClientLevel level, HydeEntity hyde, float size, RandomSource random) {
        blood = Math.max(blood, .5F);
        flare = Math.max(flare, .7F);
        Vec3 at = hyde.position();
        burst(level, at.add(ahead.scale(size)).add(0, .9 * size, 0), 22, 7, 2, size, random);
        gush(level, at.add(ahead.scale(1.2 * size)).add(0, 1.1 * size, 0), 46, 6.5, 6, size, random);
        gush(level, at.add(ahead.scale(-.6 * size)).add(0, size, 0), 30, 5, 6, size, random);
    }
    /** Blood flung out of one place, and that fast backwards. */
    private void gush(ClientLevel level, Vec3 at, int n, double fast, double back, float size, RandomSource random) {
        for (int i = (int) (n * share() * share); i > 0; i--) {
            double a = random.nextDouble() * Math.PI * 2, h = between(random, .3, 1);
            drop(level, at, new Vec3(Math.cos(a) * fast * h, between(random, .6, 1) * fast * .7, Math.sin(a) * fast * h).scale(size).subtract(ahead.scale(back * random.nextDouble())), between(random, .05, .14), size, random);
        }
    }

    /** Whoever it runs over goes up in a burst of it. What was hurt just now, before it, was hurt by it. */
    private void strikes(ClientLevel level, HydeEntity hyde, float size, RandomSource random) {
        struck.values().removeIf(tick -> hyde.tickCount - tick > 12);
        var before = hyde.getBoundingBox().inflate(2.6 * size).expandTowards(pace);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, before, v -> v != hyde && v.hurtTime > 7 && !hyde.hasIndirectPassenger(v))) {
            if (struck.put(victim.getId(), hyde.tickCount) != null) continue;
            HydeVoice.rammed(hyde);
            HydeView.struck(hyde);
            burst(level, victim.position().add(0, victim.getBbHeight() * .45, 0).add(ahead.scale(.6 * size)), low ? 14 : 30, low ? 6 : 9, 3, size, random);
        }
    }

    /** All round, low: as it catches, and as it strikes. */
    private void burst(ClientLevel level, Vec3 at, int n, double fast, double up, float size, RandomSource random) {
        int m = Math.max(4, (int) (n * share() * share));
        for (int i = 0; i < m; i++) {
            double a = (i + random.nextDouble()) / m * Math.PI * 2;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            puff(level, i % 3 > 0 ? Kind.RAG : Kind.BILLOW, at.add(out.scale(between(random, .3, .8) * size)),
                    new Vec3(out.x * fast * between(random, .7, 1.1), between(random, .2, 1.4) + up * random.nextDouble(), out.z * fast * between(random, .7, 1.1)).scale(size),
                    between(random, .4, .7), between(random, 1.2, 1.9), between(random, .3, .5), 1.6, size).hot();
            Vec3 way = new Vec3(between(random, -1, 1), between(random, .1, 1), between(random, -1, 1)).normalize();
            ember(level, at, way.scale(fast * between(random, .6, 1.5) * size), between(random, .06, .14), between(random, .3, .6), 1.6, 6, size, true);
        }
    }

    /** It lets go: some of the fire comes off its skin in rags, which stay where it was. */
    private void let(ClientLevel level, HydeEntity hyde, boolean near, float size, RandomSource random) {
        HydeSilhouette shape = past.peekFirst();
        if (shape == null || hyde.tickCount - kept > 5 || !near) return;
        for (int i = (int) (22 * share() * share); i > 0; i--) {
            Vec3 on = new Vec3(shape.corner(random)), out = new Vec3(on.x, 0, on.z).scale(between(random, .4, 1.4)).add(0, between(random, .2, 1.4) * size, 0);
            HydeCloud rag = new HydeCloud(level, Kind.RAG, hyde.position().add(on), out, Vec3.ZERO, between(random, .4, .6) * size, between(random, 1, 1.6) * size, between(random, .3, .5), 1.4, 0);
            Minecraft.getInstance().particleEngine.add(blood > .5F ? rag.blood() : rag);
        }
    }

    /**
     * What came off it was born with its pace. Once the charge is over nothing of it goes on ahead faster than the Hyde itself, or
     * a cloud of fire would run on by itself after it has stopped.
     */
    static Vec3 held(Vec3 own, Vec3 ahead, double most) {
        double on = own.dot(ahead);
        return on <= Math.max(0, most) ? own : own.subtract(ahead.scale(on - Math.max(0, most)));
    }
    Vec3 held(Vec3 own) { return charging ? own : held(own, ran, pace.dot(ran)); }

    private Vec3 right() {
        Vec3 side = ahead.cross(new Vec3(0, 1, 0));
        return side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
    }
    private static Vec3 way(Vec3 right, Vec3 back, double aside, double up, double behind, float size) { return right.scale(aside).add(back.scale(behind)).add(0, up, 0).scale(size); }
    private HydeCloud puff(ClientLevel level, Kind kind, Vec3 at, Vec3 own, double from, double to, double seconds, double hold, float size) {
        HydeCloud one = new HydeCloud(level, kind, at, own, pace, from * size, to * size, seconds, hold, 0).of(this);
        if (level.random.nextFloat() < blood) one.blood();
        Minecraft.getInstance().particleEngine.add(one);
        return one;
    }
    private void ember(ClientLevel level, Vec3 at, Vec3 own, double wide, double seconds, double hold, double sinks, float size, boolean bright) {
        HydeCloud one = new HydeCloud(level, Kind.EMBER, at, own, pace, wide * size, wide * size, seconds, hold, sinks).of(this);
        if (bright) one.setColor(1, .87F, .5F);
        else one.setColor(1, .5F, .14F);
        Minecraft.getInstance().particleEngine.add(one);
    }
    private void drop(ClientLevel level, Vec3 at, Vec3 own, double wide, float size, RandomSource random) {
        HydeCloud one = new HydeCloud(level, Kind.EMBER, at, own, pace, wide * size, wide * size, 1.6, 1.3, 13).of(this).wet();
        switch (random.nextInt(3)) {
            case 0 -> one.setColor(.56F, .03F, .05F);
            case 1 -> one.setColor(.4F, .015F, .035F);
            default -> one.setColor(.72F, .07F, .07F);
        }
        Minecraft.getInstance().particleEngine.add(one);
    }
    /** How much of it the player's particle setting lets through: enough of it stays to be a cloud. */
    static double share() {
        return switch (Minecraft.getInstance().options.particles().get()) { case ALL -> 1; case DECREASED -> .6; case MINIMAL -> .3; };
    }
    /** How many this tick of what comes at so many a tick. */
    private int some(Part part, double rate) {
        double all = due[part.ordinal()] + rate * share() * share;
        due[part.ordinal()] = all % 1;
        return (int) all;
    }
    private static double between(RandomSource random, double a, double b) { return a + random.nextDouble() * (b - a); }

    // ---- by the frame

    /** Its colour charred, as far as it is. */
    int shade(int colour, float partial) {
        float k = dark(partial);
        return k <= 0 ? colour : FastColor.ARGB32.multiply(colour, FastColor.ARGB32.colorFromFloat(1, Mth.lerp(k, 1, RED), Mth.lerp(k, 1, GREEN), Mth.lerp(k, 1, BLUE)));
    }
    private float dark(float partial) { return Mth.lerp(partial, darkBefore, dark); }

    /** Its faces are about to be drawn, to be told to the silhouette it gives back. */
    HydeSilhouette begin() {
        now.clear();
        fresh = true;
        return now;
    }

    /** Over the body that was just drawn. */
    void draw(PoseStack pose, HydeEntity hyde, MultiBufferSource buffers, float partial, int light) {
        if (!fresh) return;
        fresh = false;
        float size = hyde.getScale(), time = hyde.tickCount + partial, k = dark(partial);
        Look look = blood > .5F ? BLOOD : FIRE;
        Vector3f at = pose.last().pose().getTranslation(new Vector3f());
        // the left eye first, whichever was drawn first and whichever way it goes
        Vec3 body = Vec3.directionFromRotation(0, Mth.rotLerp(partial, hyde.yBodyRotO, hyde.yBodyRot)), aside = new Vec3(-body.z, 0, body.x);
        Vector3f right = aside.toVector3f();
        now.eyes.sort((a, b) -> Float.compare(a.dot(right), b.dot(right)));
        if (dark > .05F && kept != hyde.tickCount && now.faces() > 0) keep(at, hyde.tickCount);
        float far = Math.max(1, at.length());
        if (k > .02F) {
            // what runs down it lies on its coat, and the cracks in that
            if (blood > .02F) coat(buffers, GORE[(int) (time * .43F) % GORE.length], far, .006F, k * blood, light);
            ResourceLocation crack = look.cracks[(int) (time * .3F) % look.cracks.length];
            coat(buffers, crack, far, .009F, k, LightTexture.FULL_BRIGHT);
            float thick = ((low ? .45F : .75F) + 2.6F * Mth.lerp(partial, flareBefore, flare)) * k / 16 * size, scroll = Mth.floor(time * 1.05F) % (int) TILE / TILE;
            VertexConsumer edge = buffers.getBuffer(RenderType.entityCutoutNoCull(look.edge));
            now.outline(thick, (c, uv) -> put(edge, c, uv, 0, scroll, -1));
            // and both once more for their light, which shader packs make glow
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(look.edge));
            now.outline(thick, (c, uv) -> put(glow, c, uv, 0, scroll, 0xFF6E6E6E));
            int dim = Math.round(k * 0x6E);
            VertexConsumer shine = buffers.getBuffer(RenderType.eyes(crack));
            now.seen(0, 0, 0, 1 - .012F / far, true, (c, uv) -> put(shine, c, uv, 1, 1, 0, 0, FastColor.ARGB32.color(255, dim, dim, dim), LightTexture.FULL_BRIGHT));
        }
        if (charging) {
            if (!low) echoes(look, at, buffers, size, k, far, hyde.tickCount);
            Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            for (int i = 0; now.eyes.size() == 2 && i < 2; i++) {
                var glint = glints.get(i);
                glance(glint, new Glint(eye.add(new Vec3(now.eyes.get(i))), aside.scale(i == 0 ? -1 : 1), time));
                trail(look, buffers, eye, gaze(glint, time, size), k, size);
            }
        } else for (var glint : glints) glint.clear();
    }
    /** Something painted all over its coat, that much nearer the eye than this. */
    private void coat(MultiBufferSource buffers, ResourceLocation of, float far, float off, float much, int light) {
        VertexConsumer out = buffers.getBuffer(much > .98F ? RenderType.entityCutoutNoCull(of) : RenderType.entityTranslucent(of));
        int colour = much > .98F ? -1 : Math.round(much * 255) << 24 | 0xFFFFFF;
        now.seen(0, 0, 0, 1 - off / far, true, (c, uv) -> put(out, c, uv, 1, 1, 0, 0, colour, light));
    }
    private void keep(Vector3f at, int tick) {
        kept = tick;
        past.addFirst(now.from(at.x, at.y, at.z));
        if (past.size() > ECHO.length) past.removeLast();
    }

    /**
     * Its own shape torn off backwards, farther off than the body so that none of it comes before that. From behind it would only be
     * in its rider's way: the more it is seen from the side, the more there is of it. Where it stands there is none.
     */
    private void echoes(Look look, Vector3f at, MultiBufferSource buffers, float size, float k, float far, int tick) {
        Vector3f to = new Vector3f(at).div(far), along = ahead.toVector3f();
        float aside = new Vector3f(to).cross(along).length(), runs = (float) HydeCloud.smooth(pace.length() * 20 / 25), much = (float) HydeCloud.smooth((aside - .3) / .5) * runs;
        if (much <= .05F) return;
        int i = 0;
        for (HydeSilhouette shape : past) {
            float off = ECHO[i] * k * runs * size, u = tick * 23 % 64 / TILE, v = (tick * 41 + i * 19) % 64 / TILE;
            int stage = Math.round(Mth.lerp(much, look.shades.length - 1, GONE[i])), deep = Math.round(DEEP[i] * 255), colour = FastColor.ARGB32.color(255, deep, deep, deep);
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(look.shades[stage]));
            shape.seen(at.x - along.x * off, at.y - along.y * off, at.z - along.z * off, 1 + (1.5F + i * .3F) / far, false, (c, uv) -> put(out, c, uv, u, v, colour));
            i++;
        }
    }

    /** An eye is there now: the newest place of its line. Those that have gone dark are dropped, but for one to end the line at. */
    static void glance(ArrayDeque<Glint> glint, Glint now) {
        // it was not drawn for a while, or was put elsewhere
        if (!glint.isEmpty() && (now.time < glint.getFirst().time || now.time - glint.getFirst().time > 4 || now.at.distanceToSqr(glint.getFirst().at) > 64)) glint.clear();
        // several frames within a moment are one place
        if (glint.size() > 1 && glint.getFirst().time - glint.stream().skip(1).findFirst().orElseThrow().time < .1) glint.removeFirst();
        glint.addFirst(now);
        while (glint.size() > 2 && now.time - glint.stream().skip(glint.size() - 2).findFirst().orElseThrow().time > GAZE) glint.removeLast();
    }
    /**
     * The line that an eye draws: where it was, so it is as long as it was fast and bends as it turned, and there is none of it where
     * it stands. From the eye backwards.
     */
    static List<Gaze> gaze(ArrayDeque<Glint> glint, double time, double size) {
        List<Gaze> line = new ArrayList<>();
        Glint before = null;
        double far = 0;
        for (Glint g : glint) {
            double left = 1 - (time - g.time) / GAZE;
            Vec3 at = g.at;
            if (before != null) {
                double had = 1 - (time - before.time) / GAZE;
                if (left < 0) at = before.at.lerp(g.at, had / (had - left)); // it ends between the two
                far += at.distanceTo(before.at);
            }
            line.add(new Gaze(at.add(g.out.scale(GAZE_OUT * far)).add(0, GAZE_UP * far, 0), (float) Math.max(0, left)));
            if (left <= 0) break;
            before = g;
        }
        // the sway of its head alone is no trail
        float much = (float) HydeCloud.smooth((far / size - .35) / .9);
        return much <= .02F ? List.of() : line.stream().map(g -> new Gaze(g.at, g.left * much)).toList();
    }
    private void trail(Look look, MultiBufferSource buffers, Vec3 eye, List<Gaze> line, float k, float size) {
        if (line.size() < 2) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        Vector3f before = line.getFirst().at.subtract(eye).toVector3f();
        float had = line.getFirst().left;
        for (Gaze g : line.subList(1, line.size())) {
            Vector3f p = g.at.subtract(eye).toVector3f(), side = new Vector3f(p).sub(before).cross(before);
            if (side.lengthSquared() > 1e-8F) {
                side.normalize();
                strip(out, before, p, side, .09F * size, had, g.left, look.haze, .6F * k);
                strip(out, before, p, side, .035F * size, had, g.left, look.glint, .95F * k);
            }
            before = p;
            had = g.left;
        }
    }
    private static void strip(VertexConsumer out, Vector3f a, Vector3f b, Vector3f side, float wide, float from, float to, int rgb, float much) {
        float w = wide * (.25F + .75F * from), n = wide * (.25F + .75F * to);
        int first = Math.round(much * from * 255) << 24 | rgb, last = Math.round(much * to * 255) << 24 | rgb;
        corner(out, a.x - side.x * w, a.y - side.y * w, a.z - side.z * w, first, .5F, .5F);
        corner(out, a.x + side.x * w, a.y + side.y * w, a.z + side.z * w, first, .5F, .5F);
        corner(out, b.x + side.x * n, b.y + side.y * n, b.z + side.z * n, last, .5F, .5F);
        corner(out, b.x - side.x * n, b.y - side.y * n, b.z - side.z * n, last, .5F, .5F);
    }

    /** A face whose place on the coat is one on a tile that repeats all over it. */
    private static void put(VertexConsumer out, float[] c, float[] uv, float u, float v, int colour) { put(out, c, uv, COAT_WIDE / TILE, COAT_HIGH / TILE, u, v, colour, LightTexture.FULL_BRIGHT); }
    private static void put(VertexConsumer out, float[] c, float[] uv, float wide, float high, float u, float v, int colour, int light) {
        boolean turned = HydeSilhouette.turned(c);
        for (int n = 0; n < 4; n++) {
            int i = turned ? n : 3 - n;
            corner(out, c[i * 3], c[i * 3 + 1], c[i * 3 + 2], colour, uv[i * 2] * wide + u, uv[i * 2 + 1] * high + v, light);
        }
    }
    private static void corner(VertexConsumer out, float x, float y, float z, int colour, float u, float v) { corner(out, x, y, z, colour, u, v, LightTexture.FULL_BRIGHT); }
    /** What burns is as bright from everywhere, and no lamp has a say in it. */
    private static void corner(VertexConsumer out, float x, float y, float z, int colour, float u, float v, int light) {
        out.addVertex(x, y, z, colour, u, v, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
    }
}
