package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/** Custom sound events; the files they play are mapped in {@code assets/merlins_inferno/sounds.json}. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Merlins_inferno.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> STARVED_AMBIENT = register("entity.starved.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> STARVED_NOTICE = register("entity.starved.notice");
    public static final DeferredHolder<SoundEvent, SoundEvent> STARVED_HUNGER = register("entity.starved.hunger");
    public static final DeferredHolder<SoundEvent, SoundEvent> STARVED_STEP = register("entity.starved.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STARVED_ATTACK = register("entity.starved.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> STARVED_CHARGE = register("entity.starved.charge");

    // The wings: the boost, the cue that they are ready again, and the rush of pulling out of a dive. Mapped to vanilla
    // sounds in sounds.json (the pitch of each pair is set where they are played, see item.WingsItem#soundPitch).
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGS_BOOST = register("item.wings.boost");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGS_READY = register("item.wings.ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> WINGS_PULLOUT = register("item.wings.pullout");

    // The Covenant Stones: an oath sworn, an oath deepened, a stone waking with the Circle, and an oath forsaken by the Scroll.
    public static final DeferredHolder<SoundEvent, SoundEvent> COVENANT_SWEAR = register("block.covenant_stone.swear");
    public static final DeferredHolder<SoundEvent, SoundEvent> COVENANT_DEEPEN = register("block.covenant_stone.deepen");
    public static final DeferredHolder<SoundEvent, SoundEvent> COVENANT_WAKE = register("block.covenant_stone.wake");
    public static final DeferredHolder<SoundEvent, SoundEvent> COVENANT_FORSAKE = register("item.scroll_of_forsaken_oath.forsake");

    // Layered when a Circle opens (Pandora's Box awakening and every later Circle change).
    public static final DeferredHolder<SoundEvent, SoundEvent> CIRCLE_BOOM = register("event.circle.boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> CIRCLE_MONSTER = register("event.circle.monster");
    public static final DeferredHolder<SoundEvent, SoundEvent> CIRCLE_SCREAM = register("event.circle.scream");

    // Sarcophagus lids: stone ones grind open and shut (cut from a cobblestone recording, one length per size to match
    // the lid animation), wooden coffins creak (mapped to vanilla sounds in sounds.json).
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_OPEN_STANDARD = register("block.sarcophagus.open.standard");
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_OPEN_GRAND = register("block.sarcophagus.open.grand");
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_OPEN_MONUMENTAL = register("block.sarcophagus.open.monumental");
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_CLOSE_STANDARD = register("block.sarcophagus.close.standard");
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_CLOSE_GRAND = register("block.sarcophagus.close.grand");
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_CLOSE_MONUMENTAL = register("block.sarcophagus.close.monumental");
    public static final DeferredHolder<SoundEvent, SoundEvent> COFFIN_OPEN = register("block.coffin.open");
    public static final DeferredHolder<SoundEvent, SoundEvent> COFFIN_CLOSE = register("block.coffin.close");
    public static final DeferredHolder<SoundEvent, SoundEvent> SARCOPHAGUS_AWAKEN = register("block.sarcophagus.awaken");

    // The Soul Vessel drawing a creature in and calling it back (mapped to vanilla sounds in sounds.json).
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_VESSEL_CAPTURE = register("item.soul_vessel.capture");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL_VESSEL_RELEASE = register("item.soul_vessel.release");

    // Gevri'el's fight (mapped to vanilla sounds in sounds.json until his own recordings exist).
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BEAM_CHARGE = register("entity.gevriel.beam_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BEAM_LOCK = register("entity.gevriel.beam_lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BEAM_FIRE = register("entity.gevriel.beam_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BEAM_IMPACT = register("entity.gevriel.beam_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BLADE_CHARGE = register("entity.gevriel.blade_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BLADE_WARN = register("entity.gevriel.blade_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BLADE_RELEASE = register("entity.gevriel.blade_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_BLADE_HIT = register("entity.gevriel.blade_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_PALM = register("entity.gevriel.palm");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_DESCENT_MARK = register("entity.gevriel.descent_mark");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_DESCENT_IMPACT = register("entity.gevriel.descent_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEVRIEL_PHASE = register("entity.gevriel.phase");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, name)));
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
