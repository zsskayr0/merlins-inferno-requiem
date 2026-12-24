package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * One Hyde's age and the body that goes with it. Server data, saved as {@code HydeAge} (ticks, a long).
 *
 * <p>Age is one layer of the attribute stack and owns exactly one modifier per attribute, {@link #MODIFIER}, applied
 * as {@code ADD_MULTIPLIED_TOTAL}: it scales whatever the species base, Traits, equipment and effects add up to,
 * and never touches their modifiers or a base value. Stamina, which is not an attribute, is composed the same way in
 * {@link HydeEffort#ageFactor(double)}, on top of the traits.
 *
 * <p>The body follows the age, but only into space that is free: a Hyde that has outgrown a tunnel keeps its old size
 * until it walks out, then catches up. Age is never held back, and a smaller body is always taken at once.
 */
public final class HydeGrowth {
    public static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_age");
    private static final String TAG = "HydeAge";
    /** Ticks between two looks at the body. Growth is a few thousandths a day; nothing finer is visible. */
    public static final int REFRESH = 100;

    private long age = HydeAge.ADULT_AGE;
    private boolean cramped, female;

    public long age() { return age; }
    public HydeAge.Stage stage() { return HydeAge.Stage.of(age); }
    public boolean young() { return HydeAge.young(age); }
    public boolean rideable() { return HydeAge.rideable(age); }
    /** Its body is smaller than its age because there was no room to grow. */
    public boolean cramped() { return cramped; }

    /** Which sex it is, since the two do not grow to the same size. Known by its kin; told before {@link #apply}. */
    public void female(boolean female) { this.female = female; }

    /** One tick lived (more under {@code /hyde age rate}). Returns the stage just entered, or null. */
    public HydeAge.Stage tick() {
        if (age >= HydeAge.MAX_AGE) return null;
        HydeAge.Stage before = stage();
        age = Math.min(HydeAge.MAX_AGE, age + HydeAgeCommands.rate());
        HydeAge.Stage after = stage();
        return after != before ? after : null;
    }

    public void set(long ticks) { age = HydeAge.clamp(ticks); }

    public void save(CompoundTag tag) { tag.putLong(TAG, age); }

    /**
     * Idempotent: a save that has an age keeps it; one from before ages is given one from what it knew (see
     * {@link HydeAge#migrate}) and keeps that one from then on.
     */
    public void load(CompoundTag tag, HydeSocial.Role role) {
        if (tag.contains(TAG, CompoundTag.TAG_ANY_NUMERIC)) age = HydeAge.clamp(tag.getLong(TAG));
        else age = HydeAge.migrate(tag.getInt("HydeYouth"), LEGACY_MATURITY, role);
    }
    /** The old binary youth lasted 3 600 ticks under an owner. */
    private static final int LEGACY_MATURITY = 3600;

    /**
     * Brings attributes and stamina in line with the age. Current health and stamina keep their share of the maximum,
     * so growing neither heals nor hurts. Returns true when anything changed.
     */
    public boolean apply(LivingEntity mob, HydeEffort effort) {
        boolean changed = false;
        changed |= body(mob);
        changed |= health(mob);
        changed |= set(mob, Attributes.ATTACK_DAMAGE, HydeAge.bite(age));
        changed |= set(mob, Attributes.KNOCKBACK_RESISTANCE, HydeAge.steadiness(age));
        changed |= set(mob, Attributes.MOVEMENT_SPEED, HydeAge.pace(age));
        changed |= set(mob, Attributes.STEP_HEIGHT, HydeAge.step(age));
        // Stamina: the traits' reserve (HydeTuning) times the age, keeping the share of breath it had.
        double stamina = HydeAge.stamina(age);
        if (Math.abs(stamina - effort.ageFactor()) > 1e-4) {
            effort.ageFactor(stamina);
            changed = true;
        }
        return changed;
    }

    /** A ridden bound as high as the legs allow: the arc of {@code jump} at its age's share of the height. */
    public HydeLocomotion.Jump bound(HydeLocomotion.Jump jump) {
        double factor = HydeAge.bound(age);
        if (jump == HydeLocomotion.Jump.NONE || factor >= .999) return jump;
        double held = Math.max(0, jump.charge());
        double height = (HydeLocomotion.Jump.MIN_HEIGHT + (HydeLocomotion.Jump.MAX_HEIGHT - HydeLocomotion.Jump.MIN_HEIGHT) * held)
                * factor;
        double gravity = jump.gravity();
        return new HydeLocomotion.Jump(gravity * (Math.sqrt(.25 + 2 * height / gravity) - .5), gravity, jump.charge());
    }

    /** The size the age calls for, which the body may not have reached yet. */
    public double targetScale() { return size(age); }
    /** And the size it will be at another. */
    public double size(long ticks) { return HydeAge.scale(ticks, female); }

    private boolean body(LivingEntity mob) {
        double target = targetScale(), current = factor(mob, Attributes.SCALE);
        if (Math.abs(target - current) < 1e-3) {
            cramped = false;
            return false;
        }
        if (target > current && !room(mob, target)) {
            cramped = true;
            return false;
        }
        cramped = false;
        if (!set(mob, Attributes.SCALE, target)) return false;
        // Hitbox and eyes follow at once, not at the next living tick: nothing may test against the old body.
        mob.refreshDimensions();
        return true;
    }

    private boolean health(LivingEntity mob) {
        float share = mob.getMaxHealth() > 0 ? mob.getHealth() / mob.getMaxHealth() : 1;
        if (!set(mob, Attributes.MAX_HEALTH, HydeAge.health(age))) return false;
        if (mob.isAlive()) mob.setHealth(Math.max(Math.min(1, mob.getHealth()), mob.getMaxHealth() * share));
        return true;
    }

    /** Space for the body at {@code scale}: where it stands, or close enough for vanilla to step it over. */
    public static boolean room(LivingEntity mob, double scale) {
        if (mob.level() == null) return true;
        // World generation (a den's first residents) runs off the server thread: asking the live level for chunks from
        // there waits on the server thread, which waits on the chunk being generated, and the whole world freezes.
        // The den was cleared for them anyway; later growth is checked on the server thread as usual.
        if (mob.level() instanceof ServerLevel server && !server.getServer().isSameThread()) return true;
        EntityDimensions now = mob.getDimensions(mob.getPose());
        EntityDimensions grown = mob.getType().getDimensions().scale((float) scale);
        if (grown.width() <= now.width() && grown.height() <= now.height()) return true;
        if (mob.level().noCollision(mob, grown.makeBoundingBox(mob.position()))) return true;
        // The same search Entity#fudgePositionAfterSizeChange makes once the size has changed.
        Vec3 center = mob.position().add(0, now.height() / 2.0, 0);
        double dw = Math.max(0, grown.width() - now.width()) + 1e-6, dh = Math.max(0, grown.height() - now.height()) + 1e-6;
        return mob.level().findFreePosition(mob, Shapes.create(AABB.ofSize(center, dw, dh, dw)), center,
                grown.width(), grown.height(), grown.width()).isPresent();
    }

    /** The age factor this attribute carries now, 1 when it has none. */
    public static double factor(LivingEntity mob, Holder<Attribute> attribute) {
        AttributeInstance instance = mob.getAttribute(attribute);
        AttributeModifier modifier = instance == null ? null : instance.getModifier(MODIFIER);
        return modifier == null ? 1 : 1 + modifier.amount();
    }

    private static boolean set(LivingEntity mob, Holder<Attribute> attribute, double factor) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) return false;
        AttributeModifier old = instance.getModifier(MODIFIER);
        if (old != null && Math.abs(old.amount() - (factor - 1)) < 1e-4) return false;
        if (old == null && Math.abs(factor - 1) < 1e-4) return false;
        // Permanent, so it is saved with the attributes and a reloaded Hyde gets its health back before anything ticks.
        instance.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, factor - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        return true;
    }
}
