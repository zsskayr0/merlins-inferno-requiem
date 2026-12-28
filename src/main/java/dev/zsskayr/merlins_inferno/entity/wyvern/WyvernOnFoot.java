package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * A wyvern on its feet, on the server: which clip follows which, and the walking that goes with them. The clips are the
 * state; every client is told their names as they start and plays them by itself. Paces are a grown one's in here: what this
 * one makes of them at its age, {@link WyvernEntity#goes()}, is only put on them where it moves.
 */
final class WyvernOnFoot {
    /** What is wanted of it: where to face, how fast to go (0 to stand, less than that for steps back), whether to turn on the spot, and the rest. */
    record Step(double yaw, double speed, boolean turn, boolean up, boolean charge, boolean rest, boolean sleep) {
        /** At so much of that pace, and never charging. */
        Step dragging(double share) { return new Step(yaw, speed * share, turn, up, false, rest, sleep); }
        static Step stand(double yaw) { return new Step(yaw, 0, false, false, false, false, false); }
        static Step go(double yaw, double speed) { return new Step(yaw, speed, false, false, false, false, false); }
        static Step face(double yaw) { return new Step(yaw, 0, true, false, false, false, false); }
        static Step rest(double yaw, boolean sleep) { return new Step(yaw, 0, false, false, false, true, sleep); }
    }
    private record Next(String clip, int laps) {}

    /** When each take-off leaves the ground, in seconds. */
    static final Map<String, Double> LEAVES = Map.of("takeoff", 0D, "takeoff_roar", .8, "takeoff_spring", .45, "takeoff_run", .6);
    private static final Map<String, String> SPENT = Map.of("land_tired", "exhausted_collapse", "exhausted_collapse", "exhausted_extreme",
            "exhausted_extreme", "exhausted_ease", "exhausted_down", "exhausted_ease", "exhausted_ease", "exhausted",
            "exhausted", "exhausted_look", "exhausted_look", "exhausted_recover", "exhausted_cough", "exhausted_recover");
    private static final double TURN = Math.toRadians(57.7), DT = .05;
    private static final int LONGEST_CHARGE = 70;

    private final WyvernEntity mob;
    private final WyvernLibrary library;
    private final ArrayDeque<Next> then = new ArrayDeque<>();
    private String clip = "idle";
    private double t, wait = 3, pace, fall;
    private int laps = 1, airborne, charged, bitten = -1, flinched = -100;
    private boolean ambient, spent, flown, rising;
    /** Leaving the ground or coming down to it, how high it was when that began. */
    private double base, landingFast;
    double yaw;

    WyvernOnFoot(WyvernEntity mob) {
        this.mob = mob;
        library = mob.kind().library;
    }

    String clip() { return clip; }
    double pace() { return pace * mob.goes(); }
    /** Blocks one round of the clip it walks in takes it. */
    double stride() {
        double days = mob.ageDays(); // the young take shorter ones, and more of them
        return library.clip(clip).speed() * library.clip(clip).seconds() * WyvernAge.legs(days) * (.7 + .15 * WyvernAge.gait(days));
    }
    boolean in(String pool) { return library.pool(pool).contains(clip); }
    boolean charging() { return clip.equals("charge") || clip.equals("charge_start"); }
    boolean flaming() { return in("breath"); }
    boolean leaving() { return LEAVES.containsKey(clip); }
    /** With a wing over somebody, from its opening until it is folded again. */
    boolean shields() { return clip.startsWith(SHIELD); }
    private static final String SHIELD = "shield_";
    /** Seconds after which the wing is out of the way as it folds. */
    private static final double FOLDED = 1.4;
    /** Too spent to do as it is told: only while it comes down so. From then on it is catching its breath, and any order ends that. */
    boolean spent() { return spent && clip.equals("land_tired"); }
    /** Seconds a blow against a wall leaves it reeling. */
    private static final double REELING = 1.4;
    private static boolean asked(Step s, double off) { return s.speed != 0 || s.up || s.charge || s.turn && Math.abs(off) > .05; }
    /** Free to be given something else to do. */
    boolean free() { return !led && !spent() && then.isEmpty() && (spent || ambient || in("stand") || clip.startsWith("walk") || clip.equals("run") || clip.startsWith("turn_")); }

    /** With somebody on its back, another of the same kind for each that would bring its neck or its wings down on them. */
    static String withRider(String name, boolean four) {
        return switch (name) {
            case "look_far", "head_tilt" -> "idle_look";
            case "breath_sweep" -> "breath";
            case "roar", "roar_sky" -> four ? "roar_low" : "roar";
            case "wing_stretch" -> four ? "shake_body" : name;
            case "hurt_left_buckle" -> "hurt_left";
            case "fear_back" -> "fear";
            case "exhausted_look" -> "exhausted_cough";
            case "walk_tired" -> "walk";
            default -> name;
        };
    }
    void play(String name) {
        if (name.startsWith("roar") && baby()) name = "hatch_squeak";
        if (mob.isVehicle()) name = withRider(name, mob.kind().steady());
        clip = name;
        t = 0;
        laps = 1;
        bitten = -1;
        base = leaving() || name.equals("juv_leap") ? mob.getY() : mob.getY() - mob.floorUnder(mob.getX(), mob.getZ());
        mob.showClip(name);
    }
    /** An act of its own, over whatever idle it was in. False when it is busy with another. */
    boolean act(String pool) {
        if (!free()) return false;
        ambient = spent = false;
        play(pick(pool));
        if (pool.equals("eat")) {
            laps = 2;
            then.add(new Next("eat_toss", 1));
        }
        if (pool.equals("bite")) bitten = (int) Math.round(library.clip(clip).seconds() * 20 * .42);
        return true;
    }
    /** Its head down to the ground once, to lay something there. False when it is busy. */
    boolean bends() {
        if (!free()) return false;
        ambient = spent = false;
        play("eat");
        then.add(new Next("idle", 1));
        return true;
    }
    /** The same with one clip of all, by its name. */
    boolean show(String name) {
        if (!free()) return false;
        ambient = spent = false;
        play(name);
        return true;
    }
    /** Opens the wing of its right side (1) or its left (-1) over somebody, and holds it there until {@link #uncovers()}. False when it is busy. */
    boolean covers(int side) {
        if (!free()) return false;
        ambient = spent = false;
        play(SHIELD + (side > 0 ? "right" : "left") + "_start");
        return true;
    }
    void uncovers() { if (shields() && !clip.endsWith("_end")) play(part("end")); }
    /** Something strikes it meanwhile: the wing gives under a shot, and the body under a blow. False when it is not steady yet, or still at the last one. */
    boolean braces(boolean shot) {
        if (!shields() || clip.endsWith("_start") || clip.endsWith("_end") || clip.endsWith("_blow") && t < .5 || clip.endsWith("_arrow") && t < (shot ? .2 : .1)) return false;
        play(part(shot ? "arrow" : "blow"));
        return true;
    }
    private String part(String name) { return clip.substring(0, clip.lastIndexOf('_') + 1) + name; }
    private void holds(Step s, double off, double length) {
        if (clip.endsWith("_end")) {
            if (t < length && !(t > (mob.ridden() ? .25 : FOLDED) && asked(s, off))) return;
            play("idle");
            wait = 2;
        } else if (!mob.behaviour().shield().open()) uncovers();
        else if (!clip.endsWith("_hold") && t >= length) play(part("hold"));
    }
    private boolean filling;
    boolean breathe() {
        if (!free()) return false;
        ambient = spent = false;
        play("breath_start");
        filling = true;
        then.add(new Next(pick("breath"), 1)); // and round for as long as it is held
        then.add(new Next("breath_end", 1));
        return true;
    }
    /** Comes down running, straight into its stride. */
    void landRunning(double yaw, double speed) {
        land("run", yaw, speed);
        flown = false;
    }
    /** A blow breaks into anything but a take-off, a landing or the end. With a rider up, only a heavy one does. */
    void flinch(String pool) {
        if (leaving() || in("land") || shields() || spent || rising || in("death") || mob.tickCount - flinched < 40 || mob.ridden() && !pool.equals("hurt_heavy")) return;
        flinched = mob.tickCount;
        then.clear();
        ambient = false;
        play(pick(pool));
    }
    void land(String how, double yaw, double speed) {
        then.clear();
        ambient = false;
        spent = how.equals("land_tired");
        this.yaw = yaw;
        pace = speed / mob.goes();
        fall = 0;
        airborne = 0;
        flown = true;
        play(how);
        landingFast = pace;
    }
    /** {@code falling}: it dies on the wing and comes down with the speed it had. */
    void die(boolean falling, double yaw, double speed, double rise) {
        // worn out on the ground already, it lets go from there
        boolean worn = clip.startsWith("exhausted");
        drop(falling, yaw, speed, rise);
        play(falling ? "death_fall" : worn ? "death_last" : library.pick("death", mob.getRandom().nextDouble(), pace > 8 ? Set.of("running") : Set.of()));
    }
    private void drop(boolean falling, double yaw, double speed, double rise) {
        then.clear();
        spent = ambient = rising = false;
        this.yaw = yaw;
        if (falling) {
            pace = speed / mob.goes();
            fall = rise * DT;
        }
    }
    /** Its life has given out: down where it is, or out of the sky, and there it lies. */
    void fell(boolean falling, double yaw, double speed, double rise) {
        drop(falling, yaw, speed, rise);
        play(falling ? "death_fall" : "exhausted_collapse");
    }
    boolean tumbling() { return clip.equals("death_fall"); }
    /** It lies there: it breathes hard, tries to rise and cannot. At the very last it does lift itself, to let go. */
    private void lie(double length) {
        if (tumbling()) {
            if (!mob.onGround() && !mob.isInWater() && t <= 12) return;
            mob.struckGround();
            play("exhausted_down");
        } else if (mob.lies() <= library.clip("exhausted_ease").seconds() * 20) {
            if (!clip.equals("exhausted_ease")) play("exhausted_ease");
        } else if (!LYING.contains(clip)) play("exhausted_down");
        else if (t >= length * (clip.equals("exhausted_collapse") ? 1 : 2)) play(clip.equals("exhausted_extreme") ? "exhausted_down" : "exhausted_extreme");
    }
    private static final Set<String> LYING = Set.of("exhausted_collapse", "exhausted_extreme", "exhausted_down");
    /** It was saved. Returns the ticks it takes to get to its feet, in which it does nothing else. */
    int rise() {
        then.clear();
        spent = ambient = false;
        rising = true;
        play("exhausted_ease");
        return (int) ((library.clip("exhausted_ease").seconds() + library.clip("exhausted_recover").seconds()) * 20);
    }
    boolean rising() { return rising; }
    private boolean limp() { return mob.isDeadOrDying() || mob.down(); }
    private boolean led;
    /** Something else moves it for now, and has it do this at such a pace, in blocks a second. */
    void led(String name, double yaw, double pace) {
        led = true;
        spent = ambient = flown = false;
        then.clear();
        t += DT;
        if (!name.equals(clip)) play(name);
        this.yaw = Vec.wrap(yaw);
        this.pace = pace / mob.goes();
        fall = airborne = 0;
        wait = 2;
    }
    /** It is its own again, and goes on from what it was at. */
    void released() {
        led = false;
        if (clip.equals("sad_lie")) play("lie");
    }
    void wake() {
        spent = false;
        play("idle");
    }
    private String pick(String pool) { return library.pick(pool, mob.getRandom().nextDouble(), mob.moods()); }

    void tick(Step s) {
        t += DT;
        double length = library.clip(clip).seconds();
        boolean loop = library.clip(clip).loop(), walking = clip.startsWith("walk"), running = clip.equals("run"), turning = clip.startsWith("turn_");
        double off = Vec.wrap(s.yaw - yaw), breath = mob.flight().sim.stamina;
        // heard as it fills its chest; a Boreal's ends just as the breath leaves it
        if (filling && (!clip.equals("breath_start") || mob.kind() != WyvernSpecies.BOREAL || t >= length - mob.kind().draws())) {
            filling = false;
            if (clip.equals("breath_start")) mob.voice().say(WyvernVoice.CHARGE);
        }
        if (mob.kind().breath.spring() && clip.equals("breath_start") && !mob.blowing() && !limp()) { // a tap: the tail answers it
            then.clear();
            play(pick("thorns"));
            mob.loose();
        }
        if (mob.isDeadOrDying()) {
            if (clip.equals("death_fall") && (mob.onGround() || mob.isInWater() || t > 12)) play("death");
        } else if (mob.down()) lie(length);
        else if (rising) {
            if (t >= length) {
                rising = clip.equals("exhausted_ease");
                play(rising ? "exhausted_recover" : "idle");
            }
        } else if (spent) {
            if (!spent() && asked(s, off)) wake();
            else if (t >= length && (!loop || breath > mob.flight().sim.capacity * .15)) {
                String next = SPENT.get(clip);
                if (next != null) play(next);
                else wake();
            }
        } else if (clip.equals("stunned_shake") && asked(s, off)) {
            then.clear();
            play("idle");
        } else if (shields()) holds(s, off, length);
        else if (charging()) charge(s);
        else if (gliding()) glide(s, length);
        else if (in("stand") || walking || running || turning || ambient) {
            if (s.speed != 0 || s.up || s.charge) then.clear();
            if (s.up) {
                then.clear();
                ambient = false;
                play(library.pick("takeoff", mob.getRandom().nextDouble(), with(mob.moods(), running && pace > 8, "running")));
            } else if (s.charge) {
                ambient = false;
                charged = 0;
                play("charge_start");
            } else if (s.speed != 0) {
                boolean run = s.speed > WALK * 1.6;
                if (run ? !running : !walking) play(run ? "run" : pick("walk"));
                else if (run && pace > 9 && baby() && mob.getRandom().nextInt(TRIPS) == 0) play("hatch_trip");
                else if (run && pace > 11 && WyvernAge.leaps(mob.ageDays()) && mob.onGround() && mob.getRandom().nextInt(LEAPS) == 0 && FlightRoom.clear(mob.level(), mob, core(), 1.5)) leap();
                ambient = false;
            } else if (s.turn && Math.abs(off) > (turning ? .05 : .3)) {
                String way = off > 0 ? "turn_left" : "turn_right";
                if (!clip.equals(way)) play(way);
                ambient = false;
            } else if (s.rest && !ambient && pace < .5) play("lie_down");
            else if ((walking || running) && pace < 1.2 || turning) {
                play("idle");
                wait = 2;
            } else if (ambient && t >= length * laps && !then.isEmpty()) {
                Next next = then.poll();
                play(next.clip);
                laps = next.laps;
            } else if (ambient && t >= length * laps) {
                play(pick("stand"));
                ambient = false;
                wait = 2.5 + mob.getRandom().nextDouble() * 5;
            } else if (!ambient && !walking && !running && (wait -= DT) < 0) {
                if (!play()) play(library.pick("ambient_stand", mob.getRandom().nextDouble(), with(mob.moods(), flown, "after_flight")));
                ambient = true;
                flown = false;
            }
        } else if (in("land") && t > .3 && (s.speed != 0 || s.charge)) {
            // it was told to go on: the landing becomes the first stride
            then.clear();
            if (s.charge) {
                charged = 0;
                play("charge_start");
            } else play(s.speed > WALK * 1.6 ? "run" : pick("walk"));
        } else if (leaving() && t >= LEAVES.get(clip) + .4) {
            mob.takeWing(mob.boxed() || mob.behaviour().watch().leavesNest() ? 1.5 : Math.max(pace(), 10), 8);
            return;
        } else if (in("lie")) {
            if (s.speed != 0 || s.up || s.charge || s.turn || !s.rest) play("rise");
            else if (s.sleep && t > 5) play("fall_asleep");
            else if (t >= length * 3) play(pick("lie"));
        } else if (in("sleep")) {
            if (!s.sleep || s.speed != 0 || s.up || s.charge) play("wake");
            else if (t >= length * 4) play(pick("sleep"));
        } else if (clip.startsWith("breath") && mob.ridden() && s.speed > WALK * 1.6) {
            then.clear(); // off at a run, and the fire goes out
            play("run");
        } else if (flaming() && mob.blowing()) {
            // on and on
        } else if ((flaming() && t > .25 || in("stunned") && t >= REELING || t >= length * laps - 1e-6) && (!loop || !then.isEmpty() || laps > 1)) {
            Next next = then.poll();
            if (next != null) {
                play(next.clip);
                laps = next.laps;
            } else play(switch (clip) {
                case "lie_down", "wake" -> pick("lie");
                case "fall_asleep" -> pick("sleep");
                case "breath_end" -> strolling(s) ? pick("walk") : "idle";
                default -> "idle";
            });
            wait = Math.max(wait, 2);
        }
        if (bitten >= 0 && t * 20 >= bitten) {
            bitten = -1;
            mob.bite();
        }
        if (flaming()) mob.burn(true);
        walk(s, off);
    }

    // ---- the young

    /** Ticks at a run between two of a hatchling's falls, and between two of a juvenile's leaps, about. */
    private static final int TRIPS = 200, LEAPS = 90;
    private boolean baby() { return mob.ageDays() < WyvernAge.Stage.JUVENILE.fromDay; }
    private double[] core() { return new double[]{mob.getX(), mob.getY() + mob.coreUp(), mob.getZ()}; }
    /** The young play: more the younger. False when it does as a grown one would. */
    private boolean play() {
        var random = mob.getRandom();
        if (mob.rideable() || random.nextDouble() > (baby() ? .8 : .45)) return false;
        String[] games = baby() ? BABY : YOUNG;
        play(games[random.nextInt(games.length)]);
        if (clip.equals("hatch_chase")) {
            laps = 6;
            then.add(new Next("hatch_dizzy", 1));
        }
        return true;
    }
    private static final String[] YOUNG = {"hatch_look", "hatch_play", "hatch_chase"}, BABY = {"hatch_look", "hatch_look", "hatch_play", "hatch_chase", "hatch_squeak", "hatch_flap"};

    private double glided;
    private boolean fluttered;
    boolean gliding() { return clip.startsWith("juv_") && !clip.equals("juv_walk") && !clip.equals("juv_run"); }
    /** What a clip of the young has it do in its own strides and heights, in blocks. */
    private double drawn() { return mob.getScale() * WyvernAge.legs(mob.ageDays()); }
    private double high() { return mob.getY() - mob.floorUnder(mob.getX(), mob.getZ()); }
    /** The top of its leap. */
    private double top() {
        float[] up = library.clip("juv_leap").up();
        return up[up.length - 1] / 16 * drawn();
    }
    private void leap() {
        fluttered = false;
        play("juv_leap");
    }
    private void soar() {
        glided = 0;
        play("juv_glide");
    }
    /** From the leap to the feet: it glides as long as it is high, beats its wings once to get further, and comes down on them. */
    private void glide(Step s, double length) {
        boolean stopped = mob.horizontalCollision && t > .2;
        switch (clip) {
            case "juv_leap" -> {
                if (stopped) play("juv_land");
                else if (t >= length) soar();
            }
            case "juv_flutter" -> {
                if (stopped) play("juv_land");
                else if (t >= 2 * length) soar();
            }
            case "juv_glide" -> {
                glided += DT;
                double high = high(), top = top();
                if (stopped || high < .5 * top) play("juv_land");
                else if (high < 1.3 * top && glided > 1.2 && !fluttered && s.speed != 0) {
                    fluttered = true;
                    play("juv_flutter");
                } else if (high < 1.3 * top && glided > 1.6) play("juv_land");
            }
            default -> {
                if (t >= length || t > .8 * length && s.speed != 0) play(s.speed > WALK * 1.6 ? "run" : "idle");
            }
        }
        if (mob.isInWater()) play("idle");
    }

    private static Set<String> with(Set<String> moods, boolean add, String mood) {
        if (!add) return moods;
        Set<String> more = new java.util.HashSet<>(moods);
        more.add(mood);
        return more;
    }

    /** Head down and straight ahead for as long as it is asked, until it meets something. */
    private void charge(Step s) {
        if (clip.equals("charge_start")) {
            if (t >= library.clip(clip).seconds()) play("charge");
            return;
        }
        var sim = mob.flight().sim;
        sim.stamina = Math.max(0, sim.stamina - CHARGE_COST * DT * mob.effortCost());
        LivingEntity victim = mob.ram(mob.kind().might.charge());
        boolean wall = mob.horizontalCollision && pace > 9;
        if (victim != null) {
            double side = Vec.wrap(bearing(victim.position()) - yaw);
            play(library.pick("charge_hit", mob.getRandom().nextDouble(), side > .15 ? Set.of("target_left") : side < -.15 ? Set.of("target_right") : Set.of()));
        } else if (wall) {
            mob.crash(pace());
            play("charge_hit");
            then.add(new Next(pick("stunned"), 1));
            then.add(new Next("stunned_shake", 1));
        } else if (!s.charge && charged > 8 || ++charged > LONGEST_CHARGE || sim.stamina <= 0) play(s.speed > WALK * 1.6 ? "run" : "idle");
    }
    double bearing(Vec3 to) { return Math.atan2(mob.getX() - to.x, mob.getZ() - to.z); }

    /** Ridden on at a walk while it blows. */
    private boolean strolling(Step s) { return clip.startsWith("breath") && mob.ridden() && s.speed > 0; }

    private void walk(Step s, double off) {
        boolean stepping = clip.startsWith("walk") || clip.equals("run");
        var own = library.clip(clip);
        double want = own.go() != null && !limp() ? WyvernLibrary.Clip.at(own.go(), t) * drawn() / mob.goes() : switch (clip) {
            case "charge_start" -> CHARGE * Vec.smooth(t / .45);
            case "charge" -> CHARGE * mob.swiftness();
            case "takeoff_run" -> library.clip(clip).speed() * Vec.smooth((1.2 - t) * 3);
            case "land_run" -> library.clip(clip).speed() * Vec.smooth((2 - t) * 2);
            case "death_fall" -> pace * .995;
            // a bite or a lick of flame on the run does not stop it dead
            case "bite", "bite_left", "bite_right", "bite_lunge", "bite_shake" -> Math.max(0, Math.min(s.speed, pace));
            case "death_run" -> library.clip(clip).speed() * Vec.smooth((1.4 - t) * 2);
            default -> limp() ? 0 : stepping ? s.speed : strolling(s) ? Math.min(s.speed, WALK) : 0;
        };
        boolean wet = mob.isInWater() && mob.getFluidHeight(net.minecraft.tags.FluidTags.WATER) > 1.1 * mob.getScale()
                || mob.isInLava() && mob.getFluidHeight(net.minecraft.tags.FluidTags.LAVA) > 1.1 * mob.getScale();
        if (wet) want *= .5;
        if (in("land")) want = Math.max(want, landingFast * Vec.smooth(1 - t / 1.1)); // it runs its speed off
        pace += (want - pace) * (want > pace ? clip.equals("run") ? .2 : .3 : clip.equals("run") ? .12 : .25);
        if (Math.abs(pace) < .02) pace = 0;
        if (stepping || strolling(s)) yaw += Mth.clamp(off * 4, -2.3, 2.3) * DT * (clip.equals("run") ? .8 : 1);
        else if (charging()) yaw += Mth.clamp(off * 3, -1.1, 1.1) * DT;
        else if (clip.startsWith("turn_")) yaw += Mth.clamp(off * 6, -TURN, TURN) * DT;
        else if (gliding()) yaw += Mth.clamp(off * 2, -1.2, 1.2) * DT;
        else if (own.spin() != 0) yaw += Math.toRadians(own.spin()) / own.seconds() * DT;
        else if (clip.startsWith("breath")) yaw += Mth.clamp(off * 2, -.9, .9) * DT; // the neck aims first, the body comes round
        yaw = Vec.wrap(yaw);

        if (leaving()) fall = base + LEAP * mob.getScale() * Vec.smooth((t - LEAVES.get(clip) - .45) / 1.1) - mob.getY();
        else if (own.up() != null) {
            double over = WyvernLibrary.Clip.at(own.up(), t);
            fall = clip.equals("juv_leap") ? Math.max(base + over / 16 * drawn(), mob.floorUnder(mob.getX(), mob.getZ())) - mob.getY()
                    : mob.floorUnder(mob.getX(), mob.getZ()) + base * over / own.up()[0] - mob.getY() - .02;
            if (!clip.equals("juv_leap")) fall = Math.max(fall, -.5);
        } else if (clip.equals("juv_glide")) fall = -(high() > 1.6 * top() ? 2.4 : .15 * top()) * DT;
        else if (clip.equals("juv_flutter")) fall = .18 * top() * DT;
        else if (in("land") && t < .95) // let down on its wings, not dropped
            fall = Math.max(-1.2, mob.floorUnder(mob.getX(), mob.getZ()) + base * (1 - Vec.smooth(t / .95)) - mob.getY() - .02);
        else if (wet) fall = Math.min(fall + .04, .12);
        else if (mob.onGround()) fall = -.08;
        else fall = Math.max(baby() ? -.18 : -1.6, fall - .08); // a hatchling weighs nothing, and beats what wings it has
        double[] ahead = Vec.heading(yaw, 0);
        Vec3 wanted = new Vec3(ahead[0] * pace() * DT, fall, ahead[2] * pace() * DT), from = mob.position();
        mob.setDeltaMovement(wanted);
        mob.move(MoverType.SELF, wanted);
        Vec3 moved = mob.position().subtract(from);
        if (mob.horizontalCollision && !charging()) {
            double most = moved.horizontalDistance() / DT / mob.goes() + 1;
            pace = Vec.clamp(pace, -most, most);
        }
        if (fall < 0 && moved.y > fall * .5) fall = mob.onGround() ? -.08 : moved.y;
        mob.setDeltaMovement(moved.x, mob.onGround() ? 0 : moved.y, moved.z);
        mob.setYRot(Vec.toGameYaw(yaw));
        mob.setXRot(0);
        // the ground went out from under it: a wyvern does not fall, it flies
        airborne = mob.onGround() || wet || leaving() || gliding() || in("land") && t < 1.4 ? 0 : airborne + 1;
        if (!mob.rideable()) {
            if (airborne > 4 && high() > 1.2 && !limp() && !mob.isNoAi()) {
                then.clear();
                ambient = false;
                if (!baby()) {
                    fluttered = true;
                    soar();
                } else if (!clip.equals("hatch_flap")) play("hatch_flap");
            } else if (clip.equals("hatch_flap") && !ambient && mob.onGround()) play("idle");
        } else if (airborne > (mob.ridden() ? 14 : 5) && !limp() && !mob.isNoAi() && mob.getY() - mob.floorUnder(mob.getX(), mob.getZ()) > 4) mob.takeWing(Math.max(pace(), 6), 1);
    }
}
