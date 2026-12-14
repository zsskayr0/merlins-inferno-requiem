package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import dev.zsskayr.merlins_inferno.block.witchlight.DawnLighting;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightLanternBlock;
import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The dungeon parts whose size is only known at planning time, built block by block in the same frame as the templates
 * ({@link DungeonTemplates}): the entrance stair (any depth) and the straight corridors that close loops (any length).
 */
public abstract class DungeonShapedPiece extends StructurePiece {
    protected final BlockPos origin;
    protected final Rotation rotation;
    protected final long seed;
    protected final int param;
    private final DungeonTemplates.Shape shape;

    protected DungeonShapedPiece(StructurePieceType type, DungeonTemplates.Shape shape, BlockPos origin, Rotation rotation, long seed) {
        super(type, 0, shape.box(origin, rotation));
        this.shape = shape;
        this.origin = origin;
        this.rotation = rotation;
        this.seed = seed;
        this.param = shape.param();
    }

    protected DungeonShapedPiece(StructurePieceType type, CompoundTag tag, java.util.function.IntFunction<DungeonTemplates.Shape> shapes) {
        super(type, tag);
        this.origin = BlockPos.of(tag.getLong("O"));
        this.rotation = Rotation.valueOf(tag.getString("Rot"));
        this.seed = tag.getLong("Seed");
        this.param = tag.getInt("Param");
        this.shape = shapes.apply(param);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("O", origin.asLong());
        tag.putString("Rot", rotation.name());
        tag.putLong("Seed", seed);
        tag.putInt("Param", param);
    }

    protected BlockPos world(int x, int y, int z) {
        return shape.world(new BlockPos(x, y, z), origin, rotation);
    }

    protected void put(WorldGenLevel level, BoundingBox box, int x, int y, int z, BlockState state) {
        Masonry.set(level, box, world(x, y, z), state.rotate(rotation));
    }

    protected BlockState wall(int x, int y, int z) {
        return Masonry.wall(seed, new BlockPos(x, y, z));
    }

    protected BlockState floor(int x, int y, int z) {
        return Masonry.floor(seed, new BlockPos(x, y, z));
    }

    /** Roof layer of a corridor: foundation, floor, then {@link DungeonTemplates#CORRIDOR_HEIGHT} of air. */
    static final int ROOF = 2 + DungeonTemplates.CORRIDOR_HEIGHT;

    // ---------------------------------------------------------------- the straight corridor
    public static class Corridor extends DungeonShapedPiece {
        public Corridor(BlockPos origin, Rotation rotation, int length, long seed) {
            super(ModStructurePieceTypes.DUNGEON_CORRIDOR.get(), DungeonTemplates.straight(length), origin, rotation, seed);
        }

        public Corridor(CompoundTag tag) {
            super(ModStructurePieceTypes.DUNGEON_CORRIDOR.get(), tag, DungeonTemplates::straight);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box,
                                ChunkPos chunkPos, BlockPos pos) {
            for (int z = 0; z < param; z++) {
                for (int x = 0; x < 5; x++) {
                    boolean edge = x == 0 || x == 4;
                    put(level, box, x, 0, z, Blocks.DEEPSLATE.defaultBlockState());
                    put(level, box, x, 1, z, edge ? wall(x, 1, z) : floor(x, 1, z));
                    for (int y = 2; y < ROOF; y++) {
                        put(level, box, x, y, z, edge ? wall(x, y, z) : Blocks.AIR.defaultBlockState());
                    }
                    put(level, box, x, ROOF, z, z % 3 == 1 && x == 2 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : wall(x, ROOF, z));
                }
                put(level, box, 1, ROOF - 1, z, z % 3 == 1 ? wall(1, ROOF - 1, z) : Masonry.vault(seed, new BlockPos(1, ROOF - 1, z), Direction.WEST));
                put(level, box, 3, ROOF - 1, z, z % 3 == 1 ? wall(3, ROOF - 1, z) : Masonry.vault(seed, new BlockPos(3, ROOF - 1, z), Direction.EAST));
            }
            int trap = param >= 7 && Masonry.roll(seed, BlockPos.ZERO, 41) < TRAP_CHANCE ? param / 2 : -1;
            // a sconce every six blocks, sides alternating, kept off the trap's row
            for (int z = 3, i = 0; z < param - 1; z += 6, i++) {
                int at = Math.abs(z - trap) <= 1 ? z + 2 : z;
                if (at >= param - 1) {
                    continue;
                }
                boolean east = i % 2 == 0;
                put(level, box, east ? 1 : 3, 4, at, WitchlightCollection.WITCHLIGHT_WALL_TORCH.get().defaultBlockState()
                        .setValue(WallTorchBlock.FACING, east ? Direction.EAST : Direction.WEST).setValue(DawnLighting.LIT, true));
            }
            if (trap >= 0) {
                arrowTrap(level, box, trap);
            }
        }

        private static final float TRAP_CHANCE = 0.5F;

        /**
         * A tripwire across the corridor at ankle height, its hooks on both walls; each hook powers the wall block it hangs
         * on, and the dispenser set into the wall just above that block shoots across the corridor at head height.
         */
        private void arrowTrap(WorldGenLevel level, BoundingBox box, int z) {
            for (int side = 0; side < 2; side++) {
                int wallX = side == 0 ? 0 : 4;
                Direction out = side == 0 ? Direction.EAST : Direction.WEST;
                put(level, box, side == 0 ? 1 : 3, 2, z, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, out)
                        .setValue(TripWireHookBlock.ATTACHED, true));
                put(level, box, wallX, 3, z, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, out));
                BlockPos w = world(wallX, 3, z);
                if (box.isInside(w) && level.getBlockEntity(w) instanceof DispenserBlockEntity dispenser) {
                    float r = Masonry.roll(seed, w, 42);
                    dispenser.setItem(0, new ItemStack(Items.ARROW, 6 + (int) (r * 7)));
                    if (r < 0.35F) {
                        dispenser.setItem(4, PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.POISON).copyWithCount(3));
                    }
                }
            }
            put(level, box, 2, 2, z, Blocks.TRIPWIRE.defaultBlockState().setValue(TripWireBlock.EAST, true).setValue(TripWireBlock.WEST, true)
                    .setValue(TripWireBlock.ATTACHED, true));
        }
    }

    // ---------------------------------------------------------------- the entrance stair
    public static class Stair extends DungeonShapedPiece {
        public Stair(BlockPos origin, Rotation rotation, int depth, long seed) {
            super(ModStructurePieceTypes.DUNGEON_STAIR.get(), DungeonTemplates.stair(depth), origin, rotation, seed);
        }

        public Stair(CompoundTag tag) {
            super(ModStructurePieceTypes.DUNGEON_STAIR.get(), tag, DungeonTemplates::stair);
        }

        private int stand(int z, int top) {
            return Math.max(2, top + 1 - z);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box,
                                ChunkPos chunkPos, BlockPos pos) {
            int top = param + 1;
            int length = top + 3;
            for (int z = 0; z < length; z++) {
                int sl = stand(z, top);
                boolean covered = sl + DungeonTemplates.STAIR_HEIGHT <= top;
                int ceil = covered ? sl + DungeonTemplates.STAIR_HEIGHT : Integer.MAX_VALUE;
                for (int x = 0; x < 5; x++) {
                    boolean edge = x == 0 || x == 4;
                    for (int y = 0; y <= top; y++) {
                        if (covered && y == top) {
                            continue;                          // the ground above the covered flight is left as it is
                        }
                        BlockState s;
                        if (y < sl - 1) {
                            s = y == 0 ? Blocks.DEEPSLATE.defaultBlockState() : wall(x, y, z);
                        } else if (y == sl - 1) {
                            if (edge) {
                                s = wall(x, y, z);
                            } else if (sl > 2 && (z == 0 || stand(z - 1, top) > sl)) {   // the head is a step too
                                s = Masonry.step(seed, new BlockPos(x, y, z), Direction.NORTH);
                            } else {
                                s = floor(x, y, z);
                            }
                        } else if (y >= ceil) {
                            s = wall(x, y, z);
                        } else {
                            s = edge ? wall(x, y, z) : Blocks.AIR.defaultBlockState();
                        }
                        put(level, box, x, y, z, s);
                    }
                }
                if (!covered) {
                    // the opening in the building's floor: nothing loose may hang over the head of the stair
                    for (int x = 1; x <= 3; x++) {
                        for (int y = top + 1; y <= top + 3; y++) {
                            BlockPos w = world(x, y, z);
                            if (box.isInside(w) && !level.getBlockState(w).isAir() && !level.getBlockState(w).isSolidRender(level, w)) {
                                level.setBlock(w, Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                    }
                }
                if (covered) {
                    put(level, box, 1, ceil - 1, z, Masonry.vault(seed, new BlockPos(1, ceil - 1, z), Direction.WEST));
                    put(level, box, 3, ceil - 1, z, Masonry.vault(seed, new BlockPos(3, ceil - 1, z), Direction.EAST));
                    // on the centre line, and only under the stair's own vault: the first covered rows are roofed by
                    // whatever ground or floor was there, and a lantern hung from that rim reads as stray
                    if (ceil <= top - 2 && (z - FIRST_LANTERN) % 4 == 0) {
                        put(level, box, 2, ceil - 1, z, Blocks.CHAIN.defaultBlockState());
                        put(level, box, 2, ceil - 2, z, WitchlightCollection.WITCHLIGHT_LANTERN.get().defaultBlockState()
                                .setValue(WitchlightLanternBlock.FACE, AttachFace.CEILING).setValue(DawnLighting.LIT, true));
                    }
                }
            }
            keepDry(level, box, top);
        }

        /** Rows from the head down to here run in the open (under the building, or the sky). */
        private static final int FIRST_LANTERN = 8;

        /**
         * Nothing wet may run down the flight: water standing on the rim of the open rows (a puddle, a swamp pool, a
         * waterlogged block of the building beside the opening) is plugged with mud at ground level and cleared above it.
         */
        private void keepDry(WorldGenLevel level, BoundingBox box, int top) {
            int open = 0;
            while (stand(open, top) + DungeonTemplates.STAIR_HEIGHT > top) {
                open++;
            }
            for (int z = -1; z <= open; z++) {
                for (int x = -1; x <= 5; x++) {
                    for (int y = top; y <= top + 3; y++) {
                        BlockPos w = world(x, y, z);
                        if (!box.isInside(w)) {
                            continue;
                        }
                        BlockState s = level.getBlockState(w);
                        if (s.getFluidState().isEmpty()) {
                            continue;
                        }
                        if (s.hasProperty(BlockStateProperties.WATERLOGGED)) {
                            level.setBlock(w, s.setValue(BlockStateProperties.WATERLOGGED, false), 2);
                        } else {
                            level.setBlock(w, y == top ? Blocks.MUD.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- a sealed doorway
    public static class Seal extends StructurePiece {
        private final BlockPos pos;
        private final Direction facing;
        private final String kind;
        private final long seed;

        public Seal(BlockPos pos, Direction facing, String kind, long seed) {
            super(ModStructurePieceTypes.DUNGEON_SEAL.get(), 0, box(pos, facing));
            this.pos = pos;
            this.facing = facing;
            this.kind = kind;
            this.seed = seed;
        }

        public Seal(CompoundTag tag) {
            super(ModStructurePieceTypes.DUNGEON_SEAL.get(), tag);
            this.pos = BlockPos.of(tag.getLong("P"));
            this.facing = Direction.from3DDataValue(tag.getInt("F"));
            this.kind = tag.getString("K");
            this.seed = tag.getLong("Seed");
        }

        private static BoundingBox box(BlockPos pos, Direction facing) {
            Direction side = facing.getClockWise();
            BlockPos a = pos.relative(side, -1);
            BlockPos b = pos.relative(side, 1).above(DungeonTemplates.STAIR_HEIGHT - 1);
            BlockPos c = pos.relative(facing.getOpposite());
            return BoundingBox.fromCorners(a, b).encapsulate(c);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putLong("P", pos.asLong());
            tag.putInt("F", facing.get3DDataValue());
            tag.putString("K", kind);
            tag.putLong("Seed", seed);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box,
                                ChunkPos chunkPos, BlockPos origin) {
            Direction side = facing.getClockWise();
            for (int s = -1; s <= 1; s++) {
                for (int k = 0; k < DungeonTemplates.STAIR_HEIGHT; k++) {
                    BlockPos p = pos.relative(side, s).above(k);
                    float r = Masonry.roll(seed, p, 21);
                    BlockState st = switch (kind) {
                        case "secret" -> (r < 0.6F ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).defaultBlockState();
                        case "cave_in" -> (r < 0.3F ? Blocks.COBBLESTONE : r < 0.5F ? Blocks.GRAVEL : r < 0.7F ? Blocks.MOSSY_COBBLESTONE
                                : r < 0.85F ? Blocks.ROOTED_DIRT : Blocks.DIRT).defaultBlockState();
                        default -> Masonry.wall(seed, p);
                    };
                    Masonry.set(level, box, p, st);
                }
            }
            if (kind.equals("secret")) {
                BlockPos front = pos.relative(facing.getOpposite());
                if (box.isInside(front) && level.getBlockState(front).isAir()) {
                    level.setBlock(front, Blocks.COBWEB.defaultBlockState(), 2);   // the one hint
                }
            }
        }
    }
}
