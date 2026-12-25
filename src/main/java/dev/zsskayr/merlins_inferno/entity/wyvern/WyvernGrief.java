package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Config;
import dev.zsskayr.merlins_inferno.block.BreathMarkBlock;
import dev.zsskayr.merlins_inferno.block.MoltenStoneBlock;
import dev.zsskayr.merlins_inferno.block.SolarScorchBlock;
import dev.zsskayr.merlins_inferno.block.ThinIceBlock;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** What a breath does to the land. Each kind can be let or kept from it in the mod's config, over and above the world's own rules. */
public final class WyvernGrief {
    /** Blocks one wave of wind tears off in a tick at most, and those of them that are heard. */
    private static final int TORN = 40, HEARD = 6;

    private WyvernGrief() {}

    public static boolean allowed(WyvernSpecies kind) {
        return switch (kind) {
            case SOLSTICE -> Config.solsticeGriefing;
            case TEMPEST -> Config.tempestGriefing;
            case BOREAL -> Config.borealGriefing;
            case VERDANT -> Config.verdantGriefing;
        };
    }
    private static boolean may(WyvernEntity mob, ServerLevel level) {
        return allowed(mob.kind()) && mayAtAll(mob, level);
    }
    private static boolean mayAtAll(WyvernEntity mob, ServerLevel level) {
        Player rider = mob.rider();
        return EventHooks.canEntityGrief(level, mob) && (rider == null || rider.mayBuild());
    }
    private static boolean may(WyvernEntity mob, ServerLevel level, BlockPos at) {
        return FlightRoom.there(level, at) && level.isInWorldBounds(at) && level.getWorldBorder().isWithinBounds(at) && (mob.rider() == null || level.mayInteract(mob.rider(), at));
    }

    /** A lick of flame against something, {@code wide} blocks to each side of its middle: it leaves its mark on it, and where it may do more, sets it alight. */
    static void scorch(WyvernEntity mob, ServerLevel level, Vec3 at, Vec3 along, double wide) {
        if (!mayAtAll(mob, level)) return;
        boolean burns = allowed(mob.kind());
        if (burns) {
            thaw(mob, level, at, Math.min(3, wide));
            kindle(mob, level, at, Math.min(4, wide * .6));
        }
        mark(mob, level, at, along, wide, burns, ModBlocks.SOLAR_SCORCH.get());
    }
    /** A breath of frost against something: it leaves its mark on it, and where it may do more, plants die of it and still water freezes over. */
    static void rime(WyvernEntity mob, ServerLevel level, Vec3 at, Vec3 along, double wide) {
        if (mayAtAll(mob, level)) mark(mob, level, at, along, wide, allowed(mob.kind()), ModBlocks.BOREAL_FROST.get());
    }
    /** How likely one lick undoes a stage of the other's mark; and from how many places in one lick there is steam. */
    private static final float QUENCHES = .5F;
    private static final int STEAMS = 12;
    /** How far to a side the mark of a breath goes at most, in blocks. */
    private static final double MARK = 5;
    private static void mark(WyvernEntity mob, ServerLevel level, Vec3 at, Vec3 along, double breath, boolean more, BreathMarkBlock mark) {
        boolean fire = mark instanceof SolarScorchBlock;
        double wide = Math.min(MARK, breath * 1.2 + .8);
        int steams = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.subtract(wide, wide, wide)), BlockPos.containing(at.add(wide, wide, wide)))) {
            Vec3 middle = Vec3.atCenterOf(pos);
            double strength = 1 - middle.distanceToSqr(at) / (wide * wide) + .16 * Math.sin(pos.getX() * 2.3 + pos.getZ() * 1.7 + pos.getY() * 3);
            if (strength <= 0 || !FlightRoom.there(level, pos)) continue;
            BlockState was = level.getBlockState(pos);
            boolean marked = was.is(mark), other = !marked && was.getBlock() instanceof BreathMarkBlock, out = !fire && was.is(BlockTags.FIRE), plant = more && (was.is(BlockTags.REPLACEABLE) || was.is(BlockTags.FLOWERS)) && withers(was);
            if (!was.isAir() && !marked && !other && !out && !plant) continue;
            if (other && BreathMarkBlock.active(was)) { // fire on frost or frost on fire: neither takes the other's place before it has undone it
                if (level.random.nextFloat() >= QUENCHES || !may(mob, level, pos) || !seen(mob, level, at, middle)) continue;
                ((BreathMarkBlock) was.getBlock()).quench(level, pos.immutable(), was);
                if (steams++ < STEAMS) level.sendParticles(ParticleTypes.CLOUD, middle.x, middle.y - .2, middle.z, 2, .3, .2, .3, .02);
                continue;
            }
            if (out && may(mob, level, pos) && seen(mob, level, at, middle)) {
                level.removeBlock(pos, false);
                was = level.getBlockState(pos);
                if (steams++ < STEAMS) level.sendParticles(ParticleTypes.CLOUD, middle.x, middle.y - .2, middle.z, 3, .3, .2, .3, .02);
            }
            if (more && !fire && freezes(mob, level, pos.below()) && seen(mob, level, at, middle)) change(mob, level, pos.below(), ModBlocks.THIN_ICE.get().defaultBlockState());
            BlockState now = mark.over(level, pos, face -> along.dot(Vec3.atLowerCornerOf(face.getNormal())) > -.25); // not what faces away from the breath
            if (now == null || !may(mob, level, pos)) continue;
            if (marked) for (Direction face : Direction.values()) if (MultifaceBlock.hasFace(was, face)) now = now.setValue(MultifaceBlock.getFaceProperty(face), true);
            // nor what is behind something
            if (!marked && !seen(mob, level, at, middle)) continue;
            if (more && fire && strength > .1) for (Direction face : Direction.values()) if (MultifaceBlock.hasFace(now, face)) melt(mob, level, pos.relative(face), face);
            now = mark.licked(now, was, level, pos, (float) strength);
            mark.renew(level, pos, (float) strength);
            if (now != was) change(mob, level, pos.immutable(), now);
            if (plant && !fire) { // it shatters
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), middle.x, middle.y - .2, middle.z, 5, .25, .2, .25, .03);
                level.sendParticles(ParticleTypes.SNOWFLAKE, middle.x, middle.y - .1, middle.z, 3, .25, .2, .25, .02);
            }
            if (other && !level.getBlockState(pos).is(was.getBlock())) ((BreathMarkBlock) was.getBlock()).releaseAll(level, pos, was);
        }
        if (steams > 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .5F, 1.4F + level.random.nextFloat() * .6F);
    }
    /** Of the grasses and flowers, those that a breath of fire or of frost leaves nothing of: what is soft, and nothing that somebody planted for its tree. */
    static boolean withers(BlockState state) {
        return state.getBlock() instanceof VineBlock || state.getBlock() instanceof BushBlock && !(state.getBlock() instanceof SaplingBlock) && state.getFluidState().isEmpty()
                && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }
    private static boolean seen(WyvernEntity mob, ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }
    /** Still water with nobody in it. */
    private static boolean freezes(WyvernEntity mob, ServerLevel level, BlockPos pos) {
        return ThinIceBlock.freezes(level.getBlockState(pos)) && may(mob, level, pos) && level.isUnobstructed(ModBlocks.THIN_ICE.get().defaultBlockState(), pos, CollisionContext.empty());
    }
    /** Stone melts for as long as it is hot there; grass burns down to a soil that none grows back on. */
    private static void melt(WyvernEntity mob, ServerLevel level, BlockPos pos, Direction face) {
        if (!may(mob, level, pos)) return;
        BlockState was = level.getBlockState(pos);
        if (MoltenStoneBlock.melts(was)) change(mob, level, pos, ModBlocks.MOLTEN_STONE.get().of(was));
        else if (face == Direction.DOWN && was.is(Blocks.GRASS_BLOCK)) change(mob, level, pos, Blocks.COARSE_DIRT.defaultBlockState());
    }
    private static boolean fed(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) if (level.getBlockState(pos.relative(side)).isFlammable(level, pos.relative(side), side.getOpposite())) return true;
        return false;
    }
    /** Snow and ice go; the denser the ice, the more it takes. */
    private static void thaw(WyvernEntity mob, ServerLevel level, Vec3 at, double wide) {
        BlockState gone = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.subtract(wide, wide, wide)), BlockPos.containing(at.add(wide, wide, wide)))) {
            if (pos.distToCenterSqr(at) > wide * wide || !FlightRoom.there(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            BlockState to = state.getBlock() instanceof SnowLayerBlock || state.is(Blocks.SNOW_BLOCK) ? gone
                    : state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) ? level.dimensionType().ultraWarm() ? gone : Blocks.WATER.defaultBlockState()
                    : state.is(Blocks.PACKED_ICE) ? Blocks.ICE.defaultBlockState() : state.is(Blocks.BLUE_ICE) ? Blocks.PACKED_ICE.defaultBlockState() : null;
            if (to != null && level.random.nextInt(3) == 0 && may(mob, level, pos)) change(mob, level, pos.immutable(), to);
        }
    }
    /** What would burn is set alight. */
    private static void kindle(WyvernEntity mob, ServerLevel level, Vec3 at, double wide) {
        var random = mob.getRandom();
        for (int i = 0; i < 14; i++) {
            BlockPos pos = BlockPos.containing(at.add((random.nextDouble() * 2 - 1) * wide, (random.nextDouble() * 2 - 1) * Math.min(wide, 2), (random.nextDouble() * 2 - 1) * wide));
            if (!may(mob, level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if ((state.isAir() || state.getBlock() instanceof BreathMarkBlock) && fed(level, pos) && BaseFireBlock.getState(level, pos).canSurvive(level, pos)) change(mob, level, pos, BaseFireBlock.getState(level, pos));
        }
    }
    private static void change(WyvernEntity mob, ServerLevel level, BlockPos pos, BlockState to) {
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlock(pos, to, Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(mob.rider() == null ? mob : mob.rider(), before, Direction.UP)) before.restore();
    }
    /** How far to a side a wave of wind still tears at things, and how deep into leaves it goes at once, in blocks. */
    private static final double TEARS = 8, DEEP = 2.5;
    /** How likely one wave has off what it finds. */
    private static final float COMES_OFF = .6F;
    /** Waves that grass takes before the ground under it is bare, at the least; and how many more at the most. */
    private static final int HOLDS = 6, HOLDS_ON = 4;

    /**
     * The front of a wave on its way from {@code near} to {@code far} blocks past the mouth: leaves and plants come off in it as
     * if whoever rides it had broken them by hand, and fires go out. {@code worn} has the grass that it has gone over already, and
     * how many times: where that goes on long enough, the turf goes too.
     */
    static void tear(WyvernEntity mob, ServerLevel level, Vec3 mouth, Vec3 along, double near, double far, double widest, Long2IntMap worn) {
        if (!may(mob, level)) return;
        double side = Math.min(TEARS, widest);
        Vec3 from = mouth.add(along.scale(near)), to = mouth.add(along.scale(far));
        int torn = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(Math.min(from.x, to.x) - side, Math.min(from.y, to.y) - side, Math.min(from.z, to.z) - side),
                BlockPos.containing(Math.max(from.x, to.x) + side, Math.max(from.y, to.y) + side, Math.max(from.z, to.z) + side))) {
            Vec3 middle = Vec3.atCenterOf(pos), off = middle.subtract(mouth);
            double ahead = off.dot(along);
            if (ahead < near || ahead >= far || off.subtract(along.scale(ahead)).lengthSqr() > side * side || !FlightRoom.there(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            boolean turf = state.is(Blocks.GRASS_BLOCK), fire = state.is(BlockTags.FIRE);
            if (!turf && !fire && !loose(state)) continue;
            if (turf ? !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() : torn >= TORN || level.random.nextFloat() >= COMES_OFF) continue;
            if (!may(mob, level, pos) || !blows(mob, level, mouth, turf ? middle.add(0, .6, 0) : middle, pos)) continue;
            BlockPos at = pos.immutable();
            if (turf) {
                int waves = worn.get(at.asLong()) + 1;
                worn.put(at.asLong(), waves);
                if (!bares(at, waves)) continue;
                worn.remove(at.asLong());
                change(mob, level, at, Blocks.DIRT.defaultBlockState());
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), middle.x, middle.y + .6, middle.z, 6, .3, .1, .3, .1);
                continue;
            }
            // whole plants, from the half of them that has the seeds
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER && level.getBlockState(at.below()).is(state.getBlock())) {
                at = at.below();
                state = level.getBlockState(at);
            }
            if (!EventHooks.onEntityDestroyBlock(mob, at, state)) continue;
            torn++;
            if (fire) {
                level.removeBlock(at, false);
                continue;
            }
            LivingEntity by = mob.rider() == null ? mob : mob.rider();
            if (torn <= HEARD) level.destroyBlock(at, true, by);
            else { // the same without its sound: a whole tree at once is loud enough
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), middle.x, middle.y, middle.z, 6, .3, .3, .3, .1);
                Block.dropResources(state, level, at, null, by, ItemStack.EMPTY);
                level.setBlock(at, state.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
            }
        }
    }
    /** What the wind has off: leaves, and all that is soft and grows on the ground, but for what somebody has sown. */
    static boolean loose(BlockState state) {
        Block block = state.getBlock();
        return state.is(BlockTags.LEAVES) || block instanceof LeavesBlock || withers(state) && !(block instanceof CropBlock || block instanceof StemBlock || block instanceof AttachedStemBlock || block instanceof NetherWartBlock);
    }
    /** Whether so many waves are enough for the turf there. It does not go all at once. */
    static boolean bares(BlockPos pos, int waves) { return waves >= HOLDS + Math.floorMod(Mth.getSeed(pos) >> 16, HOLDS_ON + 1); }
    /** Whether the wind gets there, which leaves break only so far. */
    private static boolean blows(WyvernEntity mob, ServerLevel level, Vec3 mouth, Vec3 to, BlockPos pos) {
        BlockHitResult hit = level.clip(new ClipContext(mouth, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos) || hit.getLocation().distanceToSqr(to) < DEEP * DEEP && loose(level.getBlockState(hit.getBlockPos()));
    }
}
