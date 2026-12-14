package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Reads the connector convention out of dungeon templates.
 * <ul>
 * <li>y=0 foundation, y=1 floor, walkable from y=2. Corridors are {@link #CORRIDOR_HEIGHT} tall inside and their connectors
 * stand at y=2; rooms are sunk {@link #ROOM_SINK} below them, so a room's connectors stand at y=2+sink with steps down
 * behind each doorway.</li>
 * <li>A connector is a jigsaw block on the centre cell of a 3x3 doorway at y=2, its front facing out of the template; its
 * {@code name} ends in the connector tag ({@code door}, {@code secret}). Two templates join with their jigsaw cells
 * adjacent and fronts opposed.</li>
 * <li>Content slots are DATA structure blocks whose metadata is {@code <slot>|<block that stands there>}: {@code enc:<table>},
 * {@code loot:<tier>}, {@code guardian}, {@code light}, {@code dungeon_entrance:<facing>}.</li>
 * </ul>
 * Procedural shapes (the entrance stair and loop corridors of any length) follow the same frame.
 */
public final class DungeonTemplates {
    /** Walkable height inside corridors: y 2..5 of the corridor frame, roof at 6. */
    public static final int CORRIDOR_HEIGHT = 4;
    /** Headroom over every flight of stairs (the entrance stair included): with less the player bumps the step above. */
    public static final int STAIR_HEIGHT = 5;
    /** Rooms are sunk this much below the corridor floor; each doorway opens on a flight of steps down into the room. */
    public static final int ROOM_SINK = 2;

    public record Connector(BlockPos pos, Direction facing, String tag) {
    }

    public record Marker(BlockPos pos, String meta) {
        public String slot() {
            int bar = meta.indexOf('|');
            return bar < 0 ? meta : meta.substring(0, bar);
        }
    }

    /** A template's footprint, connectors and slots in its own frame; {@code id} is null for procedural shapes. */
    public record Shape(ResourceLocation id, String kind, String variant, Vec3i size, List<Connector> connectors, List<Marker> markers,
                        int param) {
        public BlockPos world(BlockPos local, BlockPos origin, Rotation rotation) {
            return StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
        }

        public BoundingBox box(BlockPos origin, Rotation rotation) {
            BlockPos a = StructureTemplate.transform(BlockPos.ZERO, Mirror.NONE, rotation, BlockPos.ZERO);
            BlockPos b = StructureTemplate.transform(new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1), Mirror.NONE, rotation,
                    BlockPos.ZERO);
            return BoundingBox.fromCorners(a, b).move(origin);
        }

        public boolean procedural() {
            return id == null;
        }
    }

    private static final Map<StructureTemplate, Shape> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    private DungeonTemplates() {
    }

    public static Shape of(StructureTemplateManager manager, ResourceLocation id, String kind) {
        StructureTemplate template = manager.getOrCreate(id);
        return CACHE.computeIfAbsent(template, t -> read(t, id, kind));
    }

    private static Shape read(StructureTemplate template, ResourceLocation id, String kind) {
        StructurePlaceSettings identity = new StructurePlaceSettings();
        List<Connector> connectors = new ArrayList<>();
        for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, identity, Blocks.JIGSAW)) {
            CompoundTag nbt = info.nbt();
            String name = nbt == null ? "door" : nbt.getString("name");
            String tag = name.substring(name.lastIndexOf('/') + 1);
            connectors.add(new Connector(info.pos().immutable(), JigsawBlock.getFrontFacing(info.state()), tag));
        }
        List<Marker> markers = new ArrayList<>();
        for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, identity, Blocks.STRUCTURE_BLOCK)) {
            if (info.nbt() != null && "DATA".equals(info.nbt().getString("mode"))) {
                markers.add(new Marker(info.pos().immutable(), info.nbt().getString("metadata")));
            }
        }
        String path = id.getPath();
        String variant = path.substring(path.lastIndexOf('/') + 1);
        return new Shape(id, kind, variant, template.getSize(), List.copyOf(connectors), List.copyOf(markers), 0);
    }

    /** A plain vaulted corridor {@code length} blocks long (see {@link DungeonCorridorPiece}). */
    public static Shape straight(int length) {
        return new Shape(null, "corridor", "straight_" + length, new Vec3i(5, CORRIDOR_HEIGHT + 3, length),
                List.of(new Connector(new BlockPos(2, 2, 0), Direction.NORTH, "door"), new Connector(new BlockPos(2, 2, length - 1), Direction.SOUTH, "door")),
                List.of(), length);
    }

    /**
     * The stair from a mausoleum floor down {@code depth} steps (see {@link DungeonStairPiece}). Local y = depth+1 is the floor of
     * the building above; the head of the stair opens at local (2, top, 1..3); the foot connector faces south.
     */
    public static Shape stair(int depth) {
        int top = depth + 1;
        int length = top + 3;
        // three rows over the floor above are included: the opening is cleared of loose things (slabs, carpets, plants)
        return new Shape(null, "entrance", "stair_" + depth, new Vec3i(5, top + 4, length),
                List.of(new Connector(new BlockPos(2, 2, length - 1), Direction.SOUTH, "door")), List.of(), depth);
    }
}
