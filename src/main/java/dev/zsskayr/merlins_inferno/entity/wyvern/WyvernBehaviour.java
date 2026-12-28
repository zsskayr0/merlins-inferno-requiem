package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightEscort;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What a Solstice does with nobody on its back: a first, plain mind. It answers a Step on the ground and a FlightInput in the air. */
final class WyvernBehaviour {
    private static final Order[] ORDERS = Order.values();
    private final WyvernEntity mob;
    private final CreatureBond bond;
    private Order order = Order.STAY;
    private LivingEntity target;
    private int lost, cooldown, greeted, careDelay, idle, stuck;
    private BlockPos post;
    private Vec3 goal;
    /** The end of a flight of its own, and how long until it wants to be there. */
    private Vec3 perch;
    private int aloft, pause = 100;
    private boolean romps;
    private double ridden;
    /** Ticks left in which it is coming because it was called, whatever its order. */
    private int called;
    /** Its owner, in the air and in sight, while it is to come and take them on its back there. */
    private Player falling;
    /** Its flight at the side of an owner who flies too, and how far from them that is: in their own wings, and on another wyvern. */
    private final FlightEscort escort = new FlightEscort();
    private static final double ASIDE = 8, ABREAST = 17, LOST_SIGHT = 640;
    /** The others that fly with that owner, looked for now and then, and how far from the owner. */
    private List<WyvernEntity> mates = List.of();
    private static final double FLOCK = 128;
    /** What it keeps to when it is let wander. */
    private final Roaming roaming;
    private final WyvernFright fright;
    private final WyvernEscape escape;
    /** What it does by its own nature, or for its own hunger. */
    private final WyvernRetreat retreat;
    private final WyvernHunt hunt;
    private final WyvernFetch fetch;
    private final WyvernTag tag;
    private final WyvernShield shield;
    private final WyvernTogether together;
    private final WyvernLaying laying;
    private final NestWatch watch;
    private final WyvernPair pair;
    /** Where it goes back to after it left a fight; null when it is not on its way there. */
    private Vec3 returning;
    /** It ran from where it was told to stay, and is to go back there. */
    private boolean fled;
    /** Blocks from which the grown ones come for a young one that is hurt. */
    private static final double GUARDS = 48;
    /** Blocks from which one of the young goes to be with its mother, or its father. */
    private static final double PARENTS = 40;

    WyvernBehaviour(WyvernEntity mob, CreatureBond bond) {
        this.mob = mob;
        this.bond = bond;
        roaming = new Roaming(mob);
        fright = new WyvernFright(mob);
        escape = new WyvernEscape(mob);
        retreat = new WyvernRetreat(mob);
        hunt = new WyvernHunt(mob);
        fetch = new WyvernFetch(mob);
        tag = new WyvernTag(mob);
        shield = new WyvernShield(mob);
        together = new WyvernTogether(mob);
        laying = new WyvernLaying(mob);
        watch = new NestWatch(mob);
        pair = new WyvernPair(mob);
    }
    WyvernFetch fetch() { return fetch; }
    NestWatch watch() { return watch; }
    WyvernPair pair() { return pair; }
    /** It is up for no better reason than that it likes to be, and means to stay there for a while. */
    boolean soars() { return mob.flying() && order == Order.WANDER && aloft > 100 && target == null && returning == null && called == 0 && hunt.game() == null && hunt.place() == null && !fetch.on() && !laying.on() && !mob.ridden(); }
    WyvernTag tag() { return tag; }
    WyvernShield shield() { return shield; }
    WyvernHunt hunt() { return hunt; }
    WyvernTogether together() { return together; }
    /** The one thing its jaws are for just now, or null. */
    LivingEntity game() { return target == null ? hunt.game() : null; }
    /** What throws it down on something out of the air just now, or null. */
    WyvernStoop stoops() { return watch.on() ? watch.stoops() : game() != null && hunt.stoops() ? hunt : null; }
    static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.merlins_inferno.wyvern." + key, args), true);
    }

    Order order() { return order; }
    LivingEntity target() { return target; }
    void forgetTarget() { target = null; }

    private double toward(Vec3 at) { return mob.ground().bearing(at); }
    private LivingEntity owner() { return mob.owned() ? mob.getOwner() : null; }

    void tick() {
        if (cooldown > 0) cooldown--;
        if (careDelay > 0) careDelay--;
        if (greeted > 0) greeted--;
        escape.tick();
        falling = falling(falling != null);
        if (falling != null && !mob.flying() && mob.canTakeWing()) mob.takeWing(6, 12);
        if (called > 0 && (mob.ridden() || --called == 0)) answered();
        if (target != null && (!target.isAlive() || target.isRemoved() || target.level() != mob.level() || ++lost > 400
                || mob.distanceToSqr(target) > 70 * 70 || mob.owned() && target instanceof CreatureMount other && other.owned() && !mob.company.fights(other) || WyvernEntity.unseen(target) || !mob.canAttack(target) || !WyvernAge.fights(mob.ageDays()))) target = null;
        if (target != null && mob.hasLineOfSight(target)) lost = 0;
        if (mob.ridden()) target = null;
        else if (mob.owned() && mob.tickCount % 10 == 0) defend();
        watch.tick();
        mob.setTarget(target);
        fright.tick();
        owns();
        // on guard, the place it keeps to is its home while its owner is about there, and wherever it is while it goes with them
        if (mob.owned() && order == Order.GUARD && mob.tickCount % 10 == 0) {
            if (mob.guardsHome()) {
                post = mob.home().pos();
                if (mob.flying()) perch = Vec3.atBottomCenterOf(post);
            } else if (!mob.flying()) post = mob.blockPosition();
        }
        if (post == null) post = mob.blockPosition();
        // a wild one was never told to wander, and does
        roaming.tick(!mob.owned() || order == Order.WANDER);
        // where it is left when its owner is gone all at once
        if (mob.tickCount % 10 == 0 && roaming.with() && !mob.flying() && roaming.about() != null) post = mob.blockPosition();
    }

    /** What it is at by itself, the more pressing first. */
    private void owns() {
        retreat.tick();
        if (returning != null) {
            if (called > 0 || mob.ridden() || mob.goesAlong()) returning = null;
            else if (mob.flying()) bound(returning, Roaming.apart(mob.position(), returning) < 60 ? 0 : 200);
        }
        shield.tick(!retreat.on() && falling == null && called == 0 && !fright.scared() && !mob.ridden());
        together.tick(spare());
        boolean free = target == null && !together.on() && !mob.company.mourns() && !shield.on() && !retreat.on() && returning == null && falling == null && called == 0 && !fright.scared() && !mob.ridden();
        laying.tick(free && company() == null);
        free &= !laying.on();
        fetch.tick(free && hunt.game() == null && hunt.place() == null);
        hunt.tick((free || mob.company.mourns() && idles() && !together.on() && !laying.on()) && order == Order.WANDER && !roaming.homing() && !fetch.on());
        tag.tick(company(), free);
        pair.tick(free && company() == null && !fetch.on() && hunt.game() == null && hunt.place() == null && !roaming.homing());
    }
    /** Flies there, and comes down there once that many ticks have gone by. */
    void bound(Vec3 to, int ticks) {
        perch = to;
        aloft = ticks;
    }
    /** It has had enough of a fight. */
    void leavesFight() {
        target = null;
        goal = perch = null;
        returning = null;
        idle = stuck = 0;
        mob.setTarget(null);
    }
    /** It is well again: back to where it was, unless it goes with its owner. */
    void comesBack(Vec3 to) {
        stuck = idle = 0;
        returning = mob.goesAlong() ? null : to;
    }
    /** Whether a place is on its own ground. */
    boolean ranges(Vec3 spot) {
        Vec3 about = roaming.about();
        return about != null ? roaming.open(about, spot) : post != null && Roaming.apart(Vec3.atBottomCenterOf(post), spot) <= WANDERS;
    }
    private static final double WANDERS = 48;

    /** Whether it goes about with its owner, wherever they are. */
    boolean with() { return roaming.with(); }
    boolean homing() { return roaming.homing(); }
    /** Off to its home, on its wings if that is any way. */
    void homeward() {
        settles();
        roaming.sendHome();
        perch = roaming.about();
        aloft = 200;
    }
    /** It has just been put in the air near its owner. */
    void joined() {
        settles();
        target = null;
        goal = null;
        Vec3 about = roaming.about();
        perch = about == null ? mob.position() : about;
        aloft = 300 + mob.getRandom().nextInt(300);
    }

    /** On guard it is what stands in the way: whatever prowls about its place and is after nobody goes for it. Not what would blow the place up. */
    private void draws() {
        if (!mob.guardsHome() || !WyvernAge.fights(mob.ageDays()) || mob.down()) return;
        for (Mob prowler : mob.level().getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(post).inflate(20, 8, 20),
                one -> one instanceof Enemy && !(one instanceof net.minecraft.world.entity.monster.Creeper) && one.getTarget() == null && !one.isNoAi() && hostile(one)))
            if (!WyvernEntity.unseen(mob) && prowler.canAttack(mob) && prowler.hasLineOfSight(mob)) prowler.setTarget(mob);
    }
    /** It stands by its owner once it trusts them, joins their fights, on guard at once and else once loyal, and on guard keeps its place. */
    private void defend() {
        LivingEntity owner = owner();
        draws();
        if (order == Order.STAY || target != null || retreat.on() || !WyvernAge.fights(mob.ageDays())) return;
        if (owner != null && bond.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()) {
            LivingEntity threat = owner.getLastHurtByMob();
            if (threat != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 && hostile(threat)) attack(threat);
            // on guard it does not wait for a blow: whatever is after any of the party, or its owner, it goes for
            if (target == null && order == Order.GUARD) {
                Mob after = dev.zsskayr.merlins_inferno.entity.creature.Party.threat(mob, owner, this::hostile);
                if (after != null) attack(after);
            }
            LivingEntity quarry = owner.getLastHurtMob();
            if (target == null && (order == Order.GUARD || order == Order.FOLLOW && bond.friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal())
                    && quarry != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 100 && hostile(quarry)) attack(quarry);
        }
        if (target == null) {
            Mob foe = mob.company.grudge(this::hostile);
            if (foe != null) attack(foe);
        }
        if (order == Order.GUARD && target == null) {
            Mob foe = dev.zsskayr.merlins_inferno.entity.creature.Party.prowler(mob, this::hostile);
            if (foe != null) attack(foe);
        }
    }
    private boolean hostile(LivingEntity victim) {
        return victim.isAlive() && !(victim instanceof Player) && !(victim instanceof OwnableEntity owned && owned.getOwnerUUID() != null) && mob.fairGame(victim);
    }
    /** It goes for another of its owner's, with its teeth alone. */
    void setsOn(CreatureMount other) {
        settles();
        attack(other);
        mighty = false;
    }
    /** It has nothing better to do than to stand or walk about. */
    boolean idles() { return target == null && !shield.on() && !retreat.on() && returning == null && falling == null && called == 0 && !fright.scared() && !mob.ridden(); }
    /** The same, and nothing of its own under way either, nor anywhere to be. */
    boolean spare() { return idles() && company() == null && !fetch.on() && !tag.on() && hunt.game() == null && hunt.place() == null && !roaming.homing() && !fled && !laying.on(); }
    /** Whether it goes along with its owner. */
    boolean along() { return mob.goesAlong(); }
    /** It is back from something it did with another: told to stay somewhere, it goes back there. */
    void leftOff() {
        goal = null;
        idle = stuck = 0;
        fled |= order == Order.STAY && post != null && Roaming.apart(mob.position(), Vec3.atBottomCenterOf(post)) > 3;
    }
    private void attack(LivingEntity victim) {
        if (WyvernEntity.unseen(victim) || retreat.on()) return;
        if (victim != target) {
            fought = 0;
            side = mob.getRandom().nextBoolean() ? 1 : -1;
            mighty = mob.rideable() && WyvernTactics.mighty(victim, mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        }
        target = victim;
        lost = 0;
    }
    /** It goes for whoever threatens its nest. */
    void defends(LivingEntity foe) {
        if (!mob.ridden() && !mob.down() && WyvernAge.fights(mob.ageDays()) && mob.canAttack(foe)) attack(foe);
    }
    /** Down out of the air beside somebody, not on them. */
    void comesDownBy(LivingEntity one) {
        Vec3 off = mob.position().subtract(one.position()).multiply(1, 0, 1);
        bound(one.position().add(off.lengthSqr() < 1 ? Vec3.ZERO : off.normalize().scale(6)), 0);
    }
    void wounded(LivingEntity by) {
        watch.hurt(by);
        if (!WyvernAge.fights(mob.ageDays())) {
            guarded(by);
            if (mob.ridden()) return;
            fright.struck(by);
            fled = true;
            goal = null;
            stuck = 0;
            if (mob.flying() && !fright.sees(owner())) {
                aloft = Math.max(aloft, 300);
                perch = fright.far(70);
            }
            return;
        }
        if (mob.ridden() || !mob.fairGame(by) || mob.owned() && (by instanceof Player || order == Order.STAY
                && bond.friendship().ordinal() < CreatureBond.Friendship.FRIENDS.ordinal())) return;
        if (by instanceof Player player && !mob.canAttack(player)) return;
        if (retreat.on()) retreat.struck(by);
        else attack(by);
    }
    /** A young one of theirs was hurt: the grown ones of the same owner that are about go for whoever did it, whatever they were told. */
    void guarded(LivingEntity by) {
        if (!mob.owned() || WyvernAge.fights(mob.ageDays())) return;
        for (WyvernEntity other : mob.level().getEntitiesOfClass(WyvernEntity.class, mob.getBoundingBox().inflate(GUARDS), one -> one != mob && one.owned() && mob.getOwnerUUID().equals(one.getOwnerUUID())))
            other.guards(by);
    }
    void guards(LivingEntity by) {
        if (target == null && !mob.ridden() && !mob.down() && WyvernAge.fights(mob.ageDays()) && hostile(by)) attack(by);
    }
    /** Its life has given out: whatever it was at is over. */
    void fell() {
        target = null;
        called = 0;
        falling = null;
        goal = perch = null;
        aloft = idle = stuck = 0;
        roaming.stop();
        fright.over();
        escape.stop();
        escort.end();
        settles();
        post = mob.blockPosition();
    }

    /** Whatever it was at by itself is over. */
    private void settles() {
        retreat.stop();
        hunt.stop();
        fetch.stop();
        tag.stop();
        shield.stop();
        together.stop();
        laying.stop();
        pair.stop();
        returning = null;
    }

    // ---- on its feet

    Step step() {
        double yaw = mob.ground().yaw;
        if (company() != null && mob.canTakeWing()) {
            aloft = 0;
            perch = null;
            return new Step(yaw, 0, false, true, false, false, false);
        }
        // first them, and then whoever it is that attacks them
        if (shield.on()) return shield.step();
        if (watch.on() && !fright.scared()) {
            Step nests = watch.step();
            if (nests != null) return nests;
        }
        if (target != null) return fight();
        if (watch.waits()) return Step.stand(yaw);
        LivingEntity owner = owner();
        if (fright.scared()) {
            boolean seen = fright.sees(owner);
            if (seen || !mob.canTakeWing()) return fright.step(seen ? owner : null);
            aloft = 300;
            perch = fright.far(70);
            return new Step(yaw, 0, false, true, false, false, false);
        }
        if (retreat.on()) return retreat.step();
        Step with = together.step();
        if (with != null) return with;
        if (laying.on()) return laying.step();
        Step plays = fetch.step();
        if (plays != null) return plays;
        if (returning != null) {
            double off = Roaming.apart(mob.position(), returning);
            if (off > 24 && mob.canTakeWing()) {
                bound(returning, 200);
                return new Step(yaw, 0, false, true, false, false, false);
            }
            if (off > 3 && ++stuck < 600) return mob.goes(returning, off > 16 ? RUN : WALK);
            post = BlockPos.containing(returning);
            returning = null;
            stuck = idle = 0;
        }
        if (owner != null && (mob.goesAlong() || called > 0) && owner.level() == mob.level()) {
            double away = mob.distanceTo(owner);
            if (called > 0 && away < (owner.getVehicle() instanceof CreatureMount ? 14 : 6.5)) {
                greeted = 0;
                answered();
            }
            boolean gone = away > 34 || owner.getY() - mob.getY() > 12 || away > 14 && stuck > 40 || kept(owner, away);
            if (gone && mob.canTakeWing()) {
                aloft = 0;
                perch = null;
                return new Step(yaw, 0, false, true, false, false, false);
            }
            if (called > 0 && kept == GIVES_UP && owner instanceof Player player && WyvernCalls.closer(mob, player)) nearest = mob.distanceTo(owner);
            var way = herded(owner, away);
            if (way.speed() > 0) {
                idle = 0;
                stuck = mob.horizontalCollision ? stuck + 1 : Math.max(0, stuck - 1);
                return Step.go(way.yaw(), way.speed() / mob.goes());
            }
            if (idle == 0 && greeted == 0 && mob.ground().free() && !mob.company.mourns()) {
                greeted = 2400;
                mob.ground().act("greet");
            }
            idle++;
            return idle > 900 ? Step.rest(yaw, false) : Step.stand(yaw);
        }
        if (mob.owned() && order == Order.STAY) {
            if (fled) {
                Vec3 back = Vec3.atBottomCenterOf(post);
                if (Roaming.apart(mob.position(), back) > 2.5 && ++stuck < 400) return mob.goes(back, WALK);
                fled = false;
                stuck = idle = 0;
            }
            idle++;
            return idle > 500 ? Step.rest(yaw, idle > 1500 && mob.level().isNight()) : Step.stand(yaw);
        }
        Step hunts = hunt.step();
        if (hunts != null) {
            idle = stuck = 0;
            goal = null;
            return hunts;
        }
        if (pair.on() && mob.canTakeWing()) {
            goal = null;
            return new Step(yaw, 0, false, true, false, false, false);
        }
        // on guard at home, far from it: back on its wings
        if (mob.guardsHome() && mob.canTakeWing() && Roaming.apart(mob.position(), Vec3.atBottomCenterOf(post)) > 32) {
            aloft = 200;
            perch = Vec3.atBottomCenterOf(post);
            goal = null;
            return new Step(yaw, 0, false, true, false, false, false);
        }
        // roaming about a place: guard keeps closer to it
        double range = order == Order.GUARD && mob.owned() ? 6 : 22;
        Vec3 about = roaming.about();
        double out = about == null ? 0 : roaming.beyond(about);
        if (out > 0) { // further off than it likes: back, on its wings if it is any way
            if (out > 12 && mob.canTakeWing()) {
                aloft = 200;
                perch = roaming.spot(about, 50);
                goal = null;
                return new Step(yaw, 0, false, true, false, false, false);
            }
            if (roaming.homing()) return mob.goes(about, out > 12 ? RUN : WALK);
            pause = 0;
        }
        if (goal == null) {
            idle++;
            if (--pause > 0) return idle > 240 ? Step.rest(yaw, mob.level().isNight() && target == null) : Step.stand(yaw);
            idle = 0;
            var random = mob.getRandom();
            Vec3 grave = order == Order.WANDER && random.nextInt(3) == 0 ? mob.company.grave() : null;
            if (grave != null && Roaming.apart(mob.position(), grave) > 6 && ranges(grave)) { // to where one of them died
                if (Roaming.apart(mob.position(), grave) > 24 && mob.canTakeWing()) {
                    aloft = 200;
                    perch = grave;
                    return new Step(yaw, 0, false, true, false, false, false);
                }
                goal = grave;
                stuck = 0;
                romps = false;
                return mob.goes(goal, WALK);
            }
            if (range > 10 && !mob.company.mourns() && random.nextInt(4) == 0 && mob.canTakeWing()) {
                aloft = 500 + random.nextInt(1100);
                // every other time a wild one comes back to its nest
                perch = about == null ? Vec3.atBottomCenterOf(post) : !mob.owned() && random.nextBoolean() ? about : roaming.spot(about, 50);
                return new Step(yaw, 0, false, true, false, false, false);
            }
            var parent = mob.rideable() ? null : mob.company.parent(PARENTS);
            double r = parent != null ? parent.getBbWidth() * .5 + 1.5 + random.nextDouble() * 5 : 4 + random.nextDouble() * range;
            Vec3 from = parent != null ? parent.position() : about == null ? Vec3.atBottomCenterOf(post) : mob.position(); // the young keep about their parents
            // not into a wall or a trunk, if there is anywhere else
            for (int i = 0; i < 6; i++) {
                double a = random.nextDouble() * Vec.TAU;
                goal = from.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                if (mob.stands(goal.x, goal.z, mob.getY())) break;
            }
            if (about != null && Roaming.apart(goal, about) > mob.reach()) goal = from.add(about.subtract(from).multiply(1, 0, 1).normalize().scale(Math.min(r, roaming.away(about))));
            stuck = 0;
            romps = !mob.rideable() && !mob.company.mourns() && random.nextInt(5) < 3; // the young seldom walk where they can run
        }
        double dx = goal.x - mob.getX(), dz = goal.z - mob.getZ();
        if (dx * dx + dz * dz < 9 || ++stuck > 400 || mob.horizontalCollision && stuck > 60) {
            goal = null;
            pause = (160 + mob.getRandom().nextInt(400)) * (mob.company.mourns() ? 3 : 1);
            return Step.stand(yaw);
        }
        return mob.goes(goal, romps ? RUN : WALK);
    }

    /** Ticks it has come no nearer to its owner in, how near it was, and where they stood then. */
    private int kept;
    private double nearest;
    private Vec3 stood = Vec3.ZERO;
    /** Without any way to them by now, walking or flying, it is set down near them, as the others are. */
    private static final int GIVES_UP = 100;
    /** Its feet do not take it to its owner: they are up over a wall, or it is down in a hole. */
    private boolean kept(LivingEntity owner, double away) {
        double up = owner.getY() - mob.getY();
        boolean wants = called > 0 || away > 14 || up > 4 && mob.boxed();
        // on its way round something it is on its way to them
        if (!wants || mob.way().rounds(mob.tickCount) && mob.way().left(mob.getX(), mob.getZ()) < (mob.canTakeWing() ? 26 : 80) || away < nearest - 1 || Roaming.apart(stood, owner.position()) > 4) {
            nearest = away;
            stood = owner.position();
            kept = 0;
        } else kept++;
        return kept > (up > 4 && mob.boxed() ? 8 : called > 0 ? 50 : 60);
    }

    /** Its place on the ground among those that follow the same owner, and when it last kept to it. */
    private final WyvernHerd herd = new WyvernHerd();
    private int herding = -100;
    WyvernHerd herd() { return !mob.flying() && !mob.ridden() && mob.tickCount - herding <= 5 ? herd : null; }
    /** The room a grown one of them takes on its feet, to each side of it. */
    private static double room(CreatureMount one) { return one instanceof WyvernEntity ? ROOM * one.getScale() : one.getBbWidth() * .8; }
    private static WyvernHerd.Body body(CreatureMount one) {
        Vec3 going = one.getDeltaMovement();
        return new WyvernHerd.Body(one.getX(), one.getZ(), going.x * 20, going.z * 20, room(one));
    }
    private static final double ROOM = 2.9;
    private List<CreatureMount> near = List.of();

    /** After its owner on foot, each to its own place. Called, it comes right up to them; near them on their own feet it does not mind where it stands. */
    private WyvernHerd.Way herded(LivingEntity owner, double away) {
        boolean anew = herd() == null;
        if (anew) herd.end();
        herding = mob.tickCount;
        herd.trails(WyvernPost.trails(mob.kind(), mob.individuality()));
        if (anew || mob.tickCount % 10 == 0) near = mob.level().getEntitiesOfClass(CreatureMount.class, mob.getBoundingBox().inflate(40, 12, 40), other -> other != mob);
        var ridden = owner.getVehicle() instanceof CreatureMount mount ? mount : null;
        var about = near.stream().filter(other -> other.isAlive() && other != ridden && !(other instanceof WyvernEntity wyvern && wyvern.flying())).map(WyvernBehaviour::body).toList();
        var places = near.stream().filter(other -> other.isAlive() && other instanceof WyvernEntity wyvern && wyvern.getOwner() == owner).map(other -> ((WyvernEntity) other).herd()).filter(java.util.Objects::nonNull).toList();
        double yaw = mob.ground().yaw, goes = mob.goes(), most = RUN * goes * WyvernHerd.CATCHES_UP * mob.swiftness();
        var lead = ridden != null ? body(ridden) : new WyvernHerd.Body(owner.getX(), owner.getZ(), 0, 0, 1.5);
        if (called > 0 && ridden == null) return round(owner.position(), herd.come(mob.getX(), mob.getZ(), yaw, mob.ground().pace(), room(mob), lead, about, (away > 14 ? RUN : WALK) * goes), about);
        var way = herd.go(mob.getX(), mob.getZ(), yaw, mob.ground().pace(), room(mob), lead, Vec.fromGameYaw((ridden != null ? ridden : owner).getYRot()), places, about, most, ridden == null ? 9 : 0,
                (x, z) -> Math.abs(mob.floorUnder(x, z) - owner.getY()) < 5 && mob.level().getFluidState(BlockPos.containing(x, mob.floorUnder(x, z) - .05, z)).isEmpty());
        if (way.speed() <= 0) return way;
        // where there is no room beside them it comes to them
        boolean place = mob.stands(herd.placeX(), herd.placeZ(), owner.getY());
        return round(place ? new Vec3(herd.placeX(), owner.getY(), herd.placeZ()) : owner.position(), way, about);
    }
    /** The same way for as long as nothing stands in it, and else round that, still clear of the others. */
    private WyvernHerd.Way round(Vec3 to, WyvernHerd.Way way, List<WyvernHerd.Body> about) {
        double goes = mob.goes();
        var aim = mob.way().to(mob.getX(), mob.getY(), mob.getZ(), mob.ground().yaw, to.x, to.z, mob.tickCount);
        double speed = Math.min(way.speed(), aim.most() * goes);
        var bend = mob.way().next();
        if (bend == null) return speed > 0 ? way : new WyvernHerd.Way(way.yaw(), 0);
        herd.detours();
        return herd.come(mob.getX(), mob.getZ(), mob.ground().yaw, mob.ground().pace(), room(mob), new WyvernHerd.Body(bend.x(), bend.z(), 0, 0, 0), about, Math.max(speed, WALK * goes));
    }

    /** Whether what it fights is too much for its teeth; for how many ticks it has been at it with its breath, and which way round it goes. */
    private boolean mighty;
    private int fought, side = 1;
    /** It came down for want of breath, and stays down until it has some again. */
    private boolean spent;
    /** It is to be fought with the breath: strong, or up where no bite reaches. */
    private boolean breathed() {
        return !watch.spares(target) && (mighty || mob.rideable() && !mob.company.fights(target) && target.getY() - mob.floorUnder(target.getX(), target.getZ()) > 7);
    }
    private boolean winged() {
        double share = mob.flight().sim.stamina / mob.flight().sim.capacity;
        spent = share < (spent ? .6 : .22);
        return !spent && breathed() && !watch.leavesNest(); // between walls it stays on its feet
    }
    /** Single shots at first, and a held breath once they have not been enough. Whether one began. */
    private boolean blast() {
        var random = mob.getRandom();
        if (cooldown > 0 || mob.breathing() || !mob.hasLineOfSight(target)) return false;
        boolean pours = fought >= WyvernTactics.PATIENCE;
        if (!(pours ? mob.breatheFor(55 + random.nextInt(30)) : mob.breathe(false))) return false;
        cooldown = pours ? 110 : 44 + random.nextInt(16);
        return true;
    }
    /** Round its prey on the wing. */
    private FlightInput circle() {
        var sim = mob.flight().sim;
        aloft = 40;
        perch = null;
        Vec3 at = target.getBoundingBox().getCenter();
        if (mob.wallAhead(.8) && mob.tickCount % 20 == 0) side = -side;
        double away = Math.hypot(at.x - sim.p[0], at.z - sim.p[2]);
        if (away < WyvernTactics.RING * 1.9) {
            fought++;
            if (Math.abs(Vec.wrap(Math.atan2(sim.p[0] - at.x, sim.p[2] - at.z) - Vec.yawOf(sim.axes()[2]))) < 1.1) blast();
        }
        return mob.flight().own(WyvernTactics.round(sim, Vec.of(at.x, at.y, at.z), mob.floorUnder(sim.p[0], sim.p[2]) + mob.coreUp() + 5, side));
    }
    /** The same on its feet, where there is no room to fly or no breath for it: it keeps off, and bites what comes too near. */
    private Step ring(double away, double yaw, double off, double reach) {
        if (away < 30) fought++;
        if (away < 5 * reach && off < .9 && cooldown < 20 && mob.ground().act("bite")) {
            cooldown = Math.max(cooldown, 34);
            return Step.face(yaw);
        }
        if (cooldown == 0 && away < 24) {
            if (off < .5) blast();
            return Step.face(yaw);
        }
        if (away > 20) return mob.goes(target.position(), RUN);
        return Step.go(yaw + side * (away < 9 ? 2 : 1.4), away < 9 ? RUN : WALK * 1.5);
    }

    private Step fight() {
        WyvernOnFoot ground = mob.ground();
        double away = mob.distanceTo(target) - target.getBbWidth() / 2, reach = Math.clamp(WyvernAge.size(mob.ageDays()), .35, 1.8), yaw = toward(target.position()), off = Math.abs(Vec.wrap(yaw - ground.yaw));
        if (ground.charging()) return new Step(yaw, RUN, false, false, away > 2, false, false);
        boolean wings = winged();
        if (wings && ground.free() && mob.canTakeWing()) {
            aloft = 40;
            perch = null;
            return new Step(yaw, 0, false, true, false, false, false);
        }
        if (!ground.free() || !mob.hasLineOfSight(target) && away > 6) return mob.goes(target.position(), RUN);
        if (breathed()) return ring(away, yaw, off, reach);
        boolean bites = mob.owned() || watch.spares(target); // the wild ones are not so sparing with it
        var random = mob.getRandom();
        if (cooldown == 0) {
            if (away < 6 * reach && off < .9 && ground.act("bite")) {
                cooldown = 24 + random.nextInt(16);
                return Step.face(yaw);
            }
            if (!bites && away > 6 * reach && away < 16 && off < .4 && random.nextInt(12) == 0 && mob.breatheFor(35 + random.nextInt(25))) {
                cooldown = 80;
                return Step.face(yaw);
            }
            if (!mob.kind().charges()) {
                if (!bites && away > 9 && away < 36 && off < .5 && random.nextInt(10) == 0 && mob.breathe(false)) {
                    cooldown = 45;
                    return Step.face(yaw);
                }
            } else if (WyvernAge.fights(mob.ageDays()) && away > 10 && away < 30 && off < .2 && random.nextInt(8) == 0) {
                cooldown = 70;
                return new Step(yaw, RUN, false, false, true, false, false);
            }
        }
        if (away < 5 * reach) return Step.face(yaw);
        return mob.goes(target.position(), away > 9 ? RUN : WALK * 1.5);
    }

    // ---- on the wing, going somewhere

    private static final double NEAR = 30, RING = 1.1, ROUND = 50;
    /** Its owner, while it cannot keep up with them on its feet and is to follow them, from Friends on: on wings, on a halo,
     * on another wyvern, or on a mount of the ground that runs faster than it does. */
    private Player company() {
        if (!mob.goesAlong() || retreat.on() || bond.friendship().ordinal() < CreatureBond.Friendship.FRIENDS.ordinal() || mob.ridden() || !(owner() instanceof Player owner) || owner.level() != mob.level() || owner.isSpectator()
                || mob.distanceToSqr(owner) > LOST_SIGHT * LOST_SIGHT) return null;
        boolean up = owner.isFallFlying() || owner.getAbilities().flying || owner.getVehicle() instanceof WyvernEntity other && other.flying();
        // a hop over the ground is no flight
        if (up) return escort.active() || owner.level().noCollision(owner, owner.getBoundingBox().expandTowards(0, -5, 0)) ? owner : null;
        return races(owner) ? owner : null;
    }
    /** The mount of the ground they ride: a wyvern is followed as what flies. */
    private static CreatureMount ground(Player owner) {
        return owner.getVehicle() instanceof CreatureMount mount && !(mount instanceof WyvernEntity) ? mount : null;
    }
    /** What a mount of the ground covers, blocks a second. */
    private static Vec3 going(CreatureMount mount) {
        return new Vec3(mount.getX() - mount.xo, 0, mount.getZ() - mount.zo).scale(20);
    }
    /** Faster than its feet take it, m/s, it takes to the air; it stays up while they keep above the slower of the two. */
    private static final double OUTRUNS = 16, KEEPS_UP = 10;
    /** Ticks it stays up after they slowed, so it does not land at every bend. */
    private static final int LINGERS = 80;
    /** How far over the back of a mount of the ground it flies. */
    private static final double SKIMS = 5;
    private int raced = -1000;
    private boolean races(Player owner) {
        CreatureMount mount = ground(owner);
        if (mount == null) return false;
        double speed = going(mount).length();
        if (speed > OUTRUNS || speed > KEEPS_UP && mob.tickCount - raced <= LINGERS) raced = mob.tickCount;
        return mob.tickCount - raced <= LINGERS;
    }
    /** The tick it last flew at their side in: one that is ridden, or has come down, has no place there any more. */
    private int beside = -1;
    /** Its flight at its owner's side, or null when it is on its own. */
    FlightEscort escort() { return escort.active() && !tag.on() && !mob.ridden() && mob.tickCount - beside <= 5 ? escort : null; }
    private FlightInput abreast(Player owner) {
        var sim = mob.flight().sim;
        if (escort.active() && mob.tickCount - this.beside > 5) escort.end(); // it was away meanwhile
        this.beside = mob.tickCount;
        boolean mounted = owner.getVehicle() instanceof WyvernEntity;
        CreatureMount under = ground(owner);
        var with = mounted || under != null ? owner.getVehicle() : owner;
        Vec3 at = mounted ? ((WyvernEntity) with).core() : under != null ? under.position().add(0, SKIMS, 0) : owner.position().add(0, .4, 0),
                going = under != null ? going(under) : owner.getKnownMovement().scale(20);
        // what they see of it is as old as the way there and back, and is played a moment late
        double late = .1 + (owner instanceof net.minecraft.server.level.ServerPlayer player ? Vec.clamp(player.connection.latency() / 1000.0, 0, .4) : 0);
        if (!escort.active() || mob.tickCount % 10 == 0) mates = mob.level().getEntitiesOfClass(WyvernEntity.class, owner.getBoundingBox().inflate(FLOCK), other -> other != mob && other.getOwner() == owner);
        var flock = mates.stream().filter(other -> other.isAlive() && other.escort() != null).toList();
        var beside = flock.stream().map(WyvernEntity::escort).toList();
        // one to each side; the third under them, the fourth over them, whichever of them like it there, and the rest behind
        // over the ground there is no room under them
        int tier = under != null ? 0 : tier(owner, flock);
        WyvernPost place = post(mob);
        escort.post(place.out(), place.back());
        escort.mounted(mounted);
        escort.spur(mounted ? ((WyvernEntity) with).flight().sim.bolting() : under == null && boosts(owner));
        frolic(owner, flock);
        var input = escort.steer(sim, Vec.of(at.x, at.y, at.z), mounted ? ((WyvernEntity) with).flight().sim.v : Vec.of(going.x, going.y, going.z), Vec.fromGameYaw(with.getYRot()), beside, tier, mounted || flock.size() > 1 ? ABREAST : ASIDE, late,
                (x, z) -> mob.floorUnder(x, z) + mob.coreUp(), mob.wallAhead(1.1), .05);
        // left behind, the land it crosses has to be alive for it to come after them
        if (mob.tickCount % 10 == 0 && mob.distanceToSqr(owner) > 48 * 48) WyvernCalls.light(mob);
        return mob.flight().own(input);
    }
    /** Ticks until it goes ahead of them for the fun of it, or while it does. */
    private int frolics = -1;
    private boolean ahead;
    /** Nobody flies ahead of their owner, but for a curious one now and then, and only one of them. */
    private void frolic(Player owner, List<WyvernEntity> flock) {
        boolean may = mob.personality() == Personality.CURIOUS && escort.idles() && mob.flight().sim.stamina > mob.flight().sim.capacity * .5
                && flock.stream().noneMatch(other -> other.personality() == Personality.CURIOUS && other.getUUID().compareTo(mob.getUUID()) < 0);
        if (frolics < 0 || !may && ahead) {
            ahead = false;
            frolics = 600 + mob.getRandom().nextInt(1000);
        } else if (may && --frolics <= 0) {
            ahead = !ahead;
            frolics = ahead ? 80 + mob.getRandom().nextInt(80) : 900 + mob.getRandom().nextInt(1500);
        }
        escort.play(ahead ? 22 : 0);
    }
    /** Their wings or their halo throw them on just now. */
    private static boolean boosts(Player owner) {
        return owner.getData(ModAttachments.WINGS_BOOST_TICKS) > 0 || owner.getAbilities().flying && owner.level().getGameTime() < owner.getData(ModAttachments.HALO_BOOST_UNTIL);
    }
    private static WyvernPost post(WyvernEntity one) { return WyvernPost.of(one.kind(), one.individuality()); }
    /** -1 for the one to fly under their owner, 1 for the one over them, 0 for the others. */
    private int tier(Player owner, List<WyvernEntity> flock) {
        if (flock.size() < 2) return 0;
        var all = new java.util.ArrayList<>(flock);
        all.add(mob);
        var order = java.util.Comparator.<WyvernEntity>comparingDouble(one -> post(one).likes()).thenComparing(WyvernEntity::getUUID);
        WyvernEntity low = java.util.Collections.min(all, order);
        if (!post(low).likesUnder()) low = chosen(owner, all, low);
        if (low == mob) return -1;
        if (all.size() < 4) return 0;
        all.remove(low);
        return java.util.Collections.max(all, order) == mob ? 1 : 0;
    }
    /** The one of them all that was last of use to their owner: called, ridden or given an order. */
    private static WyvernEntity chosen(Player owner, List<WyvernEntity> all, WyvernEntity or) {
        if (owner.getServer() == null) return or;
        for (var entry : WyvernRoster.get(owner.getServer()).answering(owner.getUUID()))
            for (WyvernEntity one : all) if (one.getUUID().equals(entry.id)) return one;
        return or;
    }
    /** On its way straight up out of a hole. */
    private boolean climbs;
    FlightInput fly() {
        var flight = mob.flight();
        var sim = flight.sim;
        Player company = company();
        if (watch.on()) {
            var nests = watch.fly();
            if (nests != null) return flight.own(nests);
        }
        // begun, it goes on until it is well over the edge
        climbs = (company != null || aloft > 1 || owner() != null && (mob.goesAlong() || called > 0) && owner().level() == mob.level() && owner().getY() > mob.getY() + (climbs ? -4 : 2))
                && mob.boxed() && sim.stamina > 6 && mob.openAbove();
        if (climbs) {
            spot = null;
            bound = null;
            return flight.own(WyvernLanding.climb(sim, Vec.yawOf(sim.axes()[2])));
        }
        if (company == null) escort.end();
        else {
            aloft = 0;
            perch = null;
            var plays = tag.fly(company);
            if (plays != null) return flight.own(plays);
            var input = abreast(company);
            if (!escort.rests()) return input;
        }
        if (company == null && target != null && winged()) return circle();
        FlightInput hunts = target == null ? hunt.fly(sim) : null;
        if (hunts != null) {
            aloft = 40;
            perch = null;
            return flight.own(hunts);
        }
        if (pair.on() && target == null && sim.stamina > 6) {
            aloft = Math.max(aloft, 2);
            return flight.own(pair.fly(sim));
        }
        // down to what lies there for it, whoever and whatever else it keeps to
        Vec3 lies = target != null ? null : fetch.on() && !fetch.brings() ? fetch.place() : hunt.place();
        if (lies != null) bound(lies, 0);
        boolean own = lies != null || retreat.on() || returning != null || laying.on();
        double low = flight.height(), high = 30;
        boolean down = --aloft <= 0 || sim.stamina < 14;
        LivingEntity owner = owner();
        Vec3 about = own ? null : roaming.about();
        if (about != null && perch != null) {
            if (Roaming.apart(perch, about) > mob.reach()) { // they went on
                perch = roaming.spot(about, 50);
                aloft = Math.max(aloft, 200);
            }
            if (mob.tickCount % 10 == 0 && roaming.lights(about)) WyvernCalls.light(mob);
        }
        Vec3 to = perch;
        if (!own && owner != null && (mob.goesAlong() || called > 0 || fetch.brings()) && owner.level() == mob.level()) {
            to = owner.position();
            boolean flown = owner.getY() - mob.floorUnder(owner.getX(), owner.getZ()) > 8;
            down = !flown && mob.distanceToSqr(owner) < SEEN * SEEN || sim.stamina < 6;
            if (flown) high = Math.max(12, owner.getY() - mob.floorUnder(owner.getX(), owner.getZ()) + 6);
        } else if (!own && mob.owned() && order == Order.STAY && aloft < -1) to = null;
        if (target != null && perch == null) down = true;
        double yaw = Vec.yawOf(sim.axes()[2]);
        // told to stay, it comes down in rings over where it was left, and not wherever it was headed
        if (to == null && sim.stamina > 0 && low < SEEN) {
            var spot = spot(new Vec3(sim.p[0] + sim.v[0] * .8, sim.p[1] - low, sim.p[2] + sim.v[2] * .8), 0);
            if (spot != null) return comes(spot, yaw);
        }
        if (to == null || sim.stamina <= 0) return mob.flight().own(down(sim, yaw, low, to != null ? null : perch != null ? perch : Vec3.atBottomCenterOf(post)));
        double dx = to.x - sim.p[0], dz = to.z - sim.p[2], far = Math.hypot(dx, dz);
        double line = Math.atan2(-dx, -dz);
        if (down && far < SEEN && far >= 14 + low * .4) {
            // seen from afar it goes straight there, and not first over the place
            var spot = spot(new Vec3(to.x, to == perch ? mob.floorUnder(to.x, to.z) : to.y, to.z), to == perch ? 0 : 6);
            if (spot != null && mob.sees(spot)) return comes(spot, yaw);
        } else if (down) {
            // level ground about there, and not whatever happens to be under it: beside whoever it comes to, not on them
            var spot = spot(new Vec3(to.x, to == perch ? mob.floorUnder(to.x, to.z) : to.y, to.z), to == perch ? 0 : 6);
            if (spot != null) return comes(spot, yaw);
            // over the place: down there if there is something to stand on, on to the next field if not
            if (mob.dryUnder()) return settle(far > 5 ? line : yaw, low);
            perch = to = to.add(sim.v[0] * 2, 0, sim.v[2] * 2);
        }
        // wide circles until it is time to go down
        double heading = down || far > 70 ? line : line + 1.45 * (far < 45 ? 1 : .6);
        if (down) high = Math.max(9, Math.min(high, far * .45));
        double pitch = Vec.clamp((high - low) / 32, -.4, .45);
        double ahead = sim.p[1] + sim.v[1] * 1.6 - Math.max(mob.floorUnder(sim.p[0] + sim.v[0] * 1.6, sim.p[2] + sim.v[2] * 1.6),
                mob.floorUnder(sim.p[0] + sim.v[0] * .8, sim.p[2] + sim.v[2] * .8));
        if (ahead < (down ? 6 : 14)) pitch = Math.max(pitch, .35 + (14 - ahead) * .03);
        if (mob.wallAhead(1.3)) {
            pitch = .9;
            heading += .8;
        }
        // about a place it goes at a pace that place has room for
        boolean near = far < 160;
        if (near) sim.most = NEAR;
        boolean brake = near && sim.speed > NEAR + 6 && pitch < .3;
        // round somebody who hangs still it glides, and gets its breath back
        if (escort.rests() && pitch < .15 && !brake) return flight.own(heading, Vec.clamp(pitch, -.2, 1.1), false, false, false, 0);
        return flight.own(heading, Vec.clamp(pitch, -.5, 1.1), !brake, brake, pitch > .3 || far > 120, 0);
    }
    /** Where it is about to come down, what for, and until when it holds to that. */
    private WyvernLanding.Spot spot;
    private Vec3 bound;
    private int spotted = -100;
    private WyvernLanding.Spot spot(Vec3 about, double least) {
        // once it has a spot it keeps to it, and does not begin anew with every step of theirs
        boolean stale = bound == null || (spot == null ? mob.tickCount - spotted > 10 || Roaming.apart(bound, about) > 6
                : mob.tickCount - spotted > 160 || Math.hypot(spot.x() - about.x, spot.z() - about.z) > 22);
        if (stale) {
            var taken = mob.level().getEntitiesOfClass(WyvernEntity.class, new net.minecraft.world.phys.AABB(about, about).inflate(26), other -> other != mob && other.isAlive() && !other.ridden())
                    .stream().map(other -> other.flying() ? other.behaviour().spot : new WyvernLanding.Spot(other.getX(), other.getY(), other.getZ())).filter(java.util.Objects::nonNull).toList();
            spotted = mob.tickCount;
            bound = about;
            spot = WyvernLanding.find(new WyvernLanding.Ground() {
                @Override public double top(double x, double z) { return mob.floorUnder(x, z); }
                @Override public boolean bears(double x, double z) {
                    return taken.stream().noneMatch(other -> Math.hypot(other.x() - x, other.z() - z) < 2 * ROOM * mob.getScale()) && mob.dryUnder(x, z);
                }
            }, mob.flight().sim.p, Vec.of(about.x, about.y, about.z), about.y, least, Math.clamp(mob.getScale(), .5, 1.6));
        }
        return spot;
    }
    /** So far off it looks for its spot and makes straight for it, blocks; and how fast at most, blocks a second. */
    private static final double SEEN = 90, COMES = 45;
    private FlightInput comes(WyvernLanding.Spot spot, double yaw) {
        mob.flight().sim.most = COMES;
        return mob.flight().own(WyvernLanding.over(mob.flight().sim, spot, mob.coreUp(), yaw));
    }
    private FlightInput settle(double yaw, double low) {
        return mob.flight().own(down(mob.flight().sim, yaw, low, null));
    }
    /** The way down from {@code low} blocks up: gliding, in rings over a place if it is to keep to one, and on its wings for the last of it. */
    static FlightInput down(dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim sim, double yaw, double low, Vec3 over) {
        boolean glide = low > 26 && sim.hover < .5;
        if (glide && over != null) {
            double dx = over.x - sim.p[0], dz = over.z - sim.p[2];
            yaw = dx * dx + dz * dz > ROUND * ROUND ? Math.atan2(-dx, -dz) : yaw + RING;
        }
        return new FlightInput(yaw, glide ? -.32 : 0, false, !glide, false, false, 0, glide ? 0 : -Vec.clamp(.35 + low / 22, .45, 2.6));
    }
    /** Its owner called: it comes to them, whatever its order. */
    void summon() {
        settles();
        called = 1200;
        target = null;
        goal = perch = null;
        idle = stuck = aloft = 0;
    }
    /** Still on its way to its owner because they called. */
    boolean coming() { return called > 0; }
    Player falling() { return falling; }
    WyvernEscape escape() { return escape; }
    private Player falling(boolean already) {
        if (escape.after() != null) return escape.after();
        if (called <= 0 || !mob.catches() || mob.ridden() || !(owner() instanceof Player owner) || owner.level() != mob.level() || !mob.mayRide(owner)) return null;
        return (already ? aloft(owner) : airborne(owner)) && mob.hasLineOfSight(owner) ? owner : null;
    }
    private static boolean aloft(Player player) { return !player.onGround() && !player.isPassenger() && !player.isInWater() && !player.isInLava() && !player.onClimbable(); }
    /** Falling or flying with nothing near under them, and not only in the middle of a jump. */
    static boolean airborne(Player player) { return aloft(player) && player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -5, 0)); }
    private void answered() {
        called = 0;
        goal = null;
        pause = 200;
        post = mob.blockPosition();
    }
    /** Its rider got off: this is the place it keeps to from now on, and not the one it was last given an order at. */
    void leftHere() {
        post = BlockPos.containing(mob.getX(), mob.flying() ? mob.floorUnder(mob.getX(), mob.getZ()) : mob.getY(), mob.getZ());
        goal = null;
    }
    /** Its rider let go in the air, or it was sent up: whatever it was at before is over. */
    void leftAloft() {
        aloft = 0;
        perch = order == Order.FOLLOW ? null : new Vec3(mob.getX(), mob.getY(), mob.getZ());
    }
    void landed() {
        watch.landed();
        spot = null;
        bound = null;
        kept = 0;
        if (called > 0 && owner() != null && mob.distanceTo(owner()) < 18 && !mob.boxed()) { // as near as there was ground for it
            greeted = 0;
            answered();
        }
        goal = null;
        perch = null;
        idle = stuck = 0;
        pause = 200;
        if (retreat.on()) retreat.landed();
        else if (returning != null || laying.on()) return;
        else if (!mob.owned() || roaming.with() || order != Order.GUARD && order != Order.WANDER) post = mob.blockPosition();
    }

    // ---- orders, care and the bond

    static Order order(int choice) { return choice < 0 || choice >= ORDERS.length ? null : ORDERS[choice]; }
    void command(Order next, Player by) {
        if (!next.available(bond.friendship())) {
            CallKind.tellOrder(by, null, mob);
            return;
        }
        obey(next);
        mob.used();
        CallKind.tellOrder(by, next, mob);
    }
    void obey(Order next) {
        settles();
        order = next;
        fled = false;
        called = 0;
        roaming.stop();
        post = mob.blockPosition();
        goal = null;
        idle = pause = 0;
        target = null;
    }
    boolean cared() {
        if (careDelay > 0) return false;
        careDelay = 200;
        together.cared();
        mob.felt(Scale.COMPANIONSHIP, .5);
        share(CreatureBond.Experience.CARE);
        return true;
    }
    void share(CreatureBond.Experience experience) { mob.lives(experience, 1); }
    void tellBond(Player owner) {
        tell(owner, "bond", Component.translatable("message.merlins_inferno.hyde." + bond.friendship().name().toLowerCase(java.util.Locale.ROOT)));
    }
    /** A journey made together: longer than the Hyde's, for an animal that covers as much in a quarter of the time. */
    void travelled(double blocks) {
        if ((ridden += blocks) < 1500) return;
        ridden = 0;
        mob.felt(Scale.CURIOSITY, .25);
        mob.felt(Scale.COMPANIONSHIP, .15);
        share(CreatureBond.Experience.EXPLORE);
    }

    void save(CompoundTag tag) {
        tag.putByte("WyvernOrder", (byte) order.ordinal());
        roaming.save(tag);
        retreat.save(tag);
        fetch.save(tag);
        tag().save(tag);
        shield.save(tag);
        watch.save(tag);
        if (post != null) tag.put("WyvernPost", NbtUtils.writeBlockPos(post));
    }
    void load(CompoundTag tag) {
        Order saved = order(tag.getByte("WyvernOrder"));
        order = saved == null ? Order.STAY : saved;
        roaming.load(tag);
        retreat.load(tag);
        fetch.load(tag);
        tag().load(tag);
        shield.load(tag);
        watch.load(tag);
        post = NbtUtils.readBlockPos(tag, "WyvernPost").orElse(null);
    }
}
