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

    // The wyverns, grown: recordings of real animals and things, slowed down.
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_ROAR = register("entity.wyvern.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_TRILL = register("entity.wyvern.trill");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_CALL = register("entity.wyvern.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_QUESTION = register("entity.wyvern.question");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_CHARGE = register("entity.wyvern.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_SHOT = register("entity.wyvern.shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_DIVE = register("entity.wyvern.dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_BITE = register("entity.wyvern.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_HURT = register("entity.wyvern.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_DEATH = register("entity.wyvern.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_SLEEP = register("entity.wyvern.sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_TIRED = register("entity.wyvern.tired");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_EXHAUSTED = register("entity.wyvern.exhausted");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_FLAP = register("entity.wyvern.flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_STEP = register("entity.wyvern.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_LAND = register("entity.wyvern.land");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_EAT = register("entity.wyvern.eat");
    // Their breath and their flight: the fire's three list their takes in the same order.
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_FIRE_START = register("entity.wyvern.fire_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_FIRE = register("entity.wyvern.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_FIRE_END = register("entity.wyvern.fire_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_WIND = register("entity.wyvern.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_BOOM = register("entity.wyvern.boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_BLAST = register("entity.wyvern.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_PRESSURE = register("entity.wyvern.pressure");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_PRESSURE_RAIN = register("entity.wyvern.pressure_rain");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_PRESSURE_STORM = register("entity.wyvern.pressure_storm");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_WIND_BOLT = register("entity.wyvern.wind_bolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_WIND_BOLT_CHARGED = register("entity.wyvern.wind_bolt_charged");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_DODGE = register("entity.wyvern.dodge");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_CUT = register("entity.wyvern.cut");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_AIR_BLADE = register("entity.wyvern.air_blade");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_GUST = register("entity.wyvern.gust");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_GUST_RAIN = register("entity.wyvern.gust_rain");
    public static final DeferredHolder<SoundEvent, SoundEvent> WYVERN_GUST_STORM = register("entity.wyvern.gust_storm");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_ROAR = register("entity.wyvern.tempest_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_CALL = register("entity.wyvern.tempest_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_TRILL = register("entity.wyvern.tempest_trill");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_QUESTION = register("entity.wyvern.tempest_question");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_HURT = register("entity.wyvern.tempest_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_DEATH = register("entity.wyvern.tempest_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_BITE = register("entity.wyvern.tempest_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_CHARGE = register("entity.wyvern.tempest_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_TIRED = register("entity.wyvern.tempest_tired");
    public static final DeferredHolder<SoundEvent, SoundEvent> TEMPEST_SLEEP = register("entity.wyvern.tempest_sleep");
    // the Boreal's, and those of its ice
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_ROAR = register("entity.wyvern.boreal_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_CALL = register("entity.wyvern.boreal_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_TRILL = register("entity.wyvern.boreal_trill");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_QUESTION = register("entity.wyvern.boreal_question");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_HURT = register("entity.wyvern.boreal_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_DEATH = register("entity.wyvern.boreal_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_BITE = register("entity.wyvern.boreal_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_CHARGE = register("entity.wyvern.boreal_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_TIRED = register("entity.wyvern.boreal_tired");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_SLEEP = register("entity.wyvern.boreal_sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_FLAP = register("entity.wyvern.boreal_flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_STEP = register("entity.wyvern.boreal_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_BOOM = register("entity.wyvern.boreal_boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_FROST_START = register("entity.wyvern.boreal_frost_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_FROST = register("entity.wyvern.boreal_frost");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_FROST_END = register("entity.wyvern.boreal_frost_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_SPINES = register("entity.wyvern.boreal_spines");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_SPINE_HIT = register("entity.wyvern.boreal_spine_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_ICE_WALL = register("entity.wyvern.boreal_ice_wall");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_ICE_TRAP = register("entity.wyvern.boreal_ice_trap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOREAL_ICE_CRACK = register("entity.wyvern.boreal_ice_crack");
    // the Verdant's, and those of its spring; the gas lists its takes in the same order in all three
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_ROAR = register("entity.wyvern.verdant_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_CALL = register("entity.wyvern.verdant_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_TRILL = register("entity.wyvern.verdant_trill");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_QUESTION = register("entity.wyvern.verdant_question");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_HURT = register("entity.wyvern.verdant_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_DEATH = register("entity.wyvern.verdant_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_BITE = register("entity.wyvern.verdant_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_CHARGE = register("entity.wyvern.verdant_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_TIRED = register("entity.wyvern.verdant_tired");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_SLEEP = register("entity.wyvern.verdant_sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_GAS_START = register("entity.wyvern.verdant_gas_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_GAS = register("entity.wyvern.verdant_gas");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_GAS_END = register("entity.wyvern.verdant_gas_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_THORNS = register("entity.wyvern.verdant_thorns");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_VANISH = register("entity.wyvern.verdant_vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_APPEAR = register("entity.wyvern.verdant_appear");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_BOLT = register("entity.wyvern.verdant_bolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> VERDANT_ROOTS = register("entity.wyvern.verdant_roots");

    // The Krandal: a great reptile in front, a hippo for its bulk.
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_ROAR = register("entity.krandal.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_GROWL = register("entity.krandal.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_HISS = register("entity.krandal.hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_BITE = register("entity.krandal.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_CLACK = register("entity.krandal.clack");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_HURT = register("entity.krandal.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_DEATH = register("entity.krandal.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_SLEEP = register("entity.krandal.sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_CONTENT = register("entity.krandal.content");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_CHEW = register("entity.krandal.chew");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_STEP = register("entity.krandal.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_RUN = register("entity.krandal.run");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_SWEEP = register("entity.krandal.sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_TAIL = register("entity.krandal.tail");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_LAND = register("entity.krandal.land");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_ROLL = register("entity.krandal.roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_ENTER = register("entity.krandal.enter");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_BREACH = register("entity.krandal.breach");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_BURST = register("entity.krandal.burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_SWIM = register("entity.krandal.swim");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_DEEP = register("entity.krandal.deep");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_MURMUR = register("entity.krandal.murmur");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_CHIRP = register("entity.krandal.chirp");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_WHINE = register("entity.krandal.whine");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_SPLASH_SMALL = register("entity.krandal.splash_small");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_SPLASH_BIG = register("entity.krandal.splash_big");
    public static final DeferredHolder<SoundEvent, SoundEvent> KRANDAL_SURFACE = register("entity.krandal.surface");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_MURMUR = register("entity.courser.murmur");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_WARN = register("entity.courser.warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_HURT = register("entity.courser.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_DEATH = register("entity.courser.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_CHIRP = register("entity.courser.chirp");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_LOST = register("entity.courser.lost");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_SNORT = register("entity.courser.snort");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_TIRED = register("entity.courser.tired");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_SLEEP = register("entity.courser.sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_SNIFF = register("entity.courser.sniff");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_RUN = register("entity.courser.run");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_JUMP = register("entity.courser.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_LAND = register("entity.courser.land");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_LAND_HEAVY = register("entity.courser.land_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_SHAKE = register("entity.courser.shake");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_PAW = register("entity.courser.paw");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_ANTLERS = register("entity.courser.antlers");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_CHEW = register("entity.courser.chew");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_SWIM = register("entity.courser.swim");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_CALL = register("entity.courser.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_STEP = register("entity.courser.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> COURSER_BRAKE = register("entity.courser.brake");

    // The Hyde: wolf and bear, and the weight of it on the ground.
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_ROAR = register("entity.hyde.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_CALL = register("entity.hyde.call");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_GROWL = register("entity.hyde.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_TERRITORY = register("entity.hyde.territory");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_NUZZLE = register("entity.hyde.nuzzle");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_QUESTION = register("entity.hyde.question");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_BITE = register("entity.hyde.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_HURT = register("entity.hyde.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_DEATH = register("entity.hyde.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_TIRED = register("entity.hyde.tired");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_SLEEP = register("entity.hyde.sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_MOTHER = register("entity.hyde.mother");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_CUB = register("entity.hyde.cub");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_CHEW = register("entity.hyde.chew");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_STEP = register("entity.hyde.step");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_GALLOP = register("entity.hyde.gallop");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_CHARGE = register("entity.hyde.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_IGNITE = register("entity.hyde.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_QUENCH = register("entity.hyde.quench");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_BLOOD_START = register("entity.hyde.blood_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_BLOOD = register("entity.hyde.blood");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_BLOOD_FIRE = register("entity.hyde.blood_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_IMPACT = register("entity.hyde.impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_SKID = register("entity.hyde.skid");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_JUMP = register("entity.hyde.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_LAND = register("entity.hyde.land");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_LAND_HARD = register("entity.hyde.land_hard");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_MEMBRANE = register("entity.hyde.membrane");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDE_GLIDE = register("entity.hyde.glide");

    // Things made of a wyvern (item.wyvern) and the Verdant Vine. Stand-ins in sounds.json until their own are made.
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARM_TEMPER = register("charm.temper");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_THROW = register("item.ember_flask.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_BREAK = register("item.ember_flask.break");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_CHARGE = register("item.ember_flask.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_REFILL = register("item.ember_flask.refill");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_HOT = register("item.ember_flask.hot");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_BURN = register("item.ember_flask.burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_BREATH = register("item.ember_flask.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_BREATH_START = register("item.ember_flask.breath_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMBER_BREATH_END = register("item.ember_flask.breath_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_STROKE = register("item.gale_fan.stroke");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_JUMP = register("item.gale_fan.jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_BREATH = register("item.gale_fan.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_BREATH_START = register("item.gale_fan.breath_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN_BREATH_END = register("item.gale_fan.breath_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTLE_VANISH = register("item.moss_mantle.vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTLE_APPEAR = register("item.moss_mantle.appear");
    public static final DeferredHolder<SoundEvent, SoundEvent> MANTLE_ROOTS = register("item.moss_mantle.roots");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_SHARD = register("item.winter_orb.shard");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_HIT = register("item.winter_orb.hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_FREEZE = register("item.winter_orb.freeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_PARRY = register("item.winter_orb.parry");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_BUILD = register("item.winter_orb.build");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_BREATH = register("item.winter_orb.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_BREATH_START = register("item.winter_orb.breath_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_BREATH_END = register("item.winter_orb.breath_end");
    public static final DeferredHolder<SoundEvent, SoundEvent> ORB_FROSTBITE = register("item.winter_orb.frostbite");
    public static final DeferredHolder<SoundEvent, SoundEvent> VINE_THROW = register("item.verdant_vine.throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> VINE_LATCH = register("item.verdant_vine.latch");
    public static final DeferredHolder<SoundEvent, SoundEvent> VINE_SWING = register("item.verdant_vine.swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> VINE_PULL = register("item.verdant_vine.pull");
    public static final DeferredHolder<SoundEvent, SoundEvent> VINE_RELEASE = register("item.verdant_vine.release");
    public static final DeferredHolder<SoundEvent, SoundEvent> LENS_LOOK = register("item.collectors_lens.look");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLASSES_EQUIP = register("item.collectors_glasses.equip");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_GIVE = register("block.nest.give");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_COMING_SOLSTICE = register("block.nest.coming_solstice");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_LAND_SOLSTICE = register("block.nest.land_solstice");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_COMING_TEMPEST = register("block.nest.coming_tempest");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_LAND_TEMPEST = register("block.nest.land_tempest");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_COMING_VERDANT = register("block.nest.coming_verdant");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_LAND_VERDANT = register("block.nest.land_verdant");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_COMING_BOREAL = register("block.nest.coming_boreal");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_LAND_BOREAL = register("block.nest.land_boreal");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_WHOLE_TEMPEST = register("block.nest.whole_tempest");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_WHOLE_VERDANT = register("block.nest.whole_verdant");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_KNOCK = register("block.wyvern_egg.knock");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_CRACK = register("block.wyvern_egg.crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_OPEN_SOLSTICE = register("block.wyvern_egg.open_solstice");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_OPEN_TEMPEST = register("block.wyvern_egg.open_tempest");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_OPEN_VERDANT = register("block.wyvern_egg.open_verdant");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_OPEN_BOREAL = register("block.wyvern_egg.open_boreal");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_LIFT = register("block.wyvern_egg.lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_SET = register("block.wyvern_egg.set");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_WHOLE_SOLSTICE = register("block.nest.whole_solstice");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEST_WHOLE_BOREAL = register("block.nest.whole_boreal");
    public static final DeferredHolder<SoundEvent, SoundEvent> EGG_COOL = register("block.wyvern_egg.cool");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, name)));
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
