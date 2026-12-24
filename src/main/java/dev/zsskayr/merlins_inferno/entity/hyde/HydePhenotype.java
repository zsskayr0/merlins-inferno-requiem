package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The Hyde's coats, in their order of dominance: of two genes, the one that comes first here shows. A coat is four tones,
 * from its deepest shadow to its lightest hair, and the bellies, muzzles and paws that go with it: three of each, always
 * in the same roles, so that a role can be inherited from one coat to another. As in the approved preview,
 * merlins_inferno_docs/docs/hyde/colours/v02.
 */
public enum HydePhenotype {
    BASALT("basalt", 14, new int[]{2, 0, 2}, "16141c 2b2830 48454c 716c6d",
            "Ash 8a8580, Umber 56423a, Soot 27242c", "Soot 2b2830, Umber 513e36, Ash 827c77", "Jet 26252c, Slate 4a5059, Earth 4a342d"),
    JET("carmite", 9, null, "0a0a10 15151c 272730 4b4b55",
            "Smoke 5d5c64, Umber 44322d, Jet 1b1b22", "Jet 1c1c23, Umber 49342d, Ash 7a7470", "Graphite 383940, Umber 46312a, Wine 47262d"),
    ASH("quartz", 13, null, "1f1d25 4a474d 827e7c b9b2a7",
            "Cream cdc2af, Fawn 9d836b, Smoke 4c494f", "Charcoal 3a373c, Fawn 8b705c, Cream c6baa7", "Charcoal 35333a, Umber 4f3b32, Rosewood 70444a"),
    QUARTZ("quartz", 8, new int[]{1, 0, 2}, "282431 6d6c7a c3c5cb eeebe6",
            "Snow eee9df, Pearl b4b0b8, Smoke 77747f", "Mauve 75636a, Silver a3a2ab, Ivory ddd3c3", "Slate 4b4e58, Fawn 8a7061, Burgundy 6a2838"),
    UMBER("carmite", 13, null, "120e13 2d1f1f 583a2c 8d6446",
            "Tan b4926d, Chestnut 7d4932, Sable 2b1f20", "Sable 2a1e20, Chestnut 70402d, Tan a98866", "Sable 2c2224, Chestnut 5d3628, Wine 4c282d"),
    RUSSET("carmite", 9, null, "150e15 43201d 8c4127 c8743f",
            "Cream d9c09d, Copper b0703f, Sable 38221f", "Sable 2f1f20, Chestnut 6c3223, Cream ceb390", "Sable 281d21, Chestnut 5c2c21, Wine 4e272b"),
    DUN("quartz", 9, null, "1d1819 4d3f38 8b7763 bfa98c",
            "Ivory d9cbb1, Clay a3775c, Umber 52423a", "Umber 40332f, Clay 8b6551, Ivory cfbfa4", "Graphite 3c3a3e, Umber 4a3b32, Rosewood 75494a"),
    CARMITE("carmite", 8, new int[]{2, 1, 0}, "120f18 40181f a02a36 d4574d",
            "Clay b98370, Rust 95412c, Aubergine 371a24", "Soot 2b2027, Rosewood 5f353c, Clay a87162", "Graphite 3d4147, Wine 48212a, Umber 4f342a"),
    SLATE("quartz", 6, null, "14151f 303746 5c697b 98a6af",
            "Frost b9c1c4, Steel 7d8d9c, Ink 2b3040", "Ink 272b39, Storm 404d61, Frost aab4b9", "Ink 2a2d39, Storm 3b475b, Plum 463646"),
    MIDNIGHT("carmite", 4, null, "0b0c16 171c31 2a3a5b 53708f",
            "Steel 7a8fa5, Storm 44597a, Ink 161a2b", "Ink 141828, Storm 3a4d6b, Steel 71869c", "Ink 1a1d2b, Slate 495565, Plum 3e3145"),
    MOSS("carmite", 4, null, "10120f 282d20 555d38 90955f",
            "Lichen b3b38e, Olive 7d7844, Bog 2c3125", "Bog 292e25, Fern 43502f, Lichen a6a884", "Bog 2c3028, Bark 4b3c2b, Russet 63402f"),
    PINE("carmite", 3, null, "0b1115 152726 2b4d41 5f856b",
            "Sage 98ab93, Moss 616e44, Deepwood 172624", "Deepwood 152220, Moss 4c5b39, Sage 8d9f89", "Deepwood 1a2625, Bark 45382c, Plum 3f3038");

    /** Where a Hyde has colour besides its coat. The paws' is that of its bare skin: nose, ears and patagium have it too. */
    public enum Part { BELLY, MUZZLE, PAWS }
    public record Tone(String name, int rgb) {
        private static Tone read(String it) {
            String[] words = it.strip().split(" ");
            return new Tone(words[0], Integer.parseInt(words[1], 16));
        }
    }

    private static final HydePhenotype[] ALL = values();

    /** The one of the three drawings, by its texture's coat, that it is painted on. */
    public final String draw;
    /** How likely it is in the wild, against the others. */
    public final int odds;
    /** The roles that make one of the three coats there were before the others: with these it wears that very texture. Null for a new one. */
    final int[] first;
    private final int[] tones;
    private final List<List<Tone>> parts;

    HydePhenotype(String draw, int odds, int[] first, String tones, String... parts) {
        this.draw = draw;
        this.odds = odds;
        this.first = first;
        this.tones = Arrays.stream(tones.split(" ")).mapToInt(t -> Integer.parseInt(t, 16)).toArray();
        this.parts = Arrays.stream(parts).map(p -> Arrays.stream(p.split(",")).map(Tone::read).toList()).toList();
    }

    /** One of the three coats there were before the others. */
    public boolean isFirst() { return first != null; }
    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "phenotype.merlins_inferno.hyde." + id(); }
    /** From its deepest shadow, 0, to its lightest hair, 3. */
    public int tone(int at) { return tones[at]; }
    public List<Tone> of(Part part) { return parts.get(part.ordinal()); }

    public static HydePhenotype fromId(String value) {
        HydePhenotype known = byId(canonicalId(value));
        return known == null ? BASALT : known;
    }
    static HydePhenotype byId(String id) {
        for (HydePhenotype coat : ALL) if (coat.id().equals(id)) return coat;
        return null;
    }

    /** Preserve unknown nonempty save IDs for a future reader. Rendering has its own fallback. */
    public static String canonicalId(String value) {
        if (value == null || value.isBlank()) return "basalt";
        String plain = value.strip().toLowerCase(Locale.ROOT);
        return switch (plain) {
            case "ashen" -> "quartz";
            case "fawn" -> "carmite";
            default -> byId(plain) != null ? plain : value;
        };
    }
}
