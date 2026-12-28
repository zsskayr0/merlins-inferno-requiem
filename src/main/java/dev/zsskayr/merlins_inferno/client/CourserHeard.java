package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.entity.courser.CourserClip.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.courser.CourserClip;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * What is heard of a Courser along with the clip it is seen in: its breath as its chest goes, its feet, its feathers, and its call. Whatever else it says
 * comes from the server.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class CourserHeard {
    private static final Map<CourserEntity, CourserHeard> ALL = new WeakHashMap<>();

    /** A sound at those shares of a clip, every time round. {@code breath}: it is cut off as soon as the clip is over. */
    record Heard(Supplier<SoundEvent> sound, float volume, float pitch, boolean breath, double... at) {}

    static final Map<CourserClip, Heard> HEARD = new EnumMap<>(CourserClip.class);
    static {
        HEARD.put(TIRED, new Heard(ModSounds.COURSER_TIRED, 1, 1, true, 0, .5));
        HEARD.put(WALK_TIRED, new Heard(ModSounds.COURSER_TIRED, 1, 1.12F, true, 0, .5));
        HEARD.put(SLEEP, new Heard(ModSounds.COURSER_SLEEP, 1, 1, true, 0, .5));
        HEARD.put(SWIM, new Heard(ModSounds.COURSER_SWIM, 1, 1, false, 0));
        HEARD.put(SWIM_IDLE, new Heard(ModSounds.COURSER_SWIM, .5F, .95F, false, 0));
        HEARD.put(SHAKE, new Heard(ModSounds.COURSER_SHAKE, 1, 1, false, 0));
        // the claws come back over the ground from here, and again .6 seconds on, as they do in the recordings
        HEARD.put(PAW_GROUND, new Heard(ModSounds.COURSER_PAW, 1, 1, false, .26));
    }
    /** Its feet, once a stride at the most: every one of them, or every stride at a run, is a rattle. */
    static final Map<CourserClip, Heard> FEET = new EnumMap<>(CourserClip.class);
    static {
        for (CourserClip clip : new CourserClip[]{WALK, WALK_LOADED, WALK_TIRED}) FEET.put(clip, new Heard(ModSounds.COURSER_STEP, .8F, 1, false, 0));
        FEET.put(BACK_UP, new Heard(ModSounds.COURSER_STEP, .7F, 1, false, .2));
        FEET.put(TROT, new Heard(ModSounds.COURSER_STEP, 1, .95F, false, .4));
        for (CourserClip clip : new CourserClip[]{RUN, SPRINT}) FEET.put(clip, new Heard(ModSounds.COURSER_RUN, 1, 1, false, 0));
    }
    /** How far through its clip it opens its mouth, and how far it is heard, times 16 blocks. */
    static final double CALLS = .26;
    private static final float FAR = 3, YOUNG_FAR = 1.5F;
    /** Fewest ticks from one footfall of it to the next, however fast it goes: at a run every other stride is heard. And from one sound of its body to the next. */
    static final int STRIDE = 12, GAP = 6;
    /** Fewest ticks from a footfall of any to one of another that is not the player's own mount: a family on its way is not a drum roll. */
    static final int OTHERS = 9;
    private static long trodden;

    /** How many of those shares were come by from {@code before} to {@code now}, in times round the clip. */
    static int passed(double before, double now, double... at) {
        int n = 0;
        for (double one : at) n += (int) (Math.floor(now - one) - Math.floor(before - one));
        return n;
    }

    private final Throat.Last last = new Throat.Last();
    private CourserClip shown;
    private int serial, since = GAP, trod = STRIDE;
    private double round;
    private Throat breath;

    private CourserHeard() {}

    static void forgetAll() { ALL.clear(); }

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof CourserEntity courser && courser.level() instanceof ClientLevel) ALL.computeIfAbsent(courser, c -> new CourserHeard()).tick(courser);
    }

    private void tick(CourserEntity courser) {
        var motion = courser.motion();
        CourserClip clip = motion.clip();
        since++;
        trod++;
        if (courser.isSilent() || courser.isDeadOrDying()) {
            hush();
            return;
        }
        if (clip != shown || serial != motion.serial()) {
            hush();
            shown = clip;
            serial = motion.serial();
            round = -1e-6;
        }
        Heard heard = HEARD.get(clip);
        double seconds = clip.seconds(motion.set());
        if (seconds <= 0) return;
        double before = round;
        round += motion.rate() / (seconds * 20);
        Heard feet = FEET.get(clip);
        if (feet != null && trod >= STRIDE && passed(before, round, feet.at) > 0) {
            long now = courser.level().getGameTime();
            boolean mine = courser.hasPassenger(Minecraft.getInstance().player);
            if (mine || Math.abs(now - trodden) >= OTHERS) {
                trod = 0;
                trodden = now;
                sound(courser, feet);
            }
        }
        // in a scene its call is told by the scene
        if (clip == CALL && !motion.inScene() && before < 1 && passed(before, round, CALLS) > 0)
            courser.level().playLocalSound(courser, (courser.small() ? ModSounds.COURSER_LOST : ModSounds.COURSER_CALL).get(), SoundSource.NEUTRAL, courser.small() ? YOUNG_FAR : FAR, courser.getVoicePitch());
        if (heard == null) return;
        if (!clip.loops && before >= 1 || passed(before, round, heard.at) == 0 || since < GAP) return;
        since = 0;
        if (!heard.breath) {
            sound(courser, heard);
            return;
        }
        hush();
        Minecraft.getInstance().getSoundManager().play(breath = new Throat(courser, last, heard.sound.get(), volume(courser, heard), pitch(courser, heard)));
    }
    private static void sound(CourserEntity courser, Heard what) { courser.level().playLocalSound(courser, what.sound.get(), SoundSource.NEUTRAL, volume(courser, what), pitch(courser, what)); }
    private static float volume(CourserEntity courser, Heard what) { return what.volume * Mth.clamp(Mth.sqrt(courser.getScale()), .4F, 1); }
    private static float pitch(CourserEntity courser, Heard what) { return courser.getVoicePitch() * what.pitch * (.96F + courser.getRandom().nextFloat() * .08F); }
    private void hush() {
        if (breath != null) breath.hush();
        breath = null;
    }
}
