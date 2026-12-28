package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.TripClock;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBreath;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney.Stage;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.network.PartyPayload;
import dev.zsskayr.merlins_inferno.network.WyvernTripPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Royal Cruise: the wyvern under this player on its way to a place by itself. It holds the reins in the rider's stead
 * (WyvernPilot asks it instead of the keys and the view), rests when it has to and goes on, until it is there or a key
 * takes them back. The place itself stays marked whoever is flying, as on any navigator: how far, and how long at the pace
 * it is going, until it is reached or taken off.
 */
public final class WyvernTrip {
    /** Below this share of its life it keeps high and does not come down. */
    private static final float HURT = .3F;
    /** Breath under which it is not driven on, that from which it is again, and ticks its ribbon stays out once it is down. */
    private static final double SPARE = .15, AGAIN = .3;
    private static final int LINGER = 80;
    /** Blocks a second nearer under which it is not getting anywhere. */
    private static final double SLOW = 1.5;
    /** Leaps that got it nowhere before it gives up. */
    private static final int TRIES = 3;

    /** How far round it those who follow its rider are counted in, and the breath under which they are not driven on, and that from which they are again. */
    private static final double PARTY = 220, WEARY = .3, FRESH = .45;

    private static WyvernTrip now;

    /** The place that is marked, and how far it was and is. */
    private static TripPlace aim;
    private static double whole, away;
    /** How long it still takes, whose way that is, and whether it has gone all of it by itself. */
    private static TripClock clock;
    private static UUID clocked;
    private static boolean alone;
    /** What each of them made of its last trips, as a share of what it should have: the best there is to tell of the next. */
    private static final Map<UUID, Double> MADE = new HashMap<>();
    private static int reached = -1;

    private final WyvernEntity mob;
    private TripPlace place;
    private final Level level;
    private final FlightJourney way;
    private double left, best;
    private int tries, done = -1, hurt;
    private boolean hurried, flown, resting, blown, weary, sought;
    private float flash;

    private WyvernTrip(WyvernEntity mob, TripPlace place) {
        this.mob = mob;
        this.place = place;
        level = mob.level();
        left = best = place.far(mob.getX(), mob.getZ());
        way = new FlightJourney(place.x(), place.z(), WyvernEntity.height(mob.habits()), WyvernEntity.lands(mob.habits()), new Below(level));
        resting = !mob.flying() && breath() < .3;
    }

    /** The land as this machine has it: the chunks it was sent, from above. */
    private static final class Below implements FlightJourney.Land {
        private final Level level;
        private LevelChunk last;
        Below(Level level) { this.level = level; }

        private LevelChunk chunk(int x, int z) {
            int cx = x >> 4, cz = z >> 4;
            if (last != null && last.getPos().x == cx && last.getPos().z == cz) return last;
            return last = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk && !chunk.isEmpty() ? chunk : null;
        }
        @Override public double top(double x, double z) {
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            LevelChunk chunk = chunk(bx, bz);
            if (chunk == null) return Double.NaN;
            int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx & 15, bz & 15) + 1;
            return top <= level.getMinBuildHeight() ? Double.NEGATIVE_INFINITY : top;
        }
        @Override public boolean bears(double x, double z) {
            double top = top(x, z);
            if (Double.isNaN(top) || Double.isInfinite(top)) return false;
            BlockPos at = BlockPos.containing(x, top - .5, z);
            var state = level.getBlockState(at);
            return state.getFluidState().isEmpty() && !state.is(BlockTags.LEAVES) && !state.getCollisionShape(level, at).isEmpty();
        }
    }

    // ---- for the profile

    /** The place that is marked, or null. */
    public static TripPlace marked() { return aim; }
    /** Marks a place, or none with null. */
    public static void mark(Entity mob, TripPlace place) {
        aim = place;
        reached = -1;
        clock = null;
        // of one in another dimension the way is only counted from there
        whole = away = place != null && place.dimension().equals(mob.level().dimension()) ? place.far(mob.getX(), mob.getZ()) : 0;
    }
    /** It has been to the marked place. */
    static void there() {
        if (clock != null && alone && clock.made() > 0) MADE.merge(clocked, clock.made(), (was, made) -> (was + made) / 2);
        WyvernGoTo.drop(aim);
        aim = null;
    }
    /** The marked place goes by another key from now on: it has been written down. */
    public static void known(TripPlace as) {
        aim = as;
        if (now != null) now.place = as;
        HydeTrip.known(as);
    }
    /** Sends the mount this player rides on its way; a wyvern takes off by itself. */
    public static void start(CreatureMount mob, TripPlace place) {
        if (aim == null || !aim.key().equals(place.key()) || reached >= 0) mark(mob, place);
        clock = null;
        alone = true;
        if (WyvernGoTo.runs(mob)) HydeTrip.start(mob, place);
        else if (mob instanceof WyvernEntity wyvern) now = new WyvernTrip(wyvern, place);
    }
    /** Where it is bound for, or null when it is not on a trip. */
    public static TripPlace bound(Entity mob) { return now != null && now.mob == mob && now.done < 0 ? now.place : HydeTrip.bound(mob); }
    public static void cancel() {
        if (now != null && now.done < 0) now.end();
        HydeTrip.cancel();
    }
    /** The reins are back; a place it was already at is no longer ahead. */
    private void end() {
        if (way.stage() == Stage.CIRCLE || way.stage() == Stage.LAND && !way.resting()) there();
        now = null;
    }

    /** Out of the saddle: the place stays marked for the next time. */
    static void leave() {
        now = null;
        told = false;
        // the way of one that goes on foot is still being counted
        if (Minecraft.getInstance().player == null || !WyvernGoTo.runs(Minecraft.getInstance().player.getVehicle())) clock = null;
        common = Double.MAX_VALUE;
        KNOWN.clear();
    }
    /** Out of the world. */
    public static void forget() {
        leave();
        HydeTrip.leave();
        clock = null;
        MADE.clear();
        aim = null;
        MapPlaces.forget();
        WyvernGoTo.forget();
    }

    // ---- once a tick

    /** Whether the server knows it to be on a trip. */
    private static boolean told;
    static boolean under(WyvernEntity mob) { return bound(mob) != null; }

    /** Whether it has to leave the ground now. Ends the trip when the reins are taken, or when it can no longer be made. */
    static boolean tick(Minecraft mc, WyvernEntity mob, boolean taken) {
        if (under(mob) != told) PacketDistributor.sendToServer(WyvernTripPayload.travels(mob, told = !told));
        follow(mob);
        if (mob.tickCount % 5 == 0) common = mc.player == null ? Double.MAX_VALUE : Band.of(mob, mc.player, true).cruise;
        if (now == null) return false;
        if (now.mob != mob || now.level != mob.level() || !mob.isAlive() || !mob.mayTravel()) {
            now = null;
            return false;
        }
        return now.tick(mc, taken);
    }
    /** Keeps count of the way to the marked place while its rider is taking it there. */
    static void follow(CreatureMount mob) {
        if (aim == null || !aim.dimension().equals(mob.level().dimension())) return;
        away = aim.far(mob.getX(), mob.getZ());
        whole = Math.max(whole, away);
        count(mob);
        if (now != null || HydeTrip.on()) return;
        if (reached < 0 && away < ring(mob)) reached = 0;
        if (reached >= 0 && ++reached > LINGER) {
            there();
            mark(mob, null);
        }
    }
    /** From so far off it comes down where it is to land, and the seconds that takes. */
    private static final double DOWN_FROM = 100, DOWN = 14;
    private static final double TICK = .05;
    /** What is left of its speed over the ground, with all its ups and downs. */
    private static final double LEVEL = .95;
    private static void count(CreatureMount mob) {
        if (clock == null || !mob.getUUID().equals(clocked)) {
            clock = new TripClock(MADE.getOrDefault(mob.getUUID(), 1.0));
            clocked = mob.getUUID();
        }
        boolean trip = now != null || HydeTrip.on();
        if (trip && (bound(mob) == null || now != null && now.way.stage() == Stage.CIRCLE)) return; // it is there
        if (now != null && now.way.stage() == Stage.LAND && !now.way.resting()) {
            clock.lands(DOWN, TICK);
            return;
        }
        boolean lands = now != null && lands(mob);
        double rest = Math.max(0, away - (lands ? DOWN_FROM : ring(mob))), usual = should(mob, false), lasts = now != null ? now.driven() : HydeTrip.driven();
        double goes = lasts > 0 ? should(mob, true) : usual;
        clock.tick(away, rest, lands ? DOWN : 0, goes, TripClock.hurried(goes, usual, lasts, rest), TICK);
        if (trip) return;
        alone = false;
        clock.led(goes);
    }
    /** Seconds its breath lasts yet, hurried on; 0 when it is not. */
    private double driven() { return hurried ? Math.max(0, breath() - SPARE) * mob.tuned().stamina() / mob.tuned().thirst().racing() : 0; }
    private static boolean lands(CreatureMount mob) { return mob instanceof WyvernEntity wyvern && WyvernEntity.lands(wyvern.habits()); }
    /** Seconds it still takes to the marked place. */
    static double time() { return clock == null ? 0 : clock.left(); }
    /** What this one should make of its way, blocks a second, by what it is and how high it is sent; {@code hurried}: driven on for as long as its breath lasts. */
    private static double should(CreatureMount mob, boolean hurried) {
        if (!(mob instanceof WyvernEntity wyvern)) return HydeTrip.pace(mob, hurried);
        double height = WyvernEntity.height(wyvern.habits()), seen = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
        return hurried ? LEVEL * Math.min(Math.min(wyvern.tuned().sprint(), FlightJourney.most(height, seen)), common * .95) : pace(wyvern.tuned(), height, seen, common);
    }
    /** It cruises until it has to glide for its breath, and near the ground or with others no faster than it may. */
    static double pace(FlightSpecies kind, double height, double seen, double common) {
        double cruise = Math.min(Math.min(kind.cruise(), FlightJourney.most(height, seen)), common * .95), spent = (FlightBreath.PLENTY - FlightBreath.LOW) * kind.stamina();
        double flies = spent / kind.thirst().cruising(), glides = spent / WyvernTuning.GLIDE_REST;
        return LEVEL * (cruise * flies + Math.min(cruise, kind.glide()) * glides) / (flies + glides);
    }
    /** Seconds a trip that long would take this one. */
    public static double takes(CreatureMount mob, double far) {
        boolean lands = lands(mob);
        return Math.max(1, Math.max(0, far - (lands ? DOWN_FROM : ring(mob))) / Math.max(1, should(mob, false) * MADE.getOrDefault(mob.getUUID(), 1.0)) + (lands ? DOWN : 0));
    }
    private boolean tick(Minecraft mc, boolean taken) {
        if (mob.hurtTime > hurt) flash = 1;
        hurt = mob.hurtTime;
        flash = Math.max(0, flash - .06F);
        boolean flying = WyvernPilot.flying(mob);
        if (done >= 0) {
            if (++done > LINGER || flying) {
                now = null;
                there();
            }
            return false;
        }
        if (taken) {
            end();
            return false;
        }
        way.height(WyvernEntity.height(mob.habits()));
        way.landing(WyvernEntity.lands(mob.habits()));
        if (mob.tickCount % 5 == 0) party(mc.player);
        way.wounded(mob.getHealth() < mob.getMaxHealth() * HURT);
        left = place.far(mob.getX(), mob.getZ());
        if (flying) {
            flown = true;
            if (way.nowhere() && !sought) mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.wyvern.trip_no_room"), true);
            sought = way.nowhere();
            return false;
        }
        if (flown) {
            // down again: there, or for its breath, or because something brought it down
            flown = false;
            if (way.stage() == Stage.LAND && !way.resting()) {
                done = 0;
                return false;
            }
            resting = way.resting() || breath() < .3;
            tries = left < best - 30 ? 0 : tries;
            best = Math.min(best, left);
        }
        if (resting && breath() < FlightJourney.RESTED) return false;
        resting = false;
        if (mob.tickCount % 10 != 0) return false;
        if (++tries > TRIES) {
            now = null;
            mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.wyvern.trip_over"), true);
            return false;
        }
        way.again();
        return true;
    }
    /** Its pace and its bends are for all who come along. */
    private void party(Player rider) {
        Band band = Band.of(mob, rider, false);
        weary = band.breath < (weary ? FRESH : WEARY);
        if (band.cruise < Double.MAX_VALUE) way.with(band.cruise, band.sprint, band.strung, band.great);
        else way.alone();
    }
    /** One of those who come along, as it was last seen. */
    record Mate(FlightSpecies kind, boolean flying, double far, double breath) {}
    private static final Map<UUID, Mate> KNOWN = new HashMap<>();
    /** Blocks behind at which it loses sight of them, as WyvernBehaviour has it. */
    private static final double LOST = 640;
    /**
     * Those who follow the same player, whatever their kind and their own gifts: what the slowest of them cruises at and can be driven
     * to, how far the last one is, the least breath among them, and the one that is slowest to gather way, if there is such a one.
     */
    record Band(double cruise, double sprint, double strung, double breath, FlightSpecies great) {
        static Band of(Entity mob, Player rider, boolean aloft) {
            var seen = new java.util.HashSet<UUID>();
            for (WyvernEntity other : mob.level().getEntitiesOfClass(WyvernEntity.class, mob.getBoundingBox().inflate(PARTY), other -> other != mob && other.isAlive())) {
                seen.add(other.getUUID());
                if (!other.ridden() && other.activeOrder() == Order.FOLLOW && other.friendship().ordinal() >= Friendship.FRIENDS.ordinal() && other.isOwnedBy(rider))
                    KNOWN.put(other.getUUID(), new Mate(other.tuned(), other.flying(), other.distanceTo(mob), other.mountStamina() / (double) Math.max(1, other.mountMaxStamina())));
                else KNOWN.remove(other.getUUID());
            }
            // one too far behind to be seen is still on its way after them, as long as the server tells of it
            KNOWN.entrySet().removeIf(known -> {
                if (seen.contains(known.getKey())) return false;
                for (var told : PartyPayload.received) if (told.id().equals(known.getKey()) && told.order() == Order.FOLLOW && told.distance() < LOST) {
                    known.setValue(new Mate(known.getValue().kind, known.getValue().flying, told.distance(), known.getValue().breath));
                    return false;
                }
                return true;
            });
            return of(KNOWN.values(), aloft);
        }
        static Band of(Iterable<Mate> mates, boolean aloft) {
            double cruise = Double.MAX_VALUE, sprint = Double.MAX_VALUE, strung = 0, least = 1;
            FlightSpecies great = null;
            int flying = 0;
            for (Mate mate : mates) if (mate.flying || !aloft) {
                cruise = Math.min(cruise, mate.kind.cruise());
                sprint = Math.min(sprint, mate.kind.driven(1));
                if (mate.kind.bulk() != null && (great == null || mate.kind.driven(1) < great.driven(1))) great = mate.kind;
                if (mate.flying) {
                    strung = Math.max(strung, mate.far);
                    flying++;
                }
                least = Math.min(least, mate.breath);
            }
            // whoever has their place in the rows behind is not left behind
            return new Band(cruise, sprint, Math.max(0, strung - dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightEscort.rows(flying)), least, great);
        }
    }
    /** What all who fly along can cruise at, for a rider who flies it by hand; driven on, each goes as fast as it goes. */
    private static double common = Double.MAX_VALUE;
    static double common() { return common; }
    /** The same for one on wings of their own; a little under it, for them to have some to spare. Blocks a second. */
    public static double along(Player flier) { return Band.of(flier, flier, true).cruise * .95; }
    private double breath() { return mob.mountStamina() / (double) Math.max(1, mob.mountMaxStamina()); }

    // ---- once a frame

    /** Whether Space, held, may hurry it: not with the last of its breath, nor of theirs who come along. */
    static boolean hurries(FlightSim sim) {
        now.blown = sim.stamina < sim.capacity * (now.blown ? AGAIN : SPARE);
        return !now.blown && !now.weary;
    }
    static FlightJourney.Reins steer(FlightSim sim, boolean hurry, double dt) {
        sim.most = now.way.most();
        now.hurried = hurry;
        return now.way.steer(sim, hurry, dt);
    }

    // ---- for the HUD

    /** What the ribbon says; kept while it goes back in. */
    public record Sign(String name, String told, boolean there, float flash) {}
    private static Sign sign = new Sign("", "", false, 0);
    public static Sign sign() { return sign; }
    static void say(Sign as) { sign = as; }
    /** How near a place one is there: a wyvern goes round it. */
    private static double ring(Entity mount) { return WyvernGoTo.runs(mount) ? HydeTrip.RING : FlightJourney.RING; }
    /** How much of the way is behind it, or -1 with no trip. */
    public static float progress(Entity mount) {
        float afoot = HydeTrip.progress(mount, whole);
        if (afoot >= 0) return afoot;
        WyvernTrip t = now;
        if (t == null || t.mob != mount) return ahead(mount);
        boolean there = t.done >= 0 || t.way.stage() == Stage.CIRCLE;
        double ring = FlightJourney.RING, rest = Math.max(0, t.left - ring);
        sign = new Sign(t.place.name(), there ? Component.translatable("gui.merlins_inferno.mount_hud.arrived").getString()
                : t.resting ? Component.translatable("gui.merlins_inferno.mount_hud.resting").getString()
                : TripPlace.told(t.left, time()), there, t.flash);
        return there ? 1 : (float) Math.clamp(1 - rest / Math.max(1, whole - ring), 0, .99);
    }
    /** The same with the rider leading it: the time is left out while it comes no nearer. */
    private static float ahead(Entity mount) {
        if (aim == null || !(mount instanceof WyvernEntity || WyvernGoTo.runs(mount)) || !aim.dimension().equals(mount.level().dimension())) return -1;
        double ring = ring(mount), rest = Math.max(0, away - ring);
        boolean there = reached >= 0;
        sign = new Sign(aim.name(), there ? Component.translatable("gui.merlins_inferno.mount_hud.arrived").getString()
                : clock == null || clock.nears() < SLOW ? TripPlace.distance(away) : TripPlace.told(away, time()), there, 0);
        return there ? 1 : (float) Math.clamp(1 - rest / Math.max(1, whole - ring), 0, .99);
    }
}
