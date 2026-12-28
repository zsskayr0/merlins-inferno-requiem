package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The land as a Hyde can go over it, read from the blocks there are; what was read is kept for a second. */
public final class HydeGround implements HydeRoute.Land {
    /** What it steps up onto, and how high a wall it climbs. How deep a drop it takes is its legs' (see {@link HydeLegs}). */
    private static final double STEP = 1.05;
    private static final int CLIMBS = 24, NEAR = 3;
    /** How deep it lies in the water it swims in. */
    private static final double SWIMS = .4;
    /** Blocks on the flat that one in water, over lava, on leaves, on the roots of a tree and on ice is worth, and one with something in it that holds or stings. */
    private static final double WATER = 4, LAVA = 1.4, LEAVES = 1.4, ROOTS = 1.6, ICE = 1.6, STINGS = 4, STOOPS = .1;
    /** Right beside a trunk or a wall, and a block further from it, and how near that is: at a sprint it wants room. */
    private static final double TIGHT = 1.2, ROOM = 1.15, SNUG = .6, WIDER = 2.15;
    /** The most that going down a hole costs, a block for each of it. What it climbs out by costs it far more; down a hillside it just goes. */
    private static final double DEEPEST = 8;
    /** Room over it that a bound takes, and how near a hole it cannot get out of it does not care to run. */
    private static final double BOUNDS = 1.3;
    private static final int RIM = 2;

    private record Place(int x, int z, int from) {}
    private record Found(double y, double toll, boolean wet) {}
    private static final Found NOWHERE = new Found(Double.NaN, 1, false);

    private final CreatureMount mob;
    private final java.util.function.BooleanSupplier climbs;
    private final Level level;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final Map<Place, Found> places = new HashMap<>();
    private final Map<Place, Double> ledges = new HashMap<>();
    private final java.util.function.Supplier<HydeLegs> own;
    private HydeLegs legs;
    private int read;
    private boolean skims;

    public HydeGround(HydeEntity mob) { this(mob, () -> HydeAge.climbs(mob.ageTicks())); }
    /** For another that goes over the ground; {@code climbs}: whether it goes up walls now. */
    public HydeGround(CreatureMount mob, java.util.function.BooleanSupplier climbs) { this(mob, climbs, () -> HydeLegs.HYDE); }
    /** {@code own}: what its legs can do now. */
    public HydeGround(CreatureMount mob, java.util.function.BooleanSupplier climbs, java.util.function.Supplier<HydeLegs> own) {
        this.mob = mob;
        this.climbs = climbs;
        this.own = own;
        legs = own.get();
        level = mob.level();
    }
    /** Once a tick. */
    public void tick() {
        legs = own.get();
        if (mob.tickCount - read < 20 && mob.tickCount >= read) return;
        read = mob.tickCount;
        places.clear();
        ledges.clear();
    }

    /** Whether it is alight and runs over water as over ground. */
    public void skims(boolean now) {
        if (skims == now) return;
        skims = now;
        places.clear();
        ledges.clear();
    }

    @Override public double fall(double drop) { return Math.clamp(drop - 1, 0, DEEPEST); }
    @Override public HydeLegs legs() { return legs; }
    @Override public int leaps() { return legs.leaps(); }
    @Override public boolean hole(int x, int z, double y) { return !legs.sure() && Double.isNaN(stand(x, z, y)) && known(x, z) && fits(x, z, y + .05); }
    @Override public boolean clears(int x, int z, double y) { return legs.sure() || level.noBlockCollision(mob, body(x, y + .05, z, mob.getBbHeight() + BOUNDS)); }
    @Override public boolean known(int x, int z) { return here(x >> 4, z >> 4) && ((x & 15) != 0 && (z & 15) != 0 || here(x - 1 >> 4, z - 1 >> 4) && here(x - 1 >> 4, z >> 4) && here(x >> 4, z - 1 >> 4)); }
    /** Asked of what was sent: a client's own level says yes to any chunk. */
    private boolean here(int x, int z) { return level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk && !chunk.isEmpty(); }
    @Override public double stand(int x, int z, double from) { return at(x, z, from).y; }
    @Override public double toll(int x, int z, double y) { return at(x, z, y).toll; }
    @Override public boolean wet(int x, int z, double y) { return at(x, z, y).wet; }

    private Found at(int x, int z, double from) {
        var key = new Place(x, z, Mth.floor(from * 8 + .5));
        Found found = places.get(key);
        if (found == null) places.put(key, found = look(x, z, from));
        return found;
    }

    private double toll;
    private boolean wet;
    /** What bears it in one column, from a step above there down to {@code low}; not a number for nothing. */
    private double bears(int x, int z, double from, double low) {
        for (int y = Mth.floor(from + STEP); y >= low; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.isAir()) continue;
            var fluid = state.getFluidState();
            var shape = state.getCollisionShape(level, pos, CollisionContext.empty());
            if (!shape.isEmpty()) {
                double top = y + shape.max(net.minecraft.core.Direction.Axis.Y);
                if (top > from + STEP) continue; // a wall: there is no room for it there, as the body will find
                if (state.is(BlockTags.LEAVES)) toll = Math.max(toll, LEAVES);
                else if (state.is(BlockTags.LOGS)) toll = Math.max(toll, ROOTS);
                else if (state.is(BlockTags.ICE)) toll = Math.max(toll, ICE);
                else if (state.is(Blocks.CACTUS) || state.is(BlockTags.CAMPFIRES) || !legs.sure() && state.is(Blocks.MAGMA_BLOCK)) toll = Math.max(toll, STINGS);
                if (!fluid.is(FluidTags.WATER)) return top;
            }
            if (fluid.is(FluidTags.WATER)) {
                wet = true;
                double top = y + fluid.getOwnHeight();
                if (skims) return top;
                // a puddle over something firm is waded through
                BlockState under = level.getBlockState(pos.set(x, y - 1, z));
                if (shape.isEmpty() && under.getFluidState().isEmpty() && !under.getCollisionShape(level, pos).isEmpty()) {
                    toll = Math.max(toll, WATER / 2);
                    return y - 1 + under.getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y);
                }
                toll = Math.max(toll, WATER);
                return top - SWIMS;
            }
            if (fluid.is(FluidTags.LAVA)) {
                if (!legs.sure()) return Double.NaN;
                toll = Math.max(toll, LAVA);
                return y + .5;
            }
        }
        return Double.NaN;
    }
    private Found look(int x, int z, double from) {
        toll = 1;
        wet = false;
        double y = highest(x, z, from, from - NEAR);
        if (Double.isNaN(y)) y = highest(x, z, from, Math.max(level.getMinBuildHeight(), from - legs.drop()));
        if (Double.isNaN(y) || !fits(x, z, y) || !legs.sure() && burns(x, z, y)) return NOWHERE;
        double cost = toll;
        for (int i = 0; i < 4; i++) for (int up = 0; up <= 1; up++) {
            BlockState in = level.getBlockState(pos.set(x - (i & 1), Mth.floor(y + .1) + up, z - (i >> 1)));
            if (in.is(Blocks.COBWEB) || in.is(Blocks.SWEET_BERRY_BUSH) || in.is(Blocks.POWDER_SNOW) || !legs.sure() && in.is(BlockTags.FIRE)) cost = Math.max(cost, STINGS);
        }
        double tall = mob.getBbHeight();
        if (!clear(x, y, z, ROOM, tall)) cost += TIGHT;
        else if (!clear(x, y, z, WIDER, tall)) cost += SNUG;
        if (!legs.sure() && (falls(x + RIM, z, y) || falls(x - RIM, z, y) || falls(x, z + RIM, y) || falls(x, z - RIM, y))) cost += TIGHT;
        if (mob.isVehicle() && !level.noBlockCollision(mob, new AABB(x - .3, y + tall, z - .3, x + .3, y + tall + 1.4, z + .3))) cost += STOOPS;
        return new Found(y, cost, wet);
    }
    /** Whether the ground ends there and it is further down than it may go. */
    private boolean falls(int x, int z, double y) {
        if (!known(x, z)) return false;
        double was = toll;
        boolean wets = wet, none = Double.isNaN(highest(x, z, y, y - legs.drop())) && fits(x, z, y + .05);
        toll = was;
        wet = wets;
        return none;
    }
    /** Whether it would have a foot in lava there. */
    private boolean burns(int x, int z, double y) {
        for (int i = 0; i < 4; i++) for (int down = 0; down <= 1; down++)
            if (level.getFluidState(pos.set(x - (i & 1), Mth.floor(y + .1) - down, z - (i >> 1))).is(FluidTags.LAVA)) return true;
        return false;
    }
    private boolean clear(int x, double y, int z, double room, double tall) { return level.noBlockCollision(mob, new AABB(x - room, y + HydeRoute.STEPS + .05, z - room, x + room, y + tall, z + room)); }
    private double highest(int x, int z, double from, double low) {
        double highest = Double.NaN;
        for (int i = 0; i < 4; i++) {
            double top = bears(x - (i & 1), z - (i >> 1), from, low);
            if (!(top <= highest) && !Double.isNaN(top)) highest = top;
        }
        return highest;
    }
    private AABB body(double x, double y, double z, double tall) {
        double half = mob.getBbWidth() / 2 - .02;
        return new AABB(x - half, y + .02, z - half, x + half, y + tall, z + half);
    }
    private boolean fits(int x, int z, double y) { return level.noBlockCollision(mob, body(x, y, z, mob.getBbHeight())); }

    @Override public double ledge(int x, int z, int dx, int dz, double from) {
        var key = new Place(x, z, (Mth.floor(from * 8 + .5) << 2) + (dx != 0 ? dx > 0 ? 0 : 1 : dz > 0 ? 2 : 3));
        Double kept = ledges.get(key);
        if (kept == null) ledges.put(key, kept = climbs(x, z, dx, dz, from));
        return kept;
    }
    private double climbs(int x, int z, int dx, int dz, double from) {
        // out of the water it gets no hold on a bank; running over it, it does
        if (!climbs.getAsBoolean() || !skims && level.getFluidState(pos.set(x - dx, Mth.floor(from), z - dz)).is(FluidTags.WATER)) return Double.NaN;
        double tall = mob.getBbHeight();
        for (int up = 1; up <= CLIMBS; up++) {
            // room to go up in, from the place before it, and a wall to hold on to all the way
            if (!level.noBlockCollision(mob, body(x - dx, from + up - 1, z - dz, tall + 1))) return Double.NaN;
            double top = highest(x, z, from + up, from + up - .5);
            if (!Double.isNaN(top) && top > from + STEP && fits(x, z, top)) return top;
            if (level.noBlockCollision(mob, body(x, from + up - .1, z, .3))) return Double.NaN;
        }
        return Double.NaN;
    }
}
