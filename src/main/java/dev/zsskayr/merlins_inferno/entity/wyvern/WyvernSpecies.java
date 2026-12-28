package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.util.Locale;
import net.minecraft.world.entity.EntityType;

/**
 * What tells one kind of wyvern from another, grown; everything they share is WyvernTuning. The id names its files: the
 * library and the traits in data, the model, the gestures and what its body is painted from in assets.
 */
public enum WyvernSpecies {
    SOLSTICE(FlightSpecies.SOLSTICE, new Body(1.3, 1.3, 8, 32.3, -6, 13), new Might(700, 14, 6, 24, 34, 16, .43), new Breath(Kind.FIRE, 8, 18, 0),
            new double[][]{{3.2, 1.3, 0, 3.5, .3, 1.2, 1.2}, {1.9, .9, 0, 2.1, .1, 1.3, 1.3}, {-1.9, -.3, 0, -2, 0, 1.4, 1.1},
                    {-3.4, -.6, 0, -3.6, .1, 1.1, .9}, {0, 0, 2.6, 0, .3, 2.2, .9}, {0, 0, -2.6, 0, .3, 2.2, .9}}),
    /** The jet of them: swift, long winded and thin skinned, its wings swinging back as it goes faster. */
    TEMPEST(FlightSpecies.TEMPEST, new Body(1.2155, 1.313, 7.8, 31.2, -5.4, 17), new Might(400, 8, 3, 17, 25, 10, .3), new Breath(Kind.WIND, 10, 20, 40),
            new double[][]{{2.3, 1, 0, 2.7, .5, 1.1, 1.1}, {1.3, .7, 0, 1.5, .3, 1.2, 1.2}, {-1.9, -.3, 0, -2, -.1, 1.3, 1},
                    {-3.4, -.5, 0, -3.5, 0, 1.4, .9}, {0, 0, 2.8, -.4, .3, 2.4, .8}, {0, 0, -2.8, -.4, .3, 2.4, .8}}),
    /** The walking fortress of them: slow to gather way, four winged, and it raises walls of ice. It never charges. */
    BOREAL(FlightSpecies.BOREAL, new Body(1.2625, 1.175, 13.6, 45, -1.6, 28), new Might(900, 16, 8, 28, 0, 0, 0), new Breath(Kind.ICE, 10, 24, 40),
            new double[][]{{3.7, 1.9, 0, 4.3, 1, 1.8, 1.6}, {2.2, 1.4, 0, 2.5, .9, 1.6, 1.6}, {-2.4, .1, 0, -2.4, .3, 1.7, 1.5}, {-4.4, -.6, 0, -4.7, .2, 1.6, 1.2},
                    {-6.6, -1, 0, -7, .2, 1.4, .8}, {0, .7, 2.8, -.3, .9, 2.6, 1.4}, {0, .7, -2.8, -.3, .9, 2.6, 1.4}}),
    /** The spring of them: slender, long in the tail and quick to turn. It roots what it finds, brings the land into leaf, and goes out of sight where another would throw itself aside. It never charges. */
    VERDANT(FlightSpecies.VERDANT, new Body(1.1115, 1.205, 9.2, 24, -1.5, 17), new Might(500, 10, 4, 20, 0, 0, 0), new Breath(Kind.SPRING, 10, 22, 40),
            new double[][]{{2.4, 1, 0, 2.9, -.1, 1.1, 1.1}, {1.2, .35, 0, 1.6, -.2, 1.1, 1.1}, {-2, -.5, 0, -2.1, -.4, 1.2, .9}, {-3.6, -.6, 0, -3.7, -.45, 1.2, .8},
                    {-5.2, -.7, 0, -5.3, -.45, 1.2, .7}, {0, 0, 2.6, -.2, -.1, 2.3, .8}, {0, 0, -2.6, -.2, -.1, 2.3, .8}});

    /** Its scale by sex, its length as drawn in blocks, the seat on the drawn back (up and along it, in the model's units) and how far its jaws reach past their hinge. */
    public record Body(double male, double female, double length, double seatY, double seatZ, double snout) {}
    /** Hearts' halves. Out of a dive it strikes for {@code strike}, and {@code perSpeed} more for each block a second. */
    public record Might(double health, double armor, double toughness, double bite, double charge, double strike, double perSpeed) {}
    /** Fire, wind that turns to lightning in the rain, or a frost that raises spikes. */
    public enum Kind { FIRE, WIND, ICE, SPRING }
    /** Stamina a second, how far it reaches, and how far a single shot does. */
    public record Breath(Kind kind, double cost, double reach, double shot) {
        public boolean fire() { return kind == Kind.FIRE; }
        public boolean wind() { return kind == Kind.WIND; }
        public boolean ice() { return kind == Kind.ICE; }
        public boolean spring() { return kind == Kind.SPRING; }
    }

    public final FlightSpecies flight;
    public final Body body;
    public final Might might;
    public final Breath breath;
    /** Head, neck, tail, its end, and the wings: ahead, up and aside of its core, ahead and up in flight, width and height. */
    final double[][] parts;
    public final WyvernLibrary library;

    WyvernSpecies(FlightSpecies flight, Body body, Might might, Breath breath, double[][] parts) {
        this.flight = flight;
        this.body = body;
        this.might = might;
        this.breath = breath;
        this.parts = parts;
        library = WyvernLibrary.load(id());
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String nameKey() { return "entity.merlins_inferno." + id() + "_wyvern"; }
    public double size(boolean female) { return female ? body.female : body.male; }
    /** Where its neck begins, ahead of its core and over it, standing and flying, and how far from there its mouth is; in the model's blocks. */
    double neckAhead() { return this == BOREAL ? 1.6 : this == VERDANT ? .6 : .8; }
    public double neckUp(boolean flying) { return this == BOREAL ? flying ? .8 : 1.6 : this == VERDANT ? flying ? -.25 : .4 : flying ? .25 : .7; }
    double reach() { return this == BOREAL ? 3.4 : this == VERDANT ? 2.9 : 2.7; }
    /** Seconds that it fills its chest before anything comes out, on the wing. A Boreal's is as long as the sound of it, and a Verdant's until its hood is open. */
    public double draws() { return this == BOREAL || this == VERDANT ? .7 : WyvernTuning.DRAWING; }
    /** Whether it is the great one with four wings, that nothing slows. */
    public boolean steady() { return this == BOREAL; }
    /** From one seat of the great saddle to the other, in blocks. */
    public double apart() { return switch (this) { case SOLSTICE -> .78; case TEMPEST -> .66; case BOREAL -> .98; case VERDANT -> .7; }; }
    /** Whether it runs things down: on foot by its horns, out of a dive with all of it. */
    public boolean charges() { return might.charge > 0; }
    /** Whether it goes out of sight, and its rider with it. */
    public boolean vanishes() { return this == VERDANT; }
    /** Whether it has a second breath, that raises a wall, on the key that makes others charge. */
    public boolean walls() { return this == BOREAL; }
    public static WyvernSpecies of(EntityType<?> type) {
        return type == ModEntityTypes.TEMPEST_WYVERN.get() ? TEMPEST : type == ModEntityTypes.BOREAL_WYVERN.get() ? BOREAL : type == ModEntityTypes.VERDANT_WYVERN.get() ? VERDANT : SOLSTICE;
    }
}
