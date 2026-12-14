package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/**
 * Everything that makes one dungeon family different from another, as data: which templates it is built from, how many rooms
 * and branches it gets, how deep it may dig, who guards it, what it pays and how far it has rotted. Lives in the datapack
 * registry {@code merlins_inferno:dungeon_profile} ({@code data/<ns>/merlins_inferno/dungeon_profile/<name>.json}); the
 * planner ({@link DungeonPlanner}) knows nothing about catacombs, the Gloommire profiles are its first users.
 */
public record DungeonProfile(Templates templates, Layout layout, Encounters encounters, Loot loot, Decay decay) {
    public static final ResourceKey<Registry<DungeonProfile>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "dungeon_profile"));

    public static final Codec<DungeonProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
            Templates.CODEC.fieldOf("templates").forGetter(DungeonProfile::templates),
            Layout.CODEC.fieldOf("layout").forGetter(DungeonProfile::layout),
            Encounters.CODEC.fieldOf("encounters").forGetter(DungeonProfile::encounters),
            Loot.CODEC.fieldOf("loot").forGetter(DungeonProfile::loot),
            Decay.CODEC.optionalFieldOf("decay", Decay.NONE).forGetter(DungeonProfile::decay)
    ).apply(i, DungeonProfile::new));

    /** Inclusive integer range written as {@code {"min": a, "max": b}}. */
    public record Range(int min, int max) {
        public static final Codec<Range> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("min").forGetter(Range::min),
                Codec.INT.fieldOf("max").forGetter(Range::max)
        ).apply(i, Range::new));

        public int sample(RandomSource random) {
            return max <= min ? min : min + random.nextInt(max - min + 1);
        }
    }

    /**
     * Room templates by room kind (several variants each), weighted corridor templates, and the corner piece loops are bent
     * with. Every template follows the connector convention in {@link DungeonTemplates}.
     */
    public record Templates(Map<String, List<ResourceLocation>> rooms, Map<ResourceLocation, Float> corridors, ResourceLocation turn) {
        public static final Codec<Templates> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Codec.STRING, ResourceLocation.CODEC.listOf()).fieldOf("rooms").forGetter(Templates::rooms),
                Codec.unboundedMap(ResourceLocation.CODEC, Codec.FLOAT).fieldOf("corridors").forGetter(Templates::corridors),
                ResourceLocation.CODEC.fieldOf("turn").forGetter(Templates::turn)
        ).apply(i, Templates::new));
    }

    /** The shape of the graph: main path, branches, secret room, loops, and how far and deep it may spread. */
    public record Layout(Range entryDepth, Range mainRooms, Range totalRooms, Range corridorChain, Range branches, Range branchChain,
                         float branchDeeper, Map<String, Float> mainPool, Map<String, Float> branchPool, List<String> required,
                         String finalRoom, Map<String, Integer> maxCount, Optional<String> secretRoom, float secretChance, int loops,
                         Bounds bounds) {
        public static final Codec<Layout> CODEC = RecordCodecBuilder.create(i -> i.group(
                Range.CODEC.fieldOf("entry_depth").forGetter(Layout::entryDepth),
                Range.CODEC.fieldOf("main_rooms").forGetter(Layout::mainRooms),
                Range.CODEC.fieldOf("total_rooms").forGetter(Layout::totalRooms),
                Range.CODEC.fieldOf("corridor_chain").forGetter(Layout::corridorChain),
                Range.CODEC.fieldOf("branches").forGetter(Layout::branches),
                Range.CODEC.fieldOf("branch_chain").forGetter(Layout::branchChain),
                Codec.FLOAT.optionalFieldOf("branch_deeper", 0.3F).forGetter(Layout::branchDeeper),
                Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("main_pool").forGetter(Layout::mainPool),
                Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("branch_pool").forGetter(Layout::branchPool),
                Codec.STRING.listOf().optionalFieldOf("required", List.of()).forGetter(Layout::required),
                Codec.STRING.fieldOf("final_room").forGetter(Layout::finalRoom),
                Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("max_count", Map.of()).forGetter(Layout::maxCount),
                Codec.STRING.optionalFieldOf("secret_room").forGetter(Layout::secretRoom),
                Codec.FLOAT.optionalFieldOf("secret_chance", 0F).forGetter(Layout::secretChance),
                Codec.INT.optionalFieldOf("loops", 0).forGetter(Layout::loops),
                Bounds.CODEC.fieldOf("bounds").forGetter(Layout::bounds)
        ).apply(i, Layout::new));
    }

    /** How far from the entrance (blocks, horizontally) and how far below the surface the dungeon may reach, and how many
     *  deterministic re-plans are allowed before the site is given up. */
    public record Bounds(int radius, int maxDepth, int replans) {
        public static final Codec<Bounds> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("radius").forGetter(Bounds::radius),
                Codec.INT.fieldOf("max_depth").forGetter(Bounds::maxDepth),
                Codec.INT.optionalFieldOf("replans", 8).forGetter(Bounds::replans)
        ).apply(i, Bounds::new));
    }

    /** One weighted mob of an encounter table. */
    public record Mob(ResourceLocation entity, int weight) {
        public static final Codec<Mob> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("entity").forGetter(Mob::entity),
                Codec.INT.optionalFieldOf("weight", 1).forGetter(Mob::weight)
        ).apply(i, Mob::new));
    }

    /** How spawners are tuned. */
    public record Spawner(int spawnCount, int maxNearby, int playerRange, int minDelay, int maxDelay, int spawnRange) {
        public static final Spawner DEFAULT = new Spawner(3, 6, 12, 240, 640, 4);
        public static final Codec<Spawner> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("spawn_count", 3).forGetter(Spawner::spawnCount),
                Codec.INT.optionalFieldOf("max_nearby", 6).forGetter(Spawner::maxNearby),
                Codec.INT.optionalFieldOf("player_range", 12).forGetter(Spawner::playerRange),
                Codec.INT.optionalFieldOf("min_delay", 240).forGetter(Spawner::minDelay),
                Codec.INT.optionalFieldOf("max_delay", 640).forGetter(Spawner::maxDelay),
                Codec.INT.optionalFieldOf("spawn_range", 4).forGetter(Spawner::spawnRange)
        ).apply(i, Spawner::new));
    }

    /**
     * Encounter budget: how many of the templates' {@code enc:<table>} slots become spawners. The final room keeps
     * {@code final_guard} of its own; ritual tables (witches) are rarer; {@code quiet_chance} leaves branch rooms empty.
     */
    public record Encounters(Range budget, int finalGuard, List<String> ritualTables, int ritualMax, float quietChance, Spawner spawner,
                             Map<String, List<Mob>> tables) {
        public static final Codec<Encounters> CODEC = RecordCodecBuilder.create(i -> i.group(
                Range.CODEC.fieldOf("budget").forGetter(Encounters::budget),
                Codec.INT.optionalFieldOf("final_guard", 1).forGetter(Encounters::finalGuard),
                Codec.STRING.listOf().optionalFieldOf("ritual_tables", List.of()).forGetter(Encounters::ritualTables),
                Codec.INT.optionalFieldOf("ritual_max", 1).forGetter(Encounters::ritualMax),
                Codec.FLOAT.optionalFieldOf("quiet_chance", 0.25F).forGetter(Encounters::quietChance),
                Spawner.CODEC.optionalFieldOf("spawner", Spawner.DEFAULT).forGetter(Encounters::spawner),
                Codec.unboundedMap(Codec.STRING, Mob.CODEC.listOf()).fieldOf("tables").forGetter(Encounters::tables)
        ).apply(i, Encounters::new));
    }

    /** Loot tables by slot tier ({@code minor}, {@code pot}, {@code major}, {@code treasury}, {@code founder}). */
    public record Loot(float minorChance, Map<String, ResourceLocation> tables) {
        public static final Codec<Loot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("minor_chance", 0.5F).forGetter(Loot::minorChance),
                Codec.unboundedMap(Codec.STRING, ResourceLocation.CODEC).fieldOf("tables").forGetter(Loot::tables)
        ).apply(i, Loot::new));
    }

    /** Weathering applied after the templates are laid: chances per block (see {@link DungeonRoomPiece}). */
    public record Decay(float moss, float crack, float web, float roots, float mire, float puddle, float quicksilt, float rubble) {
        public static final Decay NONE = new Decay(0, 0, 0, 0, 0, 0, 0, 0);
        public static final Codec<Decay> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("moss", 0F).forGetter(Decay::moss),
                Codec.FLOAT.optionalFieldOf("crack", 0F).forGetter(Decay::crack),
                Codec.FLOAT.optionalFieldOf("web", 0F).forGetter(Decay::web),
                Codec.FLOAT.optionalFieldOf("roots", 0F).forGetter(Decay::roots),
                Codec.FLOAT.optionalFieldOf("mire", 0F).forGetter(Decay::mire),
                Codec.FLOAT.optionalFieldOf("puddle", 0F).forGetter(Decay::puddle),
                Codec.FLOAT.optionalFieldOf("quicksilt", 0F).forGetter(Decay::quicksilt),
                Codec.FLOAT.optionalFieldOf("rubble", 0F).forGetter(Decay::rubble)
        ).apply(i, Decay::new));
    }
}
