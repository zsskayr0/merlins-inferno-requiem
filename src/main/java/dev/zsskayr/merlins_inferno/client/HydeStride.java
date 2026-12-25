package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.HydeCloud.Kind;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGale;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

/**
 * What a Hyde does to the ground and the air as it drifts, lands and glides. What the ground gives lies in the world and has the
 * ground's own colour; the air shows only while it is torn, and never in a level glide. In a charge, and for as long as it takes
 * to cool from one, its claws burn and the fire of the charge goes with it; and as it runs alight, each paw burns the ground that it
 * is on, for as long as the animation has it there. Lengths are a grown one's, in blocks.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class HydeStride {
    private static final Map<HydeEntity, HydeStride> ALL = new WeakHashMap<>();
    /** The paws, as their bones are called: the rig's _L side is the one on its right. The hands come first. */
    private static final List<String> PAWS = List.of("hand_L", "hand_R", "foot_L", "foot_R");
    /** Where they are when it is not drawn: aside, to its right, and ahead. */
    private static final double[][] STOOD = {{.6, 1.1}, {-.6, 1.1}, {.5, -.95}, {-.5, -.95}};
    /** Ticks from the end of a charge until nothing of it burns any more; and those it digs in after a hard landing. */
    private static final float COOLS = 30;
    private static final int DIGS = 10;
    /** A drop of less is a step, not a landing. */
    static final double STEP = 1.4;

    private enum Part { GRIT, DUST, SHEET, SPARK, GLOW, RED, SKID, AIR, BURN, WASH, LIFT, CHAFF, FLAME, STRAY }

    /** Its paws as the last frame had them, from where it was then: the middle of each and its lowest corner; and its hands' tips. */
    private final Vec3[] paws = new Vec3[4], tips = new Vec3[2];
    private final double[] lows = new double[4];
    private int posed = -100;
    private final List<List<Vector3f>> corners = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

    private final double[][] due = new double[Part.values().length][4];
    private final WyvernGale.Ground[] under = new WyvernGale.Ground[4];
    private Vec3 pace = Vec3.ZERO, go = new Vec3(0, 0, 1), aside = new Vec3(-1, 0, 0);
    private float heat, size = 1;
    private double peak, down, strain, pull, dive, hard;
    private int turning, digs;
    /** Whether it was seen before, is off the ground, has its skin open, and is near enough to be worth it. */
    private boolean met, air, open, near;
    private HydeMarks marks;
    /** Its fire while that burns the ground, or null; whether what it burned last was blood; and where each paw was on the ground in the frame before, or null. */
    private HydeCharge fire;
    private boolean bled;
    private final Vec3[] prints = new Vec3[4];
    /** The farthest place under its middle that is alight yet. */
    private Vec3 reached;
    /** How near the ground a paw is on it, and the pace in blocks a second under which nothing is left behind. */
    private static final double ON = .06, RUNS = 8;
    private int seen, still;

    private HydeStride() {}

    static void forgetAll() { ALL.clear(); }

    // ---- by the tick

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof HydeEntity hyde && hyde.level() instanceof ClientLevel level) ALL.computeIfAbsent(hyde, h -> new HydeStride()).tick(level, hyde);
    }

    private void tick(ClientLevel level, HydeEntity hyde) {
        Vec3 before = pace, went = hyde.position().subtract(hyde.xo, hyde.yo, hyde.zo);
        pace = went.lengthSqr() > 64 ? Vec3.ZERO : went; // farther in a tick than it can run: it was put there
        HydeMovementState state = hyde.movementState();
        double turn = 0;
        if (pace.horizontalDistanceSqr() > .01) {
            Vec3 way = new Vec3(pace.x, 0, pace.z).normalize();
            if (before.horizontalDistanceSqr() > .01) turn = Math.toDegrees(Math.atan2(way.dot(aside), way.dot(go)));
            go = way;
        } else go = Vec3.directionFromRotation(0, hyde.yBodyRot);
        aside = new Vec3(-go.z, 0, go.x);
        size = hyde.getScale();
        heat = hyde.flame() != HydeFlame.Burn.OFF ? 1 : Math.max(0, heat - 1 / COOLS);
        near = !hyde.isInvisible() && hyde.isAlive() && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(hyde.position()) < HydeCharge.FAR * HydeCharge.FAR;
        if (heat == 1) bled = hyde.bleeding();
        RandomSource random = level.random;
        alight(level, hyde, random);
        landing(level, hyde, state, random);
        drift(level, hyde, state, random);
        glide(level, hyde, state, turn, before, random);
    }

    /** How hard it comes down, from nought to 1, after so many blocks and at so many a second: a glide sets it down softly from any height. */
    static double hard(double drop, double down) {
        return drop < STEP ? 0 : Mth.clamp(Math.min(.22 + .066 * drop, .3 + .7 * (down - 2.4) / 21.6), .15, 1);
    }

    private void landing(ClientLevel level, HydeEntity hyde, HydeMovementState state, RandomSource random) {
        double y = hyde.getY();
        if (digs > 0) digs--;
        if (!met || pace == Vec3.ZERO && !hyde.onGround() || hyde.isInWater() || hyde.isInLava() || hyde.isPassenger() || hyde.onWall() || state.climbing() || state.swimming()) {
            met = true;
            air = false;
            peak = y;
            down = digs = 0;
            return;
        }
        if (!air && hyde.onGround()) {
            peak = y;
            down = 0;
        } else {
            double top = top(level, hyde.getX(), y, hyde.getZ(), 2), gap = Double.isNaN(top) ? 9 : y - top;
            peak = Math.max(peak, y);
            down = Math.max(-pace.y * 20, down - 6);
            if (gap > .6 && !hyde.onGround()) air = true;
            else if (air && (gap < .2 || hyde.onGround() && pace.y > -.05)) {
                air = false;
                hard = hard(peak - y, down);
                peak = y;
                if (hard > 0) HydeVoice.landed(hyde, hard);
                if (hard > 0) HydeView.landed(hyde, hard);
                if (hard > 0 && near) thud(level, hyde, random);
            }
        }
        if (digs > 0 && !air && near) for (int i = 2; i < 4; i++) {
            Vec3 paw = paw(hyde, i);
            WyvernGale.Ground ground = WyvernGale.Ground.under(level, paw, 1);
            if (ground == null || ground.wet()) continue;
            double k = hard * digs / DIGS, fast = speed();
            for (int n = some(Part.SKID, i, 3 * k); n > 0; n--) {
                dust(level, Kind.BILLOW, along(paw, random).add(between(random, -.2, .2), .2, between(random, -.2, .2)), go.scale(fast * between(random, .2, .45)).add(between(random, -2.5, 2.5), between(random, .5, 2), between(random, -2.5, 2.5)),
                        between(random, .45, .7), between(random, 1.4, 2.2), between(random, .4, .7), 3, ground, .92);
                WyvernGale.kick(level, ground, paw, .1, 1, 3, 5, fast * .6, go, size);
            }
        }
    }

    /** The weight of it comes down: a ring that rolls off over the ground, a crown of what it broke, and the marks of four paws. */
    private void thud(ClientLevel level, HydeEntity hyde, RandomSource random) {
        WyvernGale.Ground ground = WyvernGale.Ground.under(level, hyde.position(), 2);
        if (ground == null) return;
        digs = hard > .5 && !ground.wet() ? DIGS : 0;
        Vec3 at = new Vec3(hyde.getX(), ground.top(), hyde.getZ());
        double fast = speed(), carry = fast * .62, body = Mth.clamp(size, .35, 1);
        Vec3 on = go.scale(carry);
        if (!ground.wet()) {
            ring(level, ground, at, (16 + 38 * hard) * body, 6 + 10 * hard, .7 + .45 * hard, carry, random);
            if (hard > .9) ring(level, ground, at, 26 * body, 7, 1.5, carry, random);
        }
        for (int i = (int) ((14 + 34 * hard) * body * HydeCharge.share()); i > 0; i--) {
            Vec3 out = round(random), way = out.scale(between(random, 10, 18) * (.6 + .7 * hard)).add(on);
            streak(level, at.add(out.scale(between(random, .9, 1.6) * size)), way.normalize(), way.length(), .7, random);
        }
        for (int i = 0; i < 12; i++) {
            Vec3 out = round(random), way = out.scale(3 + 3 * hard).add(go.scale(fast * .5));
            WyvernGale.kick(level, ground, at.add(out.scale(between(random, .3, 1) * size)), .15 * size, (int) Math.ceil((2.5 + 9 * hard) * body), 1.5, 5 + 7 * hard, way.length(), way.normalize(), (float) ((.7 + .6 * hard) * size));
        }
        boolean rock = hard(level, ground);
        if (rock) for (int i = (int) ((16 + 34 * hard) * body * HydeCharge.share()); i > 0; i--)
            spark(level, at.add(0, .06, 0), round(random).scale(between(random, 3, 11)).add(go.scale(fast * between(random, .3, .8))).add(0, between(random, 1, 5), 0), random);
        if (heat > 0) for (int i = (int) ((10 + 26 * hard) * heat * body * HydeCharge.share()); i > 0; i--) {
            Vec3 out = round(random);
            red(level, at.add(out.scale(.7 * size)).add(0, .3, 0), out.scale(between(random, 6, 13)).add(on).add(0, between(random, .3, 2), 0), between(random, .45, .7), between(random, 1.2, 1.9), between(random, .3, .5), 2).hot();
            glow(level, at.add(0, .3, 0), out.scale(between(random, 3, 12)).add(go.scale(fast * .4)).add(0, between(random, 1, 6), 0), random);
        }
        if (ground.wet()) return;
        float[] colour = cut(ground, rock);
        int arms = (int) Math.round(3 + 4 * hard), parts = 2 + (int) Math.round(3 * hard);
        for (int i = 0; i < 4; i++) {
            Vec3 paw = paw(hyde, i);
            double top = top(level, paw.x, paw.y, paw.z, 1);
            if (Double.isNaN(top)) continue;
            for (int j = 0; j < arms; j++) {
                double a = (j + random.nextDouble() * .6) / arms * Math.PI * 2;
                Vec3 p = new Vec3(paw.x, top, paw.z);
                List<Vec3> way = new ArrayList<>(List.of(p));
                for (int k = 0; k < parts; k++) {
                    a += between(random, -.6, .6);
                    double l = between(random, .12, .32) * (.6 + .8 * hard) * size, x = p.x + Math.cos(a) * l, z = p.z + Math.sin(a) * l, y = top(level, x, p.y, z, 0);
                    if (Double.isNaN(y) || Math.abs(y - p.y) > .3) break;
                    way.add(p = new Vec3(x, y, z));
                }
                marks(level, hyde).crack(way, (1.8 + 1.6 * hard) * 20, (.03 + .035 * hard) * size, colour, heat);
            }
        }
    }
    private void ring(ClientLevel level, WyvernGale.Ground ground, Vec3 at, double much, double fast, double wide, double carry, RandomSource random) {
        int n = Math.max(3, (int) (much * HydeCharge.share()));
        for (int i = 0; i < n; i++) {
            double a = (i + random.nextDouble()) / n * Math.PI * 2;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            dust(level, i % 3 == 0 ? Kind.RAG : Kind.BILLOW, at.add(out.scale(between(random, .7, 1.3) * size)).add(0, between(random, .15, .4) * size, 0),
                    out.scale(fast * between(random, .75, 1.1) * size).add(go.scale(carry * between(random, .7, 1.2))).add(0, between(random, .2, 1.3), 0),
                    between(random, .55, .85) * wide, between(random, 1.7, 2.7) * wide, between(random, .5, .95) * (.7 + .4 * hard), 3.4, ground, .92);
        }
    }

    // ---- the trail of its fire

    /** What stands and flies up where its paws are, by the tick; where those are is told {@link #tread by the frame}. */
    private void alight(ClientLevel level, HydeEntity hyde, RandomSource random) {
        HydeCharge charge = HydeCharge.of(hyde);
        fire = near && charge != null && charge.treads() && speed() > RUNS && !air && !hyde.isInWater() ? charge : null;
        if (fire == null) {
            java.util.Arrays.fill(prints, null);
            reached = null;
            return;
        }
        HydeTrail trail = HydeTrail.of(level);
        double much = fire.much();
        if (!posed(hyde)) {
            // nobody sees it run: one strip under all of it, for whoever turns round
            java.util.Arrays.fill(prints, null);
            reached = hyde.position();
            for (int side = -1; side < 2; side += 2) trail.scorch.tread(reached.subtract(pace).add(aside.scale(side * .5 * size)), reached.add(aside.scale(side * .5 * size)), go, aside, side * .5 * size, size, trail.time(0));
        }
        for (int i = 0; i < 4; i++) {
            if (prints[i] == null) continue;
            Vec3 paw = paw(hyde, i);
            fire.stands(level, paw, side(i), size);
            for (int n = some(Part.FLAME, i, speed() * .021 * much); n > 0; n--) trail.flame(along(paw, random).add(aside.scale(between(random, -.25, .15) * side(i) * size)), between(random, .45, .95), size);
        }
        // now and then something is thrown clear of it
        for (int n = some(Part.STRAY, 0, speed() / 220, 1); n > 0; n--) {
            Vec3 at = along(hyde.position(), random).add(aside.scale((random.nextBoolean() ? 1 : -1) * between(random, 1, 2) * size)).add(go.scale(between(random, -1, 1.5)));
            trail.scorch.light(at.x, at.y, at.z, trail.time(0));
            if (random.nextBoolean()) trail.scorch.light(at.x + aside.x * .5, at.y, at.z + aside.z * .5, trail.time(0));
            if (random.nextFloat() < .35F) trail.flame(at, between(random, .3, .5), size);
        }
    }
    /** 1 for a paw on its right, -1 for one on its left. */
    private static int side(int paw) { return paw % 2 == 0 ? 1 : -1; }
    /** Its paws as this frame has them: what is on the ground burns it, from where it was in the frame before. */
    private void tread(ClientLevel level, Vec3 at, float partial) {
        HydeTrail trail = HydeTrail.of(level);
        double now = trail.time(partial);
        for (int i = 0; i < 4; i++) {
            if (lows[i] > ON * size) {
                prints[i] = null;
                continue;
            }
            double out = paws[i].dot(aside);
            Vec3 paw = new Vec3(at.x + paws[i].x, at.y, at.z + paws[i].z), middle = paw.subtract(aside.scale(out));
            boolean lands = prints[i] == null;
            trail.scorch.tread(lands ? paw : prints[i], paw, go, aside, out, size, now);
            prints[i] = paw;
            double on = reached == null ? 0 : middle.subtract(reached).dot(go);
            if (lands && i < 2 && on > .5 && on < 7 * Math.max(1, size)) trail.scorch.join(reached, middle, aside, now);
            if (reached == null || on > 0 || on < -12) reached = middle;
            if (!lands) continue;
            fire.lands(level, paw, side(i), size);
            trail.flame(paw, between(level.random, .75, 1), size);
        }
    }

    /** It goes sideways on its claws: three furrows a paw, and all that comes out of them to the outside of the turn. */
    private void drift(ClientLevel level, HydeEntity hyde, HydeMovementState state, RandomSource random) {
        int now = state == HydeMovementState.DRIFT_LEFT ? -1 : state == HydeMovementState.DRIFT_RIGHT ? 1 : 0, was = turning;
        turning = now;
        if (now == 0) {
            if (was == 0) return;
            // the last of it, as it catches itself
            for (int i = 2; i < 4; i++) if (near && under[i] != null) WyvernGale.kick(level, under[i], paw(hyde, i), .15 * size, 13, 6, 6, speed() * .4, go, 1.1F * size);
            if (marks != null) marks.lift();
            return;
        }
        if (!near) return;
        Vec3 out = aside.scale(-now);
        double fast = speed();
        for (int i = 0; i < 4; i++) {
            Vec3 paw = paw(hyde, i);
            WyvernGale.Ground ground = under[i] = WyvernGale.Ground.under(level, paw, 1);
            if (ground == null || low(hyde, i) - ground.top() > .18 * size) continue;
            boolean hind = i > 1, rock = hard(level, ground);
            for (int n = some(Part.GRIT, i, hind ? 3.75 : 1.9, 1); n > 0; n--) {
                Vec3 way = out.scale(between(random, 3, 11)).add(go.scale(fast * between(random, .25, .6)));
                WyvernGale.kick(level, ground, along(paw, random), .15 * size, 1, 1, 7, way.length(), way.normalize(), (hind ? 1.1F : .85F) * size);
            }
            if (!ground.wet()) {
                for (int n = some(Part.DUST, i, hind ? 2.6 : 1.3); n > 0; n--)
                    dust(level, Kind.BILLOW, along(paw, random).add(between(random, -.2, .2) * size, between(random, .12, .4) * size, between(random, -.2, .2) * size), out.scale(between(random, 3, 8)).add(go.scale(fast * between(random, .12, .34))).add(0, between(random, .4, 2), 0),
                            between(random, .5, .8), between(random, 1.7, 2.9), between(random, .5, 1), 3, ground, .92);
                for (int n = some(Part.SHEET, i, hind ? 2.3 : 1); n > 0; n--)
                    dust(level, Kind.RAG, along(paw, random).add(0, between(random, .1, .3) * size, 0), out.scale(between(random, 8, 14)).add(go.scale(fast * between(random, .35, .6))).add(0, between(random, 1, 4), 0),
                            between(random, .45, .7), between(random, 1.2, 1.9), between(random, .22, .4), 2, ground, .92);
            }
            for (int n = rock ? some(Part.SPARK, i, 3.5) : 0; n > 0; n--) spark(level, along(paw, random).add(0, .05, 0), flung(out, fast, random), random);
            for (int n = some(Part.GLOW, i, 1.4 * heat); n > 0; n--) glow(level, along(paw, random).add(0, .05, 0), flung(out, fast, random), random);
        }
        for (int n = some(Part.RED, 0, 3 * heat); n > 0; n--) {
            Vec3 at = hyde.position().add(go.scale(between(random, -1.5, 1.2) * size)).add(aside.scale(between(random, -.6, .6) * size)).add(0, between(random, .3, 1.5) * size, 0);
            red(level, along(at, random), go.scale(fast * between(random, .5, .75)).add(out.scale(between(random, 1, 5))), between(random, .35, .6), between(random, .8, 1.4), between(random, .18, .34), 1.6);
        }
    }
    private Vec3 flung(Vec3 out, double fast, RandomSource random) {
        return out.scale(between(random, 1, 9)).add(go.scale(fast * between(random, .3, .85))).add(between(random, -1, 1), between(random, .6, 5), between(random, -1, 1));
    }

    /** The skin snaps open, strains in a hard turn or as it is pulled out of a dive, and parts the air over the ground when it is low. */
    private void glide(ClientLevel level, HydeEntity hyde, HydeMovementState state, double turn, Vec3 before, RandomSource random) {
        if (state != HydeMovementState.GLIDE) {
            open = false;
            strain = pull = dive = 0;
            return;
        }
        double fast = speed();
        // at most 2.2 degrees a tick, which is what it is told to turn
        strain += ((Math.abs(turn) > 30 ? 0 : Math.copySign(HydeCloud.smooth((Math.abs(turn) - 1.1) / 1), turn)) - strain) * .5;
        dive = Mth.approach((float) dive, (float) HydeCloud.smooth((-pace.y * 20 - 5) / 17), .2F);
        double rising = open ? HydeCloud.smooth((pace.y - before.y - .015) / .04) * HydeCloud.smooth((-before.y * 20 - 4) / 6) : 0;
        pull = Math.max(rising, pull - .12);
        if (!near) return;
        Vec3 at = hyde.position();
        if (!open && hyde.getPatagiumOpen(1) > .9F) {
            open = true;
            if (fast > 8) for (int s = 0; s < 2; s++) {
                Vec3 tip = tip(hyde, s), out = aside.scale(s == 0 ? 1 : -1), root = at.add(out.scale(.4 * size)).add(0, 1.1 * size, 0);
                for (int i = 0; i < 8; i++) {
                    Vec3 v = go.scale(fast * .55).add(out.scale(between(random, 3, 8))).add(0, between(random, 4, 10), 0);
                    line(level, hyde, root.lerp(tip, (i + random.nextDouble()) / 9), v, between(random, 1.4, 2.8), between(random, .010, .022), between(random, .2, .36), .6F);
                }
            }
        }
        for (int n = some(Part.AIR, 0, 2.3 * dive); n > 0; n--)
            line(level, hyde, skin(hyde, random).add(0, .06, 0), go.scale(fast * between(random, .35, .6)).add(0, pace.y * 10 + random.nextDouble() * 2, 0), between(random, 1, 2.6), between(random, .018, .04), between(random, .16, .3), .5F);
        for (int n = some(Part.BURN, 0, 4.5 * dive * heat); n > 0; n--)
            glow(level, skin(hyde, random), go.scale(fast * between(random, .4, .7)).add(between(random, -1, 1), pace.y * 10 + random.nextDouble() * 3, between(random, -1, 1)), random);
        WyvernGale.Ground ground = fast < 10 ? null : WyvernGale.Ground.under(level, at, 4);
        if (ground == null) return;
        double low = HydeCloud.smooth((4.2 - (at.y - ground.top())) / 3.2);
        if (low < .05) return;
        for (int s = 0; s < 2; s++) {
            Vec3 out = aside.scale(s == 0 ? 1 : -1);
            for (int n = some(Part.WASH, s, 3.2 * low); n > 0; n--)
                streak(level, below(at, ground, out, random), out.add(go.scale(between(random, .8, 1.8))).normalize(), between(random, 7, 13), .75 * low, random);
            for (int n = ground.wet() ? 0 : some(Part.LIFT, s, 3.9 * low); n > 0; n--)
                dust(level, random.nextFloat() < .55F ? Kind.RAG : Kind.BILLOW, below(at, ground, out, random).add(out.scale(between(random, -.5, .7) * size)).add(0, between(random, .12, .4), 0),
                        out.scale(between(random, 3, 7)).add(go.scale(fast * between(random, .12, .34))).add(0, between(random, .3, 1.2), 0), between(random, .7, 1.1), between(random, 1.8, 3), between(random, .45, .9), 2.8, ground, .3 + .4 * low);
            for (int n = some(Part.CHAFF, s, 1.3 * low, 1); n > 0; n--) {
                Vec3 way = out.scale(between(random, 2, 6)).add(go.scale(fast * between(random, .1, .35)));
                WyvernGale.kick(level, ground, below(at, ground, out, random), .1, 1, .5, 3.4, way.length(), way.normalize(), .65F);
            }
        }
    }
    /** Somewhere on the ground beside its way, that it came over in this tick. */
    private Vec3 below(Vec3 at, WyvernGale.Ground ground, Vec3 out, RandomSource random) {
        Vec3 by = along(at, random).add(out.scale(between(random, .5, 1.5) * size)).add(go.scale(between(random, -.6, .6)));
        return new Vec3(by.x, ground.top(), by.z);
    }
    private Vec3 skin(HydeEntity hyde, RandomSource random) {
        int s = random.nextInt(2);
        return hyde.position().add(aside.scale((s == 0 ? .35 : -.35) * size)).add(go.scale(between(random, -1, .8) * size)).add(0, between(random, .9, 1.3) * size, 0).lerp(tip(hyde, s), random.nextDouble());
    }

    // ---- what it is made of

    private double speed() { return pace.horizontalDistance() * 20; }
    /** Anywhere on the way it came in this tick. */
    private Vec3 along(Vec3 at, RandomSource random) { return at.subtract(pace.scale(random.nextDouble())); }
    private static double between(RandomSource random, double a, double b) { return a + random.nextDouble() * (b - a); }
    private static Vec3 round(RandomSource random) {
        double a = random.nextDouble() * Math.PI * 2;
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }
    /** How many this tick of what comes at so many a tick, for one of its paws or sides. */
    private int some(Part part, int of, double rate) { return some(part, of, rate, HydeCharge.share()); }
    private int some(Part part, int of, double rate, double share) {
        double all = due[part.ordinal()][of] + rate * share;
        due[part.ordinal()][of] = all % 1;
        return (int) all;
    }

    /** {@code v} in blocks a second, as the world has it; so for all of them. */
    private void dust(ClientLevel level, Kind kind, Vec3 at, Vec3 v, double from, double to, double seconds, double hold, WyvernGale.Ground ground, double much) {
        Minecraft.getInstance().particleEngine.add(new HydeCloud(level, kind, at, v, Vec3.ZERO, from * size, to * size, seconds, hold, 0).dust(ground.dust(), ground.top(), (float) much));
    }
    private HydeCloud red(ClientLevel level, Vec3 at, Vec3 v, double from, double to, double seconds, double hold) {
        HydeCloud one = new HydeCloud(level, Kind.RAG, at, v, Vec3.ZERO, from * size, to * size, seconds, hold, 0);
        Minecraft.getInstance().particleEngine.add(bled ? one.blood() : one);
        return one;
    }
    private void spark(ClientLevel level, Vec3 at, Vec3 v, RandomSource random) { bit(level, at, v, between(random, .036, .08), between(random, .2, .5), 1.4, 9, random.nextBoolean() ? 0xFFC76B : 0xFF7333); }
    private void glow(ClientLevel level, Vec3 at, Vec3 v, RandomSource random) { bit(level, at, v, between(random, .04, .1), between(random, .3, .7), 1.6, -1, random.nextFloat() < .4F ? bled ? 0xFF8C5C : 0xFFDE80 : bled ? 0xED3326 : 0xFF8024); }
    private void bit(ClientLevel level, Vec3 at, Vec3 v, double wide, double seconds, double hold, double sinks, int rgb) {
        HydeCloud one = new HydeCloud(level, Kind.EMBER, at, v, Vec3.ZERO, wide, wide, seconds, hold, sinks);
        one.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
        Minecraft.getInstance().particleEngine.add(one);
    }
    /** A breath of wind along the ground, hardly paler than its dust. */
    private static void streak(ClientLevel level, Vec3 at, Vec3 way, double fast, double much, RandomSource random) {
        WyvernGale.Ground ground = WyvernGale.Ground.under(level, at, 1);
        if (ground != null) WyvernGale.streak(level, new Vec3(at.x, ground.top(), at.z), way, ground, (float) much, fast, between(random, .03, .06), .2F);
    }
    /** Air that it leaves behind: it reaches away from where the Hyde goes on to. */
    private void line(ClientLevel level, HydeEntity hyde, Vec3 at, Vec3 v, double reach, double wide, double seconds, float much) {
        Vec3 way = v.subtract(pace.scale(20));
        if (way.lengthSqr() > .01) marks(level, hyde).air(at, v, way.normalize().scale(reach * size), wide * size, seconds, much);
    }
    /** Its marks, new ones if the old are gone or the game has let go of them. */
    private HydeMarks marks(ClientLevel level, HydeEntity hyde) {
        if (marks != null) {
            still = marks.age() == seen ? still : hyde.tickCount;
            seen = marks.age();
        }
        if (marks == null || !marks.isAlive() || hyde.tickCount - still > 5) {
            Minecraft.getInstance().particleEngine.add(marks = new HydeMarks(level, hyde.position()));
            seen = marks.age();
            still = hyde.tickCount;
        }
        return marks;
    }

    /** Whether claws strike sparks off it instead of sinking in. */
    private static boolean hard(ClientLevel level, WyvernGale.Ground ground) {
        BlockState state = ground.state();
        return state.is(ModTags.Blocks.HYDE_ROAD) || state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.getDestroySpeed(level, ground.at()) >= 1.25F;
    }
    /** The colour of a cut in it: dark where it opens, pale where it is only scratched. */
    static float[] cut(float[] dust, boolean scratched) {
        float[] c = new float[3];
        for (int i = 0; i < 3; i++) c[i] = scratched ? Mth.lerp(.35F, dust[i], 1) : dust[i] * (.23F - .035F * i);
        return c;
    }
    private static float[] cut(WyvernGale.Ground ground, boolean rock) { return cut(ground.dust(), rock || ground.state().is(BlockTags.ICE)); }
    /** The top of the ground there, no higher than a step over {@code near} and at most that many blocks under it, or not a number. */
    private static double top(ClientLevel level, double x, double near, double z, int depth) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(near + .5), Mth.floor(z));
        for (int i = 0; i <= depth + 1; i++, at.move(0, -1, 0)) {
            BlockState state = level.getBlockState(at);
            if (!state.getFluidState().isEmpty()) return Double.NaN;
            if (state.is(Blocks.SNOW)) return at.getY() + state.getValue(SnowLayerBlock.LAYERS) / 8.0;
            var shape = state.getCollisionShape(level, at);
            if (shape.isEmpty()) continue;
            double top = at.getY() + shape.max(Direction.Axis.Y);
            return top > near + .75 ? Double.NaN : top;
        }
        return Double.NaN;
    }

    // ---- by the frame

    /** Which of its paws a bone is, or -1. */
    static int paw(String bone) { return PAWS.indexOf(bone); }

    /** The one that is about to be drawn, if its paws matter now, or null. */
    static HydeStride begin(HydeEntity hyde) {
        HydeStride stride = ALL.get(hyde);
        if (stride == null || !stride.near || stride.turning == 0 && !stride.air && stride.digs == 0 && stride.fire == null && hyde.movementState() != HydeMovementState.GLIDE) return null;
        for (var paw : stride.corners) paw.clear();
        return stride;
    }
    /** One more corner of a paw, as the eye is at nought. */
    void corner(int paw, Vector3f at) { corners.get(paw).add(at); }

    /** It has just been drawn. */
    void frame(HydeEntity hyde, float partial) {
        if (corners.stream().anyMatch(List::isEmpty) || !(hyde.level() instanceof ClientLevel level)) return;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), at = hyde.getPosition(partial), from = eye.subtract(at);
        for (int i = 0; i < 4; i++) {
            Vector3f mean = new Vector3f();
            float low = Float.MAX_VALUE, far = -Float.MAX_VALUE;
            for (Vector3f c : corners.get(i)) {
                mean.add(c);
                low = Math.min(low, c.y);
                float out = (float) (c.x * aside.x + c.z * aside.z) * (i % 2 == 0 ? 1 : -1);
                if (i > 1 || out <= far) continue;
                far = out;
                tips[i] = new Vec3(c).add(from);
            }
            paws[i] = new Vec3(mean.div(corners.get(i).size())).add(from);
            lows[i] = low + from.y;
        }
        posed = hyde.tickCount;
        if (turning != 0) claws(level, hyde, at, partial);
        if (fire != null) tread(level, at, partial);
        if (open && hyde.movementState() == HydeMovementState.GLIDE) for (int s = 0; s < 2; s++) {
            // the hand on the outside of the turn draws most of it
            boolean outer = s == 0 ? strain < 0 : strain > 0;
            double strong = Math.max(Math.abs(strain) * .8 * (outer ? 1 : .3), Math.max(pull * .9, dive * .3));
            marks(level, hyde).tip(s, at.add(tips[s]), (float) strong, partial);
        }
    }
    private void claws(ClientLevel level, HydeEntity hyde, Vec3 at, float partial) {
        HydeMarks marks = marks(level, hyde);
        Vec3 body = Vec3.directionFromRotation(0, Mth.rotLerp(partial, hyde.yBodyRotO, hyde.yBodyRot)), right = new Vec3(-body.z, 0, body.x);
        for (int i = 0; i < 4; i++) {
            WyvernGale.Ground ground = under[i];
            Vec3 paw = at.add(paws[i]);
            double top = ground == null || ground.wet() ? Double.NaN : top(level, paw.x, paw.y, paw.z, 1);
            boolean in = at.y + lows[i] - top < .18 * size; // never for what is not a number
            float[] colour = in ? cut(ground, hard(level, ground)) : null;
            for (int c = 0; c < 3; c++) {
                if (!in) marks.lift(i * 3 + c);
                else marks.claw(i * 3 + c, new Vec3(paw.x, top, paw.z).add(right.scale((c - 1) * .11 * size)), (i < 2 ? .028 : .038) * size, colour, heat, partial);
            }
        }
    }

    private boolean posed(HydeEntity hyde) { return hyde.tickCount - posed < 4; }
    private Vec3 paw(HydeEntity hyde, int i) { return posed(hyde) ? hyde.position().add(paws[i]) : stood(hyde, STOOD[i][0], STOOD[i][1], .1); }
    private double low(HydeEntity hyde, int i) { return hyde.getY() + (posed(hyde) ? lows[i] : 0); }
    private Vec3 tip(HydeEntity hyde, int s) { return posed(hyde) ? hyde.position().add(tips[s]) : stood(hyde, s == 0 ? 2 : -2, .8, 1.25); }
    private Vec3 stood(HydeEntity hyde, double side, double ahead, double up) {
        Vec3 body = Vec3.directionFromRotation(0, hyde.yBodyRot);
        return hyde.position().add(body.scale(ahead * size)).add(-body.z * side * size, up * size, body.x * side * size);
    }
}
