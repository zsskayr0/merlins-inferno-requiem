package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import com.mojang.blaze3d.platform.NativeImage;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The page of a temperament made of scales, the same in the profile and in the Beast Editor: its species' picture, and under it every scale by its name. */
final class TemperPage {
    /** The wing's wrist on the sheet and its longest finger. */
    static final int X = 36, Y = 142, R = 72;
    /** The first line's top, the step to the next, and where a line's bar begins and how long it is. */
    static final int LINES = 210, STEP = 17, BAR = 82, LONG = 50;
    private static final int IN = 13, OUT = 151, CHOSEN = 0x96ceb990, HOVER = 0x40ceb990, CREAM = 0xfff6ecd6, SOCKET = 0xff483a30;
    private static final Scale[] SCALES = Scale.values();
    /** Its mark for each scale. */
    private static final String[] MARKS = {"aggressive", "bold", "companionship", "curious", "playful"};
    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "temper_chart");
    private static String drawn;
    private static int side;

    private TemperPage() {}

    /** The mark of a word or a scale, as its species has it. */
    static void icon(ProfileArt a, TemperChart chart, String id, int cx, int cy, int size) {
        a.icon(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/temper/" + chart.marks() + id + ".png"), cx, cy, size, 0xffffffff, 96);
    }
    /** The mark of the word it goes by. A creature without scales keeps the mask. */
    static void word(ProfileArt a, TemperChart chart, Individuality is, int cx, int cy, int size) {
        if (is.temperament() != null) icon(a, chart, is.shown().id(), cx, cy, size);
        else a.icon(Mark.MASK.plain(), cx, cy, size, INK);
    }
    static String name(Scale scale) { return Component.translatable("temperament.merlins_inferno." + scale.name().toLowerCase(Locale.ROOT)).getString(); }

    static int[] now(Temperament t) { return Arrays.stream(SCALES).mapToInt(s -> (int) Math.round(t.now(s))).toArray(); }
    static int[] birth(Temperament t) { return Arrays.stream(SCALES).mapToInt(t::birth).toArray(); }

    /** The scale whose line, or whose mark on the picture, is under the cursor; -1 for none. */
    static int over(ProfileArt a, TemperChart chart) {
        for (int i = 0; i < SCALES.length; i++) {
            int[] mark = chart.mark(i);
            if (a.over(IN, LINES + STEP * i - 1, OUT - IN, 16) || a.over(mark[0] - 9, mark[1] - 9, 18, 18)) return i;
        }
        return -1;
    }

    /** {@code born}: tells its birth too. {@code grips}: ends that can be pulled. {@code lit}: the scale marked, -1 for none. */
    static void draw(ProfileArt a, TemperChart chart, Individuality is, boolean born, boolean grips, int lit, boolean pulled) {
        Temperament t = is.temperament();
        int[] now = now(t), birth = born ? birth(t) : null;
        String word = Component.translatable(is.shown().translationKey()).getString();
        int wide = Math.min(60, a.width(word, 13, false));
        a.text("Temperament", IN, 49, 14, INK, false, 115 - wide);
        a.right(word, OUT, 50, 13, RED, false, 60);
        word(a, chart, is, OUT - 11 - wide, 55, 17);
        picture(a, chart, now, birth);
        for (int i = 0; i < SCALES.length; i++) {
            int x = chart.mark(i)[0], y = chart.mark(i)[1];
            if (i == lit) a.g.fill(x - 10, y - 10, x + 10, y + 10, a.tint(pulled ? CHOSEN : HOVER));
            icon(a, chart, MARKS[i], x, y, 18);
            if (!grips) continue;
            double[] tip = chart.tip(i, now[i]);
            int gx = (int) Math.round(tip[0]), gy = (int) Math.round(tip[1]), z = i == lit ? 3 : 2;
            a.g.fill(gx - z, gy - z, gx + z + 1, gy + z + 1, RED);
            a.g.fill(gx - z + 1, gy - z + 1, gx + z, gy + z, CREAM);
        }
        if (born) {
            int since = chart.legend()[0], was = chart.legend()[1];
            a.g.fill(110, since + 3, 118, since + 7, a.tint(0xffa32f2a));
            a.text("Now", 121, since, 10, MUTED, true, 30);
            a.g.fill(110, was + 4, 113, was + 5, a.tint(INK));
            a.g.fill(115, was + 4, 118, was + 5, a.tint(INK));
            a.text("At birth", 121, was, 10, MUTED, true, 30);
        }
        for (int i = 0; i < SCALES.length; i++) line(a, chart, i, now[i], born ? birth[i] : -1, grips, i == lit, pulled);
    }
    private static void line(ProfileArt a, TemperChart chart, int i, int now, int birth, boolean grip, boolean lit, boolean pulled) {
        int y = LINES + STEP * i, end = BAR + Math.round(LONG * now / 100F);
        if (lit) a.g.fill(IN, y - 1, OUT, y + 15, a.tint(pulled ? CHOSEN : HOVER));
        icon(a, chart, MARKS[i], 21, y + 7, 16);
        a.text(name(SCALES[i]), 31, y + 2, 11, INK, false, 49);
        a.g.fill(BAR, y + 5, BAR + LONG, y + 9, a.tint(SOCKET));
        a.g.fill(BAR, y + 5, end, y + 9, a.tint(RED));
        if (birth >= 0) {
            int at = BAR + Math.round(LONG * birth / 100F);
            a.g.fill(at - 1, y + 3, at + 2, y + 11, a.tint(CREAM));
            a.g.fill(at, y + 3, at + 1, y + 11, a.tint(INK));
        }
        if (grip) {
            a.g.fill(end - 2, y + 2, end + 3, y + 12, RED);
            a.g.fill(end - 1, y + 3, end + 2, y + 11, CREAM);
        }
        a.right("" + now, OUT, y + 2, 13, lit && pulled ? RED : INK, false, 20);
    }

    /** Drawn again only when something in it has changed, its pixels a whole number of the screen's. */
    private static void picture(ProfileArt a, TemperChart chart, int[] now, int[] birth) {
        var mc = Minecraft.getInstance();
        double screen = mc.getWindow().getGuiScale();
        double dots = screen / Math.max(1, Math.round(screen / 1.5));
        String key = chart.marks() + dots + Arrays.toString(now) + Arrays.toString(birth);
        int units = chart.side();
        if (!key.equals(drawn)) {
            side = (int) Math.round(units * dots);
            int[] px = chart.paint(dots, side, now, birth);
            var image = new NativeImage(side, side, false);
            for (int i = 0; i < px.length; i++) image.setPixelRGBA(i % side, i / side, abgr(px[i]));
            mc.getTextureManager().register(PICTURE, new DynamicTexture(image)); // lets go of the one before
            drawn = key;
        }
        a.icon(PICTURE, chart.left() + units / 2, chart.top() + units / 2, units, 0xffffffff, side);
    }
    private static int abgr(int argb) { return argb & 0xff00ff00 | argb << 16 & 0xff0000 | argb >> 16 & 0xff; }

    /** The same creature with one scale set: what it is then, it is born with, so that time does not undo it; the others keep their birth and their life. */
    static Individuality with(Individuality is, int scale, double value) {
        return is.set(SCALES[scale], Mth.clamp((int) Math.round(value), 0, 100));
    }
}
