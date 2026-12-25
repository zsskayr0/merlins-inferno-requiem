package dev.zsskayr.merlins_inferno.block;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;

/** Stone that a Solstice's fire has melted. It is that stone still, to dig as well, and turns back into it as the {@link SolarScorchBlock} over it cools. */
public class MoltenStoneBlock extends Block {
    public enum Stone implements StringRepresentable {
        STONE(Blocks.STONE), GRANITE(Blocks.GRANITE), DIORITE(Blocks.DIORITE), ANDESITE(Blocks.ANDESITE), TUFF(Blocks.TUFF), DEEPSLATE(Blocks.DEEPSLATE), CALCITE(Blocks.CALCITE),
        NETHERRACK(Blocks.NETHERRACK), BASALT(Blocks.BASALT), BLACKSTONE(Blocks.BLACKSTONE), END_STONE(Blocks.END_STONE);
        final Block block;
        Stone(Block block) { this.block = block; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        /** Null for what does not melt; what somebody has worked or turned about never does. */
        static Stone of(BlockState state) {
            for (Stone one : values()) if (state == one.block.defaultBlockState()) return one;
            return null;
        }
    }
    public static final EnumProperty<Stone> STONE = EnumProperty.create("stone", Stone.class);
    /** Ticks after which it looks for itself whether anything still keeps it hot. */
    private static final int LOOKS = 1200, AGAIN = 200;

    public MoltenStoneBlock(Properties properties) { super(properties); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(STONE); }

    public static boolean melts(BlockState state) { return Stone.of(state) != null; }
    public BlockState of(BlockState stone) { return defaultBlockState().setValue(STONE, Stone.of(stone)); }
    public static BlockState back(BlockState molten) { return molten.getValue(STONE).block.defaultBlockState(); }

    /** It is stone again, unless another flame still lies on it. */
    static void cool(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MoltenStoneBlock && !BreathMarkBlock.kept(level, pos, SolarScorchBlock.class)) level.setBlock(pos, back(state), UPDATE_ALL);
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide && !before.is(this)) level.scheduleTick(pos, this, LOOKS);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        cool(level, pos);
        if (level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, AGAIN);
    }
    @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && entity instanceof LivingEntity) entity.hurt(level.damageSources().hotFloor(), 1);
        super.stepOn(level, pos, state, entity);
    }
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return back(state).getDrops(params); }
}
