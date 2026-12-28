package dev.zsskayr.merlins_inferno.client.scene;

import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.ages.CourserBody;
import dev.zsskayr.merlins_inferno.client.ages.MountAges;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernBody;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernModels;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.CourserBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.WyvernBreed;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import dev.zsskayr.merlins_inferno.network.MountScenePayload;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The scenes of two mounts that this machine knows of. Each is sent a little before it begins; its necks are worked out meanwhile, on a
 * thread of their own, and until they are it is drawn without them.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class Duets {
    private Duets() {}
    /** Ticks after its last frame at which one that nobody ended is forgotten. */
    private static final int LOST = 7200;
    private static final ExecutorService WORK = Executors.newFixedThreadPool(2, does -> {
        Thread own = new Thread(does, "Mount necks");
        own.setDaemon(true);
        own.setPriority(Thread.MIN_PRIORITY);
        return own;
    });

    private static final class Showing {
        final MountScenePayload told;
        final int begins;
        volatile Duet duet;
        volatile boolean over;
        private final LavaWake wake = new LavaWake();
        Showing(MountScenePayload told) {
            this.told = told;
            begins = now - told.elapsed();
        }
        double ahead(CreatureMount mob) { return told.who().get(which(mob.getId())).breed().ahead() * mob.getScale(); }
        /** What they do to the lava they are in. */
        void stirs(ClientLevel level) {
            int frame = now - begins;
            if (over || duet == null || !duet.take.land.lava || frame < 0 || frame >= duet.take.frames) return;
            boolean[] there = new boolean[2];
            for (int i = 0; i < 2; i++) there[i] = level.getEntity(told.who().get(i).entity()) != null;
            wake.tick(level, duet, frame, there);
        }
        int which(int entity) { return told.who().get(0).entity() == entity ? 0 : told.who().get(1).entity() == entity ? 1 : -1; }
    }
    private static final List<Showing> ALL = new ArrayList<>();
    /** Ticks this machine has played, however long it was paused. */
    private static int now;

    static { MountScenePayload.reader = Duets::hear; }

    private static void hear(MountScenePayload told) {
        if (told.over()) {
            ALL.removeIf(one -> one.told.number() == told.number() && ends(one));
            return;
        }
        if (ALL.stream().anyMatch(one -> one.told.number() == told.number())) return;
        // one that is in another by now is no longer in that
        ALL.removeIf(one -> told.who().stream().anyMatch(who -> one.which(who.entity()) >= 0) && ends(one));
        Showing one = new Showing(told);
        ALL.add(one);
        Body[] bodies = told.who().stream().map(who -> body(who.breed(), who.female(), who.days())).toArray(Body[]::new);
        WORK.execute(() -> {
            try {
                Actor[] actors = new Actor[2];
                for (int i = 0; i < 2; i++) actors[i] = new Actor(bodies[i], told.who().get(i).size(), told.who().get(i).breed().length());
                Duet duet = new Duet(Take.unpacked(told.take()), actors[0], actors[1]);
                one.duet = duet;
                if (one.over) duet.ends();
                duet.settle();
            } catch (RuntimeException e) {
                LogUtils.getLogger().error("A scene of two mounts cannot be drawn", e);
                one.over = true;
            }
        });
    }
    private static Body body(Breed breed, boolean female, double days) {
        return breed instanceof WyvernBreed wyvern ? new WyvernBody(WyvernModels.body(wyvern.kind, female, days), wyvern.kind, days) : breed == CourserBreed.COURSER ? CourserBody.of(days, female) : (breed == KrandalBreed.KRANDAL ? MountAges.KRANDAL : MountAges.HYDE).scene(days, female);
    }
    private static boolean ends(Showing one) {
        one.over = true;
        if (one.duet != null) one.duet.ends();
        return true;
    }

    @SubscribeEvent static void tick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        now++;
        ALL.removeIf(one -> one.duet != null && now - one.begins > one.duet.take.frames + (one.duet.take.stays ? LOST : 0) && ends(one) || one.over);
        for (Showing one : ALL) one.stirs(mc.level);
    }
    @SubscribeEvent static void left(ClientPlayerNetworkEvent.LoggingOut event) { ALL.removeIf(Duets::ends); }

    private static Showing of(CreatureMount mob) {
        for (Showing one : ALL) if (!one.over && one.duet != null && now >= one.begins && one.which(mob.getId()) >= 0) return one;
        return null;
    }
    /** Where it is to stand this tick, or null when it is in none. */
    public static Vec3 feet(CreatureMount mob) {
        Showing one = of(mob);
        return one == null ? null : one.duet.take.feet(one.which(mob.getId()), now - one.begins, one.ahead(mob), mob.getBbWidth() / 2);
    }
    public static float yaw(CreatureMount mob) {
        Showing one = of(mob);
        return one == null ? mob.getYRot() : Vec.toGameYaw(Vec.wrap(one.duet.take.number(one.which(mob.getId()), Take.H, now - one.begins)));
    }

    /** One of them as it is to be drawn now. */
    public record Part(Duet duet, int which, double frame, double ahead, Take.Moment at) {
        public Body body() { return duet.who[which].of; }
        /** How its joints are, not to be written to. {@code wear}: puts a face on it, or null. */
        public double[][] pose(Consumer<double[][]> wear) { return duet.pose(which, at, frame, wear); }
        /** The face it makes: the one that has come over the others by half. */
        public String face() {
            String out = "tame";
            for (var one : at.faces) if (one.share() >= .5) out = one.what();
            return out;
        }
        /** The move that has come over the others by half. */
        public String move() { return duet.take.move(which, (int) frame); }
        public boolean shut() { return shut(face()); }
        private static boolean shut(String face) { return face.equals("closed") || face.equals("howl"); }
        /** Its right eye or its left one. */
        public boolean shut(boolean right) {
            String face = face();
            return shut(face) || face.equals(right ? "one_right" : "one_left");
        }
        /** Where the point it turns about is, in the world. */
        public Vec3 feet() {
            double h = at.heading();
            return new Vec3(duet.take.land.x + at.x() - Math.sin(h) * ahead, duet.take.land.y + at.y(), duet.take.land.z + at.z() - Math.cos(h) * ahead);
        }
    }
    public static Part part(CreatureMount mob, float partial) {
        Showing one = of(mob);
        if (one == null) return null;
        int which = one.which(mob.getId());
        double frame = Math.max(0, now - one.begins - 1 + partial);
        return new Part(one.duet, which, frame, one.ahead(mob), one.duet.take.at(which, frame));
    }
}
