package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.portal.EvergardenDimension;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.BedLook;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Gravel under the rivers and lakes of the Evergarden, drawn as a bed of pebbles: each block shows its own piece of a drawing of 8 by 8
 * blocks, so that stones lie across the edges and no block repeats the one beside it. Everywhere else, dry and in the hand, it is plain gravel.
 */
public final class RiverBedModel extends BakedModelWrapper<BakedModel> {
    /** The look, and where in the drawing the block lies: three bits each for x, y and z. */
    private static final ModelProperty<Integer> BED = new ModelProperty<>();
    /** How far the land a river crosses is looked for, in fourths of a chunk's side: 32 blocks. */
    private static final int REACH = 8;
    private record Key(BakedQuad quad, int look, int column, int row) {}

    /** The looks found so far, by quarter column. Emptied with the world, and before it could grow large. */
    private static final Map<Long, BedLook> LANDS = new ConcurrentHashMap<>();
    private static volatile ClientLevel known;

    private final TextureAtlasSprite[] sheets;
    private final Map<Key, BakedQuad> cache = new ConcurrentHashMap<>();

    public RiverBedModel(BakedModel original, TextureAtlasSprite[] sheets) {
        super(original);
        this.sheets = sheets;
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null || world.dimension() != EvergardenDimension.LEVEL || !sunk(level, pos)) return base;
        BedLook look = look(world, pos);
        return look == null ? base : base.derive().with(BED, look.ordinal() << 9 | (pos.getX() & 7) << 6 | (pos.getY() & 7) << 3 | pos.getZ() & 7).build();
    }

    /** Whether there is water on the block, or beside it where another block covers it. */
    private static boolean sunk(BlockAndTintGetter level, BlockPos pos) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        if (level.getFluidState(at.setWithOffset(pos, Direction.UP)).is(FluidTags.WATER)) return true;
        if (!level.getBlockState(at).isSolidRender(level, at)) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(at.setWithOffset(pos, side)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** The look of the land the water lies in. A river is a biome of its own, so there it is that of the nearest land beside it. */
    @Nullable
    private static BedLook look(ClientLevel world, BlockPos pos) {
        int x = QuartPos.fromBlock(pos.getX()), y = QuartPos.fromBlock(pos.getY()), z = QuartPos.fromBlock(pos.getZ());
        String here = biome(world, x, y, z);
        if (!here.equals(EvergardenBiome.RIVER.path)) return BedLook.of(here);
        if (known != world || LANDS.size() > 1 << 16) {
            LANDS.clear();
            known = world;
        }
        long column = (long) x << 32 | z & 0xFFFFFFFFL;
        BedLook look = LANDS.get(column);
        if (look != null) return look;
        int best = Integer.MAX_VALUE;
        for (int ring = 1; ring <= REACH && ring * ring < best; ring++) {
            for (int q = -ring; q <= ring; q++) {
                for (int p = -ring; p <= ring; p += Math.abs(q) == ring ? 1 : 2 * ring) {
                    if (p * p + q * q >= best) continue;
                    BedLook land = BedLook.of(biome(world, x + p, y, z + q));
                    if (land == null) continue;
                    best = p * p + q * q;
                    look = land;
                }
            }
        }
        if (look == null) return BedLook.MOSSY; // no land in sight, or not loaded yet
        LANDS.put(column, look);
        return look;
    }

    /** Path of a biome of the mod, empty for any other. */
    private static String biome(ClientLevel world, int x, int y, int z) {
        return world.getNoiseBiome(x, y, z).unwrapKey().map(key -> key.location())
                .filter(id -> id.getNamespace().equals(Merlins_inferno.MODID)).map(id -> id.getPath()).orElse("");
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource random,
            @NotNull ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> original = super.getQuads(state, side, random, data, renderType);
        Integer bed = data.get(BED);
        if (bed == null || original.isEmpty()) return original;
        int x = bed >> 6 & 7, y = bed >> 3 & 7, z = bed & 7;
        List<BakedQuad> out = new ArrayList<>(original.size());
        for (BakedQuad quad : original) {
            Direction face = quad.getDirection();
            out.add(cache.computeIfAbsent(new Key(quad, bed >> 9, column(face, x, z), row(face, y, z)), this::piece));
        }
        return out;
    }

    /** Which column of the drawing a face shows, seen from outside the block, so that it runs on over its neighbours. */
    static int column(Direction face, int x, int z) {
        return switch (face) {
            case NORTH -> 7 - x;
            case EAST -> 7 - z;
            case WEST -> z;
            default -> x;
        };
    }

    static int row(Direction face, int y, int z) {
        return face.getAxis() == Direction.Axis.Y ? z : 7 - y;
    }

    private BakedQuad piece(Key key) {
        BakedQuad quad = key.quad();
        TextureAtlasSprite sheet = sheets[key.look()];
        int[] vertices = quad.getVertices().clone();
        int size = vertices.length / 4;
        for (int o = 0; o < vertices.length; o += size) {
            float x = Float.intBitsToFloat(vertices[o]), y = Float.intBitsToFloat(vertices[o + 1]), z = Float.intBitsToFloat(vertices[o + 2]);
            float across = switch (quad.getDirection()) {
                case NORTH -> 1 - x;
                case EAST -> 1 - z;
                case WEST -> z;
                default -> x;
            };
            float down = quad.getDirection().getAxis() == Direction.Axis.Y ? z : 1 - y;
            vertices[o + 4] = Float.floatToRawIntBits(sheet.getU((key.column() + across) / BedLook.SIDE));
            vertices[o + 5] = Float.floatToRawIntBits(sheet.getV((key.row() + down) / BedLook.SIDE));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sheet, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
