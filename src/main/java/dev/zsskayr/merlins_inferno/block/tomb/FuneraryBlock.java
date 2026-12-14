package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A static multiblock monument: the shared base of {@link TombBlock} and {@link SarcophagusBlock}.
 * <p>
 * Every look lives in the block state, so it never changes on chunk reloads, restarts or block updates, and structure
 * templates keep whatever they were saved with:
 * <ul>
 *     <li>{@code variant} - which geometry of this size (only when the size has more than one);</li>
 *     <li>{@code col} / {@code depth} / {@code row} - which cell this is, all 0 at the origin;</li>
 *     <li>{@code flipped} - set by mirroring, so the columns run the other way and the origin keeps its block entity.</li>
 * </ul>
 * Seen from the front, the columns go to the left ({@link Direction#getClockWise()} of {@link #FACING}, or to the right
 * when flipped), the depth goes away from the viewer and the rows go up. Only the origin may have a block entity: the
 * other cells are plain blocks that hand clicks to it, and every cell is a baked model, so hundreds of them cost nothing
 * per tick. Cells where a variant has nothing to draw are left out. A cell whose neighbour in the monument is gone
 * removes itself, like a door half.
 */
public abstract class FuneraryBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FLIPPED = BooleanProperty.create("flipped");
    /** On the cells that hold a burning candle: they give its light. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** On every cell of a sealed sarcophagus while its lid is off the rim: the lid is then drawn by the block entity. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** How deep a coffin sits in the soil around it: 0 above ground, 1 half sunk, 2 only the lid showing. */
    public static final IntegerProperty BURIED = IntegerProperty.create("buried", 0, 2);
    /** The soil a buried coffin fills its cells with. */
    public static final EnumProperty<CoffinSoil> SOIL = EnumProperty.create("soil", CoffinSoil.class);
    /** How close (in pixels) a click must land to a candle socket to reach it. */
    private static final double SOCKET_REACH = 6.0;

    protected final FuneraryLayout layout;
    private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

    protected FuneraryBlock(FuneraryLayout layout, Properties properties) {
        super(properties);
        this.layout = layout;
        BlockState def = this.stateDefinition.any().setValue(FACING, Direction.NORTH);
        if (layout.col != null) {
            def = def.setValue(FLIPPED, false);
        }
        if (layout.hasSockets) {
            def = def.setValue(LIT, false);
        }
        if (layout.hasLids) {
            def = def.setValue(OPEN, false);
        }
        if (layout.burial) {
            def = def.setValue(BURIED, 0).setValue(SOIL, CoffinSoil.DIRT);
        }
        registerDefaultState(withCell(def, 0, 0, 0));
        // many states share a shape (lit, the cells of the other facings...): build each one once
        Map<List<Object>, VoxelShape> built = new java.util.HashMap<>();
        for (BlockState state : this.stateDefinition.getPossibleStates()) {
            boolean open = isOpen(state) && layout.openShapes[variant(state)].length > 0;
            List<Object> key = List.of(variant(state), flipped(state) ? layout.cols - 1 - col(state) : col(state), depth(state), row(state),
                    open, state.getValue(FACING), buried(state));
            this.shapes.put(state, built.computeIfAbsent(key, k -> buildShape(state)));
        }
    }

    public FuneraryLayout layout() {
        return this.layout;
    }

    // --- the cells ---

    private static int get(BlockState state, @Nullable IntegerProperty property) {
        return property == null ? 0 : state.getValue(property);
    }

    public int variant(BlockState state) {
        return get(state, this.layout.variant);
    }

    public int col(BlockState state) {
        return get(state, this.layout.col);
    }

    public int depth(BlockState state) {
        return get(state, this.layout.depthProperty);
    }

    public int row(BlockState state) {
        return get(state, this.layout.row);
    }

    public boolean flipped(BlockState state) {
        return this.layout.col != null && state.getValue(FLIPPED);
    }

    public double[][] plaques(BlockState state) {
        return this.layout.plaques(variant(state));
    }

    public double[][] sockets(BlockState state) {
        return this.layout.sockets(variant(state));
    }

    /** The sealed lid of this cell's variant; null when it lies open. */
    @Nullable
    public FuneraryLid lid(BlockState state) {
        return this.layout.lid(variant(state));
    }

    public boolean isOpen(BlockState state) {
        return state.hasProperty(OPEN) && state.getValue(OPEN);
    }

    /** The burial level, 0 for monuments that never sink. */
    public int buried(BlockState state) {
        return state.hasProperty(BURIED) ? state.getValue(BURIED) : 0;
    }

    /** Pixels the monument is raised inside its cells (a buried coffin rises from the soil that fills them). */
    public int burialDy(BlockState state) {
        return this.layout.burialDy(buried(state));
    }

    // --- model space: pixels from the origin cell, head end to the north, columns to +x (as the generator builds them) ---

    private static int turns(BlockState state) {
        return switch (state.getValue(FACING)) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** The world position of a cell given by its model column (the generator's, unflipped). */
    public BlockPos cellAt(BlockPos origin, BlockState state, int piece, int depth, int row) {
        return cell(origin, state, pieceOf(state, piece), depth, row);
    }

    /** The material folder of this block's models: stone, mossy_stone, dark_stone or mossy_dark_stone. */
    public String material() {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath();
        return path.startsWith("mossy_dark_") ? "mossy_dark_stone" : path.startsWith("mossy_") ? "mossy_stone"
                : path.startsWith("dark_") ? "dark_stone" : "stone";
    }

    /** A point in model pixels to world coordinates, for the monument whose origin is at {@code origin}. */
    public Vec3 modelToWorld(BlockPos origin, BlockState state, double x, double y, double z) {
        double dx = x / 16.0 - (flipped(state) ? this.layout.cols - 1 : 0) - 0.5;
        double dz = z / 16.0 - 0.5;
        double wx, wz;
        switch (turns(state)) {
            case 1 -> { wx = -dz; wz = dx; }
            case 2 -> { wx = -dx; wz = -dz; }
            case 3 -> { wx = dz; wz = -dx; }
            default -> { wx = dx; wz = dz; }
        }
        return new Vec3(origin.getX() + 0.5 + wx, origin.getY() + (y + burialDy(state)) / 16.0, origin.getZ() + 0.5 + wz);
    }

    /** World coordinates to model pixels; the inverse of {@link #modelToWorld}. */
    public Vec3 worldToModel(BlockPos origin, BlockState state, Vec3 world) {
        double wx = world.x - origin.getX() - 0.5;
        double wz = world.z - origin.getZ() - 0.5;
        double dx, dz;
        switch (turns(state)) {
            case 1 -> { dx = wz; dz = -wx; }
            case 2 -> { dx = -wx; dz = -wz; }
            case 3 -> { dx = -wz; dz = wx; }
            default -> { dx = wx; dz = wz; }
        }
        return new Vec3((dx + 0.5 + (flipped(state) ? this.layout.cols - 1 : 0)) * 16.0, (world.y - origin.getY()) * 16.0 - burialDy(state),
                (dz + 0.5) * 16.0);
    }

    protected Direction lateral(BlockState state) {
        Direction facing = state.getValue(FACING);
        return flipped(state) ? facing.getCounterClockWise() : facing.getClockWise();
    }

    public boolean isOrigin(BlockState state) {
        return col(state) == 0 && depth(state) == 0 && row(state) == 0;
    }

    public BlockPos originOf(BlockPos pos, BlockState state) {
        return cell(pos, state, -col(state), -depth(state), -row(state));
    }

    protected BlockPos cell(BlockPos origin, BlockState state, int col, int depth, int row) {
        return origin.relative(lateral(state), col).relative(state.getValue(FACING).getOpposite(), depth).above(row);
    }

    protected BlockState withCell(BlockState state, int col, int depth, int row) {
        if (this.layout.col != null) {
            state = state.setValue(this.layout.col, col);
        }
        if (this.layout.depthProperty != null) {
            state = state.setValue(this.layout.depthProperty, depth);
        }
        if (this.layout.row != null) {
            state = state.setValue(this.layout.row, row);
        }
        return state;
    }

    /** Runs over the cells of the variant in {@code state}, origin first. */
    protected void forEachCell(BlockState state, CellVisitor visitor) {
        int variant = variant(state);
        for (int row = 0; row < this.layout.rows; row++) {
            for (int depth = 0; depth < this.layout.depth; depth++) {
                for (int col = 0; col < this.layout.cols; col++) {
                    if (this.layout.occupied(variant, col, depth, row)) {
                        visitor.visit(col, depth, row);
                    }
                }
            }
        }
    }

    @FunctionalInterface
    protected interface CellVisitor {
        void visit(int col, int depth, int row);
    }

    // --- placing ---

    /**
     * Whether the head end (front, plaque) is placed away from the player, the body running back to the clicked block.
     * Sarcophagi do; tombs face the player from the clicked block.
     */
    protected boolean headAway() {
        return false;
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        Direction look = context.getHorizontalDirection();
        boolean away = headAway();
        BlockState state = defaultBlockState().setValue(FACING, away ? look : look.getOpposite());
        if (this.layout.variant != null) {
            // A hand-placed monument rolls its look each time; it is kept in the state from then on.
            state = state.setValue(this.layout.variant, level.getRandom().nextInt(this.layout.variants()));
        }
        int depth = away ? this.layout.depth - 1 : 0;
        int col = (this.layout.cols - 1) / 2; // the clicked block is the middle column, so it lines up with the player
        BlockPos origin = clicked.relative(state.getValue(FACING), depth).relative(lateral(state), -col);
        BlockState placed = state;
        boolean[] blocked = {false};
        forEachCell(state, (c, d, row) -> {
            BlockPos pos = cell(origin, placed, c, d, row);
            if (pos.getY() >= level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos).canBeReplaced(context)) {
                blocked[0] = true;
            }
        });
        return blocked[0] ? null : withCell(state, col, depth, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || this.layout.isSingleBlock()) {
            return;
        }
        BlockPos origin = originOf(pos, state);
        BlockState base = withCell(state, 0, 0, 0);
        forEachCell(base, (col, depth, row) -> {
            BlockPos other = cell(origin, base, col, depth, row);
            if (!other.equals(pos)) {
                level.setBlock(other, withCell(base, col, depth, row), Block.UPDATE_ALL);
            }
        });
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        // World generation places a structure a chunk at a time: the cells across a chunk edge come later, so a cell must
        // not judge its monument broken then (the region is not a Level; a real level always is).
        if (this.layout.isSingleBlock() || !(level instanceof Level)) {
            return state;
        }
        Direction facing = state.getValue(FACING);
        Direction lateral = lateral(state);
        int col = col(state);
        int depth = depth(state);
        int row = row(state);
        if (direction == Direction.UP) {
            row++;
        } else if (direction == Direction.DOWN) {
            row--;
        } else if (direction == lateral) {
            col++;
        } else if (direction == lateral.getOpposite()) {
            col--;
        } else if (direction == facing.getOpposite()) {
            depth++;
        } else {
            depth--;
        }
        if (!this.layout.occupied(variant(state), col, depth, row)) {
            return state;
        }
        boolean intact = neighbor.is(this) && neighbor.getValue(FACING) == facing && flipped(neighbor) == flipped(state)
                && variant(neighbor) == variant(state) && col(neighbor) == col && depth(neighbor) == depth && row(neighbor) == row;
        return intact ? state : Blocks.AIR.defaultBlockState();
    }

    // --- block entity events, light ---

    /** Block events (the lid starting to move) go to the origin's block entity, as for a chest. */
    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        super.triggerEvent(state, level, pos, id, param);
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.hasProperty(LIT) && state.getValue(LIT) ? 7 : super.getLightEmission(state, level, pos);
    }

    /** Model-space cell (unflipped column) of a socket: where its candle's light and flame belong. */
    private static int[] socketCell(double[] socket) {
        return new int[] {(int) Math.floor(socket[0] / 16.0), (int) Math.floor(socket[2] / 16.0), (int) Math.floor((socket[1] + 3.0) / 16.0)};
    }

    private int pieceOf(BlockState state, int col) {
        return flipped(state) ? this.layout.cols - 1 - col : col;
    }

    /** Lights up exactly the cells that hold a burning candle. */
    protected void refreshLight(Level level, BlockPos origin, BlockState originState, CandleSockets candles) {
        if (!this.layout.hasSockets) {
            return;
        }
        double[][] sockets = sockets(originState);
        forEachCell(originState, (col, depth, row) -> {
            boolean lit = false;
            for (int i = 0; i < sockets.length; i++) {
                int[] c = socketCell(sockets[i]);
                lit |= candles.isLit(i) && c[0] == pieceOf(originState, col) && c[1] == depth && c[2] == row;
            }
            BlockPos at = cell(origin, originState, col, depth, row);
            BlockState here = level.getBlockState(at);
            if (here.is(this) && here.getValue(LIT) != lit) {
                level.setBlock(at, here.setValue(LIT, lit), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        });
    }

    /** The socket nearest to a click, within reach, or -1. {@code occupied}: 1 only filled ones, 0 only empty, -1 any. */
    protected int nearestSocket(BlockPos origin, BlockState state, Vec3 hit, CandleSockets candles, int occupied) {
        double[][] sockets = sockets(state);
        Vec3 m = worldToModel(origin, state, hit);
        int best = -1;
        double bestD = SOCKET_REACH * SOCKET_REACH;
        for (int i = 0; i < sockets.length; i++) {
            if (occupied == 1 && !candles.has(i) || occupied == 0 && candles.has(i)) {
                continue;
            }
            double[] s = sockets[i];
            double dx = m.x - s[0], dz = m.z - s[2];
            double dy = m.y < s[1] - 1 ? s[1] - 1 - m.y : m.y > s[1] + 7 ? m.y - s[1] - 7 : 0; // along the candle
            double d = dx * dx + dy * dy + dz * dz;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    @Nullable
    protected CandleHolder candleHolder(Level level, BlockPos pos, BlockState state) {
        return sockets(state).length > 0 && level.getBlockEntity(originOf(pos, state)) instanceof CandleHolder holder ? holder : null;
    }

    /** A candle stands on the stub nearest the click; flint and steel or a fire charge lights the nearest one. */
    protected ItemInteractionResult useCandleItem(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        boolean candle = CandleSockets.isCandle(stack);
        boolean fire = stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE);
        CandleHolder holder;
        if (!candle && !fire || (holder = candleHolder(level, pos, state)) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockPos origin = originOf(pos, state);
        CandleSockets candles = holder.candles();
        int socket = candle ? nearestSocket(origin, state, hit.getLocation(), candles, 0) : -1;
        if (fire) {
            int s = nearestSocket(origin, state, hit.getLocation(), candles, 1);
            socket = s >= 0 && !candles.isLit(s) ? s : -1;
        }
        if (socket < 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!player.mayBuild() || !level.mayInteract(player, pos)) {
            return ItemInteractionResult.FAIL;
        }
        double[] at = sockets(state)[socket];
        Vec3 where = modelToWorld(origin, state, at[0], at[1] + 6, at[2]);
        if (candle) {
            candles.put(socket, stack.getItem());
            stack.consume(1, player);
            level.playSound(null, where.x, where.y, where.z, SoundEvents.CANDLE_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        } else {
            candles.setLit(socket, true);
            if (stack.is(Items.FLINT_AND_STEEL)) {
                level.playSound(null, where.x, where.y, where.z, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
                        level.getRandom().nextFloat() * 0.4F + 0.8F);
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            } else {
                level.playSound(null, where.x, where.y, where.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F,
                        (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.2F + 1.0F);
                stack.consume(1, player);
            }
        }
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        holder.candlesChanged();
        refreshLight(level, origin, level.getBlockState(origin), candles);
        return ItemInteractionResult.CONSUME;
    }

    /**
     * With an empty hand, a click near a burning candle snuffs it out; sneaking takes the candle back. Returns PASS when
     * no candle is near, so the block can do its own thing.
     */
    protected InteractionResult useCandleHand(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        CandleHolder holder;
        if (!player.getMainHandItem().isEmpty() || (holder = candleHolder(level, pos, state)) == null) {
            return InteractionResult.PASS;
        }
        BlockPos origin = originOf(pos, state);
        CandleSockets candles = holder.candles();
        int socket = nearestSocket(origin, state, hit.getLocation(), candles, 1);
        boolean take = player.isSecondaryUseActive();
        if (socket < 0 || !take && !candles.isLit(socket)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.FAIL;
        }
        double[] at = sockets(state)[socket];
        Vec3 where = modelToWorld(origin, state, at[0], at[1] + 6.5, at[2]);
        if (candles.isLit(socket)) {
            candles.setLit(socket, false);
            level.playSound(null, where.x, where.y, where.z, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                server.sendParticles(ParticleTypes.SMOKE, where.x, where.y, where.z, 2, 0.0, 0.03, 0.0, 0.0);
            }
        }
        if (take) {
            ItemStack back = new ItemStack(candles.take(socket));
            level.playSound(null, where.x, where.y, where.z, SoundEvents.CANDLE_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
        }
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        holder.candlesChanged();
        refreshLight(level, origin, level.getBlockState(origin), candles);
        return InteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return useCandleHand(state, level, pos, player, hitResult);
    }

    /** Burning candles flicker like vanilla ones; each cell shows the flames that stand in it. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.hasProperty(LIT) || !state.getValue(LIT)) {
            return;
        }
        BlockPos origin = originOf(pos, state);
        if (!(level.getBlockEntity(origin) instanceof CandleHolder holder)) {
            return;
        }
        CandleSockets candles = holder.candles();
        double[][] sockets = sockets(state);
        for (int i = 0; i < sockets.length; i++) {
            int[] c = socketCell(sockets[i]);
            if (!candles.isLit(i) || c[0] != pieceOf(state, col(state)) || c[1] != depth(state) || c[2] != row(state)) {
                continue;
            }
            // the vanilla candle's wick tip is 7 pixels above its foot (its own animateTick offset is 0.5 above the block)
            Vec3 at = modelToWorld(origin, state, sockets[i][0], sockets[i][1] + 7.5, sockets[i][2]);
            float f = random.nextFloat();
            if (f < 0.3F) {
                level.addParticle(ParticleTypes.SMOKE, at.x, at.y, at.z, 0.0, 0.0, 0.0);
                if (f < 0.17F) {
                    level.playLocalSound(at.x, at.y, at.z, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS, 1.0F + random.nextFloat(),
                            random.nextFloat() * 0.7F + 0.3F, false);
                }
            }
            level.addParticle(CandleSockets.flame(candles.get(i)), at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    /** The candles come off with the monument, wherever it was broken. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && isOrigin(state) && level.getBlockEntity(pos) instanceof CandleHolder holder) {
            CandleSockets candles = holder.candles();
            for (int i = 0; i < candles.size(); i++) {
                if (candles.has(i)) {
                    Block.popResource(level, pos, new ItemStack(candles.take(i)));
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // --- breaking ---

    /**
     * One item for the whole monument: the loot table only drops from the origin, so breaking another cell hands over
     * the origin's drops; the other cells go quietly.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !this.layout.isSingleBlock()) {
            BlockPos origin = originOf(pos, state);
            BlockState originState = level.getBlockState(origin);
            if (!isOrigin(state) && !player.isCreative() && originState.is(this)) {
                Block.dropResources(originState, level, origin, level.getBlockEntity(origin), player, player.getMainHandItem());
            }
            forEachCell(state, (col, depth, row) -> {
                BlockPos other = cell(origin, state, col, depth, row);
                if (!other.equals(pos) && level.getBlockState(other).is(this)) {
                    // UPDATE_KNOWN_SHAPE: no shape updates, or the cells left standing would remove themselves with drops.
                    level.setBlock(other, Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            });
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // --- carving ---

    @Nullable
    protected EpitaphHolder holder(Level level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(originOf(pos, state)) instanceof EpitaphHolder holder ? holder : null;
    }

    /** A Book and Quill carves its first page onto a blank plaque, once and for all. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult) {
        EpitaphHolder holder;
        if (!stack.is(Items.WRITABLE_BOOK) || plaques(state).length == 0 || (holder = holder(level, pos, state)) == null) {
            return useCandleItem(stack, state, level, pos, player, hand, hitResult);
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!player.mayBuild() || !level.mayInteract(player, pos)) {
            return ItemInteractionResult.FAIL;
        }
        if (holder.inscription().isSealed()) {
            player.displayClientMessage(Component.translatable("block.merlins_inferno.tomb.sealed"), true);
            return ItemInteractionResult.CONSUME;
        }
        WritableBookContent book = stack.getOrDefault(DataComponents.WRITABLE_BOOK_CONTENT, WritableBookContent.EMPTY);
        String page = book.getPages(player.isTextFilteringEnabled()).findFirst().orElse("");
        double[] plaque = plaques(state)[0];
        List<String> lines = TombEpitaph.layout(page, (int) plaque[10], (int) plaque[11]);
        if (!holder.carve(false, lines)) {
            player.displayClientMessage(Component.translatable("block.merlins_inferno.tomb.blank_page"), true);
            return ItemInteractionResult.CONSUME;
        }
        level.playSound(null, pos, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 1.0F, 0.8F);
        return ItemInteractionResult.CONSUME;
    }

    // --- shape ---

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.get(state);
    }

    private VoxelShape buildShape(BlockState state) {
        int piece = flipped(state) ? this.layout.cols - 1 - col(state) : col(state);
        // with the lid slid away, the coffin is open to clicks and the lid no longer holds anything up
        double[][][][][] table = isOpen(state) && this.layout.openShapes[variant(state)].length > 0
                ? this.layout.openShapes[variant(state)] : this.layout.shapes[variant(state)];
        double[][] boxes = table[piece][depth(state)][row(state)];
        double dy = burialDy(state);
        double[][] fill = this.layout.fill(buried(state), depth(state));
        if (dy != 0 || fill.length > 0) {
            double[][] all = new double[boxes.length + fill.length][];
            for (int i = 0; i < boxes.length; i++) {
                double[] b = boxes[i];
                all[i] = new double[] {b[0], b[1] + dy, b[2], b[3], b[4] + dy, b[5]};
            }
            System.arraycopy(fill, 0, all, boxes.length, fill.length);
            boxes = all;
        }
        // The boxes are made for FACING = north; each step to east, south, west turns them a quarter clockwise.
        int turns = switch (state.getValue(FACING)) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
        VoxelShape shape = Shapes.empty();
        for (double[] b : boxes) {
            double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
            for (int i = 0; i < turns; i++) {
                double nx1 = 16 - z2, nx2 = 16 - z1;
                z1 = x1;
                z2 = x2;
                x1 = nx1;
                x2 = nx2;
            }
            shape = Shapes.or(shape, Block.box(x1, b[1], z1, x2, b[4], z2));
        }
        return shape.optimize();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    // --- structures ---

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** Mirroring reverses which way the columns run, so the monument turns around and {@code flipped} keeps the origin. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        state = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        return this.layout.col != null ? state.setValue(FLIPPED, !state.getValue(FLIPPED)) : state;
    }
}
