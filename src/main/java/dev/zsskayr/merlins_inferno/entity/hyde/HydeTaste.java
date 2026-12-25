package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sight;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sights;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What a Hyde likes to show: the lava it drinks and heals in, the dens of its kind, game, and burning land. */
final class HydeTaste implements Sights.Taste {
    /** Radians to either side of its way and under the level of its eyes at which it looks out for lava, and how far. */
    private static final double[] ASIDE = {0, .35, -.35, .7, -.7, 1.1, -1.1}, UNDER = {.03, .06, .1, .18, .3, .5};
    private static final double FAR = 64, NEAR = 16;
    /** Lava in the five by five about where it looked, for more than a puddle. */
    private static final int POOL = 9;

    private final HydeEntity mob;

    HydeTaste(HydeEntity mob) { this.mob = mob; }

    @Override public double fond(Sight.Kind kind) { return of(kind); }
    static double of(Sight.Kind kind) {
        return switch (kind) {
            case LAVA, DEN -> 3;
            case PREY, LAND -> 2.5;
            case PLACE, HOME, KIN -> 1;
            default -> .4;
        };
    }
    @Override public Sight.Kind building(StructureStart start) {
        return start.getStructure().type() == ModStructureTypes.HYDE_DEN.get() ? Sight.Kind.DEN : Sight.Kind.PLACE;
    }
    @Override public void more(ServerLevel level, Vec3 eyes, Vec3 going, Consumer<Sight> found) {
        // It has its feet in it already.
        if (mob.ground() != HydeVitals.Ground.NORMAL) return;
        double way = Math.atan2(going.z, going.x);
        for (double aside : ASIDE) for (double under : UNDER) {
            Vec3 to = eyes.add(Math.cos(way + aside) * FAR, -Math.sin(under) * FAR, Math.sin(way + aside) * FAR);
            if (!Sights.loaded(level, eyes, to)) continue;
            BlockHitResult hit = level.clip(new ClipContext(eyes, to, ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, mob));
            if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(eyes) < NEAR || !pool(level, hit.getBlockPos())) continue;
            BlockPos at = hit.getBlockPos();
            found.accept(new Sight(Sight.Kind.LAVA, "lava " + (at.getX() >> 5) + " " + (at.getZ() >> 5), Vec3.atCenterOf(at).add(0, .5, 0), null));
            break; // the nearer ones that way are the same pool
        }
    }
    private static boolean pool(ServerLevel level, BlockPos at) {
        if (!level.getFluidState(at).is(FluidTags.LAVA)) return false;
        int lava = 0;
        for (BlockPos one : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 0, 2)))
            if (level.getChunkSource().getChunkNow(one.getX() >> 4, one.getZ() >> 4) != null && level.getFluidState(one).is(FluidTags.LAVA)) lava++;
        return lava >= POOL;
    }
}
