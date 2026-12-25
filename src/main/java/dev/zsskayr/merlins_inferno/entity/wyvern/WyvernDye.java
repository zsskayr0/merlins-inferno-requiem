package dev.zsskayr.merlins_inferno.entity.wyvern;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The one table of colours, whatever the species; none belongs to a species, which only has its likelier ones
 * (WyvernWild). The order is that of dominance: of two genes, the one that comes first here shows.
 */
public enum WyvernDye {
    JET(0x232127), CHARCOAL(0x3b393d), UMBER(0x4a3529), CHESTNUT(0x6d3a24), SLATE(0x56606c), RUST(0x8e3d22), COPPER(0xa05a30), MOSS(0x58602f),
    ASH(0x8a8882), BONE(0xcbbd9d), TAWNY(0xa37546), STORM(0x3c516d), BLOOD(0x7c1d1b), OLIVE(0x77713c), SAND(0xb99260), WINE(0x561d2a),
    PINE(0x27473a), MIDNIGHT(0x1f2b46), OCHRE(0xae7a2e), SAGE(0x87957a), STEEL(0x62819a), IVORY(0xe5dcc6), ROSEWOOD(0x884a48), TEAL(0x245559),
    PLUM(0x47294c), SILVER(0xb3b7bb),
    AMBER_EYES(0xf08a1c, Kind.EYES), GOLD_EYES(0xf2b23c, Kind.EYES), EMBER_EYES(0xe8641c, Kind.EYES), GREEN_EYES(0x86a92c, Kind.EYES),
    BLUE_EYES(0x4a90cc, Kind.EYES), SILVER_EYES(0xc3ced4, Kind.EYES),
    /** The ten coats there were before the regions, whole: a colour for each part. None is born with them any more. */
    OLD_SAND("solstice/sand", 0xb98a52, 0xdcc08c, 0xa8552a, 0x43322c, 0x75492f, 0xf08a1c),
    OLD_GOLD("solstice/gold", 0xc08a2e, 0xe6c878, 0x8f3b1e, 0x3a2c23, 0x6a3d1c, 0xf4b02a),
    OLD_COPPER("solstice/copper", 0x96502e, 0xcf9a68, 0xc0702c, 0x33282a, 0x4a2520, 0xf2a12c),
    OLD_BONE("solstice/bone", 0xc9bda2, 0xe8dfc8, 0xb3713f, 0x54473e, 0x87705a, 0xe8a03a),
    OLD_BURNT_BLACK("solstice/burnt_black", 0x453a37, 0x7d6555, 0xb04a1c, 0xa08a68, 0x241f20, 0xff7a1c),
    OLD_MAPLE("tempest/maple", 0x9c3b20, 0xdcae74, 0xb8551f, 0x9a6634, 0x5e2118, 0xf2b23c),
    OLD_AMBER("tempest/amber", 0xb4762a, 0xead09a, 0xcc8428, 0x8a5a30, 0x6a3818, 0xe8641c),
    OLD_SCARLET("tempest/scarlet", 0x8a1f1a, 0xd8b48c, 0xa8341e, 0x7a5236, 0x3c1416, 0xf0bc44),
    OLD_CHESTNUT("tempest/chestnut", 0x6e3c22, 0xd0a878, 0x96582c, 0x8e6c46, 0x3a1e16, 0xeca63a),
    OLD_UMBER("tempest/umber", 0x4c382e, 0xb89e7c, 0x7c4a2a, 0xa08a68, 0x241a18, 0xe2a844),
    GOLD(0xd6a432, Kind.RARE), CRIMSON(0xad141f, Kind.RARE), EMERALD(0x1f7549, Kind.RARE), COBALT(0x28519c, Kind.RARE), TURQUOISE(0x359a94, Kind.RARE),
    AMETHYST(0x673a98, Kind.RARE), SNOW(0xf3f2ee, Kind.RARE),
    RED_EYES(0xc93122, Kind.RARE_EYES), EMERALD_EYES(0x2cb464, Kind.RARE_EYES), ICE_EYES(0x93dcf0, Kind.RARE_EYES), VIOLET_EYES(0x9b5fdc, Kind.RARE_EYES);

    private enum Kind { NATURAL, RARE, EYES, RARE_EYES, OLD }
    /** The regions, by their number in the maps the body is painted from (textures/entity/&lt;species&gt;/&lt;sex&gt;_map.png). */
    public enum Part {
        BODY(0), BELLY(1), MEMBRANE(2), HORN(3), MARKS(4), TAIL(8), EYES(5);
        public final int region;
        Part(int region) { this.region = region; }
    }

    private static final WyvernDye[] ALL = values();
    private static final List<WyvernDye> BODIES = Arrays.stream(ALL).filter(d -> d.kind == Kind.NATURAL || d.kind == Kind.RARE).toList(),
            EYES = Arrays.stream(ALL).filter(d -> d.kind == Kind.EYES || d.kind == Kind.RARE_EYES).toList();

    private final Kind kind;
    private final int[] colours;
    /** The species and the name of the old coat it was, or null. */
    public final String old;

    WyvernDye(int colour) { this(colour, Kind.NATURAL); }
    WyvernDye(int colour, Kind kind) {
        this.kind = kind;
        colours = new int[]{colour};
        old = null;
    }
    WyvernDye(String old, int... colours) {
        kind = Kind.OLD;
        this.colours = colours;
        this.old = old;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return old == null ? "dye.merlins_inferno." + id() : "coat.merlins_inferno." + old.replace('/', '.'); }
    public boolean rare() { return kind == Kind.RARE || kind == Kind.RARE_EYES; }
    public boolean fits(Part part) { return kind == Kind.OLD || (part == Part.EYES) == (kind == Kind.EYES || kind == Kind.RARE_EYES); }
    /** Its colour there. */
    public int colour(Part part) { return kind != Kind.OLD ? colours[0] : part == Part.TAIL ? 0xa81c10 : colours[part.region]; }
    /** Whether it shows over the other. */
    public boolean covers(WyvernDye other) { return ordinal() <= other.ordinal(); }

    /** What may be chosen for a part, in the table's order. */
    public static List<WyvernDye> of(Part part) { return part == Part.EYES ? EYES : BODIES; }
    /** By name, or null. */
    static WyvernDye byId(String id) {
        for (WyvernDye dye : ALL) if (dye.id().equals(id)) return dye;
        return null;
    }
}
