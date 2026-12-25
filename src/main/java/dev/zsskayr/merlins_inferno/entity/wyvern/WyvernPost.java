package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import java.util.List;

/**
 * Where a wyvern likes to be about the one it flies with: how much of the way to its place is out to its side and how much back.
 * What it is decides that, and its personality leans it a little. The sides are level; {@code likes} is how high it would rather
 * be, and tells which of them goes under or over once there are enough. Whatever the way, all of them are as far from the one they are with.
 */
public record WyvernPost(double out, double back, double likes) {
    /** They lead: nobody's place is nearer than this to being level with them. */
    private static final double LEADS = .25;
    /** And nobody so far back that it is no longer at their side. */
    private static final double BESIDE = .6;
    /** Whoever likes it this low flies right under them when there are three. */
    private static final double UNDER = -.15;

    public static WyvernPost of(WyvernSpecies kind, Personality personality) { return of(kind, new Individuality(personality, List.of())); }
    public static WyvernPost of(WyvernSpecies kind, Individuality its) {
        double o, b, u;
        switch (kind) {
            case SOLSTICE -> { o = .86; b = .28; u = .52; } // over their shoulder, ready to stoop
            case TEMPEST -> { o = .93; b = .30; u = .10; } // wing to wing
            case BOREAL -> { o = .66; b = .70; u = -.48; } // the wall at their back, and below
            default -> { o = .80; b = .48; u = -.42; } // low, against the land
        }
        o += its.mix(p -> switch (p) { case CAUTIOUS -> -.06; case CURIOUS -> .12; default -> 0; });
        b += its.mix(p -> switch (p) { case BOLD -> -.20; case AGGRESSIVE -> -.10; case CAUTIOUS -> .28; case CURIOUS -> -.12; default -> 0; });
        u += its.mix(p -> switch (p) { case BOLD -> .08; case AGGRESSIVE -> .22; default -> 0; });
        return level(o, Math.max(b, LEADS), u);
    }
    /** All of them a length of one. Up to it, never less far back than they lead. */
    private static WyvernPost level(double o, double b, double u) {
        double far = Math.hypot(o, b), back = Math.clamp(b / far, LEADS, BESIDE);
        return new WyvernPost(Math.sqrt(1 - back * back), back, u);
    }
    boolean likesUnder() { return likes < UNDER; }

    /** On foot there is no over or under: how many blocks further back than the others it walks. */
    static double trails(WyvernSpecies kind, Individuality its) {
        double back = switch (kind) { case SOLSTICE -> -1; case TEMPEST -> -.5; case BOREAL -> 3; case VERDANT -> 1; };
        return back + its.mix(p -> switch (p) { case BOLD, AGGRESSIVE -> -1; case CAUTIOUS -> 1.5; default -> 0; });
    }
}
