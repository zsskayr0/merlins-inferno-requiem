package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.block.BorealIceBlock;
import dev.zsskayr.merlins_inferno.block.BreathMarkBlock;
import dev.zsskayr.merlins_inferno.block.ThinIceBlock;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * What a Boreal breathes, on the server. Held, spikes grow out of whatever its rider looks at (BorealSpikes), the small are
 * shut in and the great pushed back; tapped, a spine flies off each of its four wings. Its second breath, on
 * the key that makes others charge, raises a wall there instead, whose blocks see to their own end (BorealIceBlock).
 */
final class WyvernFrost {
    /** A wall across the way it looks: blocks high, to either side of its middle, and in front and behind; and how many grow in a tick. */
    static final int HIGH = 8, WIDE = 8, GROWS = 12;
    static final double THICK = 1.5;
    /** No nearer to it than this, or it would shut itself in, for one of size 1.26; and how far under its look it still finds the ground. */
    private static final double NEAREST = 8;
    private static final int DROPS = 14;
    /** The largest it can shut in, an iron golem. */
    private static final float WIDEST = 1.4F, TALLEST = 2.7F;
    /** Quarters of a second in the frost until the ice closes, and the shove the great ones take in each. */
    private static final int LICKS = 2;
    private static final double SHOVE = .6;
    /** Thickets of spikes that stand at once, and rings of them about somebody; how far it has to look away for another, in blocks, and ticks until it. */
    private static final int THICKETS = 3, RINGS = 10, NEXT = 10;
    private static final double APART = 7;
    /** Ticks of breath before the first of them; and how near its own feet none of them comes up. */
    private static final int FIRST = 4;
    private static final double FEET = 5;
    /** No wider than this, in blocks, what it strikes is a trunk. */
    private static final int TRUNK = 3;
    /** Where its spines leave the four wings: aside, over and ahead of its core, flying and standing. */
    private static final double[][] FLYING = {{-4.4, .9, .4}, {4.4, .9, .4}, {-4.1, -.1, .2}, {4.1, -.1, .2}}, STANDING = {{-1.9, 1.9, .2}, {1.9, 1.9, .2}, {-1.6, -.9, 1.5}, {1.6, -.9, 1.5}};

    private final WyvernEntity mob;
    private final Map<Integer, int[]> licked = new HashMap<>();
    private final List<BorealSpikes> thickets = new ArrayList<>(), rings = new ArrayList<>();
    /** The wall under way: where its middle stands, which way it looks, and the places still to be filled, from the inside out. */
    private Vec3 foot, way;
    private final ArrayDeque<BlockPos> rest = new ArrayDeque<>();
    /** The thicket its breath is at. */
    private BorealSpikes grows;
    private int last = -99, next = -99, heard = -99;

    WyvernFrost(WyvernEntity mob) { this.mob = mob; }

    // ---- held

    /** One tick of it. {@code wall}: of the breath that raises one. */
    void blow(int ticks, boolean wall) {
        if (mob.tickCount - last > 10) licked.clear();
        if (mob.tickCount - last > 1 || wall) grows = null;
        if (mob.tickCount - last > 10 || !wall) {
            foot = null;
            rest.clear();
        }
        last = mob.tickCount;
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 along = mob.aim(1), from = mob.muzzle(along);
        if (ticks % 5 == 0) {
            lick(level, from, along);
            rime(level, from, along);
        }
        // without a rider it only shuts in and pushes
        if (mob.rider() == null) return;
        if (!wall) {
            raise(level, from, along, ticks >= FIRST && ticks % FIRST == 0 && mob.tickCount >= next);
        } else if (mob.rider().mayBuild() && WyvernGrief.allowed(WyvernSpecies.BOREAL)) {
            look(level, from, along);
            grow(level, mob.rider());
        }
    }
    /** Spikes where it looks: those that grow there go on, and some more begin where there are none. */
    private void raise(ServerLevel level, Vec3 from, Vec3 along, boolean more) {
        Struck struck = struck(level, from, along);
        if (struck == null) return;
        double body = mob.getScale() / 1.2625, size = IceGrowth.size(body), apart = APART * Math.max(1, size);
        if (grows != null) {
            if (grows.stands() && !grows.ended() && grows.at.distanceTo(struck.at) < apart) {
                grows.breathed();
                return;
            }
            if (grows.stands() && grows.at.distanceTo(struck.at) < apart) return;
            grows = null;
        }
        thickets.removeIf(one -> !one.stands());
        if (!more) return;
        for (BorealSpikes one : thickets) if (one.at.distanceTo(struck.at) < apart) {
            if (one.resumes()) grows = one;
            return;
        }
        BlockPos corner = BlockPos.containing(struck.at);
        Vec3 to = Vec3.atLowerCornerOf(corner);
        IceGrowth.Solid solid = solid(level, corner);
        double[] at = here(struck.at, to), out = {struck.face.getStepX(), struck.face.getStepY(), struck.face.getStepZ()};
        boolean ground = struck.face == Direction.UP;
        var thicket = new IceGrowth.Thicket(at, out, new double[]{-along.x, -along.y, -along.z}, size, mob.getRandom().nextInt(1 << 16), solid, !ground && struck.thin);
        if (!ground) {
            thicket.room = struck.at.distanceTo(from) * .7;
            thicket.floor = at[1] - 40;
            for (double y = at[1]; y > at[1] - 40; y -= .25) if (solid.at(at[0] + out[0] * .8, y, at[2] + out[2] * .8)) {
                thicket.floor = Math.ceil(y);
                break;
            }
        }
        thicket.clear.add(new IceGrowth.Round(here(from, to), 2 * body));
        thicket.clear.add(new IceGrowth.Round(here(mob.getBoundingBox().getCenter(), to), 3.2 * body));
        thicket.bare = new IceGrowth.Round(here(mob.position(), to), FEET * body);
        IceGrowth ice = thicket.grow();
        if (ice.roots().isEmpty()) return;
        BorealSpikes spikes = BorealSpikes.thicket(mob, corner, ice);
        spikes.at = struck.at;
        level.addFreshEntity(spikes);
        next = mob.tickCount + NEXT;
        if (thickets.size() >= THICKETS) thickets.removeFirst().fall();
        thickets.add(spikes);
        grows = spikes;
        level.playSound(null, struck.at.x, struck.at.y + 1, struck.at.z, ModSounds.BOREAL_ICE_WALL.get(), SoundSource.NEUTRAL, (float) (2.5 * Math.sqrt(Math.max(1, size))), mob.voice().pitch() * 1.15F);
    }
    private static double[] here(Vec3 at, Vec3 corner) { return new double[]{at.x - corner.x, at.y - corner.y, at.z - corner.z}; }
    /** What there is about a place that ice can stand on, or that is in its way; nothing where no land is loaded. */
    private static IceGrowth.Solid solid(ServerLevel level, BlockPos corner) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return new IceGrowth.Solid() {
            private LevelChunk chunk;
            @Override public boolean at(double x, double y, double z) {
                at.set(corner.getX() + at(x), corner.getY() + at(y), corner.getZ() + at(z));
                if (chunk == null || chunk.getPos().x != at.getX() >> 4 || chunk.getPos().z != at.getZ() >> 4) chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
                return chunk != null && BorealSpikes.firm(chunk.getBlockState(at));
            }
            private static int at(double v) { return (int) Math.floor(v); }
        };
    }
    /** Where its breath strikes, on which side of what, and whether that is a trunk. */
    private record Struck(Vec3 at, Direction face, boolean thin) {}
    /** The first thing in the way of its look; the ground under the end of its breath when there is none, and nearer to itself than is good for it. */
    private Struck struck(ServerLevel level, Vec3 from, Vec3 along) {
        double reach = mob.breathReach();
        BlockPos at = BlockPos.containing(from);
        double[] o = {from.x, from.y, from.z}, d = {along.x, along.y, along.z}, next = new double[3];
        int[] cell = {at.getX(), at.getY(), at.getZ()};
        for (int k = 0; k < 3; k++) next[k] = Math.abs(d[k]) < 1e-9 ? 1e9 : (d[k] > 0 ? cell[k] + 1 - o[k] : cell[k] - o[k]) / d[k];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Vec3 flat = flat(along);
        double near = NEAREST * Math.max(1, mob.getScale() / 1.26);
        for (double t = 0; t < reach; ) {
            int k = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            t = next[k];
            cell[k] += d[k] > 0 ? 1 : -1;
            next[k] += 1 / Math.abs(d[k]);
            pos.set(cell[0], cell[1], cell[2]);
            if (!FlightRoom.there(level, pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (t > reach || !BorealSpikes.firm(state)) continue;
            Vec3 there = from.add(along.scale(t));
            Direction face = Direction.fromAxisAndDirection(Direction.Axis.VALUES[k], d[k] > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
            if (face != Direction.UP) return new Struck(there, face, face != Direction.DOWN && trunk(level, pos, face.getClockWise(), state));
            if (there.subtract(mob.position()).horizontalDistance() >= near) return new Struck(there, face, false);
            break;
        }
        Vec3 foot = foot(level, end(level, from, along), flat);
        return foot == null ? null : new Struck(foot, Direction.UP, false);
    }
    private static boolean trunk(ServerLevel level, BlockPos at, Direction aside, BlockState of) {
        int wide = 1;
        for (int way = -1; way <= 1; way += 2) for (int i = 1; i <= TRUNK; i++) {
            BlockState state = level.getBlockState(at.relative(aside, way * i));
            if (!BorealSpikes.firm(state) || state.is(BlockTags.LEAVES) != of.is(BlockTags.LEAVES)) break;
            wide++;
        }
        return wide <= TRUNK;
    }

    /** Its mark on whatever it meets, water as well. */
    private void rime(ServerLevel level, Vec3 from, Vec3 along) {
        double reach = mob.breathReach();
        if (!FlightRoom.there(level, BlockPos.containing(from.add(along.scale(reach))))) return;
        var met = level.clip(new ClipContext(from, from.add(along.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mob));
        if (met.getType() == HitResult.Type.MISS) return;
        double open = met.getLocation().distanceTo(from);
        WyvernGrief.rime(mob, level, from.add(along.scale(open - .3)), along, mob.breathShape().wide(open));
    }
    private void lick(ServerLevel level, Vec3 from, Vec3 along) {
        java.util.Set<LivingEntity> met = new java.util.HashSet<>();
        for (LivingEntity victim : mob.streamed(from, along)) {
            met.add(victim);
            mob.blown(victim, WyvernTuning.FROST, 0);
            if (!victim.isAlive()) continue;
            if (victim.hasEffect(ModEffects.PARALYSIS)) continue;
            chill(victim);
            mob.fought();
            int[] had = licked.computeIfAbsent(victim.getId(), id -> new int[2]);
            had[0] = mob.tickCount - had[1] > 15 ? 1 : had[0] + 1;
            had[1] = mob.tickCount;
            if (!small(victim) || had[0] >= LICKS && !shut(level, victim)) {
                victim.push(along.x * SHOVE, .1, along.z * SHOVE);
                victim.hurtMarked = true;
            }
        }
        // and all round it, half as hard
        for (LivingEntity victim : mob.near()) {
            if (met.contains(victim) || !mob.blown(victim, WyvernTuning.FROST * WyvernTuning.AROUND_SHARE, 0) || victim.hasEffect(ModEffects.PARALYSIS)) continue;
            chill(victim);
        }
    }
    /** White with it, and slowed. */
    private void chill(LivingEntity victim) {
        victim.clearFire();
        victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() - 1));
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false), mob);
    }
    static boolean small(LivingEntity victim) {
        var type = victim.getType();
        return victim.getBbWidth() <= WIDEST + .01F && victim.getBbHeight() <= TALLEST + .01F && !type.is(Tags.EntityTypes.BOSSES) && !type.is(ModTags.EntityTypes.REWARD_CHEST_BOSSES)
                && !type.is(ModTags.EntityTypes.BOSS_COMPASS_TARGETS);
    }
    /** Ice all round it. False when nothing holds it. */
    private boolean shut(ServerLevel level, LivingEntity victim) {
        if (!victim.addEffect(new MobEffectInstance(ModEffects.PARALYSIS, WyvernTuning.SPIKES_HOLD, 0, false, false), mob)) return false;
        victim.stopRiding();
        victim.setDeltaMovement(Vec3.ZERO);
        victim.hurtMarked = true;
        level.playSound(null, victim.getX(), victim.getY() + 1, victim.getZ(), ModSounds.BOREAL_ICE_TRAP.get(), SoundSource.NEUTRAL, 2, mob.voice().pitch());
        rings.removeIf(one -> !one.stands());
        int floor = floor(level, at(victim.getX()), at(victim.getY()) + 1, at(victim.getZ()), 3);
        if (floor == IceGrowth.NOWHERE || rings.size() >= RINGS) return true;
        BorealSpikes ring = BorealSpikes.cage(mob, victim, floor, WyvernTuning.SPIKES_HOLD - 20, (x, z) -> floor(level, at(x), floor + 2, at(z), 4));
        if (!ring.ice().roots().isEmpty()) {
            level.addFreshEntity(ring);
            rings.add(ring);
        }
        return true;
    }

    // ---- what it looks at

    private Vec3 flat(Vec3 along) {
        Vec3 flat = new Vec3(along.x, 0, along.z);
        return (flat.lengthSqr() < .02 ? mob.getForward().multiply(1, 0, 1) : flat).normalize();
    }
    /** Just before the first thing in the way of its look, or as far as its breath goes; null where nothing is loaded. */
    private Vec3 end(ServerLevel level, Vec3 from, Vec3 along) {
        double reach = mob.breathReach();
        for (double d = 0; d <= reach; d += .5) {
            BlockPos pos = BlockPos.containing(from.add(along.scale(d)));
            if (!FlightRoom.there(level, pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) return from.add(along.scale(Math.max(0, d - .5)));
        }
        return from.add(along.scale(reach));
    }
    /** The ground under that, never too near to itself; null when there is none. */
    private Vec3 foot(ServerLevel level, Vec3 end, Vec3 flat) {
        if (end == null) return null;
        double near = NEAREST * Math.max(1, mob.getScale() / 1.26);
        if (end.subtract(mob.position()).horizontalDistance() < near) end = new Vec3(mob.getX() + flat.x * near, end.y, mob.getZ() + flat.z * near);
        int floor = floor(level, at(end.x), at(end.y) + 1, at(end.z), DROPS);
        return floor == IceGrowth.NOWHERE ? null : new Vec3(end.x, floor, end.z);
    }
    private static int at(double v) { return (int) Math.floor(v); }
    /** The lowest place over the ground, or the top of the water, from {@code top} so far down; a wall of ice is no ground. */
    private static int floor(ServerLevel level, int x, int top, int z, int down) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, top, z);
        if (!FlightRoom.there(level, at)) return IceGrowth.NOWHERE;
        boolean open = false;
        for (int y = top; y >= top - down; y--) {
            BlockState state = level.getBlockState(at.setY(y));
            boolean ice = state.is(ModBlocks.BOREAL_ICE), water = ice ? state.getValue(BorealIceBlock.UNDER) == BorealIceBlock.Under.WATER : state.is(net.minecraft.world.level.block.Blocks.WATER);
            if (water) return y;
            if (ice || BorealIceBlock.fits(state)) open = true;
            else if (open) return y + 1;
        }
        return IceGrowth.NOWHERE;
    }

    // ---- its wall

    /** Where it is to stand. A look that rests, or that meets the wall itself, leaves it where it is. */
    private void look(ServerLevel level, Vec3 from, Vec3 along) {
        Vec3 end = end(level, from, along);
        if (end == null) return;
        if (foot != null && end.subtract(foot).horizontalDistance() < 5 && level.getBlockState(BlockPos.containing(end.add(along.scale(.5)))).is(ModBlocks.BOREAL_ICE)) return;
        Vec3 flat = flat(along), there = foot(level, end, flat);
        if (there == null || foot != null && there.subtract(foot).horizontalDistance() < 1.5) return;
        foot = there;
        way = flat;
        plan(level);
    }
    /** All of its places, those of its middle first, and each of them to its full height at once. Its top is broken, and lower towards its ends. */
    private void plan(ServerLevel level) {
        rest.clear();
        record Place(BlockPos at, double when) {}
        List<Place> all = new ArrayList<>();
        int mx = at(foot.x), mz = at(foot.z);
        for (int x = mx - WIDE - 1; x <= mx + WIDE + 1; x++) for (int z = mz - WIDE - 1; z <= mz + WIDE + 1; z++) {
            double dx = x + .5 - foot.x, dz = z + .5 - foot.z, deep = Math.abs(dx * way.x + dz * way.z), side = Math.abs(dx * way.z - dz * way.x);
            if (deep > THICK || side > WIDE + .5) continue;
            int base = floor(level, x, (int) foot.y + 3, z, 9), high = high(x, z, side, deep);
            if (base == IceGrowth.NOWHERE) continue;
            for (int h = 0; h < high; h++) all.add(new Place(new BlockPos(x, base + h, z), h * .12 + side * .8 + deep * .3));
        }
        all.sort(Comparator.comparingDouble(Place::when));
        for (Place place : all) rest.add(place.at);
    }
    /** How tall a column of it is. */
    static int high(int x, int z, double side, double deep) {
        int h = x * 374761393 ^ z * 668265263;
        h = (h ^ h >>> 13) * 1103515245;
        double own = ((h ^ h >>> 16) & 0xFFFF) / 65536.0;
        return (int) Math.clamp(Math.round(HIGH + .49 - own * 1.8 - Math.max(0, side - 5) * 1.1 - Math.max(0, deep - .7) * 2), 1, HIGH);
    }
    private void grow(ServerLevel level, Player rider) {
        if (rest.isEmpty()) return;
        List<AABB> bodies = bodies(level, new AABB(foot, foot).inflate(WIDE + 3, HIGH + 8, WIDE + 3));
        int grown = 0;
        while (grown < GROWS && !rest.isEmpty()) {
            BlockPos at = rest.poll();
            if (put(level, at, bodies, rider) && grown++ % 3 == 0)
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(at)), at.getX() + .5, at.getY() + 1, at.getZ() + .5, 4, .3, .2, .3, .1);
        }
        if (grown > 0 && mob.tickCount - heard > 45) {
            heard = mob.tickCount;
            level.playSound(null, foot.x, foot.y + 2, foot.z, ModSounds.BOREAL_ICE_WALL.get(), SoundSource.NEUTRAL, 2.5F, mob.voice().pitch());
        }
    }
    /** What stands there, none of which is to be frozen over. */
    private List<AABB> bodies(ServerLevel level, AABB in) {
        List<AABB> all = new ArrayList<>();
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, in, one -> !one.isSpectator())) all.add(one.getBoundingBox().deflate(.01));
        for (WyvernPart part : mob.getParts()) all.add(part.getBoundingBox());
        return all;
    }
    private boolean put(ServerLevel level, BlockPos at, List<AABB> bodies, Player rider) {
        BlockState was = level.getBlockState(at);
        if (!BorealIceBlock.fits(was) || !level.isInWorldBounds(at) || !level.getWorldBorder().isWithinBounds(at)) return false;
        AABB box = new AABB(at);
        for (AABB body : bodies) if (body.intersects(box)) return false;
        if (!level.mayInteract(rider, at)) return false;
        BlockPos pos = at.immutable();
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlock(pos, ModBlocks.BOREAL_ICE.get().instead(was), 3);
        if (!EventHooks.onBlockPlace(rider, before, Direction.UP)) {
            if (was.getBlock() instanceof BreathMarkBlock mark) mark.releaseAll(level, pos, was);
            return true;
        }
        before.restore();
        return false;
    }
    /** A flame on it: what of it is near the place goes at once. */
    static void melt(ServerLevel level, Vec3 at, double wide) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.subtract(wide, wide, wide)), BlockPos.containing(at.add(wide, wide, wide)))) {
            if (pos.distToCenterSqr(at) > wide * wide || !FlightRoom.there(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.BOREAL_ICE)) BorealIceBlock.thaw(level, pos.immutable(), state);
            else if (state.is(ModBlocks.THIN_ICE)) ThinIceBlock.melt(level, pos.immutable());
        }
        AABB flame = AABB.ofSize(at, 2 * wide, 2 * wide, 2 * wide);
        for (BorealSpikes spikes : IceSolid.all(false)) if (spikes.level() == level && spikes.stands() && spikes.meets(flame)) spikes.fall();
        for (BorealSpikes ring : level.getEntitiesOfClass(BorealSpikes.class, flame.inflate(2), BorealSpikes::holding)) ring.fall();
    }

    // ---- tapped

    /** The spines of all four wings, to whatever is looked at. */
    void spines() {
        Vec3 along = mob.aim(1), end = end(along);
        for (Vec3 from : tips()) {
            Vec3 to = end.subtract(from), on = to.normalize();
            LivingEntity victim = mob.inTheWay(from, on, mob.clear(from, on, to.length() + 1));
            if (victim != null && mob.blown(victim, WyvernTuning.SPINE, 0)) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WyvernTuning.SPINE_SLOWS, 1), mob);
        }
    }
    /** What they all fly to: the first thing in the way of its look. */
    Vec3 end(Vec3 along) {
        Vec3 from = mob.muzzle(along);
        double far = mob.clear(from, along, mob.shotReach());
        LivingEntity met = mob.inTheWay(from, along, far);
        return from.add(along.scale(met == null ? far : Math.clamp(met.getBoundingBox().getCenter().subtract(from).dot(along), 0, far)));
    }
    /** About where each of its wings lets go of one. */
    Vec3[] tips() {
        double[][] all = mob.flying() ? FLYING : STANDING;
        Vec3[] out = new Vec3[4];
        for (int i = 0; i < 4; i++) out[i] = mob.onBody(all[i][0], all[i][1], all[i][2]);
        return out;
    }
}
