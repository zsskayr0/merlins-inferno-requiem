package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/** Central registry for every custom {@code ParticleType} this mod adds. */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, Merlins_inferno.MODID);

    // Held as a plain static instance (not looked up via the DeferredHolder below) because
    // Registries.MOB_EFFECT's RegisterEvent fires before Registries.PARTICLE_TYPE's - a fixed
    // vanilla registry-layer order, unaffected by our own .register(modEventBus) call order in
    // Merlins_inferno's constructor. ModEffects.SANCTIFIED needs this instance already
    // constructed (as the ParticleOptions for its 3-arg MobEffect constructor) at a point where
    // ModParticles.SANCTIFIED.get() would still throw "unbound value".
    public static final SimpleParticleType SANCTIFIED_TYPE = new SimpleParticleType(false);

    // Sanctified's signature particle - see client.SanctifiedParticle for the actual sprite/motion,
    // and assets/merlins_inferno/particles/sanctified.json for the texture it points to
    // (textures/particle/sanct.png).
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SANCTIFIED = PARTICLE_TYPES.register("sanctified",
            () -> SANCTIFIED_TYPE);

    // Oblivion portal runes: drawn with the enchanting-table glyph particle class (see client.ModEntityRenderers),
    // in the white rune sprites tinted dark blue-purple (assets/.../particles/oblivion_rune.json).
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> OBLIVION_RUNE = PARTICLE_TYPES.register("oblivion_rune",
            () -> new SimpleParticleType(false));

    // Pandora Box runes: the same glyphs in a full-bright scale from vivid purple to blue (client.RuneParticle).
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PANDORA_RUNE = PARTICLE_TYPES.register("pandora_rune",
            () -> new SimpleParticleType(false));

    // The feathers each pair of wings sheds (client.FeatherParticle); the colour is in the sprite.
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TATTERED_FEATHER = PARTICLE_TYPES.register("tattered_feather",
            () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SERAPH_FEATHER = PARTICLE_TYPES.register("seraph_feather",
            () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FALLEN_FEATHER = PARTICLE_TYPES.register("fallen_feather",
            () -> new SimpleParticleType(false));

    // Witchlight Fire's green flames: the big one for torches and braziers, the small one for candles (vanilla flame motion,
    // see ModEntityRenderers). Plain instances because the torch blocks take them in their constructors, and blocks register
    // before particle types.
    public static final SimpleParticleType WITCHLIGHT_FLAME_TYPE = new SimpleParticleType(false);
    public static final SimpleParticleType SMALL_WITCHLIGHT_FLAME_TYPE = new SimpleParticleType(false);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WITCHLIGHT_FLAME = PARTICLE_TYPES.register("witchlight_flame",
            () -> WITCHLIGHT_FLAME_TYPE);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SMALL_WITCHLIGHT_FLAME = PARTICLE_TYPES.register("small_witchlight_flame",
            () -> SMALL_WITCHLIGHT_FLAME_TYPE);

    // Spores rising from a Witchspore (client.SporeParticle).
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WITCHSPORE = PARTICLE_TYPES.register("witchspore",
            () -> new SimpleParticleType(false));

    private ModParticles() {
    }

    public static void register(IEventBus modEventBus) {
        PARTICLE_TYPES.register(modEventBus);
    }
}
