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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * What a Boreal breathes, on the server. Held, a wall grows out of the ground where its rider looks, the small are shut in and
 * the great pushed back; tapped, a spine flies off each of its four wings. The wall's blocks see to their own end (BorealIceBlock).
 */
final class WyvernFrost {
    /** A wall across the way it looks: blocks high, to either side of its middle, and in front and behind; and how many grow in a tick. */
    static final int HIGH = 8, WIDE = 8, GROWS = 6;
    static final double THICK = 1.5;
    /** No nearer to it than this, or it would wall itself in; and how far under its breath it still finds the ground. */
    private static final double NEAREST = 8;
    private static final int DROPS = 14;
    /** The largest it can shut in, an iron golem. */
    private static final float WIDEST = 1.4F, TALLEST = 2.7F;
    /** Quarters of a second in the frost until the ice closes, and the shove the great ones take in each. */
    private static final int LICKS = 2;
    private static final double SHOVE = .6;
    /** Where its spines leave the four wings: aside, over and ahead of its core, flying and standing. */
    private static final double[][] FLYING = {{-4.4, .9, .4}, {4.4, .9, .4}, {-4.1, -.1, .2}, {4.1, -.1, .2}}, STANDING = {{-1.9, 1.9, .2}, {1.9, 1.9, .2}, {-1.6, -.9, 1.5}, {1.6, -.9, 1.5}};

    private final WyvernEntity mob;
    private final Map<Integer, int[]> licked = new HashMap<>();
    /** The wall under way: where its middle stands, which way it was breathed, and the places still to be filled, from the inside out. */
    private Vec3 foot, way;
    private final ArrayDeque<BlockPos> rest = new ArrayDeque<>();
    private int last = -99, heard = -99;

    WyvernFrost(WyvernEntity mob) { this.mob = mob; }

    // ---- held

    /** One tick of it. */
    void blow(int ticks) {
        if (mob.tickCount - last > 10) {
            foot = null;
            rest.clear();
            licked.clear();
        }
        last = mob.tickCount;
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 along = mob.aim(1), from = mob.muzzle(along);
        if (ticks % 5 == 0) {
            lick(level, from, along);
            rime(level, from, along);
        }
        // without a rider it shuts in and pushes, but it does not wall itself off from what it hunts
        if (mob.rider() != null && mob.rider().mayBuild()) {
            look(level, from, along);
            grow(level, mob.rider());
        }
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
    /** Ice all round it, clear enough to see it in there. False when nothing holds it. */
    private boolean shut(ServerLevel level, LivingEntity victim) {
        if (!victim.addEffect(new MobEffectInstance(ModEffects.PARALYSIS, BorealIceBlock.HELD, 0, false, false), mob)) return false;
        victim.stopRiding();
        victim.setDeltaMovement(Vec3.ZERO);
        victim.hurtMarked = true;
        AABB body = victim.getBoundingBox().deflate(.01);
        List<AABB> others = bodies(level, body.inflate(2));
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(body.minX - 1, body.minY - 1, body.minZ - 1), BlockPos.containing(body.maxX + 1, body.maxY + 1, body.maxZ + 1)))
            put(level, at, true, others, mob.rider());
        level.playSound(null, victim.getX(), victim.getY() + 1, victim.getZ(), ModSounds.BOREAL_ICE_TRAP.get(), SoundSource.NEUTRAL, 2, mob.voice().pitch());
        return true;
    }

    /** Where the wall is to stand: under what it looks at. A look that rests, or that meets the wall itself, leaves it where it is. */
    private void look(ServerLevel level, Vec3 from, Vec3 along) {
        double reach = mob.breathReach();
        Vec3 end = from.add(along.scale(reach)), met = null;
        for (double d = 0; d <= reach; d += .5) {
            Vec3 at = from.add(along.scale(d));
            BlockPos pos = BlockPos.containing(at);
            if (!FlightRoom.there(level, pos)) return;
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.BOREAL_ICE)) {
                if (met == null) met = at;
            } else if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) {
                end = from.add(along.scale(Math.max(0, d - .5)));
                break;
            }
        }
        if (foot != null && met != null && met.subtract(foot).horizontalDistance() < 5) return;
        if (met != null) end = met;
        Vec3 flat = new Vec3(along.x, 0, along.z);
        if (flat.lengthSqr() < .02) flat = mob.getForward().multiply(1, 0, 1);
        flat = flat.normalize();
        Vec3 out = end.subtract(mob.position());
        if (out.horizontalDistance() < NEAREST) end = new Vec3(mob.getX() + flat.x * NEAREST, end.y, mob.getZ() + flat.z * NEAREST);
        if (foot != null && end.subtract(foot).horizontalDistance() < 1.5) return;
        int floor = floor(level, at(end.x), (int) Math.floor(end.y) + 1, at(end.z), DROPS);
        if (floor == NOWHERE) return;
        foot = new Vec3(end.x, floor, end.z);
        way = flat;
        plan(level);
    }
    private static int at(double v) { return (int) Math.floor(v); }
    private static final int NOWHERE = Integer.MIN_VALUE;
    /** The lowest place over the ground, or the top of the water, from {@code top} so far down; the wall's own ice is no ground. */
    private static int floor(ServerLevel level, int x, int top, int z, int down) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, top, z);
        if (!FlightRoom.there(level, at)) return NOWHERE;
        boolean open = false;
        for (int y = top; y >= top - down; y--) {
            BlockState state = level.getBlockState(at.setY(y));
            boolean ice = state.is(ModBlocks.BOREAL_ICE), water = ice ? state.getValue(BorealIceBlock.UNDER) == BorealIceBlock.Under.WATER : state.is(net.minecraft.world.level.block.Blocks.WATER);
            if (water) return y;
            if (ice || BorealIceBlock.fits(state)) open = true;
            else if (open) return y + 1;
        }
        return NOWHERE;
    }
    /** All of its places, the ones near its foot first. Its top is broken, and lower towards its ends. */
    private void plan(ServerLevel level) {
        rest.clear();
        record Place(BlockPos at, double when) {}
        List<Place> all = new ArrayList<>();
        int mx = at(foot.x), mz = at(foot.z);
        for (int x = mx - WIDE - 1; x <= mx + WIDE + 1; x++) for (int z = mz - WIDE - 1; z <= mz + WIDE + 1; z++) {
            double dx = x + .5 - foot.x, dz = z + .5 - foot.z, deep = Math.abs(dx * way.x + dz * way.z), side = Math.abs(dx * way.z - dz * way.x);
            if (deep > THICK || side > WIDE + .5) continue;
            int base = floor(level, x, (int) foot.y + 3, z, 9), high = high(x, z, side, deep);
            if (base == NOWHERE) continue;
            for (int h = 0; h < high; h++) all.add(new Place(new BlockPos(x, base + h, z), h + side * .8 + deep * .5));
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
            if (put(level, at, false, bodies, rider) && grown++ % 3 == 0)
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
    private boolean put(ServerLevel level, BlockPos at, boolean clear, List<AABB> bodies, Player rider) {
        BlockState was = level.getBlockState(at);
        if (!WyvernGrief.allowed(WyvernSpecies.BOREAL) || !BorealIceBlock.fits(was) || !level.isInWorldBounds(at) || !level.getWorldBorder().isWithinBounds(at)) return false;
        AABB box = new AABB(at);
        for (AABB body : bodies) if (body.intersects(box)) return false;
        if (rider == null ? !EventHooks.canEntityGrief(level, mob) : !level.mayInteract(rider, at)) return false;
        BlockPos pos = at.immutable();
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        level.setBlock(pos, ModBlocks.BOREAL_ICE.get().instead(was, clear), 3);
        if (!EventHooks.onBlockPlace(rider == null ? mob : rider, before, Direction.UP)) {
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
