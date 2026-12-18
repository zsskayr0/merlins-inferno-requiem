package dev.zsskayr.merlins_inferno.entity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.cache.GeckoLibCache;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Client-only visual state of one imp: which clip of {@code imp.animation.json} it wears, and the procedural layers
 * laid over it ({@code ImpModel}). Sampled once per client tick from what is already synced - movement, the
 * {@link ImpEntity#getState() grab/dive state}, the held loot, damage and the two attack events - and never fed back
 * into behaviour. Clips are authored by {@code scripts/imp/imp_motion.py}.
 */
public final class ImpMotion {
    public enum Event { STRIKE, SNATCH }

    private static final ResourceLocation ANIMATIONS =
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "animations/imp.animation.json");
    private static final String[] IDLE_FIDGETS = {"idle_look", "idle_greed", "idle_wings", "idle_hiss"};
    private static final String[] HOVER_FIDGETS = {"hover_look", "hover_greed", "hover_dart"};
    private static final String[] CLAWS = {"strike_claw", "strike_claw_left", "strike_rake"};

    private final RandomSource random = RandomSource.create();
    private String clip = "idle";
    private String base = "idle";
    private int blend = 2;
    private int serial;

    /** A clip played once over the base, and how many ticks of it are left. */
    private String shot = "";
    private int shotTicks;
    private int shotRank;

    private int baseTicks;
    private int fidgetAt = 80;
    private String lastFidget = "";
    private String gait = "idle";
    private int pendingTicks;
    private String pending = "";
    private boolean struckThisDive;
    private int diveTicks;
    private boolean carrying, cackle;
    private int baseBlend, sinceMedium = 100;
    private boolean initialized;
    private String death = "";

    // Procedural layers: banking into turns and pitching with climbs, both on light springs so they overshoot a touch.
    private float yaw, bank, bankSpeed, previousBank, lean, leanSpeed, previousLean, carry, previousCarry;
    // Where the head looks, relative to the body, eased so a sudden change of target is a quick turn, never a jump.
    private float lookYaw, previousLookYaw, lookPitch, previousLookPitch;
    private double rate = 1, speed;


    public String clip() { return clip; }
    public int serial() { return serial; }
    public int blend() { return blend; }
    public double rate() { return rate; }
    public boolean dead() { return !death.isEmpty(); }
    public float bank(float partial) { return Mth.lerp(partial, previousBank, bank); }
    public float lean(float partial) { return Mth.lerp(partial, previousLean, lean); }
    public float carry(float partial) { return Mth.lerp(partial, previousCarry, carry); }
    /** Head turn from the body, degrees, positive to its right. */
    public float lookYaw(float partial) { return Mth.lerp(partial, previousLookYaw, lookYaw); }
    /** Head pitch, degrees, positive looking down. */
    public float lookPitch(float partial) { return Mth.lerp(partial, previousLookPitch, lookPitch); }

    /** A blow landed. Side from where it came, seen from the imp. */
    public void struck(ImpEntity imp, DamageSource source) {
        if (dead()) return;
        String name = "hurt_front";
        if (imp.onGround()) {
            name = "hurt_ground";
        } else {
            Vec3 from = source.getSourcePosition();
            if (from != null) {
                Vec3 to = from.subtract(imp.position());
                float body = imp.yBodyRot * Mth.DEG_TO_RAD;
                double ahead = to.x * -Mth.sin(body) + to.z * Mth.cos(body);
                double right = to.x * -Mth.cos(body) + to.z * -Mth.sin(body);
                if (Math.abs(right) > Math.abs(ahead) * .6) name = right > 0 ? "hurt_right" : "hurt_left";
            }
        }
        play(name, 1, 3);
    }

    public void on(ImpEntity imp, Event event) {
        if (dead()) return;
        boolean air = !imp.onGround();
        switch (event) {
            case STRIKE -> {
                String kind = imp.isArmed() ? "strike_sword" : CLAWS[random.nextInt(CLAWS.length)];
                if (imp.getState() == ImpEntity.STATE_DIVING) struckThisDive = true;
                play(kind + (air ? "_air" : "_ground"), 1, 2);
            }
            case SNATCH -> play("snatch", 1, 2);
        }
    }

    public void tick(ImpEntity imp) {
        previousBank = bank;
        previousLean = lean;
        previousCarry = carry;
        previousLookYaw = lookYaw;
        previousLookPitch = lookPitch;
        if (!imp.isAlive()) {
            if (death.isEmpty()) {
                death = "death";
                shot = "";
                set(death, 2);
            }
            bank *= .8F;
            lean *= .8F;
            return;
        }
        layers(imp);
        boolean holding = !imp.getOffhandItem().isEmpty();
        if (!initialized) {
            initialized = true;
            carrying = holding;
            base = base(imp);
            set(base, 0);
            return;
        }
        String next = base(imp);
        if (!next.equals(base)) {
            String from = base;
            base = next;
            baseTicks = 0;
            // A takeoff or landing plays at most once a second; hopping along the ground just blends.
            boolean recent = sinceMedium < 20;
            if (isGround(from) != isGround(next)) sinceMedium = 0;
            if (!recent && isGround(from) && (next.equals("hover") || next.equals("fly"))) play("takeoff", 2, 1);
            else if (!recent && !isGround(from) && isGround(next)) play("land", 2, 1);
            else if (shot.isEmpty()) set(base, blendInto(from, next));
        } else {
            baseTicks++;
        }
        sinceMedium++;
        // Loot newly in hand: a cackle once the snatch is over, if it is in the air to enjoy it.
        if (holding && !carrying) cackle = true;
        if (!holding) cackle = false;
        carrying = holding;

        if (!shot.isEmpty()) {
            if (--shotTicks > 0) return;
            shot = "";
            shotRank = 0;
            baseTicks = 0;
            if (cackle && !imp.onGround()) {
                cackle = false;
                play("cackle", 3, 3);
            } else {
                set(base, 4);
            }
            return;
        }
        if (cackle && !imp.onGround()) {
            cackle = false;
            play("cackle", 3, 3);
            return;
        }
        // Now and then a fidget, starting and ending on the loop's first frame.
        if ((base.equals("idle") || base.equals("hover")) && baseTicks >= fidgetAt) {
            int loop = ticks(base);
            // The loop starts once its blend is over; a fidget begins exactly where a lap ends.
            if (loop > 0 && baseTicks > baseBlend && (baseTicks - baseBlend) % loop == 0) {
                String[] pool = base.equals("idle") ? IDLE_FIDGETS : HOVER_FIDGETS;
                String pick = pool[random.nextInt(pool.length)];
                if (pick.equals(lastFidget)) pick = pool[random.nextInt(pool.length)];
                lastFidget = pick;
                fidgetAt = (base.equals("idle") ? 100 : 70) + random.nextInt(140);
                play(pick, 4, 5);
            }
        }
    }

    /** The loop the imp is in, from synced movement and its grab/dive state. */
    private String base(ImpEntity imp) {
        int state = imp.getState();
        if (state != ImpEntity.STATE_DIVING) {
            struckThisDive = false;
            diveTicks = 0;
        }
        String locomotion = gait(imp);
        if (state == ImpEntity.STATE_DIVING) {
            if (struckThisDive) return "fly";
            return diveTicks++ < ticks("dive_start") ? "dive_start" : "dive";
        }
        if (state == ImpEntity.STATE_GRABBING) return "covet";
        return locomotion;
    }

    /** idle, walk, hover or fly; a change has to hold for three ticks, so a flicker never restarts a takeoff. */
    private String gait(ImpEntity imp) {
        boolean air = !imp.onGround();
        // Wide hysteresis: the calm hop-and-pause jitter (impulses of ~.06 a tick) must stay a hover, never
        // flicker into flight and back. Only sustained travel is flying.
        boolean wasMoving = gait.equals("walk") || gait.equals("fly");
        double threshold = air ? (wasMoving ? .0025 : .0081) : (wasMoving ? .0016 : .004);
        double dx = imp.getX() - imp.xOld, dy = air ? imp.getY() - imp.yOld : 0, dz = imp.getZ() - imp.zOld;
        double motion = air ? imp.getDeltaMovement().lengthSqr() : imp.getDeltaMovement().horizontalDistanceSqr();
        boolean moving = Math.max(motion, dx * dx + dy * dy + dz * dz) > threshold;
        String desired = air ? (moving ? "fly" : "hover") : (moving ? "walk" : "idle");
        if (desired.equals(gait)) {
            pending = desired;
            pendingTicks = 0;
        } else {
            if (!desired.equals(pending)) {
                pending = desired;
                pendingTicks = 0;
            }
            // Hover <-> fly must hold for 8 ticks; ground <-> air for 4; walk <-> idle for 3.
            boolean switchesMedium = isGround(desired) != isGround(gait);
            int hold = switchesMedium ? 4 : air ? 8 : 3;
            if (++pendingTicks >= hold) gait = desired;
        }
        return gait;
    }

    private void layers(ImpEntity imp) {
        boolean air = !imp.onGround();
        // Wrapped first: head and body angles can sit a whole turn apart, which a clamp would turn into a flip.
        float wantYaw = Mth.clamp(Mth.wrapDegrees(imp.yHeadRot - imp.yBodyRot), -60, 60);
        float wantPitch = Mth.clamp(imp.getXRot(), -40, 40);
        if (!initialized) {
            lookYaw = previousLookYaw = wantYaw;
            lookPitch = previousLookPitch = wantPitch;
        }
        lookYaw += (wantYaw - lookYaw) * .35F;
        lookPitch += (wantPitch - lookPitch) * .35F;
        Vec3 velocity = imp.position().subtract(imp.xOld, imp.yOld, imp.zOld);
        double horizontal = velocity.horizontalDistance();
        double acceleration = initialized ? horizontal - speed : 0;
        speed = horizontal;
        float facing = imp.yBodyRot;
        float change = initialized ? Mth.wrapDegrees(facing - yaw) : 0;
        yaw = facing;
        // Banks into a turn (towards the side it turns to), harder in the air.
        // Only when travelling: turning on the spot to watch something is not a banked turn.
        float travel = (float) Mth.clamp(horizontal / (air ? .25 : .15), 0, 1);
        float target = Mth.clamp(-change * (air ? 1.7F : .45F) * travel, -32, 32);
        bankSpeed = (bankSpeed + (target - bank) * .32F) * .62F;
        bank += bankSpeed;
        // Pitches into a climb or a drop, and forward when it accelerates.
        float pitch = air ? Mth.clamp((float) (-velocity.y * 55 + acceleration * 90), -22, 24) : 0;
        leanSpeed = (leanSpeed + (pitch - lean) * .3F) * .6F;
        lean += leanSpeed;
        carry += ((imp.getOffhandItem().isEmpty() ? 0 : 1) - carry) * .3F;
        // Wingbeats speed up with flight speed (fleeing, darting); steps with walking speed.
        // One-shots always run at their authored speed, so a strike's contact frame stays where it was put.
        rate = switch (clip) {
            case "fly" -> rate + (Mth.clamp(.8 + horizontal * 1.6, .8, 1.6) - rate) * .25;
            case "walk" -> rate + (Mth.clamp(horizontal / .09, .7, 1.7) - rate) * .25;
            default -> 1;
        };
    }

    private static boolean isGround(String clip) {
        return clip.equals("idle") || clip.equals("walk");
    }

    private int blendInto(String from, String to) {
        if (to.equals("dive_start") || from.equals("dive_start")) return 1;
        if (to.equals("covet")) return 3;
        // Hover and flight are far apart in posture: give the body time to tip forward or back.
        if (!isGround(from) && !isGround(to)) return 6;
        return 4;
    }

    /** Plays a clip once over the base. Rank 1 (blows, strikes, landing) interrupts anything; a higher number cannot interrupt a lower. */
    private void play(String name, int rank, int blendTicks) {
        int length = ticks(name);
        if (length <= 0) return;
        if (!shot.isEmpty() && rank > shotRank && shotRank > 0) return;
        shot = name;
        shotRank = rank;
        shotTicks = length;
        set(name, blendTicks);
    }

    private void set(String name, int blendTicks) {
        if (name.equals(clip) && !name.equals(shot)) return;
        if (name.equals(base)) baseBlend = blendTicks;
        clip = name;
        blend = blendTicks;
        serial++;
    }

    /** A clip's length in ticks, as the resource pack has it; 0 if missing. */
    static int ticks(String name) {
        var library = GeckoLibCache.getBakedAnimations().get(ANIMATIONS);
        var animation = library == null ? null : library.getAnimation("animation.imp." + name);
        return animation == null ? 0 : (int) Math.ceil(animation.length());
    }
}
