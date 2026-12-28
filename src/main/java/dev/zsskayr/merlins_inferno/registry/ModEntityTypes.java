package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.AndrasEntity;
import dev.zsskayr.merlins_inferno.entity.DruidEntity;
import dev.zsskayr.merlins_inferno.entity.DullahanEntity;
import dev.zsskayr.merlins_inferno.entity.GrymnEntity;
import dev.zsskayr.merlins_inferno.entity.EliasEntity;
import dev.zsskayr.merlins_inferno.entity.OstaraEntity;
import dev.zsskayr.merlins_inferno.entity.SacredPriestEntity;
import dev.zsskayr.merlins_inferno.entity.StarvedEntity;
import dev.zsskayr.merlins_inferno.entity.SacredCultistEntity;
import dev.zsskayr.merlins_inferno.entity.ImpEntity;
import dev.zsskayr.merlins_inferno.entity.cain.CainMotion;

/**
 * Central registry for every custom {@code EntityType} the mod adds (hostile mobs first,
 * but any entity - projectiles, thrown items, etc. - goes here too).
 * <p>
 * A registered {@code EntityType} only defines the entity's identity/attributes builder;
 * remember it still needs, separately:
 * <ul>
 *     <li>a default {@code AttributeSupplier} registered via {@code EntityAttributeCreationEvent} (common setup),</li>
 *     <li>a client-side renderer registered via {@code EntityRenderersEvent.RegisterRenderers} (client setup only),</li>
 *     <li>spawn placement rules (biome tags, light level, etc.) if it should spawn naturally.</li>
 * </ul>
 */
public final class ModEntityTypes {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Merlins_inferno.MODID);

    // Solitary C2 encounter. The biome tag is further constrained by HydeBehaviour.spawnAllowed.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.HydeEntity>> HYDE =
            ENTITY_TYPES.register("hyde", () -> EntityType.Builder
                    .of(dev.zsskayr.merlins_inferno.entity.HydeEntity::new, MobCategory.CREATURE)
                    .sized(1.35F, 1.55F).eyeHeight(1.3F).fireImmune().clientTrackingRange(12).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":hyde"));

    // The hunter of the Oblivion's Soul Lava trenches. Its box is the torso; head, neck, hips and tail are parts.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity>> KRANDAL =
            ENTITY_TYPES.register("krandal", () -> EntityType.Builder
                    .of(dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity::new, MobCategory.CREATURE)
                    .sized(dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.WIDTH,
                            dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.HEIGHT)
                    .eyeHeight(1.5F).fireImmune().clientTrackingRange(12).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":krandal"));

    // What the peoples of the Evergarden ride. Its box is the trunk; head, neck, hips and tail are parts.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.courser.CourserEntity>> COURSER =
            ENTITY_TYPES.register("courser", () -> EntityType.Builder
                    .of(dev.zsskayr.merlins_inferno.entity.courser.CourserEntity::new, MobCategory.CREATURE)
                    .sized(dev.zsskayr.merlins_inferno.entity.courser.CourserTuning.WIDTH, dev.zsskayr.merlins_inferno.entity.courser.CourserTuning.HEIGHT)
                    .eyeHeight(2.1F).clientTrackingRange(12).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":courser"));

    // The first of the wyverns. Its box is the torso; head, neck, tail and open wings are parts.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>> SOLSTICE_WYVERN =
            ENTITY_TYPES.register("solstice_wyvern", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>of(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity::new, MobCategory.CREATURE)
                    .sized(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.WIDTH,
                            dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.HEIGHT)
                    .eyeHeight(2.3F).fireImmune().clientTrackingRange(16).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":solstice_wyvern"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>> TEMPEST_WYVERN =
            ENTITY_TYPES.register("tempest_wyvern", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>of(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity::new, MobCategory.CREATURE)
                    .sized(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.WIDTH,
                            dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.HEIGHT)
                    .eyeHeight(2.3F).clientTrackingRange(16).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":tempest_wyvern"));
    // Half as tall again as the others.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>> BOREAL_WYVERN =
            ENTITY_TYPES.register("boreal_wyvern", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>of(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity::new, MobCategory.CREATURE)
                    .sized(2.2F, 2.9F).eyeHeight(3.2F).immuneTo(net.minecraft.world.level.block.Blocks.POWDER_SNOW).clientTrackingRange(16).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":boreal_wyvern"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>> VERDANT_WYVERN =
            ENTITY_TYPES.register("verdant_wyvern", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity>of(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity::new, MobCategory.CREATURE)
                    .sized(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.WIDTH,
                            dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.HEIGHT)
                    .eyeHeight(2.3F).clientTrackingRange(16).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":verdant_wyvern"));

    // The ice its held breath raises. Never saved; it sees to its own end within seconds.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.BorealSpikes>> BOREAL_SPIKES =
            ENTITY_TYPES.register("boreal_spikes", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.wyvern.BorealSpikes>of(dev.zsskayr.merlins_inferno.entity.wyvern.BorealSpikes::new, MobCategory.MISC)
                    .sized(.5F, .5F).noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(20)
                    .build(Merlins_inferno.MODID + ":boreal_spikes"));

    // An animal a wild wyvern killed for its nest: in its jaws, and then on the floor of the bed.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.Quarry>> QUARRY =
            ENTITY_TYPES.register("quarry", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.wyvern.Quarry>of(dev.zsskayr.merlins_inferno.entity.wyvern.Quarry::new, MobCategory.MISC)
                    .sized(1.1F, .7F).noSummon().clientTrackingRange(16).updateInterval(2)
                    .build(Merlins_inferno.MODID + ":quarry"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.BenchSeatEntity>> BENCH_SEAT =
            ENTITY_TYPES.register("bench_seat", () -> EntityType.Builder
                    .of(dev.zsskayr.merlins_inferno.entity.BenchSeatEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F).clientTrackingRange(8).updateInterval(20)
                    .build(Merlins_inferno.MODID + ":bench_seat"));

    // Same hitbox as a Player/Zombie (both 0.6 x 1.95) - it's built on the same humanoid shape
    // for now (see ModEntityRenderers), no custom model yet.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.HauntedBoat>> HAUNTED_BOAT =
            ENTITY_TYPES.register("haunted_boat", () -> EntityType.Builder
                    .<dev.zsskayr.merlins_inferno.entity.HauntedBoat>of(dev.zsskayr.merlins_inferno.entity.HauntedBoat::new,
                            net.minecraft.world.entity.MobCategory.MISC)
                    .sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10).fireImmune()
                    .build("haunted_boat"));

    public static final DeferredHolder<EntityType<?>, EntityType<DruidEntity>> DRUID = ENTITY_TYPES.register("druid",
            () -> EntityType.Builder.of(DruidEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .build(Merlins_inferno.MODID + ":druid"));

    // Small flying demon of the Nether - see ImpEntity. Fire-immune like the rest of the Nether's
    // residents (lava is only a "hard to recover loot" problem for it, never a death trap).
    public static final DeferredHolder<EntityType<?>, EntityType<ImpEntity>> IMP = ENTITY_TYPES.register("imp",
            () -> EntityType.Builder.of(ImpEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.8F)
                    .eyeHeight(0.6F)
                    .fireImmune()
                    .clientTrackingRange(8)
                    .build(Merlins_inferno.MODID + ":imp"));

    // Four-legged Nether miniboss - see StarvedEntity. ~1.75 blocks at the shoulders in the model.
    public static final DeferredHolder<EntityType<?>, EntityType<StarvedEntity>> STARVED = ENTITY_TYPES.register("starved",
            () -> EntityType.Builder.of(StarvedEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 2.0F)
                    .eyeHeight(1.75F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":starved"));

    // Circle 1 Nether miniboss - see GrymnEntity. Low-flying phantom: ~1.5 blocks wide and 2.6 tall in the model
    // (bind pose spans y 0.13-2.64, head at ~2.25), so the entity origin is its lowest point, hovering above the floor.
    public static final DeferredHolder<EntityType<?>, EntityType<GrymnEntity>> GRYMN = ENTITY_TYPES.register("grymn",
            () -> EntityType.Builder.of(GrymnEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 2.6F)
                    .eyeHeight(2.2F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":grymn"));

    // The Hallowed Grove's night miniboss - see DullahanEntity. Knight and horse are ONE model (about 1.5 blocks wide
    // along its length and 3 tall), so the hitbox is a 1.4 x 3.0 column.
    public static final DeferredHolder<EntityType<?>, EntityType<DullahanEntity>> DULLAHAN = ENTITY_TYPES.register("dullahan",
            () -> EntityType.Builder.of(DullahanEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 3.0F)
                    .eyeHeight(2.7F)
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":dullahan"));


    // The Angelical Circle 1 boss (see EliasEntity), the church's Sacred Priest guardian and its neutral
    // congregation. Elias never spawns on his own: the altar wakes him once the Priest has fallen. The Priest is
    // placed by the church structure; cultists also wander the world rarely (biome modifier).
    // Matches the GeckoLib model's ~52-unit (3.3-block) height; the blades and cape reach far past the box on purpose.
    public static final DeferredHolder<EntityType<?>, EntityType<EliasEntity>> ELIAS = ENTITY_TYPES.register("elias",
            () -> EntityType.Builder.of(EliasEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 3.4F)
                    .eyeHeight(2.95F)
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":elias"));

    public static final DeferredHolder<EntityType<?>, EntityType<SacredCultistEntity>> SACRED_CULTIST = ENTITY_TYPES.register("sacred_cultist",
            () -> EntityType.Builder.of(SacredCultistEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .clientTrackingRange(8)
                    .build(Merlins_inferno.MODID + ":sacred_cultist"));

    // Circle 2 only: rare patrols of three, neutral to the player unless they sense something demonic (see TemplarEntity).
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.TemplarEntity>> TEMPLAR = ENTITY_TYPES.register("templar",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.TemplarEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 2.0F)
                    .eyeHeight(1.78F)
                    .clientTrackingRange(8)
                    .build(Merlins_inferno.MODID + ":templar"));

    public static final DeferredHolder<EntityType<?>, EntityType<SacredPriestEntity>> SACRED_PRIEST = ENTITY_TYPES.register("sacred_priest",
            () -> EntityType.Builder.of(SacredPriestEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":sacred_priest"));

    // Infernal Circle 1 boss - see AndrasEntity. Fire-immune, like the rest of the Nether's residents.
    public static final DeferredHolder<EntityType<?>, EntityType<AndrasEntity>> ANDRAS = ENTITY_TYPES.register("andras",
            () -> EntityType.Builder.of(AndrasEntity::new, MobCategory.MONSTER)
                    .sized(0.6F * 1.32F, 1.95F * 1.32F)
                    .eyeHeight(1.75F * 1.32F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":andras"));

    // Mundane (Druidic) Circle 1 boss - see OstaraEntity.
    public static final DeferredHolder<EntityType<?>, EntityType<OstaraEntity>> OSTARA = ENTITY_TYPES.register("ostara",
            () -> EntityType.Builder.of(OstaraEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 2.2F)
                    .eyeHeight(1.95F)
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":ostara"));

    // An Ember Flask in the air, and the fire out of it: see item.wyvern.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.item.wyvern.EmberFlask>> EMBER_FLASK = ENTITY_TYPES.register("ember_flask",
            () -> EntityType.Builder.<dev.zsskayr.merlins_inferno.item.wyvern.EmberFlask>of(dev.zsskayr.merlins_inferno.item.wyvern.EmberFlask::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).fireImmune().clientTrackingRange(4).updateInterval(10)
                    .build(Merlins_inferno.MODID + ":ember_flask"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.item.wyvern.EmberPool>> EMBER_POOL = ENTITY_TYPES.register("ember_pool",
            () -> EntityType.Builder.<dev.zsskayr.merlins_inferno.item.wyvern.EmberPool>of(dev.zsskayr.merlins_inferno.item.wyvern.EmberPool::new, MobCategory.MISC)
                    .sized(0.5F, 0.25F).noSave().noSummon().fireImmune().clientTrackingRange(6).updateInterval(20)
                    .build(Merlins_inferno.MODID + ":ember_pool"));

    // Circe, the Mundane route's boss of the First Circle, the beasts of her house and her spell - see entity.circe.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.circe.CirceEntity>> CIRCE = ENTITY_TYPES.register("circe",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.circe.CirceEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F).eyeHeight(1.56F).clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":circe"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.circe.GroveWolf>> GROVE_WOLF = ENTITY_TYPES.register("grove_wolf",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.circe.GroveWolf::new, MobCategory.CREATURE)
                    .sized(0.6F, 0.85F).eyeHeight(0.68F).clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":grove_wolf"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.circe.GrovePig>> GROVE_PIG = ENTITY_TYPES.register("grove_pig",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.circe.GrovePig::new, MobCategory.CREATURE)
                    .sized(0.9F, 0.9F).clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":grove_pig"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.circe.HexEntity>> CIRCE_HEX = ENTITY_TYPES.register("circe_hex",
            () -> EntityType.Builder.<dev.zsskayr.merlins_inferno.entity.circe.HexEntity>of(dev.zsskayr.merlins_inferno.entity.circe.HexEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(2)
                    .build(Merlins_inferno.MODID + ":circe_hex"));

    // Scale the humanoid body and eye line together. Wings stay outside the hitbox.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.CainEntity>> CAIN = ENTITY_TYPES.register("cain",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.CainEntity::new, MobCategory.MONSTER)
                    .sized(0.6F * CainMotion.MODEL_SCALE, 1.95F * CainMotion.MODEL_SCALE)
                    .eyeHeight(1.75F * CainMotion.MODEL_SCALE)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":cain"));

    // Circle 2 Infernal miniboss - see FleshGolemEntity. The Blockbench model is scaled to this 3-block hitbox.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.FleshGolemEntity>> FLESH_GOLEM = ENTITY_TYPES.register("flesh_golem",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.FleshGolemEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 3.0F)
                    .eyeHeight(2.5F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":flesh_golem"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.CinderEntity>> CINDER = ENTITY_TYPES.register("cinder",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.CinderEntity::new, MobCategory.MONSTER)
                    .sized(1.25F, 1.0F).eyeHeight(.65F).fireImmune().clientTrackingRange(16).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":cinder"));

    // Zaeldris' spear of light - see ZaeldrisSpear. Never saved; small box, synced every other tick so the homing reads smoothly.
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.ZaeldrisSpear>> ZAELDRIS_SPEAR = ENTITY_TYPES.register("zaeldris_spear",
            () -> EntityType.Builder.<dev.zsskayr.merlins_inferno.entity.ZaeldrisSpear>of(dev.zsskayr.merlins_inferno.entity.ZaeldrisSpear::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).noSave().fireImmune().clientTrackingRange(8).updateInterval(2)
                    .build(Merlins_inferno.MODID + ":zaeldris_spear"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.ExcaliburAwakening>> EXCALIBUR_AWAKENING = ENTITY_TYPES.register("excalibur_awakening",
            () -> EntityType.Builder.<dev.zsskayr.merlins_inferno.entity.ExcaliburAwakening>of(dev.zsskayr.merlins_inferno.entity.ExcaliburAwakening::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).noSave().noSummon().fireImmune().clientTrackingRange(10).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":excalibur_awakening"));

    // Circle 2 Celestial bosses sent by the Sin Counter's pursuit - see entity.celestial. Placeholder zombie-sized bodies until
    // their models exist. Hunters are never saved to disk (CelestialBossEntity#shouldBeSaved).
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity>> GEVRIEL = ENTITY_TYPES.register("gevriel",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity::new, MobCategory.MONSTER)
                    // Sized to the model at GevrielMotion.SCALE, levitation included.
                    .sized(1.1F, 3.9F)
                    .eyeHeight(3.6F)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":gevriel"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.celestial.LightBoltEntity>> LIGHT_BOLT = ENTITY_TYPES.register("light_bolt",
            () -> EntityType.Builder.<dev.zsskayr.merlins_inferno.entity.celestial.LightBoltEntity>of(dev.zsskayr.merlins_inferno.entity.celestial.LightBoltEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1)
                    .build(Merlins_inferno.MODID + ":light_bolt"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity>> MIKHAEL = ENTITY_TYPES.register("mikhael",
            () -> EntityType.Builder.of(dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity::new, MobCategory.MONSTER)
                    .sized(dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelTuning.WIDTH,
                            dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelTuning.HEIGHT)
                    .eyeHeight(dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelTuning.EYE_HEIGHT)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build(Merlins_inferno.MODID + ":mikhael"));

    private ModEntityTypes() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
