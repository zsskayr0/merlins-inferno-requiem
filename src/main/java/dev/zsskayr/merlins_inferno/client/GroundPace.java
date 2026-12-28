package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserTuning;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * How fast a mount goes on its feet or swims in lava, for the slip of paper of {@link SpeedGauge}: the creature itself, in
 * its own gait. On land they go along the line as on the ground, seen from the side, with the dust of their heels behind
 * them; in lava the Krandal is seen from above and leaves a wake, or a twist when it rolls. What they leave is a yellow
 * green while their breath comes back.
 *
 * @param top     the end of its line, in blocks a second
 * @param speed   blocks a second
 * @param notches where its breath stops coming back, and where each harder pace begins
 * @param row     its clip's, in its sheet of frames
 * @param beat    how many times a second it goes through the clip
 */
record GroundPace(Beast beast, float top, float speed, int tone, boolean easing, float[] notches, int row, float beat) {
    enum Beast {
        HYDE(11), KRANDAL(13), COURSER(9), SOLSTICE(10), TEMPEST(10), BOREAL(10), VERDANT(12);
        /** How far behind its middle its trail begins. */
        final int back;
        final ResourceLocation sheet;
        Beast(int back) {
            this.back = back;
            sheet = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
                    "textures/gui/mount_hud/symbol/running/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }
        int rows() { return clips().length; }
        float[][] clips() {
            return switch (this) {
                case HYDE -> HYDE_CLIPS;
                case KRANDAL -> KRANDAL_CLIPS;
                case COURSER -> COURSER_CLIPS;
                case SOLSTICE -> SOLSTICE_CLIPS;
                case TEMPEST -> TEMPEST_CLIPS;
                case BOREAL -> BOREAL_CLIPS;
                case VERDANT -> VERDANT_CLIPS;
            };
        }
        static Beast of(WyvernSpecies kind) {
            return switch (kind) {
                case SOLSTICE -> SOLSTICE;
                case TEMPEST -> TEMPEST;
                case BOREAL -> BOREAL;
                case VERDANT -> VERDANT;
            };
        }
    }

    /** A frame, in the HUD's pixels; the creature's middle is this far into it. */
    static final int FRAME_W = 36, FRAME_H = 16, MIDDLE = 20, FRAMES = 16;
    /** What the line has before its start and past its end for a body. */
    static final float TOP = 51, HOME = 10, HEAD = 4;
    /** The Krandal's line is longer: its roll kicked, in the lava. */
    static final float SWIM_TOP = (float) (KrandalTuning.BURST * KrandalTuning.SPORT_KICK * 20);
    /** On its feet a creature stands on the line, which is this much lower for it; in a frame that is here, and in lava there. */
    static final int LOW = 4, FEET = 15, AFLOAT = 8;
    /** Slower than this it stands; so long after it stopped, in milliseconds, the slip goes back in. */
    static final float STANDS = .5F, LINGERS = 2000;

    static final int REST = 0x7a9c1c, ASH = 0x806e60, FLAME = 0xce6216, BLOOD = 0xb01e1e, LAVA = 0xd67018, DEEP = 0xbe3e14;
    private static final int INK = PaperArt.INK & 0xffffff, MUTED = PaperArt.MUTED & 0xffffff, RULE = 0xb4a794;

    /** Each clip's length in seconds and the speed it is drawn for, 0 for one that keeps its own time; the sheets' rows. */
    private static final float[][] HYDE_CLIPS = {{7.6F, 0}, {.95F, 2.5F}, {.65F, 6}, {.55F, 15}, {.45F, 24}, {.45F, 33.6F}, {3.4F, 0}, {.9F, 5}, {.4F, 3.7F}},
            KRANDAL_CLIPS = {{3.8F, 0}, {1.12F, 1.5F}, {.57F, 4.6F}, {3.75F, 0}, {1.89F, 5.4F}, {1.04F, 20}, {.62F, 41}, {1.77F, 0}},
            COURSER_CLIPS = {{8.0F, 0F}, {1.02F, 2.2F}, {0.66F, 6.4F}, {0.47F, 13.0F}, {0.36F, 21.0F}, {0.92F, 0F}},
            SOLSTICE_CLIPS = {{6, 0}, {1.4F, 2.02F}, {.6F, 13.1F}, {.54F, 14.6F}},
            TEMPEST_CLIPS = {{6, 0}, {1.4F, 2.089F}, {.6F, 13.579F}, {.54F, 15.088F}},
            BOREAL_CLIPS = {{7.5F, 0}, {1.4F, 2.517F}, {.66F, 14.874F}, {.66F, 14.874F}}, // it never charges, nor does the next: the last is the sheet's
            VERDANT_CLIPS = {{6, 0}, {1.4F, 1.869F}, {.6F, 12.148F}, {.6F, 12.148F}};

    /** Null for whatever does not go by land or by lava now. */
    static GroundPace of(Entity mount) {
        if (mount instanceof HydeEntity hyde) return hyde(hyde.groundSpeed() * 20, hyde.movementState(), hyde.baseSprint());
        if (mount instanceof KrandalEntity krandal) return krandal(krandal.groundSpeed() * 20, krandal.medium(), krandal.footed(), krandal.rolling(), (float) krandal.tuning().speed());
        if (mount instanceof CourserEntity courser) return courser(courser.groundSpeed() * 20, courser.tuning(), courser.swims(), !courser.onGround(), courser.four());
        if (mount instanceof WyvernEntity wyvern && !wyvern.flying()) return wyvern(Beast.of(wyvern.kind()), wyvern.species(), Math.abs(wyvern.pace()), wyvern.clip().name().startsWith("charge"), wyvern.breathing());
        return null;
    }
    /** Seen from its side, on the ground. */
    boolean stands() { return beast != Beast.KRANDAL || row < 3; }

    static GroundPace hyde(float speed, HydeMovementState state, float sprint) {
        boolean charge = state == HydeMovementState.CHARGE, air = state == HydeMovementState.GLIDE || state == HydeMovementState.JUMP;
        // as HydeEffort has it: up to a trot its breath comes back, on its feet or afloat
        boolean easing = speed < 7 && !charge && !air && !state.climbing() && state != HydeMovementState.SWIM;
        float[] notches = {7, (float) (HydeLocomotion.RUN_SPEED * 20 + sprint) / 2, sprint * (float) (1 + HydeLocomotion.CHARGE_BOOST) / 2};
        int tone = easing ? REST : charge ? BLOOD : speed < notches[1] ? ASH : FLAME;
        int row = air ? 6 : state.swimming() ? 7 : speed < STANDS ? 0 : state.climbing() ? 8 : charge ? 5
                : speed < 4.4F ? 1 : speed < 9 ? 2 : speed < notches[1] ? 3 : 4;
        return new GroundPace(Beast.HYDE, TOP, speed, tone, easing, notches, row, beat(HYDE_CLIPS[row], speed));
    }

    static GroundPace courser(float speed, CourserTuning of, boolean swims, boolean air, boolean four) {
        float trot = (float) of.trot() * 20, run = (float) of.run() * 20, sprint = (float) of.sprint() * 20;
        float[] notches = {trot * 1.3F, (run + sprint) / 2};
        // as CourserEffort has it: up to a trot its breath comes back
        boolean easing = speed < notches[0] && !swims && !air;
        int row = swims ? 5 : speed < STANDS ? 0 : speed < (of.walk() * 20 + trot) / 2 ? 1 : speed < notches[0] && !four ? 2 : speed < notches[1] ? 3 : 4;
        return new GroundPace(Beast.COURSER, TOP, speed, easing ? REST : speed < notches[1] ? ASH : FLAME, easing, notches, row, beat(COURSER_CLIPS[row], speed));
    }

    static GroundPace krandal(float speed, KrandalLocomotion.Medium medium, boolean footed, boolean rolling, float swift) {
        float ease = (float) KrandalTuning.SWIM * 1.2F * 20, burst = (float) (KrandalTuning.SWIM_FAST + KrandalTuning.BURST) * 10 * swift;
        // as KrandalLocomotion has it: past this it is working for its pace, on land far sooner
        boolean easing = !rolling && medium != KrandalLocomotion.Medium.AIR && speed <= (footed ? (float) KrandalTuning.WALK * 1.3F * 20 : ease);
        int tone = easing ? REST : rolling ? BLOOD : speed < burst ? LAVA : DEEP;
        int row = rolling ? 7 : footed ? speed < STANDS ? 0 : speed < 2.4F ? 1 : 2
                : speed < STANDS ? 3 : speed < 8 ? 4 : speed < ease + 1 ? 5 : 6;
        return new GroundPace(Beast.KRANDAL, SWIM_TOP, speed, tone, easing, new float[]{ease, burst}, row, beat(KRANDAL_CLIPS[row], speed));
    }

    /** A wyvern's line is as long on its feet as on the wing. */
    static GroundPace wyvern(Beast beast, FlightSpecies kind, float speed, boolean charge, boolean flaming) {
        boolean easing = speed <= 8 && !charge && !flaming; // as WyvernEntity has it
        int row = charge ? 3 : speed < STANDS ? 0 : speed < WyvernTuning.WALK * 1.6 ? 1 : 2;
        return new GroundPace(beast, SpeedGauge.top(kind), speed, easing ? REST : charge ? BLOOD : ASH, easing, new float[]{8}, row, beat(beast.clips()[row], speed));
    }

    /** Its legs keep up with it, within reason. */
    private static float beat(float[] clip, float speed) {
        return (clip[1] == 0 ? 1 : Mth.clamp(speed / clip[1], .35F, 1.35F)) / clip[0];
    }

    float at(double speed, float push) {
        return SpeedGauge.LINE_X + HOME + (float) Mth.clamp(speed / top, 0, 1) * (SpeedGauge.LINE_W - push - HOME - HEAD);
    }

    /** From the wyvern's line on, in the screen's own pixels. */
    void draw(GuiGraphics g, SpeedGauge.State state, int pixels, float push, float alpha) {
        var pen = new Pen(g, pixels, Math.round(alpha * 255));
        float middle = state.middle(), start = SpeedGauge.LINE_X - 2;
        boolean flying = beast == Beast.HYDE && row == 6;
        g.pose().pushPose();
        g.pose().translate(0, Math.round(state.low * pixels), 0);
        g.drawManaged(() -> {
            pen.dot(start, 0, SpeedGauge.LINE_W - push + SpeedGauge.NOSE + 2, 1, RULE, 1);
            for (float notch : notches) pen.dot(at(notch, push), -2, 1, 5, MUTED, 1);
            float tail = middle - beast.back, longest = 4 + state.speed * .8F;
            if (stands()) dust(pen, state, tail, longest, start, flying);
            else if (row == 7) twist(pen, state, tail, longest, start);
            else wake(pen, state, tail, longest, start);
        });
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((INK >> 16) / 255F, (INK >> 8 & 255) / 255F, (INK & 255) / 255F, alpha);
        int w = FRAME_W * pixels, h = FRAME_H * pixels, frame = Math.min(FRAMES - 1, (int) (state.step * FRAMES));
        g.blit(beast.sheet, Math.round((middle - MIDDLE) * pixels), -((stands() ? FEET : AFLOAT) + (flying ? 2 : 0)) * pixels, frame * w, row * h, w, h, FRAMES * w, beast.rows() * h);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    /** One at a run, its feet on a line at 0 and its middle here, somewhat smaller than on its own slip: {@code step} of the way through its stride. In the colour that is set. */
    static void runs(GuiGraphics g, dev.zsskayr.merlins_inferno.entity.wyvern.CallKind kind, float step, float middle, int pixels) {
        Beast beast = kind == dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.KRANDAL ? Beast.KRANDAL : kind == dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.COURSER ? Beast.COURSER : Beast.HYDE;
        int row = beast == Beast.KRANDAL ? 2 : 4, w = FRAME_W * pixels * 3 / 4, h = FRAME_H * pixels * 3 / 4;
        g.blit(beast.sheet, Math.round((middle - MIDDLE * .75F) * pixels), -h * FEET / FRAME_H, Mth.clamp((int) (step * FRAMES), 0, FRAMES - 1) * w, row * h, w, h, FRAMES * w, beast.rows() * h);
    }

    private static void dust(Pen pen, SpeedGauge.State state, float tail, float longest, float start, boolean flying) {
        int tone = state.wind();
        float from = Math.max(start, tail - longest);
        if (!flying) pen.dot(from, 0, tail - from, 1, FastColor.ARGB32.lerp(state.rest, INK, tone) & 0xffffff, 1);
        if (state.speed > 1 && !flying) for (int i = 0; i < 7; i++) {
            // off its heels, up and outward, and gone
            float age = (float) ((state.run / 16 + i / 7.0) % 1), x = tail + 3 - age * longest * 1.05F;
            float size = 1 + 1.6F * Mth.sin(Mth.PI * Math.min(1, age * 1.3F));
            if (x > start) pen.dot(x, -size - (3.5F + i % 3 * 1.6F) * age * Math.min(1, state.speed / 14), size, size, tone, 1 - .75F * age);
        }
        if (state.speed > 10) for (int i = 0; i < 2; i++) {
            float length = longest * (i == 0 ? .8F : .55F), end = tail + 4, back = Math.max(start, tail - length);
            for (float head = end - (float) ((state.run + i * 7) % 14) + 10; head > back; head -= 14) {
                float a = Math.max(back, head - 9), b = Math.min(end, head);
                pen.dot(a, i == 0 ? -9 : -6.5F, b - a, 1, tone, .35F + .65F * Mth.clamp((head - tail + length) / length, 0, 1));
            }
        }
    }
    /** A wave off its tail, and the two sides of its wake spreading. */
    private static void wake(Pen pen, SpeedGauge.State state, float tail, float longest, float start) {
        int tone = state.wind();
        float one = pen.one(), end = tail + 1;
        for (float x = Math.max(start, tail - longest); x < end; x += one) {
            float age = (end - x) / longest;
            pen.dot(x, wave(x + state.run) * 2.2F * Math.min(1, .3F + age), one, 1, tone, 1 - .55F * age);
            if ((x + state.run) % 7 < 4.4) for (int side = -1; side < 2; side += 2)
                pen.dot(x, side * (4 + 4 * age), one, 1, tone, .95F - .75F * age);
        }
    }
    /** Two strands about each other, the nearer one in colour. */
    private static void twist(Pen pen, SpeedGauge.State state, float tail, float longest, float start) {
        int tone = state.wind();
        float one = pen.one(), end = tail + 1;
        for (float x = Math.max(start, tail - longest); x < end; x += one) {
            float age = (end - x) / longest;
            double turn = (x + state.run) / 4;
            for (int side = -1; side < 2; side += 2)
                pen.dot(x, side * (float) Math.sin(turn) * 4.2F * (1 - .5F * age), one, 1, side * Math.cos(turn) > 0 ? tone : INK, 1 - .7F * age);
        }
    }
    private static float wave(double along) { return (float) Math.sin(along / 5.2); }

    /** Marks in the HUD's measure on the screen's own pixels. */
    private record Pen(GuiGraphics g, int pixels, int opacity) {
        float one() { return 1F / pixels; }
        void dot(float x, float y, float w, float h, int rgb, float strength) {
            int a = Math.round(x * pixels), b = Math.round(y * pixels), alpha = Math.round(opacity * Mth.clamp(strength, 0, 1));
            if (w > 0 && alpha > 3) g.fill(a, b, a + Math.max(1, Math.round(w * pixels)), b + Math.max(1, Math.round(h * pixels)), alpha << 24 | rgb);
        }
    }
}
