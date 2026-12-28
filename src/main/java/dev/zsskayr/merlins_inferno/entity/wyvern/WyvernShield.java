package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.ramp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.mixin.ProjectileAccessor;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Wing Shield: its owner is on foot and something attacks them, so it runs to them, stands between the two and holds a wing over them
 * for a while. What flies at them strikes the wing, what comes at them meets its body, and half of what still finds them it takes on itself.
 * Only one that is both brave and fond of company does it: the lesser of the two says how far it comes, how long it holds and how soon again.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
final class WyvernShield {
    /** The least of either scale for it, and the share of its life under which it does not risk it. */
    static final double LEAST = 50, RISKS = .3;
    /** Ticks from its first move until the wing covers them, those the whole opening takes, those it tries to get there, and until the next try. */
    static final int COVERS = 8, OPENS = 15, COMES = 60;
    private static final int FAILED = 200;
    /** For how many ticks a blow counts, from how far off a shot does, and for how long they may be out from under the wing. */
    private static final int STRUCK = 40, OUT = 10;
    private static final double SHOTS = 20;
    /** How far to either side of its nose the enemy may be for its body to be between, and how fast it may still be going as it opens. */
    private static final double AHEAD = .15, BEHIND = 2.2, STEADY = 7;
    /** Whom it covers. Server only. */
    private static final Map<Player, WyvernShield> COVERED = new WeakHashMap<>();
    /** Arrows that hung in a wing, and hurt nobody any more. */
    private static final Map<Entity, Boolean> SPENT = new WeakHashMap<>();

    private enum Phase { NONE, COMES, OPEN }

    private final WyvernEntity mob;
    private Phase phase = Phase.NONE;
    private int again, ticks, side = 1, out, roars;
    private Player owner;
    private LivingEntity foe;
    /** Where the blows come from, and where it means to stand and face. */
    private Vec3 from = Vec3.ZERO, place;
    private double facing;
    private boolean roared, still;
    private final List<AbstractArrow> stuck = new ArrayList<>();

    WyvernShield(WyvernEntity mob) { this.mob = mob; }

    /** How far off it still comes from, in blocks; how long it holds the wing over them, and how long until it does it again, in seconds. */
    static double reach(double lesser) { return lesser < LEAST ? 0 : ramp(lesser, 50, 6, 62, 9, 100, 16); }
    static double lasts(double lesser) { return ramp(lesser, 50, 2, 62, 3, 100, 5); }
    static double rests(double lesser) { return ramp(lesser, 50, 90, 62, 75, 100, 30); }

    boolean on() { return phase != Phase.NONE; }
    boolean open() { return phase == Phase.OPEN; }
    private double lesser() {
        var its = mob.individuality().temperament();
        return Math.min(its.now(Scale.COURAGE), its.now(Scale.COMPANIONSHIP));
    }
    private WingCover cover() { return mob.kind().library.cover(mob.female()); }

    // ---- when

    /** {@code free}: it is not carrying anybody off, running, or on its way to somewhere it was sent. */
    void tick(boolean free) {
        if (again > 0) again--;
        switch (phase) {
            case NONE -> { if (again == 0 && free && mob.tickCount % 2 == 0) begins(); }
            case COMES -> {
                if (!free || !may(owner)) end(FAILED);
                else if (++ticks > COMES) end(FAILED);
                else comes();
            }
            case OPEN -> {
                if (!free || !holds(owner)) end(rested());
                else covers();
            }
        }
    }
    private int rested() { return (int) (rests(lesser()) * 20); }

    private void begins() {
        double lesser = lesser();
        if (lesser < LEAST || !(mob.getOwner() instanceof Player one) || one.level() != mob.level() || !may(one)
                || mob.distanceTo(one) - mob.getBbWidth() / 2 - one.getBbWidth() / 2 > reach(lesser) || !threatened(one) || !mob.hasLineOfSight(one) || others(one)) return;
        owner = one;
        if (!plans()) return;
        phase = Phase.COMES;
        ticks = out = roars = 0;
        roared = false;
    }
    /** Whether both of them are such that it can. */
    private boolean may(Player one) {
        var ground = mob.ground();
        return stands(one) && !mob.breathing() && !mob.blowing() && !ground.rising() && !ground.leaving() && !ground.spent() && !ground.in("stunned") && !ground.in("land") && !mob.isInWater();
    }
    private boolean stands(Player one) {
        return one.isAlive() && !one.isSpectator() && one.level() == mob.level() && !one.isPassenger() && !one.isFallFlying() && !one.getAbilities().flying && !one.isSleeping()
                && mob.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal() && WyvernAge.grown(mob.ageDays()) && !mob.isVehicle() && !mob.down() && !mob.flying()
                && mob.getHealth() >= mob.getMaxHealth() * RISKS;
    }
    /** It goes on for as long as they stay under it. */
    private boolean holds(Player one) {
        out = under(one) ? 0 : out + 1;
        return stands(one) && ++ticks < OPENS + lasts(lesser()) * 20 && out <= OUT;
    }
    /** Only one of theirs does it at a time. */
    private boolean others(Player one) {
        return !mob.level().getEntitiesOfClass(WyvernEntity.class, one.getBoundingBox().inflate(32), other -> other != mob && other.getOwner() == one && other.behaviour().shield().on()).isEmpty();
    }
    private static boolean theirs(Entity one, Player owner) {
        return one == owner || one instanceof OwnableEntity owned && owner.getUUID().equals(owned.getOwnerUUID());
    }
    /** Something has struck them just now, or is on its way through the air to do so. */
    private boolean threatened(Player one) {
        foe = null;
        LivingEntity by = one.getLastHurtByMob();
        if (by != null && by.isAlive() && by.level() == one.level() && !theirs(by, one) && one.tickCount - one.getLastHurtByMobTimestamp() < STRUCK && by.distanceToSqr(one) < 48 * 48) {
            foe = by;
            from = by.position();
            return true;
        }
        Vec3 at = one.getBoundingBox().getCenter();
        for (Projectile what : mob.level().getEntitiesOfClass(Projectile.class, one.getBoundingBox().inflate(SHOTS), what -> hostile(what, one))) {
            if (!aimed(what.position(), what.getDeltaMovement(), at)) continue;
            foe = what.getOwner() instanceof LivingEntity shooter && shooter.isAlive() && shooter.level() == one.level() ? shooter : null;
            from = foe != null ? foe.position() : at.subtract(what.getDeltaMovement().normalize().scale(16));
            return true;
        }
        return false;
    }
    /** Whether something that flies there will pass right by a place. */
    static boolean aimed(Vec3 at, Vec3 going, Vec3 mark) {
        double fast = going.length();
        if (fast < .3) return false;
        double on = mark.subtract(at).dot(going) / fast;
        return on > 0 && at.add(going.scale(on / fast)).distanceToSqr(mark) < 1.5 * 1.5;
    }
    private boolean hostile(Projectile what, Player one) {
        Entity by = what.getOwner();
        return !SPENT.containsKey(what) && !what.noPhysics && flies(what) && !(what instanceof FishingHook) && by != mob && (by == null || !theirs(by, one));
    }

    /** One that hangs in a block keeps the speed it had, and does not move. */
    private static boolean flies(Projectile what) {
        return what.getDeltaMovement().lengthSqr() > .01 && (what.tickCount == 0 || what.xo != what.getX() || what.yo != what.getY() || what.zo != what.getZ());
    }

    // ---- to them

    private double foeward() { return Math.atan2(owner.getX() - from.x, owner.getZ() - from.z); }
    /** Whether its body is between them and an enemy that way, when it faces so and covers to that side. */
    static boolean between(double yaw, double foeward, int side) {
        double off = side * Vec.wrap(foeward - yaw);
        return off > AHEAD && off < BEHIND;
    }
    /** Whether they would be well under its wing and it between, from there and facing so. */
    private boolean fits(Vec3 feet, double yaw, int side) {
        Vec3 at = owner.position().add(owner.getKnownMovement().multiply(COVERS * .7, 0, COVERS * .7));
        return between(yaw, foeward(), side) && Math.abs(owner.getY() - feet.y) < 1.6 && cover().shelters(WingCover.seen(at, new Vec3(feet.x, owner.getY(), feet.z), yaw, mob.getScale(), side), owner.getBbHeight() / mob.getScale());
    }
    /** Where to stand and which wing: what takes it the least time. False when there is nowhere. */
    private boolean plans() {
        double yaw = mob.ground().yaw, best = Double.MAX_VALUE, line = foeward(), size = mob.getScale();
        place = null;
        boolean found = false;
        // where it is, if it need only turn a little; it turns on past that, and is done as soon as they are under it
        for (int s = -1; s <= 1; s += 2) for (int i = -12; i <= 12; i++) {
            double turned = yaw + i * Math.PI / 24, cost = Math.abs(i) * Math.PI / 24 / TURNS + .1;
            if (cost >= best || !fits(mob.position(), turned, s)) continue;
            best = cost;
            facing = i == 0 ? yaw : yaw + Math.signum(i) * Math.max(Math.abs(i) * Math.PI / 24 + .1, .4);
            side = s;
            found = true;
        }
        // told to stay, it does not leave its place for it
        still = mob.behaviour().order() == Order.STAY || mob.hasEffect(ModEffects.ROOTED);
        if (still) return found;
        double soon = leads(mob.distanceTo(owner) - mob.getBbWidth());
        Vec3 at = owner.position().add(owner.getKnownMovement().multiply(soon, 0, soon));
        for (int s = -1; s <= 1; s += 2) for (double off : WAYS) {
            double faces = Vec.wrap(line - s * off);
            Vec3 spot = cover().stands(at, faces, size, s);
            double cost = takes(mob.getX(), mob.getZ(), yaw, spot.x, spot.z, faces) + Math.abs(off - WAYS[0]) * .15
                    + (passes(mob.getX(), mob.getZ(), spot.x, spot.z, at.x, at.z) < mob.getBbWidth() / 2 + .4 ? 1 : 0); // not right over them
            if (cost >= best || !room(spot)) continue;
            best = cost;
            facing = faces;
            side = s;
            place = spot;
            found = true;
        }
        return found;
    }
    /** The enemy so far off its nose: as it was drawn, and what else will do. */
    static final double[] WAYS = {Math.toRadians(60), Math.toRadians(35), Math.toRadians(85), Math.toRadians(105)};
    /** How fast it turns where it stands, in radians a second. */
    private static final double TURNS = 1;
    /** Ticks until it is there about, from so far off: it runs to where they will be by then. */
    static double leads(double far) { return Vec.clamp(6 + far * 2.2, 6, 30); }
    /** Seconds to a place and round to face so, about. */
    static double takes(double x, double z, double yaw, double toX, double toZ, double faces) {
        double far = Math.hypot(toX - x, toZ - z), way = far < .5 ? yaw : Math.atan2(x - toX, z - toZ);
        return far / 8 + Math.abs(Vec.wrap(way - yaw)) / 2.2 + Math.abs(Vec.wrap(faces - way)) / 1.6;
    }
    /** How near the straight way from one place to another comes to a third. */
    static double passes(double x, double z, double toX, double toZ, double atX, double atZ) {
        double dx = toX - x, dz = toZ - z, long2 = dx * dx + dz * dz, on = long2 < 1e-6 ? 0 : Math.clamp(((atX - x) * dx + (atZ - z) * dz) / long2, 0, 1);
        return Math.hypot(atX - x - dx * on, atZ - z - dz * on);
    }
    private boolean room(Vec3 spot) {
        double floor = mob.floorUnder(spot.x, spot.z);
        return Math.abs(floor - owner.getY()) < 1.3 && mob.level().getFluidState(net.minecraft.core.BlockPos.containing(spot.x, floor + .1, spot.z)).isEmpty()
                && mob.level().noCollision(mob, mob.getBoundingBox().move(spot.x - mob.getX(), floor + mob.maxUpStep() - mob.getY(), spot.z - mob.getZ()).deflate(.2, .1, .2));
    }
    private void comes() {
        if (foe != null && foe.isAlive()) from = foe.position();
        else if (foe != null) {
            foe = null;
            if (!threatened(owner)) {
                end(FAILED / 2);
                return;
            }
        }
        if (ticks % 4 == 0 && !plans()) {
            end(FAILED);
            return;
        }
        double[] ahead = Vec.heading(mob.ground().yaw, 0);
        double on = mob.ground().pace() * SLIDES;
        if (mob.ground().pace() < STEADY && fits(mob.position().add(ahead[0] * on, 0, ahead[2] * on), mob.ground().yaw, side) && mob.ground().covers(side)) {
            phase = Phase.OPEN;
            ticks = out = 0;
            facing = mob.ground().yaw;
            COVERED.put(owner, this);
            mob.playSound(mob.voice().flap(), 1.6F, mob.voice().pitch());
        }
    }
    /** Seconds' worth of its pace it still goes on for as it stops. */
    static final double SLIDES = .15;

    Step step() {
        double yaw = mob.ground().yaw;
        if (phase == Phase.OPEN) return Step.stand(yaw);
        if (place == null) return still ? Step.face(facing) : round(yaw, facing);
        return way(place.x - mob.getX(), place.z - mob.getZ(), yaw, facing);
    }
    /** Round to face so: a step or two takes it further round than turning on the spot. */
    static Step round(double yaw, double facing) { return Math.abs(Vec.wrap(facing - yaw)) > .5 ? Step.go(facing, WALK * .6) : Step.face(facing); }
    /** Its way to a place so far off, to stand there facing so: straight at a run, slower as it comes near and where it has to turn. */
    static Step way(double x, double z, double yaw, double facing) {
        double far = Math.hypot(x, z);
        if (far < .6) return round(yaw, facing);
        // it comes in a curve, so that it faces about right when it is there
        double line = Math.atan2(-x, -z), bends = Vec.clamp(Vec.wrap(facing - line), -.7, .7) * Vec.smooth((far - 1.5) / 5), want = line - bends * .6, off = Math.abs(Vec.wrap(want - yaw));
        double fast = off > 1.6 ? WALK * .7 : off > 1.1 ? WALK * 1.2 : Math.min(RUN, Math.max(WALK, far * 2.6)) * (1 - .45 * Vec.smooth((off - .3) / .8));
        return Step.go(want, fast);
    }

    // ---- over them

    /** The wing is over them by now. */
    private boolean covering() { return phase == Phase.OPEN && ticks >= COVERS; }
    private double[] seen(Vec3 at) { return WingCover.seen(at, mob.position(), Vec.fromGameYaw(mob.getYRot()), mob.getScale(), side); }
    private boolean under(Player one) {
        double[] at = seen(one.position());
        WingCover cover = cover();
        return !Double.isNaN(cover.roof(at[0], at[2])) || Math.hypot(at[0] - cover.right(), at[2] - cover.back()) < .8;
    }
    /** From the side its body is on: whatever comes that way comes through it. */
    private boolean through(Vec3 going) {
        Vec3 over = owner.position().subtract(mob.position());
        return going.x * over.x + going.z * over.z > 0;
    }
    /** Whoever holds a wing over them just now. */
    private static WyvernShield over(Player one) {
        WyvernShield its = COVERED.get(one);
        return its != null && its.owner == one && its.covering() && its.mob.isAlive() && !its.mob.isRemoved() && its.under(one) ? its : null;
    }
    private void covers() {
        if (roars > 0 && --roars == 0) mob.voice().say(WyvernVoice.ROAR);
        shoves();
        if (!covering()) return;
        double size = mob.getScale();
        for (Projectile what : mob.level().getEntitiesOfClass(Projectile.class, mob.getBoundingBox().inflate(9 * size, 4 * size, 9 * size), what -> hostile(what, owner))) {
            Vec3 at = what.position(), to = at.add(what.getDeltaMovement());
            double share = cover().meets(seen(at), seen(to));
            if (Double.isNaN(share)) continue;
            Vec3 there = at.lerp(to, share);
            if (mob.level().clip(new ClipContext(at, there, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, what)).getType() == HitResult.Type.MISS) stops(what, there, true);
        }
    }
    /** What comes at them on foot finds its body in the way, and has to deal with that first. */
    private void shoves() {
        AABB body = mob.getBoundingBox();
        for (Mob one : mob.level().getEntitiesOfClass(Mob.class, body.inflate(1.5, .3, 1.5).minmax(owner.getBoundingBox().inflate(1.5, .3, 1.5)), one -> one.isAlive() && !theirs(one, owner) && one != mob && !one.isPassenger()
                && !RootedEffect.great(one) && (one.getTarget() == owner || one.getTarget() == mob))) {
            if (one.getTarget() == owner && one.canAttack(mob)) one.setTarget(mob);
            Vec3 off = one.position().subtract(mob.position()).multiply(1, 0, 1), over = owner.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
            double far = off.length();
            if (far < .01 || off.dot(over) > .35 * far) continue; // on their side of it already
            if (!one.getBoundingBox().intersects(body.inflate(.15))) continue;
            Vec3 way = off.scale(1 / far), going = one.getDeltaMovement();
            double in = Math.min(0, going.dot(way));
            one.setDeltaMovement(going.subtract(way.scale(in)).add(way.scale(.09)));
        }
    }
    /** Something that flew at them ends in the wing, or in its side. */
    private void stops(Projectile what, Vec3 at, boolean wing) {
        Vec3 way = what.getDeltaMovement().normalize();
        mob.invulnerableTime = 0; // every one of them tells
        what.setPos(at.subtract(way.scale(.05)));
        ((ProjectileAccessor) what).merlins_inferno$strike(new EntityHitResult(mob, at));
        if (wing && what instanceof AbstractArrow arrow && arrow.isRemoved() && stuck.size() < 24) sticks(arrow, at, way);
    }
    /** It stays in the skin until the wing is taken away. Nobody can have it. */
    private void sticks(AbstractArrow arrow, Vec3 at, Vec3 way) {
        if (!((arrow.getType() == EntityType.SPECTRAL_ARROW ? EntityType.SPECTRAL_ARROW : EntityType.ARROW).create(mob.level()) instanceof AbstractArrow left)) return;
        left.setNoPhysics(true);
        left.pickup = AbstractArrow.Pickup.DISALLOWED;
        left.setBaseDamage(0);
        left.setSilent(true);
        // the game turns one that nothing holds round, and has it point back along its way
        left.setDeltaMovement(new Vec3(-way.x, way.y, -way.z).scale(.002));
        float yaw = (float) Math.toDegrees(Math.atan2(way.x, way.z)), pitch = (float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        left.moveTo(at.x, at.y, at.z, yaw, pitch);
        SPENT.put(left, true);
        if (mob.level().addFreshEntity(left)) stuck.add(left);
    }
    /** It was hurt while it stands there: by something that flew, or by a blow. */
    void struck(boolean shot) {
        if (phase != Phase.OPEN || ticks < OPENS) return;
        if (!mob.ground().braces(shot) || shot || roared) return;
        roared = true;
        roars = 5; // as it throws its weight back
    }

    // ---- over

    /** Done, or in vain. */
    private void end(int rest) {
        if (phase == Phase.OPEN && ticks >= OPENS + lasts(lesser()) * 10) {
            mob.felt(Scale.COURAGE, .5);
            mob.felt(Scale.COMPANIONSHIP, .5);
            mob.lives(CreatureBond.Experience.DEFEND, 2);
        }
        close();
        again = rest;
    }
    private void close() {
        if (phase == Phase.OPEN) mob.ground().uncovers();
        if (owner != null && COVERED.get(owner) == this) COVERED.remove(owner);
        for (AbstractArrow arrow : stuck) if (!arrow.isRemoved()) {
            arrow.setNoPhysics(false);
            arrow.setDeltaMovement(0, -.05, 0);
        }
        stuck.clear();
        phase = Phase.NONE;
        owner = null;
        foe = null;
        place = null;
    }
    /** Called, ridden or told something else. */
    void stop() { if (on()) end(phase == Phase.OPEN ? rested() : FAILED); }

    // ---- what it takes for them

    /** A blow, a shot or a blast of somebody's or something's; not hunger, a fall or poison. */
    private static boolean shares(DamageSource source, Entity victim) {
        return (source.getEntity() != null || source.getDirectEntity() != null) && source.getEntity() != victim && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
    @SubscribeEvent(priority = EventPriority.LOW) static void hurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !shares(event.getSource(), victim)) return;
        if (victim instanceof WyvernEntity wyvern) {
            // half of what was meant for them, and no more
            if (wyvern.behaviour().shield().covering()) event.setAmount(event.getAmount() / 2);
        } else if (victim instanceof Player one) {
            WyvernShield its = over(one);
            if (its == null || event.getSource().getEntity() == its.mob) return;
            event.setAmount(event.getAmount() / 2);
            if (one.invulnerableTime <= 10) its.mob.hurt(event.getSource(), event.getOriginalAmount());
        }
    }
    /** Under the belly there is a gap in the drawing. There is none in what it does. */
    @SubscribeEvent(priority = EventPriority.HIGH) static void strikes(ProjectileImpactEvent event) {
        Projectile what = event.getProjectile();
        if (what.level().isClientSide || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        if (SPENT.containsKey(what)) event.setCanceled(true);
        else if (hit.getEntity() instanceof Player one) {
            WyvernShield its = over(one);
            if (its == null || !its.hostile(what, one) || !its.through(what.getDeltaMovement())) return;
            event.setCanceled(true);
            its.stops(what, hit.getLocation(), false);
        }
    }

    void save(CompoundTag tag) { if (again > 0) tag.putInt("WyvernShields", again); }
    void load(CompoundTag tag) { again = Math.clamp(tag.getInt("WyvernShields"), 0, 90 * 20); }
}
