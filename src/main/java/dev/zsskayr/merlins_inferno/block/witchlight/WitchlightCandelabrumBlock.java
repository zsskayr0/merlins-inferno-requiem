package dev.zsskayr.merlins_inferno.block.witchlight;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Floor candelabrum: one iron stem, a crossbar and three candles in a row across the facing. */
public class WitchlightCandelabrumBlock extends WitchlightLightBlock {
    public static final MapCodec<WitchlightCandelabrumBlock> CODEC = simpleCodec(WitchlightCandelabrumBlock::new);
    private static final VoxelShape SHAPE_NS = Block.box(2, 0, 6, 14, 16, 10);
    private static final VoxelShape SHAPE_EW = Block.box(6, 0, 2, 10, 16, 14);
    private static final Vec3[] NORTH_FLAMES = {new Vec3(4.0 / 16, 15.5 / 16, 0.5), new Vec3(0.5, 17.5 / 16, 0.5),
            new Vec3(12.0 / 16, 15.5 / 16, 0.5)};
    private static final Map<Direction, Vec3[]> FLAMES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Vec3[] points = new Vec3[NORTH_FLAMES.length];
            for (int i = 0; i < points.length; i++) {
                points[i] = rotate(NORTH_FLAMES[i], facing);
            }
            FLAMES.put(facing, points);
        }
    }

    public WitchlightCandelabrumBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NS : SHAPE_EW;
    }

    @Override
    protected Vec3[] flames(BlockState state) {
        return FLAMES.get(state.getValue(FACING));
    }
}
