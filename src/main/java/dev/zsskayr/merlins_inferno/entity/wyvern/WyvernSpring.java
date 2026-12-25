package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.spring.SpringGrowth;
import dev.zsskayr.merlins_inferno.entity.wyvern.spring.WorldGround;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** What a Verdant's held breath does to the land, on the server: spring round itself, and where it breathes. It stays. */
final class WyvernSpring {
    /** How far under it, on the wing, there is still ground to it. */
    private static final int UNDER = 20;
    /** The patch that its breath falls on: how wide, and how much further in a second. */
    private static final double PATCH = 7, WIDER = 11, PATCH_QUICK = 7;

    private final WyvernEntity mob;
    private WorldGround ground;
    private SpringGrowth around, patch;
    private double reach, wide;
    private int last = -99;

    WyvernSpring(WyvernEntity mob) { this.mob = mob; }

    /** One tick of it. */
    void blow() {
        ServerLevel level = (ServerLevel) mob.level();
        if (mob.tickCount - last > 10 || ground == null) {
            ground = new WorldGround(level, mob, mob.rider());
            around = patch = null;
        }
        last = mob.tickCount;
        ground.allowed(); // where nothing may change it still goes out, unseen, and roots
        BlockPos foot = foot(mob.position(), UNDER);
        if (foot != null && (around == null || Math.sqrt(around.from().distSqr(foot)) > Math.max(6, reach / 2))) {
            around = new SpringGrowth(ground, foot, SpringGrowth.WIDEST, mob.getRandom().nextLong());
            reach = SpringGrowth.START;
        }
        int left = SpringGrowth.PACE;
        Vec3 along = mob.aim(1), from = mob.muzzle(along);
        double most = mob.breathReach();
        BlockPos met = foot(from.add(along.scale(Math.max(0, mob.clear(from, along, most) - .6))), 6);
        double size = mob.flying() ? WIDER : PATCH;
        if (met != null && (patch == null || patch.from().distSqr(met) > size * size / 4)) {
            patch = new SpringGrowth(ground, met, size, mob.getRandom().nextLong());
            wide = 1.5;
        }
        if (patch != null) left -= patch.grow(wide = Math.min(size * 1.15, wide + PATCH_QUICK / 20), SpringGrowth.PACE / 3);
        if (around != null) around.grow(reach = Math.min(SpringGrowth.CREEPS, reach + SpringGrowth.QUICK / 20), left);
    }
    /** How far out it has come round it, or 0. */
    double wide() { return around == null ? 0 : Math.min(reach, SpringGrowth.WIDEST); }
    net.minecraft.world.phys.AABB reaches() { return new net.minecraft.world.phys.AABB(around.from()).inflate(wide()); }
    /** Whether something at that place stands in it, or not two blocks over it. */
    boolean holds(BlockPos at) {
        for (int down = 0; down <= 2; down++) if (around.reached(at.below(down))) return true;
        return around.reached(at.above());
    }
    /** The open block over the first ground so far down, or null. */
    private BlockPos foot(Vec3 at, int down) {
        BlockPos pos = BlockPos.containing(at);
        for (int i = 0; i <= down; i++, pos = pos.below()) {
            if (!ground.there(pos.below())) return null;
            if (!ground.open(pos.below(), ground.at(pos.below()))) return pos;
        }
        return null;
    }
}
