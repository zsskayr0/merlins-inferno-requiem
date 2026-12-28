package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.nest.StrayEgg;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Something one of a nest goes out for and brings back in its jaws: an animal for its bed, or an egg that was taken from there. */
final class NestErrand {
    /** Ticks it is after one thing at most, and walks up to it or to where that is to lie; how often it comes down for nothing before it lets it be. */
    private static final int KEEPS_ON = 1200, WALKS = 400, SETTLES = 160, TRIES = 3;
    /** Ticks after which it comes down on its feet beside a thing it does not get at out of the air. */
    static final int LANDS = 300;
    /** The same for ticks on its way down: something is in its way there. */
    static final int HELD = 30;
    /** Ticks into bending down at which its jaws are at the ground, and blocks it runs to it instead of flying. */
    private static final int BENDS = 12;
    private static final double RUNS = 22, LEVEL = 5;

    private final WyvernEntity mob;
    private final NestWatch watch;
    private LivingEntity game;
    private Quarry quarry;
    private StrayEgg egg;
    private boolean brings;
    private int at, walked, held, bends = -1;

    NestErrand(WyvernEntity mob, NestWatch watch) {
        this.mob = mob;
        this.watch = watch;
    }

    void hunts(LivingEntity game) {
        begins();
        this.game = game;
    }
    void fetches(Quarry quarry) {
        begins();
        this.quarry = quarry;
    }
    void fetches(StrayEgg egg) {
        begins();
        this.egg = egg;
    }
    private void begins() {
        lets();
        at = walked = held = 0;
        bends = -1;
        watch.swoop().anew();
    }
    boolean on() { return game != null || quarry != null || egg != null; }
    boolean brings() { return brings; }
    /** It has come down on it for long enough: it goes and stands beside it. */
    boolean lands() { return at > LANDS || held > HELD; }
    /** It is coming down on it out of the air. */
    void comesDown() { held++; }
    boolean carries(Quarry one) { return brings && quarry == one; }
    boolean saves(StrayEgg one) { return egg == one; }
    /** What it goes for, but for an egg. */
    UUID after() { return game != null ? game.getUUID() : quarry != null ? quarry.getUUID() : null; }
    /** It has an egg to see to, which comes before any fight. */
    boolean minds() { return egg != null; }

    /** Where it is bound for: that thing, or the place for it. */
    Vec3 place() {
        if (!brings) return game != null ? game.position() : quarry != null ? quarry.position() : egg.seen();
        return egg != null ? egg.from.getBottomCenter() : watch.table();
    }
    Vec3 going() { return game == null || brings ? Vec3.ZERO : game.getDeltaMovement().multiply(20, 0, 20); }

    void tick() {
        if (!on()) return;
        at++;
        if (watch.swoop().climbs()) held = 0;
        if (brings) {
            if (egg == null && !quarry.isAlive()) over();
            else if (at > 2 * KEEPS_ON) lets(); // there is no getting home with it
            return;
        }
        boolean gone = game != null ? !game.isAlive() || game.isRemoved() : quarry != null ? !quarry.lies() : !egg.free();
        if (gone || at > KEEPS_ON || watch.swoop().misses() > TRIES) {
            if (!gone && egg != null) egg.leave(mob.level().getGameTime() + 2400);
            else if (!gone) watch.refuses(after());
            over();
        }
    }
    private void over() {
        game = null;
        quarry = null;
        egg = null;
        brings = false;
        watch.swoop().off();
    }
    /** Whatever it was at is over, and what it has it lets fall. */
    void lets() {
        if (brings && quarry != null && quarry.isAlive()) quarry.letGo(mob.teeth());
        if (brings && egg != null && mob.level() instanceof ServerLevel level) {
            egg.falls(level, mob.teeth());
            mob.holds(ItemStack.EMPTY);
        }
        over();
    }
    /** Its jaws close there. True when they are for that alone, whether or not they have it now. */
    boolean takes(Vec3 jaws, double near) {
        if (!on() || brings) return false;
        double off = game != null ? Math.sqrt(game.getBoundingBox().distanceToSqr(jaws)) : quarry != null ? Math.sqrt(quarry.getBoundingBox().distanceToSqr(jaws)) : egg.seen().distanceTo(jaws);
        if (off < near && FlightRoom.open(mob.level(), mob, mob.core(), mob.core().add(place().add(0, .6, 0).subtract(mob.core()).scale(.85)))) has(); // not through a wall
        return true;
    }
    private void has() {
        if (egg != null) {
            if (!egg.takesUp((ServerLevel) mob.level())) {
                over();
                return;
            }
            mob.holds(egg.stack());
        } else if (game != null) {
            quarry = Quarry.take(mob, game);
            game = null;
            if (quarry == null) {
                over();
                return;
            }
        } else quarry.taken(mob);
        brings = true;
        walked = 0;
        watch.swoop().off();
    }

    /** On its feet; null where it has to go by the air. */
    Step step() {
        WyvernOnFoot ground = mob.ground();
        Vec3 to = place();
        double yaw = ground.bearing(to), away = Roaming.apart(mob.position(), to), size = mob.getScale(), off = Math.abs(Vec.wrap(yaw - ground.yaw));
        if (!brings) {
            if (away < 4.4 * size && Math.abs(to.y - mob.getY()) < LEVEL) {
                if (off > .5) return Step.face(yaw);
                ground.act("bite"); // and as they close it has it
                return Step.face(yaw);
            }
            boolean walks = away < RUNS && Math.abs(to.y - mob.getY()) < LEVEL || watch.under(to);
            return walks && ++walked < WALKS || !mob.canTakeWing() ? mob.goes(to, away > 8 ? WyvernTuning.RUN * .7 : WyvernTuning.WALK * 1.3) : null;
        }
        if (bends >= 0) {
            if (++bends < BENDS) return Step.stand(ground.yaw);
            lays();
            return Step.stand(ground.yaw);
        }
        if (!watch.beside(to)) return mob.canTakeWing() ? null : Step.stand(ground.yaw);
        double reach = (mob.kind().neckAhead() + mob.kind().reach()) * size;
        walked++;
        if (away > reach + .8 && walked < SETTLES) return mob.goes(to, WyvernTuning.WALK);
        if (off > .25 && walked < SETTLES + 40) return Step.face(yaw);
        if (ground.bends() || walked > SETTLES + 80) bends = 0;
        return Step.face(yaw);
    }
    private void lays() {
        if (egg != null) {
            egg.setsDown((ServerLevel) mob.level());
            mob.holds(ItemStack.EMPTY);
            mob.voice().say(WyvernVoice.TRILL);
        } else {
            Vec3 teeth = mob.teeth();
            quarry.letGo(new Vec3(teeth.x, Math.min(teeth.y, mob.getY() + .7), teeth.z));
            watch.serves(quarry);
        }
        over();
    }

    /** What it has of an egg goes with it where it is put away, and nothing else. */
    void save(CompoundTag tag) { if (brings && egg != null) tag.put("WyvernEgg", egg.save()); }
}
