package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.Measure;
import dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Somewhere a mount can be sent, wherever it was written down. {@code key} tells it from every other; {@code saved} is its
 * number among the player's own places, 0 for a map's; {@code list} is the one its map keeps it in, empty for the player's own.
 */
public record TripPlace(String key, String name, int color, ResourceKey<Level> dimension, double x, double z, boolean favorite, int saved, String list) {
    /** Blocks a second a wyvern goes at on its own, for how long a trip will take. */
    public static final double PACE = Measure.PACE;
    private static final String HOME = "home:";
    private static final int[] INKS = {0xff4a784a, 0xff946822, 0xff46688c, 0xff703e80, 0xff823a30, 0xff5c5c5c, 0xff2f7a78, 0xff8a4668};

    public static TripPlace of(SavedPlace place) {
        return new TripPlace("saved:" + place.id(), place.name(), INKS[Math.floorMod(place.name().hashCode(), INKS.length)], place.dimension(),
                place.pos().getX() + .5, place.pos().getZ() + .5, place.favorite(), place.id(), "");
    }
    /** What it calls home. */
    public static TripPlace home(UUID mob, GlobalPos at) {
        return new TripPlace(HOME + mob, "Home", INKS[1], at.dimension(), at.pos().getX() + .5, at.pos().getZ() + .5, false, 0, "");
    }
    public boolean home() { return key.startsWith(HOME); }
    public TripPlace starred() { return new TripPlace(key, name, color, dimension, x, z, true, saved, list); }
    /** A map's name for something as it can be written here. */
    static String plain(String name) {
        String all = ChatFormatting.stripFormatting(name == null ? "" : name).replaceAll("\\p{Cntrl}", "").strip();
        return all.isEmpty() ? "Waypoint" : all.codePointCount(0, all.length()) <= SavedPlace.LONGEST ? all
                : all.substring(0, all.offsetByCodePoints(0, SavedPlace.LONGEST - 1)).strip() + "\u2026";
    }
    /** A map's bright colour as an ink on paper. */
    static int inked(int color) {
        int out = 0xff;
        for (int at = 16; at >= 0; at -= 8) out = out << 8 | Math.round((color >> at & 255) * .68F + (0x4a3a2a >> at & 255) * .32F);
        return out;
    }
    /** Whether its colour is too light for a light letter. */
    public boolean light() { return .299 * (color >> 16 & 255) + .587 * (color >> 8 & 255) + .114 * (color & 255) > 150; }
    public String letter() { return new String(Character.toChars(name.codePointAt(0))).toUpperCase(Locale.ROOT); }
    public double far(double px, double pz) { return Math.hypot(x - px, z - pz); }

    /** The ones of a dimension that belong, the one just told of first, then its home, the favorites and then the nearest. */
    public static List<TripPlace> sorted(List<TripPlace> all, ResourceKey<Level> dimension, Predicate<TripPlace> belongs, double px, double pz) {
        var out = new ArrayList<>(all.stream().filter(p -> p.dimension.equals(dimension) && belongs.test(p)).toList());
        out.sort(Comparator.comparing((TripPlace p) -> !WyvernGoTo.told(p)).thenComparing(p -> !p.home()).thenComparing(p -> !p.favorite).thenComparingDouble(p -> p.far(px, pz)));
        return out;
    }

    // ---- never a number without its unit

    public static String distance(double blocks) { return Measure.distance(blocks); }
    public static String time(double seconds) { return Measure.time(seconds); }
    public static String told(double blocks, double seconds) { return Measure.told(blocks, seconds); }
}
