package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.ramp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightCatch;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;

/**
 * "Throw it for me": now and then it stops before its owner, crouches and trills, and the first thing they throw within a while is
 * the game: it leaps up, takes it out of the air and lays it at their feet. The fonder of play the more often, the longer and the
 * further. Whatever it took always comes back; nobody gains anything by it but the two of them.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
final class WyvernFetch {
    /** The least play for it, blocks from its owner, and ticks it waits for a throw. */
    static final double LEAST = 25;
    private static final double WITH = 20;
    private static final int WAITS = 300, COMES = 160, PICKS = 500, BRINGS = 900;

    private enum Phase { NONE, COMES, INVITES, CATCHES, PICKS, BRINGS }
    /** What is being caught, and by whom. Server only. */
    private static final Map<Entity, WyvernFetch> PRIZES = new WeakHashMap<>();

    private final WyvernEntity mob;
    private Phase phase = Phase.NONE;
    private int next = -1, left, throwsLeft;
    private boolean bowed, gives;
    private Entity prize;
    private Vec3 seen = Vec3.ZERO;
    /** What it has of theirs, until it is theirs again. */
    private ItemStack kept = ItemStack.EMPTY;

    WyvernFetch(WyvernEntity mob) { this.mob = mob; }

    /** Minutes from one time to the next, throws in one, and how far a throw goes, in blocks. */
    static double every(double play) { return ramp(play, 25, 30, 50, 20, 78, 12, 100, 6); }
    static int throwsOf(double play) { return (int) Math.round(ramp(play, 25, 1, 50, 1, 78, 3, 100, 5)); }
    static double reach(double play) { return ramp(play, 25, 8, 50, 12, 78, 20, 100, 28); }

    boolean on() { return phase != Phase.NONE; }
    /** In the air after what was thrown. */
    boolean chases() { return phase == Phase.CATCHES && prize != null; }
    /** Where it is bound for: what fell to the ground, or its owner. Null while it is not on its way. */
    Vec3 place() { return phase == Phase.PICKS && prize != null ? prize.position() : phase == Phase.BRINGS && owner() != null ? owner().position() : null; }
    boolean brings() { return phase == Phase.BRINGS; }
    private double play() { return mob.individuality().temperament().now(Scale.PLAY); }
    private Player owner() { return mob.getOwner() instanceof Player owner && owner.isAlive() && !owner.isSpectator() && owner.level() == mob.level() ? owner : null; }

    /** Whether they are both free for it: together, on foot, well, and with no enemy about. */
    private boolean may(Player owner) {
        Order order = mob.behaviour().order();
        return owner != null && mob.owned() && mob.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal() && mob.rideable() && play() >= LEAST
                && (order == Order.FOLLOW || order == Order.WANDER) && !mob.ridden() && !mob.down() && !mob.coming() && !mob.homing() && !mob.blowing()
                && mob.behaviour().target() == null && mob.vitals().calmTicks() > 200 && WyvernEscape.hunters(owner).isEmpty()
                && !owner.isPassenger() && !owner.isFallFlying() && !owner.getAbilities().flying && !owner.isSleeping();
    }
    /** {@code free}: it is not at anything else. */
    void tick(boolean free) {
        if (next < 0) next = (int) (every(play()) * 1200 * (.2 + .8 * mob.getRandom().nextDouble()));
        if (next > 0) next--;
        Player owner = owner();
        if (phase == Phase.NONE) {
            if (!kept.isEmpty()) handsBack(false);
            else if (next == 0 && free && mob.tickCount % 20 == 0 && may(owner) && mob.distanceToSqr(owner) < WITH * WITH && owner.onGround()
                    && !mob.flying() && mob.ground().free() && mob.flight().sim.stamina > mob.flight().sim.capacity * .4 && mob.canTakeWing() && !others(owner)) {
                phase = Phase.COMES;
                left = COMES;
                throwsLeft = throwsOf(play());
            }
            return;
        }
        if (!free || !may(owner) || mob.distanceToSqr(owner) > 80 * 80) {
            stop();
            return;
        }
        boolean waits = phase == Phase.COMES || phase == Phase.INVITES;
        if (waits && mob.distanceToSqr(owner) > WITH * WITH * 1.3) over();
        else if (phase == Phase.COMES && --left <= 0) invites();
        else if (phase == Phase.INVITES && bowed && --left <= 0) over(); // nobody threw anything, and that is all right
        else if (phase == Phase.CATCHES || phase == Phase.PICKS) follows(owner);
        else if (phase == Phase.BRINGS && --left <= 0) {
            handsBack(true);
            over();
        }
    }
    /** Only one of theirs asks at a time. */
    private boolean others(Player owner) {
        return !mob.level().getEntitiesOfClass(WyvernEntity.class, owner.getBoundingBox().inflate(64), one -> one != mob && one.getOwner() == owner && one.behaviour().fetch().on()).isEmpty();
    }
    private void invites() {
        phase = Phase.INVITES;
        left = WAITS;
        bowed = false;
    }
    /** What it is after goes on its way, falls, or is gone. */
    private void follows(Player owner) {
        if (prize == null || --left <= 0) {
            if (prize instanceof ItemEntity item) item.setPickUpDelay(0);
            over();
        } else if (prize.isRemoved()) {
            // somebody picked it up, or it is lost, and then it comes back all the same
            boolean lost = seen.y < mob.level().getMinBuildHeight() || !mob.level().getFluidState(net.minecraft.core.BlockPos.containing(seen)).isEmpty() && prize instanceof ItemEntity;
            if (lost && gives) {
                kept = prize instanceof ItemEntity item ? item.getItem().copy() : ItemStack.EMPTY;
                handsBack(true);
            }
            over();
        } else {
            seen = prize.position();
            if (prize.isInLava()) takes();
            else if (phase == Phase.CATCHES && (prize.onGround() || prize.isInWater())) lies();
        }
    }
    private void lies() {
        phase = Phase.PICKS;
        left = PICKS;
        if (prize instanceof ItemEntity item) item.setPickUpDelay(60);
    }

    // ---- the throw

    @SubscribeEvent(priority = EventPriority.LOWEST) static void tossed(ItemTossEvent event) {
        if (!event.getPlayer().level().isClientSide) thrown(event.getPlayer(), event.getEntity());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void shot(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || !(event.getEntity() instanceof Projectile one)) return;
        if ((one instanceof AbstractArrow || one instanceof Snowball || one instanceof ThrownEgg) && one.getOwner() instanceof Player player && player.level() == event.getLevel()) thrown(player, one);
    }
    private static void thrown(Player by, Entity what) {
        for (WyvernEntity one : by.level().getEntitiesOfClass(WyvernEntity.class, by.getBoundingBox().inflate(WITH + 6), one -> one.getOwner() == by))
            if (one.behaviour().fetch().takesUp(by, what)) return;
    }
    private boolean takesUp(Player owner, Entity what) {
        if (phase != Phase.INVITES || !may(owner) || !mob.canTakeWing() || !(what instanceof ItemEntity) && atSomebody(owner, what)) return false;
        prize = what;
        seen = what.position();
        gives = what instanceof ItemEntity || !owner.hasInfiniteMaterials() && !(what instanceof AbstractArrow arrow && arrow.pickup != AbstractArrow.Pickup.ALLOWED);
        PRIZES.put(what, this);
        if (what instanceof ItemEntity item) item.setPickUpDelay(200);
        flies(owner);
        phase = Phase.CATCHES;
        left = 200;
        mob.takeWing(5, 11);
        mob.voice().say(WyvernVoice.CALL);
        return true;
    }
    /** An arrow, or anything that strikes, that is on its way to a living thing is no game. */
    private boolean atSomebody(Player owner, Entity what) {
        Vec3 at = what.position(), going = what.getDeltaMovement();
        double falls = what instanceof AbstractArrow ? .05 : .03;
        for (int i = 0; i < 60; i++) {
            Vec3 on = at.add(going);
            var way = new net.minecraft.world.phys.AABB(at, on).inflate(1.2);
            if (!mob.level().getEntitiesOfClass(LivingEntity.class, way, one -> one != owner && one != mob && one.isAlive() && !(one instanceof WyvernEntity) && !one.isSpectator()).isEmpty()) return true;
            if (mob.level().clip(new ClipContext(at, on, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, what)).getType() != HitResult.Type.MISS) return false;
            at = on;
            going = going.scale(.99).add(0, -falls, 0);
        }
        return false;
    }
    /** A throw that is meant to be caught goes up and out in a high bow, the way they look; under a roof it goes as it was thrown. */
    private void flies(Player owner) {
        double[] look = Vec.heading(Vec.fromGameYaw(owner.getYRot()), 0);
        for (double share : new double[]{1, .6}) {
            double far = reach(play()) * share;
            int ticks = airs(far);
            Vec3 eye = owner.getEyePosition(), over = eye.add(look[0] * far / 2, 1.2 + ticks * ticks * .005, look[2] * far / 2), end = eye.add(look[0] * far, 1, look[2] * far);
            if (!clear(eye, over) || !clear(over, end)) continue;
            boolean item = prize instanceof ItemEntity;
            double[] v = bow(far, 1.2, item ? .04 : prize instanceof AbstractArrow ? .05 : .03, item ? .98 : .99, ticks, item);
            prize.setDeltaMovement(look[0] * v[0], v[1], look[2] * v[0]);
            prize.hasImpulse = true;
            return;
        }
    }
    private boolean clear(Vec3 from, Vec3 to) { return mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS; }
    /** Ticks a throw that far is in the air. */
    static int airs(double far) { return (int) Math.round(38 + far * .75); }
    /**
     * Ahead and up, blocks a tick, to come down {@code far} blocks on and {@code drop} lower after so many ticks. {@code first}: it
     * falls before it moves and not after, as items do.
     */
    static double[] bow(double far, double drop, double falls, double keeps, int ticks, boolean first) {
        double on = 0, share = 1, sunk = 0, down = 0;
        for (int i = 0; i < ticks; i++) {
            if (first) down += falls;
            on += share;
            sunk += down;
            share *= keeps;
            down *= keeps;
            if (!first) down += falls;
        }
        return new double[]{far / on, (sunk - drop) / on};
    }
    /** What it is after strikes something: an arrow stays where it stuck, and anything else is caught out of harm's way. */
    @SubscribeEvent(priority = EventPriority.HIGH) static void strikes(ProjectileImpactEvent event) {
        Projectile what = event.getProjectile();
        if (what.level().isClientSide) return;
        WyvernFetch its = PRIZES.get(what);
        if (its == null || its.prize != what || its.phase != Phase.CATCHES) return;
        if (what instanceof AbstractArrow && event.getRayTraceResult().getType() == HitResult.Type.BLOCK) {
            its.lies();
            return;
        }
        event.setCanceled(true);
        ItemStack stack = its.stack();
        its.prize = null;
        what.discard();
        if (!its.gives) {
            its.over();
            return;
        }
        ItemEntity item = new ItemEntity(what.level(), what.getX(), what.getY(), what.getZ(), stack, 0, 0, 0);
        what.level().addFreshEntity(item);
        its.prize = item;
        PRIZES.put(item, its);
        its.lies();
    }
    private ItemStack stack() {
        if (prize instanceof ItemEntity item) return item.getItem().copy();
        if (prize instanceof ThrowableItemProjectile thrown) return thrown.getItem().copyWithCount(1);
        ItemStack arrow = prize instanceof AbstractArrow one ? one.getPickupItemStackOrigin().copyWithCount(1) : ItemStack.EMPTY;
        return arrow.isEmpty() ? new ItemStack(Items.ARROW) : arrow;
    }

    // ---- the catch

    /** A moment of going after it on the wing, this many seconds into the tick, {@code low} being where its core is as it stands. Its jaws are to be where it is. */
    boolean takes(FlightSim sim, double late, double low, double dt) {
        Vec3 going = prize.getDeltaMovement(), at = prize.position().add(going.scale(late * 20));
        if (going.y > 0) {
            sim.most = 24;
            sim.step(under(sim, Vec.of(at.x + going.x * 14, at.y + 2, at.z + going.z * 14)), dt);
            return false;
        }
        if (!FlightCatch.chase(sim, core(Vec.of(at.x, at.y, at.z), sim.axes(), mob.kind(), mob.getScale()), Vec.of(going.x * 20, going.y * 20, going.z * 20), low, FlightCatch.PATIENCE, dt)) return false;
        takes();
        return true;
    }
    /** While that still rises it goes up with it, to where it will turn. */
    static FlightInput under(FlightSim sim, double[] to) {
        double dx = to[0] - sim.p[0], dz = to[2] - sim.p[2];
        return new FlightInput(Math.atan2(-dx, -dz), .5, true, false, false, false, 0, Vec.clamp((to[1] - sim.p[1]) / 3, .2, 1.5));
    }
    /** Where its core is when its jaws are there. */
    static double[] core(double[] at, double[][] axes, WyvernSpecies kind, double size) {
        return Vec.mad(Vec.mad(at, axes[2], -(kind.neckAhead() + kind.reach()) * size), axes[1], -kind.neckUp(true) * size);
    }
    private void takes() {
        ItemStack stack = stack();
        prize.discard();
        prize = null;
        kept = gives ? stack : ItemStack.EMPTY;
        mob.holds(stack);
        mob.playSound(mob.voice().bite(), .8F, mob.voice().pitch());
        phase = Phase.BRINGS;
        left = BRINGS;
    }

    // ---- on its feet

    /** Null when it is not at it. */
    Step step() {
        Player owner = owner();
        if (phase == Phase.NONE || owner == null) return null;
        WyvernOnFoot ground = mob.ground();
        double size = mob.getScale(), yaw = ground.bearing(owner.position()), away = Roaming.apart(mob.position(), owner.position());
        switch (phase) {
            case COMES -> {
                double[] look = Vec.heading(Vec.fromGameYaw(owner.getYRot()), 0);
                double off = 4 + 2.2 * size;
                Vec3 before = owner.position().add(look[0] * off, 0, look[2] * off);
                if (Roaming.apart(mob.position(), before) > 3 && !mob.horizontalCollision) return mob.goes(before, away > 12 ? RUN * .7 : WALK * 1.3);
                invites();
                return Step.face(yaw);
            }
            case INVITES -> {
                if (!bowed && Math.abs(Vec.wrap(yaw - ground.yaw)) < .35) bowed = ground.show("greet_bow");
                return Step.face(yaw);
            }
            case PICKS -> {
                double far = Roaming.apart(mob.position(), prize.position());
                if (far < 4.4 * size && Math.abs(prize.getY() - mob.getY()) < 4) takes();
                else if (far > 24 && mob.canTakeWing()) return new Step(ground.yaw, 0, false, true, false, false, false);
                else return mob.goes(prize.position(), far > 9 ? RUN * .7 : WALK * 1.3);
                return Step.stand(ground.yaw);
            }
            case BRINGS -> {
                if (away > 2 + 3 * size) return away > 30 && mob.canTakeWing() ? new Step(ground.yaw, 0, false, true, false, false, false) : mob.goes(owner.position(), away > 12 ? RUN * .7 : WALK * 1.3);
                handsBack(true);
                mob.felt(Scale.PLAY, .8);
                mob.lives(CreatureBond.Experience.PLAY, .5); // it is thrown more than once
                mob.felt(Scale.COMPANIONSHIP, .5);
                if (--throwsLeft > 0) invites();
                else {
                    over();
                    mob.voice().say(WyvernVoice.TRILL);
                }
                return Step.face(yaw);
            }
            default -> { return Step.face(yaw); }
        }
    }

    // ---- the end of it

    /** This time is over, and it is a while until the next. */
    private void over() {
        phase = Phase.NONE;
        prize = null;
        next = (int) (every(play()) * 1200 * (.85 + .3 * mob.getRandom().nextDouble()));
        if (kept.isEmpty()) mob.holds(ItemStack.EMPTY);
    }
    /** Something else is asked of it. What it has of theirs it lets go of by them as soon as there is a place for it. */
    void stop() {
        if (phase == Phase.NONE) return;
        if (prize instanceof ItemEntity item && !item.isRemoved()) item.setPickUpDelay(0);
        over();
        if (!kept.isEmpty()) handsBack(false);
    }
    /** At its owner's feet, or else where it stands itself, and never where it would be lost: false, and it keeps it a while longer. {@code now}: however they stand. */
    private boolean handsBack(boolean now) {
        if (kept.isEmpty()) {
            mob.holds(ItemStack.EMPTY);
            return true;
        }
        Player owner = owner();
        Vec3 at = owner != null && !owner.isInLava() && (now || owner.onGround()) && mob.distanceToSqr(owner) < 64 * 64 ? owner.position()
                : !mob.flying() && mob.onGround() && !mob.isInLava() ? mob.position() : null;
        if (at == null) return false;
        lays(at);
        return true;
    }
    private void lays(Vec3 at) {
        ItemEntity item = new ItemEntity(mob.level(), at.x, at.y + .3, at.z, kept, 0, .1, 0);
        item.setTarget(mob.getOwnerUUID());
        item.setNoPickUpDelay();
        mob.level().addFreshEntity(item);
        kept = ItemStack.EMPTY;
        mob.holds(ItemStack.EMPTY);
    }
    /** It is dead: whatever it had goes to its owner, wherever in this world they are, or falls where it did. */
    void dies() {
        phase = Phase.NONE;
        if (kept.isEmpty()) return;
        if (owner() != null && owner().getInventory().add(kept)) kept = ItemStack.EMPTY;
        else lays(owner() != null ? owner().position() : mob.position());
    }

    void save(CompoundTag tag) {
        if (next >= 0) tag.putInt("WyvernFetches", next);
        if (!kept.isEmpty()) tag.put("WyvernHolds", kept.save(mob.registryAccess()));
    }
    void load(CompoundTag tag) {
        next = tag.contains("WyvernFetches", 99) ? Math.clamp(tag.getInt("WyvernFetches"), 0, 45 * 1200) : -1;
        kept = ItemStack.parseOptional(mob.registryAccess(), tag.getCompound("WyvernHolds"));
        mob.holds(kept);
    }
}
