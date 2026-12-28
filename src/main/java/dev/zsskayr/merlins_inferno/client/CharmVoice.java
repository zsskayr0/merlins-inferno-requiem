package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * What the items of the wyverns' scales sound like for as long as they are held to it. The server only says now and then that one
 * is still breathing: here that is one breath, with its start, its middle and its end, and not a string of puffs.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class CharmVoice {
    /** A breath's middle goes round; its start leads in and its end closes it. */
    record Breath(DeferredHolder<SoundEvent, SoundEvent> start, DeferredHolder<SoundEvent, SoundEvent> middle, DeferredHolder<SoundEvent, SoundEvent> end) {}
    static final List<Breath> BREATHS = List.of(new Breath(ModSounds.EMBER_BREATH_START, ModSounds.EMBER_BREATH, ModSounds.EMBER_BREATH_END),
            new Breath(ModSounds.FAN_BREATH_START, ModSounds.FAN_BREATH, ModSounds.FAN_BREATH_END),
            new Breath(ModSounds.ORB_BREATH_START, ModSounds.ORB_BREATH, ModSounds.ORB_BREATH_END));
    /** Ticks without word of it after which it is over, and blocks from where the server heard it to whoever holds it. */
    private static final int SILENT = 24, NEAR = 8;

    private static final class Going {
        private Breath breath;
        private Held first, middle;
        private int silent;
    }
    private static final Map<Player, Going> GOING = new WeakHashMap<>();
    /** What was heard since the last tick: nothing is started from within another sound. A null breath is a flask winding up. */
    private static final Map<Player, Breath> HEARD = new HashMap<>();

    @SubscribeEvent static void heard(PlaySoundEvent event) {
        SoundInstance sound = event.getOriginalSound();
        if (sound instanceof Held) return;
        ResourceLocation id = sound.getLocation();
        Breath breath = null;
        for (Breath one : BREATHS) if (one.middle.getId().equals(id)) breath = one;
        if (breath == null && !ModSounds.EMBER_CHARGE.getId().equals(id)) return;
        event.setSound(null);
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Player by = level.getNearestPlayer(sound.getX(), sound.getY(), sound.getZ(), NEAR, one -> one instanceof Player player && player.isUsingItem());
        if (by != null) HEARD.put(by, breath);
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        if (game.level == null) {
            GOING.clear();
            HEARD.clear();
            return;
        }
        if (game.isPaused()) return;
        var sounds = game.getSoundManager();
        HEARD.forEach((by, breath) -> {
            Going going = GOING.get(by);
            if (going != null && going.breath == breath) {
                going.silent = 0;
                return;
            }
            if (going != null) hush(going);
            going = new Going();
            going.breath = breath;
            going.first = new Held(by, (breath == null ? ModSounds.EMBER_CHARGE : breath.start).get(), .9F, false);
            sounds.play(going.first);
            if (breath != null) sounds.play(going.middle = new Held(by, breath.middle.get(), .85F, true));
            GOING.put(by, going);
        });
        HEARD.clear();
        for (Iterator<Map.Entry<Player, Going>> all = GOING.entrySet().iterator(); all.hasNext(); ) {
            var one = all.next();
            Player by = one.getKey();
            Going going = one.getValue();
            boolean over = by.isRemoved() || !by.isUsingItem();
            // a flask wound up is only let go of
            if (!over && (going.breath == null || going.silent++ < SILENT)) continue;
            hush(going);
            if (going.breath != null && !by.isRemoved()) sounds.play(new Held(by, going.breath.end.get(), .85F, false));
            all.remove();
        }
    }
    private static void hush(Going going) {
        going.first.over = true;
        if (going.middle != null) going.middle.over = true;
    }

    /** It goes along with whoever holds the thing, and dies away when that is over. */
    private static final class Held extends AbstractTickableSoundInstance {
        private final Player by;
        private final float full;
        private boolean over;

        Held(Player by, SoundEvent sound, float full, boolean round) {
            super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.by = by;
            this.full = full;
            looping = round;
            delay = 0;
            volume = round ? .01F : full;
            follow();
        }
        private void follow() {
            x = by.getX();
            y = by.getEyeY() - .3;
            z = by.getZ();
        }
        @Override public boolean canStartSilent() { return true; }
        @Override public void tick() {
            if (by.isRemoved()) over = true;
            else follow();
            if (over) {
                if ((volume -= .17F) <= 0) stop();
            } else if (volume < full) volume = Math.min(full, volume + .1F);
        }
    }
}
