package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.courser.CourserDye.Part;
import java.util.Locale;

/**
 * The four breeds, one of each land of the Evergarden. A breed is a build, with its own neck, tail, feathers and antlers, and is
 * handed on as one gene; the coat it was drawn in is only the likeliest one for it to be born with. The first of them shows over the others.
 */
public enum CourserKind {
    //     coat      belly     feathers  tips      horns     eyes
    SPRING(0x8a6a43, 0xdccba4, 0x4d4a2c, 0x55602f, 0xd9cba8, 0x8a4f24),
    AUTUMN(0x4e392c, 0x9c8468, 0x2b2524, 0x63302a, 0x7d6c54, 0xe8941c),
    SUMMER(0xc4924e, 0xecdcb4, 0x96441f, 0xd99a3c, 0xf0dca4, 0x3f8f86),
    WINTER(0x7f8a92, 0xdcdcd4, 0x3a4856, 0x8398a8, 0xd8d0bc, 0x6fb4d8);

    private static final CourserKind[] ALL = values();
    private final int[] colours;

    CourserKind(int coat, int belly, int feathers, int tips, int horns, int eyes) { colours = new int[]{coat, belly, feathers, horns, eyes, tips}; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    /** The coat it was drawn in. */
    public String translationKey() { return "phenotype.merlins_inferno.courser." + id(); }
    public String breedKey() { return "breed.merlins_inferno.courser." + id(); }
    public int colour(Part part) { return colours[part.ordinal()]; }
    /** What its feathers end in. */
    public int tips() { return colours[5]; }

    public static CourserKind byId(String id) {
        for (CourserKind kind : ALL) if (kind.id().equals(id)) return kind;
        return null;
    }
}
