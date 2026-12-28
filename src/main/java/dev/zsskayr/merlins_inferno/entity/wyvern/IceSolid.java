package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** A Boreal's ice as something in the way: nobody walks through it but the Boreal itself and whoever is on it, and one can stand and climb on it. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class IceSolid {
    private static final double EDGE = 1e-7;
    private static final List<BorealSpikes> HERE = new CopyOnWriteArrayList<>(), THERE = new CopyOnWriteArrayList<>();
    private IceSolid() {}
    @SubscribeEvent static void stopped(ServerStoppedEvent event) { HERE.clear(); }
    public static void forget() { THERE.clear(); }

    /** All that stands, on this side. */
    static List<BorealSpikes> all(boolean client) { return client ? THERE : HERE; }

    /** Whether where it goes is worked out here: a player's own way is on their side, and what is ridden goes where its rider's side says. */
    static boolean moves(Entity self) { return !(self instanceof ServerPlayer) && !self.noPhysics && !self.isSpectator() && (!(self instanceof LivingEntity) || self.isControlledByLocalInstance()); }

    /** What is left of a way something goes, with the ice that stands in it. */
    public static Vec3 stopped(Entity self, Vec3 go) {
        List<BorealSpikes> all = all(self.level().isClientSide);
        if (all.isEmpty() || go.lengthSqr() < 1e-12 || !moves(self)) return go;
        AABB body = self.getBoundingBox();
        double step = self.maxUpStep();
        List<AABB> ice = new ArrayList<>();
        for (BorealSpikes one : all) if (one.stops(self)) one.within(body.expandTowards(go).inflate(EDGE, step, EDGE), ice);
        return ice.isEmpty() ? go : stopped(body, go, ice, self.onGround() ? step : go.y < 0 ? -step : 0, there -> self.level().noBlockCollision(self, there));
    }
    /** {@code step}: how high it can step up; below nothing when only once it has come down on something. */
    static Vec3 stopped(AABB body, Vec3 go, List<AABB> ice, double step, Predicate<AABB> free) {
        Vec3 went = clipped(body, go, ice);
        boolean lands = go.y < 0 && went.y > go.y;
        if (step == 0 || step < 0 && !lands || went.x == go.x && went.z == go.z) return went;
        AABB from = lands ? body.move(0, went.y, 0) : body;
        double[] tops = ice.stream().mapToDouble(one -> one.maxY - from.minY).filter(h -> h > EDGE && h <= Math.abs(step)).sorted().distinct().toArray();
        for (double top : tops) {
            Vec3 up = clipped(from, new Vec3(go.x, top, go.z), ice);
            if (up.y < top - EDGE || up.horizontalDistanceSqr() <= went.horizontalDistanceSqr() + 1e-9 || !free.test(from.move(up).deflate(1e-5))) continue;
            return up.add(0, lands ? went.y : 0, 0);
        }
        return went;
    }
    private static Vec3 clipped(AABB body, Vec3 go, List<AABB> ice) {
        double y = go.y, x = go.x, z = go.z;
        for (AABB one : ice) if (over(body.minX, body.maxX, one.minX, one.maxX) && over(body.minZ, body.maxZ, one.minZ, one.maxZ)) y = until(y, body.minY, body.maxY, one.minY, one.maxY);
        AABB there = body.move(0, y, 0);
        for (int turn = 0; turn < 2; turn++) {
            if (turn == 0 == Math.abs(go.x) < Math.abs(go.z)) {
                for (AABB one : ice) if (over(there.minX, there.maxX, one.minX, one.maxX) && over(there.minY, there.maxY, one.minY, one.maxY)) z = until(z, there.minZ, there.maxZ, one.minZ, one.maxZ);
                there = there.move(0, 0, z);
            } else {
                for (AABB one : ice) if (over(there.minZ, there.maxZ, one.minZ, one.maxZ) && over(there.minY, there.maxY, one.minY, one.maxY)) x = until(x, there.minX, there.maxX, one.minX, one.maxX);
                there = there.move(x, 0, 0);
            }
        }
        return new Vec3(x, y, z);
    }
    private static boolean over(double a, double b, double c, double d) { return a < d - EDGE && b > c + EDGE; }
    private static double until(double go, double low, double high, double from, double to) {
        if (go > 0 && from >= high - EDGE) return Math.max(0, Math.min(go, from - high));
        if (go < 0 && to <= low + EDGE) return Math.min(0, Math.max(go, to - low));
        return go;
    }

    /** Whether something stands on it, or hangs on to it. */
    public static boolean under(Entity self) {
        List<BorealSpikes> all = all(self.level().isClientSide);
        if (all.isEmpty()) return false;
        List<AABB> ice = new ArrayList<>();
        AABB feet = self.getBoundingBox().inflate(.0625).expandTowards(0, -.55, 0);
        for (BorealSpikes one : all) if (one.stops(self)) one.within(feet, ice);
        return !ice.isEmpty();
    }
}
