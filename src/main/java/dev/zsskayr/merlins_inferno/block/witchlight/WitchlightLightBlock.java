package dev.zsskayr.merlins_inferno.block.witchlight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A placed light that can be put out and lit again, the candle way: an empty hand snuffs it, flint and steel or a fire charge
 * lights it. Static model per state (the flame is in the texture), particles only in {@link #animateTick}; no block entity.
 */
public abstract class WitchlightLightBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    protected WitchlightLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true));
    }

    /** Light level helper for the block properties. */
    public static int lightWhenLit(BlockState state, int level) {
        return state.getValue(LIT) ? level : 0;
    }

    /** Flame points in block space (0..1), for the facing in {@code state}. */
    protected abstract Vec3[] flames(BlockState state);

    /** Chance per flame per animate tick to emit a particle (1 = every tick, as candles do). */
    protected float particleChance() {
        return 1.0F;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean flint = stack.is(Items.FLINT_AND_STEEL);
        if (state.getValue(LIT) || !(flint || stack.is(Items.FIRE_CHARGE))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            if (flint) {
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, level.random.nextFloat() * 0.4F + 0.8F);
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            } else {
                level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, level.random.nextFloat() * 0.4F + 0.8F);
                stack.consume(1, player);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(LIT) || !player.getAbilities().mayBuild || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            for (Vec3 flame : flames(state)) {
                level.addParticle(ParticleTypes.SMOKE, pos.getX() + flame.x, pos.getY() + flame.y, pos.getZ() + flame.z, 0.0, 0.1F, 0.0);
            }
        } else {
            level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(null, pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        for (Vec3 flame : flames(state)) {
            if (random.nextFloat() < particleChance()) {
                level.addParticle(flameParticle(), pos.getX() + flame.x, pos.getY() + flame.y, pos.getZ() + flame.z, 0.0, 0.0, 0.0);
            }
        }
        if (random.nextInt(10) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS,
                    0.5F + random.nextFloat(), random.nextFloat() * 0.7F + 0.6F, false);
        }
    }

    protected net.minecraft.core.particles.ParticleOptions flameParticle() {
        return dev.zsskayr.merlins_inferno.registry.ModParticles.SMALL_WITCHLIGHT_FLAME_TYPE;
    }

    /** Rotates a point given for a block facing NORTH (bracket on the south side) around the block centre. */
    protected static Vec3 rotate(Vec3 north, Direction facing) {
        double x = north.x - 0.5;
        double z = north.z - 0.5;
        return switch (facing) {
            case SOUTH -> new Vec3(0.5 - x, north.y, 0.5 - z);
            case EAST -> new Vec3(0.5 - z, north.y, 0.5 + x);
            case WEST -> new Vec3(0.5 + z, north.y, 0.5 - x);
            default -> north;
        };
    }
}
