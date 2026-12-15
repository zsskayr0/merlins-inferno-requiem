package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What a wild Hyde does when nothing is after it: rest at the den, walk its ground, go home, keep to its mother, grow
 * up and leave. Threats, hunting and fighting stay in HydeBehaviour, which calls {@link #idle()} only when it has
 * nothing more pressing; this class never overrides an encounter. Phases last minutes, not ticks, so the animal does
 * not flicker between moods, and nothing here searches the world beyond a short entity query twice a second.
 */
public final class HydeWildLife {
    public enum Activity { REST, EXPLORE, RETURN, FOLLOW_MOTHER, SEEK_MOTHER, DISPERSE, ROAM;
        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    public interface Host {
        boolean young();
    }

    private final HydeEntity mob;
    private final HydeEffort effort;
    private final Host host;
    private Activity activity = Activity.REST;
    private int timer = 200, settle, pause;
    private BlockPos range;
    private int chase, burst, burstRest;
    private long nextClaim;
    private HydeEntity mother;
    private List<HydeEntity> cubs = List.of();
    private int lookup;
    private UUID threat;
    private long threatUntil;

    public HydeWildLife(HydeEntity mob, HydeEffort effort, Host host) {
        this.mob = mob;
        this.effort = effort;
        this.host = host;
    }

    public HydeHabitat habitat() { return HydeHabitat.of(mob.level().dimension()); }
    public Activity activity() { return activity; }
    private long now() { return mob.level().getGameTime(); }

    public BlockPos home() {
        BlockPos anchor = mob.kin().anchor();
        if (anchor != null) return anchor;
        if (range == null) range = mob.blockPosition();
        return range;
    }

    /** How far from home a wild Hyde will fight or hunt before it lets go. */
    public int leash() { return mob.kin().resident() ? mob.kin().radius() + 10 : 28; }

    /** Settled animals notice less: a lying Hyde lets one come closer before it looks up. */
    public float perception() { return activity == Activity.REST && settle > 500 ? .55F : activity == Activity.REST && settle > 80 ? .8F : 1; }

    // ---- life, every tick while wild

    public void tick() {
        var kin = mob.kin();
        // Growing up is the age's business (HydeAge): the entity calls grownUp() when it becomes a young adult.
        if (host.young()) kin.grow();
        if (kin.gestation() > 0) {
            kin.gestation(kin.gestation() - 1);
            if (kin.gestation() == 0) HydeEcology.birth(mob);
        } else if (mob.tickCount % 1200 == 600) HydeEcology.considerConceiving(mob);
        if (mob.tickCount % 100 == 0) HydeEcology.report(mob);
        if (!kin.resident() && !host.young() && now() >= nextClaim) {
            nextClaim = now() + 400 + mob.getRandom().nextInt(200);
            if (HydeEcology.claimMate(mob) || HydeEcology.claimVacant(mob)) activity = Activity.RETURN;
        }
        if (burstRest > 0) burstRest--;
        if (burst > 0) burst--;
        if (++lookup >= 20) {
            lookup = 0;
            mother = findMother();
            cubs = kin.role() == Role.MOTHER || kin.role() == Role.MATE ? findCubs() : List.of();
        }
    }

    /** Grown. A cub leaves for a range of its own, far enough not to share its mother's ground; a lone youngster stays. */
    public void grownUp() {
        if (!HydeEcology.matured(mob)) return;
        double angle = mob.getRandom().nextDouble() * Math.PI * 2;
        int distance = 48 + mob.getRandom().nextInt(33);
        range = mob.blockPosition().offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
        activity = Activity.DISPERSE;
        settle = 0;
    }

    // ---- family

    private HydeEntity findMother() {
        UUID id = mob.kin().mother();
        if (id == null || !host.young() || !(mob.level() instanceof ServerLevel level)) return null;
        return level.getEntity(id) instanceof HydeEntity m && m.isAlive() && !m.owned() && m.distanceToSqr(mob) < 48 * 48 ? m : null;
    }

    private List<HydeEntity> findCubs() {
        return mob.level().getEntitiesOfClass(HydeEntity.class, mob.getBoundingBox().inflate(24, 8, 24),
                h -> h != mob && h.isAlive() && !h.owned() && mob.getUUID().equals(h.kin().mother()) && h.young());
    }

    public HydeEntity mother() { return mother; }
    public List<HydeEntity> cubs() { return cubs; }

    /** A cub in trouble calls its mother: she remembers the culprit for half a minute. */
    public void alarm(LivingEntity culprit) {
        if (culprit == null) return;
        threat = culprit.getUUID();
        threatUntil = now() + 600;
        activity = Activity.RETURN;
        settle = 0;
    }

    /**
     * Whoever she is guarding against, if they are still close: anyone who hurt or challenged a cub, or a player who walks
     * up to one of her cubs. Players are only judged by distance once she has seen them.
     */
    public LivingEntity familyThreat() {
        if (cubs.isEmpty() || !(mob.level() instanceof ServerLevel level)) return null;
        if (threat != null && now() < threatUntil) {
            if (level.getEntity(threat) instanceof LivingEntity t && t.isAlive() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()))
                    && t.distanceToSqr(mob) < 30 * 30) return t;
            threat = null;
        }
        for (HydeEntity cub : cubs) {
            LivingEntity hurt = cub.getLastHurtByMob();
            if (hurt != null && hurt.isAlive() && cub.tickCount - cub.getLastHurtByMobTimestamp() < 100) return hurt;
            Player near = level.getNearestPlayer(cub.getX(), cub.getY(), cub.getZ(), 7, true);
            if (near != null && !near.isCreative() && !near.isSpectator() && mob.hasLineOfSight(near)) return near;
        }
        return null;
    }

    // ---- appetite

    /** Hunger is the Hyde's own (HydeVitals); hunting itself is HydeForaging. */
    public boolean hungry() { return !host.young() && mob.vitals().hungry(); }

    /** Fed after a hunt: home again if the chase took it away, otherwise on with what it was doing. */
    public void afterMeal() {
        chase = 0;
        burst = 0;
        if (horizontal(home()) > 6 * 6) {
            activity = Activity.RETURN;
            settle = 0;
        }
    }

    /**
     * One more tick of the chase; false once it has gone on too long and the Hyde gives up for a while. Persistence is
     * the personality's: an aggressive one keeps at it half again as long, a cautious one lets go sooner.
     */
    public boolean chasing(double persistence) {
        if (++chase <= habitat().chaseTicks() * persistence) return true;
        mob.kin().satedUntil(now() + 1200);
        chase = 0;
        burst = 0;
        return false;
    }

    public void lostQuarry() { chase = 0; burst = 0; }

    /** A short sprint at prey that is getting away, paid for out of the same reserve as under a rider. */
    public double chaseSpeed(double distance) {
        if (burst == 0 && burstRest == 0 && distance > 9 && distance < 22 && mob.onGround()
                && dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.charges(mob.ageTicks()) && effort.reserve() > effort.capacity() / 2 && effort.spend(effort.chargeCost())) {
            burst = 30;
            burstRest = 200;
        }
        return burst > 0 ? 2.1 : distance > 6 ? 1.45 : 1.15;
    }

    public boolean bursting() { return burst > 0; }

    // ---- quiet life

    public void idle() {
        var nav = mob.getNavigation();
        HydeEntity m = mother;
        if (host.young() && m != null && activity != Activity.DISPERSE) { followMother(m); return; }
        BlockPos home = home();
        double away = Math.sqrt(horizontal(home));
        if (activity == Activity.DISPERSE) {
            if (away < 6) { activity = Activity.ROAM; timer = 600; }
            else { travel(home, .9); return; }
        }
        if (away > leash()) {
            if (mob.kin().resident() || activity == Activity.RETURN) { activity = Activity.RETURN; travel(home, 1.0); return; }
            // A wanderer drifts: where it is becomes its range.
            range = mob.blockPosition();
            home = range;
        }
        if (activity == Activity.RETURN) {
            if (away > 3.5) { travel(home, 1.0); return; }
            phase(Activity.REST);
        }
        if (--timer <= 0) phase(activity == Activity.REST ? (mob.kin().resident() ? Activity.EXPLORE : Activity.ROAM) : Activity.REST);
        if (activity == Activity.REST) rest(home);
        else explore(home);
        if (nav.isDone() && activity != Activity.REST) settle = 0;
    }

    private void phase(Activity next) {
        activity = next;
        settle = 0;
        pause = 20;
        boolean family = !cubs.isEmpty();
        var r = mob.getRandom();
        // A curious one is up and about for longer and lies down for less; a calm one the other way round.
        double roam = mob.personality().roam;
        timer = switch (next) {
            case REST -> (int)((family ? 2400 + r.nextInt(2400) : 1200 + r.nextInt(2400)) / roam);
            case EXPLORE, ROAM -> (int)((family ? 400 + r.nextInt(500) : host.young() ? 300 + r.nextInt(300) : 600 + r.nextInt(1200)) * roam);
            default -> 200;
        };
    }

    private double horizontal(BlockPos p) {
        double dx = p.getX() + .5 - mob.getX(), dz = p.getZ() + .5 - mob.getZ();
        return dx * dx + dz * dz;
    }

    private void travel(BlockPos target, double speed) {
        var nav = mob.getNavigation();
        if (nav.isDone() || mob.tickCount % 20 == 0) nav.moveTo(target.getX() + .5, target.getY(), target.getZ() + .5, speed);
        settle = 0;
    }

    /** Residents sleep in the den; wanderers lie down wherever the walk ended. */
    private void rest(BlockPos home) {
        BlockPos bed = mob.kin().resident() && !"range".equals(mob.kin().site()) ? home : null;
        if (bed != null && horizontal(bed) > 2.5 * 2.5) {
            travel(bed, .6);
            return;
        }
        mob.getNavigation().stop();
        settle++;
        if (settle % 160 == 0 && mob.getRandom().nextInt(3) == 0) {
            // Now and then it lifts its head and looks around before settling again.
            mob.getLookControl().setLookAt(mob.getX() + mob.getRandom().nextGaussian() * 6, mob.getEyeY(),
                    mob.getZ() + mob.getRandom().nextGaussian() * 6);
        }
    }

    private void explore(BlockPos home) {
        var nav = mob.getNavigation();
        if (!nav.isDone()) return;
        if (pause-- > 0) {
            if (pause % 30 == 0) mob.getLookControl().setLookAt(mob.getX() + mob.getRandom().nextGaussian() * 5,
                    mob.getY() + .5, mob.getZ() + mob.getRandom().nextGaussian() * 5);
            return;
        }
        int radius = host.young() ? 10 : mob.kin().resident() ? mob.kin().radius() : 24;
        Vec3 point = null;
        for (int i = 0; i < 4 && point == null; i++) {
            Vec3 p = LandRandomPos.getPos(mob, 12, 5);
            if (p != null && p.distanceToSqr(Vec3.atBottomCenterOf(home)) <= radius * radius) point = p;
        }
        if (point == null) point = LandRandomPos.getPosTowards(mob, 10, 5, Vec3.atBottomCenterOf(home));
        if (point != null) nav.moveTo(point.x, point.y, point.z, activity == Activity.ROAM ? .6 : .5);
        pause = (int)((40 + mob.getRandom().nextInt(120)) / mob.personality().roam);
        if (activity == Activity.ROAM && !mob.kin().resident() && mob.getRandom().nextInt(6) == 0) range = mob.blockPosition();
    }

    private void followMother(HydeEntity m) {
        activity = Activity.FOLLOW_MOTHER;
        double d = mob.distanceTo(m);
        var nav = mob.getNavigation();
        if (d > 5) {
            if (nav.isDone() || mob.tickCount % 15 == 0) nav.moveTo(m, d > 14 ? 1.2 : .75);
            settle = 0;
            return;
        }
        var pose = m.movementState();
        if (pose == HydeMovementState.SIT || pose == HydeMovementState.LIE) {
            nav.stop();
            settle = Math.max(settle + 1, pose == HydeMovementState.LIE ? 501 : 81);
            return;
        }
        settle = 0;
        if (nav.isDone() && mob.getRandom().nextInt(80) == 0) {
            Vec3 p = LandRandomPos.getPosTowards(mob, 4, 2, m.position());
            if (p != null) nav.moveTo(p.x, p.y, p.z, .5);
        }
    }

    /** A youngster that has seen a stranger runs to its mother instead of standing its ground. */
    public boolean seekMother(LivingEntity stranger) {
        HydeEntity m = mother;
        if (m == null || !host.young()) return false;
        activity = Activity.SEEK_MOTHER;
        settle = 0;
        m.wildAlarm(stranger);
        if (mob.distanceToSqr(m) > 9) {
            if (mob.getNavigation().isDone() || mob.tickCount % 10 == 0) mob.getNavigation().moveTo(m, 1.3);
        } else {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(stranger, 30, 30);
        }
        return true;
    }

    /** Lying and sitting come from the rest phase; anything that moves the animal stands it up again. */
    public HydeMovementState pose(HydeMovementState state) {
        if (state != HydeMovementState.IDLE || !mob.onGround() || mob.isInWater() || mob.hurtTime > 0
                || !mob.getNavigation().isDone()) {
            if (state != HydeMovementState.IDLE) settle = Math.min(settle, 0);
            return state;
        }
        boolean resting = activity == Activity.REST || activity == Activity.FOLLOW_MOTHER;
        if (!resting) return state;
        if (settle > 500) return HydeMovementState.LIE;
        if (settle > 80) return HydeMovementState.SIT;
        return state;
    }

    /** Interrupt rest: something is going on. */
    public void rouse() { settle = 0; }

    /** The intruder has gone: straight back to sitting, without the usual wait. */
    public void unwind() { settle = Math.max(settle, 81); }

    /** Above it and reachable by climbing: home, when it is on its way there. */
    public Vec3 climbGoal() {
        if (activity != Activity.RETURN && activity != Activity.DISPERSE) return null;
        BlockPos home = home();
        if (home.getY() - mob.getY() < 2.5 || horizontal(home) > 24 * 24) return null;
        return Vec3.atBottomCenterOf(home);
    }

    /** Well below and some way off: home again, reached faster by gliding down to it. */
    public Vec3 glideGoal() {
        if (activity != Activity.RETURN && activity != Activity.DISPERSE) return null;
        BlockPos home = home();
        if (mob.getY() - home.getY() < 4 || horizontal(home) < 8 * 8) return null;
        return Vec3.atBottomCenterOf(home);
    }

    public String describe() {
        var kin = mob.kin();
        return activity.id() + " " + kin.role().id() + (host.young() ? String.format(Locale.ROOT, " age=%.1fd", mob.ageDays()) : "")
                + (kin.gestation() > 0 ? " gestation=" + kin.gestation() : "") + (hungry() ? " hungry" : "")
                + (cubs.isEmpty() ? "" : " cubs=" + cubs.size());
    }

}
