package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.pathfinder.Path;

/**
 * Hunger-driven foraging, wild or tame: meat already on the ground first, then prey from the {@code hyde_prey} tag,
 * killed with the Hyde's ordinary bite and chase ({@link Host#attack}) and eaten from what it drops. Nothing is fed in the
 * abstract: hunger only rises when a piece is taken off the ground. It starts below 40 hunger and ends at 70 or more; a
 * piece that carries it past 70 is eaten whole.
 *
 * <p>Searches run every second or so, never every tick, and a path is only asked for the few best candidates. What
 * could not be reached is left alone for half a minute, and a hunt that came to nothing makes it wait before the next,
 * so it does not flick between targets.</p>
 */
public final class HydeForaging {
    /** The world the forager works in: its ground, how it fights and when it is done. */
    public interface Host {
        /** Approach and bite, the Hyde's usual fight. */
        void attack(LivingEntity target, boolean strike);
        /** Centre of the ground it may forage on, and how far from it. */
        BlockPos range();
        int leash();
        /** Ticks of chase before an ordinary Hyde gives up; the personality scales it. */
        int chaseTicks();
        /** The kill ended or failed: forget any burst of speed. */
        default void chaseOver() {}
        /** Fed: go back to whatever it did before. */
        default void done() {}
    }

    public static final double FOOD_RANGE = 12, PREY_RANGE = 16;
    public static final int EAT_TICKS = 30, REFUSE_TICKS = 600, FAILED_WAIT = 300, AFTER_KILL = 60;
    /** Prey worth: favourites, the rest of the tag, small game. */
    public static final double FAVOURED = 10, ORDINARY = 7, MINOR = 4;

    private final HydeEntity mob;
    private final HydeVitals vitals;
    private final HydeEffort effort;
    private boolean active;
    private ItemEntity food;
    private LivingEntity game;
    private BlockPos killSite;
    private int eat, chase, search, wait, afterKill;
    private final Map<UUID, Long> refused = new HashMap<>();
    private String phase = "none";

    public HydeForaging(HydeEntity mob, HydeVitals vitals, HydeEffort effort) {
        this.mob = mob;
        this.vitals = vitals;
        this.effort = effort;
    }

    public boolean active() { return active; }
    public boolean eating() { return eat > 0; }
    public String phase() { return active ? phase : "none"; }
    public LivingEntity game() { return game; }
    public ItemEntity food() { return food; }

    /** Hurt, threatened or called away: drop what it was after, keep the wish to eat. */
    public void interrupt() {
        if (game != null) refused.put(game.getUUID(), now() + REFUSE_TICKS / 4);
        food = null;
        game = null;
        eat = chase = afterKill = 0;
        killSite = null;
        phase = "interrupted";
    }

    /** An order, a rider or the switch: stop entirely. */
    public void cancel() {
        interrupt();
        active = false;
        wait = 0;
    }

    private long now() { return mob.level().getGameTime(); }

    /** One tick. True while foraging has the Hyde this tick; false hands it back to whatever comes next. */
    public boolean tick(boolean strike, Host host) {
        if (!active) {
            if (!vitals.hungry() || mob.young() || wait > 0 && --wait > 0) return false;
            active = true;
            search = 0;
        }
        if (vitals.sated()) {
            finish(host);
            return false;
        }
        if (wait > 0) {
            wait--;
            return false;
        }
        if (effort.tired() || mob.getHealth() < mob.getMaxHealth() * mob.mixed(p -> p.retreatBelow)) {
            phase = "resting";
            return false;
        }
        if (food != null) {
            if (edible(food, host)) return approachAndEat(host);
            food = null;
            eat = 0;
        }
        if (game != null) {
            if (!game.isAlive()) {
                if (game.getLastHurtByMob() == mob || game.getKillCredit() == mob) {
                    killSite = game.blockPosition();
                    afterKill = AFTER_KILL;
                    mob.felt(Scale.AGGRESSION, .4);
                    mob.felt(Scale.COURAGE, .15);
                }
                game = null;
                chase = 0;
                search = 0;
                host.chaseOver();
            } else if (++chase > host.chaseTicks() * mob.mixed(p -> p.pursuit)
                    || mob.distanceToSqr(game) > giveUp() * giveUp()
                    || !host.range().closerThan(game.blockPosition(), host.leash() + 6)) {
                refused.put(game.getUUID(), now() + REFUSE_TICKS);
                game = null;
                chase = 0;
                host.chaseOver();
                failed();
                return false;
            } else {
                phase = "hunt";
                host.attack(game, strike);
                return true;
            }
        }
        if (afterKill > 0) afterKill--;
        // In the air (a leap, a fall, the moment it is set down) no path can be laid; looking then would only write
        // off what lies in reach.
        if (search-- <= 0 && (mob.onGround() || mob.isInFluidType())) {
            // An aggressive one sizes up the field twice as often.
            search = (int)Math.round(mob.mixed(p -> p == Personality.AGGRESSIVE ? 10 : 20));
            prune();
            food = findFood(host);
            if (food == null && afterKill == 0) game = findGame(host);
            if (food == null && game == null && afterKill == 0) {
                failed();
                return false;
            }
        }
        if (food != null) return approachAndEat(host);
        if (game != null) {
            phase = "hunt";
            host.attack(game, strike);
            return true;
        }
        if (afterKill > 0 && killSite != null) {
            // The meat falls where the kill did: wait there for it.
            phase = "kill_site";
            if (mob.getNavigation().isDone() && !killSite.closerToCenterThan(mob.position(), 3))
                mob.getNavigation().moveTo(killSite.getX() + .5, killSite.getY(), killSite.getZ() + .5, .7);
            return true;
        }
        return false;
    }

    private double giveUp() { return PREY_RANGE * 1.5 * mob.mixed(p -> p.pursuit); }

    private void failed() {
        phase = "waiting";
        wait = FAILED_WAIT;
        afterKill = 0;
        killSite = null;
    }

    private void finish(Host host) {
        boolean was = active;
        active = false;
        food = null;
        game = null;
        eat = chase = afterKill = 0;
        killSite = null;
        phase = "sated";
        mob.getNavigation().stop();
        if (was) host.done();
    }

    // ---- eating

    private boolean approachAndEat(Host host) {
        phase = "eat";
        double reach = mob.getBbWidth() * .5 + 1.4;
        if (mob.distanceToSqr(food) > reach * reach) {
            eat = 0;
            if (mob.getNavigation().isDone() || mob.tickCount % 10 == 0)
                mob.getNavigation().moveTo(food.getX(), food.getY(), food.getZ(), .7);
            return true;
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(food.getX(), food.getY(), food.getZ(), 30, 30);
        if (food.hasPickUpDelay()) return true; // still falling: it waits over it
        if (++eat % 10 == 0 && mob.level() instanceof ServerLevel server)
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.getItem()), food.getX(), food.getY() + .15,
                    food.getZ(), 4, .12, .05, .12, .04);
        if (eat < EAT_TICKS) return true;
        eat = 0;
        consume(food);
        if (vitals.sated()) {
            finish(host);
            return false;
        }
        return true;
    }

    /**
     * Takes one piece off the ground. The server runs one entity at a time, so of two Hydes at the same piece only the
     * first gets it; the other finds the stack smaller or gone and looks again.
     */
    public boolean consume(ItemEntity item) {
        if (item.isRemoved() || !item.isAlive()) return false;
        ItemStack stack = item.getItem();
        int points = HydeDiet.hunger(stack);
        if (points <= 0 || stack.isEmpty()) return false;
        ItemStack rest = stack.copy();
        rest.shrink(1);
        if (rest.isEmpty()) item.discard();
        else item.setItem(rest);
        mob.company.ate();
        vitals.feed(points);
        mob.heal(HydeBehaviour.forageHealing(points));
        mob.drinking().ate();
        mob.show(HydeLife.Event.ATE);
        mob.playSound(SoundEvents.GENERIC_EAT, 1, mob.getVoicePitch() * .8F);
        return true;
    }

    // ---- finding

    /** Meat on its ground that nobody else has a claim on: not another player's throw, not someone's reserved drop. */
    private boolean edible(ItemEntity item, Host host) {
        if (!item.isAlive() || item.isRemoved() || HydeDiet.hunger(item.getItem()) <= 0) return false;
        if (refused.containsKey(item.getUUID())) return false;
        UUID owner = mob.getOwnerUUID();
        UUID reserved = item.getTarget();
        if (reserved != null && !reserved.equals(owner)) return false;
        Entity thrower = item.getOwner();
        if (thrower instanceof Player p && !p.getUUID().equals(owner)) return false;
        return host.range().closerThan(item.blockPosition(), host.leash() + 4);
    }

    private ItemEntity findFood(Host host) {
        List<ItemEntity> found = mob.level().getEntitiesOfClass(ItemEntity.class,
                mob.getBoundingBox().inflate(FOOD_RANGE, 4, FOOD_RANGE), item -> edible(item, host));
        // Most food for the walk, so the pork lying three blocks further on beats the rotten flesh at its feet.
        found.sort(Comparator.comparingDouble(item -> -HydeDiet.hunger(item.getItem()) / (mob.distanceTo(item) + 3)));
        for (int i = 0; i < Math.min(3, found.size()); i++) {
            ItemEntity item = found.get(i);
            if (reachable(item)) return item;
            refused.put(item.getUUID(), now() + REFUSE_TICKS);
        }
        return null;
    }

    private LivingEntity findGame(Host host) {
        List<LivingEntity> found = mob.level().getEntitiesOfClass(LivingEntity.class,
                mob.getBoundingBox().inflate(PREY_RANGE, 6, PREY_RANGE),
                target -> prey(target) && !refused.containsKey(target.getUUID()) && mob.canAttack(target)
                        && host.range().closerThan(target.blockPosition(), host.leash()) && mob.hasLineOfSight(target));
        found.sort(Comparator.comparingDouble(target -> -score(target)));
        for (int i = 0; i < Math.min(3, found.size()); i++) {
            LivingEntity target = found.get(i);
            if (score(target) <= 0) break;
            if (reachable(target)) {
                chase = 0;
                return target;
            }
            refused.put(target.getUUID(), now() + REFUSE_TICKS);
        }
        return null;
    }

    private boolean reachable(Entity target) {
        double reach = mob.getBbWidth() * .5 + 1.6;
        if (mob.distanceToSqr(target) <= reach * reach) return true;
        Path path = mob.getNavigation().createPath(target, 1);
        if (path == null) return false;
        if (path.canReach()) return true;
        // A body this wide often stops a node short of the goal: close enough to bite or eat is close enough.
        var end = path.getEndNode();
        return end != null && target.position().distanceToSqr(end.x + .5, end.y, end.z + .5) <= (reach + 1) * (reach + 1);
    }

    /**
     * Game it may take: in the prey tag, grown (young animals drop no meat), and nobody's: no name, no lead, no owner, no
     * other Hyde, never a player, villager or boss.
     */
    public static boolean prey(LivingEntity target) {
        if (!target.isAlive() || target.isInvulnerable() || !target.getType().is(ModTags.EntityTypes.HYDE_PREY)) return false;
        if (target instanceof Player || target instanceof Npc || target instanceof HydeEntity || target instanceof ArmorStand) return false;
        if (target.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return false;
        if (target.isBaby() || target.hasCustomName()) return false;
        if (target instanceof Mob m && m.isLeashed()) return false;
        if (target instanceof TamableAnimal t && t.isTame()) return false;
        return !(target instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
    }

    /** Pork and hoglin above all, cows and sheep next, small game last. */
    public static double worth(LivingEntity target) {
        if (target.getType().is(ModTags.EntityTypes.HYDE_PREY_FAVOURED)) return FAVOURED;
        if (target.getType().is(ModTags.EntityTypes.HYDE_PREY_MINOR)) return MINOR;
        return ORDINARY;
    }

    /**
     * How much the forager wants this one now. Prey that fights back is weighed by temperament and condition: a bold
     * Hyde goes for a hoglin, a cautious one picks something that will not, and nobody hurt or barely grown takes it on.
     */
    double score(LivingEntity target) {
        return score(worth(target), mob.distanceTo(target), target instanceof Enemy, mob.mixed(HydeForaging::risk),
                mob.getHealth() / mob.getMaxHealth(), mob.ageStage() == HydeAge.Stage.YOUNG_ADULT);
    }

    public static double score(double worth, double distance, boolean dangerous, Personality personality,
                               double health, boolean barelyGrown) {
        return score(worth, distance, dangerous, risk(personality), health, barelyGrown);
    }
    /** How gladly it goes for something that bites back. */
    private static double risk(Personality personality) {
        return switch (personality) {
            case BOLD -> 1.2;
            case AGGRESSIVE -> 1.0;
            case CURIOUS -> .8;
            case CALM -> .6;
            case CAUTIOUS -> .25;
        };
    }
    static double score(double worth, double distance, boolean dangerous, double dares, double health, boolean barelyGrown) {
        double risk = 1;
        if (dangerous) {
            risk = dares;
            if (health < .5) risk *= .4;
            if (barelyGrown) risk *= .7;
        }
        return worth * risk / (distance + 6);
    }

    private void prune() {
        long now = now();
        refused.values().removeIf(until -> until <= now);
    }
}
