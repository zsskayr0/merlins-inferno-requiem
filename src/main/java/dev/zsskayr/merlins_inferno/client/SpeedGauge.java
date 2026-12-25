package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * How fast a wyvern flies, on a slip of paper that hangs from the HUD's page while it is in the air: its own mark flies along
 * a line with the wind behind it, longer and quicker the faster it goes. The wind is a yellow green while its breath comes back,
 * and the line behind it with it, and a deeper blue with each pace; the notches are where that stops, where its cruise turns to a rush, and the sound barrier.
 * On its feet, and for a mount that goes by land or by lava, there is another drawing of it, {@link GroundPace}, on the same slip.
 */
final class SpeedGauge {
    /** The slip, out; all but its last {@value #SHOWN} lie under the page. */
    static final int X = 52, Y = 64, SHOWN = 24;
    static final int LINE_X = 66, LINE_W = 78, LINE_Y = 20;
    /** Where each unit is written, its number before it, and the dash between the two. */
    static final float METRES = 165, DASH = 179.5F, KILOMETRES = 197.5F, SIZE = 11;
    /** For each number that comes to a hundred the line is this much shorter, and what stands before that number as far to the left. */
    static final int DIGIT = 5;
    /** The mark, and how far behind its middle the wind begins. */
    static final int MARK = 20;
    /** What the rule goes on for past its end, for the mark's head. */
    static final int NOSE = 6;
    private static final int WAKE = 6;
    /** The end of the line, in blocks a second: a little over the most a breath throws its kind to. */
    static float top(FlightSpecies k) { return (float) (k.bolts() || k.steady() ? k.bolt(2) : k.sprint() * 1.2) * 1.045F; }
    /** What the wind behind it was drawn for: another's blows as strongly at the same place on its line. */
    private static final float DRAWN = 70;
    static final int RULE = 0xb4a794;
    private static final int INK = PaperArt.INK & 0xffffff, MUTED = PaperArt.MUTED & 0xffffff,
            REST = 0x7a9c1c, CRUISE = 0x5c8aaa, RUSH = 0x3f6186, BEYOND = 0x3a3f74;
    /** The streaks: above or below the line, how long against the longest, and how far along each starts out. */
    private static final float[][] WIND = {{-5, .55F, 7}, {-3, .8F, 0}, {3, .8F, 7}, {5, .55F, 3.5F}};
    /** A streak and the gap after it. */
    private static final float STREAK = 9, EVERY = 14;
    /** One whose wings swing back has a sheet of its mark, from open to all the way back. */
    static final int SWINGS = 13;

    /** The timeline of it: how far it is out, and what it says, a moment behind the wyvern. */
    static final class State {
        float out, speed;
        /** What the wyvern it speaks of can do; the whole of the line is made from it. */
        FlightSpecies kind = FlightSpecies.SOLSTICE;
        /** Whose mark it is, and how far its wings have swung back, 0 to 1. */
        WyvernSpecies mark = WyvernSpecies.SOLSTICE;
        float swung;
        /** How far it has made room for a third digit of the kilometres, and of the metres. */
        private float room, metres;
        /** How far the wind has run, within one streak and its gap. */
        float blown;
        /** The numbers written, in metres a second and kilometres an hour, which do not flicker between two. */
        int read, hourly;
        private final float[] wind = new float[3];
        /** How much its breath is coming back: the line behind it takes the wind's colour, and the wind thins out less. */
        float rest;
        private float told = -1;
        private boolean easing;
        /** What it says of a mount of the ground; null for a wyvern. */
        GroundPace ground;
        /** The wind's colour when something else than its pace gives it, or -1. */
        int gust = -1;
        /** How far it has come, in the HUD's pixels, how far along its clip it is, and for how long it has stood. */
        double run;
        float step;
        private float stood = GroundPace.LINGERS;
        /** How low the line is, for one that stands on it; and what is left of a step to where the other drawing has it. */
        float low;
        private float slide, was;
        private boolean grounded;

        /** For the update that follows: it is flying, this fast, and its breath is coming back or not. */
        void tell(float speed, FlightSpecies kind, boolean easing) {
            told = speed;
            this.kind = kind;
            this.easing = easing;
            ground = null;
        }
        void tell(GroundPace pace) {
            ground = pace;
            told = pace.speed();
            easing = pace.easing();
        }
        void update(boolean open, float dt, float strength) {
            // on the ground it is out while it goes, and a moment longer
            stood = told >= GroundPace.STANDS ? 0 : Math.min(GroundPace.LINGERS, stood + dt);
            boolean on = open && told >= 0 && (ground == null || stood < GroundPace.LINGERS), began = out == 0;
            if (on) {
                boolean fresh = out == 0;
                speed = fresh ? told : MountMotion.approach(speed, told, dt, 90);
                if (fresh || Math.abs(speed - read) > .6F) read = Math.round(speed);
                if (fresh || Math.abs(speed * 3.6F - hourly) > .8F) hourly = Math.round(speed * 3.6F);
                int tone = ground != null ? ground.tone() : gust >= 0 ? gust : tone(speed, kind, easing);
                rest = fresh ? easing ? 1 : 0 : MountMotion.approach(rest, easing ? 1 : 0, dt, 260 * strength);
                for (int i = 0; i < 3; i++) {
                    int part = tone >> 16 - 8 * i & 255;
                    wind[i] = fresh ? part : MountMotion.approach(wind[i], part, dt, 260 * strength);
                }
            }
            // it begins a little before the digit is there, and so is done when it comes
            float gains = on ? Math.max(0, told - speed) * 8 : 0; // what it will have gained when there is room
            room = room(room, (speed + gains) * 3.6F > 98, dt, strength);
            metres = room(metres, speed + gains > 98, dt, strength);
            if (on) settle(began, dt, strength);
            // four of the HUD's pixels to a block; still, when the player wants no motion
            float gone = Math.min(dt, 100) / 1000 * Math.min(1, strength);
            blown = (blown + speed * 4 * (ground != null ? 1 : DRAWN / top(kind)) * gone) % EVERY;
            run += speed * 4 * gone;
            if (ground != null) step = (step + ground.beat() * gone) % 1;
            out = strength == 0 ? on ? 1 : 0 : MountMotion.unit(out + (on ? dt / 320 : -dt / 260) / strength);
            told = -1;
        }
        private float room(float room, boolean wide, float dt, float strength) {
            return strength == 0 || out == 0 ? wide ? 1 : 0 : MountMotion.unit(room + (wide ? dt : -dt) / (240 * strength));
        }
        /** Taking off, landing and going into the lava change the drawing, and the mark goes over from one to the other. */
        private void settle(boolean fresh, float dt, float strength) {
            float to = ground != null && ground.stands() ? GroundPace.LOW : 0;
            if (fresh || strength == 0) {
                low = to;
                slide = 0;
            } else {
                if (grounded != (ground != null)) slide += was - middle();
                low = MountMotion.approach(low, to, dt, 260 * strength);
                slide = MountMotion.approach(slide, 0, dt, 360 * strength);
            }
            grounded = ground != null;
            was = middle();
        }
        /** Where the middle of the mark is. */
        float middle() { return slide + (ground != null ? ground.at(speed, push()) : at(speed, kind, push())); }
        /** How much shorter the line is for the two numbers. */
        float push() { return aside() + DIGIT * metres * metres * (3 - 2 * metres); }
        /** How far to the left the kilometres have pushed the metres and the dash. */
        float aside() { return DIGIT * room * room * (3 - 2 * room); }
        int wind() { return Math.round(wind[0]) << 16 | Math.round(wind[1]) << 8 | Math.round(wind[2]); }
    }

    private SpeedGauge() {}

    /** Only while its flight is worked out here: that is the only one that is told to the frame. */
    static void read(State state, Entity mount) {
        var ground = GroundPace.of(mount);
        if (ground != null) state.tell(ground);
        if (!(mount instanceof WyvernEntity wyvern) || wyvern.piloted == null) return;
        FlightSim sim = wyvern.piloted;
        state.mark = wyvern.kind();
        state.swung = (float) sim.swept.x;
        state.tell((float) sim.speed, sim.k, sim.easing() > 0);
    }

    static float at(double speed, FlightSpecies k, float push) { return LINE_X + (float) Mth.clamp(speed / top(k), 0, 1) * (LINE_W - push); }
    /** Where its breath stops coming back, where its cruise turns to a rush, and the sound barrier. */
    static float[] notches(FlightSpecies k) {
        return new float[]{(float) k.work(), (float) (k.cruise() + k.sprint()) / 2, (float) k.barrier()};
    }
    static int tone(float speed, FlightSpecies k, boolean easing) {
        if (easing) return REST;
        float[] ends = notches(k);
        return speed < ends[1] ? CRUISE : speed < ends[2] ? RUSH : BEYOND;
    }

    /** The slip, before the page that covers it. {@code pixels}: the screen's in one of the HUD's. */
    static void draw(GuiGraphics g, Font font, State state, int pixels, float alpha) {
        var paper = PaperPiece.MOUNT_SLIP;
        float up = Math.round(-SHOWN * (1 - PaperMotion.out(state.out)) * pixels) / (float) pixels;
        int line = Y + LINE_Y, opacity = Math.round(alpha * 255);
        g.pose().pushPose();
        g.pose().translate(0, up, 0);
        if (paper.present()) MountHud.shadow(g, paper.texture, X + 2, Y + 3, paper.width, paper.height, .3F * alpha);
        // a shade darker than the page, and with its shadow on it, or the two would be one sheet
        if (paper.present()) {
            RenderSystem.setShaderColor(.95F, .93F, .89F, alpha);
            g.blit(paper.texture, X, Y, 0, 0, paper.width, paper.height, paper.width, paper.height);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        } else paper.draw(g, X, Y, 0, alpha);
        var page = PaperPiece.MOUNT;
        if (page.present()) {
            float cast = alpha * Math.min(1, state.out * 2);
            g.pose().pushPose();
            g.pose().translate(0, -up, 0);
            MountHud.shadow(g, page.texture, 4 + 1, 4 + 2, page.width, page.height, .22F * cast);
            MountHud.shadow(g, page.texture, 4 + 2, 4 + 5, page.width, page.height, .15F * cast);
            g.pose().popPose();
        }
        if (opacity >= 8) {
            float push = state.push(), aside = state.aside();
            number(g, font, state.read, "m/s", METRES - Math.round(aside * pixels) / (float) pixels, line + 4, opacity);
            number(g, font, state.hourly, "km/h", KILOMETRES, line + 4, opacity);

            // from here on in the screen's own pixels, finer than the HUD's, so that it glides
            g.pose().translate(0, line, 0);
            g.pose().scale(1F / pixels, 1F / pixels, 1);
            bar(g, DASH - aside, DASH - aside + 4, 1, pixels, MUTED, opacity);
            if (state.ground != null) {
                state.ground.draw(g, state, pixels, push, alpha);
                g.pose().popPose();
                return;
            }
            g.pose().translate(0, Math.round(state.low * pixels), 0);
            float mark = state.middle(), wake = mark - WAKE, longest = 4 + state.speed * .62F * DRAWN / top(state.kind);
            bar(g, LINE_X - 2, LINE_X + LINE_W - push + NOSE, 0, pixels, RULE, opacity);
            for (float notch : notches(state.kind)) {
                int x = Math.round(at(notch, state.kind, push) * pixels);
                g.fill(x, -2 * pixels, x + pixels, 3 * pixels, opacity << 24 | MUTED);
            }
            int wind = state.wind();
            streaks(g, state, wake, longest, pixels, opacity);
            bar(g, Math.max(LINE_X - 2, wake - longest), wake + 2, 0, pixels, FastColor.ARGB32.lerp(state.rest, INK, wind) & 0xffffff, opacity);
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor((INK >> 16) / 255F, (INK >> 8 & 255) / 255F, (INK & 255) / 255F, alpha);
            int size = MARK * pixels;
            boolean swings = state.mark.flight.swings();
            g.blit(flying(state.mark, swings), Math.round(mark * pixels) - size / 2, (pixels - size) / 2, swings ? frame(state.swung) * size : 0, 0, size, size, swings ? SWINGS * size : size, size);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        g.pose().popPose();
    }
    /** Its mark on its way to the right, or the sheet of it with its wings swinging back. */
    static ResourceLocation flying(WyvernSpecies kind, boolean sheet) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/symbol/flying/" + kind.id() + (sheet ? "_swing" : "") + ".png");
    }
    static int frame(float swung) { return Math.round(Mth.clamp(swung, 0, 1) * (SWINGS - 1)); }
    /** The wind behind a mark. */
    static void streaks(GuiGraphics g, State state, float wake, float longest, int pixels, int opacity) {
        int wind = state.wind();
        for (float[] streak : WIND) {
            float length = longest * streak[1], from = Math.max(LINE_X - 2, wake - length);
            // they run back from the mark, and thin out the further behind they are left
            for (float head = wake + EVERY - (state.blown + streak[2]) % EVERY; head > from; head -= EVERY) {
                float near = Mth.clamp((head - STREAK / 2 - from) / length, 0, 1);
                bar(g, Math.max(from, head - STREAK), Math.min(wake, head), Math.round(streak[0]), pixels, wind, Math.round(opacity * Mth.lerp(state.rest, .3F + .7F * near, .75F + .25F * near)));
            }
        }
    }
    static void number(GuiGraphics g, Font font, int number, String unit, float x, int baseline, int opacity) {
        var text = MountHud.styled(Integer.toString(number), MountHud.ROMAN);
        MountHud.write(g, font, text, x - 1 - font.width(text) * SIZE / 16, baseline, SIZE, opacity, INK);
        MountHud.write(g, font, MountHud.styled(unit, MountHud.ITALIC), x, baseline, SIZE * .86F, opacity, MUTED);
    }
    /** One of the HUD's pixels high, from here to there. */
    static void bar(GuiGraphics g, float from, float to, int y, int pixels, int rgb, int opacity) {
        int a = Math.round(from * pixels), b = Math.round(to * pixels);
        if (b > a && opacity > 3) g.fill(a, y * pixels, b, (y + 1) * pixels, opacity << 24 | rgb);
    }
}
