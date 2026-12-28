package dev.zsskayr.merlins_inferno.entity.hyde;

import net.minecraft.world.entity.decoration.ArmorStand;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import dev.zsskayr.merlins_inferno.entity.TemplarEntity;
import net.minecraft.world.entity.animal.Animal;
import java.util.function.Predicate;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.world.entity.Mob;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side encounter, companion orders and strike resolution. Motion remains in travel. */
public final class HydeBehaviour {
    public enum Order {
        STAY, FOLLOW, GUARD, WANDER;

        public boolean available(CreatureBond.Friendship bond) {
            return this != GUARD || bond.ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal();
        }
    }
    private BlockPos wanderCenter;
    private int wanderDelay, idleTicks, poseTicks;
    private boolean ownerNear, orderChanged;
    private HydeMovementState posture = HydeMovementState.IDLE;
    private final HydeEntity mob;
    private final CreatureBond bond;
    private final HydeAttack attack;
    private final HydeEffort effort;
    private final HydeResolve resolve = new HydeResolve();
    private Order order = Order.STAY;
    public Order order() { return order; }
    private UUID opponent;
    private BlockPos home, landmark;
    private int warning, retreat, careDelay;
    private LivingEntity prey;
    /** The prey was picked up from a wounded Hyde of the same owner. */
    private boolean helping;
    private static final double PACK_RANGE = 24;
    /** How far one on guard goes for a foe of the party. */
    private static final double WARD_RANGE = 32;
    /** How far from the middle of its home one on guard there stands about before it walks back. */
    private static final double HOME_ROOM = 10;
    private LivingEntity following;
    /** It took an order from the saddle, so it keeps to the Hyde that order was given from. */
    private boolean inPack;
    private UUID leader;
    /** In blocks per tick. */
    private double followPace;
    /** Blocks a tick it adds for every block further than a run's reach. */
    private static final double PACE_PER_BLOCK = .05;
    /** It burns low along with the one it follows, and did so in the tick before. */
    private boolean kindled, burned;
    /** Its way over the land to whoever or whatever it goes to. */
    private final HydeGround ground;
    private final HydeWay way;
    /** The tick in which it last went somewhere by it. */
    private int went = -100;
    /** Left to run of the charge being used to catch up, and the breather before another. */
    private int burst, burstRest;
    private static final int BURST_TICKS = 40, BURST_REST = 100;
    private static final double BURST_FROM = 32, BURST_UNTIL = 16;
    private Vec3 biteDirection;
    private String activity = "idle";
    /** Ticks left in which it is coming because it was called, whatever its order; how near it has got, and for how long no nearer. */
    private int called, stalled;
    private double nearest;
    /** What it keeps to when it is let wander, and somewhere further off about there that it is on its way to. */
    private final dev.zsskayr.merlins_inferno.entity.wyvern.Roaming roaming;
    private Vec3 trek;
    private int trekTicks;
    private final dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeWildLife wildlife;
    private final HydeVitals vitals;
    private final HydeForaging foraging;
    private final HydeDrinking drinking;
    private final HydeRush rush;
    private final HydeEscape escape;
    private final HydeCatch catching;
    private final HydeTogether together;
    /** A cub of somebody's that was hurt keeps behind them; told to stay, it goes back there after. */
    private final dev.zsskayr.merlins_inferno.entity.creature.Fright fright;
    private Vec3 post;
    private int returns;
    /** Who hurt a young one of its owner's, and the ticks it is still after them. */
    private LivingEntity culprit;
    private int avenges;
    private static final double AVENGE_RANGE = 48;
    private static final int AVENGE_TICKS = 400;
    /** The warning it is giving the player it minds, and where it stood as it began. */
    private final HydeThreat threat = new HydeThreat();
    private Vec3 stood = Vec3.ZERO;
    /** It went for something this tick: a fight or the chase before one. Healing waits while it does. */
    private boolean fighting;

    public HydeBehaviour(HydeEntity mob, CreatureBond bond, HydeAttack attack, HydeEffort effort, HydeVitals vitals) {
        this.mob = mob;
        this.bond = bond;
        this.attack = attack;
        this.effort = effort;
        this.vitals = vitals;
        this.foraging = new HydeForaging(mob, vitals, effort);
        this.drinking = new HydeDrinking(mob);
        this.ground = new HydeGround(mob);
        this.way = new HydeWay(ground, false);
        this.rush = new HydeRush(mob, attack, effort);
        this.escape = new HydeEscape(mob, effort);
        this.catching = new HydeCatch(mob);
        this.together = new HydeTogether(mob);
        this.fright = new dev.zsskayr.merlins_inferno.entity.creature.Fright(mob);
        this.roaming = new dev.zsskayr.merlins_inferno.entity.wyvern.Roaming(mob);
        this.wildlife = new dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeWildLife(mob, effort, new dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeWildLife.Host() {
            @Override public boolean young() { return HydeBehaviour.this.young(); }
        });
    }

    /** Hunting and eating when hungry. */
    public HydeForaging foraging() { return foraging; }
    /** Walks to a pool of lava now and then, and after meals, to drink. */
    public HydeDrinking drinking() { return drinking; }
    /** In a fight, or running at a target it means to fight, this tick. */
    public boolean fighting() { return fighting; }
    /** The charge it decides on itself. */
    public HydeRush rush() { return rush; }
    /** What it does with another of its owner's. */
    public HydeTogether together() { return together; }
    /** Quick Escape. */
    public HydeEscape escape() { return escape; }
    /** Taking up an owner on the run. */
    public HydeCatch catching() { return catching; }

    /** Quiet life of a wild Hyde: rest, range, family, growth. */
    public dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeWildLife wildlife() { return wildlife; }

    public static boolean spawnAllowed(EntityType<HydeEntity> type, ServerLevelAccessor access,
                                       MobSpawnType reason, BlockPos pos, RandomSource random) {
        return dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSpawnRules.spawnAllowed(type, access, reason, pos, random);
    }

    /** Age decides it (HydeAge): young until it is a young adult. */
    public boolean young() { return mob.young(); }
    /** How far its jaws and shoulders reach, against an adult's. */
    private double reach() { return HydeAge.reach(mob.ageTicks()); }
    public boolean submitted() { return resolve.submitted(); }
    /** This player is in its taming challenge. */
    public boolean challengedBy(Player player) { return resolve.matches(player.getUUID()); }
    public boolean warning() { return warning > 0 && !attack.biting(); }
    public String status() { return activity + "/" + personality().id() + " resolve=" + resolve.remaining()
            + String.format(java.util.Locale.ROOT, " age=%.2fd/%s", mob.ageDays(), mob.ageStage().id()); }
    /** Its own, kept on the entity with its traits. */
    public Personality personality() { return mob.personality(); }

    public static void tell(Player player, String key, Object... args) {
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Personality value) args[i] = Component.translatable(value.translationKey());
            else if (args[i] instanceof Enum<?> value) args[i] = Component.translatable(
                    "message.merlins_inferno.hyde." + value.name().toLowerCase(java.util.Locale.ROOT));
        }
        player.displayClientMessage(Component.translatable("message.merlins_inferno.hyde." + key, args), true);
    }

    public void interactWild(Player player) {
        if (!young()) { tell(player, "adult"); return; }
        // A baby stays with its mother; once she is gone (dead or out of reach) it can be taken in.
        if (!HydeAge.tameable(mob.ageTicks()) && wildlife.mother() != null) { tell(player, "too_young"); return; }
        if (!ProgressionHelper.hasReached(player, ProgressionHelper.SECOND_CIRCLE)) { tell(player, "circle"); return; }
        if (player.isSpectator() || player.isCreative() || mob.level().getDifficulty() == Difficulty.PEACEFUL
                || !mob.hasLineOfSight(player) || retreat > 0 || mob.getHealth() < mob.getMaxHealth() * .25) {
            tell(player, "unavailable");
            return;
        }
        if (resolve.canAccept(player.getUUID())) {
            if (mob.bind(player)) tell(player, "bond", bond.friendship());
        } else if (resolve.begin(player.getUUID(), true, personality())) {
            opponent = player.getUUID();
            warning = personality().warning;
            attack.cancel();
            // Challenging a cub under its mother's eyes brings her in.
            if (wildlife.mother() != null) wildlife.mother().wildAlarm(player);
            tell(player, "challenge", personality(), resolve.remaining());
        } else tell(player, resolve.matches(player.getUUID()) ? "dodge" : "busy", resolve.remaining());
    }

    /** Creative testing skips the challenge, but cannot take another player's encounter. */
    public boolean canBond(Player player) {
        if (resolve.active() && !resolve.matches(player.getUUID())) return false;
        return player.isCreative() || mob.isDevelopmentMount() || resolve.canAccept(player.getUUID());
    }

    public void prepareBond() {
        resetEncounter();
        retreat = 0;
    }

    public void wounded() {
        // Nobody eats or drinks with something biting it.
        foraging.interrupt();
        drinking.interrupt();
        if (!mob.owned() && young() && wildlife.mother() != null && mob.getLastHurtByMob() != null)
            wildlife.mother().wildAlarm(mob.getLastHurtByMob());
        wildlife.rouse();
        if (resolve.active()) {
            resetEncounter();
            retreat = personality().calmDown;
        }
    }

    /** A blow from somebody. A tamed cub does not stand its ground: it runs to its owner, and the grown ones go for whoever it was. */
    public void struck(LivingEntity by) {
        if (!mob.owned()) return;
        guarded(by);
        if (!HydeAge.hides(mob.ageTicks()) || mob.isVehicle() || by instanceof Player player && mob.isOwnedBy(player)) return;
        if (!fright.scared() && order == Order.STAY && post == null) post = mob.position();
        fright.struck(by);
    }
    /** A young one of theirs was hurt: the grown Hydes of the same owner that are about go for whoever did it, whatever they were told. */
    public void guarded(LivingEntity by) {
        if (!mob.owned() || !young()) return;
        for (HydeEntity other : mob.level().getEntitiesOfClass(HydeEntity.class, mob.getBoundingBox().inflate(AVENGE_RANGE),
                one -> one != mob && one.owned() && mob.getOwnerUUID().equals(one.getOwnerUUID()))) other.behaviour().avenge(by);
    }
    public void avenge(LivingEntity by) {
        if (young() || mob.down() || mob.isVehicle() || !menace(by, mob.level().getPlayerByUUID(bond.owner()))) return;
        if (avenges > 0 && culprit != by && menace(culprit, null)) return;
        culprit = by;
        avenges = AVENGE_TICKS;
    }
    /** It goes for another of its owner's, with its teeth alone, and lets it be again. */
    public void setsOn(LivingEntity other) {
        foraging.cancel();
        drinking.cancel();
        trek = null;
        prey = other;
    }
    public void letsBe() {
        prey = null;
        attack.cancel();
        mob.getNavigation().stop();
    }
    /** Its life has given out: whatever it was at is over. */
    public void fell() {
        recalled();
        fright.over();
        escape.stop();
        post = null;
        culprit = null;
        avenges = 0;
        fighting = false;
        activity = "fallen";
    }

    private static final double HUNT_RANGE = 16;
    private LivingEntity quarry;

    private void resetEncounter() {
        together.stop();
        resolve.cancel();
        opponent = null;
        prey = null;
        quarry = null;
        warning = 0;
        attack.cancel();
        rush.cancel();
        mob.getNavigation().stop();
    }
    private void threaten() {
        threat.begin();
        stood = mob.position();
    }

    public void command(Order requested) {
        if (!requested.available(bond.friendship())) return;
        together.stop();
        following = null;
        called = 0;
        trek = null;
        post = null;
        roaming.stop();
        mob.manners().quiet();
        order = requested;
        wanderCenter = order == Order.WANDER ? mob.blockPosition() : null;
        orderChanged = true;
        wanderDelay = 40;
        rush.cancel();
        // A new order ends the hunt at once: hunger never outranks the owner.
        foraging.cancel();
        drinking.cancel();
        mob.getNavigation().stop();
    }

    public boolean inPack() { return inPack; }
    /** Orders are now given from this one, so it keeps to nobody: two members must never follow each other. */
    public void takeLead() { leader = null; }

    public void leavePack() {
        inPack = false;
        leader = null;
    }

    /** An order the Hyde is not yet trusting enough for leaves it as it was. */
    public void packCommand(Order requested, HydeEntity head) {
        if (!requested.available(bond.friendship())) return;
        command(requested);
        inPack = true;
        leader = head.getUUID();
    }

    /** The leader this member keeps to, while it is alive and loaded here. */
    public HydeEntity packLeader() {
        return inPack && leader != null && mob.level() instanceof ServerLevel world
                && world.getEntity(leader) instanceof HydeEntity head && head != mob && head.isAlive() && !head.down()
                && head.owned() && bond.owner().equals(head.getOwnerUUID()) ? head : null;
    }

    private LivingEntity anchor(Player owner) {
        HydeEntity head = packLeader();
        return head != null ? head : owner;
    }

    /** A meal from the hand fills the stomach and heals a quarter of that, at most {@link #MEAL_HEAL_CAP} per piece;
     *  refused only when full and unhurt. Only one in ten seconds counts towards the bond. */
    public static final float MEAL_HEAL_CAP = 5;
    public static float mealHealing(int food) { return Math.min(MEAL_HEAL_CAP, food / 4F); }
    /** What it eats on its own (prey, meat on the ground) heals half of what the same piece does from the hand. */
    public static float forageHealing(int food) { return mealHealing(food) / 2; }

    public boolean care(int food) {
        return care(food, 0);
    }

    /** {@code mend}: the share of full health a Prime Cut pays out instead of the ordinary healing (see MealMend). */
    public boolean care(int food, float mend) {
        if (!eats(food, mend)) return false;
        if (careDelay == 0) {
            careDelay = 200;
            together.cared();
            share(CreatureBond.Experience.CARE);
            mob.felt(Scale.COMPANIONSHIP, .5);
        }
        return true;
    }
    /** The meal alone, whoever it is from. */
    public boolean eats(int food, float mend) {
        boolean hurt = mob.getHealth() < mob.getMaxHealth();
        if (food <= 0 || (vitals.full() && !hurt)) return false;
        if (!vitals.full()) vitals.feed(food);
        if (hurt && mend > 0) mob.mend(mend);
        else if (hurt) mob.heal(mealHealing(food));
        return true;
    }

    private void share(CreatureBond.Experience experience) { mob.lives(experience, 1); }

    public void landed(int glideTicks) {
        if (glideTicks >= 6 && !effort.tired() && mob.isAlive()) share(CreatureBond.Experience.TRAIN);
    }

    private boolean hostile(LivingEntity target, Player owner) {
        return (target instanceof Enemy || aggressor(target, owner)) && !(target instanceof OwnableEntity) && target.isAlive()
                && !target.isInvulnerable() && mob.canAttack(target) && !mob.isAlliedTo(target)
                && (owner == null || !owner.isAlliedTo(target) && owner.canAttack(target));
    }

    /**
     * Following and guarding Hydes always come to help: that is the order. Wandering ones decide for themselves, by
     * personality; staying ones hold their place.
     */
    private boolean backsThePack() {
        return followsOwner() || order == Order.GUARD || order == Order.WANDER && personality().volunteers(health());
    }

    private float health() { return mob.getHealth() / mob.getMaxHealth(); }

    /** How far it keeps after a foe while following, by personality, within a fifth of the standard either way. */
    private double pursuitRange() { return 12 * Math.clamp(mob.mixed(p -> p.pursuit), .85, 1.25); }

    /** What last hurt the nearest other Hyde of this owner. */
    private LivingEntity packAttacker(Player owner) {
        return mob.level().getEntitiesOfClass(HydeEntity.class, mob.getBoundingBox().inflate(PACK_RANGE),
                        kin -> kin != mob && kin.isAlive() && kin.owned() && bond.owner().equals(kin.getOwnerUUID())
                                && kin.getLastHurtByMob() != null && menace(kin.getLastHurtByMob(), owner)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr)).map(LivingEntity::getLastHurtByMob).orElse(null);
    }

    /** A mob that may be fought on a packmate's behalf, monster or not. Never a player or a pet. */
    private boolean menace(LivingEntity target, Player owner) {
        return target instanceof Mob && !(target instanceof OwnableEntity) && target.isAlive() && !target.isInvulnerable()
                && mob.canAttack(target) && !mob.isAlliedTo(target) && (owner == null || !owner.isAlliedTo(target) && owner.canAttack(target));
    }

    /** A mob that is after the Hyde or its owner is an enemy, whatever the game files it as (Templars are not monsters). */
    private boolean aggressor(LivingEntity target, Player owner) {
        if (!(target instanceof Mob other)) return false;
        return other.getTarget() == mob || mob.getLastHurtByMob() == other
                || owner != null && (other.getTarget() == owner || owner.getLastHurtByMob() == other);
    }

    /** The jaws and horns are wide: up to two more foes in front take the same blow. */
    private void sweep(LivingEntity aimed, Vec3 direction, double reach, Predicate<LivingEntity> foe) {
        mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach),
                        target -> target != aimed && foe.test(target) && inArc(target, direction, reach)).stream()
                .sorted(Comparator.comparingDouble(mob::distanceToSqr)).limit(2).forEach(target -> {
                    if (mob.doHurtTarget(target) && !target.isAlive() && mob.owned()) share(CreatureBond.Experience.DEFEND);
                });
    }

    private boolean inArc(LivingEntity target, Vec3 direction, double reach) {
        Vec3 delta = target.position().subtract(mob.position());
        return delta.lengthSqr() <= reach * reach && delta.horizontalDistance() * .55 <= direction.dot(delta)
                && mob.hasLineOfSight(target);
    }

    /** What the rider can bite or run over: any creature, peaceful or not. Only players and pets are spared. */
    private boolean fairGame(LivingEntity target, Player rider) {
        return target != mob && target != rider && !(target instanceof Player)
                && !(target instanceof ArmorStand) && !(target instanceof OwnableEntity owned && owned.getOwnerUUID() != null)
                && target.isAlive() && !target.isInvulnerable() && mob.canAttack(target)
                && !mob.isAlliedTo(target) && !rider.isAlliedTo(target);
    }

    /** At the deepest bond the charge hits half again as hard and sets what it runs over on fire. */
    private static final float BONDED_CHARGE = 1.5F;
    private static final int BONDED_BURN = 5;

    /** A charge of its own runs over its foe and whatever else is against it, and nobody that minds their own business. */
    public void ram(double speed) {
        Player owner = mob.owned() ? mob.level().getPlayerByUUID(bond.owner()) : null;
        ram(one -> one == rush.target() || runsOver(one, owner), speed);
    }
    private boolean runsOver(LivingEntity one, Player owner) {
        return hostile(one, owner) && !(one instanceof NeutralMob && one instanceof Mob calm && calm.getTarget() == null);
    }
    /** Whom it does not charge past, let alone into: its owner and any player, whatever is somebody's, its allies and its own kind. */
    private boolean spared(LivingEntity one, Player owner) {
        return one instanceof Player || one instanceof HydeEntity || one instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                || mob.isAlliedTo(one) || owner != null && owner.isAlliedTo(one);
    }

    public void ram(Player rider, double speed) { ram(target -> fairGame(target, rider), speed); }

    /** A charge does not stop for what it meets: everything ahead is hit and thrown aside. */
    private void ram(Predicate<LivingEntity> fair, double speed) {
        boolean bonded = bond.friendship() == CreatureBond.Friendship.BONDED;
        Vec3 direction = mob.getForward().multiply(1, 0, 1).normalize();
        double reach = 2.6 * reach();
        for (LivingEntity victim : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach),
                target -> fair.test(target) && inArc(target, direction, reach))) {
            // The victim's own hurt cooldown keeps one pass from counting more than once.
            // Strength is the traits' one multiplier, shared with the bite; the bond's bonus sits on top, once.
            float damage = (float)(HydeAttack.damage(speed) * effort.tuning().strength()) * (bonded ? BONDED_CHARGE : 1);
            // Alight before the blow: what dies of it has to be burning for its meat to drop cooked.
            if (bonded) victim.igniteForSeconds(BONDED_BURN);
            if (!victim.hurt(mob.damageSources().mobAttack(mob), damage)) continue;
            victim.knockback(1.2, -direction.x, -direction.z);
            victim.setDeltaMovement(victim.getDeltaMovement().add(0, .25, 0));
            victim.hurtMarked = true;
            mob.felt(Scale.AGGRESSION, .1);
            mob.felt(Scale.COURAGE, .1);
            if (!victim.isAlive() && mob.owned()) share(CreatureBond.Experience.DEFEND);
        }
    }

    /** No client target, damage, or player hit list. */
    public boolean mountedHit(Player rider) {
        Vec3 direction = mob.getForward().multiply(1, 0, 1).normalize();
        double reach = 2.65 * reach();
        var victim = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach),
                target -> fairGame(target, rider) && inArc(target, direction, reach)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        if (victim == null) return false;
        boolean hit = mob.doHurtTarget(victim);
        if (hit && !victim.isAlive()) share(CreatureBond.Experience.DEFEND);
        sweep(victim, direction, reach, target -> fairGame(target, rider));
        return true;
    }

    public void tick(boolean strike) {
        following = null;
        burned = kindled;
        kindled = false;
        fighting = false;
        if (careDelay > 0) careDelay--;
        if (retreat > 0) retreat--;
        if (called > 0 && (mob.isVehicle() || !mob.owned() || --called == 0)) answered();
        roaming.tick(order == Order.WANDER);
        rush.tick();
        fright.tick();
        escape.tick();
        catching.tick();
        if (mob.owned()) together.tick(spare());
        if (avenges > 0 && (--avenges == 0 || !culprit.isAlive() || culprit.level() != mob.level())) {
            avenges = 0;
            culprit = null;
        }
        if (mob.isVehicle()) {
            rush.clear();
            trek = null;
            wanderCenter = null;
            foraging.cancel();
            drinking.cancel();
            activity = "ridden";
            prey = null;
            warning = 0;
            if (strike && mob.rider() != null && mob.mayRide(mob.rider())) mountedHit(mob.rider());
            if (mob.tickCount % 20 == 0 && mob.groundSpeed() > .1 && !effort.tired()) {
                if (landmark == null) landmark = mob.blockPosition();
                // A curious one finds a new stretch of country worth sharing sooner.
                else if (!landmark.closerThan(mob.blockPosition(), mob.mixed(p -> p == Personality.CURIOUS ? 96 : 128))) {
                    landmark = mob.blockPosition();
                    mob.lives(CreatureBond.Experience.EXPLORE, .3); // a short way, for what the others call a journey
                    mob.felt(Scale.CURIOSITY, .03);
                    mob.felt(Scale.COMPANIONSHIP, .02);
                }
            }
            return;
        }
        if (mob.owned()) companion(strike);
        else {
            wildlife.tick();
            wild(strike);
        }
        rush.settle();
    }

    public boolean followsOwner() { return order == Order.FOLLOW || order == Order.GUARD && !mob.guardsHome(); }
    public LivingEntity followTarget() { return following; }
    public boolean sprintingAfterOwner() { return following != null && followPace > HydeLocomotion.RUN_SPEED; }

    /** Set down somewhere new: places it used to keep to mean nothing here. */
    public void resettle() {
        recalled();
        wanderCenter = null;
        home = null;
    }

    // ---- called

    /** Its owner called: it comes to them, whatever its order. */
    public void summon() {
        recalled();
        called(1200);
    }
    public boolean coming() { return called > 0; }
    public int called() { return called; }
    public void called(int ticks) {
        called = ticks;
        stalled = 0;
        nearest = Double.MAX_VALUE;
    }
    /** Something has the whole of it: it runs, or it is coming because it was called. */
    public boolean hurried() { return called > 0 || fright.scared() || escape.after() != null || escape.carries(); }
    /** A fight, a hunt, its dinner or a drink. */
    public boolean occupied() { return prey != null || rush.driving() || attack.active() || foraging.eating() || foraging.game() != null || drinking.active(); }
    /** Nobody wants anything of it, and it wants nothing itself. */
    boolean spare() {
        return !mob.isVehicle() && !occupied() && !hurried() && !homing() && avenges == 0 && trek == null && curiosity == null && (following == null || mob.getNavigation().isDone() && mob.groundSpeed() < .02F)
                && !effort.tired() && !mob.manners().acting() && !(order == Order.GUARD && mob.guardsHome());
    }
    /** Something has come up that does not wait. */
    boolean disturbed() { return prey != null || attack.active() || called > 0 || fright.scared() || escape.after() != null; }
    /** It is back from something it did with another, and stays lying if it lay there. One told to stay goes back to its place. */
    void leftOff(boolean lies) {
        wanderDelay = 200;
        idleTicks = 1;
        posture = lies ? HydeMovementState.LIE : HydeMovementState.IDLE;
        poseTicks = lies ? 600 : 100;
    }
    /** Where one told to stay has its place, before it leaves it for a while. */
    void leaves() { if (order == Order.STAY && post == null) post = mob.position(); }
    /** Whom it is fighting, for its owner or for itself. */
    public LivingEntity foe() { return prey; }
    /** It may leave its place, a little way and for a while. */
    boolean strays() { return order == Order.FOLLOW || order == Order.WANDER; }
    private void answered() {
        called = 0;
        joined();
        mob.getNavigation().stop();
    }
    /** It is somewhere else now, and keeps to that. */
    public void joined() {
        trek = null;
        wanderCenter = order == Order.WANDER ? mob.blockPosition() : null;
        wanderDelay = 200;
    }
    public boolean roamsWithOwner() { return roaming.with(); }
    public void homeward() { roaming.sendHome(); }
    public boolean homing() { return roaming.homing(); }
    /** On its way to the one who called it: whether it is still coming. */
    private boolean comes(Player owner) {
        boolean runs = owner != null && !mob.isLeashed() && !effort.tired() && catching.after(owner);
        if (owner == null || mob.isLeashed() || mob.isPassenger() || stalled > 300 || !runs && (mob.distanceTo(owner) < 5
                || !owner.onGround() && Math.hypot(owner.getX() - mob.getX(), owner.getZ() - mob.getZ()) < 6)) { // right under one who flies
            answered();
            return false;
        }
        prey = null;
        attack.cancel();
        double away = mob.distanceTo(owner);
        if (away < nearest - 1 || runs && away < 12) {
            nearest = away;
            stalled = 0;
        } else if (++stalled == 100 && dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.closer(mob, owner)) {
            stalled = 101;
            nearest = mob.distanceTo(owner);
        }
        if (runs) joins(owner);
        else follow(owner);
        return true;
    }
    /** Onto the course of its owner on the run, and up with them as they jump. */
    private void joins(Player owner) {
        double sprint = effort.tuning().sprintSpeed() * (mob.onRoad() ? HydeLocomotion.ROAD_SPRINT : 1), low = effort.tuning().sprintSpeed() * HydeLocomotion.boost(mob.onRoad(), true);
        if (catching.take(owner, sprint)) {
            answered();
            return;
        }
        following = owner;
        burst = 0;
        activity = "catch";
        kindled = catching.lights(mob.distanceTo(owner), HydeAge.charges(mob.ageTicks()), effort.reserve(), effort.capacity());
        var lead = catching.lead(owner, sprint, low);
        followPace = lead.pace();
        goes(new Vec3(lead.x(), owner.getY(), lead.z()), followPace);
    }

    public void recalled() {
        called = 0;
        trek = null;
        roaming.stop();
        resetEncounter();
        rush.clear();
        foraging.cancel();
        drinking.cancel();
        curiosity = null;
        following = null;
        landmark = null;
        followPace = 0;
        burst = 0;
    }

    private Player keeper() { return mob.level().getPlayerByUUID(bond.owner()); }
    private void companion(boolean strike) {
        Player owner = mob.level().getPlayerByUUID(bond.owner());
        if (owner != null && (!owner.isAlive() || owner.isSpectator())) owner = null;
        if (escape.after() != null) {
            prey = null;
            attack.cancel();
            foraging.cancel();
            drinking.cancel();
            activity = "escape";
            hurry(escape.after());
            return;
        }
        if (called > 0 && comes(owner)) return;
        if (fright.scared() && hide(owner)) return;
        if (mob.tickCount % 10 == 0 && !attack.active()) {
            LivingEntity was = prey;
            boolean helped = helping;
            helping = false;
            prey = mob.tickCount - mob.getLastHurtByMobTimestamp() < 100 ? mob.getLastHurtByMob() : null;
            if (followsOwner() && owner != null && mob.distanceToSqr(owner) < 144) {
                if (owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 && owner.getLastHurtByMob() != null)
                    prey = owner.getLastHurtByMob();
                else if (order == Order.GUARD && bond.friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal()
                        && owner.tickCount - owner.getLastHurtMobTimestamp() < 80) prey = owner.getLastHurtMob();
            }
            // Whoever hurt a young one of theirs has the grown ones after them, whatever those were told.
            if (prey == null && avenges > 0) {
                prey = culprit;
                helping = true;
            }
            // On guard it does not wait to be hit: whatever is after any of the party, or its owner, it goes for.
            if (prey == null && order == Order.GUARD) {
                prey = dev.zsskayr.merlins_inferno.entity.creature.Party.threat(mob, owner, one -> menace(one, mob.level().getPlayerByUUID(bond.owner())));
                helping = prey != null;
            }
            // Watching its home it goes out after what is hostile about it.
            if (prey == null && order == Order.GUARD) {
                prey = dev.zsskayr.merlins_inferno.entity.creature.Party.prowler(mob, one -> menace(one, null));
                helping = prey != null;
            }
            // What killed one of theirs is not forgiven by every one of them.
            if (prey == null && avenges == 0) {
                Mob foe = mob.company.grudge(one -> menace(one, keeper()));
                if (foe != null) {
                    avenge(foe);
                    prey = culprit;
                    helping = prey != null;
                }
            }
            // Its own threats and its owner's come first; then whatever is hurting another of the pack.
            if (prey == null && owner != null && backsThePack()) {
                prey = packAttacker(owner);
                helping = prey != null;
            }
            if (mob.company.rival() != null) prey = mob.company.rival();
            // Off for the run-up of its next charge nobody touches it: that is not the end of the fight.
            if (prey == null && rush.after(was) && (owner == null || mob.distanceToSqr(owner) < WARD_RANGE * WARD_RANGE)) {
                prey = was;
                helping = helped;
            }
        }
        if (prey != null && mob.company.fights(prey)) {
            followPace = 0;
            fight(prey, strike);
            return;
        }
        // by its house it fights with nobody about
        if (prey != null && (owner != null || helping) && (helping ? menace(prey, owner) : hostile(prey, owner))
                && mob.distanceToSqr(prey) < (prey == culprit ? AVENGE_RANGE * AVENGE_RANGE : rush.after(prey) ? WARD_RANGE * WARD_RANGE : helping ? order == Order.GUARD ? WARD_RANGE * WARD_RANGE : PACK_RANGE * PACK_RANGE
                        : order == Order.STAY ? 6 : pursuitRange() * pursuitRange())
                && !effort.tired() && !(bond.friendship() == CreatureBond.Friendship.BONDED && mob.getHealth() < 15)
                // A fight it picked while wandering is one it may also drop.
                && !(order == Order.WANDER && health() < mob.mixed(p -> p.retreatBelow))) {
            followPace = 0;
            Player master = owner;
            // One told to stay holds its place: it bites what comes to it.
            if ((order != Order.STAY || prey == culprit) && !attack.biting() && rush.fight(prey, one -> runsOver(one, master), one -> spared(one, master), false)) {
                activity = rush.activity();
                fighting = true;
                return;
            }
            fight(prey, strike);
            return;
        }
        prey = null;
        if (together.on()) {
            followPace = 0;
            activity = "together";
            if (!together.leads()) mob.getNavigation().stop();
            return;
        }
        // It is showing them the way somewhere, or running round them for fun.
        if (mob.manners().moves(owner)) {
            followPace = 0;
            activity = "manners";
            return;
        }
        boolean roaming = order == Order.WANDER && !mob.isLeashed() && !mob.isPassenger();
        Vec3 about = roaming ? this.roaming.about() : null;
        if (about != null && !attack.active() && this.roaming.returns(about)) {
            foraging.cancel();
            drinking.cancel();
            curiosity = null;
            trek = null;
            wanderCenter = mob.blockPosition();
            wanderDelay = 0;
            if (this.roaming.with() && owner != null) follow(owner);
            else {
                activity = "home";
                walk(about, .9);
            }
            return;
        }
        // Only while wandering, only when the owner allows it, and never ahead of a threat (above). A bite in
        // progress is part of the hunt, so it does not end it.
        if (roaming && vitals.allowHunting() && !effort.tired() && foraging.tick(strike, companionGround)) {
            activity = "forage_" + foraging.phase();
            return;
        }
        // Now and then, and soon after a meal, it walks to a pool of lava to drink; only while wandering.
        if (roaming && !effort.tired() && !attack.active() && drinking.tick(companionGround)) {
            activity = "drink_" + drinking.phase();
            return;
        }
        if (roaming && !effort.tired() && !attack.active()) {
            wander(about);
            return;
        }
        if (!roaming && foraging.active()) foraging.cancel();
        if (!roaming && drinking.active()) drinking.cancel();
        if (order == Order.GUARD && mob.guardsHome() && !mob.isLeashed() && !mob.isPassenger()) {
            followPace = 0;
            Vec3 middle = Vec3.atBottomCenterOf(mob.home().pos());
            if (mob.position().distanceToSqr(middle) > HOME_ROOM * HOME_ROOM) {
                activity = "home";
                walk(middle, .9);
            } else activity = "rest";
            return;
        }
        LivingEntity anchor = owner == null ? null : anchor(owner);
        // Two of them are wide: a packmate stops a little shorter of its leader than of its owner on foot.
        if (anchor != null && followsOwner() && !mob.isLeashed() && !mob.isPassenger()) kindle(anchor);
        if (anchor != null && followsOwner() && mob.distanceToSqr(anchor) > (anchor == owner ? 9 : 16)
                && !mob.isLeashed() && !mob.isPassenger()) {
            follow(anchor);
        } else {
            followPace = 0;
            if (post != null) {
                // Its fright is over: back to where it was told to stay.
                if (order == Order.STAY && mob.position().distanceToSqr(post) > 6 && ++returns < 400) {
                    activity = "home";
                    walk(post, .9);
                    return;
                }
                post = null;
                returns = 0;
            }
            activity = "rest";
            mob.getNavigation().stop();
        }
    }
    /** Behind its owner from what hurt it, or with nobody near just away. */
    private boolean hide(Player owner) {
        prey = null;
        attack.cancel();
        foraging.cancel();
        drinking.cancel();
        followPace = 0;
        activity = "hide";
        if (mob.isLeashed() || mob.isPassenger()) return true;
        boolean seen = fright.sees(owner);
        Vec3 to = seen ? fright.refuge(owner) : null;
        if (seen && mob.position().subtract(to).horizontalDistance() < 1.5) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(fright.from(), 30, 30);
        } else if (mob.tickCount % 10 == 0 || mob.getNavigation().isDone()) {
            // A wall right behind them: beside them will do.
            if (seen && !mob.getNavigation().moveTo(to.x, to.y, to.z, 1.3)) mob.getNavigation().moveTo(owner, 1.3);
            else if (!seen) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 12, 5, fright.from().position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
            }
        }
        return true;
    }
    /** To them as fast as it can. */
    private void hurry(LivingEntity to) {
        following = to;
        followPace = effort.tired() ? HydeLocomotion.WALK_SPEED : Math.max(HydeLocomotion.RUN_SPEED, closing(mob.distanceTo(to)));
        chase(to);
    }
    private void follow(LivingEntity anchor) {
        following = anchor;
        // Uneasy companions wait a little longer to break into a faster gait.
        double distance = mob.distanceTo(anchor) * (bond.friendship() == CreatureBond.Friendship.UNEASY ? .85 : 1);
        followPace = effort.tired() ? HydeLocomotion.WALK_SPEED
                : distance >= 16 ? closing(distance)
                : distance >= 8 ? HydeLocomotion.RUN_SPEED : distance >= 5 ? HydeLocomotion.WALK_SPEED : .12;
        if (kindled && distance >= 8) {
            double most = effort.tuning().sprintSpeed() * HydeLocomotion.boost(mob.onRoad(), true);
            followPace = Math.max(followPace, HydeFlame.follows(ahead(anchor).groundSpeed(), distance, most));
        }
        catchUp(mob.distanceTo(anchor));
        activity = followPace > HydeLocomotion.RUN_SPEED ? "follow_sprint" : followPace == HydeLocomotion.RUN_SPEED
                ? "follow_run" : followPace == HydeLocomotion.WALK_SPEED ? "follow_trot" : "follow_walk";
        chase(anchor);
    }

    /** The Hyde that it follows: that one itself, or the one its owner rides. */
    private static HydeEntity ahead(LivingEntity anchor) {
        return anchor instanceof HydeEntity hyde ? hyde : anchor.getVehicle() instanceof HydeEntity hyde ? hyde : null;
    }
    private void kindle(LivingEntity anchor) {
        HydeEntity ahead = ahead(anchor);
        kindled = ahead != null && !mob.isInWater() && !effort.tired() && HydeAge.charges(mob.ageTicks())
                && HydeFlame.kindles(burned, ahead.flame(), effort.reserve(), effort.capacity());
    }
    public boolean kindled() { return kindled; }

    /** From a run when near to a full sprint far behind, so it arrives at a pace it can still stop and turn at. */
    private double closing(double distance) {
        double sprint = effort.tuning().sprintSpeed() * (mob.onRoad() ? HydeLocomotion.ROAD_SPRINT : 1);
        return Math.min(sprint, HydeLocomotion.RUN_SPEED + (distance - 16) * PACE_PER_BLOCK);
    }

    /** Left far behind, it closes the gap in short charges, paying for each as under a rider. */
    private void catchUp(double distance) {
        if (burstRest > 0) burstRest--;
        if (burst > 0) {
            if (--burst == 0 || distance < BURST_UNTIL || effort.tired() || way.round()) {
                burst = 0;
                burstRest = BURST_REST;
            }
        } else if (burstRest == 0 && !way.round() && distance >= BURST_FROM && mob.onGround() && !effort.tired() && HydeAge.charges(mob.ageTicks())
                && effort.reserve() > effort.capacity() / 2 && effort.spend(effort.chargeCost())) {
            burst = BURST_TICKS;
        }
        if (burst > 0) followPace = effort.tuning().sprintSpeed() * HydeLocomotion.CHARGE_BOOST
                * (mob.onRoad() ? HydeLocomotion.ROAD_CHARGE : 1);
    }

    public boolean chargingAfterOwner() { return following != null && burst > 0 || !mob.owned() && wildlife.bursting(); }

    private void chase(LivingEntity to) {
        // Right below somebody in the air there is nothing to look for a way to.
        if (!to.onGround() && !to.isInWater() && to.getY() - mob.getY() > 2 && Math.hypot(to.getX() - mob.getX(), to.getZ() - mob.getZ()) < 3) mob.getNavigation().stop();
        else goes(to.position(), followPace);
    }

    /**
     * Over the land to there at that pace, in blocks a tick, or as fast as the way lets it: straight where all of its body has room
     * and there is ground, else round what is in the way, over a hole or up a wall. Where the land leads no further, as to
     * somebody indoors or on a floor above, it looks for a way as any creature does.
     */
    private void goes(Vec3 to, double pace) {
        went = mob.tickCount;
        ground.skims(kindled);
        ground.tick();
        var aim = way.to(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.groundSpeed(), to.x, to.z, 2, mob.onGround() || mob.isInWater(), mob.tickCount);
        var navigation = mob.getNavigation();
        double off = Math.hypot(to.x - mob.getX(), to.z - mob.getZ());
        if (!mob.movementState().climbing() && (aim.lost() || off < 3 && Math.abs(to.y - mob.getY()) > 2 && !way.round())) {
            double modifier = modifier(Math.min(pace, HydeLocomotion.RUN_SPEED));
            if ((mob.onGround() || mob.isInWater()) && (mob.tickCount % 20 == 0 || navigation.isDone())) navigation.moveTo(to.x, to.y, to.z, modifier);
            else navigation.setSpeedModifier(modifier);
            return;
        }
        navigation.stop();
        mob.getMoveControl().setWantedPosition(aim.x(), mob.getY(), aim.z(), modifier(Math.min(pace, aim.most())));
        if (aim.leaps() && mob.onGround()) mob.getJumpControl().jump();
    }
    /** It went on over the land this tick or the last. */
    public boolean going() { return mob.tickCount - went <= 2; }
    /** A wall is the next thing on its way round, and not only what its owner stands on. */
    public boolean climbsOnItsWay() { return going() && way.next() != null; }
    /** The top of what it has to climb now; null for nothing. */
    public Vec3 climbGoal() {
        if (!going()) return null;
        var next = way.next();
        if (next != null) return next.climbs() && Math.hypot(next.x() - mob.getX(), next.z() - mob.getZ()) < 2.5 ? new Vec3(next.x(), next.y(), next.z()) : null;
        return following == null ? null : following.position();
    }

    /** For the navigation, from blocks a tick. A walking mob settles at about its speed squared over .463. */
    static double modifier(double pace) { return Math.sqrt(pace * .463) / .26; }

    /** Over the land towards somewhere, near or far off; the pace as the navigation takes it. Once a tick. */
    void walk(Vec3 to, double pace) { goes(to, pace * pace * .26 * .26 / .463); }
    /** Now and then it moves on to another part of what it has for its own, and goes about, hunts and drinks there. */
    private boolean treks(Vec3 about) {
        if (trek != null && (about == null || --trekTicks <= 0 || !this.roaming.open(about, trek) || this.roaming.away(trek) < 8)) {
            trek = null;
            mob.getNavigation().stop();
        }
        if (trek == null) return false;
        activity = "trek";
        wanderCenter = mob.blockPosition();
        walk(trek, .42);
        return true;
    }

    private void wander(Vec3 about) {
        if (treks(about)) return;
        Vec3 grave = mob.getRandom().nextInt(400) == 0 ? mob.company.grave() : null;
        if (grave != null && about != null && this.roaming.open(about, grave) && mob.position().distanceToSqr(grave) > 100) { // to where one of them died
            trek = grave;
            trekTicks = 1200;
            return;
        }
        activity = curiosity != null ? "investigate" : "wander";
        if (wanderCenter == null) wanderCenter = mob.blockPosition();
        if (curiosity != null && investigate()) return;
        if (!mob.getNavigation().isDone() || wanderDelay-- > 0) return;
        Vec3 center = Vec3.atBottomCenterOf(wanderCenter);
        if (mob.distanceToSqr(center) >= 256) {
            mob.getNavigation().moveTo(center.x, center.y, center.z, .55);
            wanderDelay = 20;
            return;
        }
        if (about != null && mob.getRandom().nextInt(4) == 0) {
            trek = this.roaming.spot(about, 8);
            trekTicks = 1200;
            return;
        }
        double roam = mob.mixed(p -> p.roam);
        wanderDelay = (int)((60 + mob.getRandom().nextInt(101)) / roam);
        if (personality() == Personality.CURIOUS && mob.getRandom().nextInt(3) == 0 && noticeSomething(center)) return;
        for (int i = 0; i < 4; i++) {
            Vec3 point = net.minecraft.world.entity.ai.util.LandRandomPos.getPos(mob, (int)Math.round(10 * roam), 4);
            if (point != null && point.distanceToSqr(center) <= 256
                    && mob.getNavigation().moveTo(point.x, point.y, point.z, .35)) {
                // The delay only counts down after arrival. Occasionally allow a longer rest; a restless mind rests less.
                if (mob.getRandom().nextInt(5) == 0) wanderDelay += (int)(500 / roam);
                break;
            }
        }
    }

    /** What a curious Hyde has gone over to look at. */
    private Entity curiosity;
    private int curiosityTicks;

    /** Something new nearby, inside its wandering ground and harmless: a dropped thing or a creature that is no threat. */
    private boolean noticeSomething(Vec3 center) {
        Player owner = mob.level().getPlayerByUUID(bond.owner());
        curiosity = mob.level().getEntities(mob, mob.getBoundingBox().inflate(10, 4, 10), e -> e.isAlive()
                        && e != owner && !(e instanceof Enemy) && e.position().distanceToSqr(center) <= 256
                        && (e instanceof net.minecraft.world.entity.item.ItemEntity
                        || e instanceof LivingEntity l && !(l instanceof HydeEntity) && !(l instanceof ArmorStand)))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        curiosityTicks = 200;
        return curiosity != null && investigate();
    }

    /** Walks up to it and looks it over, then goes back to wandering. */
    private boolean investigate() {
        if (curiosity == null || !curiosity.isAlive() || --curiosityTicks <= 0) {
            curiosity = null;
            return false;
        }
        mob.getLookControl().setLookAt(curiosity, 30, 30);
        if (mob.distanceToSqr(curiosity) > 9) {
            if (mob.getNavigation().isDone() || mob.tickCount % 20 == 0)
                mob.getNavigation().moveTo(curiosity.getX(), curiosity.getY(), curiosity.getZ(), .4);
        } else {
            mob.getNavigation().stop();
            if (curiosityTicks > 60) curiosityTicks = 60; // a good look, then on its way
        }
        return true;
    }

    public HydeMovementState restPose(HydeMovementState state) {
        boolean commanded = orderChanged;
        orderChanged = false;
        if (together.on()) return together.pose();
        if (!mob.owned() && !mob.isVehicle()) return opponent == null && prey == null && quarry == null && !attack.active()
                ? wildlife.pose(state) : state;
        // Posture never cancels a navigation request or changes the companion's order.
        if (!mob.owned() || mob.isVehicle() || mob.isPassenger() || mob.isLeashed()
                || !mob.onGround() || mob.isInWater() || mob.hurtTime > 0 || mob.manners().acting() || attack.active() || prey != null
                || state != HydeMovementState.IDLE || !mob.getNavigation().isDone() || following != null) {
            idleTicks = poseTicks = 0;
            ownerNear = false;
            posture = HydeMovementState.IDLE;
            return state;
        }
        Player owner = mob.level().getPlayerByUUID(bond.owner());
        double distance = owner == null ? Double.MAX_VALUE : mob.distanceToSqr(owner);
        boolean near = distance <= (ownerNear ? 100 : 64);
        boolean returning = near && !ownerNear && idleTicks > 0;
        ownerNear = near;
        var trust = bond.friendship();
        boolean stay = order == Order.STAY;
        int sitDelay = stay ? 40 : switch (trust) {
            case UNEASY -> 400;
            case TOLERANT -> 200;
            case FRIENDS -> 100;
            case LOYAL -> 60;
            case BONDED -> 40;
        };
        int lieDelay = stay ? 1200 : switch (trust) {
            case UNEASY -> 2400;
            case TOLERANT -> 1800;
            case FRIENDS -> 900;
            case LOYAL -> 480;
            case BONDED -> 240;
        };
        idleTicks++;
        if (commanded && trust == CreatureBond.Friendship.BONDED) {
            idleTicks = 1;
            poseTicks = sitDelay;
            posture = HydeMovementState.IDLE;
        } else if ((commanded && trust != CreatureBond.Friendship.UNEASY)
                || (returning && trust.ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal())) {
            idleTicks = 1;
            sit();
        } else if (idleTicks == 1) {
            poseTicks = sitDelay;
        } else if (posture == HydeMovementState.SIT && (idleTicks >= lieDelay
                || stay && idleTicks >= 80 && distance > 576)) {
            posture = HydeMovementState.LIE;
            poseTicks = 400;
        } else if (poseTicks > 0) {
            poseTicks--;
        } else if (posture == HydeMovementState.IDLE) {
            sit();
        } else if (near && trust.ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()) {
            if (posture == HydeMovementState.LIE) idleTicks = 1;
            posture = HydeMovementState.IDLE;
            poseTicks = 80 + mob.getRandom().nextInt(101);
        }
        return posture;
    }

    private void sit() {
        posture = HydeMovementState.SIT;
        poseTicks = 240 + mob.getRandom().nextInt(321);
    }

    /** A companion forages around where it was told to wander, as far as it wanders. */
    private final HydeForaging.Host companionGround = new HydeForaging.Host() {
        @Override public void attack(LivingEntity target, boolean strike) { fight(target, strike); }
        @Override public BlockPos range() { return wanderCenter != null ? wanderCenter : mob.blockPosition(); }
        @Override public int leash() { return 16; }
        @Override public int chaseTicks() { return wildlife.habitat().chaseTicks(); }
    };

    /** A wild one forages on its own ground and goes home after. */
    private final HydeForaging.Host wildGround = new HydeForaging.Host() {
        @Override public void attack(LivingEntity target, boolean strike) { fight(target, strike); }
        @Override public BlockPos range() { return wildlife.home(); }
        @Override public int leash() { return wildlife.leash(); }
        @Override public int chaseTicks() { return wildlife.habitat().chaseTicks(); }
        @Override public void chaseOver() { wildlife.lostQuarry(); }
        @Override public void done() { wildlife.afterMeal(); }
    };

    private void wild(boolean strike) {
        home = wildlife.home();
        int leash = wildlife.leash();
        Player player = opponent == null ? null : mob.level().getPlayerByUUID(opponent);
        boolean safe = mob.level().getDifficulty() == Difficulty.PEACEFUL;
        boolean guarding = !wildlife.cubs().isEmpty();
        if (player != null && (!player.isAlive() || player.isCreative() || player.isSpectator()
                || mob.distanceToSqr(player) > (guarding ? 400 : 225)
                || !home.closerThan(player.blockPosition(), guarding ? 28 : 22) || safe)) player = null;
        // A cautious young one bolts from a player who comes at it running: the approach has to be slow.
        if (resolve.active() && player != null && personality() == Personality.CAUTIOUS && !resolve.submitted()
                && player.isSprinting() && mob.distanceToSqr(player) < 64) {
            tell(player, "spooked");
            resetEncounter();
            retreat = personality().calmDown;
            return;
        }
        if (resolve.active()) {
            resolve.tick(player != null);
            if (!resolve.active()) { resetEncounter(); return; }
        }
        if (resolve.submitted()) {
            activity = "submitted";
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(player, 25, 25);
            return;
        }
        // A wild one defends itself against whatever hunts it, not only against players, but not far from home.
        LivingEntity attacker = mob.getLastHurtByMob();
        if (!safe && !effort.tired() && attacker instanceof Mob && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100
                && hostile(attacker, null) && home.closerThan(attacker.blockPosition(), leash)) {
            fight(attacker, strike);
            return;
        }
        // A mother stands between her cubs and whatever comes for them.
        LivingEntity guard = safe || effort.tired() || young() ? null : wildlife.familyThreat();
        if (guard instanceof Player threat && player == null) {
            player = threat;
            opponent = threat.getUUID();
            quarry = null;
            warning = Math.max(6, (int)Math.round(mob.mixed(p -> p.warning) / 2));
            threaten();
            wildlife.rouse();
        } else if (guard != null && !(guard instanceof Player) && mob.canAttack(guard)) {
            fight(guard, strike);
            return;
        }
        // Territorial ones go for Templars on their ground; calm and cautious ones only answer them.
        if (!safe && !young() && !resolve.active() && !effort.tired() && personality().territorial()
                && hunt(strike, TemplarEntity.class, templar -> home.closerThan(templar.blockPosition(), leash))) return;
        // An aggressive one will not suffer any monster on its ground.
        if (!safe && !young() && !resolve.active() && !effort.tired() && personality() == Personality.AGGRESSIVE
                && health() >= mob.mixed(p -> p.retreatBelow)
                && hunt(strike, Mob.class, foe -> foe instanceof Enemy && !(foe instanceof HydeEntity)
                        && home.closerThan(foe.blockPosition(), leash))) return;
        if (player == null) {
            if (opponent != null) {
                resetEncounter();
                // A calm one settles straight back down once the intruder has gone.
                if (personality() == Personality.CALM) wildlife.unwind();
            }
            // Players are looked for twice a second; a hunt already under way goes on every tick.
            boolean look = !safe && mob.tickCount % 10 == 0;
            player = look ? mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), mob.mixed(p -> p.alertRadius) * wildlife.perception(),
                    EntitySelector.NO_CREATIVE_OR_SPECTATOR) : null;
            if (player == null || player.isCreative() || player.isSpectator() || !mob.hasLineOfSight(player)
                    || !home.closerThan(player.blockPosition(), 19)) {
                // With nobody to mind, it hunts meat the way a wild wolf does, when hungry and on its own ground.
                if (!safe && foraging.tick(strike, wildGround)) {
                    activity = "forage_" + foraging.phase();
                    return;
                }
                // And it goes down to the lava to drink, now and then and after it has eaten.
                if (!safe && !effort.tired() && drinking.tick(wildGround)) {
                    activity = "drink_" + drinking.phase();
                    return;
                }
                wildlife.idle();
                activity = wildlife.activity().id();
                return;
            }
            quarry = null;
            opponent = player.getUUID();
            warning = (int)Math.round(mob.mixed(p -> p.warning) * 2);
            threaten();
            wildlife.rouse();
            if (young()) tell(player, "young", personality());
        }
        // A cub with its mother near runs to her rather than standing its ground.
        if (young() && !resolve.active() && wildlife.seekMother(player)) {
            activity = "seek_mother";
            return;
        }
        // A grown one growls its warning out before it may charge; one already in its face it bites as ever.
        boolean grown = !young() && !resolve.active();
        if (grown && !attack.active() && !rush.driving() && !threat.growled() && warning == 0
                && mob.distanceToSqr(player) >= HydeTactics.NEAR * HydeTactics.NEAR) warning = 1;
        if (grown) threat.watch(player.position().distanceTo(stood), warning > 0, mob.getLastHurtByMob() == player);
        if (retreat > 0 || effort.tired() || health() < mob.mixed(p -> p.retreatBelow)) {
            activity = "retreat";
            if (mob.tickCount % 15 == 0) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 4, player.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
            }
        } else if (warning > 0 || young() && !resolve.active()) {
            activity = "watch";
            if (warning > 0) warning--;
            mob.getLookControl().setLookAt(player, 30, 30);
            keepWatch(player);
        } else if (grown && threat.charges() && !attack.biting() && !tamesACub(player) && rush.fight(player, one -> runsOver(one, null),
                one -> one instanceof HydeEntity || mob.isAlliedTo(one), true)) {
            activity = rush.activity();
            fighting = true;
        } else fight(player, strike);
    }

    /** The challenge is a duel of bites and dodges, with the mother there as without: she does not charge into it. */
    private boolean tamesACub(Player player) {
        for (HydeEntity cub : wildlife.cubs()) if (cub.challengedBy(player)) return true;
        return false;
    }

    /**
     * While it warns: a cautious one keeps its distance, a curious one comes a little closer to see, the others stand.
     * Only an adult on its own: a young one in a challenge stays put for the dodge.
     */
    private void keepWatch(Player player) {
        var navigation = mob.getNavigation();
        double distance = mob.distanceToSqr(player);
        if (young() || resolve.active()) navigation.stop();
        else if (personality() == Personality.CAUTIOUS && distance < 49) {
            if (mob.tickCount % 10 == 0) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 6, 3, player.position());
                if (away != null) navigation.moveTo(away.x, away.y, away.z, .7);
            }
        } else if (personality() == Personality.CURIOUS && distance > 49) {
            if (mob.tickCount % 10 == 0) navigation.moveTo(player, .45);
        } else navigation.stop();
    }

    /** Keeps after the quarry it has, or looks for a new one of this kind twice a second. */
    private <T extends LivingEntity> boolean hunt(boolean strike, Class<T> kind, Predicate<T> wanted) {
        if (quarry != null && !quarry.isAlive() && !mob.owned()) {
            // A kill feeds it for a while: a wild Hyde does not empty its ground of game.
            wildlife.lostQuarry();
            quarry = null;
        }
        double giveUp = HUNT_RANGE * 1.5 * mob.mixed(p -> p.pursuit);
        if (quarry != null && (!quarry.isAlive() || mob.distanceToSqr(quarry) > giveUp * giveUp)) {
            if (!mob.owned()) wildlife.lostQuarry();
            quarry = null;
        }
        if (quarry == null && mob.tickCount % 10 == 0) {
            quarry = mob.level().getEntitiesOfClass(kind, mob.getBoundingBox().inflate(HUNT_RANGE, 8, HUNT_RANGE),
                            found -> found.isAlive() && wanted.test(found) && mob.canAttack(found) && mob.hasLineOfSight(found))
                    .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        }
        if (!kind.isInstance(quarry)) return false;
        if (!mob.owned() && !wildlife.chasing(mob.mixed(p -> p.pursuit))) {
            quarry = null;
            return false;
        }
        fight(quarry, strike);
        return true;
    }

    private void fight(LivingEntity target, boolean strike) {
        if (!HydeAge.fights(mob.ageTicks())) {
            // A baby does not stand its ground: it gets away, to its mother when she is near.
            activity = "flee";
            attack.cancel();
            if (mob.tickCount % 10 == 0) {
                HydeEntity mother = wildlife.mother();
                Vec3 away = mother != null ? mother.position() : DefaultRandomPos.getPosAway(mob, 10, 4, target.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
            }
            return;
        }
        activity = "fight";
        fighting = true;
        if (strike && biteDirection != null) {
            // The taming challenge stays a duel: only a bite aimed at a mob sweeps.
            // On its own it stays choosy: only foes are swept along.
            Player owner = mob.owned() ? mob.level().getPlayerByUUID(bond.owner()) : null;
            double reach = 2.7 * reach();
            if (target instanceof Mob) sweep(target, biteDirection, reach, other -> hostile(other, owner));
            if (inArc(target, biteDirection, reach)) {
                if (mob.doHurtTarget(target) && !target.isAlive() && mob.owned()) share(CreatureBond.Experience.DEFEND);
            } else if (target instanceof Player player && mob.hasLineOfSight(player)
                    && mob.distanceToSqr(player) < 36 && resolve.evade(player.getUUID())) {
                tell(player, submitted() ? "submit" : "dodge", resolve.remaining());
                if (submitted()) {
                    attack.cancel();
                    mob.getNavigation().stop();
                    return;
                }
            }
        }
        if (attack.biting()) return;
        mob.getLookControl().setLookAt(target, 40, 40);
        if (mob.distanceToSqr(target) > 5.29 * reach() * reach()) {
            // Wild, after game: a burst of speed when it is getting away. Players and owners' foes get the steady pace.
            double pace = !mob.owned() && !(target instanceof Player) ? wildlife.chaseSpeed(mob.distanceTo(target)) : 1.15;
            if (mob.tickCount % 6 == 0 || wildlife.bursting()) mob.getNavigation().moveTo(target, pace);
        } else {
            mob.getNavigation().stop();
            if (mob.hasLineOfSight(target) && attack.startBite(effort, (int)Math.round(mob.mixed(p -> p.attackRecovery)))) {
                biteDirection = target.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
                mob.lookAt(target, 180, 30);
            }
        }
    }

    /** Wild Hydes are driven by HydeWildLife and the encounter code: the vanilla stroll never takes over. */
    public boolean engaged() { return true; }

    public void save(CompoundTag tag) {
        // Older versions read this; the personality itself lives with the traits (see HydeEntity).
        tag.putString("HydeTemper", personality().legacyName());
        tag.putString("HydeOrder", order.name());
        if (wanderCenter != null) tag.putLong("HydeWanderCenter", wanderCenter.asLong());
        roaming.save(tag);
        tag.putInt("HydeCare", careDelay);
        tag.putBoolean("HydePack", inPack);
        if (leader != null) tag.putUUID("HydeLeader", leader);
        if (home != null && !mob.owned()) tag.putLong("HydeHome", home.asLong());
        if (landmark != null) tag.putLong("HydeLandmark", landmark.asLong());
    }
    public void load(CompoundTag tag) {
        careDelay = Math.clamp(tag.getInt("HydeCare"), 0, 200);
        inPack = tag.getBoolean("HydePack");
        leader = tag.hasUUID("HydeLeader") ? tag.getUUID("HydeLeader") : null;
        home = tag.contains("HydeHome") ? BlockPos.of(tag.getLong("HydeHome")) : null;
        landmark = tag.contains("HydeLandmark") ? BlockPos.of(tag.getLong("HydeLandmark")) : null;
        try { order = Order.valueOf(tag.getString("HydeOrder")); }
        catch (IllegalArgumentException ignored) { order = Order.STAY; }
        wanderCenter = tag.contains("HydeWanderCenter") ? BlockPos.of(tag.getLong("HydeWanderCenter")) : null;
        roaming.load(tag);
        resetEncounter();
    }
}
