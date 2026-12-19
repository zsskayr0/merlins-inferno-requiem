package dev.zsskayr.merlins_inferno.block;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.covenant.CovenantOaths;
import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import dev.zsskayr.merlins_inferno.covenant.CovenantStoneIndex;
import dev.zsskayr.merlins_inferno.covenant.Covenants;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import dev.zsskayr.merlins_inferno.registry.ModSounds;

/**
 * One of the three Covenant Stones: a monolith three blocks tall. The middle block draws the whole stone and holds its state; the
 * lower and upper blocks only give it a body. {@link #CIRCLE} is the Circle of the shrine it stands in (2 in the Overworld, 3 in its
 * route's own dimension), {@link #AWAKE} whether the world has reached it.
 * <p>
 * Dormant until then; awake, touching it swears the player to its route, or deepens their oath to the shrine's tier (see
 * {@link Covenants}, {@link CovenantRules}). A player sworn to another route must first break the oath with a Scroll of Forsaken
 * Oath, read before the stones.
 * <p>
 * Stones from before the monoliths load as a lone middle block: they keep working, and grow their upper block where there is room.
 */
public class CovenantStoneBlock extends Block {
    public enum Part implements StringRepresentable {
        LOWER("lower"), MIDDLE("middle"), UPPER("upper");

        private final String name;

        Part(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }

        /** How far this part sits above the middle block. */
        public int offset() { return ordinal() - 1; }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final IntegerProperty CIRCLE = IntegerProperty.create("circle", ProgressionHelper.SECOND_CIRCLE, ProgressionHelper.THIRD_CIRCLE);
    public static final BooleanProperty AWAKE = BooleanProperty.create("awake");
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /** Light given off by the middle block: dormant, awake at a Second Circle shrine, awake at a Third Circle one. */
    public static final int LIGHT_DORMANT = 3, LIGHT_C2 = 8, LIGHT_C3 = 12;

    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES.put(facing, new VoxelShape[] {
                    Shapes.or(box(facing, 0, 0, 0, 16, 3, 16), box(facing, 1.5, 3, 2.5, 14.5, 6, 13.5), box(facing, 3, 6, 5, 13, 16, 11)),
                    Shapes.or(box(facing, 3.5, 0, 5.5, 12.5, 15, 10.5), box(facing, 1, 13, 6, 15, 16, 10)),
                    box(facing, 0, 0, 6, 16, 16, 10)});
        }
    }

    /** A box given for a stone facing north, turned to {@code facing}. */
    private static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    public static int light(BlockState state) {
        if (state.getValue(PART) != Part.MIDDLE) return 0;
        if (!state.getValue(AWAKE)) return LIGHT_DORMANT;
        return state.getValue(CIRCLE) >= ProgressionHelper.THIRD_CIRCLE ? LIGHT_C3 : LIGHT_C2;
    }

    private final Route route;

    public CovenantStoneBlock(Route route, Properties properties) {
        super(properties);
        this.route = route;
        registerDefaultState(stateDefinition.any().setValue(PART, Part.MIDDLE).setValue(CIRCLE, ProgressionHelper.SECOND_CIRCLE)
                .setValue(AWAKE, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, CIRCLE, AWAKE, FACING);
    }

    public Route route() {
        return route;
    }

    /** The Circle of the shrine this stone belongs to. */
    public int stoneCircle(BlockState state) {
        return state.getValue(CIRCLE);
    }

    /** Where the middle block (the one holding the stone's state) of the part at {@code pos} is. */
    public static BlockPos middle(BlockState state, BlockPos pos) {
        return pos.below(state.getValue(PART).offset());
    }

    // ---------------- the oath ----------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        BlockPos at = middle(state, pos);
        BlockState stone = refresh((ServerLevel) level, at, level.getBlockState(at));
        if (stone.is(this)) CovenantOaths.show(server, this, stone, at);
        return InteractionResult.CONSUME;
    }

    /** The oath was sworn (or deepened) here: the stone answers with its bell and a column of its light. Server side. */
    public void onSworn(ServerLevel level, BlockPos middle, ServerPlayer player, boolean deepened) {
        level.playSound(null, middle, (deepened ? ModSounds.COVENANT_DEEPEN : ModSounds.COVENANT_SWEAR).get(), SoundSource.BLOCKS, 1.2F, 1.0F);
        double x = middle.getX() + 0.5, y = middle.getY() + 1.5, z = middle.getZ() + 0.5;
        level.sendParticles(particle(), x, y, z, deepened ? 70 : 40, 0.4, 0.8, 0.4, 0.05);
        for (int i = 0; i < (deepened ? 48 : 32); i++) {
            level.sendParticles(particle(), x, y + 0.6 + i * 0.5, z, 2, 0.06, 0.2, 0.06, 0.0);
        }
    }

    /** What touching this stone would do for this player, all from server-side state. */
    public CovenantRules.Result evaluate(BlockState state, Level level, ServerPlayer player) {
        Route sworn = Covenants.get(player);
        int circle = stoneCircle(state);
        boolean rightPlace = circle < ProgressionHelper.THIRD_CIRCLE || level.dimension().equals(Covenants.thirdCircleHome(route));
        return CovenantRules.evaluate(sworn != null, sworn == route, Covenants.tier(player), circle, ProgressionHelper.circle(player), rightPlace);
    }

    // ---------------- waking ----------------

    /**
     * Brings the middle block at {@code pos} in line with the world: awake once the world has reached its Circle, asleep if the
     * Circle was lowered; grows its upper block where there is room; keeps it in the index. Returns the state it ends with.
     */
    public BlockState refresh(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(this) || state.getValue(PART) != Part.MIDDLE) return state;
        CovenantStoneIndex.get(level).add(pos);
        boolean awake = ProgressionHelper.circle(level) >= state.getValue(CIRCLE);
        if (state.getValue(AWAKE) != awake) {
            state = state.setValue(AWAKE, awake);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (awake) level.playSound(null, pos, ModSounds.COVENANT_WAKE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        BlockPos above = pos.above();
        BlockState up = level.getBlockState(above);
        if (!up.is(this) && up.canBeReplaced() && level.isInWorldBounds(above)) {
            level.setBlock(above, state.setValue(PART, Part.UPPER), Block.UPDATE_ALL);
        }
        return state;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PART) == Part.MIDDLE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (level instanceof ServerLevel server && state.getValue(PART) == Part.MIDDLE && !oldState.is(this)) {
            CovenantStoneIndex.get(server).add(pos);
        }
    }

    // ---------------- body ----------------

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() + 2 >= level.getMaxBuildHeight()) return null;
        if (!level.getBlockState(pos.above()).canBeReplaced(context) || !level.getBlockState(pos.above(2)).canBeReplaced(context)) return null;
        return defaultBlockState().setValue(PART, Part.LOWER).setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(PART, Part.MIDDLE), Block.UPDATE_ALL);
        level.setBlock(pos.above(2), state.setValue(PART, Part.UPPER), Block.UPDATE_ALL);
        if (level instanceof ServerLevel server) refresh(server, pos.above(), level.getBlockState(pos.above()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Part part = state.getValue(PART);
        boolean toMiddle = (part == Part.LOWER && direction == Direction.UP) || (part == Part.UPPER && direction == Direction.DOWN);
        if (toMiddle && !(neighbor.is(this) && neighbor.getValue(PART) == Part.MIDDLE)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(PART) != Part.MIDDLE) {
            BlockPos at = middle(state, pos);
            if (level.getBlockState(at).is(this)) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && state.getValue(PART) == Part.MIDDLE && level instanceof ServerLevel server) {
            CovenantStoneIndex.get(server).remove(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(PART).ordinal()];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ---------------- looks ----------------

    /** The player of this client, set on the client only: a stone is "active" (drawn livelier) for the player sworn to its route. */
    public static Supplier<Player> localPlayer = () -> null;

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != Part.MIDDLE || !state.getValue(AWAKE)) return;
        Player viewer = localPlayer.get();
        boolean active = viewer != null && Covenants.get(viewer) == route;
        if (random.nextInt(3) == 0) {
            level.addParticle(particle(), pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.8, pos.getY() + 1.3 + random.nextDouble() * 1.2,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3, 0, 0.02, 0);
        }
        if (active) {
            // the ring turns with motes of its route, circling its rim
            Direction facing = state.getValue(FACING);
            double a = (level.getGameTime() % 80) / 80.0 * Math.PI * 2 + random.nextDouble() * 0.4;
            for (int k = 0; k < 2; k++) {
                double ang = a + k * Math.PI;
                double side = Math.cos(ang) * 0.5, up = Math.sin(ang) * 0.5;
                double dx = facing.getAxis() == Direction.Axis.Z ? side : 0, dz = facing.getAxis() == Direction.Axis.X ? side : 0;
                level.addParticle(particle(), pos.getX() + 0.5 + dx, pos.getY() + 1.4 + up, pos.getZ() + 0.5 + dz, 0, 0.005, 0);
            }
        }
    }

    private ParticleOptions particle() {
        return switch (route) {
            case INFERNAL -> ParticleTypes.SOUL_FIRE_FLAME;
            case MUNDANE -> ParticleTypes.HAPPY_VILLAGER;
            case ANGELICAL -> ParticleTypes.END_ROD;
        };
    }
}
