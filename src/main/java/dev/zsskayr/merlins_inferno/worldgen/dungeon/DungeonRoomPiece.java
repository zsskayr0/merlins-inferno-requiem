package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import dev.zsskayr.merlins_inferno.block.witchlight.DawnLighting;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightLanternBlock;
import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.ChunkPos;

/**
 * One planned room or corridor template. After the template is laid it turns its content slots into what the planner decided
 * (spawners, loot, lights, nothing) and weathers itself from the profile's decay: moss and cracks, roots through the vault,
 * mire soil, puddles, quicksilt pockets, rubble and webs on the floor, never on a doorway.
 */
public class DungeonRoomPiece extends TemplateStructurePiece {
    private final ResourceLocation profileId;
    private final long seed;
    private final String role;
    private final List<DungeonPlanner.Action> actions;
    private final long[] doors;

    public DungeonRoomPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos origin, Rotation rotation, ResourceLocation profileId,
                            long seed, String role, List<DungeonPlanner.Action> actions, List<BlockPos> doors) {
        super(ModStructurePieceTypes.DUNGEON_ROOM.get(), 0, manager, template, template.toString(), settings(rotation), origin);
        this.profileId = profileId;
        this.seed = seed;
        this.role = role;
        this.actions = List.copyOf(actions);
        this.doors = doors.stream().mapToLong(BlockPos::asLong).toArray();
    }

    public DungeonRoomPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructurePieceTypes.DUNGEON_ROOM.get(), tag, manager, id -> settings(Rotation.valueOf(tag.getString("Rot"))));
        this.profileId = ResourceLocation.parse(tag.getString("Profile"));
        this.seed = tag.getLong("Seed");
        this.role = tag.getString("Role");
        List<DungeonPlanner.Action> list = new ArrayList<>();
        for (Tag t : tag.getList("Actions", Tag.TAG_COMPOUND)) {
            CompoundTag a = (CompoundTag) t;
            list.add(new DungeonPlanner.Action(BlockPos.of(a.getLong("P")), a.getString("A")));
        }
        this.actions = list;
        this.doors = tag.getLongArray("Doors");
    }

    /** The template's room kind ({@code corridor} for corridor templates). */
    public String kind() {
        return role;
    }

    static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setIgnoreEntities(true)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putString("Profile", profileId.toString());
        tag.putLong("Seed", seed);
        tag.putString("Role", role);
        ListTag list = new ListTag();
        for (DungeonPlanner.Action a : actions) {
            CompoundTag c = new CompoundTag();
            c.putLong("P", a.pos().asLong());
            c.putString("A", a.action());
            list.add(c);
        }
        tag.put("Actions", list);
        tag.put("Doors", new LongArrayTag(doors));
    }

    /** A slot's structure block gives way to the block that stood in that cell when the template was built. */
    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        restoreUnder(name, pos, level, box, placeSettings.getRotation());
    }

    static void restoreUnder(String name, BlockPos pos, ServerLevelAccessor level, BoundingBox box, Rotation rotation) {
        if (!box.isInside(pos)) {
            return;
        }
        int bar = name.indexOf('|');
        BlockState state = Blocks.AIR.defaultBlockState();
        if (bar >= 0) {
            try {
                state = BlockStateParser.parseForBlock(level.holderLookup(Registries.BLOCK), name.substring(bar + 1), false).blockState();
            } catch (CommandSyntaxException e) {
                state = Blocks.AIR.defaultBlockState();
            }
        }
        level.setBlock(pos, state.rotate(rotation), 2);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random, BoundingBox box,
                            ChunkPos chunkPos, BlockPos pos) {
        super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);
        DungeonProfile profile = level.registryAccess().registry(DungeonProfile.REGISTRY_KEY).map(r -> r.get(profileId)).orElse(null);
        if (profile == null) {
            return;
        }
        for (DungeonPlanner.Action a : actions) {
            if (box.isInside(a.pos())) {
                apply(level, profile, a, random);
            }
        }
        weather(level, profile.decay(), box);
    }

    private void apply(WorldGenLevel level, DungeonProfile profile, DungeonPlanner.Action a, RandomSource random) {
        BlockPos p = a.pos();
        String act = a.action();
        if (act.startsWith("spawner:")) {
            List<DungeonProfile.Mob> mobs = profile.encounters().tables().get(act.substring(8));
            if (mobs == null || mobs.isEmpty()) {
                return;
            }
            BlockPos at = hang(level, p);
            level.setBlock(at, Blocks.SPAWNER.defaultBlockState(), 2);
            if (level.getBlockEntity(at) instanceof SpawnerBlockEntity spawner) {
                spawner.getSpawner().load(null, at, spawnerTag(mobs, profile.encounters().spawner()));
                spawner.setChanged();
            }
        } else if (act.startsWith("loot:")) {
            BlockEntity be = level.getBlockEntity(p);
            String tier = act.substring(5);
            if (be instanceof net.minecraft.world.level.block.entity.DecoratedPotBlockEntity && tier.equals("minor")
                    && profile.loot().tables().containsKey("pot")) {
                tier = "pot";      // an urn holds an urn's worth
            }
            ResourceLocation table = profile.loot().tables().get(tier);
            if (table == null) {
                return;
            }
            if (!(be instanceof RandomizableContainer)) {
                level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), 2);
            }
            RandomizableContainer.setBlockEntityLootTable(level, random, p, ResourceKey.create(Registries.LOOT_TABLE, table));
        } else if (act.equals("empty")) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST)) {
                float r = Masonry.roll(seed, p, 31);
                level.setBlock(p, r < 0.5F ? Blocks.COBWEB.defaultBlockState() : r < 0.75F ? Blocks.BONE_BLOCK.defaultBlockState()
                        : Blocks.AIR.defaultBlockState(), 2);
            }
        } else if (act.equals("light")) {
            if (level.getBlockState(p).isAir()) {
                // placed burning: worldgen never books the Dawn check, so an unlit one would wait for a random tick
                level.setBlock(p, WitchlightCollection.WITCHLIGHT_LANTERN.get().defaultBlockState()
                        .setValue(WitchlightLanternBlock.FACE, AttachFace.FLOOR).setValue(DawnLighting.LIT, true), 2);
            }
        }
    }

    /**
     * Spawners hang from the vault on chains, a little over head height: finds the ceiling above the slot, keeps the cage at
     * least two blocks clear of the floor and chains it up. Under a ceiling too low for that it stays on the floor.
     */
    private BlockPos hang(WorldGenLevel level, BlockPos slot) {
        BoundingBox b = this.boundingBox;
        int ceiling = -1;
        for (int y = slot.getY() + 1; y <= b.maxY(); y++) {
            if (!level.getBlockState(slot.atY(y)).isAir()) {
                ceiling = y;
                break;
            }
        }
        if (ceiling < 0 || ceiling - slot.getY() < 4) {
            return slot;
        }
        int cage = Math.max(slot.getY() + 2, ceiling - 3);
        for (int y = cage + 1; y < ceiling; y++) {
            level.setBlock(slot.atY(y), Blocks.CHAIN.defaultBlockState(), 2);
        }
        return slot.atY(cage);
    }

    static CompoundTag spawnerTag(List<DungeonProfile.Mob> mobs, DungeonProfile.Spawner s) {
        CompoundTag tag = new CompoundTag();
        CompoundTag first = new CompoundTag();
        CompoundTag entity = new CompoundTag();
        entity.putString("id", mobs.get(0).entity().toString());
        first.put("entity", entity);
        tag.put("SpawnData", first);
        ListTag potentials = new ListTag();
        for (DungeonProfile.Mob m : mobs) {
            CompoundTag e = new CompoundTag();
            e.putString("id", m.entity().toString());
            CompoundTag data = new CompoundTag();
            data.put("entity", e);
            CompoundTag w = new CompoundTag();
            w.put("data", data);
            w.putInt("weight", Math.max(1, m.weight()));
            potentials.add(w);
        }
        tag.put("SpawnPotentials", potentials);
        tag.putShort("Delay", (short) 20);
        tag.putShort("MinSpawnDelay", (short) s.minDelay());
        tag.putShort("MaxSpawnDelay", (short) s.maxDelay());
        tag.putShort("SpawnCount", (short) s.spawnCount());
        tag.putShort("MaxNearbyEntities", (short) s.maxNearby());
        tag.putShort("RequiredPlayerRange", (short) s.playerRange());
        tag.putShort("SpawnRange", (short) s.spawnRange());
        return tag;
    }

    /** A puddle only where it cannot run: the floor on all four sides of it is solid (no step, hole or doorway beside it). */
    private static boolean enclosed(WorldGenLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = p.relative(d);
            if (!level.getBlockState(q).isSolidRender(level, q)) {
                return false;
            }
        }
        return true;
    }

    private boolean nearDoor(BlockPos p) {
        for (long d : doors) {
            BlockPos door = BlockPos.of(d);
            if (Math.abs(door.getX() - p.getX()) <= 3 && Math.abs(door.getZ() - p.getZ()) <= 3) {
                return true;
            }
        }
        return false;
    }

    private void weather(WorldGenLevel level, DungeonProfile.Decay d, BoundingBox chunkBox) {
        BoundingBox b = this.boundingBox;
        boolean room = !role.equals("corridor");   // role holds the template kind
        int floorY = templatePosition.getY() + 1;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = Math.max(b.minX(), chunkBox.minX()); x <= Math.min(b.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(b.minZ(), chunkBox.minZ()); z <= Math.min(b.maxZ(), chunkBox.maxZ()); z++) {
                for (int y = b.minY(); y <= b.maxY(); y++) {
                    m.set(x, y, z);
                    BlockState s = level.getBlockState(m);
                    float r = Masonry.roll(seed, m, 7);
                    if (s.is(Blocks.STONE_BRICKS) && r < d.moss() + d.crack()) {
                        level.setBlock(m, (r < d.moss() ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS).defaultBlockState(), 2);
                    } else if (s.is(Blocks.COBBLESTONE) && r < d.moss()) {
                        level.setBlock(m, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                    }
                    // roots hanging from the vault
                    if (d.roots() > 0 && y > floorY + 2 && s.isSolidRender(level, m) && level.getBlockState(m.below()).isAir()
                            && Masonry.roll(seed, m, 8) < d.roots()) {
                        int n = 1 + (int) (Masonry.roll(seed, m, 9) * 3);
                        for (int i = 1; i <= n; i++) {
                            BlockPos q = m.below(i);
                            if (!level.getBlockState(q).isAir() || q.getY() <= floorY) {
                                break;
                            }
                            level.setBlock(q, i == n ? Blocks.HANGING_ROOTS.defaultBlockState() : Blocks.MANGROVE_ROOTS.defaultBlockState(), 2);
                        }
                    }
                }
                // the floor
                m.set(x, floorY, z);
                BlockState f = level.getBlockState(m);
                if (!f.isSolidRender(level, m) || !level.getBlockState(m.above()).isAir() || nearDoor(m)) {
                    continue;
                }
                float r = Masonry.roll(seed, m, 11);
                float acc = d.mire();
                if (r < acc) {
                    level.setBlock(m, ModBlocks.MIRE_SOIL.get().defaultBlockState(), 2);
                    continue;
                }
                acc += d.puddle();
                if (r < acc && level.getBlockState(m.below()).isSolidRender(level, m.below()) && enclosed(level, m)) {
                    level.setBlock(m, Blocks.WATER.defaultBlockState(), 2);
                    level.setBlock(m.below(), Blocks.MUD.defaultBlockState(), 2);
                    continue;
                }
                acc += d.quicksilt();
                if (r < acc && room && level.getBlockState(m.below()).isSolidRender(level, m.below())) {
                    level.setBlock(m, ModBlocks.QUICKSILT.get().defaultBlockState(), 2);
                    level.setBlock(m.below(), ModBlocks.QUICKSILT.get().defaultBlockState(), 2);
                    continue;
                }
                acc += d.rubble();
                if (r < acc && room) {
                    float k = Masonry.roll(seed, m, 12);
                    BlockState rubble = k < 0.4F ? Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                            : k < 0.7F ? Blocks.GRAVEL.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                    level.setBlock(m.above(), rubble, 2);
                    continue;
                }
                if (r > 1 - d.web()) {
                    level.setBlock(m.above(), Blocks.COBWEB.defaultBlockState(), 2);
                }
            }
        }
    }
}
