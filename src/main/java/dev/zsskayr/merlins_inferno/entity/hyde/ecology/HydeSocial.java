package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.RandomSource;

/**
 * How a wild group is made up. Hydes are solitary and territorial: the common case is one animal, a pair is rare and a
 * mother with young is the only lasting company. {@link #FAMILY} is never rolled; a pair becomes one when a cub is born.
 */
public enum HydeSocial {
    SOLITARY_ADULT, SOLITARY_JUVENILE, MOTHER_AND_OFFSPRING, BREEDING_PAIR, FAMILY;

    public enum Sex { FEMALE, MALE;
        public static Sex of(RandomSource random) { return random.nextBoolean() ? FEMALE : MALE; }
    }

    /** Role inside a territory. Wanderers have none. */
    public enum Role { ADULT, JUVENILE, MOTHER, CUB, MATE, WANDERER;
        public boolean young() { return this == JUVENILE || this == CUB; }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public static Role of(String id) {
            for (Role r : values()) if (r.id().equals(id) || r.name().equals(id)) return r;
            return WANDERER;
        }
    }

    public record Member(Role role, Sex sex) {
        public boolean young() { return role.young(); }
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static HydeSocial of(String id) {
        for (HydeSocial s : values()) if (s.id().equals(id) || s.name().equals(id)) return s;
        return SOLITARY_ADULT;
    }

    /** {@code weights} in ordinal order of the four rollable configurations; non-positive totals fall back to solitary. */
    public static HydeSocial roll(int[] weights, RandomSource random) {
        int total = 0;
        for (int i = 0; i < 4 && i < weights.length; i++) total += Math.max(0, weights[i]);
        if (total <= 0) return SOLITARY_ADULT;
        int pick = random.nextInt(total);
        for (int i = 0; i < 4 && i < weights.length; i++) {
            pick -= Math.max(0, weights[i]);
            if (pick < 0) return values()[i];
        }
        return SOLITARY_ADULT;
    }

    /** The animals of a freshly generated group. A mother has one cub, sometimes two ({@code twinChance}). */
    public List<Member> members(RandomSource random, float twinChance) {
        List<Member> list = new ArrayList<>();
        switch (this) {
            case SOLITARY_ADULT -> list.add(new Member(Role.ADULT, Sex.of(random)));
            case SOLITARY_JUVENILE -> list.add(new Member(Role.JUVENILE, Sex.of(random)));
            case MOTHER_AND_OFFSPRING -> {
                list.add(new Member(Role.MOTHER, Sex.FEMALE));
                list.add(new Member(Role.CUB, Sex.of(random)));
                if (random.nextFloat() < twinChance) list.add(new Member(Role.CUB, Sex.of(random)));
            }
            case BREEDING_PAIR, FAMILY -> {
                list.add(new Member(Role.MATE, Sex.FEMALE));
                list.add(new Member(Role.MATE, Sex.MALE));
            }
        }
        return list;
    }
}
