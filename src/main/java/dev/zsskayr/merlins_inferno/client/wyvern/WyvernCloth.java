package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import net.minecraft.resources.ResourceLocation;

/**
 * A wyvern's banners and ribbons, dyed in the colour of its body. The undyed cloth, wyvern.png beside the others, tells
 * for each texel its share of the dye (red, of 1.25), of the cream thread (green), and whether it hangs in grey (blue).
 */
public final class WyvernCloth {
    private static final String AT = "gui/mount_hud/";
    private static final int CREAM = 0xecddc0, PALE = 0x8e8d8a;
    /** Lighter than this the thread would be lost on it. */
    private static final double LIGHTEST = .47;

    /** The cloth of an animal without colours, and of one all black. On the white one the thread, the mark and the words are brown. */
    static final int WHITE = 0xcdc8c0, BLACK = 0x161518;
    private static final int BROWN = 0x745438, SCROLLS = 0xc9ac8a;
    /** What a white mark is drawn in on a white banner, and what words and icons are on a ribbon of it. */
    private static final int MARK = 0x705036, WORDS = 0x5c422c;

    private WyvernCloth() {}

    public static String word(Pigment pigment) { return pigment.name().toLowerCase(java.util.Locale.ROOT); }
    /** By the coat a banner is asked for with: a wyvern's own, or the species and what it is drawn as. */
    public static Pigment pigment(String coat) {
        if (coat.endsWith("/albino")) return Pigment.ALBINO;
        if (coat.endsWith("/melanistic")) return Pigment.MELANISTIC;
        int at = coat.lastIndexOf('+');
        var genes = at < 0 ? null : Melanin.after(coat.substring(at));
        return genes == null ? Pigment.OWN : genes.shown();
    }
    /** What a white mark is to be multiplied by on that coat's banner, and what words of the usual cream are there. */
    public static int mark(String coat) { return pigment(coat) == Pigment.ALBINO ? MARK : 0xffffff; }
    public static int words(String coat, int cream) { return pigment(coat) == Pigment.ALBINO ? WORDS : cream; }
    /** {@code what} is banner, banner/small or ribbon; the small one with its grey half when {@code halves}. */
    public static ResourceLocation pigmented(String what, Pigment pigment, boolean halves) {
        return WyvernPaint.painted(what + "/" + word(pigment) + (halves ? "_halves" : ""), () -> {
            int[][] cloth = WyvernPaint.read(AT + what + "/wyvern");
            if (what.endsWith("small") && !halves) for (int y = 0; y < cloth.length; y++) cloth[y] = java.util.Arrays.copyOf(cloth[y], 27);
            return pigmented(cloth, pigment, what);
        });
    }
    static int[][] pigmented(int[][] cloth, Pigment pigment, String what) {
        boolean white = pigment == Pigment.ALBINO, ribbon = what.equals("ribbon"), banner = what.equals("banner");
        double[] dye = WyvernPaint.unit(white ? WHITE : BLACK), thread = WyvernPaint.unit(white ? BROWN : CREAM), pale = WyvernPaint.unit(white ? BROWN : PALE), grey = new double[3];
        for (int i = 0; i < 3; i++) grey[i] = white ? dye[i] * .72 : .16;
        int[][] out = new int[cloth.length][cloth[0].length];
        for (int y = 0; y < cloth.length; y++) for (int x = 0; x < cloth[y].length; x++) {
            int m = cloth[y][x];
            if (m >>> 24 == 0) continue;
            double much = (m >> 16 & 255) / 255.0 * 1.25, sewn = (m >> 8 & 255) / 255.0;
            // the unlit ribbon, above, is dark so that cream can be read on it: brown needs it light
            if (white && ribbon && y < cloth.length / 2) much = .6 + .4 * much;
            double[] d = (m & 255) > 127 ? grey : dye, t = d == grey ? pale : thread, c = new double[3];
            boolean scroll = banner && (m >> 8 & 255) > 120 && (m >> 8 & 255) < 180;
            for (int i = 0; i < 3; i++) c[i] = !scroll ? d[i] * much + t[i] * sewn : white ? d[i] * .35 + t[i] * .65 : WyvernPaint.unit(SCROLLS)[i];
            out[y][x] = WyvernPaint.argb(c[0], c[1], c[2]) & (m & 0xff000000 | 0xffffff);
        }
        return out;
    }

    public static ResourceLocation banner(WyvernCoat coat) { return of("banner/", coat); }
    public static ResourceLocation smallBanner(WyvernCoat coat) { return of("banner/small/", coat); }
    public static ResourceLocation ribbon(WyvernCoat coat) { return of("ribbon/", coat); }

    private static ResourceLocation of(String what, WyvernCoat coat) {
        if (coat.pigment() != Pigment.OWN) return pigmented(what.substring(0, what.length() - 1), coat.pigment(), what.equals("banner/small/"));
        WyvernDye dye = coat.shown(Part.BODY);
        if (dye.old != null) return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/" + AT + what + dye.old + ".png");
        return WyvernPaint.painted(what + dye.id(), () -> dyed(WyvernPaint.read(AT + what + "wyvern"), dye.colour(Part.BODY)));
    }

    /** The one colour there is most of on its ribbon. */
    public static int main(WyvernCoat coat) {
        if (coat.pigment() != Pigment.OWN) return coat.pigment() == Pigment.ALBINO ? WHITE : BLACK;
        WyvernDye dye = coat.shown(Part.BODY);
        return MAIN.computeIfAbsent(dye, d -> most(d.old != null ? WyvernPaint.read(AT + "ribbon/" + d.old) : dyed(WyvernPaint.read(AT + "ribbon/wyvern"), d.colour(Part.BODY))));
    }
    private static final java.util.Map<WyvernDye, Integer> MAIN = new java.util.EnumMap<>(WyvernDye.class);
    private static final java.util.Map<String, Integer> COATS = new java.util.HashMap<>();
    /** The same by the coat a note has, whatever animal it is about. */
    public static int main(String coat) {
        if (pigment(coat) != Pigment.OWN) return pigment(coat) == Pigment.ALBINO ? WHITE : BLACK;
        return CallKind.of(coat).flies() ? main(WyvernCoat.byId(coat)) : COATS.computeIfAbsent(coat, c -> most(CallKind.of(c) == CallKind.COURSER ? dyed(WyvernPaint.read(AT + "ribbon/wyvern"), CourserDye.cloth(c)) : WyvernPaint.read(AT + "ribbon/" + c)));
    }
    /** Its small banner; the Krandal has none of its own, and the page's serves. Only a wyvern's has a grey half. */
    public static ResourceLocation small(String coat) {
        return switch (CallKind.of(coat)) {
            case WYVERN -> smallBanner(WyvernCoat.byId(coat));
            case HYDE -> pigment(coat) != Pigment.OWN ? pigmented("banner/small", pigment(coat), false) : texture("banner/small/" + coat);
            case COURSER -> courser("banner/small", coat);
            case KRANDAL -> pigment(coat) != Pigment.OWN ? pigmented("banner/small", pigment(coat), false) : texture("banner/" + coat);
        };
    }
    /** A Courser's, dyed in the colour of its coat as a wyvern's is; it has no grey half. {@code what} as for {@link #pigmented}. */
    public static ResourceLocation courser(String what, String coat) {
        if (pigment(coat) != Pigment.OWN) return pigmented(what, pigment(coat), false);
        return WyvernPaint.painted(what + "/" + coat, () -> {
            int[][] cloth = WyvernPaint.read(AT + what + "/wyvern");
            if (what.endsWith("small")) for (int y = 0; y < cloth.length; y++) cloth[y] = java.util.Arrays.copyOf(cloth[y], 27);
            return dyed(cloth, CourserDye.cloth(coat));
        });
    }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/" + AT + name + ".png"); }

    static int most(int[][] ribbon) {
        var times = new java.util.HashMap<Integer, Integer>();
        int best = 0;
        for (int y = 25; y < 38; y++) for (int x = 24; x < 70; x++) {
            int c = ribbon[y][x];
            if (c >>> 24 > 200 && times.merge(c & 0xffffff, 1, Integer::sum) > times.getOrDefault(best, 0)) best = c & 0xffffff;
        }
        return best;
    }

    /** The disc of the compass that points to it, in that colour: a notch at the top for straight ahead; grey and without it when it is in another dimension. */
    public static ResourceLocation compass(WyvernCoat coat, boolean here) {
        return WyvernPaint.painted("compass/" + (coat.pigment() == Pigment.OWN ? coat.shown(Part.BODY).id() : word(coat.pigment())) + (here ? "" : "_away"), () -> disc(main(coat), here));
    }
    public static ResourceLocation compass(String coat, boolean here) {
        return CallKind.of(coat).flies() ? compass(WyvernCoat.byId(coat), here) : WyvernPaint.painted("compass/" + coat + (here ? "" : "_away"), () -> disc(main(coat), here));
    }
    public static final int COMPASS = 37;
    /** A point on the disc's rim, to the right until it is turned: for the animals whose mark is not drawn from above. */
    public static ResourceLocation pointer() { return WyvernPaint.painted("compass/pointer", WyvernCloth::point); }
    public static final int POINTER = 45;
    static int[][] point() {
        int[][] out = new int[POINTER][POINTER];
        int m = POINTER / 2;
        for (int x = 0; x < 7; x++) for (int y = -3; y <= 3; y++) {
            int half = 3 - (x + 1) / 2;
            if (Math.abs(y) > half) continue;
            boolean rim = x == 0 || Math.abs(y) == half;
            out[m + y][m + R - 2 + x] = 0xff000000 | (rim ? 0x3a2c22 : 0xfaf6ee);
        }
        return out;
    }
    private static final int R = 15, NOTCH = 0xa32a25;
    static int[][] disc(int cloth, boolean here) {
        double[] c = WyvernPaint.unit(cloth), trim = WyvernPaint.unit(cloth == WHITE ? BROWN : here ? 0xf3e6c8 : 0xd6c8ae);
        if (!here) {
            double g = (c[0] + c[1] + c[2]) / 3 * .35 + .47;
            c = new double[]{g, g * .94, g * .84};
        }
        int[][] out = new int[COMPASS][COMPASS];
        int m = COMPASS / 2;
        for (int y = -R; y <= R; y++) for (int x = -R; x <= R; x++) {
            double z = Math.hypot(x, y);
            if (z >= R + .5) continue;
            boolean mark = x == 0 && y == R - 3 || y == 0 && Math.abs(x) == R - 3;
            double[] on = mark || z >= R - 2.5 && z < R - 1.5 ? trim : c;
            double shade = z >= R - .5 ? .42 : on == c && z < R - 2.5 && y > 0 && z >= R - 3.6 ? .86 : 1;
            out[m + y][m + x] = WyvernPaint.argb(on[0] * shade, on[1] * shade, on[2] * shade);
        }
        if (here) for (int row = 0; row < 4; row++) for (int x = -Math.max(0, 2 - row); x <= Math.max(0, 2 - row); x++) out[m - R - 1 + row][m + x] = 0xff000000 | NOTCH;
        return out;
    }

    static int[][] dyed(int[][] cloth, int colour) {
        double[] dye = WyvernPaint.unit(colour), thread = WyvernPaint.unit(CREAM), pale = WyvernPaint.unit(PALE), grey = new double[3];
        double light = light(dye), less = Math.min(.9, LIGHTEST / light);
        for (int i = 0; i < 3; i++) dye[i] *= less;
        light *= less;
        for (int i = 0; i < 3; i++) grey[i] = .133 + .48 * light + .1 * (dye[i] - light);
        int[][] out = new int[cloth.length][cloth[0].length];
        for (int y = 0; y < cloth.length; y++) for (int x = 0; x < cloth[y].length; x++) {
            int m = cloth[y][x];
            if (m >>> 24 == 0) continue;
            double much = (m >> 16 & 255) / 255.0 * 1.25, sewn = (m >> 8 & 255) / 255.0;
            double[] d = (m & 255) > 127 ? grey : dye, t = d == grey ? pale : thread;
            out[y][x] = WyvernPaint.argb(d[0] * much + t[0] * sewn, d[1] * much + t[1] * sewn, d[2] * much + t[2] * sewn) & (m & 0xff000000 | 0xffffff);
        }
        return out;
    }
    private static double light(double[] c) { return c[0] * .299 + c[1] * .587 + c[2] * .114; }
}
