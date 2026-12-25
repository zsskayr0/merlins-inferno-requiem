package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.effect.DemonicPactEffect;
import dev.zsskayr.merlins_inferno.effect.DruidicTranceEffect;
import dev.zsskayr.merlins_inferno.effect.GodTouchEffect;
import dev.zsskayr.merlins_inferno.effect.MarkOfDebtEffect;
import dev.zsskayr.merlins_inferno.effect.ParalysisEffect;
import dev.zsskayr.merlins_inferno.effect.SanctifiedEffect;

/** Central registry for every {@code MobEffect} this mod adds. */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Merlins_inferno.MODID);
    public static final DeferredHolder<MobEffect, MarkOfDebtEffect> LAVA_SIGHT = MOB_EFFECTS.register("lava_sight",
            () -> new MarkOfDebtEffect(MobEffectCategory.BENEFICIAL, 0xCA651F));

    // Icy white-blue, matching Lyrium's palette. See SanctifiedEffect for the tick logic and
    // event.SanctifiedTickHandler/SanctifiedCombatHandler for how it's applied and what it does
    // in combat. Uses the 3-arg MobEffect constructor so it renders our own custom-textured
    // particle (client.SanctifiedParticle, from textures/particle/sanct.png) instead of vanilla's
    // generic recolored ENTITY_EFFECT swirl - a SimpleParticleType doubles as its own ParticleOptions.
    public static final DeferredHolder<MobEffect, SanctifiedEffect> SANCTIFIED = MOB_EFFECTS.register("sanctified",
            () -> new SanctifiedEffect(MobEffectCategory.HARMFUL, 0xAEE8FF, ModParticles.SANCTIFIED_TYPE));
    public static final DeferredHolder<MobEffect, dev.zsskayr.merlins_inferno.effect.DemonifiedEffect> DEMONIFIED = MOB_EFFECTS.register("demonified",
            dev.zsskayr.merlins_inferno.effect.DemonifiedEffect::new);

    // Andras' brand: the bearer takes extra damage (see event.MarkOfDebtHandler). Blood red.
    public static final DeferredHolder<MobEffect, MarkOfDebtEffect> MARK_OF_DEBT = MOB_EFFECTS.register("mark_of_debt",
            () -> new MarkOfDebtEffect(MobEffectCategory.HARMFUL, 0x8B1A1A));

    // Drunk from an Elixir of Warding: immunity to Demonified. See mark.DemonifiedWard.
    public static final DeferredHolder<MobEffect, MarkOfDebtEffect> WARDED = MOB_EFFECTS.register("warded",
            () -> new MarkOfDebtEffect(MobEffectCategory.BENEFICIAL, 0xF2DC8A));

    // Drunk from an Antidote: immunity to Poison (Ostara's petals included). See event.AntivenomHandler.
    public static final DeferredHolder<MobEffect, MarkOfDebtEffect> ANTIVENOM = MOB_EFFECTS.register("antivenom",
            () -> new MarkOfDebtEffect(MobEffectCategory.BENEFICIAL, 0x7FD66B));

    // The Edenweed high: slow, clumsy, hungry - and nearly untouchable. See effect.DruidicTranceEffect and event.EdenweedHandler.
    public static final DeferredHolder<MobEffect, DruidicTranceEffect> DRUIDIC_TRANCE = MOB_EFFECTS.register("druidic_trance",
            () -> new DruidicTranceEffect(MobEffectCategory.NEUTRAL, 0x5FE04A));

    // The Dark Coven's one effect: its Strength, Speed, jump, Wither and the rest all live inside it (see effect.DemonicPactEffect). The level is the stage.
    public static final DeferredHolder<MobEffect, DemonicPactEffect> DEMONIC_PACT = MOB_EFFECTS.register("demonic_pact",
            () -> new DemonicPactEffect(MobEffectCategory.NEUTRAL, 0x8A0A14));

    // The Luminite weapons' hold: the bearer cannot move or hurt anything for a moment. See effect.ParalysisEffect and event.LuminiteCombatHandler.
    public static final DeferredHolder<MobEffect, ParalysisEffect> PARALYSIS = MOB_EFFECTS.register("paralysis",
            () -> new ParalysisEffect(MobEffectCategory.HARMFUL, 0xE9D77A));

    // Zaeldris' brand: 25 a second through armor, and no healing. See effect.GodTouchEffect and event.ZaeldrisHandler.
    public static final DeferredHolder<MobEffect, GodTouchEffect> GOD_TOUCH = MOB_EFFECTS.register("god_touch",
            () -> new GodTouchEffect(MobEffectCategory.HARMFUL, 0x8CE3EC));

    // A Verdant's roots: held where it stands, 2 a second through armor; the strong are only slowed. See effect.RootedEffect and event.RootedHandler.
    public static final DeferredHolder<MobEffect, dev.zsskayr.merlins_inferno.effect.RootedEffect> ROOTED = MOB_EFFECTS.register("rooted",
            () -> new dev.zsskayr.merlins_inferno.effect.RootedEffect(MobEffectCategory.HARMFUL, 0x6E8B3D));

    // Circe's spell: slow, and unable to hurt anything. See effect.HexedEffect and event.HexedHandler.
    public static final DeferredHolder<MobEffect, dev.zsskayr.merlins_inferno.effect.HexedEffect> HEXED = MOB_EFFECTS.register("hexed",
            () -> new dev.zsskayr.merlins_inferno.effect.HexedEffect(MobEffectCategory.HARMFUL, 0x9E40CC));

    private ModEffects() {
    }

    public static void register(IEventBus modEventBus) {
        MOB_EFFECTS.register(modEventBus);
    }
}
