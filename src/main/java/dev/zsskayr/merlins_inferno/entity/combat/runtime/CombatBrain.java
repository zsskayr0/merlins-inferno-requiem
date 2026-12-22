package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.CombatClock;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Contacts;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Director;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Frame;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.HitLedger;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Link;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Poise;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Pressure;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Retribution;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.RootMotion;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.TargetRead;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.ThreatTable;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;

/**
 * The fight, on the server. One goal owns the body: between moves it lets the boss's {@link CombatRules} position it and
 * asks the {@link Director} what to open with; during a move it walks the {@link MoveDef}'s timeline tick by tick -
 * turning until the lock, carrying the body, opening the windows that hurt, taking links, and always playing the
 * recovery to its end.
 * <p>
 * Promises it keeps for every boss built on it: nothing hurts before its lock, an aim never moves after it, a blow
 * needs a clear line to its victim, nobody is struck twice by one swing or inside their hurt immunity, a chain is no
 * longer than the phase allows and is always followed by a breather, and time held (a paralysis, a debug pause) is held
 * for both sides.
 */
public final class CombatBrain extends Goal {
    /** How long a paralysis holds an anticipation, what it costs an armoured blow, and how soon it can do so again. */
    public static final int FREEZE_TICKS = 8, FREEZE_GAP = 60;
    public static final double FREEZE_POISE = 15;
    private static final int PROBE_EVERY = 4;

    private final Mob boss;
    private final CombatHost host;
    private final CombatRules rules;
    private final MoveSet moves;
    private final CombatSync sync;
    private final RandomGenerator random;

    private final Director director = new Director();
    private final Pressure pressure = new Pressure();
    private final Poise poise = new Poise();
    private final Retribution retribution = new Retribution();
    private final HitLedger ledger = new HitLedger();
    private final ThreatTable threat = new ThreatTable();
    private final TargetRead read = new TargetRead();
    private final CombatClock clock = new CombatClock();
    private final CombatDebug debug = new CombatDebug();

    // The move under way.
    @Nullable
    private MoveDef move;
    private int tick, side = 1, chainDashes, serial;
    private boolean locked, hit, crashed, arrived, aborted, chainStruck;
    private float lockYaw;
    private double roll, dashLeft, dashStride;
    private final Vec3[] aims = new Vec3[3];
    private Volume[] volumes = {};
    @Nullable
    private Vec3 dashDir, dashFrom;

    // Standing state.
    private boolean air, staggerPending;
    private int phase = 1, freeze;
    private long freezeImmuneUntil = Long.MIN_VALUE, holdUntil = Long.MIN_VALUE, rangedUntil = Long.MIN_VALUE;
    @Nullable
    private String pendingPhaseMove, forced;

    // What the world allows, looked at every few ticks.
    private long probedAt = Long.MIN_VALUE;
    private boolean corridor, sky, leftFree, rightFree, backFree;
    private int crowd;

    public CombatBrain(Mob boss, CombatRules rules) {
        this.boss = boss;
        this.host = (CombatHost) boss;
        this.rules = rules;
        this.moves = rules.moves();
        this.sync = host.combatSync();
        this.random = () -> boss.getRandom().nextLong();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    // --- the goal ---

    @Override
    public boolean canUse() {
        return boss.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return boss.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        cancel();
    }

    @Override
    public void tick() {
        if (!(boss.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        threat.tick();
        poise.tick(now);
        if (debug.frozen()) {
            if (move != null) hold();
            halt();
            return;
        }
        LivingEntity target = target();
        boss.setAggressive(target != null || move != null);
        updatePhase();
        boolean open = move == null || !move.armoured(tick);
        if (open && poise.claimBanked()) staggerPending = true;
        if (staggerPending && open) {
            staggerPending = false;
            stagger(level, now);
            return;
        }
        if (move != null) {
            if (freeze > 0 || rules.held(boss)) {
                if (freeze > 0) freeze--;
                hold();
                halt();
            } else {
                step(level, target, now, clock.elapsed(now));
            }
        } else {
            neutral(level, target, now);
        }
        if (debug.watched()) debug.status(level, statusLine(now));
    }

    private void neutral(ServerLevel level, @Nullable LivingEntity target, long now) {
        if (now < rules.introUntil(boss) || now < holdUntil) {
            halt();
            return;
        }
        if (forced != null) {
            MoveDef next = moves.find(forced);
            forced = null;
            if (next != null) {
                pressure.opened();
                begin(level, next, false, now);
                return;
            }
        }
        if (pendingPhaseMove != null) {
            MoveDef next = moves.find(pendingPhaseMove);
            pendingPhaseMove = null;
            if (next != null) {
                begin(level, next, false, now);
                return;
            }
        }
        if (target == null) {
            read.reset();
            rules.idle(this, now);
            return;
        }
        Situation situation = observe(target, now);
        if (!debug.dummy()) {
            String reaction = rules.reaction(this, situation, now);
            MoveDef answer = reaction == null ? null : moves.find(reaction);
            if (answer != null) {
                trace(level, "reaction " + answer.name);
                pressure.opened();
                begin(level, answer, false, now);
                return;
            }
            if (pressure.canDecide(now)) {
                MoveDef chosen = director.choose(moves, situation, now, random, option -> rules.weight(this, option, situation, now));
                if (debug.tracing()) trace(level, "weighed " + director.lastScores() + " -> " + chosen + " [" + rules.mind() + "]");
                if (chosen != null) {
                    pressure.opened();
                    begin(level, chosen, false, now);
                    return;
                }
            }
        }
        rules.position(this, target, situation, now);
    }

    // --- a move's timeline ---

    private void begin(ServerLevel level, MoveDef next, boolean chained, long now) {
        move = next;
        tick = 0;
        locked = hit = crashed = arrived = aborted = false;
        dashDir = dashFrom = null;
        dashLeft = dashStride = 0;
        freeze = 0;
        Arrays.fill(aims, null);
        if (!chained) {
            chainDashes = 0;
            chainStruck = false;
        }
        chainStruck |= next.is(MoveDef.Flag.OFFENSIVE);
        for (RootMotion motion : next.motions) {
            if (motion instanceof RootMotion.Dash) {
                chainDashes++;
                break;
            }
        }
        roll = boss.getRandom().nextDouble();
        LivingEntity target = target();
        side = target == null || frame().bearing(target.position()) >= 0 ? 1 : -1;
        ledger.begin(chained);
        director.started(next, now);
        clock.start(now);
        boss.getNavigation().stop();
        // Whatever the body was walking or flying towards is dropped with the path: a move carries it by itself.
        boss.getMoveControl().setWantedPosition(boss.getX(), boss.getY(), boss.getZ(), 0);
        rules.onBegin(this, next);
        volumes = new Volume[next.windows.size()];
        boolean mirror = next.is(MoveDef.Flag.SIDED) && side < 0;
        for (int i = 0; i < volumes.length; i++) {
            Volume volume = next.windows.get(i).volume();
            if (mirror && volume instanceof Volume.Sweep sweep) volume = new Volume.Sweep(sweep.track().mirrored(), sweep.radius());
            if (mirror && volume instanceof Volume.Arc arc) volume = new Volume.Arc(-arc.centreDeg(), arc.halfDeg(), arc.radius(), arc.height());
            volumes[i] = volume;
        }
        serial++;
        writeSync(true);
        trace(level, (chained ? "link " : "begin ") + next.name + " side " + side + " phase " + phase);
        step(level, target, now, 0);
    }

    private void step(ServerLevel level, @Nullable LivingEntity target, long now, int t) {
        MoveDef m = move;
        if (m == null) return;
        tick = t;
        if (target == null && !locked && t < m.lock && m.is(MoveDef.Flag.OFFENSIVE) && !debug.dummy()) {
            // Nobody left to strike and nothing committed yet: the blow is simply not thrown. (A dummy throws it
            // anyway: it is being studied, and a move asked for by hand has to play with nobody in front of it.)
            finish(level, now, false);
            return;
        }
        if (t < m.lock) {
            if (target != null) turn(target.position(), t < m.trackSlowFrom ? m.trackFast : m.trackSlow);
        } else if (!locked) {
            lock(target, m);
        }
        if (locked) setYaw(lockYaw);
        marks(target, m, t);
        carry(target, m, t);
        if (!aborted) {
            rules.onTick(this, m, t);
            if (move != m) return;
            for (int i = 0; i < m.windows.size(); i++) {
                Window window = m.windows.get(i);
                if (!window.open(t)) continue;
                if (t == window.from()) rules.onWindow(this, m, window);
                strike(level, m, window, volumes[i], t, now);
                if (move != m) return;
            }
        }
        syncAims();
        if (links(level, target, m, t, now)) return;
        if (aborted && t >= m.lock) {
            // It could not be carried out and nothing follows from that: stand down.
            finish(level, now, false);
            return;
        }
        if (t >= m.end) finish(level, now, true);
    }

    private void lock(@Nullable LivingEntity target, MoveDef m) {
        locked = true;
        lockYaw = boss.getYRot();
        Frame frame = frame();
        switch (m.aim) {
            case FACING -> {
            }
            case FORWARD -> {
                Vec3 ahead = frame.ahead(m.aimForward);
                Vec3 ground = Probes.groundBelow(boss, ahead.add(0, 1.6, 0), 5);
                aims[1] = ground != null ? ground : ahead;
            }
            case TARGET_GROUND -> {
                if (m.trailFrom < 0) aims[1] = target == null ? null : Probes.groundUnder(boss, target, 12);
                if (aims[1] == null) aborted = true;
            }
            case TARGET_BODY -> {
                if (target == null) {
                    aborted = true;
                } else {
                    // The line runs along the facing he managed to turn to - never a snap onto the target. Only its
                    // depth and its height are the target's: whoever outran the turn is already off it.
                    Vec3 to = target.getBoundingBox().getCenter().subtract(boss.position());
                    Vec3 forward = frame.forward();
                    double along = Math.max(1, to.x * forward.x + to.z * forward.z);
                    aims[1] = boss.position().add(forward.scale(along)).add(0, to.y, 0);
                }
            }
        }
        for (RootMotion motion : m.motions) {
            if (motion instanceof RootMotion.Dash dash) {
                Vec3 from = air ? boss.getBoundingBox().getCenter() : boss.position();
                Vec3 line = aims[1] != null && m.aim == MoveDef.Aim.TARGET_BODY ? aims[1].subtract(from) : frame.forward();
                if (!air) line = line.multiply(1, 0, 1);
                if (line.lengthSqr() < 1e-4) line = frame.forward();
                dashDir = line.normalize();
                double reach = aims[1] != null && m.aim == MoveDef.Aim.TARGET_BODY ? line.length() + dash.overshoot() : dash.max();
                dashLeft = Math.min(dash.max(), reach);
            } else if (motion instanceof RootMotion.Dive) {
                Vec3 from = boss.position().add(0, .5, 0);
                if (aims[1] == null || !Probes.clear(boss, from, aims[1].add(0, .6, 0)) || !rules.withinLeash(boss, aims[1])) aborted = true;
            }
        }
        rules.onLock(this, m);
        writeSync(false);
    }

    /** Marks that follow the target until the lock, and marks dropped where the target stands. */
    private void marks(@Nullable LivingEntity target, MoveDef m, int t) {
        if (target == null) return;
        if (m.trailFrom >= 0 && t >= m.trailFrom && !locked) {
            Vec3 ground = Probes.groundUnder(boss, target, 12);
            if (ground != null) {
                if (aims[1] == null) {
                    aims[1] = ground;
                } else {
                    Vec3 to = ground.subtract(aims[1]);
                    double length = to.length();
                    aims[1] = length <= m.trailSpeed ? ground : aims[1].add(to.scale(m.trailSpeed / length));
                }
            }
        }
        for (int i = 0; i < m.markTicks.length && i < aims.length; i++) {
            if (t == m.markTicks[i]) aims[i] = Probes.groundUnder(boss, target, 12);
        }
    }

    /** The move's root motion for this tick; with none, the body stands where it is. */
    private void carry(@Nullable LivingEntity target, MoveDef m, int t) {
        Vec3 velocity = Vec3.ZERO;
        for (RootMotion motion : m.motions) {
            if (!motion.runs(t)) continue;
            switch (motion) {
                case RootMotion.Step step -> {
                    Frame frame = frame();
                    double strafe = step.sided() ? step.strafe() * side : step.strafe();
                    Vec3 whole = frame.forward().scale(step.forward()).add(frame.right().scale(strafe));
                    Vec3 stride = whole.scale(1.0 / step.ticks());
                    if (step.forward() > 0 && target != null && gapTo(target) <= step.keepGap()) break;
                    if (rules.withinLeash(boss, boss.position().add(stride))) velocity = stride;
                }
                case RootMotion.Dash dash -> {
                    if (aborted || dashDir == null) break;
                    if (dashFrom != null && dashStride > 0) {
                        double moved = air ? boss.position().distanceTo(dashFrom) : boss.position().subtract(dashFrom).horizontalDistance();
                        if (moved < dashStride * .35) {
                            // Stopped short. In the air, meeting the ground is where the charge ends; a wall is a crash.
                            if (air && boss.verticalCollision && !boss.horizontalCollision) arrived = true;
                            else if (boss.horizontalCollision) crashed = true;
                            else arrived = true;
                            dashLeft = 0;
                        }
                    }
                    if (dashLeft <= 1e-3) {
                        if (!crashed) arrived = true;
                        dashFrom = null;
                        break;
                    }
                    double stride = Math.min(dash.speed(), dashLeft);
                    if (!rules.withinLeash(boss, boss.position().add(dashDir.scale(stride)))) {
                        arrived = true;
                        dashLeft = 0;
                        break;
                    }
                    dashLeft -= stride;
                    dashStride = stride;
                    dashFrom = boss.position();
                    velocity = dashDir.scale(stride);
                    if (t == dash.to() && !crashed) arrived = true;
                }
                case RootMotion.Rise rise -> {
                    if (!air) setAir(true);
                    velocity = new Vec3(0, rise.height() / rise.ticks(), 0);
                }
                case RootMotion.Dive dive -> {
                    if (aborted || aims[1] == null) break;
                    int remaining = dive.to() - t + 1;
                    velocity = aims[1].subtract(boss.position()).scale(1.0 / remaining);
                }
            }
        }
        if (air) boss.setDeltaMovement(velocity);
        else boss.setDeltaMovement(velocity.x, velocity.y > 0 ? velocity.y : boss.getDeltaMovement().y, velocity.z);
    }

    private void strike(ServerLevel level, MoveDef m, Window window, Volume volume, int t, long now) {
        Frame frame = frame();
        AABB search;
        Vec3 origin, pushFrom = boss.position();
        Predicate<AABB> touches;
        switch (volume) {
            case Volume.Sweep sweep -> {
                Vec3 a = frame.world(sweep.track().at(t - 1)), b = frame.world(sweep.track().at(t));
                search = new AABB(a, b).inflate(sweep.radius() + 1);
                touches = box -> Contacts.capsule(a, b, sweep.radius(), box);
                origin = b;
                if (debug.watched()) {
                    debug.mark(level, ParticleTypes.END_ROD, a);
                    debug.mark(level, ParticleTypes.END_ROD, b);
                }
            }
            case Volume.Arc arc -> {
                search = boss.getBoundingBox().inflate(arc.radius() + 1, 1, arc.radius() + 1);
                touches = box -> Contacts.arc(frame, arc, box);
                origin = frame.feet().add(0, Math.min(1.2, arc.height()), 0);
                if (debug.watched()) {
                    for (double deg = -arc.halfDeg(); deg <= arc.halfDeg(); deg += 15) {
                        double r = Math.toRadians(frame.yaw() + arc.centreDeg() + deg);
                        debug.mark(level, ParticleTypes.END_ROD, frame.feet().add(-Math.sin(r) * arc.radius(), .2, Math.cos(r) * arc.radius()));
                    }
                }
            }
            case Volume.Cone cone -> {
                Vec3 from = frame.world(new Vec3(0, cone.originUp(), cone.originForward()));
                Vec3 direction = m.aim == MoveDef.Aim.TARGET_BODY && aims[1] != null && aims[1].distanceToSqr(from) > .01
                        ? aims[1].subtract(from).normalize() : frame.forward();
                Vec3 tip = from.add(direction.scale(cone.length()));
                search = new AABB(from, tip).inflate(Math.tan(Math.toRadians(cone.halfDeg())) * cone.length() + 2);
                touches = box -> Contacts.cone(from, direction, cone, box);
                origin = from;
                if (debug.watched()) debug.mark(level, ParticleTypes.END_ROD, tip);
            }
            case Volume.Beam beam -> {
                Vec3 from = frame.world(new Vec3(0, beam.originUp(), beam.originForward()));
                Vec3 direction = m.aim == MoveDef.Aim.TARGET_BODY && aims[1] != null && aims[1].distanceToSqr(from) > .01
                        ? aims[1].subtract(from).normalize() : frame.forward();
                Vec3 tip = from.add(direction.scale(beam.length()));
                search = new AABB(from, tip).inflate(beam.radius() + 1);
                touches = box -> Contacts.capsule(from, tip, beam.radius(), box);
                origin = from;
                pushFrom = from;
                if (debug.watched()) debug.mark(level, ParticleTypes.END_ROD, tip);
            }
            case Volume.Disc disc -> {
                Vec3 centre = aims[disc.aim()];
                if (centre == null) return;
                search = new AABB(centre, centre).inflate(disc.radius() + 1, disc.height() + 1, disc.radius() + 1);
                touches = box -> Contacts.disc(centre, disc, box);
                origin = centre.add(0, .6, 0);
                pushFrom = centre;
            }
            case Volume.Ring ring -> {
                Vec3 centre = aims[ring.aim()];
                if (centre == null) return;
                double front = ring.front(t - window.from()), before = ring.front(t - window.from() - 1);
                search = new AABB(centre, centre).inflate(front + 1, ring.height() + 2, front + 1);
                touches = box -> Contacts.ring(centre, ring, before, front, box);
                origin = centre.add(0, .6, 0);
                pushFrom = centre;
                if (debug.watched()) {
                    for (int deg = 0; deg < 360; deg += 20) {
                        double r = Math.toRadians(deg);
                        debug.mark(level, ParticleTypes.END_ROD, centre.add(Math.cos(r) * front, .2, Math.sin(r) * front));
                    }
                }
            }
            case Volume.Body body -> {
                AABB grown = boss.getBoundingBox().inflate(body.inflate(), 0, body.inflate());
                search = grown;
                touches = grown::intersects;
                origin = boss.position().add(0, 1, 0);
            }
        }
        Vec3 from = pushFrom;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, search, e -> e != boss && e.isAlive() && rules.canStrike(boss, e))) {
            UUID id = victim.getUUID();
            Hit blow = window.hit();
            if (!touches.test(victim.getBoundingBox()) || !ledger.mayStrike(id, blow.group(), now)) continue;
            if (!Probes.reaches(boss, origin, victim)) continue;
            boolean guarding = victim.isBlocking();
            float damage = rules.damageAgainst(victim, blow.damage()) * ledger.worth(id);
            boolean landed = victim.hurt(rules.source(boss, blow.kind()), damage);
            ledger.strike(id, blow.group(), now, landed);
            if (!landed && guarding && blow.heavy() && victim instanceof Player player && player.isBlocking()) {
                // A heavy blow on a raised shield deals nothing and takes the shield away.
                player.getCooldowns().addCooldown(player.getUseItem().getItem(), 100);
                player.stopUsingItem();
                level.broadcastEntityEvent(player, (byte) 30);
            }
            if (landed) {
                hit = true;
                if (blow.knockback() > 0) {
                    victim.knockback(blow.knockback(), from.x - victim.getX(), from.z - victim.getZ());
                    victim.hurtMarked = true;
                }
            }
            rules.onHit(this, m, window, victim, landed);
            if (move != m) return;
        }
    }

    private boolean links(ServerLevel level, @Nullable LivingEntity target, MoveDef m, int t, long now) {
        boolean any = false;
        for (Link link : m.links) {
            if (link.open(t)) {
                any = true;
                break;
            }
        }
        if (!any) return false;
        Situation situation = target == null ? blank() : observe(target, now);
        Link.Context context = new Link.Context(situation, hit, crashed, arrived, aborted, Math.max(0, chainDashes - 1), roll);
        for (Link link : m.links) {
            if (!link.open(t)) continue;
            MoveDef next = moves.find(link.target());
            if (next == null) continue;
            if (!link.structural()) {
                if (target == null || aborted || debug.dummy() || pendingPhaseMove != null || staggerPending || forced != null) continue;
                if (!pressure.mayLink(phase) || phase < next.minPhase || !director.ready(next, now)) continue;
            }
            if (!link.when().test(context)) continue;
            pressure.linked(link.structural());
            rules.onEnd(this, m, false, now);
            begin(level, next, true, now);
            return true;
        }
        return false;
    }

    private void finish(ServerLevel level, long now, boolean completed) {
        MoveDef m = move;
        if (m == null) return;
        move = null;
        settle(m);
        // After blows, the breather the phase owes; after a step, a landing or a blow never thrown, only a beat.
        pressure.rest(now, completed && chainStruck ? Pressure.breather(phase, random) : Pressure.minBreather(phase) / 2);
        writeSync(false);
        trace(level, "end " + m.name + (completed ? "" : " (cut)") + " rest " + (pressure.decideAt() - now));
        rules.onEnd(this, m, true, now);
    }

    private void settle(MoveDef m) {
        if (m.endMode == MoveDef.EndMode.GROUND && air) setAir(false);
        if (m.endMode == MoveDef.EndMode.AIR && !air) setAir(true);
        halt();
    }

    /** Ends whatever is under way at once: death, a leash, the end of the fight. Nothing of it outlives the call. */
    public void cancel() {
        move = null;
        staggerPending = false;
        freeze = 0;
        forced = null;
        ledger.forget();
        if (boss.level() instanceof ServerLevel) writeSync(false);
    }

    private void stagger(ServerLevel level, long now) {
        MoveDef fall = moves.find(rules.staggerMove());
        poise.broke();
        retribution.answered();
        if (fall == null) return;
        if (move != null) rules.onEnd(this, move, true, now);
        if (air) setAir(false);
        trace(level, "poise broken");
        begin(level, fall, false, now);
    }

    private void hold() {
        clock.hold();
        boss.getEntityData().set(sync.held(), clock.held());
    }

    // --- being struck ---

    /** How much more the body takes right now. */
    public float vulnerability() {
        return move == null ? 1 : rules.vulnerability(move);
    }

    /** What is left of a blow once no blow may cross more than one phase. */
    public float clamp(float amount) {
        float health = boss.getHealth();
        float floor = rules.phaseFloor(health, boss.getMaxHealth());
        return floor > 0 && health - amount < floor ? Math.max(0, health - floor) : amount;
    }

    /** A blow went through for {@code dealt} health. */
    public void damaged(DamageSource source, float dealt) {
        long now = boss.level().getGameTime();
        if (source.getEntity() instanceof LivingEntity attacker && attacker != boss) threat.add(attacker.getUUID(), dealt + 2);
        if (source.getDirectEntity() instanceof Projectile) rangedUntil = now + 100;
        MoveDef m = move;
        boolean recovering = m != null && (m.is(MoveDef.Flag.EXPOSED) || locked && tick > m.lastActive());
        retribution.struck(now, recovering);
        if (m != null && m.is(MoveDef.Flag.UNBREAKABLE)) return;
        double amount = rules.poiseDamage(source, dealt) * (m != null && m.is(MoveDef.Flag.EXPOSED) ? 2 : 1);
        if (poise.strike(amount, now, m != null && m.armoured(tick))) staggerPending = true;
    }

    /**
     * Something tried to paralyse the body. It is never held outright: an anticipation is stalled for
     * {@link #FREEZE_TICKS}, a committed blow costs poise instead, and neither can happen again for a while.
     */
    public void paralysed() {
        long now = boss.level().getGameTime();
        if (now < freezeImmuneUntil) return;
        freezeImmuneUntil = now + FREEZE_GAP;
        MoveDef m = move;
        if (m == null) {
            holdUntil = now + FREEZE_TICKS;
            boss.getNavigation().stop();
        } else if (!locked) {
            freeze = FREEZE_TICKS;
        } else if (tick <= m.lastActive() && !m.is(MoveDef.Flag.UNBREAKABLE)) {
            poise.strike(FREEZE_POISE, now, m.armoured(tick));
        }
    }

    private void updatePhase() {
        int now = rules.phase(boss.getHealth(), boss.getMaxHealth());
        if (now <= phase) return;
        phase = now;
        pendingPhaseMove = rules.phaseMove(now);
        writeSync(false);
    }

    // --- what the body sees ---

    @Nullable
    public LivingEntity target() {
        LivingEntity target = boss.getTarget();
        return target != null && target.isAlive() && !target.isRemoved() && target.level() == boss.level() ? target : null;
    }

    public Frame frame() {
        return new Frame(boss.position(), locked && move != null ? lockYaw : boss.getYRot());
    }

    private double gapTo(LivingEntity target) {
        return Math.max(0, target.position().subtract(boss.position()).horizontalDistance() - (boss.getBbWidth() + target.getBbWidth()) / 2);
    }

    private Situation blank() {
        return new Situation(999, 999, 0, 0, false, false, false, false, false, false, false, air, 0, phase, TargetRead.View.NONE);
    }

    /** The situation against {@code target}; the costly looks at the world are refreshed every few ticks. */
    public Situation observe(LivingEntity target, long now) {
        Vec3 pos = boss.position(), there = target.position();
        double distance = there.subtract(pos).horizontalDistance();
        double gap = Math.max(0, distance - (boss.getBbWidth() + target.getBbWidth()) / 2);
        Frame frame = new Frame(pos, boss.getYRot());
        boolean sight = boss.getSensing().hasLineOfSight(target);
        Vec3 ground = Probes.groundUnder(boss, target, 3.5);
        if (now - probedAt >= PROBE_EVERY || now < probedAt) {
            probedAt = now;
            double lift = boss.maxUpStep();
            corridor = distance <= 26 && Probes.corridor(boss, air ? target.getBoundingBox().getCenter() : there, air, lift);
            Vec3 landing = Probes.groundUnder(boss, target, 12);
            double rise = rules.riseHeight();
            sky = landing != null && rules.withinLeash(boss, landing) && Probes.headroom(boss, rise)
                    && Probes.clear(boss, pos.add(0, rise + .5, 0), landing.add(0, .6, 0)) && Probes.fits(boss, landing, .1);
            Vec3 right = frame.right();
            leftFree = free(right.scale(-1), rules.sidestep(), lift);
            rightFree = free(right, rules.sidestep(), lift);
            backFree = free(frame.forward().scale(-1), rules.hopBack(), lift);
            crowd = boss.level().getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(4, 1, 4),
                    e -> e != boss && e.isAlive() && rules.canStrike(boss, e)).size();
        }
        ItemStack using = target.isUsingItem() ? target.getUseItem() : ItemStack.EMPTY;
        UseAnim use = using.isEmpty() ? UseAnim.NONE : using.getUseAnimation();
        boolean healing = use == UseAnim.EAT || use == UseAnim.DRINK;
        boolean ranged = use == UseAnim.BOW || use == UseAnim.CROSSBOW || use == UseAnim.SPEAR || now < rangedUntil;
        Path path = boss.getNavigation().getPath();
        boolean reachable = air || path == null || path.canReach();
        if (move == null) {
            read.feed(distance, Frame.yawOf(there.subtract(pos)), target.isBlocking(), healing, ranged, ground == null, sight, reachable);
        }
        return new Situation(distance, gap, frame.bearing(there), there.y - pos.y, sight, corridor, sky, ground != null,
                leftFree, rightFree, backFree, air, crowd, phase, read.view());
    }

    private boolean free(Vec3 direction, double distance, double lift) {
        return rules.withinLeash(boss, boss.position().add(direction.scale(distance))) && Probes.stepFree(boss, direction, distance, lift, air);
    }

    // --- carrying the body between moves (for the rules) ---

    /** Turns towards {@code point}, no faster than {@code degrees} this tick. */
    public void turn(Vec3 point, float degrees) {
        if (degrees <= 0) return;
        Vec3 to = point.subtract(boss.position());
        if (to.horizontalDistanceSqr() < 1e-4) return;
        setYaw(Mth.approachDegrees(boss.getYRot(), Frame.yawOf(to), degrees));
    }

    private void setYaw(float yaw) {
        boss.setYRot(yaw);
        boss.yBodyRot = yaw;
        boss.yHeadRot = yaw;
    }

    /** Stands still: no path, no drift. A walker keeps falling. */
    public void halt() {
        boss.getNavigation().stop();
        Vec3 v = boss.getDeltaMovement();
        boss.setDeltaMovement(0, air ? 0 : v.y, 0);
    }

    /** Walks or flies after {@code target} at {@code speed} times its own pace. */
    public void approach(LivingEntity target, double speed) {
        boss.getLookControl().setLookAt(target, 30, 30);
        if (boss.tickCount % 5 == 0 || boss.getNavigation().isDone()) boss.getNavigation().moveTo(target, speed);
    }

    /** Goes to a point. */
    public boolean goTo(Vec3 point, double speed) {
        if (!rules.withinLeash(boss, point)) return false;
        if (boss.tickCount % 5 != 0 && !boss.getNavigation().isDone()) return true;
        return boss.getNavigation().moveTo(point.x, point.y, point.z, speed);
    }

    public void setAir(boolean flying) {
        if (air == flying) return;
        air = flying;
        boss.getNavigation().stop();
        host.setAirborne(flying);
        writeSync(false);
    }

    /** Turns to whoever threatens most, unless the body is bound to one prey. */
    public void retarget(Predicate<LivingEntity> allowed) {
        if (!(boss.level() instanceof ServerLevel level)) return;
        LivingEntity current = target();
        UUID best = threat.pick(current == null ? null : current.getUUID(), id -> level.getEntity(id) instanceof LivingEntity living
                && living.isAlive() && allowed.test(living) && rules.canStrike(boss, living));
        if (best != null && (current == null || !best.equals(current.getUUID())) && level.getEntity(best) instanceof LivingEntity next) {
            boss.setTarget(next);
        }
    }

    // --- sync ---

    private void writeSync(boolean begun) {
        var data = boss.getEntityData();
        data.set(sync.move(), move == null ? -1 : move.id);
        if (begun) {
            data.set(sync.serial(), serial);
            data.set(sync.start(), clock.start());
            data.set(sync.held(), 0);
        }
        int bits = (air ? CombatSync.AIR : 0) | (move != null && move.is(MoveDef.Flag.EXPOSED) ? CombatSync.EXPOSED : 0)
                | (locked && move != null ? CombatSync.LOCKED : 0) | (aborted && move != null ? CombatSync.ABORTED : 0)
                | (side > 0 ? CombatSync.RIGHT : 0) | phase << CombatSync.PHASE_SHIFT;
        data.set(sync.state(), (byte) bits);
        data.set(sync.yaw(), locked ? lockYaw : boss.getYRot());
        syncAims();
    }

    private void syncAims() {
        var data = boss.getEntityData();
        for (int i = 0; i < aims.length; i++) {
            Vec3 aim = move == null ? null : aims[i];
            Vector3f wire = aim == null ? new Vector3f(CombatSync.UNSET) : aim.toVector3f();
            if (!data.get(sync.aim(i)).equals(wire)) data.set(sync.aim(i), wire);
        }
    }

    // --- for the rules, the tests and the debug commands ---

    public Mob boss() {
        return boss;
    }

    public CombatRules rules() {
        return rules;
    }

    public MoveSet moves() {
        return moves;
    }

    @Nullable
    public MoveDef move() {
        return move;
    }

    /** Ticks into the move under way. */
    public int moveTick() {
        return tick;
    }

    public boolean locked() {
        return locked;
    }

    public boolean air() {
        return air;
    }

    public int phase() {
        return phase;
    }

    public int side() {
        return side;
    }

    /** -1 for the body's left, 1 for its right. Only heeded from {@link CombatRules#onBegin}. */
    public void setSide(int to) {
        side = to < 0 ? -1 : 1;
    }

    @Nullable
    public Vec3 aim(int index) {
        return aims[index];
    }

    public Director director() {
        return director;
    }

    public Pressure pressure() {
        return pressure;
    }

    public Poise poise() {
        return poise;
    }

    public Retribution retribution() {
        return retribution;
    }

    public ThreatTable threat() {
        return threat;
    }

    public CombatDebug debug() {
        return debug;
    }

    public RandomGenerator random() {
        return random;
    }

    /** Makes {@code name} the next move, whatever the director would have chosen. */
    public boolean force(String name) {
        if (moves.find(name) == null) return false;
        forced = name;
        return true;
    }

    /** For tests and commands: the phase is otherwise read from health alone. */
    public void forcePhase(int to) {
        phase = Math.clamp(to, 1, 3);
        writeSync(false);
    }

    public List<String> report(long now) {
        return List.of(
                "move " + (move == null ? "-" : move.name + " t" + tick + "/" + move.end + (locked ? " locked" : "") + (aborted ? " aborted" : "")),
                "phase " + phase + (air ? " air" : " ground") + " chain " + pressure.chain() + "/" + Pressure.maxChain(phase)
                        + " decides in " + Math.max(0, pressure.decideAt() - now),
                "poise " + Math.round(poise.value()) + "/" + Math.round(poise.capacity()) + " retribution " + (retribution.owed(now) ? "owed" : "no"),
                "memory " + director.memory(),
                "mind " + rules.mind(),
                "last weighed " + director.lastScores());
    }

    private String statusLine(long now) {
        return (move == null ? "neutral" : move.name + " " + tick + "/" + move.end + (locked ? " L" : "")) + " | P" + phase
                + (air ? " air" : "") + " | poise " + Math.round(poise.value()) + "/" + Math.round(poise.capacity())
                + " | chain " + pressure.chain() + " | rest " + Math.max(0, pressure.decideAt() - now)
                + (rules.mind().isEmpty() ? "" : " | " + rules.mind());
    }

    private void trace(ServerLevel level, String line) {
        if (debug.tracing()) debug.trace(level, line);
    }
}
