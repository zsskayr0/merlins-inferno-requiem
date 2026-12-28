package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeForaging;
import dev.zsskayr.merlins_inferno.nest.StrayEgg;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestDwellers;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** All those of one wild nest together: who has the watch, who has been seen near it, and who goes for them. What each does about that is {@link NestWatch}. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class NestFamily {
    private static final List<NestFamily> ALL = new ArrayList<>();
    /** Ticks between two looks about, and those for which one who took an egg is not forgiven. */
    private static final int LOOKS = 10, GRUDGE = 24000;
    /** Blocks from her bed within which a mother goes for somebody, and beyond which she turns back to it. */
    private static final double BROODS = 24, TURNS_BACK = 34;
    /** The share of its life under which one of them cries for more help. */
    private static final double HURT = .4;
    /** Ticks from one meal of a bed to the next; until they try again where none was to be had; and, for each bed, from one stray animal to the next. */
    private static final int EATS = 12000, LATER = 1200, STRAYS = 8000;
    /** Blocks past the edge up to which they hunt. */
    private static final double RANGES = 12;
    /** Blocks from which one on the ground turns to a stranger. */
    private static final double TURNS_TO = 64;

    final NestPlan plan;
    private final ServerLevel level;
    /** Each with the bed it belongs to. */
    private final Map<WyvernEntity, Integer> members = new LinkedHashMap<>();
    private List<WyvernEntity> watchers = List.of();
    private final Map<LivingEntity, NestAlarm> strangers = new LinkedHashMap<>();
    private final Map<LivingEntity, Set<WyvernEntity>> after = new HashMap<>();
    /** The one stranger each of them has its eye on. */
    private final Map<WyvernEntity, LivingEntity> eyes = new HashMap<>();
    private final Map<UUID, Long> thieves = new HashMap<>();
    private final Map<LivingEntity, NestChase> chases = new HashMap<>();
    private final List<StrayEgg> strays = new ArrayList<>();
    /** What lies in each bed to be eaten, and when somebody is to go out for more. */
    private final Quarry[] food;
    private final long[] hungry;
    private long next, minutes;
    final NestClan clan;
    private final NestGrowth growth;
    /** Wyverns that are none of theirs and have been looked over: until when they are left alone. */
    private final Map<UUID, Long> suffered = new HashMap<>();

    private NestFamily(ServerLevel level, NestPlan plan) {
        this.level = level;
        this.plan = plan;
        clan = new NestClan(level, plan);
        growth = new NestGrowth(this, clan, level);
        minutes = level.getGameTime() / NestBrood.MINUTE;
        food = new Quarry[plan.homes.size()];
        hungry = new long[food.length];
        for (int i = 0; i < hungry.length; i++) hungry[i] = level.getGameTime() + level.random.nextInt(EATS / 2);
    }
    static NestFamily of(ServerLevel level, NestPlan plan) {
        ALL.removeIf(one -> one.members.keySet().stream().allMatch(WyvernEntity::isRemoved)); // their land was put away
        for (NestFamily one : ALL) if (one.level == level && one.plan.site.equals(plan.site)) return one;
        var made = new NestFamily(level, plan);
        made.next = level.getGameTime();
        ALL.add(made);
        return made;
    }
    @SubscribeEvent static void stopped(ServerStoppedEvent event) { ALL.clear(); }

    /** An egg of a wild nest is about to be taken up, or to fall, by that player's doing if any. */
    public static void robbed(ServerLevel level, BlockPos egg, Player by) {
        if (by != null && (by.isCreative() || by.isSpectator())) return;
        for (NestFamily one : ALL) if (one.level == level && one.edge(egg.getCenter()) < 8) {
            StrayEgg stray = StrayEgg.of(level, egg);
            if (stray != null && one.strays.stream().noneMatch(other -> other.from.equals(stray.from))) one.strays.add(stray);
            if (by == null) continue;
            one.thieves.put(by.getUUID(), level.getGameTime() + GRUDGE);
            one.wronged(by, true);
        }
    }

    /** Whether that egg of a wild nest is kept warm. */
    public static boolean warms(ServerLevel level, BlockPos egg) { return ALL.stream().anyMatch(one -> one.level == level && one.growth.warms(egg)); }
    /** One came out of its egg in a wild nest: it is one of theirs. */
    public static void born(ServerLevel level, BlockPos egg, WyvernEntity young) {
        for (NestFamily one : ALL) if (one.level == level && one.edge(egg.getCenter()) < 8) {
            one.growth.born(egg, young);
            return;
        }
    }
    Set<WyvernEntity> members() { return members.keySet(); }
    /** Nobody is to be driven off just now. */
    boolean quiet() { return strangers.values().stream().noneMatch(alarm -> alarm.stage() == NestAlarm.Stage.FOE); }
    boolean visited() { return strangers.keySet().stream().anyMatch(one -> one instanceof WyvernEntity); }

    void joins(WyvernEntity mob, int bed) {
        members.put(mob, bed);
        clan.holds(mob, bed);
    }
    /** It is dead, or somebody's, or gone to live elsewhere. */
    void loses(WyvernEntity mob) {
        leaves(mob);
        clan.lost(mob.getUUID());
    }
    void leaves(WyvernEntity mob) {
        members.remove(mob);
        eyes.remove(mob);
        after.values().forEach(all -> all.remove(mob));
    }
    double edge(Vec3 at) { return Math.hypot(at.x - plan.site.x() - .5, at.z - plan.site.z() - .5) - plan.site.reach(); }
    /** The bed nearest to a place. */
    int bed(Vec3 at) {
        int best = 0;
        for (int i = 1; i < plan.homes.size(); i++) if (off(at, i) < off(at, best)) best = i;
        return best;
    }
    double off(Vec3 at, int bed) {
        double[] m = plan.homes.get(bed).middle();
        return at.distanceTo(new Vec3(m[0], m[1], m[2]));
    }

    // ---- the watch

    double time() { return level.getGameTime() / 20.0; }
    int watchers() { return watchers.size(); }
    /** Its turn among those who keep the watch; -1 for one who does not. */
    int turn(WyvernEntity mob) { return watchers.indexOf(mob); }

    /** Whoever of them is awake calls this; it does something every so often only. */
    void tick() {
        long now = level.getGameTime();
        if (now < next && next - now <= LOOKS) return;
        next = now + LOOKS;
        members.keySet().removeIf(one -> one.isRemoved() || !one.isAlive() || one.owned());
        var fit = members.keySet().stream().filter(one -> one.rideable() && !one.down()).sorted(Comparator.<WyvernEntity>comparingInt(members::get).thenComparing(WyvernEntity::getUUID)).toList();
        var males = fit.stream().filter(one -> !one.female() || clan.young(one)).toList();
        watchers = males.isEmpty() ? fit : males; // the males have the watch and the young learn it, and the females only where there is no male
        thieves.values().removeIf(until -> until < now);
        strays(now);
        looks();
        goes();
        feeds(now);
        if (now % (STRAYS / Math.max(1, food.length)) < LOOKS) NestDwellers.strays(level, plan, level.random);
        if (now / NestBrood.MINUTE != minutes) {
            minutes = now / NestBrood.MINUTE;
            suffered.values().removeIf(until -> until < now);
            growth.minute(now);
        }
    }

    // ---- what they live on

    /** Whoever was just relieved goes out for his bed when it is time, while all is quiet. */
    private void feeds(long now) {
        if (!quiet()) return;
        for (WyvernEntity mob : members.keySet()) {
            int bed = members.get(mob), turn = turn(mob);
            var sim = mob.flight().sim;
            if (now < hungry[bed] || turn < 0 || !WyvernAge.fights(mob.ageDays()) || !mob.flying() || mob.behaviour().watch().errand().on() || eyes.containsKey(mob) || plan.up(watchers.size(), turn, time()) || sim.stamina < sim.capacity * .4 || food[bed] != null && food[bed].isAlive()) continue;
            Quarry fell = level.getEntitiesOfClass(Quarry.class, about(), one -> one.lies() && java.util.Arrays.stream(food).noneMatch(other -> other == one) && within(mob, one)).stream()
                    .min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
            LivingEntity game = fell != null ? null : level.getEntitiesOfClass(Animal.class, about(), one -> game(one) && within(mob, one)).stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
            hungry[bed] = now + (fell == null && game == null ? LATER : EATS);
            if (fell != null) mob.behaviour().watch().errand().fetches(fell);
            else if (game != null) mob.behaviour().watch().errand().hunts(game);
        }
    }
    private AABB about() {
        double r = plan.site.reach() + RANGES;
        return new AABB(plan.site.x() - r, plan.site.y() - 40, plan.site.z() - r, plan.site.x() + r, plan.site.y() + 60, plan.site.z() + r);
    }
    /** Open to the sky, on their ground, and nobody else's already. */
    private boolean within(WyvernEntity mob, Entity one) {
        return edge(one.position()) < RANGES && !mob.behaviour().watch().under(one.position()) && !one.isInWater() && !mob.behaviour().watch().lets(one.getUUID())
                && members.keySet().stream().noneMatch(other -> one.getUUID().equals(other.behaviour().watch().errand().after()));
    }
    /** What they hunt: what the others of the wild do, and goats. */
    private static boolean game(Animal one) {
        return HydeForaging.prey(one) && !(one instanceof Enemy) || one instanceof Goat && one.isAlive() && !one.isBaby() && !one.hasCustomName() && !one.isLeashed() && !one.isInvulnerable();
    }
    void serves(int bed, Quarry one) { food[bed] = one; }
    /** What there is for it to eat: hers first, and his only where she is not there. */
    Quarry food(int bed, WyvernEntity mob) {
        Quarry one = food[bed];
        if (one == null || !one.isAlive()) return food[bed] = null;
        return one.lies() && eater(bed) == mob ? one : null;
    }
    /** What lies in a bed, whoever eats there: the young have their share of it. */
    Quarry shares(int bed) { return food[bed] != null && food[bed].isAlive() && food[bed].lies() ? food[bed] : null; }
    /** Whose bed it is: her, or him where she is not there. */
    WyvernEntity parent(int bed) {
        return members.keySet().stream().filter(one -> members.get(one) == bed && !clan.young(one) && !one.flying() && off(one.position(), bed) < BROODS).min(Comparator.comparingInt(one -> one.female() ? 0 : 1)).orElse(null);
    }
    /** Where in its bed one of the young sleeps. */
    double[] spot(WyvernEntity mob, int bed) {
        int i = (int) members.keySet().stream().filter(one -> one != mob && members.get(one) == bed && clan.young(one) && one.getUUID().compareTo(mob.getUUID()) < 0).count();
        return NestBrood.spot(plan.homes.get(bed), plan.eggs, i);
    }
    private WyvernEntity eater(int bed) {
        return members.keySet().stream().filter(one -> members.get(one) == bed && one.rideable() && !one.flying() && !one.down() && off(one.position(), bed) < BROODS)
                .min(Comparator.<WyvernEntity>comparingInt(one -> one.female() ? 0 : 1).thenComparing(WyvernEntity::getUUID)).orElse(null);
    }
    /** A place on the floor before whoever is to eat there, clear of the eggs and of what stands about. */
    Vec3 table(int bed, WyvernEntity brings) {
        var home = plan.homes.get(bed);
        WyvernEntity her = members.keySet().stream().filter(one -> one != brings && members.get(one) == bed && one.female() && !one.flying()).findFirst().orElse(null);
        double[] at = her == null ? home.middle() : new double[]{her.getX(), her.getY(), her.getZ()};
        double yaw = her == null ? home.yaw() : her.ground().yaw, r = her == null ? 0 : (her.kind().neckAhead() + her.kind().reach()) * her.getScale();
        Vec3 best = null;
        double most = -1e9;
        for (double turn : new double[]{0, .45, -.45, .9, -.9, 1.35, -1.35}) for (double far : new double[]{r, r * .75}) {
            Vec3 one = new Vec3(at[0], at[1], at[2]).add(-Math.sin(yaw + turn) * far, 0, -Math.cos(yaw + turn) * far);
            BlockPos pos = BlockPos.containing(one.x, one.y + .1, one.z);
            boolean floor = !level.getBlockState(pos).blocksMotion() && level.getBlockState(pos.below()).blocksMotion();
            double clear = plan.eggs.stream().mapToDouble(egg -> Math.hypot(egg[0] + .5 - one.x, egg[2] + .5 - one.z)).min().orElse(9);
            double good = (floor ? 10 : 0) + Math.min(clear, 1.8) * 3 - Math.abs(turn);
            if (good > most) {
                most = good;
                best = one;
            }
        }
        return best;
    }

    // ---- the eggs that are out of the nest

    /** Whether that one has an egg of theirs in their arms. */
    boolean carries(LivingEntity one) { return strays.stream().anyMatch(egg -> egg.holder() == one); }
    private void strays(long now) {
        strays.removeIf(egg -> {
            Player had = egg.holder();
            egg.look(level);
            Player has = egg.holder();
            if (has != null && !has.isCreative() && !has.isSpectator()) thieves.put(has.getUUID(), now + GRUDGE);
            if (had != null && had != has && !carries(had)) {
                NestAlarm alarm = strangers.get(had);
                boolean struck = !had.isAlive() || had.getLastHurtByMob() instanceof WyvernEntity && had.tickCount - had.getLastHurtByMobTimestamp() < 40;
                if (!struck) thieves.remove(had.getUUID()); // given back
                if (alarm != null && struck) alarm.robbed();
                else if (alarm != null) alarm.appeased();
            }
            return egg.home() || egg.free() && edge(egg.seen()) > NestAlarm.HUNTS || egg.lost() > 120 && members.keySet().stream().noneMatch(mob -> mob.behaviour().watch().errand().saves(egg));
        });
        for (StrayEgg egg : strays) if (egg.free() && !egg.rests(now) && members.keySet().stream().noneMatch(mob -> mob.behaviour().watch().errand().saves(egg)))
            members.keySet().stream().filter(mob -> mob.rideable() && !mob.down() && !mob.ridden() && !mob.behaviour().watch().errand().minds() && mob.flight().sim.stamina > mob.flight().sim.capacity * .3)
                    .min(Comparator.comparingDouble(mob -> mob.position().distanceTo(egg.seen()) + (foe(mob) != null ? 60 : 0) + (mob.female() && turn(mob) < 0 ? 40 : 0)))
                    .ifPresent(mob -> {
                        after.values().forEach(all -> all.remove(mob));
                        mob.behaviour().watch().errand().fetches(egg);
                    });
    }

    // ---- the hunt for a thief

    /** How they hunt that one, who has an egg of theirs; null for anybody else. */
    NestChase chase(LivingEntity foe) { return chases.get(foe); }
    NestChase.Part part(WyvernEntity mob, LivingEntity foe) {
        int i = 0;
        for (WyvernEntity one : after.getOrDefault(foe, Set.of())) {
            if (one == mob) break;
            i++;
        }
        return NestChase.part(i);
    }
    /** How many are after that one. */
    int after(LivingEntity foe) { return after.getOrDefault(foe, Set.of()).size(); }
    /** Over the way out of the nest that whoever is in its halls is likeliest to come out by. */
    double[] gate(double[] who, double[] way) {
        double[] best = null;
        for (var home : plan.homes) {
            double[] one = home.way().isEmpty() ? home.middle() : home.way().getLast();
            if (best == null || away(one, who, way) < away(best, who, way)) best = one;
        }
        return best;
    }
    private static double away(double[] gate, double[] who, double[] way) { return Math.hypot(gate[0] - who[0] - way[0] * 12, gate[2] - who[2] - way[2] * 12); }

    // ---- who is about

    private void looks() {
        for (Player player : level.players()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
                strangers.remove(player);
                continue;
            }
            double edge = edge(player.position());
            if (edge < NestAlarm.EDGE * 1.4 || thieves.containsKey(player.getUUID()) && edge < (carries(player) ? NestAlarm.HUNTS : NestAlarm.CHASES)) strangers.computeIfAbsent(player, p -> new NestAlarm());
        }
        rivals();
        eyes.clear();
        strangers.entrySet().removeIf(entry -> {
            LivingEntity one = entry.getKey();
            NestAlarm alarm = entry.getValue();
            if (one.isRemoved() || !one.isAlive() || one.level() != level || alarm.rival() && one instanceof WyvernEntity other && (other.ridden() || members.containsKey(other))) return true;
            double edge = edge(one.position());
            int bed = bed(one.position());
            WyvernEntity by = sees(one, off(one.position(), bed));
            var was = alarm.stage();
            boolean carries = carries(one), hunted = alarm.thief() && was == NestAlarm.Stage.FOE;
            if (by != null && edge < (carries ? NestAlarm.HUNTS : NestAlarm.CHASES) && thieves.containsKey(one.getUUID())) alarm.wronged(carries || alarm.thief());
            alarm.tick(LOOKS / 20.0, edge, off(one.position(), bed), by != null, patience(bed));
            if (alarm.stage() == NestAlarm.Stage.FOE && carries) {
                Vec3 at = one.position();
                chases.computeIfAbsent(one, thief -> new NestChase()).moved(new double[]{at.x, at.y, at.z}, LOOKS / 20.0);
            } else chases.remove(one);
            // they got away, and are told what is thought of it
            if (hunted && alarm.stage() == NestAlarm.Stage.CALM) after.getOrDefault(one, Set.of()).stream().findFirst().ifPresent(mob -> mob.voice().roars());
            if (alarm.stage() == NestAlarm.Stage.CALM) return edge > NestAlarm.EDGE * 1.4 || !(one instanceof Player) && !(alarm.rival() && edge < NestAlarm.LAND);
            if (alarm.rival() && one instanceof WyvernEntity other) {
                if (alarm.stage() == NestAlarm.Stage.WARNED && was != NestAlarm.Stage.WARNED) other.behaviour().watch().warnedOff(by, new Vec3(plan.site.x(), plan.site.y(), plan.site.z()));
                if (alarm.settled()) {
                    suffered.put(other.getUUID(), level.getGameTime() + WyvernAge.DAY);
                    return true;
                }
            }
            if (by != null && was == NestAlarm.Stage.CALM) by.voice().say(WyvernVoice.CALL); // the first to see them tells the others
            else if (by != null && was != NestAlarm.Stage.FOE && alarm.stage() == NestAlarm.Stage.FOE) by.voice().roars();
            eyes(one, alarm);
            return false;
        });
        chases.keySet().removeIf(one -> !strangers.containsKey(one));
        after.keySet().removeIf(one -> !strangers.containsKey(one) || strangers.get(one).stage() != NestAlarm.Stage.FOE);
    }
    private int looked;
    /** Other wyverns on their land, that are nobody's burden just now. One with a rider is met for its rider. */
    private void rivals() {
        if (looked++ % 4 != 0) return;
        for (WyvernEntity one : level.getEntitiesOfClass(WyvernEntity.class, about().inflate(NestAlarm.LAND, 60, NestAlarm.LAND), other -> !members.containsKey(other) && other.isAlive() && !other.down() && !other.ridden()
                && WyvernAge.fights(other.ageDays()) && !suffered.containsKey(other.getUUID()) && clan.place(other.getUUID()) == null && edge(other.position()) < NestAlarm.LAND)) strangers.computeIfAbsent(one, other -> new NestAlarm(true));
    }
    /** One of them who has seen that one, or null. */
    private WyvernEntity sees(LivingEntity one, double bed) {
        if (WyvernEntity.unseen(one)) return null;
        double far = bed < NestAlarm.BESIDE ? NestAlarm.SIGHT : NestAlarm.sees(level.isNight(), one.isShiftKeyDown() && !one.isPassenger(), one.isInvisible());
        WyvernEntity best = null;
        for (WyvernEntity mob : members.keySet()) {
            double off = mob.distanceTo(one);
            if (off < far && (best == null || off < best.distanceTo(one)) && mob.hasLineOfSight(one)) best = mob;
        }
        return best;
    }
    /** How long those of a bed put up with somebody by it, in seconds. */
    private double patience(int bed) {
        return members.entrySet().stream().filter(entry -> entry.getValue() == bed).mapToDouble(entry -> entry.getKey().individuality().mix(NestAlarm::patience)).min().orElse(NestAlarm.patience(dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality.CURIOUS));
    }
    /** The nearest guard goes over to them, and those on the ground turn to them. */
    private void eyes(LivingEntity one, NestAlarm alarm) {
        members.keySet().stream().filter(mob -> mob.flying() && turn(mob) >= 0 && !mob.behaviour().watch().errand().on() && !eyes.containsKey(mob)).min(Comparator.comparingDouble(mob -> mob.distanceToSqr(one))).ifPresent(mob -> eyes.put(mob, one));
        for (WyvernEntity mob : members.keySet()) if (!mob.flying() && mob.distanceTo(one) < TURNS_TO && mob.hasLineOfSight(one)) {
            LivingEntity other = eyes.get(mob);
            if (other == null || mob.distanceTo(one) < mob.distanceTo(other)) eyes.put(mob, one);
        }
    }
    /** Whom it has its eye on, or null. */
    LivingEntity eyes(WyvernEntity mob) { return eyes.get(mob); }
    /** Whether they are past being only watched. */
    boolean warned(LivingEntity one) { return strangers.containsKey(one) && strangers.get(one).stage().compareTo(NestAlarm.Stage.WARNED) >= 0; }
    /** Whether it is the nearest of them on the ground, whose part it is to warn. */
    boolean speaks(WyvernEntity mob, LivingEntity one) {
        double off = mob.distanceToSqr(one);
        return WyvernAge.fights(mob.ageDays()) && eyes.entrySet().stream().noneMatch(entry -> entry.getValue() == one && entry.getKey() != mob && WyvernAge.fights(entry.getKey().ageDays()) && !entry.getKey().flying() && entry.getKey().distanceToSqr(one) < off);
    }
    void look(WyvernEntity mob, LivingEntity one) { mob.sign(Sign.LOOK, one, one.getEyePosition()); }

    // ---- against whom, and with how many

    /** One of them was struck. */
    void hurt(LivingEntity by) {
        if (by instanceof Player || by instanceof CreatureMount) wronged(by, false);
    }
    private void wronged(LivingEntity by, boolean egg) {
        strangers.computeIfAbsent(by, one -> new NestAlarm()).wronged(egg);
        next = level.getGameTime();
    }
    private void goes() {
        strangers.forEach((foe, alarm) -> {
            if (alarm.stage() != NestAlarm.Stage.FOE) return;
            int bed = bed(foe.position());
            var all = after.computeIfAbsent(foe, one -> new LinkedHashSet<>());
            all.removeIf(mob -> !may(mob, foe, bed, true));
            boolean strong = foe.getVehicle() instanceof CreatureMount || foe instanceof CreatureMount
                    || !all.isEmpty() && WyvernTactics.mighty(foe, all.iterator().next().getAttributeValue(Attributes.ATTACK_DAMAGE));
            boolean hurt = all.stream().anyMatch(mob -> mob.getHealth() < mob.getMaxHealth() * HURT);
            int wanted = alarm.wanted(plan.homes.size(), strong, hurt);
            if (all.size() >= wanted) return;
            var others = members.keySet().stream().filter(mob -> after.values().stream().noneMatch(set -> set.contains(mob)) && may(mob, foe, bed, false))
                    .sorted(Comparator.comparingDouble(mob -> mob.distanceTo(foe) - (members.get(mob) == bed ? 200 : 0) - (mob.flying() ? 60 : 0))).limit(wanted - all.size()).toList();
            for (WyvernEntity mob : others) {
                if (!all.isEmpty()) mob.voice().roars(); // it answers the call
                all.add(mob);
            }
        });
    }
    /** Whether it goes for that one, or stays with it. */
    private boolean may(WyvernEntity mob, LivingEntity foe, int bed, boolean already) {
        if (!members.containsKey(mob) || mob.down() || mob.ridden() || mob.behaviour().watch().errand().minds() || !WyvernAge.fights(mob.ageDays()) || !mob.canAttack(foe)) return false;
        boolean own = members.get(mob) == bed;
        double off = off(foe.position(), members.get(mob)), share = mob.getHealth() / mob.getMaxHealth();
        if (mob.female() && turn(mob) < 0) return off < (already ? TURNS_BACK : BROODS); // she does not leave her eggs
        if (own && off < BROODS) return true;
        if (share < mob.individuality().mix(one -> one.retreatBelow) + (already ? 0 : .15)) return false;
        return already || own || mob.personality().volunteers((float) share);
    }
    /** Whom it is to go for, or null. */
    LivingEntity foe(WyvernEntity mob) {
        for (var entry : after.entrySet()) if (entry.getValue().contains(mob)) return entry.getKey();
        return null;
    }
}
