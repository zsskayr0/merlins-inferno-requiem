package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import java.util.List;
import java.util.function.Function;

/** The wild nests of the four kinds of wyvern, in three sizes of family: 0 a young pair, 1 three pairs, 2 six of them round the oldest. */
public final class WildNests {
    public enum Kind {
        SOLSTICE(11), TEMPEST(23), VERDANT(37), BOREAL(41);
        private final int salt;
        Kind(int salt) { this.salt = salt; }
    }
    /** What each size is called, the smallest first. */
    public static final List<String> SIZES = List.of("young", "settled", "ancient");

    private WildNests() {}

    /** The same kind, size and seed always give the same nest. {@code trees}: the mod's own, by name: t365 to t367 of the Emerald Grove, amber1 to amber4 of the Amberwood. */
    public static NestLand grow(Kind kind, int size, int seed, Function<String, Tree> trees) {
        int s = kind.salt + size * 101 + seed * 1009;
        return switch (kind) {
            case SOLSTICE -> SolsticeNest.grow(size, s);
            case TEMPEST -> TempestNest.grow(size, s, trees);
            case VERDANT -> VerdantNest.grow(size, s, trees);
            case BOREAL -> BorealNest.grow(size, s);
        };
    }
}
