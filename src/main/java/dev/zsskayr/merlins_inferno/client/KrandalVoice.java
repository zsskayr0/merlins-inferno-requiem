package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What a Krandal says and the noise its body makes, by the clip it is seen in, as {@link HydeVoice} does for the Hyde. One throat: what it says next cuts off
 * what it was saying. Only the cry of a blow and that of its death come from the server.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class KrandalVoice {
    private static final Map<KrandalEntity, KrandalVoice> ALL = new WeakHashMap<>();

    /** A sound, and how far it carries (times 16 blocks) from one the size of the drawn model. */
    enum Line {
        ROAR(() -> ModSounds.KRANDAL_ROAR.get(), 5), GROWL(() -> ModSounds.KRANDAL_GROWL.get(), 2.2F), HISS(() -> ModSounds.KRANDAL_HISS.get(), 1.8F),
        BITE(() -> ModSounds.KRANDAL_BITE.get(), 1.8F), CLACK(() -> ModSounds.KRANDAL_CLACK.get(), 2), CHEW(() -> ModSounds.KRANDAL_CHEW.get(), 1.2F),
        CONTENT(() -> ModSounds.KRANDAL_CONTENT.get(), 1), SLEEP(() -> ModSounds.KRANDAL_SLEEP.get(), .8F),
        SURFACE(() -> ModSounds.KRANDAL_SURFACE.get(), .9F), GASP(() -> ModSounds.KRANDAL_SURFACE.get(), .7F);

        final Supplier<SoundEvent> sound;
        final float volume;
        Line(Supplier<SoundEvent> sound, float volume) {
            this.sound = sound;
            this.volume = volume;
        }
    }
    /** Said so many ticks into the clip; and again, if it goes on, after so many more and up to half as many again, but for a breath, which keeps its beat. 0 is once. */
    record Cue(Line line, int after, int again) {}

    static final Map<KrandalClip, Cue> CUES = new EnumMap<>(KrandalClip.class);
    static {
        cue(Line.ROAR, 6, 0, ROAR, JUV_ROAR);
        cue(Line.GROWL, 4, 0, GROWL, THREAT_START, SUBMIT_REJECT);
        cue(Line.HISS, 45, 160, THREAT);
        cue(Line.CLACK, 6, 0, JAW_CLACK);
        cue(Line.CHEW, 5, 0, FEED, SUBMIT_ACCEPT);
        cue(Line.CONTENT, 10, 0, SUBMIT_BOND, HATCH_SQUEAK, TAD_CALL);
        cue(Line.CONTENT, 120, 500, TAMED_IDLE);
        cue(Line.SLEEP, 30, 110, BELLY_REST, REST_WATCH, HATCH_SLEEP, TAD_SLEEP);
        // fallen it blows as its chest goes down, twice in a loop of either; up again, once with all it has
        cue(Line.GASP, 20, LIE_FALLEN.ticks / 2, LIE_FALLEN);
        cue(Line.GASP, 26, ADRIFT.ticks / 2, ADRIFT);
        cue(Line.SURFACE, 56, 0, HAUL_UP);
        cue(Line.SURFACE, 60, 0, RIGHT_ITSELF);
        // the jaws of both recordings meet a tick or two in, and the blow lands on the clip's cue
        for (KrandalClip clip : new KrandalClip[]{BITE, BITE_HEAVY, LUNGE_BITE, SEIZE, BITE_SIDE_LEFT, BITE_SIDE_RIGHT, SWIM_BITE, AMBUSH})
            CUES.put(clip, new Cue(Line.BITE, clip.cue - 2, 0));
    }
    private static void cue(Line line, int after, int again, KrandalClip... clips) { for (KrandalClip clip : clips) CUES.put(clip, new Cue(line, after, again)); }

    /** A noise its body makes, so many ticks into a clip. */
    record Noise(Supplier<SoundEvent> sound, float volume, int after) {}

    static final Map<KrandalClip, Noise> NOISES = new EnumMap<>(KrandalClip.class);
    static {
        // the air is loudest some five ticks in, as the tail goes by
        for (KrandalClip clip : new KrandalClip[]{TAIL_WHIP_LEFT, TAIL_WHIP_RIGHT, TAIL_SPIN})
            NOISES.put(clip, new Noise(() -> ModSounds.KRANDAL_TAIL.get(), 1.5F, clip.cue - 5));
        for (KrandalClip clip : new KrandalClip[]{DEATH_ROLL_LEFT, DEATH_ROLL_RIGHT, JUV_ROLL}) NOISES.put(clip, new Noise(() -> ModSounds.KRANDAL_ROLL.get(), 1.8F, 3));
        NOISES.put(COLLAPSE, new Noise(() -> ModSounds.KRANDAL_LAND.get(), 1, 28));
        NOISES.put(HAUL_UP, new Noise(() -> ModSounds.KRANDAL_LAND.get(), .7F, 43));
        NOISES.put(RIGHT_ITSELF, new Noise(() -> ModSounds.KRANDAL_TAIL.get(), 1.1F, 32));
        NOISES.put(TAIL_RATTLE, new Noise(() -> ModSounds.KRANDAL_SWEEP.get(), 1.2F, 4));
        NOISES.put(UNDERWATER_BURST, new Noise(() -> ModSounds.KRANDAL_BURST.get(), 1.6F, 4));
    }
    /** How many times its feet come down in one clip, evenly, the first as it begins: two together, across from one another. */
    static int beats(KrandalClip clip) {
        return switch (clip) {
            case WALK_SLOW, WALK, SPRINT, BACKPEDAL, TURN_LEFT, TURN_RIGHT, STEP_UP, STEP_DOWN -> 2;
            case JUV_WALK, JUV_RUN -> 4;
            case HATCH_WALK, HATCH_RUN -> 8;
            default -> 0;
        };
    }

    /** Blocks it has to come down for the fall to be heard, and ticks out of the lava before going back in is. */
    private static final double FALL = 1.5;
    private static final int OUT = 6;
    /** Ticks it has to have been down in the lava to blow as it comes up. */
    private static final int HELD = 30;
    /** Fewest ticks from one footfall to the next, or at its fastest they run into a rattle. */
    private static final int STEP_GAP = 8, RUN_GAP = 5;

    private final Throat.Last last = new Throat.Last();
    private KrandalClip shown;
    private int serial, in = -1, wait = -1, out = OUT, fell, under;
    private double steps, peak;
    private boolean met;
    private Medium medium = Medium.LAND;
    private Flow swim, deep;
    private Throat throat;
    private Line saying;

    private KrandalVoice() {}

    static void forgetAll() { ALL.clear(); }

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof KrandalEntity krandal && krandal.level() instanceof ClientLevel) ALL.computeIfAbsent(krandal, k -> new KrandalVoice()).tick(krandal);
    }

    private void tick(KrandalEntity krandal) {
        if (krandal.isSilent() || krandal.isDeadOrDying()) {
            hush();
            return;
        }
        // the cry itself comes from the server; a blow breaks off what it says at ease, and no threat
        if (krandal.hurtTime > 0 && (saying == Line.SLEEP || saying == Line.CONTENT || saying == Line.CHEW)) hush();
        var motion = krandal.motion();
        KrandalClip clip = motion.clip();
        Cue cue = CUES.get(clip);
        if (clip != shown || serial != motion.serial()) {
            // what it breathes at rest stops as it gets up
            if (saying == Line.SLEEP && (cue == null || cue.line != Line.SLEEP)) hush();
            in = cue == null ? -1 : cue.after;
            Noise noise = NOISES.get(clip);
            wait = noise == null ? -1 : noise.after;
            // the feet are only where the clip has them once it is blended in
            if (clip != shown) steps = -motion.blend() * beats(clip) / (double) clip.ticks;
            shown = clip;
            serial = motion.serial();
        }
        body(krandal, clip, motion.rate());
        if (cue == null || in < 0 || in-- > 0) return;
        say(krandal, cue.line);
        in = cue.again == 0 ? -1 : cue.line == Line.GASP ? cue.again - 1 : cue.again + krandal.getRandom().nextInt(cue.again / 2);
    }

    // ---- its body

    private void body(KrandalEntity krandal, KrandalClip clip, double rate) {
        Medium now = krandal.medium();
        Noise noise = NOISES.get(clip);
        if (noise != null && wait >= 0 && wait-- == 0)
            // out of the lava a roll churns nothing: the tail is heard going round
            play(krandal, noise.sound.get() == ModSounds.KRANDAL_ROLL.get() && !now.lava() ? ModSounds.KRANDAL_TAIL : noise.sound, noise.volume);
        fell++;
        int beats = beats(clip);
        if (beats > 0) {
            double before = steps;
            steps += rate * beats / clip.ticks;
            boolean runs = clip == SPRINT || clip == JUV_RUN || clip == HATCH_RUN;
            if (now == Medium.LAND && Math.floor(steps) > Math.floor(before) && steps >= 0 && fell >= (runs ? RUN_GAP : STEP_GAP)) {
                fell = 0;
                if (runs) play(krandal, ModSounds.KRANDAL_RUN, .8F);
                else play(krandal, ModSounds.KRANDAL_STEP, clip == WALK_SLOW ? .5F : .65F);
            }
        }
        double y = krandal.getY();
        if (!met) {
            met = true;
            medium = now;
            peak = y;
        }
        if (now == Medium.AIR) peak = Math.max(peak, y);
        else {
            if (now == Medium.LAND && medium == Medium.AIR && peak - y > FALL) play(krandal, ModSounds.KRANDAL_LAND, (float) Math.min(2, .8 + (peak - y) * .1));
            peak = y;
        }
        if (now.lava() && !medium.lava() && out >= OUT) play(krandal, ModSounds.KRANDAL_ENTER, 1.4F);
        if (now == Medium.AIR && medium.lava() && y - krandal.yo > .15) play(krandal, ModSounds.KRANDAL_BREACH, 2);
        if (now == Medium.SURFACE && medium == Medium.DEEP && under >= HELD && saying == null) say(krandal, Line.SURFACE);
        under = now == Medium.DEEP ? under + 1 : 0;
        out = now.lava() ? 0 : out + 1;
        medium = now;
        if (now == Medium.SURFACE && (swim == null || swim.isStopped())) Minecraft.getInstance().getSoundManager().play(swim = new Flow(krandal, Medium.SURFACE));
        if (now == Medium.DEEP && (deep == null || deep.isStopped())) Minecraft.getInstance().getSoundManager().play(deep = new Flow(krandal, Medium.DEEP));
    }
    private static float size(KrandalEntity krandal) { return Mth.clamp((float) Math.sqrt(krandal.getScale()), .35F, 1.4F); }
    private static void play(KrandalEntity krandal, Supplier<SoundEvent> sound, float volume) {
        krandal.level().playLocalSound(krandal, sound.get(), SoundSource.NEUTRAL, volume * size(krandal), KrandalAge.voice(krandal.getScale()) * (.95F + krandal.getRandom().nextFloat() * .1F));
    }

    /** The lava going by it, for as long as it is at that depth. */
    private static final class Flow extends AbstractTickableSoundInstance {
        private final KrandalEntity krandal;
        private final Medium depth;

        Flow(KrandalEntity krandal, Medium depth) {
            super(depth == Medium.DEEP ? ModSounds.KRANDAL_DEEP.get() : ModSounds.KRANDAL_SWIM.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.krandal = krandal;
            this.depth = depth;
            looping = true;
            delay = 0;
            volume = .01F;
            tick();
        }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            boolean there = !krandal.isRemoved() && krandal.isAlive() && krandal.medium() == depth;
            if (!there && volume < .015F) {
                stop();
                return;
            }
            x = krandal.getX();
            y = krandal.getY() + krandal.getBbHeight() * .5;
            z = krandal.getZ();
            double fast = Math.min(40, 20 * Math.sqrt(Mth.square(x - krandal.xo) + Mth.square(krandal.getY() - krandal.yo) + Mth.square(z - krandal.zo)));
            float full = (float) Math.clamp(fast * fast / 900, depth == Medium.DEEP ? .2 : .03, .95) * Math.min(1, size(krandal));
            volume += ((there ? full : 0) - volume) * .2F;
            pitch = (float) (.65 + fast / 95) * Math.min(1.4F, KrandalAge.voice(krandal.getScale()));
        }
    }

    // ---- its throat

    private void say(KrandalEntity krandal, Line line) {
        hush();
        saying = line;
        float size = size(krandal);
        Minecraft.getInstance().getSoundManager().play(throat = new Throat(krandal, last, line.sound.get(), line.volume * size,
                KrandalAge.voice(krandal.getScale()) * (.96F + krandal.getRandom().nextFloat() * .08F)));
    }
    private void hush() {
        if (throat != null) throat.hush();
        throat = null;
        saying = null;
    }
}
