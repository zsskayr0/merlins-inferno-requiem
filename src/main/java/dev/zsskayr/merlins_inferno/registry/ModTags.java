package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * {@link TagKey} constants for tags this mod defines (data files live under
 * {@code data/merlins_inferno/tags/}).
 */
public final class ModTags {

    public static final class EntityTypes {
        /** What lives in Soul Lava and is never burnt by it: the Cinder. */
        public static final TagKey<EntityType<?>> SOUL_LAVA_DWELLERS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "soul_lava_dwellers"));

        /**
         * "Humans": villagers and their variants, plus the raid/illager cast (pillagers,
         * vindicators, evokers, illusioners, ravagers, witches) - what Demonblood's +10% damage
         * bonus ({@code DemonbloodCombatHandler}) and the "Evil" enchantment both target.
         */
        public static final TagKey<EntityType<?>> HUMANS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "humans"));

        /** Same roster the "Evil" enchantment discounts/bonuses against - see SeraphiumCombatHandler. */
        public static final TagKey<EntityType<?>> PASSIVE_MOBS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "passive_mobs"));
        public static final TagKey<EntityType<?>> NEUTRAL_MOBS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "neutral_mobs"));

        /**
         * Cross-mod compat hook for anything that adds "fairy" mobs - empty by default (this mod
         * doesn't know which fairy-adding mods, if any, are installed). Add entries with
         * {@code "required": false} to {@code data/merlins_inferno/tags/entity_type/fairies.json}
         * for specific mods as they're identified - see {@code data/merlins_inferno/loot_modifiers/fae_essence_from_fairies.json}.
         */
        public static final TagKey<EntityType<?>> FAIRIES = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fairies"));

        /**
         * The faithful of the Sacred Cult of El: killing one adds to the world's Sin Counter (from Circle II on), each with its
         * configurable weight - see {@code celestial.CelestialPursuitHandler}.
         */
        public static final TagKey<EntityType<?>> SINFUL_KILLS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sinful_kills"));

        /**
         * Bosses whose loot appears in a chest when they die, instead of dropping on the ground - see
         * {@code event.BossRewardChestHandler}. Other mods' bosses can join with their own
         * {@code <namespace>:chests/boss/<entity>} loot table.
         */
        public static final TagKey<EntityType<?>> REWARD_CHEST_BOSSES = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "reward_chest_bosses"));

        /**
         * Every boss/miniboss the Champion Seeker ({@code item.ChampionSeekerItem}) will point at - a
         * broader roster than {@link #REWARD_CHEST_BOSSES} (includes minibosses like the Starved,
         * Grymn and Dullahan, not just the three Circle 1 bosses).
         */
        public static final TagKey<EntityType<?>> BOSS_COMPASS_TARGETS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "boss_compass_targets"));

        /** "Toque do Druida"'s bonus-loot roster for swords - see {@code event.DruidsTouchHandler}. */
        public static final TagKey<EntityType<?>> MAGICAL_MOBS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "magical_mobs"));

        /**
         * Mundane, entirely non-magical fauna (cows, sheep, wolves, ordinary Overworld critters) -
         * Rowanwood's intrinsic weak side, see {@code event.SylvanCombatHandler}. Deliberately
         * excludes anything with a magical/supernatural nature even if it looks "ordinary" at a
         * glance - Piglins (Nether-born), Iron/Snow Golems (magic constructs), the Warden, Endermen,
         * skeleton horses, and Striders are all left out for that reason. Disjoint from
         * {@link #MAGICAL_MOBS}, which gets the opposite treatment.
         */
        public static final TagKey<EntityType<?>> RIGID_MOBS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "rigid_mobs"));

        /** What a hungry Krandal takes, in the lava or on its banks. */
        public static final TagKey<EntityType<?>> KRANDAL_PREY = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "krandal_prey"));

        /** The meat animals a wild Hyde hunts. */
        public static final TagKey<EntityType<?>> HYDE_PREY = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_prey"));
        /** Prey a hungry Hyde wants above all (pig, hoglin). */
        public static final TagKey<EntityType<?>> HYDE_PREY_FAVOURED = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_prey_favoured"));
        /** Small game: taken when nothing better is close (chicken, rabbit). */
        public static final TagKey<EntityType<?>> HYDE_PREY_MINOR = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_prey_minor"));

        /**
         * Demons (the Imp so far; future demons join here): take extra damage from Seraphium
         * weapons - see {@code event.SeraphiumCombatHandler}.
         */
        public static final TagKey<EntityType<?>> DEMON = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "demon"));

        /** The Celestial bosses (Gevriel, Mikhael): prey of the Infernal route's mobs. */
        public static final TagKey<EntityType<?>> CELESTIALS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "celestials"));

        /**
         * Mobs allowed to spread Sanctified by melee when they carry it (see
         * {@code event.SanctifiedCombatHandler}). Empty by default: a mob holding Sanctified
         * doesn't infect players unless it's explicitly listed here.
         */
        public static final TagKey<EntityType<?>> SANCTIFIED_CARRIERS = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sanctified_carriers"));

        /** Anything supernatural - demons, angels, the undead, the End, magic beasts: Eldren's Hunter hits them harder (event.EldrenCombatHandler). */
        public static final TagKey<EntityType<?>> SUPERNATURAL = TagKey.create(Registries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "supernatural"));

        private EntityTypes() {
        }
    }

    public static final class Biomes {
        /** Where Coursers of a breed live. */
        public static TagKey<net.minecraft.world.level.biome.Biome> courser(dev.zsskayr.merlins_inferno.entity.courser.CourserKind kind) {
            return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "courser_" + kind.id()));
        }
    }

    public static final class Blocks {
        /** The natural ground a nest makes its bed in. See {@code nest.NestBlockEntity}. */
        public static final TagKey<Block> NEST_GROUND = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "nest_ground"));
        /**
         * Ores a "Toque do Druida" tool gives extra drops from - redstone, lapis, emerald (via the
         * shared {@code c:ores/*} tags, so other mods' ores count) and glowstone. See
         * {@code event.DruidsTouchHandler}.
         */
        public static final TagKey<Block> DRUIDS_TOUCH_ORES = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "druids_touch_ores"));

        /** Magical ores and chests The Sight of the Druidic Trance outlines through walls - see {@code client.EdenweedSight}. */
        public static final TagKey<Block> SIGHT_REVEALED = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sight_revealed"));

        /** Blocks no player can break before the world reaches Circle 3, nor after it without a tool of that Circle (the Carmite family, dungeon walls). See {@code event.CircleLockedBlocks}. */
        public static final TagKey<Block> CIRCLE_3_LOCKED = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "circle_3_locked"));

        /** Ground a Haunted Tree of the land itself may stand on: its soil, and the bare rock and sand of the open country. */
        public static final TagKey<Block> HAUNTED_TREE_GROUND = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "haunted_tree_ground"));
        /** Where a Haunted Sapling grows: netherrack and the nyliums. */
        /** Ground a Hyde runs faster and cheaper on. */
        public static final TagKey<Block> HYDE_ROAD = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_road"));
        public static final TagKey<Block> HAUNTED_TREE_SOIL = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "haunted_tree_soil"));

        /** What a Luminite tool cannot harvest: netherite's list, minus the Virtue Altar, which only Luminite may mine (see ModTiers.LUMINITE). */
        public static final TagKey<Block> INCORRECT_FOR_LUMINITE_TOOL = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "incorrect_for_luminite_tool"));

        public static final TagKey<Block> HELL_FORGE_SPEED_CATALYSTS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hell_forge_speed_catalysts"));
        public static final TagKey<Block> HELL_FORGE_YIELD_CATALYSTS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hell_forge_yield_catalysts"));
        public static final TagKey<Block> BLIGHTED_STABILIZERS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "blighted_stabilizers"));
        public static final TagKey<Block> BLIGHTED_BELLOWS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "blighted_bellows"));
        public static final TagKey<Block> BLIGHTED_ECONOMIZERS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "blighted_economizers"));
        public static final TagKey<Block> BLIGHTED_WARDS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "blighted_wards"));

        /** What a Verdant's breath turns to grass. See {@code entity.wyvern.spring}. */
        public static final TagKey<Block> SPRING_SOIL = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "spring_soil"));
        /** Bare rock that it turns to moss. See {@code entity.wyvern.spring}. */
        public static final TagKey<Block> SPRING_STONE = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "spring_stone"));
        /** Masonry that goes mossy under it, in what the world was generated with; whatever has no mossy kind is left. See {@code entity.wyvern.spring}. */
        public static final TagKey<Block> SPRING_WEATHERS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "spring_weathers"));
        /** What its plants grow on. See {@code entity.wyvern.spring}. */
        public static final TagKey<Block> SPRING_CLINGS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "spring_clings"));
        /** Signs that something was built here: it changes nothing within four metres of one. See {@code entity.wyvern.spring}. */
        public static final TagKey<Block> SPRING_WORKED = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "spring_worked"));
        /** The flowers that come up in it. See {@code entity.wyvern.spring}. */
        public static final TagKey<Block> SPRING_FLOWERS = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "spring_flowers"));

        private Blocks() {
        }
    }

    public static final class Items {
        /** What the free hand of somebody with an egg under their arm is still good for, besides food, drink, a shield and a one-handed blow. See {@code nest.EggCarrying}. */
        public static final TagKey<Item> EGG_FREE_HAND = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "egg_free_hand"));
        /** Weapons that take both hands: whoever carries an egg cannot strike with them. The ones Epic Fight has so, see {@code nest.EggCarrying}. */
        public static final TagKey<Item> TWO_HANDED = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "two_handed"));
        /** What a Nest block takes for one of its materials, or as the soul of a large one. See {@code nest.NestPlan}. */
        public static TagKey<Item> nest(String what) { return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "nest/" + what)); }
        /** Common wrench tag: ours is in it (other mods read it), and any wrench in it works on the Hell Forge. */
        public static final TagKey<Item> WRENCHES = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
        /** The only tools that break {@link Blocks#CIRCLE_3_LOCKED} blocks, once the world is in Circle 3. */
        public static final TagKey<Item> CIRCLE_3_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "circle_3_tools"));
        /**
         * The armour each wings route is at home with: wings of that route are slowed by any other armour stronger than iron
         * (see WingsItem). Mundane is the Druidic road, Seraph the Angelical one, Fallen the Infernal one.
         */
        public static final TagKey<Item> MUNDANE_WINGS_ARMOR = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mundane_wings_armor"));
        public static final TagKey<Item> SERAPH_WINGS_ARMOR = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "seraph_wings_armor"));
        public static final TagKey<Item> FALLEN_WINGS_ARMOR = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fallen_wings_armor"));

        /** Every Demonblood tool/weapon - grants the intrinsic +10% damage bonus vs {@link EntityTypes#HUMANS}. */
        public static final TagKey<Item> DEMONBLOOD_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "demonblood_tools"));

        /** Anything demonic a player can carry - Templars turn on a player holding any of it (see TemplarEntity#isDemonic). */
        public static final TagKey<Item> DEMONIC_ITEMS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "demonic_items"));

        /** Every Demonblood armor piece - grants the Demon's Fury trait (see DemonbloodCombatHandler). */
        public static final TagKey<Item> DEMONBLOOD_ARMOR = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "demonblood_armor"));

        /** Every Seraphium tool/weapon - see SeraphiumCombatHandler for what this grants. */
        public static final TagKey<Item> SERAPHIUM_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "seraphium_tools"));

        /** Every Ebony tool/weapon - Evil II built in, and the withering touch of EbonyCombatHandler. */
        public static final TagKey<Item> EBONY_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "ebony_tools"));

        /** Every Luminite tool/weapon - Holy II built in, and the star-struck touch of LuminiteCombatHandler. */
        public static final TagKey<Item> LUMINITE_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "luminite_tools"));

        /** Every Eldren tool/weapon (Circle 2, Mundane route). Nothing reads it yet besides route_mundane. */
        public static final TagKey<Item> ELDREN_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "eldren_tools"));

        /** Anything celestial a player can carry - the mirror of {@link #DEMONIC_ITEMS}; nothing reads it yet. */
        public static final TagKey<Item> CELESTIAL_ITEMS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "celestial_items"));

        /** The gear of each route, whatever its Circle - at home in the route's dimensions it wears slower and digs faster (see RouteHome). Add new sets here. */
        public static final TagKey<Item> ROUTE_MUNDANE = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "route_mundane"));
        public static final TagKey<Item> ROUTE_INFERNAL = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "route_infernal"));
        public static final TagKey<Item> ROUTE_ANGELICAL = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "route_angelical"));

        /** Every Rowanwood tool/weapon - see SylvanCombatHandler for what this grants. */
        public static final TagKey<Item> SYLVAN_TOOLS = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sylvan_tools"));

        /** Gold materials an Imp will steal from the ground or from a player's hand - see {@code entity.ai.ImpStealGoal}. */
        public static final TagKey<Item> IMP_STEALABLE = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "imp_stealable"));

        /**
         * What the Dullahan flees from in the legend: an item of this tag lying near it is eaten and
         * paralyzes it (see {@code entity.DullahanEntity}). Gold ingots by default - other mods can
         * add their own "gold-like" items.
         */
        public static final TagKey<Item> DULLAHAN_REPELLENT = TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "dullahan_repellent"));

        private Items() {
        }
    }

    private ModTags() {
    }
}
