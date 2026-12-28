package dev.zsskayr.merlins_inferno.block.flora;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The plant a Verdant Vine is picked from: it hangs from a branch, and its end winds into a coil that grows back once taken. */
public class HangingVerdantVineBlock extends Block {
    public static final MapCodec<HangingVerdantVineBlock> CODEC = simpleCodec(HangingVerdantVineBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** Of its random ticks, one in so many winds a new coil: a day of the game, on average. */
    public static final int REGROWTH = 18;
    private static final VoxelShape BODY = box(4, 0, 4, 12, 16, 12), READY = box(2, 0, 2, 14, 16, 14), PICKED = box(3, 6, 3, 13, 16, 13);

    public enum Part implements StringRepresentable {
        BODY("body"), READY("ready"), PICKED("picked");
        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        /** What a piece is once the vine goes on below it, or no longer does. */
        Part after(boolean goesOn) {
            return goesOn ? BODY : this == BODY ? PICKED : this;
        }
    }

    public HangingVerdantVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.READY));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case BODY -> BODY;
            case READY -> READY;
            case PICKED -> PICKED;
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockState holds = level.getBlockState(above);
        return holds.is(this) || holds.is(BlockTags.LEAVES) || holds.isFaceSturdy(level, above, Direction.DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return context.getLevel().getBlockState(context.getClickedPos().below()).is(this) ? defaultBlockState().setValue(PART, Part.BODY) : defaultBlockState();
    }

    /** What hangs below makes it a body; losing that leaves a bare end. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState next, LevelAccessor level, BlockPos pos, BlockPos nextPos) {
        if (side == Direction.UP && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return side == Direction.DOWN ? state.setValue(PART, state.getValue(PART).after(next.is(this))) : state;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PART) == Part.PICKED;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(REGROWTH) == 0) level.setBlock(pos, state.setValue(PART, Part.READY), UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PART) != Part.READY) return InteractionResult.PASS;
        if (!level.isClientSide) {
            popResource(level, pos, new ItemStack(ModItems.VERDANT_VINE.get()));
            level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1, .7F + level.random.nextFloat() * .3F);
            level.setBlock(pos, state.setValue(PART, Part.PICKED), UPDATE_CLIENTS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
