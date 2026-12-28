package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.scene.Duets;
import dev.zsskayr.merlins_inferno.client.scene.LavaTrail;
import dev.zsskayr.merlins_inferno.client.scene.LavaWake;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/** The lava a Krandal throws up and stirs wherever it swims, ridden or not, as its body is drawn. In a scene with another one the scene sees to that. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class KrandalWake {
    private static final Map<KrandalEntity, KrandalWake> ALL = new WeakHashMap<>();
    /** Blocks from the eye: up to there it is seen at all, and up to there all of it. */
    private static final double FAR = 64, NEAR = 24;

    private final LavaTrail trail = new LavaTrail();
    private final LavaWake wake = new LavaWake();
    private double[][] seen;
    private double time = -1, surface;
    private float yaw, yawO;
    private boolean swims;

    static void forgetAll() { ALL.clear(); }

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof KrandalEntity krandal && krandal.level() instanceof ClientLevel level) ALL.computeIfAbsent(krandal, k -> new KrandalWake()).tick(level, krandal);
    }

    private void tick(ClientLevel level, KrandalEntity krandal) {
        yaw = krandal.yBodyRot;
        yawO = krandal.yBodyRotO;
        double far = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(krandal.position());
        swims = far < FAR * FAR && !krandal.isInvisible() && Duets.feet(krandal) == null && lava(level, krandal);
        // seen at last within the tick that has just gone by, or it is out of sight
        if (!swims || seen == null || krandal.tickCount - time > 3) {
            seen = null;
            trail.forget();
            return;
        }
        trail.look(seen, time, surface, krandal.getScale(), far < NEAR * NEAR, new LavaTrail.Does() {
            @Override public void splash(double x, double z, double v, double size, double vx, double vz) { if (open(level, x, z)) wake.splash(level, x, surface, z, v, size, vx, vz); }
            @Override public void wake(double x, double z, double v, double size) { if (open(level, x, z)) wake.wake(level, x, surface, z, v, size); }
        });
    }
    /** Whether it swims in lava, wades in some or is in the air over it, and where the top of that is. */
    private boolean lava(ClientLevel level, KrandalEntity krandal) {
        Medium medium = krandal.medium();
        if (medium == Medium.LAND && !krandal.isInLava()) return false;
        double y = krandal.surfaceY(krandal.blockPosition());
        if (!level.getFluidState(BlockPos.containing(krandal.getX(), y - .05, krandal.getZ())).is(FluidTags.LAVA)) return medium == Medium.AIR && swims;
        surface = y;
        return true;
    }
    /** The lava has its top there as well, and not a shore, a wall or a fall. */
    private boolean open(ClientLevel level, double x, double z) {
        BlockPos over = BlockPos.containing(x, surface + .2, z);
        return level.getFluidState(BlockPos.containing(x, surface - .05, z)).is(FluidTags.LAVA) && level.getFluidState(over).isEmpty() && level.getBlockState(over).getCollisionShape(level, over).isEmpty();
    }

    /** Called once the frame's clip is on the bones. */
    static void drawn(KrandalEntity krandal, float partial, Function<String, GeoBone> bones) {
        KrandalWake own = ALL.get(krandal);
        if (own != null && own.swims) own.see(krandal, partial, bones);
    }
    private void see(KrandalEntity krandal, float partial, Function<String, GeoBone> bones) {
        double now = krandal.tickCount + (double) partial;
        float faces = Mth.rotLerp(partial, krandal.yBodyRotO, krandal.yBodyRot);
        // a frame has it once: not again for its shadow, nor as a page has turned it
        if (now <= time && time - now < 5 || Math.abs(Mth.degreesDifference(faces, Mth.rotLerp(partial, yawO, yaw))) > 25) return;
        double[][] all = new double[LavaTrail.POINTS.length][];
        Vec3 at = krandal.getPosition(partial);
        for (int i = 0; i < all.length; i++) {
            GeoBone bone = bones.apply(LavaTrail.POINTS[i]);
            if (bone == null) continue;
            Vec3 w = joint(bone, faces).scale(krandal.getScale()).add(at);
            all[i] = new double[]{w.x, w.y, w.z};
        }
        seen = all;
        time = now;
    }
    /** Where a joint is from its feet, on one of the drawn size that faces so. */
    static Vec3 joint(GeoBone bone, float faces) {
        Vector3f p = placed(bone).transformPosition(new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ()).div(16));
        return new Vec3(-p.x, p.y, -p.z).yRot(-faces * Mth.DEG_TO_RAD);
    }
    private static Matrix4f placed(GeoBone bone) { return KrandalSeat.bone(bone.getParent() == null ? new Matrix4f() : placed(bone.getParent()), bone); }
}
