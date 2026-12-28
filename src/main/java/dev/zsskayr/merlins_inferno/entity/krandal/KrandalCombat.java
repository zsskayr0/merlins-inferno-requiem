package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The blows as the server lands them: one at a time, live only during the clip's window, each victim struck once by it
 * and never through a wall. Also what its jaws hold, and the roll: the special the Hyde's charge is on this animal,
 * two full turns of the body that maul what is against it and whatever it has seized.
 */
public final class KrandalCombat {
    /** The ticks of the roll its three passes land on, far enough apart for each to count. */
    private static final int[] ROLL_PASSES = {6, 17, 28};

    private final KrandalEntity mob;
    private final Set<Integer> struck = new HashSet<>();
    private KrandalAttack attack;
    private int tick, rest, roll = -1, rollRest, seizeRest, held;
    private boolean rollLeft, rollHit, sustain;
    private LivingEntity prey;

    public KrandalCombat(KrandalEntity mob) { this.mob = mob; }

    public KrandalAttack attack() { return attack; }
    public boolean rolling() { return roll >= 0; }
    public boolean busy() { return attack != null || roll >= 0; }
    public boolean ready() { return !busy() && rest == 0; }
    public boolean rollReady() { return roll < 0 && rollRest == 0 && attack == null; }
    public boolean seizeReady() { return prey == null && seizeRest == 0; }
    public LivingEntity prey() { return prey; }
    /** 0 while the roll may be used, up to 1 right after one. */
    public float rollRest() { return rollRest / (float) ROLL_COOLDOWN; }

    /** Starts a blow if it is free to and has the breath for it. */
    public boolean begin(KrandalAttack next) {
        if (!ready() || !mob.isAlive() || next == KrandalAttack.SEIZE && !seizeReady()) return false;
        if (!mob.effort().spend(next.cost)) return false;
        attack = next;
        tick = 0;
        struck.clear();
        mob.play(next.clip);
        if (next.lunge > 0) mob.lunge(next.lunge * mob.tuning().breach(), next == KrandalAttack.AMBUSH);
        return true;
    }

    /** The roll, to its left or its right. Relentless pays less for it. */
    public boolean roll(boolean left) {
        if (!rollReady() || !mob.isAlive() || !mob.effort().spend(mob.tuning().rollCost())) return false;
        roll = 0;
        rollLeft = left;
        rollHit = false;
        sustain = false;
        struck.clear();
        mob.play(left ? KrandalClip.DEATH_ROLL_LEFT : KrandalClip.DEATH_ROLL_RIGHT);
        return true;
    }

    /** One of the rolls of its sporting way of going: the breath for those is paid by the tick, not by the roll. */
    public boolean spin(boolean left) {
        if (roll >= 0 || attack != null || !mob.isAlive()) return false;
        roll = 0;
        rollLeft = left;
        rollHit = false;
        sustain = false;
        struck.clear();
        mob.play(left ? KrandalClip.DEATH_ROLL_LEFT : KrandalClip.DEATH_ROLL_RIGHT);
        return true;
    }

    /** Its rider keeps the key down: the roll goes on, two turns after two turns, for as long as there is breath. */
    public void sustain(boolean held) { sustain = held && roll >= 0; }

    public void tick() {
        if (rest > 0) rest--;
        if (rollRest > 0) rollRest--;
        if (seizeRest > 0) seizeRest--;
        if (attack != null) {
            if (attack.live(tick)) strike(attack);
            if (++tick >= attack.clip.ticks) {
                rest = attack.rest;
                attack = null;
            }
        }
        if (roll >= 0) {
            // Each pass may hurt everything again; between passes it still catches whatever it rolls into.
            boolean pass = false;
            for (int at : ROLL_PASSES) pass |= roll == at;
            if (pass) struck.clear();
            if (pass || roll % 2 == 0) maul(pass);
            mob.rollDrift(rollLeft);
            if (++roll >= KrandalClip.DEATH_ROLL_LEFT.ticks && sustain) {
                // Always whole turns: it starts the clip over, never stops halfway round.
                roll = 0;
                mob.play(rollLeft ? KrandalClip.DEATH_ROLL_LEFT : KrandalClip.DEATH_ROLL_RIGHT);
            } else if (roll >= KrandalClip.DEATH_ROLL_LEFT.ticks) {
                roll = -1;
                rollRest = ROLL_COOLDOWN;
                rest = 10;
                release(true);
                mob.rolled(rollHit);
            }
        }
        hold();
    }

    /** Everything stops: a heavy blow, a dismount, the moment it yields. */
    public void cancel() {
        attack = null;
        if (roll >= 0) rollRest = ROLL_COOLDOWN;
        roll = -1;
        release(false);
    }

    private void strike(KrandalAttack blow) {
        Vec3 centre = mob.local(blow.ahead, blow.aside);
        // A larger animal's blows land over a larger place, as they reach further.
        double size = mob.getScale(), radius = blow.radius * size, inner = blow.inner() * size;
        double reach = radius + 1.5, top = (blow == KrandalAttack.AMBUSH ? 6 : 3.4) * Math.max(1, size);
        AABB box = new AABB(centre.x - reach, mob.getY() - 1.5, centre.z - reach, centre.x + reach, mob.getY() + top, centre.z + reach);
        float damage = (float) (mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * blow.power);
        for (LivingEntity victim : mob.level().getEntitiesOfClass(LivingEntity.class, box, this::fairGame)) {
            if (struck.contains(victim.getId())) continue;
            double from = Math.hypot(victim.getX() - centre.x, victim.getZ() - centre.z), half = victim.getBbWidth() / 2;
            if (from - half > radius || from + half < inner || !clear(victim)) continue;
            struck.add(victim.getId());
            if (!victim.hurt(mob.damageSources().mobAttack(mob), damage)) continue;
            mob.landed(victim);
            if (blow.push > 0) {
                // The tail throws away from the body, the jaws away from the head.
                Vec3 origin = blow.tail() ? mob.position() : mob.local(2, 0);
                victim.knockback(blow.push, origin.x - victim.getX(), origin.z - victim.getZ());
                victim.hurtMarked = true;
            }
            if (blow == KrandalAttack.SEIZE && prey == null && seizable(victim)) {
                prey = victim;
                held = 0;
            }
        }
    }

    /** One pass of the roll: whatever lies against the turning body, and whatever is in its jaws. */
    private void maul(boolean pass) {
        float damage = (float) (ROLL_DAMAGE * mob.tuning().strength())
                * (mob.friendship() == CreatureBond.Friendship.BONDED ? ROLL_BONDED : 1);
        Vec3 nose = mob.local(5.2, 0), hips = mob.local(-3, 0);
        double reach = ROLL_REACH * mob.getScale();
        AABB box = new AABB(nose, hips).inflate(reach + 1.5, 2.5 * Math.max(1, mob.getScale()), reach + 1.5);
        for (LivingEntity victim : mob.level().getEntitiesOfClass(LivingEntity.class, box, this::fairGame)) {
            boolean seized = victim == prey;
            if (seized ? !pass : !struck.add(victim.getId())) continue;
            if (!seized && (distance(victim.position(), nose, hips) - victim.getBbWidth() / 2 > reach || !clear(victim))) continue;
            if (!victim.hurt(mob.damageSources().mobAttack(mob), seized ? damage * ROLL_PREY_FACTOR : damage)) continue;
            rollHit = true;
            mob.landed(victim);
            if (!seized) {
                victim.knockback(.7, mob.getX() - victim.getX(), mob.getZ() - victim.getZ());
                victim.hurtMarked = true;
            }
        }
    }

    /** What is in its jaws goes where the jaws go, and is crushed a little every second. */
    private void hold() {
        if (prey == null) return;
        int limit = prey instanceof Player ? SEIZE_HOLD_PLAYER : SEIZE_HOLD;
        if (!prey.isAlive() || prey.level() != mob.level() || prey.distanceToSqr(mob) > 144 || !mob.isAlive()
                || ++held > limit && roll < 0) {
            release(false);
            return;
        }
        Vec3 jaws = mob.local(5.4, 0).add(0, .7, 0);
        if (prey instanceof Player) {
            // A player keeps their own position: they are dragged, not placed.
            prey.setDeltaMovement(jaws.subtract(prey.position()).scale(.6));
        } else {
            prey.setPos(jaws.x, jaws.y, jaws.z);
            prey.setDeltaMovement(Vec3.ZERO);
        }
        prey.hurtMarked = true;
        prey.resetFallDistance();
        if (held % 20 == 10 && roll < 0) prey.hurt(mob.damageSources().mobAttack(mob), SEIZE_CRUSH);
    }

    private void release(boolean thrown) {
        if (prey == null) return;
        if (thrown && prey.isAlive()) {
            Vec3 away = mob.local(8, 0).subtract(mob.position()).normalize();
            prey.setDeltaMovement(away.x * .8, .35, away.z * .8);
            prey.hurtMarked = true;
        }
        prey = null;
        seizeRest = SEIZE_COOLDOWN;
    }

    private static boolean seizable(LivingEntity victim) {
        return victim.isAlive() && victim.getBbWidth() <= SEIZE_MAX_WIDTH && victim.getMaxHealth() <= SEIZE_MAX_HEALTH
                && !victim.isPassenger() && !victim.isVehicle();
    }

    /**
     * What a blow may land on. A tamed one hits no player and nothing of its owner's; a wild one leaves its own kind
     * alone unless one of them is what it is fighting.
     */
    public boolean fairGame(LivingEntity victim) {
        if (victim == mob || !victim.isAlive() || victim.isInvulnerable() || victim instanceof ArmorStand
                || victim.isSpectator() || mob.hasPassenger(victim) || !mob.canAttack(victim)) return false;
        if (mob.company.fights(victim)) return true;
        if (mob.owned()) {
            if (victim instanceof Player) return false;
            if (victim instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
            LivingEntity owner = mob.getOwner();
            return owner == null || !owner.isAlliedTo(victim);
        }
        return !(victim instanceof KrandalEntity) || victim == mob.getTarget();
    }

    /** Nothing solid between its body and the victim. */
    private boolean clear(LivingEntity victim) {
        Vec3 from = mob.position().add(0, mob.getBbHeight() * .6, 0);
        for (double height : new double[]{.5, .9, .1}) {
            Vec3 to = victim.position().add(0, victim.getBbHeight() * height, 0);
            if (mob.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob))
                    .getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    private static double distance(Vec3 point, Vec3 a, Vec3 b) {
        double dx = b.x - a.x, dz = b.z - a.z, length = dx * dx + dz * dz;
        double t = length < 1e-6 ? 0 : Math.max(0, Math.min(1, ((point.x - a.x) * dx + (point.z - a.z) * dz) / length));
        return Math.hypot(point.x - (a.x + dx * t), point.z - (a.z + dz * t));
    }
}
