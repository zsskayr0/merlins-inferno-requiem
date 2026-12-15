package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.util.RandomSource;

/**
 * How a wild group is made up. Hydes are territorial but live in small groups: a den holds a pair, a mother with young,
 * a pair with their cubs or a small pack (the pair, a grown offspring that stayed, and a cub). Only wanderers, which
 * have no den, live alone; the solitary configurations remain for them and for a wanderer that claims an empty den.
 */
public enum HydeSocial {
    SOLITARY_ADULT, SOLITARY_JUVENILE, MOTHER_AND_OFFSPRING, BREEDING_PAIR, FAMILY, PACK;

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

    /** {@code weights} in ordinal order; missing entries weigh nothing and non-positive totals fall back to solitary. */
    public static HydeSocial roll(int[] weights, RandomSource random) {
        int n = Math.min(values().length, weights.length), total = 0;
        for (int i = 0; i < n; i++) total += Math.max(0, weights[i]);
        if (total <= 0) return SOLITARY_ADULT;
        int pick = random.nextInt(total);
        for (int i = 0; i < n; i++) {
            pick -= Math.max(0, weights[i]);
            if (pick < 0) return values()[i];
        }
        return SOLITARY_ADULT;
    }

    /**
     * The animals of a freshly generated group. A litter is one cub, sometimes two ({@code twinChance}); a pack's litter is
     * always one, so it stays at four.
     */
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
            case BREEDING_PAIR -> {
                list.add(new Member(Role.MATE, Sex.FEMALE));
                list.add(new Member(Role.MATE, Sex.MALE));
            }
            case FAMILY -> {
                list.add(new Member(Role.MATE, Sex.FEMALE));
                list.add(new Member(Role.MATE, Sex.MALE));
                list.add(new Member(Role.CUB, Sex.of(random)));
                if (random.nextFloat() < twinChance) list.add(new Member(Role.CUB, Sex.of(random)));
            }
            case PACK -> {
                list.add(new Member(Role.MATE, Sex.FEMALE));
                list.add(new Member(Role.MATE, Sex.MALE));
                list.add(new Member(Role.ADULT, Sex.of(random)));
                list.add(new Member(Role.CUB, Sex.of(random)));
            }
        }
        return list;
    }

    /**
     * A grown resident as its den sees it. {@code founder} is a parent of the place (a mother or a mate), as opposed to a
     * grown offspring that stayed on.
     */
    public record Adult(UUID id, Sex sex, UUID mate, boolean founder) {}

    /** Room for a mate: the resident who would take one, and the sex the newcomer has to be. */
    public record Opening(UUID partner, Sex wanted) {}

    /**
     * Whether a den is waiting for a mate. A den that already holds a pair, both living there, has none to offer; so does
     * one without grown residents. A resident whose mate died or left is single again. The parents of the place come
     * before their grown young, and when single residents of both sexes are left (a widow and her grown son) nobody is
     * paired, so no den is ever made up of a parent and its offspring.
     */
    public static Opening opening(List<Adult> adults) {
        Set<UUID> here = new HashSet<>();
        for (Adult a : adults) here.add(a.id());
        List<Adult> single = new ArrayList<>();
        for (Adult a : adults) {
            if (a.mate() != null && here.contains(a.mate())) return null;
            single.add(a);
        }
        List<Adult> candidates = single.stream().filter(Adult::founder).toList();
        if (candidates.isEmpty()) candidates = single;
        if (candidates.isEmpty()) return null;
        Sex sex = candidates.getFirst().sex();
        for (Adult a : single) if (a.sex() != sex) return null;
        return new Opening(candidates.getFirst().id(), sex == Sex.FEMALE ? Sex.MALE : Sex.FEMALE);
    }
}
