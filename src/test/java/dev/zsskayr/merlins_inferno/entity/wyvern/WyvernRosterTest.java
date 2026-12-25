package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class WyvernRosterTest {
    private static final UUID OWNER = new UUID(1, 1), OTHER = new UUID(1, 2), A = new UUID(2, 1), B = new UUID(2, 2), C = new UUID(2, 3);

    private static WyvernRoster.Entry bonded(WyvernRoster roster, UUID id, UUID owner, long idle) {
        var entry = roster.note(id, owner, Level.OVERWORLD, new BlockPos(3600, 70, 0));
        entry.bond = Friendship.BONDED;
        entry.idle = idle;
        return entry;
    }

    @Test void theLastOneOfUseAnswersFirstAndTheForgottenNotAtAll() {
        var roster = new WyvernRoster();
        bonded(roster, A, OWNER, 5000);
        bonded(roster, B, OWNER, 100);
        bonded(roster, C, OWNER, WyvernRoster.FORGOTTEN);
        bonded(roster, new UUID(2, 4), OTHER, 0);
        roster.note(new UUID(2, 5), OWNER, Level.OVERWORLD, BlockPos.ZERO); // not Bonded yet
        assertEquals(java.util.List.of(B, A), roster.answering(OWNER).stream().map(e -> e.id).toList());
        roster.forget(B);
        assertEquals(java.util.List.of(A), roster.answering(OWNER).stream().map(e -> e.id).toList());
    }
    @Test void eachStageOfTheBondGivesMore() {
        var entry = bonded(new WyvernRoster(), A, OWNER, 0);
        String[] gives = {"", "", "near", "near afar", "near afar stays"};
        for (Friendship bond : Friendship.values()) {
            entry.bond = bond;
            assertEquals(gives[bond.ordinal()], ((entry.answers() ? "near" : "") + (entry.hearsAfar() ? " afar" : "") + (entry.mayStay() ? " stays" : "")), bond.name());
        }
        entry.idle = WyvernRoster.FORGOTTEN;
        assertFalse(entry.answers() || entry.hearsAfar() || entry.mayStay());
    }
    @Test void aNoteFromBeforeTheStagesIsStillGood() {
        var roster = new WyvernRoster();
        bonded(roster, A, OWNER, 0);
        bonded(roster, B, OWNER, 0).bond = Friendship.LOYAL;
        var saved = roster.save(new CompoundTag(), null);
        assertEquals(Friendship.LOYAL, WyvernRoster.load(saved, null).of(B).bond);
        for (var each : saved.getList("Wyverns", 10)) {
            var tag = (CompoundTag) each;
            tag.remove("Bond");
            tag.putBoolean("Bonded", tag.getUUID("Id").equals(A));
        }
        var old = WyvernRoster.load(saved, null);
        assertEquals(Friendship.BONDED, old.of(A).bond);
        assertEquals(Friendship.UNEASY, old.of(B).bond);
    }
    @Test void oneSentHomeKeepsGoingAfterTheWorldWasClosed() {
        var roster = new WyvernRoster();
        var entry = bonded(roster, A, OWNER, 0);
        assertFalse(entry.homed());
        entry.home = net.minecraft.core.GlobalPos.of(Level.NETHER, new BlockPos(1, 64, 2));
        assertFalse(entry.homed(), "it cannot go there from here");
        entry.home = net.minecraft.core.GlobalPos.of(Level.OVERWORLD, new BlockPos(0, 64, 0));
        entry.call();
        entry.leave();
        assertTrue(entry.homed() && entry.homeward && !entry.called);
        entry.advance(.5, .5, 600);
        var back = WyvernRoster.load(roster.save(new CompoundTag(), null), null).of(A);
        assertTrue(back.homeward && !back.called);
        assertEquals(entry.home, back.home);
        assertEquals(3000, back.left(.5, .5), 1);
        back.call();
        assertTrue(back.called && !back.homeward);
    }
    @Test void theWayTakesAsLongAsTheFlightWould() {
        var entry = bonded(new WyvernRoster(), A, OWNER, 0);
        entry.call();
        int seconds = 0;
        while (entry.left(0, 0) > 128) {
            entry.advance(0, 0, Measure.PACE);
            assertTrue(++seconds < 1000);
        }
        assertEquals((3600 - 128) / Measure.PACE, seconds, 1.5);
        for (int i = 0; i < 20; i++) entry.advance(0, 0, Measure.PACE);
        assertEquals(0, entry.left(0, 0), 1e-9);
        assertEquals("3.6 km \u00b7 1 min", Measure.told(3600, 3600 / Measure.PACE));
    }
    @Test void itFollowsAnOwnerWhoMovesOn() {
        var entry = bonded(new WyvernRoster(), A, OWNER, 0);
        entry.call();
        double x = 0, before = entry.left(x, 0);
        for (int i = 0; i < 60; i++) entry.advance(x -= 5, 0, Measure.PACE);
        assertEquals(before - 60 * (Measure.PACE - 5), entry.left(x, 0), 1);
    }
    @Test void itCatchesUpWithAnOwnerOnTheWing() {
        var entry = bonded(new WyvernRoster(), A, OWNER, 0);
        entry.call();
        double x = 0;
        int seconds = 0;
        while (entry.left(x, 0) > 128) {
            entry.follow(x -= 35, 0);
            assertTrue(++seconds < 500);
        }
        assertEquals((3600 - 128) / (Measure.PACE - 35), seconds, 6);
    }
    @Test void allOfItIsKeptWithTheWorld() {
        var roster = new WyvernRoster();
        var entry = bonded(roster, A, OWNER, 777);
        entry.name = "Zsolt";
        entry.coat = "gold";
        entry.keeps = true;
        entry.life = .5F;
        entry.call();
        entry.idle = 777;
        entry.advance(0, 0, 600);
        bonded(roster, B, OWNER, 0);
        var back = WyvernRoster.load(roster.save(new CompoundTag(), null), null);
        var kept = back.of(A);
        assertEquals("Zsolt", kept.name);
        assertEquals("gold", kept.coat);
        assertTrue(kept.keeps && kept.bond == Friendship.BONDED && kept.called());
        assertEquals(777, kept.idle);
        assertEquals(new BlockPos(3600, 70, 0), kept.pos);
        assertEquals(entry.left(0, 0), kept.left(0, 0), 1e-9);
        assertFalse(back.of(B).called());
    }
    @Test void anOrderGivenFromAfarWaitsForIt() {
        var roster = new WyvernRoster();
        var entry = bonded(roster, A, OWNER, 0);
        assertNull(entry.order());
        entry.order = Order.STAY;
        entry.call();
        entry.ordered = Order.FOLLOW;
        entry.joins = true;
        bonded(roster, B, OWNER, 0);
        var back = WyvernRoster.load(roster.save(new CompoundTag(), null), null);
        assertEquals(Order.FOLLOW, back.of(A).order());
        assertEquals(Order.STAY, back.of(A).order);
        assertTrue(back.of(A).joins && back.of(A).called());
        assertNull(back.of(B).order());
        back.of(A).call(); // called after that, it comes to be mounted
        assertFalse(back.of(A).joins);
    }
    @Test void oneThatIsNotThereIsGivenUpSoonAndOneStillLoadingLater() {
        var entry = bonded(new WyvernRoster(), A, OWNER, 0);
        entry.call();
        int ticks = 5;
        while (!entry.gone(5, true)) ticks += 5;
        assertEquals(65, ticks);
        entry.call();
        for (ticks = 5; !entry.gone(5, false); ) ticks += 5;
        assertEquals(405, ticks);
    }
    @Test void oneThatIsMissingComesBackAsItWasAndTheOldOneIsNoLongerIt() {
        var roster = new WyvernRoster();
        var entry = bonded(roster, A, OWNER, 0);
        entry.body = new CompoundTag();
        entry.body.putString("id", "merlins_inferno:tempest_wyvern");
        entry.body.putInt("WyvernStamina", 123);
        entry = WyvernRoster.load(roster.save(new CompoundTag(), null), null).of(A);
        var made = entry.remade(5000);
        assertEquals(123, made.getInt("WyvernStamina"));
        assertEquals(A, made.getUUID("UUID"));
        assertTrue(entry.real(0), "until it is back the one out there is still it");
        entry.copy = made.getLong(WyvernRoster.COPY);
        assertFalse(entry.real(0));
        assertTrue(entry.real(entry.copy) && entry.remade(10).getLong(WyvernRoster.COPY) > entry.copy);
        assertFalse(entry.body.contains(WyvernRoster.COPY), "the note itself stays as it was");
    }
    @Test void oneNeverWrittenDownComesBackFromWhatIsKnownOfIt() {
        var entry = bonded(new WyvernRoster(), A, OWNER, 0);
        entry.coat = "burnt_black";
        entry.female = true;
        entry.order = Order.WANDER;
        var made = entry.remade(7);
        assertEquals("merlins_inferno:solstice_wyvern", made.getString("id"));
        assertEquals(OWNER, made.getUUID("Owner"));
        assertTrue(made.getBoolean("WyvernFemale"));
        assertEquals(Order.WANDER.ordinal(), made.getByte("WyvernOrder"));
        var bond = new dev.zsskayr.merlins_inferno.entity.creature.CreatureBond();
        bond.load(made.getCompound("CreatureBond"));
        assertEquals(OWNER, bond.owner());
        assertEquals(Friendship.BONDED, bond.friendship());
    }
    @Test void anotherOwnerStartsANewNote() {
        var roster = new WyvernRoster();
        bonded(roster, A, OWNER, 0).keeps = true;
        assertFalse(roster.note(A, OTHER, Level.OVERWORLD, BlockPos.ZERO).keeps);
        assertTrue(roster.answering(OWNER).isEmpty());
    }
    @Test void oneThatLiesWhereItFellIsStillDownAfterTheWorldWasClosed() {
        var roster = new WyvernRoster();
        bonded(roster, A, OWNER, 0).down = true;
        bonded(roster, B, OWNER, 0);
        var back = WyvernRoster.load(roster.save(new CompoundTag(), null), null);
        assertTrue(back.of(A).down);
        assertFalse(back.of(B).down);
    }
}
