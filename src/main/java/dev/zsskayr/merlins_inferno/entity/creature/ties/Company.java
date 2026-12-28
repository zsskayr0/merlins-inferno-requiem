package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.Favourites;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Together;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEscape;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster;
import dev.zsskayr.merlins_inferno.item.CollectorsGlassesItem;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * One mount among the others, its owner's and those of other players: it grows close to those it lives with, falls out with some,
 * mourns the ones that die and minds who has its owner's time. What there is between two goes by the world's time, whether their
 * owners are in it or not; what has to do with its owner goes by what they play. Everything here is the same for every kind; what a
 * kind has of its own is how it growls, goes for another and backs a friend. Server only.
 */
public final class Company {
    /** Blocks at which two are together, at which a friend is still felt to be, and at which two rivals growl or go for each other. */
    private static final double NEAR = 32, SEES = 16, STILL = 40, GROWLS = 8, BRAWLS = 12;
    /** Blocks between two homes that are one house, and from which it goes after what killed one of theirs: by itself, and beside its owner. */
    private static final double HOUSE = 48, AVENGES = 48, BESIDE = 24;
    /** What a friend near is good for, and what grief takes away. */
    private static final double CHEERED = .03, WEIGHED = .1;
    /** Life at which a brawl is over, and what it takes to begin one; ticks it may last. */
    private static final float BEATEN = .3F, FIT = .6F;
    private static final int BRAWL = 600;
    /** Points of the bond a day it costs one that takes it to heart to be left out. */
    private static final double SLIGHT = 1;
    /** Life of a foe that is worth telling of. */
    private static final float GREAT = 40;
    /** Ticks between two growls, and between two calls to its friends. */
    private static final int SULKS = 2400, CALLS = 20;

    private final CreatureMount mob;
    private boolean friend, mourns, heavy;
    private int sulks, called;
    private CreatureMount rival;
    private int brawl;
    private EntityType<?> foe;
    private int foeAt;

    public Company(CreatureMount mob) { this.mob = mob; }

    private MinecraftServer server() { return mob.level().getServer(); }
    private Ties ties() { return Ties.of(server()); }
    private Life life() { return ties().life(mob.getUUID()); }
    private Temperament nature() { return mob.individuality().temperament(); }
    private double nature(Scale scale) { return nature() == null ? 50 : nature().now(scale); }
    private Tie with(CreatureMount other) { return ties().between(mob.getUUID(), other.getUUID()); }
    /** Whoever's they are. */
    private List<CreatureMount> others(double within) {
        return mob.level().getEntitiesOfClass(CreatureMount.class, mob.getBoundingBox().inflate(within), one -> one != mob && one.isAlive() && one.owned()
                && one.distanceToSqr(mob) <= within * within);
    }
    /** Whether that one has the same owner. */
    private boolean ours(CreatureMount other) { return mob.getOwnerUUID().equals(other.getOwnerUUID()); }
    private long world() { return mob.level().getGameTime(); }

    // ---- what its body has of it

    /** How well it does by it, 1 being as ever: in its blows and in its pace. */
    public double spirit() { return heavy ? 1 - WEIGHED : friend ? 1 + CHEERED : 1; }
    /** What of a blow reaches it. */
    double shielded() { return friend ? 1 - CHEERED : 1; }
    /** One of them has died of late: it is quiet, and does not play. */
    public boolean mourns() { return mourns; }
    /** The place it goes to see, when that is in this world; null when there is none. */
    public Vec3 grave() {
        if (!mourns) return null;
        Mourning one = life().mourning;
        return one == null || !one.place.dimension().equals(mob.level().dimension()) ? null : Vec3.atBottomCenterOf(one.place.pos());
    }

    // ---- its days

    /** Every tick of one that is somebody's. */
    public void tick() {
        if (sulks > 0) sulks--;
        if (rival != null && (--brawl <= 0 || !rival.isAlive() || rival.level() != mob.level() || mob.isVehicle() || mob.coming() || mob.down() || rival.down()
                || mob.distanceToSqr(rival) > 40 * 40 || rival.company.rival != mob)) part();
        if ((mob.tickCount + mob.getId()) % 40 == 0) look();
    }
    private void look() {
        ServerPlayer owner = mob.keeper();
        Life life = life();
        if (owner != null && life.mourning != null) {
            life.mourning.told(nature());
            if (life.mourning.over(CreatureMount.played(owner))) {
                life.mourning = null;
                ties().setDirty();
            }
        }
        mourns = life.mourning != null;
        boolean was = heavy;
        heavy = mourns && life.mourning.kind() == Mourning.Kind.HEAVY;
        boolean had = friend;
        friend = false;
        if (!mob.down()) for (CreatureMount other : others(had ? STILL : NEAR)) {
            Tie tie = with(other);
            if (tie == null && !other.down() && mob.distanceToSqr(other) < SEES * SEES && mob.hasLineOfSight(other)) {
                tie = meet(other); // somebody new
                ties().setDirty();
            }
            if (tie == null) continue;
            if (!mourns && !other.down() && tie.friends()) friend = true;
            if (tie.word().rivals()) meets(other, tie, owner);
        }
        if (friend != had || heavy != was) mob.spirited(spirit());
    }
    /** A minute of the world. */
    public void minute() {
        long now = world();
        life().looks(now);
        for (CreatureMount other : others(NEAR)) if (mob.getUUID().compareTo(other.getUUID()) < 0) lives(other, now);
        Breeding.minute(mob);
        Lineage.of(server()).notes(mob);
        ties().setDirty();
    }
    /** A minute of its owner's play. */
    public void minute(ServerPlayer owner, long now) {
        Life life = life();
        if (life.tended < 0 || life.tended > now) life.tended = now;
        if (mob.steeredBy(owner)) tended(.05, now);
        minds(owner, Favourites.of(server()).of(owner.getUUID()), now);
        ties().setDirty();
    }
    /** Days more it takes for two that are not of one kind. */
    private static double apart(CreatureMount a, CreatureMount b) {
        return a.getType() == b.getType() ? 0 : CallKind.of(a.callCoat()) == CallKind.of(b.callCoat()) ? 1 : 2;
    }
    private double days(CreatureMount other) { return Tie.days(nature(), other.company.nature()); }
    private Tie meet(CreatureMount other) {
        Tie tie = with(other);
        if (tie != null) return tie;
        life().tell(Life.Event.MET, other.getUUID(), called(other), today());
        other.company.life().tell(Life.Event.MET, mob.getUUID(), called(mob), today());
        Together.met(mob, other);
        return ties().put(mob.getUUID(), other.getUUID(), Tie.met(days(other), apart(mob, other)));
    }
    private void lives(CreatureMount other, long now) {
        if (mob.down() || other.down()) return;
        Tie tie = meet(other);
        Life mine = life(), theirs = other.company.life();
        ServerPlayer owner = ours(other) ? mob.keeper() : null;
        UUID favourite = owner == null ? null : Favourites.of(server()).of(owner.getUUID());
        boolean house = nature(Scale.AGGRESSION) >= 65 && other.company.nature(Scale.AGGRESSION) >= 65 && oneHouse(other),
                jealous = favourite != null && (mine.left && other.getUUID().equals(favourite) || theirs.left && mob.getUUID().equals(favourite)),
                along = (mob.goesAlong() || mob.ridden()) && (other.goesAlong() || other.ridden()), pairs = mayPair(other), couple = false;
        Tie.Word was = tie.word();
        if (tie.last() >= 0 && now - tie.last() > Life.STILL && mine.stayed(tie.last(), now) && theirs.stayed(tie.last(), now))
            couple = tie.passes(days(other), house, pairs, courtship(other), now);
        tie.live(days(other), along ? 1.5 : 1, !house && !jealous, now);
        if (house) tie.strains(Tie.Cause.HOUSE, Tie.HOUSE, now);
        if (jealous) tie.strains(Tie.Cause.JEALOUSY, Tie.JEALOUSY, now);
        else if (owner != null && CreatureMount.played(owner) - Math.min(mine.tended, theirs.tended) <= Tie.DAY) tie.eases(.2); // there is enough of their owner for both
        changed(other, tie, was);
        if (pairs && tie.courts((along ? 1.5 : 1) / Tie.MINUTES, courtship(other)) || couple && tie.mates()) couple(other);
    }
    private boolean oneHouse(CreatureMount other) {
        var a = mob.home();
        var b = other.home();
        return a != null && b != null && a.dimension().equals(b.dimension()) && a.pos().distSqr(b.pos()) <= HOUSE * HOUSE;
    }

    /** They are something else to each other than they were. */
    private void changed(CreatureMount other, Tie tie, Tie.Word was) {
        Tie.Word is = tie.word();
        if (is == was) return;
        Life.Event event = switch (is) {
            case FRIENDS -> tie.news() ? Life.Event.FRIENDS : null;
            case STRAINED -> was.rivals() ? Life.Event.RECONCILED : switch (tie.cause()) {
                case FOOD -> Life.Event.STRAINED_FOOD;
                case JEALOUSY -> Life.Event.STRAINED_JEALOUSY;
                default -> Life.Event.STRAINED_HOUSE;
            };
            case RIVALS -> was == Tie.Word.FEUDING ? null : Life.Event.RIVALS;
            case FEUDING -> Life.Event.FEUDING;
            default -> was.rivals() ? Life.Event.RECONCILED : null;
        };
        if (event != null) both(event, other);
    }

    // ---- what is told of it

    private long today() { return server().overworld().getDayTime() / 24000; }
    private void both(Life.Event event, CreatureMount other) {
        boolean anew = life().tell(event, other.getUUID(), called(other), today());
        other.company.life().tell(event, mob.getUUID(), called(mob), today());
        ties().setDirty();
        if (!anew) return;
        says(event, other.getDisplayName());
        if (!ours(other)) other.company.says(event, mob.getDisplayName());
    }
    private void alone(Life.Event event, UUID other, String name, boolean aloud) {
        boolean anew = life().tell(event, other, name, today());
        ties().setDirty();
        if (anew && aloud) says(event, Component.literal(name));
    }
    private void says(Life.Event event, Component other) { tells(server(), mob.getOwnerUUID(), event, Component.translatable(event.key(), mob.getDisplayName(), other)); }
    /** To that player; one that is away is told of it when they are back, if it is not to be missed. */
    private static void tells(MinecraftServer server, UUID player, Life.Event event, Component what) {
        if (event.kept() && player != null) dev.zsskayr.merlins_inferno.entity.creature.MountNews.tells(server, player, what);
        ServerPlayer one = server.getPlayerList().getPlayer(player);
        if (one != null) one.displayClientMessage(what, true);
        else if (event.kept()) Ties.of(server).misses(player, what);
    }
    private static String called(CreatureMount one) { return one.getDisplayName().getString(); }
    /** One line of its last days, as a sentence: whoever has a new name since goes by that. */
    public Component sentence(Life.Line line) {
        var entry = line.other() == null ? null : WyvernRoster.get(server()).of(line.other());
        String name = entry == null || entry.name.isEmpty() ? line.name() : entry.name;
        return line.event() == Life.Event.MET ? met(mob.getDisplayName(), name, today() - line.day()) : Component.translatable(line.event().key(), mob.getDisplayName(), name);
    }
    /** That one met the other so many days ago. */
    static Component met(Component one, String other, long days) {
        String key = Life.Event.MET.key();
        return days < 1 ? Component.translatable(key, one, other) : days < 2 ? Component.translatable(key + "_yesterday", one, other) : Component.translatable(key + "_ago", one, other, days);
    }
    public Life remembered() { return life(); }
    /** It has become the one its owner lives most with. */
    public void favoured() { alone(Life.Event.FAVOURITE, null, "", true); }
    /** Another player got it up as it lay fallen. */
    public void saved(net.minecraft.world.entity.player.Player by) { alone(Life.Event.SAVED, by.getUUID(), by.getGameProfile().getName(), true); }

    // ---- its owner's time

    /** Its owner did something with it; {@code comfort}: days it takes off its grief. */
    public void tended(double comfort, long now) {
        Life life = life();
        life.tend(now);
        if (life.mourning != null && comfort > 0) life.mourning.comfort(comfort, now);
        ties().setDirty();
    }
    public boolean left() { return life().left; }
    private void minds(ServerPlayer owner, UUID favourite, long now) {
        Life life = life();
        boolean aside = favourite != null && !favourite.equals(mob.getUUID()) && Life.aside(life.tended, ties().life(favourite).tended, nature(Scale.COMPANIONSHIP), now);
        CreatureBond bond = mob.bond();
        if (aside && !life.left) {
            life.left = true;
            life.floor = CreatureBond.Friendship.values()[Math.max(0, bond.friendship().ordinal() - 1)].from;
            var other = WyvernRoster.get(server()).of(favourite);
            alone(Life.Event.LEFT_OUT, favourite, other == null ? "" : name(other), true);
        }
        if (aside && (nature(Scale.COMPANIONSHIP) >= 70 || nature(Scale.AGGRESSION) >= 65)) life.cost += mob.wronged(owner, Math.min(SLIGHT / Tie.MINUTES, bond.points() - life.floor));
        if (!life.left && life.cost > 0) { // it is given back within the day
            double back = Math.min(life.cost, Math.max(.01, life.owed / Tie.MINUTES));
            life.cost = life.cost - back < .001 ? 0 : life.cost - back;
            mob.mended(owner, back);
        }
    }
    private static String name(WyvernRoster.Entry entry) { return entry.name.isEmpty() ? Component.translatable(CallKind.nameKey(entry.coat)).getString() : entry.name; }

    // ---- food

    /** It ate what lay on the ground, with a hungry one looking on. */
    public void ate() {
        if (mob.level().isClientSide || !mob.owned()) return;
        for (CreatureMount other : others(BRAWLS)) {
            if (!other.vitals().hungry() || other.down() || other.isVehicle()) continue;
            Tie tie = meet(other);
            Tie.Word was = tie.word();
            tie.strains(Tie.Cause.FOOD, 4, world());
            life().tell(Life.Event.TOOK_FOOD, other.getUUID(), called(other), today());
            changed(other, tie, was);
            ties().setDirty();
            return;
        }
    }

    // ---- rivals

    /** One it cannot stand is about: it growls, and at the worst goes for it, if that is its owner's too and they are there to part them. */
    private void meets(CreatureMount other, Tie tie, ServerPlayer owner) {
        if (!quarrels(mob) || !mob.hasLineOfSight(other)) return;
        double away = mob.distanceTo(other) - (mob.getBbWidth() + other.getBbWidth()) / 2;
        long now = world();
        if (owner != null && ours(other) && tie.word() == Tie.Word.FEUDING && away <= BRAWLS && quarrels(other) && !tie.brawledToday(now) && mob.getHealth() > mob.getMaxHealth() * FIT
                && other.getHealth() > other.getMaxHealth() * FIT && WyvernEscape.hunters(owner).isEmpty() && mob.getRandom().nextInt(6) == 0) {
            Tie.Word was = tie.word();
            tie.fought(now);
            both(Life.Event.FOUGHT, other);
            changed(other, tie, was);
            sets(other);
            other.company.sets(mob);
        } else if (owner != null && ours(other) && away <= GROWLS && quarrels(other) && mob.together() != null && mob.together().disputes(other)) sulks = SULKS;
        else if (away <= GROWLS && sulks == 0 && mob.getRandom().nextInt(4) == 0) {
            sulks = SULKS / 2 + mob.getRandom().nextInt(SULKS);
            mob.growlsAt(other);
        }
    }
    private static boolean quarrels(CreatureMount one) {
        return one.mayQuarrel() && one.activeOrder() != Order.STAY && !one.down() && !one.isVehicle() && !one.isPassenger() && !one.isLeashed() && one.foe() == null && !one.coming() && one.company.rival == null;
    }
    private void sets(CreatureMount other) {
        rival = other;
        brawl = BRAWL;
        mob.setsOn(other);
    }
    /** Whether these two are at it just now: nobody else's mount is ever game to one. */
    public boolean fights(LivingEntity other) { return rival != null && rival == other; }
    public CreatureMount rival() { return rival; }
    /** It is over, for both. */
    public void part() {
        CreatureMount other = rival;
        rival = null;
        if (other == null) return;
        mob.letsBe();
        if (other.company.rival == mob) other.company.part();
    }
    /** What one of them can still do to the other: nobody dies of it. */
    float held(float amount) { return Math.min(amount * .5F, mob.getHealth() - mob.getMaxHealth() * BEATEN); }
    void sore() { if (rival != null && mob.getHealth() <= mob.getMaxHealth() * (BEATEN + .05F)) part(); }

    /**
     * An order to its face: whether it will not hear of it, having told whoever gave it why. Only of going along, and never while they
     * ride or are in danger. Any order at all ends a brawl.
     */
    public boolean declines(Player by, Order order) {
        part();
        if (!(by instanceof ServerPlayer owner) || by.getVehicle() instanceof CreatureMount || order != Order.FOLLOW && !(order == Order.GUARD && mob.home() == null)
                || mob.activeOrder() == order || !WyvernEscape.hunters(by).isEmpty()) return false;
        Mourning grief = life().mourning;
        if (grief != null && grief.stays(CreatureMount.played(owner))) {
            by.displayClientMessage(Component.translatable("message.merlins_inferno.ties.stays", mob.getDisplayName()), true);
            return true;
        }
        for (CreatureMount other : others(HOUSE)) {
            Tie tie = with(other);
            if (tie == null || tie.word() != Tie.Word.FEUDING || !other.goesAlong() || !ours(other)) continue;
            by.displayClientMessage(Component.translatable("message.merlins_inferno.ties.not_with", mob.getDisplayName(), other.getDisplayName()), true);
            return true;
        }
        return false;
    }

    // ---- fights beside each other

    /** Something hurt it: its friends that are near are told. */
    void hurt(LivingEntity by) {
        if (by instanceof Mob && !(by instanceof CreatureMount)) {
            foe = by.getType();
            foeAt = mob.tickCount;
        } else if (mob.tickCount - foeAt > 200 && !mob.down()) foe = null;
        if (!(by instanceof Mob beast) || by instanceof CreatureMount || beast instanceof OwnableEntity pet && pet.getOwnerUUID() != null || mob.tickCount - called < CALLS) return;
        called = mob.tickCount;
        for (CreatureMount other : others(NEAR)) {
            Tie tie = with(other);
            if (tie != null && tie.friends() && !other.down() && !other.isVehicle() && other.activeOrder() != Order.STAY && other.company.rival == null) other.backs(by);
        }
    }
    /** What it was after is dead: those that were after it too had it at their side. */
    static void felled(LivingEntity victim, CreatureMount by) {
        ServerPlayer owner = by.keeper();
        Mourning grief = by.company.life().mourning;
        String kind = EntityType.getKey(victim.getType()).toString();
        if (owner != null && grief != null && grief.avenges(CreatureMount.played(owner)) && grief.killer.equals(kind)) by.company.alone(Life.Event.AVENGED, null, grief.name, true);
        for (CreatureMount other : by.company.others(NEAR)) {
            if (other.foe() != victim || other.company.rival != null) continue;
            Tie tie = by.company.meet(other);
            Tie.Word was = tie.word();
            tie.sides(by.company.days(other), by.company.world());
            if (victim.getMaxHealth() >= GREAT && by.company.life().tell(Life.Event.SIDE_BY_SIDE, other.getUUID(), called(other), by.company.today()))
                other.company.life().tell(Life.Event.SIDE_BY_SIDE, by.getUUID(), called(by), by.company.today());
            by.company.changed(other, tie, was);
        }
        by.company.ties().setDirty();
    }

    // ---- what they do together

    /** Its friends about it, the nearest first. */
    public List<CreatureMount> friends(double within) {
        return others(within).stream().filter(one -> {
            Tie tie = with(one);
            return tie != null && tie.friends();
        }).sorted(java.util.Comparator.comparingDouble(mob::distanceToSqr)).toList();
    }
    /** All of its owner's that are about it, friends or not. */
    public List<CreatureMount> about(double within) { return others(within).stream().filter(this::ours).toList(); }
    /** Whoever's they are. */
    public List<CreatureMount> near(double within) { return others(within); }
    /** They have been at something together, and are the closer for it. */
    public void shared(CreatureMount other, Life.Event event) {
        Tie tie = meet(other);
        Tie.Word was = tie.word();
        tie.sides(days(other), world());
        both(event, other);
        changed(other, tie, was);
        if (mayPair(other) && tie.courts(Tie.SIDE, courtship(other))) couple(other);
    }
    /** The same of a grown one and one of the young, who each have it to tell in their own way. */
    public void raised(CreatureMount young, Life.Event own, Life.Event its) {
        Tie tie = meet(young);
        Tie.Word was = tie.word();
        tie.sides(days(young), world());
        boolean anew = life().tell(own, young.getUUID(), called(young), today());
        young.company.life().tell(its, mob.getUUID(), called(mob), today());
        ties().setDirty();
        if (anew) {
            says(own, young.getDisplayName());
            if (!ours(young)) young.company.says(its, mob.getDisplayName());
        }
        changed(young, tie, was);
    }
    /** One that mourns had a friend with it: that much of a day less of it. */
    public void consoled(double days) {
        ServerPlayer owner = mob.keeper();
        Mourning grief = life().mourning;
        if (owner == null || grief == null) return;
        grief.comfort(days, CreatureMount.played(owner));
        ties().setDirty();
    }
    /** It wanted its owner while they were with that one. */
    public void asked(CreatureMount other) { alone(Life.Event.ASKED, other.getUUID(), called(other), true); }

    // ---- couples and their young

    /** Whether the two could be a couple: grown, of one kind, of either sex, and with no other of their own. */
    private boolean mayPair(CreatureMount other) {
        if (mob.getType() != other.getType() || mob.female() == other.female() || !mob.grown() || !other.grown() || !mob.wouldPair(other)) return false;
        UUID mine = mate(), theirs = other.company.mate();
        return (mine == null || mine.equals(other.getUUID())) && (theirs == null || theirs.equals(mob.getUUID())) && !mourns && !other.company.mourns;
    }
    private double courtship(CreatureMount other) { return Tie.courtship(nature(), other.company.nature()); }
    private void couple(CreatureMount other) {
        for (CreatureMount one : List.of(mob, other)) ties().each(one.getUUID(), (id, tie) -> { if (tie != with(other)) tie.leaves(); });
        Breeding.hearts(mob);
        Breeding.hearts(other);
        both(Life.Event.COUPLE, other);
        dev.zsskayr.merlins_inferno.entity.creature.scene.Together.couple(mob, other);
    }
    /** The one it is a couple with, wherever that is and whoever's, or null. */
    public UUID mate() {
        UUID[] mate = {null};
        ties().each(mob.getUUID(), (id, tie) -> { if (tie.mates() && WyvernRoster.get(server()).of(id) != null) mate[0] = id; });
        return mate[0];
    }
    /** Whether its owner is in the world, or that of its mate: young ones only come while somebody is there to know of it. */
    public boolean watched() {
        if (mob.keeper() != null) return true;
        UUID mate = mate();
        return mate != null && there(mate) || !life().litter.isEmpty() && there(life().litter.getFirst().father());
    }
    private boolean there(UUID one) {
        var entry = WyvernRoster.get(server()).of(one);
        return entry != null && server().getPlayerList().getPlayer(entry.owner) != null;
    }
    /** The same, if it is about. */
    public CreatureMount partner(double within) {
        UUID mate = mate();
        return mate == null ? null : others(within).stream().filter(one -> one.getUUID().equals(mate)).findFirst().orElse(null);
    }
    /** She carries none, and has rested from the last. */
    boolean free() { return life().due < 0 && mob.level().getGameTime() >= life().rests; }
    void expects(CreatureMount father) { both(Life.Event.EXPECTING, father); }
    /** For a kind that counts her days itself: she carries that one, and has had it (which is null when there is none). */
    public void carries(CreatureMount father, Unborn one) {
        life().litter = List.of(one);
        expects(father);
    }
    public Unborn had() {
        List<Unborn> litter = life().litter;
        life().litter = List.of();
        ties().setDirty();
        return litter.isEmpty() ? null : litter.getFirst();
    }
    /** Those that are due, none while it is not time. */
    public List<Unborn> due() { return life().due >= 0 && mob.level().getGameTime() >= life().due && watched() ? life().litter : List.of(); }
    /** They are out of her. */
    public void delivered() {
        Life life = life();
        life.litter = List.of();
        life.due = -1;
        life.rests = mob.level().getGameTime() + Breeding.rests(mob);
        ties().setDirty();
    }
    public void laid(Unborn one) {
        var father = WyvernRoster.get(server()).of(one.father());
        alone(Life.Event.LAID, one.father(), father == null ? "" : name(father), true);
        if (father != null && !father.owner.equals(mob.getOwnerUUID()))
            tells(server(), father.owner, Life.Event.LAID, Component.translatable(Life.Event.LAID.key(), mob.getDisplayName(), name(father)));
    }
    /** It is this one's first day: its parents, those that are left of them, have it for their own from now on, and their owners hear of it. */
    public void born(UUID mother, UUID father) {
        Life life = life();
        life.mother = mother;
        life.father = father;
        Lineage.of(server()).notes(mob);
        var roster = WyvernRoster.get(server());
        UUID told = null;
        for (UUID parent : new UUID[]{mother, father}) {
            var entry = parent == null ? null : roster.of(parent);
            if (entry == null) continue;
            ties().put(mob.getUUID(), parent, Tie.kin());
            ties().life(parent).tell(Life.Event.BORE, mob.getUUID(), called(mob), today());
            if (parent.equals(mother)) life.tell(Life.Event.BORN, parent, name(entry), today());
            if (!entry.owner.equals(told)) tells(server(), told = entry.owner, Life.Event.BORE, Component.translatable(Life.Event.BORE.key(), name(entry), mob.getDisplayName()));
        }
        ties().setDirty();
    }

    /** Whether that is the one that bore it, wild or not. */
    public boolean bornOf(CreatureMount other) { return other.getUUID().equals(life().mother); }
    /** Its mother if she is about and on her feet, or else its father, or null. */
    public CreatureMount parent(double within) { return parents(within).stream().findFirst().orElse(null); }
    /** Those of the two that are, the mother first. */
    public List<CreatureMount> parents(double within) {
        Life life = life();
        if (life.mother == null && life.father == null) return List.of();
        return others(within).stream().filter(one -> (one.getUUID().equals(life.mother) || one.getUUID().equals(life.father)) && one.onGround() && !one.isVehicle())
                .sorted(java.util.Comparator.comparingInt(one -> one.getUUID().equals(life.mother) ? 0 : 1)).toList();
    }
    /** The same for one of the wild, where nobody is to be told. What it knows of them already stays. */
    public void descends(UUID mother, UUID father) {
        life().descends(mother, father);
        ties().setDirty();
    }

    /** With what that one can read its blood now, or null: with the glasses while they are worn, and with a lens once it was looked at through one. */
    public Blood.Reader reader(Player who) {
        if (CollectorsGlassesItem.worn(who)) return Blood.Reader.GLASSES;
        return life().readers.contains(who.getUUID()) ? Blood.Reader.LENS : null;
    }
    /** That one looks at it through a lens, and knows its blood from then on. False when it was known to them already. */
    public boolean reads(Player who) {
        if (!life().readers.add(who.getUUID())) return false;
        ties().setDirty();
        return true;
    }

    // ---- births and deaths

    /** Out of an egg there: what came out of the same nest with it is its kin. */
    public void hatched(net.minecraft.core.BlockPos egg) {
        if (mob.level().isClientSide) return;
        long day = today();
        for (UUID other : ties().hatched(mob.getUUID(), GlobalPos.of(mob.level().dimension(), egg), mob.level().getGameTime())) {
            var entry = WyvernRoster.get(server()).of(other);
            life().tell(Life.Event.SIBLINGS, other, entry == null ? called(mob) : name(entry), day);
            ties().life(other).tell(Life.Event.SIBLINGS, mob.getUUID(), called(mob), day);
        }
    }

    /** It is dead, for good: whoever knew it mourns it, wherever they are. */
    public void died() {
        MinecraftServer server = server();
        if (server == null || mob.level().isClientSide || !mob.owned()) return;
        part();
        Lineage.of(server).notes(mob);
        Lineage.of(server).died(mob.getUUID(), today());
        Ties ties = ties();
        var roster = WyvernRoster.get(server);
        String name = called(mob), killer = foe == null ? "" : EntityType.getKey(foe).toString();
        GlobalPos place = GlobalPos.of(mob.level().dimension(), mob.blockPosition());
        // of each player's, the one it was closest to
        java.util.Map<UUID, WyvernRoster.Entry> closest = new java.util.HashMap<>();
        java.util.Map<UUID, Double> most = new java.util.HashMap<>();
        ties.each(mob.getUUID(), (id, tie) -> {
            var entry = roster.of(id);
            if (entry == null || !tie.known() || tie.word().rivals()) return;
            Life life = ties.life(id);
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.owner);
            life.mourning = new Mourning(name, place, killer, owner != null ? CreatureMount.played(owner) : Math.max(0, life.tended));
            life.tell(Life.Event.MOURNS, null, name, today());
            if (tie.closeness() <= most.getOrDefault(entry.owner, -1D)) return;
            most.put(entry.owner, tie.closeness());
            closest.put(entry.owner, entry);
        });
        // one word of it is enough for each, of the one it was closest to
        closest.forEach((player, one) -> tells(server, player, Life.Event.MOURNS, Component.translatable(Life.Event.MOURNS.key(),
                one.name.isEmpty() ? Component.translatable(CallKind.nameKey(one.coat)) : Component.literal(one.name), mob.getDisplayName())));
        ties.forget(mob.getUUID());
    }

    /** The nearest of the kind that killed one of theirs, for one that is out for it; null when there is none it may go for. */
    public Mob grudge(Predicate<Mob> mayFight) {
        if (!mourns || mob.activeOrder() == Order.STAY || rival != null) return null;
        ServerPlayer owner = mob.keeper();
        Mourning grief = life().mourning;
        if (owner == null || grief == null || !grief.avenges(CreatureMount.played(owner)) || owner.getVehicle() == mob) return null;
        double far = mob.goesAlong() ? BESIDE : AVENGES;
        boolean home = mob.guardsHome(); // by the house it leaves a creeper be
        return mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(far, 16, far), one -> one.isAlive() && EntityType.getKey(one.getType()).toString().equals(grief.killer)
                        && !(home && one instanceof net.minecraft.world.entity.monster.Creeper) && !one.hasCustomName() && !(one instanceof OwnableEntity pet && pet.getOwnerUUID() != null) && mob.hasLineOfSight(one) && mayFight.test(one))
                .stream().min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    // ---- for testing

    /** So many days with the nearest other, or so much friction. */
    boolean put(double days, double friction) {
        CreatureMount other = others(NEAR).stream().min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        if (other == null) return false;
        Tie tie = meet(other);
        Tie.Word was = tie.word();
        tie.put(days / days(other), friction);
        changed(other, tie, was);
        ties().setDirty();
        return true;
    }
    /** A couple with the nearest it could be one with. */
    boolean pairs() {
        CreatureMount other = others(NEAR).stream().filter(one -> mob.getType() == one.getType() && mob.female() != one.female() && mob.grown() && one.grown())
                .min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        if (other == null) return false;
        meet(other).pair();
        couple(other);
        return true;
    }
    /** She carries his young, however it is with them; and is due now. */
    boolean carries() {
        CreatureMount other = partner(NEAR);
        if (other == null || mob.term() == null || !mob.female() || life().due >= 0) return false;
        Breeding.conceives(mob, other);
        ties().setDirty();
        return true;
    }
    boolean isDue() {
        if (life().due < 0) return false;
        life().due = mob.level().getGameTime();
        ties().setDirty();
        return true;
    }
    /** Its owner has had no time for it in so many days. */
    void neglected(double days, long now) {
        life().tended = Math.max(0, now - Math.round(days * Tie.DAY));
        ties().setDirty();
    }
}
