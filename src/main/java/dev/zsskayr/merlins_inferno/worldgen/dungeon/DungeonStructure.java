package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.slf4j.Logger;

/**
 * A dungeon grown by {@link DungeonPlanner} under a surface template (a graveyard, a ruin), or, without a profile, the
 * surface template alone (it then marks its ground layer with a DATA structure block {@code surface_anchor}). The structure JSON names the
 * profile ({@code merlins_inferno:dungeon_profile} registry) and the weighted surface templates; a surface template marks
 * the head of the stair with a DATA structure block {@code dungeon_entrance:<facing>}. Without a surface the stair opens on
 * the ground at the chunk centre.
 */
public class DungeonStructure extends Structure {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final MapCodec<DungeonStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            ResourceLocation.CODEC.optionalFieldOf("profile").forGetter(s -> s.profile),
            SimpleWeightedRandomList.wrappedCodec(ResourceLocation.CODEC).optionalFieldOf("surface", SimpleWeightedRandomList.empty())
                    .forGetter(s -> s.surface),
            Codec.INT.optionalFieldOf("max_unevenness", 6).forGetter(s -> s.maxUnevenness),
            Codec.BOOL.optionalFieldOf("rotate_surface", true).forGetter(s -> s.rotateSurface)
    ).apply(i, DungeonStructure::new));

    private final Optional<ResourceLocation> profile;
    private final SimpleWeightedRandomList<ResourceLocation> surface;
    private final int maxUnevenness;
    private final boolean rotateSurface;

    public DungeonStructure(StructureSettings settings, Optional<ResourceLocation> profile, SimpleWeightedRandomList<ResourceLocation> surface, int maxUnevenness,
                            boolean rotateSurface) {
        super(settings);
        this.profile = profile;
        this.surface = surface;
        this.maxUnevenness = maxUnevenness;
        this.rotateSurface = rotateSurface;
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.DUNGEON.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        RandomSource random = context.random();
        Optional<ResourceLocation> top = surface.getRandomValue(random);
        Rotation rotation = rotateSurface ? Rotation.getRandom(random) : Rotation.NONE;
        long seed = random.nextLong();
        BlockPos centre = new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
        Integer ground = groundLevel(context.chunkGenerator(), context.heightAccessor(), context.randomState(), context.structureTemplateManager(),
                top.orElse(null), rotation, centre);
        if (ground == null) {
            return Optional.empty();
        }
        List<StructurePiece> pieces = build(context.registryAccess(), context.structureTemplateManager(), top.orElse(null), rotation,
                centre.atY(ground), seed, context.heightAccessor().getMinBuildHeight());
        if (pieces == null) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(centre.atY(ground), builder -> pieces.forEach(builder::addPiece)));
    }

    /** Average ground under the footprint (top block, not the air above), or null over water or too broken ground. */
    private Integer groundLevel(ChunkGenerator generator, LevelHeightAccessor height, RandomState randomState, StructureTemplateManager templates,
                                ResourceLocation top, Rotation rotation, BlockPos centre) {
        Vec3i size = top == null ? new Vec3i(5, 1, 5) : templates.getOrCreate(top).getSize(rotation);
        int ox = centre.getX() - size.getX() / 2, oz = centre.getZ() - size.getZ() / 2;
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                int x = ox + (size.getX() - 1) * i / 3, z = oz + (size.getZ() - 1) * j / 3;
                int surfaceY = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, randomState);
                int floor = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, randomState);
                if (surfaceY - floor > 1 || floor <= height.getMinBuildHeight() + 1) {
                    return null;                     // over water, or over the void (sky islands)
                }
                min = Math.min(min, floor);
                max = Math.max(max, floor);
                sum += floor;
                n++;
            }
        }
        if (max - min > maxUnevenness) {
            return null;
        }
        return Math.round(sum / (float) n) - 1;
    }

    /**
     * Plans and returns every piece of the dungeon with its surface laid so that the surface layer (local y = the
     * entrance marker's y - 1) sits at {@code ground}. Null when the profile is missing or no plan reaches the final room.
     */
    public List<StructurePiece> build(RegistryAccess registries, StructureTemplateManager templates, ResourceLocation top, Rotation rotation,
                                      BlockPos ground, long seed, int minBuildHeight) {
        DungeonProfile prof = profile.flatMap(id -> registries.registry(DungeonProfile.REGISTRY_KEY).map(r -> r.get(id))).orElse(null);
        if (profile.isPresent() && prof == null) {
            LOGGER.warn("Dungeon profile {} is missing", profile.get());
            return null;
        }
        if (prof == null && top == null) {
            return null;
        }
        List<StructurePiece> pieces = new ArrayList<>();
        BlockPos entrance;
        Direction facing;
        if (top != null) {
            DungeonTemplates.Shape shape = DungeonTemplates.of(templates, top, "surface");
            String wanted = prof != null ? "dungeon_entrance" : "surface_anchor";
            DungeonTemplates.Marker mark = shape.markers().stream().filter(m -> m.slot().startsWith(wanted)).findFirst().orElse(null);
            if (mark == null) {
                LOGGER.warn("Surface template {} has no {} marker", top, wanted);
                return null;
            }
            // centre the footprint on the ground point; the marker stands one above the surface layer
            net.minecraft.world.level.levelgen.structure.BoundingBox rel = shape.box(BlockPos.ZERO, rotation);
            BlockPos origin = new BlockPos(ground.getX() - (rel.minX() + rel.maxX()) / 2, ground.getY() + 1 - mark.pos().getY(),
                    ground.getZ() - (rel.minZ() + rel.maxZ()) / 2);
            pieces.add(new DungeonSurfacePiece(templates, top, origin, rotation, ground.getY()));
            if (prof == null) {
                return pieces;                       // a surface structure with nothing below
            }
            entrance = shape.world(mark.pos(), origin, rotation);
            facing = rotation.rotate(Direction.valueOf(mark.slot().substring(mark.slot().indexOf(':') + 1).toUpperCase(java.util.Locale.ROOT)));
        } else {
            entrance = ground.above();
            facing = Direction.SOUTH;
        }
        DungeonPlanner.Plan plan = DungeonPlanner.plan(prof, DungeonPlanner.ShapeSource.of(templates), entrance, facing, seed, minBuildHeight);
        if (plan == null) {
            return null;
        }
        for (DungeonPlanner.Node n : plan.nodes()) {
            long pieceSeed = seed ^ (n.id * 0x9E3779B97F4A7C15L);
            if (n.shape.procedural()) {
                if (n.shape.kind().equals("entrance")) {
                    pieces.add(new DungeonShapedPiece.Stair(n.origin, n.rotation, n.shape.param(), pieceSeed));
                } else {
                    pieces.add(new DungeonShapedPiece.Corridor(n.origin, n.rotation, n.shape.param(), pieceSeed));
                }
            } else {
                pieces.add(new DungeonRoomPiece(templates, n.shape.id(), n.origin, n.rotation, profile.get(), pieceSeed, n.shape.kind(),
                        plan.actions().getOrDefault(n.id, List.of()), n.connectorPositions()));
            }
        }
        for (DungeonPlanner.Seal s : plan.seals()) {
            pieces.add(new DungeonShapedPiece.Seal(s.pos(), s.facing(), s.type(), seed ^ s.pos().asLong()));
        }
        // the stair carves the mausoleum floor: it goes after everything else
        StructurePiece stair = pieces.stream().filter(p -> p instanceof DungeonShapedPiece.Stair).findFirst().orElse(null);
        if (stair != null) {
            pieces.remove(stair);
            pieces.add(stair);
        }
        return pieces;
    }

    public Optional<ResourceLocation> profile() {
        return profile;
    }

    public SimpleWeightedRandomList<ResourceLocation> surface() {
        return surface;
    }
}
