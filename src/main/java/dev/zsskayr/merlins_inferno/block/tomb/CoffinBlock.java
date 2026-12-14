package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * A wooden coffin for the graveyards: a sarcophagus in everything but its look (inventory, loot, sleeper, Lootr, the
 * epitaph plate on its lid), with a lid that swings up on hinges. Three looks, a layout each: {@link Standard} (six-sided),
 * {@link Grated} (six-sided, a grille over the face) and {@link Plain} (a straight box). Each has a sealed and a violated
 * geometry ({@code variant} 0 and 1); a hand-placed coffin is always sealed, the violated one is left to the graveyards.
 * <p>
 * Put into a grave, it sinks into the ground: the soil blocks touching its sides ({@code #merlins_inferno:burial_soil})
 * set {@link FuneraryBlock#BURIED} (0 to 2 of its 6 sides: above ground; 3 or 4: half sunk; 5 or 6: only the lid shows;
 * another coffin against it counts as soil, so a family grave of coffins side by side sinks as one)
 * and {@link FuneraryBlock#SOIL}, the most common of them, whose texture fills the cells around the coffin. It is worked
 * out when placed and again on every update of a neighbour, never by ticking; both cells reach the same answer from the
 * same blocks.
 */
public abstract class CoffinBlock extends SarcophagusBlock {
    protected CoffinBlock(FuneraryLayout layout, Properties properties) {
        super(layout, properties);
    }

    /** The wood: the block name without its look and "_coffin" (spruce, dark_oak, briarwood, rotten). */
    @Override
    public String material() {
        String path = BuiltInRegistries.BLOCK.getKey(this).getPath();
        for (String suffix : new String[] {"_grated_coffin", "_plain_coffin", "_coffin"}) {
            if (path.endsWith(suffix)) {
                return path.substring(0, path.length() - suffix.length());
            }
        }
        return path;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        if (this.layout.variant != null) {
            state = state.setValue(this.layout.variant, 0); // sealed: both geometries take the same cells
        }
        return withBurial(state, context.getLevel(), originOf(context.getClickedPos(), state));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
            BlockPos neighborPos) {
        BlockState updated = super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        if (!updated.is(this) || direction.getAxis().isVertical() || !(level instanceof Level)) {
            return updated; // a structure's coffins keep the burial they were placed with (their neighbours may not be there yet)
        }
        return withBurial(updated, level, originOf(pos, updated));
    }

    /** The burial level and soil from the blocks against the coffin's sides (not the ends of its cells that meet). */
    private BlockState withBurial(BlockState state, BlockGetter level, BlockPos origin) {
        Direction facing = state.getValue(FACING);
        Direction side = lateral(state);
        Map<CoffinSoil, Integer> soils = new EnumMap<>(CoffinSoil.class);
        int count = 0;
        for (int depth = 0; depth < this.layout.depth; depth++) {
            BlockPos cell = cell(origin, state, 0, depth, 0);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                boolean towardHead = dir == facing;
                boolean towardFoot = dir == facing.getOpposite();
                if (towardHead && depth > 0 || towardFoot && depth < this.layout.depth - 1 || !towardHead && !towardFoot
                        && dir != side && dir != side.getOpposite()) {
                    continue;
                }
                BlockState against = level.getBlockState(cell.relative(dir));
                if (against.getBlock() instanceof CoffinBlock) {
                    count++; // coffins laid side by side in a family grave bury each other
                    continue;
                }
                CoffinSoil soil = CoffinSoil.of(against);
                if (soil != null) {
                    count++;
                    soils.merge(soil, 1, Integer::sum);
                }
            }
        }
        int buried = count >= 5 ? 2 : count >= 3 ? 1 : 0;
        state = state.setValue(BURIED, buried);
        if (buried > 0) {
            CoffinSoil best = CoffinSoil.DIRT;
            int most = 0;
            for (Map.Entry<CoffinSoil, Integer> e : soils.entrySet()) {
                if (e.getValue() > most) {
                    most = e.getValue();
                    best = e.getKey();
                }
            }
            state = state.setValue(SOIL, best);
        }
        return state;
    }

    // The state definition is built before the layout field is set, so each look names its own layout here.

    /** Six-sided: straight diagonal walls, a raised panel and an iron epitaph plate on the lid. */
    public static class Standard extends CoffinBlock {
        public Standard(Properties properties) {
            super(FuneraryLayout.COFFIN_STANDARD, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.COFFIN_STANDARD.define(builder);
        }
    }

    /** Six-sided with a little iron grille over the face. */
    public static class Grated extends CoffinBlock {
        public Grated(Properties properties) {
            super(FuneraryLayout.COFFIN_GRATED, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.COFFIN_GRATED.define(builder);
        }
    }

    /** A plain straight box. */
    public static class Plain extends CoffinBlock {
        public Plain(Properties properties) {
            super(FuneraryLayout.COFFIN_PLAIN, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.COFFIN_PLAIN.define(builder);
        }
    }
}
