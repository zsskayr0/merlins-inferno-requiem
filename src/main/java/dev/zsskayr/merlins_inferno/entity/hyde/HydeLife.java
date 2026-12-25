package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * What a Hyde does with itself when nothing is asked of it: how it stands, sits, lies and sleeps, the small things it
 * does in between, and how it answers its owner. Client only, advanced once per tick by {@link HydeMotion}; it picks
 * clips and never touches movement, orders or the bond.
 *
 * <p>Postures are places, and the clips between them are the only roads: it cannot be lying down without having lain
 * down. The moment it has to move, {@link #interrupt} lets go of all of it at once and the gait blends in.</p>
 */
public final class HydeLife {
    /** One-off moments the server reports. */
    public enum Event { PETTED, FED, ATE, REFUSED, ROAR, PLAY, JOY }

    /** Who it is. The tags are those of {@link HydeLibrary}: personality, traits, age, friendship, wild or tame. */
    public record Persona(int seed, Set<String> tags) {
        public static final Persona PLAIN = new Persona(1, Set.of("calm", "adult", "wild"));
        public boolean is(String tag) { return tags.contains(tag); }
    }

    /** What is going on around it. Stamina and health are shares of the maximum, distance is to its owner. */
    public record Scene(double stamina, double health, double owner, boolean ridden, boolean equipped, boolean night) {
        public static final Scene QUIET = new Scene(1, 1, Double.MAX_VALUE, false, false, false);
    }

    enum Posture {
        STAND, SIT, LIE, CHIN, SIDE, CURL;
        boolean down() { return ordinal() >= LIE.ordinal(); }
        boolean asleep() { return ordinal() >= CHIN.ordinal(); }
    }

    private static final double WOUNDED = .25, WINDED = .30, RECOVERED = .55, NEAR = 4.5, RETURNED = 8, AWAY = 16;

    private Persona persona = Persona.PLAIN;
    private Scene scene = Scene.QUIET;
    private Random random = new Random(1);
    private String style = "plain";
    private Posture posture = Posture.STAND, arriving;
    private boolean settled, gesture, winded;
    /** Ticks the clip that got it up off the ground should take to blend in. */
    private int rising;
    private String clip = "idle", loop, then, performing, answer;
    /** How it settled in this posture: it goes back to it after a gesture. */
    private String stance;
    private int left, settle, gap, doze, asleep, fade = 4, serial, apart, waiting, fight;
    private Event pending;
    private boolean greeting;
    private final Deque<String> recent = new ArrayDeque<>();
    private final Map<String, String> previous = new java.util.HashMap<>();

    public HydeLife() { clocks(); }

    void persona(Persona next) {
        if (next.equals(persona)) return;
        if (next.seed() != persona.seed()) random = new Random(next.seed() * 31L + 7);
        persona = next;
        // Build and years, not a whim: the same one for the same animal, until one of them changes.
        var weights = HydeLibrary.weights("gait", persona.tags());
        style = weights.isEmpty() ? "plain" : draw(weights, new Random(persona.seed() * 7919L));
        clocks();
    }
    Persona persona() { return persona; }

    void scene(Scene next) {
        if (next.ridden() != scene.ridden()) {
            // With somebody on its back, or rid of them, what it was doing may not fit any more.
            stance = null;
            settle = 0;
            if (gesture) left = 0;
        }
        if (next.equipped() && !scene.equipped() && posture == Posture.SIDE) asleep = 0;
        scene = next;
        winded = next.stamina() < (winded ? RECOVERED : WINDED);
        if (fight > 0) fight--;
        if (next.owner() > AWAY) apart++;
        else if (next.owner() < RETURNED) {
            if (apart >= 200 && persona.is("tame")) greeting = true;
            apart = 0;
        }
    }

    /** A blow struck or taken: it stays on guard for a while. */
    void fight() { fight = 120; }
    void on(Event event) {
        pending = event;
        waiting = 0;
    }

    boolean wounded() { return scene.health() < WOUNDED; }
    boolean winded() { return winded; }
    boolean ridden() { return scene.ridden(); }
    public boolean asleep() { return posture.asleep() && arriving == null; }
    /** Free to look around: not asleep, and not using its head for something else. */
    public boolean attentive() { return !asleep() && arriving == null && !gesture; }
    /** It is answering something with the whole of its body. */
    boolean answers() { return gesture && clip.equals(answer); }
    Posture posture() { return posture; }
    /** {@code plain}, {@code fluid}, {@code heavy} or {@code loose}. */
    String style() { return style; }
    int fade() { return fade; }
    /** Changes whenever a clip begins, also when it is the one that was already playing. */
    int serial() { return serial; }

    // ---- at rest

    /** The clip for a Hyde that the server has standing, sitting or lying somewhere. */
    String rest(HydeMovementState state) {
        performed();
        Posture want = state == HydeMovementState.SIT ? Posture.SIT : state == HydeMovementState.LIE ? Posture.LIE : Posture.STAND;
        if (!settled) {
            // First seen like this: it has been here for a while.
            settled = true;
            posture = want;
        }
        if (left > 0) {
            left--;
            if (gesture && !at(want)) left = 0;
            if (left > 0) return clip;
            if (arriving != null) posture = arriving;
            arriving = null;
            loop = null;
            gesture = false;
            if (then != null && at(want)) {
                String next = then;
                then = null;
                return gesture(next, 3);
            }
            then = null;
        }
        if (!at(want)) return towards(want);
        if (answer()) return clip;
        if (posture.asleep()) return sleep();

        String must = posture != Posture.STAND ? null : wounded() ? "wounded" : fight > 0 ? "guard" : winded ? "pant" : null;
        if (must != null) return hold(must, 6);
        if (loop == null || settle-- <= 0 || posture == Posture.STAND && loop.equals("guard")
                || loop.equals("pant") || loop.equals("wounded")) {
            if (loop == null && stance != null && settle > 0) return hold(stance, 4);
            settle = 400 + random.nextInt(600);
            stance = switch (posture) {
                case SIT -> "sit";
                case LIE -> pick("lie");
                default -> pick("stand");
            };
            return hold(stance, loop == null ? 4 : 14);
        }
        if (gap-- <= 0) {
            gap = (int)((90 + random.nextInt(170)) * HydeLibrary.pace("gap", tags()));
            String next = pick("ambient_" + place());
            if (next != null) return gesture(next, 5);
        }
        if (posture == Posture.LIE && doze-- <= 0) {
            clocks();
            return switch (pick("sleep")) {
                case "sleep_side" -> pass("roll_side", Posture.SIDE, 5);
                case "sleep_curl" -> pass("curl_up", Posture.CURL, 5);
                default -> pass("doze_off", Posture.CHIN, 5);
            };
        }
        return clip;
    }

    private boolean at(Posture want) { return want == Posture.LIE ? posture.down() : posture == want; }
    private String place() { return posture == Posture.STAND ? "stand" : posture == Posture.SIT ? "sit" : "lie"; }

    private String towards(Posture want) {
        return switch (posture) {
            case STAND -> pass("sit_down", Posture.SIT, 4);
            case SIT -> want == Posture.LIE ? pass("lie_down", Posture.LIE, 3) : pass("sit_rise", Posture.STAND, 4);
            case LIE, CHIN -> pass("lie_rise", Posture.STAND, 5);
            case SIDE -> pass("side_rise", Posture.LIE, 3);
            case CURL -> pass("curl_rise", Posture.LIE, 3);
        };
    }

    private String sleep() {
        if (asleep-- <= 0) {
            clocks();
            return rouse();
        }
        if (posture == Posture.SIDE && gap-- <= 0) {
            gap = 500 + random.nextInt(900);
            // It dreams where it lies: still asleep, still in the same posture.
            begin("sleep_twitch", 3);
            left = HydeLibrary.ticks(clip) + fade;
            return clip;
        }
        return hold(posture == Posture.CHIN ? "sleep_chin" : posture == Posture.SIDE ? "sleep_side" : persona.is("tiny") ? "baby_sleep" : "sleep_curl", 4);
    }

    private String rouse() {
        return posture == Posture.CHIN ? pass("wake", Posture.LIE, 3) : towards(Posture.LIE);
    }

    /** A hand on its head, food held out, its owner back: what it was told about, as soon as it can. */
    private boolean answer() {
        if (pending == null && !greeting) return false;
        if (++waiting > 120) {
            pending = null;
            greeting = false;
            waiting = 0;
            return false;
        }
        if (posture.asleep()) {
            rouse();
            return true;
        }
        String next = pick((pending == null ? "greet_" : switch (pending) {
            case FED -> "food_";
            case PETTED -> "pet_";
            case REFUSED -> "refuse_";
            case ROAR -> "roar_";
            case PLAY -> "play_";
            case JOY -> "joy_";
            case ATE -> "greet_";
        }) + place());
        if (pending == null) greeting = false;
        pending = null;
        waiting = 0;
        if (next == null) return false;
        answer = gesture(next, 4);
        gap = Math.max(gap, 60);
        return true;
    }

    private void clocks() {
        gap = (int)((60 + random.nextInt(140)) * HydeLibrary.pace("gap", tags()));
        doze = (int)((400 + random.nextInt(600)) * HydeLibrary.pace("doze", tags()));
        asleep = 1600 + random.nextInt(3200);
    }

    // ---- called away

    /** Something else has the body now. Returns how many ticks the next clip should take to blend in, 0 if it was on its feet. */
    int interrupt() {
        if (performing != null) {
            int blend = rising;
            rising = 0;
            return blend;
        }
        if (!settled || posture == Posture.STAND && arriving == null && loop == null && left == 0) {
            settled = true;
            return 0;
        }
        int blend = arriving == Posture.STAND || posture == Posture.STAND && arriving == null ? 3
                : posture == Posture.SIT || arriving == Posture.SIT ? 6 : posture == Posture.SIDE || posture == Posture.CURL ? 10 : 8;
        posture = Posture.STAND;
        arriving = null;
        loop = then = stance = null;
        gesture = false;
        left = 0;
        gap = Math.max(gap, 50);
        return blend;
    }

    /** Its strength gave out: whatever it was at is over. */
    void collapse() {
        interrupt();
        performed();
        posture = Posture.STAND;
        arriving = null;
        loop = then = stance = null;
        gesture = greeting = false;
        pending = null;
        left = rising = 0;
        settled = true;
    }
    /** It gets up from where it fell: off its side, and then off its belly. */
    void raise() {
        collapse();
        posture = Posture.SIDE;
    }

    /** It swallowed what it had in its jaws. */
    String swallow() {
        after("eat_swallow", 3);
        then = "lick_muzzle";
        return clip;
    }

    /** A baby that pulled up too fast: over its own hands and down on its chin. Most of the time it only stops. */
    boolean trip() {
        if (random.nextInt(3) != 0) return false;
        after("baby_trip", 1);
        return true;
    }

    /** It lifts its muzzle from the pool it was drinking at. */
    String rise() {
        after("drink_rise", 3);
        return clip;
    }

    /** Its wind is back: up out of the stance it was blowing in. */
    String recover(int blend) {
        after("exhausted_recover", blend);
        return clip;
    }

    /** What ends something it did head down, on its feet. */
    private void after(String name, int blend) {
        posture = Posture.STAND;
        arriving = null;
        settled = true;
        performing = null;
        gesture(name, blend);
    }

    /** Draws on one pool for as long as a state lasts: warnings, eating. Loops play a few rounds. */
    String perform(String pool) {
        if (!pool.equals(performing)) {
            rising = performing == null ? interrupt() : 0;
            performing = pool;
            left = 0;
        }
        if (--left > 0) return clip;
        String next = pick(pool);
        if (!next.equals(clip) || !HydeLibrary.loops(next)) begin(next, 4);
        left = HydeLibrary.ticks(next) * (HydeLibrary.loops(next) ? 1 + random.nextInt(2) : 1) + fade;
        return clip;
    }
    /** Ends {@link #perform}, so the next rest starts from standing. */
    void performed() {
        if (performing == null) return;
        performing = null;
        left = 0;
        loop = null;
    }

    // ---- playing

    private String begin(String name, int blend) {
        clip = name;
        fade = blend;
        serial++;
        return clip;
    }
    private String hold(String name, int blend) {
        if (!name.equals(loop) || !name.equals(clip)) begin(name, blend);
        loop = name;
        return clip;
    }
    private String gesture(String name, int blend) {
        begin(name, blend);
        gesture = true;
        left = HydeLibrary.ticks(name) + blend;
        // Round and round, and then the world goes on without it.
        if (name.equals("baby_chase")) then = "baby_dizzy";
        return clip;
    }
    private String pass(String name, Posture to, int blend) {
        begin(name, blend);
        gesture = false;
        arriving = to;
        stance = null;
        left = HydeLibrary.ticks(name) + blend;
        return clip;
    }

    // ---- choosing

    Set<String> tags() {
        Set<String> tags = new HashSet<>(persona.tags());
        if (scene.owner() < NEAR) tags.add("near");
        if (winded) tags.add("tired");
        if (scene.ridden()) tags.add("ridden");
        if (scene.equipped()) tags.add("equipped");
        if (scene.night()) tags.add("night");
        return tags;
    }

    /**
     * One clip by weight, or null when nothing fits. The last two gestures are left out while there is anything else;
     * a stance, a warning or a bite it has just used only becomes less likely, or the rare ones would be forced to come
     * round. How it walks and lands depends on it alone.
     */
    String pick(String pool) {
        var weights = HydeLibrary.weights(pool, tags());
        if (weights.isEmpty()) return null;
        if (pool.equals("walk") || pool.equals("land")) return draw(weights, random);
        boolean gestures = pool.startsWith("ambient");
        var fresh = new java.util.LinkedHashMap<>(weights);
        if (gestures) fresh.keySet().removeIf(c -> recent.contains(root(c)));
        else fresh.replaceAll((c, w) -> c.equals(previous.get(pool)) ? w * .25 : w);
        String chosen = draw(fresh.isEmpty() ? weights : fresh, random);
        if (gestures) {
            recent.addLast(root(chosen));
            if (recent.size() > 2) recent.removeFirst();
        } else previous.put(pool, chosen);
        return chosen;
    }

    /** The same gesture, whatever it was sitting on. */
    private static String root(String clip) {
        return clip.endsWith("_sit") || clip.endsWith("_lie") ? clip.substring(0, clip.length() - 4) : clip;
    }

    private static String draw(Map<String, Double> weights, Random random) {
        double roll = random.nextDouble() * weights.values().stream().mapToDouble(Double::doubleValue).sum();
        String last = null;
        for (var e : weights.entrySet()) {
            last = e.getKey();
            if ((roll -= e.getValue()) < 0) break;
        }
        return last;
    }
}
