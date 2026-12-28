package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/**
 * When a couple has young. Nothing is fed or clicked for it: the two are left at home together, fed and at peace, have somewhere
 * to have them, and the owner of either is in the world; what they think of their owners has no part in it, nor whose they are. How they
 * are had is each kind's own. Server only.
 */
public final class Breeding {
    /** Ticks of the world she carries them and rests after, how many there may be, and how often there is one more. */
    public record Term(long carries, long rests, int most, double more) {}
    /** A look a minute, of which one in four comes to something; and blocks between the two. */
    private static final double CHANCE = .25, WITHIN = 24;
    /** How much longer one with few in her has to rest. */
    private static final double SPARSE = 1.5;

    private Breeding() {}

    /** At home and at ease: left to stay or wander, fed, and well clear of any fight. */
    public static boolean settled(CreatureMount one) {
        if (!one.owned() || !one.isAlive() || one.down() || one.isVehicle() || one.isPassenger() || one.isNoAi()) return false;
        Order order = one.activeOrder();
        return (order == Order.STAY || order == Order.WANDER) && one.vitals().sated() && one.vitals().calm() && !one.company.mourns();
    }
    private static boolean may(CreatureMount one) { return one.grown() && settled(one); }

    /** Once a minute. */
    static void minute(CreatureMount female) {
        if (female.term() == null || !female.female() || !female.company.free() || !female.company.watched() || !may(female) || female.getRandom().nextDouble() >= CHANCE) return;
        CreatureMount male = female.company.partner(WITHIN);
        if (male != null && may(male) && female.roomForYoung()) conceives(female, male);
    }
    public static void conceives(CreatureMount female, CreatureMount male) {
        Term term = female.term();
        Life life = female.company.remembered();
        List<Unborn> litter = new ArrayList<>();
        for (int n = sparse(female) ? 1 : litter(term, female.getRandom()); n > 0; n--) litter.add(female.conceives(male));
        life.litter = List.copyOf(litter);
        for (CreatureMount one : List.of(female, male)) Lineage.of(female.level().getServer()).notes(one);
        life.due = female.level().getGameTime() + term.carries();
        hearts(female);
        hearts(male);
        female.company.expects(male);
    }
    static int litter(Term term, RandomSource random) {
        int n = 1;
        while (n < term.most() && random.nextDouble() < term.more()) n++;
        return n;
    }
    private static boolean sparse(CreatureMount one) { return one.individuality().genes() != null && one.individuality().genes().has(Genes.Flaw.SPARSE); }
    static long rests(CreatureMount female) { return Math.round(female.term().rests() * (sparse(female) ? SPARSE : 1)); }

    public static void hearts(CreatureMount one) {
        if (one.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.HEART, one.getX(), one.getY() + one.getBbHeight(), one.getZ(), 5, .5, .2, .5, 0);
    }
}
