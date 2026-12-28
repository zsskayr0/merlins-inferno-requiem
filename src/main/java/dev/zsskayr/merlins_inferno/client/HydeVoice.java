package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLibrary;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What a Hyde says and the noise its body makes. Its gestures are picked on each machine, and so is what goes with them. It has
 * one throat: a new clip opens its mouth again, and what it was breathing stops with the clip it breathed to. Only the cry of a
 * blow and that of its death come from the server.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class HydeVoice {
    private static final Map<HydeEntity, HydeVoice> ALL = new WeakHashMap<>();

    /** A sound, how far it carries (times 16 blocks), how many ticks it takes, and whether it cuts in. */
    record Line(Supplier<SoundEvent> sound, float volume, int lasts, boolean cutsIn) {}
    private record Cue(Line line, int after) {}

    static final Line ROAR = new Line(() -> ModSounds.HYDE_ROAR.get(), 4, 60, true), CALL = new Line(() -> ModSounds.HYDE_CALL.get(), 3, 80, false),
            GROWL = new Line(() -> ModSounds.HYDE_GROWL.get(), 1.8F, 54, false), TERRITORY = new Line(() -> ModSounds.HYDE_TERRITORY.get(), 2.2F, 90, false),
            NUZZLE = new Line(() -> ModSounds.HYDE_NUZZLE.get(), 1, 42, false), QUESTION = new Line(() -> ModSounds.HYDE_QUESTION.get(), 1, 28, false),
            BITE = new Line(() -> ModSounds.HYDE_BITE.get(), 1.4F, 12, true), CHARGE = new Line(() -> ModSounds.HYDE_CHARGE.get(), 2.5F, 26, true),
            BLOOD_START = new Line(() -> ModSounds.HYDE_BLOOD_START.get(), 2.5F, 38, true), BLOOD = new Line(() -> ModSounds.HYDE_BLOOD.get(), 2, 40, false),
            MOTHER = new Line(() -> ModSounds.HYDE_MOTHER.get(), 1.4F, 64, false), CUB = new Line(() -> ModSounds.HYDE_CUB.get(), 1.4F, 20, false),
            TIRED = new Line(() -> ModSounds.HYDE_TIRED.get(), 1.2F, 5, false), SLEEP = new Line(() -> ModSounds.HYDE_SLEEP.get(), .8F, 100, false),
            CHEW = new Line(() -> ModSounds.HYDE_CHEW.get(), 1, 46, false);

    private static final Map<String, Cue> CUES = new HashMap<>();
    /** The ticks of a clip at which its jaws are widest, a breath going out at each, and how deep it is: lower and longer than recorded. */
    record Pant(float pitch, int... at) {}
    static final Map<String, Pant> PANTS = Map.of("pant", new Pant(1, 2, 10, 18, 26, 34, 42), "exhausted", new Pant(.84F, 0, 14, 29, 45, 62, 81, 94),
            "exhausted_ease", new Pant(.84F, 0, 16, 32), "exhausted_extreme", new Pant(.78F, 13, 28, 44, 58, 72, 84, 99, 113, 126), "exhausted_recover", new Pant(.88F, 0, 17));
    /** On its side with its life at risk its chest falls once in the clip it sleeps to. */
    private static final Pant FIGHTS = new Pant(.68F, 62);
    /** Ticks from a breath's first sound to its loudest. */
    private static final int DRAWN = 2;

    /** It takes off with nothing to say: only its paws are heard to push. */
    private static final Set<String> LEAPS = Set.of("jump", "jump_run", "jump_high", "child_leap", "teen_leap");

    /** What goes on for as long as the clip does. */
    private static final Map<String, Line> BREATHS = new HashMap<>();
    static {
        cue(ROAR, 8, "roar");
        cue(GROWL, 5, "growl");
        cue(GROWL, 2, "snarl");
        cue(BITE, 0, "bite", "bite_left", "bite_right", "bite_lunge", "snap");
        cue(NUZZLE, 8, "nuzzle", "trust", "pet_lean", "pet_lean_sit", "pet_lean_lie", "pet_bask");
        cue(CALL, 7, "greet", "greet_sit");
        cue(QUESTION, 8, "head_tilt", "head_tilt_sit", "curious_muzzle", "food_refuse", "food_refuse_sit", "food_refuse_lie", "food_refuse_nudge");
        cue(CUB, 12, "baby_howl", "child_roar");
        for (String clip : new String[]{"sleep_chin", "sleep_side", "sleep_curl", "baby_sleep"}) BREATHS.put(clip, SLEEP);
        for (String clip : new String[]{"eat", "eat_chew"}) BREATHS.put(clip, CHEW);
    }
    private static void cue(Line line, int after, String... names) { for (String name : names) CUES.put(name, new Cue(line, after)); }
    /** Every clip it says something to. */
    static Set<String> names() {
        var names = new java.util.HashSet<>(CUES.keySet());
        names.addAll(BREATHS.keySet());
        names.addAll(PANTS.keySet());
        names.addAll(LEAPS);
        return names;
    }

    /**
     * When it is heard to come down, as shares of one stride: twice in a walk or a trot, once in anything faster. Each paw by
     * itself is a rattle at its speed.
     */
    static final Map<String, double[]> BEATS = Map.of("walk", new double[]{0, .5}, "trot", new double[]{0, .5}, "run", new double[]{0},
            "sprint", new double[]{0}, "charge", new double[]{0}, "baby_walk", new double[]{0, .5}, "child_walk", new double[]{0, .5},
            "baby_run", new double[]{0}, "child_run", new double[]{0});
    /** Fewest ticks from one to the next: strides that come faster are heard every other time. */
    static final int STEP_GAP = 6, GALLOP_GAP = 4;
    private static final Map<String, Integer> YOUNG = Map.of("baby_walk", 4, "baby_run", 4, "child_walk", 2, "child_run", 2);
    private static final List<String> GAITS = List.of("walk", "trot", "run", "sprint", "charge");

    /** The gait a clip is, whatever its style, or null. */
    static String gait(String clip) {
        if (YOUNG.containsKey(clip)) return clip;
        String plain = clip.startsWith("dry_") ? clip.substring(4) : clip;
        for (String gait : GAITS) if (plain.equals(gait) || plain.startsWith(gait + "_")) return gait;
        return null;
    }
    /** How many strides there are in it. */
    static int strides(String clip) {
        String gait = gait(clip);
        return gait == null ? 0 : YOUNG.containsKey(clip) ? YOUNG.get(clip) : Math.max(1, Math.round(HydeLibrary.ticks(clip) / (float) HydeLibrary.ticks(gait)));
    }
    /** How many paws come down between two moments of the clip, in strides. */
    static int falls(double[] beats, double from, double to) {
        int n = 0;
        for (double beat : beats) n += (int) (Math.floor(to - beat) - Math.floor(from - beat));
        return n;
    }

    /** Beyond so many blocks from its owner it calls for them; and so far off a cub hears its mother. */
    private static final double APART = 14, HEARS = 20;
    /** Days old until which it is a cub that is called. */
    private static final double CUB_DAYS = 8;

    private String shown = "";
    private int serial, busy, roars, in, skids, thumps, lonely = 600, answers = -1;
    private Cue next;
    private Throat throat;
    private Line saying;
    private Air air;
    private final Throat.Last last = new Throat.Last();
    private double phase, clock;
    private int fell, sore, landings;
    private final Membrane membrane = new Membrane();
    private boolean met, lit, bleeds, open, howled;
    /** For one that died it calls lower and longer. */
    private static final float MOURNS = .82F;
    /** Ticks since it was last alight and since it last bled, and until it moans again. */
    private int out = 100, dry = 100, moans;

    private HydeVoice() {}

    static void forgetAll() { ALL.clear(); }

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof HydeEntity hyde && hyde.level() instanceof ClientLevel) ALL.computeIfAbsent(hyde, h -> new HydeVoice()).tick(hyde);
    }

    private void tick(HydeEntity hyde) {
        if (hyde.isSilent()) return;
        if (busy > 0) busy--;
        if (skids > 0) skids--;
        fell++;
        if (thumps > 0) thumps--;
        if (sore > 0) sore--;
        if (landings > 0) landings--;
        if (hyde.isDeadOrDying()) {
            hush();
            next = null;
            return;
        }
        HydeMotion motion = hyde.motion();
        String clip = motion.clip();
        boolean began = !clip.equals(shown) || serial != motion.serial();
        if (began) {
            if (saying != null && BREATHS.containsValue(saying) && breath(hyde, clip) != saying) hush();
            next = CUES.get(clip);
            if (next != null) in = next.after;
            // a clip only runs once it is blended in
            clock = -motion.blend() * motion.rate();
            if (!clip.equals(shown)) phase = -motion.blend() * motion.rate() / Math.max(1, HydeLibrary.ticks(clip)) * strides(clip);
            if (clip.equals("impact")) thump(hyde, 1.6F);
            if (clip.equals("brake_hard")) skid(hyde);
            if (LEAPS.contains(clip) && fell >= GALLOP_GAP) {
                fell = 0;
                play(hyde, ModSounds.HYDE_JUMP, .5F * Mth.clamp(hyde.getScale(), .2F, 1.2F), .9F + hyde.getRandom().nextFloat() * .1F);
            }
            shown = clip;
            serial = motion.serial();
        }
        if (roars > 0 && --roars == 0) say(hyde, ROAR);
        if (next != null && in-- <= 0) {
            say(hyde, next.line == GROWL && clip.equals("growl") && !hyde.owned() ? TERRITORY : next.line);
            next = null;
        }
        if (motion.howls() && !howled) say(hyde, CALL, MOURNS);
        howled = motion.howls();
        double before = clock;
        clock += motion.rate();
        Pant pant = pant(hyde, clip);
        Line breath = breath(hyde, clip);
        if (pant != null) {
            if (reached(clip, before, clock, DRAWN, pant.at)) say(hyde, TIRED, pant.pitch);
        } else if (breath != null) {
            // it snores as its chest begins to rise, once each time
            if (breath != SLEEP || reached(clip, before, clock, 0, 0)) say(hyde, breath);
        } else if (next == null) keepInTouch(hyde, clip);
        body(hyde, motion, clip);
    }
    /** On its side with its life at risk it does not sleep: it fights for breath. */
    private static Pant pant(HydeEntity hyde, String clip) { return hyde.down() && BREATHS.get(clip) == SLEEP ? FIGHTS : PANTS.get(clip); }
    private static Line breath(HydeEntity hyde, String clip) {
        Line line = BREATHS.get(clip);
        return line == SLEEP && hyde.down() ? null : line;
    }
    /** Whether the clip, run from one moment to the next, comes to so many ticks before one of these; over and over if it loops. */
    static boolean reached(String clip, double from, double to, int early, int... marks) {
        double length = HydeLibrary.ticks(clip);
        if (to < 0 || to >= length && !HydeLibrary.loops(clip)) return false;
        // what its first ticks are due for is due as it begins
        from = Math.max(from, -1e-9);
        for (int mark : marks) {
            double at = Math.max(0, mark - early) / length;
            if (Math.floor(to / length - at) > Math.floor(from / length - at)) return true;
        }
        return false;
    }

    // ---- far from one another

    /** Now and then, at rest: a mother to her cub, who answers, and one that is parted from its owner or has nobody. */
    private void keepInTouch(HydeEntity hyde, String clip) {
        if (answers >= 0 && answers-- == 0) say(hyde, CUB);
        if (!hyde.movementState().equals(HydeMovementState.IDLE) || hyde.isVehicle() || !clip.startsWith("idle") && !clip.startsWith("look_around") && !clip.startsWith("listen")) return;
        if (--lonely > 0) return;
        var random = hyde.getRandom();
        lonely = 1800 + random.nextInt(2400);
        if (hyde.young()) return;
        if (hyde.female()) {
            HydeEntity cub = null;
            for (HydeEntity one : hyde.level().getEntitiesOfClass(HydeEntity.class, hyde.getBoundingBox().inflate(HEARS), o -> o != hyde && o.ageDays() < CUB_DAYS && o.isAlive() && !o.down()))
                if (cub == null || one.distanceToSqr(hyde) < cub.distanceToSqr(hyde)) cub = one;
            if (cub != null) {
                HydeVoice other = ALL.get(cub);
                if (say(hyde, MOTHER) && other != null && !cub.motion().life().asleep()) other.answers = 50 + random.nextInt(20);
                return;
            }
        }
        var owner = hyde.getOwner();
        if (!hyde.owned() || owner != null && owner.distanceToSqr(hyde) > APART * APART) say(hyde, CALL);
    }

    // ---- its body

    private void body(HydeEntity hyde, HydeMotion motion, String clip) {
        HydeMovementState state = hyde.movementState();
        double days = hyde.ageDays();
        float size = hyde.getScale(), weight = Mth.clamp(size, .2F, 1.2F);
        fire(hyde, weight);
        if (state == HydeMovementState.DRIFT_LEFT || state == HydeMovementState.DRIFT_RIGHT) skid(hyde);
        String gait = hyde.onGround() && !hyde.isInWater() ? gait(clip) : null;
        if (gait != null) {
            double before = phase;
            phase += motion.rate() * strides(clip) / Math.max(1, HydeLibrary.ticks(clip));
            int falls = before < 0 ? 0 : falls(BEATS.get(gait), before, phase);
            boolean gallops = gait.equals("charge");
            if (falls > 0 && fell >= (gallops ? GALLOP_GAP : STEP_GAP)) {
                fell = 0;
                play(hyde, gallops ? ModSounds.HYDE_GALLOP : ModSounds.HYDE_STEP, switch (gait) {
                    case "charge" -> .55F;
                    case "sprint", "run", "trot" -> .36F;
                    default -> .26F;
                } * weight, .94F + hyde.getRandom().nextFloat() * .12F);
            }
        }
        boolean glides = state == HydeMovementState.GLIDE;
        if (glides && !open && hyde.getPatagiumOpen(1) > .5F) {
            open = true;
            // one still dying away takes the wind up again by itself
            if (air == null || !Minecraft.getInstance().getSoundManager().isActive(air)) Minecraft.getInstance().getSoundManager().play(air = new Air(hyde));
        } else if (!glides) open = false;
        if (membrane.opens(glides)) play(hyde, ModSounds.HYDE_MEMBRANE, .9F * weight, 1);
    }
    /** It cries out as it sets off, and only then: while it stays alight it takes up its charge again without a word. */
    private void fire(HydeEntity hyde, float weight) {
        boolean burns = hyde.flame() != HydeFlame.Burn.OFF, blood = hyde.bleeding();
        if (!met) lit = burns;
        met = true;
        if (burns && !lit && out > 10) {
            play(hyde, ModSounds.HYDE_IGNITE, 1.6F * weight, .96F + hyde.getRandom().nextFloat() * .08F);
            say(hyde, CHARGE);
        } else if (!burns && lit) play(hyde, ModSounds.HYDE_QUENCH, .9F * weight, .96F + hyde.getRandom().nextFloat() * .08F);
        lit = burns;
        out = burns ? 0 : out + 1;
        if (blood && !bleeds) {
            if (dry > 60) say(hyde, BLOOD_START);
            moans = busy + 8;
            Minecraft.getInstance().getSoundManager().play(new Blood(hyde));
        }
        bleeds = blood;
        dry = blood ? 0 : dry + 1;
        if (blood && --moans <= 0 && say(hyde, BLOOD)) moans = 46 + hyde.getRandom().nextInt(23);
    }
    /**
     * The cry of a blow comes from the server, one for each. It is let through once in a while, and what it was saying breaks
     * off for it; never while it bleeds, as the blood it gives is taken as damage twice a second and it moans through that.
     */
    @SubscribeEvent static void yelps(PlaySoundEvent event) {
        var sound = event.getOriginalSound();
        if (!sound.getLocation().equals(ModSounds.HYDE_HURT.getId())) return;
        HydeEntity hurt = null;
        // the sound is where the server has it, which at a run is some way off from where it is drawn
        double near = LAG * LAG;
        for (HydeEntity hyde : ALL.keySet()) {
            double off = hyde.distanceToSqr(sound.getX(), sound.getY(), sound.getZ());
            if (off >= near) continue;
            near = off;
            hurt = hyde;
        }
        if (hurt == null) return;
        HydeVoice voice = ALL.get(hurt);
        if (hurt.bleeding() || voice.sore > 0) {
            event.setSound(null);
            return;
        }
        voice.sore = SORE + hurt.getRandom().nextInt(SORE / 2);
        voice.hush();
        voice.next = null;
        voice.roars = 0;
        voice.busy = 10;
    }
    /** Ticks at least between one cry of pain and the next, and blocks it may be from where the server cried it. */
    private static final int SORE = 100, LAG = 12;
    private void skid(HydeEntity hyde) {
        if (skids > 0) return;
        skids = 22;
        play(hyde, ModSounds.HYDE_SKID, .9F * Mth.clamp(hyde.getScale(), .2F, 1.2F), 1);
    }
    private void thump(HydeEntity hyde, float volume) {
        if (thumps > 0) return;
        thumps = 5;
        play(hyde, ModSounds.HYDE_IMPACT, volume, 1);
    }
    /** It roars as it goes on with what it does: once its jaws are open. */
    static void roars(HydeEntity hyde) {
        HydeVoice voice = ALL.get(hyde);
        if (voice != null) voice.roars = 6;
    }
    /** It has run somebody over. */
    static void rammed(HydeEntity hyde) {
        HydeVoice voice = ALL.get(hyde);
        if (voice != null) voice.thump(hyde, 2);
    }
    /** It has come down, from nought to 1 as hard as it can. */
    static void landed(HydeEntity hyde, double hard) {
        float weight = Mth.clamp(hyde.getScale(), .2F, 1.2F);
        HydeVoice voice = ALL.get(hyde);
        if (voice != null) {
            // hopping over rough ground is not a string of landings
            if (hard <= .5 && voice.landings > 0) return;
            voice.landings = 20;
        }
        if (hard > .5) play(hyde, ModSounds.HYDE_LAND_HARD, (float) (.6 + 1.2 * hard) * weight, 1);
        else play(hyde, ModSounds.HYDE_LAND, (float) (.35 + hard) * weight, 1);
    }
    /** A smaller body sounds lighter. */
    private static void play(HydeEntity hyde, Supplier<SoundEvent> sound, float volume, float pitch) {
        if (!hyde.isSilent()) hyde.level().playLocalSound(hyde, sound.get(), SoundSource.NEUTRAL, volume, pitch * (1 + .5F * Math.max(0, 1 - hyde.getScale())));
    }

    // ---- its throat

    private boolean say(HydeEntity hyde, Line line) { return say(hyde, line, 1); }
    private boolean say(HydeEntity hyde, Line line, float deep) {
        if (busy > 0 && !line.cutsIn) return false;
        hush();
        busy = line.lasts;
        saying = line;
        // a cub's own line was recorded as small as it is
        float pitch = line == CUB ? 1 : deep * HydeAge.voice(hyde.ageTicks());
        Minecraft.getInstance().getSoundManager().play(throat = new Throat(hyde, last, line.sound.get(), line.volume, pitch * (.96F + hyde.getRandom().nextFloat() * .08F)));
        return true;
    }
    private void hush() {
        if (throat != null) throat.hush();
        throat = null;
        saying = null;
        busy = 0;
    }

    /** The low roar of the fire that feeds on it, for as long as it bleeds. */
    private static final class Blood extends AbstractTickableSoundInstance {
        private final HydeEntity hyde;

        Blood(HydeEntity hyde) {
            super(ModSounds.HYDE_BLOOD_FIRE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.hyde = hyde;
            looping = true;
            delay = 0;
            volume = .02F;
            follow();
        }
        private void follow() {
            x = hyde.getX();
            y = hyde.getY() + 1;
            z = hyde.getZ();
        }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            boolean burns = !hyde.isRemoved() && hyde.isAlive() && hyde.bleeding();
            volume += ((burns ? .5F : 0) - volume) * .25F;
            if (!burns && volume < .02F) stop();
            else follow();
        }
    }

    /** When its membrane is heard to snap open: once in a real glide, not at each rise of the ground it leaves with the key held. */
    static final class Membrane {
        /** Ticks a glide has to last, and ticks on the ground or falling before the next one is another. */
        static final int HELD = 4, SHUT = 40;
        private int aloft, shut = SHUT;
        private boolean heard;

        boolean opens(boolean glides) {
            if (!glides) {
                aloft = 0;
                if (++shut >= SHUT) heard = false;
                return false;
            }
            shut = 0;
            if (heard || ++aloft < HELD) return false;
            return heard = true;
        }
    }

    /** The air past its open membrane, for as long as it glides. */
    private static final class Air extends AbstractTickableSoundInstance {
        private final HydeEntity hyde;

        Air(HydeEntity hyde) {
            super(ModSounds.HYDE_GLIDE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.hyde = hyde;
            looping = true;
            delay = 0;
            volume = .01F;
            tick();
        }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            boolean glides = !hyde.isRemoved() && hyde.isAlive() && hyde.movementState() == HydeMovementState.GLIDE;
            if (!glides && volume < .03F && !Float.isNaN(volume)) {
                stop();
                return;
            }
            x = hyde.getX();
            y = hyde.getY() + 1;
            z = hyde.getZ();
            Vec3 went = new Vec3(hyde.getX() - hyde.xo, hyde.getY() - hyde.yo, hyde.getZ() - hyde.zo);
            double fast = Math.min(40, went.length() * 20);
            volume += ((glides ? (float) Math.min(.95, fast * fast / 900) : 0) - volume) * .12F;
            pitch = (float) (.65 + fast / 95);
        }
    }
}
