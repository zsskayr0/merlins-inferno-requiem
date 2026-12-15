package dev.zsskayr.merlins_inferno.vessel;

import static dev.zsskayr.merlins_inferno.vessel.VesselLedger.State;
import static dev.zsskayr.merlins_inferno.vessel.VesselLedger.Verdict;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VesselLedgerTest {
    private static final String OVERWORLD = "minecraft:overworld";
    @TempDir Path directory;
    private final UUID creature = UUID.randomUUID(), owner = UUID.randomUUID();

    /** A new server session over the same files: what a restart, or a crash, leaves behind. */
    private VesselLedger session() {
        return new VesselLedger(directory, UUID.randomUUID());
    }

    private static CompoundTag entity(float health) {
        var tag = new CompoundTag();
        tag.putString("id", "merlins_inferno:hyde");
        tag.putFloat("Health", health);
        var unknown = new CompoundTag();
        unknown.putString("Lineage", "fifth generation");
        tag.put("SomethingAddedLater", unknown);
        return tag;
    }

    private UUID store(VesselLedger ledger, long seal) throws IOException {
        return ledger.store(creature, owner, seal, entity(104), 3955, "Morrigan", new CompoundTag(), 100, OVERWORLD);
    }

    private void kept(VesselLedger ledger, long seal, boolean fromDisk, long carries) {
        assertEquals(new VesselLedger.Join(true, carries), ledger.join(creature, seal, fromDisk));
    }

    private void discarded(VesselLedger ledger, long seal, boolean fromDisk) {
        assertFalse(ledger.join(creature, seal, fromDisk).keep());
    }

    private Verdict check(VesselLedger ledger, UUID ticket) throws IOException {
        return ledger.check(ledger.get(creature), ticket, owner);
    }

    private void release(VesselLedger ledger) throws IOException {
        ledger.released(creature, ledger.get(creature).seal() + 1, OVERWORLD, "0, 64, 0");
    }

    private void save(VesselLedger ledger) throws IOException {
        ledger.levelSaved(OVERWORLD);
        ledger.levelSaved(OVERWORLD);
    }

    @Test void everythingTheCreatureSavedSurvivesARestart() throws IOException {
        store(session(), 0);
        var entry = session().get(creature);
        assertEquals(State.STORED, entry.state());
        assertEquals(entity(104), entry.entity());
        assertEquals(3955, entry.dataVersion());
        assertEquals(100, entry.storedAt());
    }

    @Test void oneTicketOpensOnceHoweverManyVesselsCopiedIt() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        assertEquals(Verdict.OK, check(ledger, ticket));
        release(ledger);
        assertEquals(Verdict.HOLLOW, check(ledger, ticket), "a duplicated stack, or the same request twice");
        save(ledger);
        assertEquals(Verdict.HOLLOW, check(session(), ticket));
    }

    @Test void theSameCreatureCannotBeStoredTwice() throws IOException {
        var ledger = session();
        store(ledger, 0);
        assertThrows(IOException.class, () -> store(ledger, 0));
    }

    @Test void anOlderVesselStaysHollowAfterTheCreatureIsStoredAgain() throws IOException {
        var ledger = session();
        UUID first = store(ledger, 0);
        release(ledger);
        UUID second = store(ledger, 1);
        assertEquals(Verdict.HOLLOW, check(ledger, first));
        assertEquals(Verdict.OK, check(ledger, second));
    }

    @Test void onlyTheOwnerOpensIt() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        assertEquals(Verdict.NOT_OWNER, ledger.check(ledger.get(creature), ticket, UUID.randomUUID()));
        assertEquals(Verdict.MISSING, ledger.check(ledger.get(UUID.randomUUID()), ticket, owner));
    }

    @Test void repeatedCyclesKeepOneCurrentIncarnation() throws IOException {
        var ledger = session();
        for (int i = 0; i < 20; i++) {
            UUID ticket = store(ledger, i);
            assertEquals(Verdict.OK, check(ledger, ticket));
            release(ledger);
            kept(ledger, i + 1, false, i + 1);
            discarded(ledger, i, true); // yesterday's chunk
        }
    }

    // Crashes: the ledger is on the disk, the world and the inventories may be older.

    @Test void crashAfterStoringKeepsTheWorldCopyAndEmptiesTheVessel() throws IOException {
        UUID ticket = store(session(), 0);
        var restarted = session();
        kept(restarted, 0, true, 0);
        assertEquals(Verdict.HOLLOW, check(restarted, ticket));
    }

    @Test void releasingBeforeTheOldChunkLoadsDiscardsTheOldCopy() throws IOException {
        UUID ticket = store(session(), 0);
        var restarted = session();
        assertEquals(Verdict.OK, check(restarted, ticket));
        release(restarted);
        discarded(restarted, 0, true);
    }

    @Test void crashBeforeTheReleasedCreatureWasSavedLetsTheVesselOpenAgain() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        release(ledger);
        var restarted = session();
        assertEquals(Verdict.OK_ROLLBACK, check(restarted, ticket));
        release(restarted);
        discarded(restarted, 1, true); // the lost incarnation turns out to be on disk
        kept(restarted, 2, false, 2);
    }

    /** Stored and released, then the server dies before any autosave: the chunk is back to the original creature. */
    @Test void aWholeSessionRolledBackKeepsTheOriginalCreature() throws IOException {
        var ledger = session();
        store(ledger, 0);
        release(ledger);
        var restarted = session();
        kept(restarted, 0, true, 2);
        discarded(restarted, 1, true); // and if the released one had reached the disk too, there is still only one
    }

    @Test void whicheverCopyOfACrashLoadsFirstIsTheOnlyOne() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        release(ledger);
        var restarted = session();
        kept(restarted, 1, true, 1);
        discarded(restarted, 0, true);
        assertEquals(Verdict.HOLLOW, check(restarted, ticket));
    }

    @Test void onceTheWorldIsSavedACopyOfAStoredCreatureLoses() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        save(ledger);
        var restarted = session();
        discarded(restarted, 0, true); // a region file put back from a backup
        assertEquals(Verdict.OK, check(restarted, ticket));
    }

    @Test void aLiveCreatureRebuiltWithoutItsSealIsNotDestroyed() throws IOException {
        var ledger = session();
        store(ledger, 0);
        release(ledger);
        kept(ledger, 0, false, 1);
    }

    @Test void aConfirmedReleaseDoesNotOpenAgainAfterARestart() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        release(ledger);
        ledger.levelSaved("minecraft:the_nether");
        ledger.levelSaved(OVERWORLD);
        assertTrue(ledger.get(creature).unconfirmed(), "one save of its own level is not enough yet");
        ledger.levelSaved(OVERWORLD);
        assertFalse(ledger.get(creature).unconfirmed());
        assertEquals(Verdict.HOLLOW, check(session(), ticket));
    }

    @Test void aCleanStopConfirms() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        release(ledger);
        ledger.confirmAll();
        assertEquals(Verdict.HOLLOW, check(session(), ticket));
    }

    @Test void aSpawnedCopyOfAStoredCreatureIsRefused() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        discarded(ledger, 0, false);
        assertEquals(Verdict.OK, check(ledger, ticket));
    }

    @Test void death() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        release(ledger);
        ledger.died(creature, OVERWORLD);
        assertEquals(Verdict.DEAD, check(ledger, ticket));
        assertEquals(State.DEAD, session().get(creature).state());
        assertEquals(entity(104), ledger.get(creature).entity(), "kept for an administrator");
    }

    @Test void recoveryMakesOldVesselsAndOldCopiesStale() throws IOException {
        var ledger = session();
        UUID old = store(ledger, 0);
        release(ledger);
        save(ledger);
        UUID fresh = ledger.recover(creature);
        assertEquals(Verdict.OK, check(ledger, fresh));
        assertEquals(Verdict.HOLLOW, check(ledger, old));
        discarded(ledger, 1, true);
    }

    @Test void recoveringAStoredCreatureJustMovesTheTicket() throws IOException {
        var ledger = session();
        UUID old = store(ledger, 3);
        UUID fresh = ledger.recover(creature);
        assertEquals(3, ledger.get(creature).seal());
        assertEquals(Verdict.HOLLOW, check(ledger, old));
        assertEquals(Verdict.OK, check(ledger, fresh));
    }

    // Damaged files

    @Test void aDamagedRecordFallsBackToTheOneBeforeItAndIsNeverOverwrittenByIt() throws IOException {
        var ledger = session();
        store(ledger, 0);
        release(ledger);
        Path main = directory.resolve(creature + ".dat");
        Files.write(main, new byte[]{1, 2, 3});
        var restarted = session();
        assertEquals(State.STORED, restarted.get(creature).state());
        // The creature in the world is ahead of the restored record: the record follows it.
        kept(restarted, 1, true, 1);
        assertEquals(State.WORLD, session().get(creature).state());
        assertTrue(Files.exists(directory.resolve(creature + ".corrupt")));
    }

    @Test void anUnreadableRecordIsLeftAloneAndTheWorldCopyIsKept() throws IOException {
        Files.write(directory.resolve(creature + ".dat"), new byte[]{9, 9});
        var ledger = session();
        assertThrows(IOException.class, () -> ledger.get(creature));
        kept(ledger, 0, true, 0);
        assertThrows(IOException.class, () -> store(ledger, 0));
        assertArrayEquals(new byte[]{9, 9}, Files.readAllBytes(directory.resolve(creature + ".dat")));
        assertEquals(1, ledger.creatures().size());
    }

    @Test void aFailedWriteChangesNothing() throws IOException {
        var ledger = session();
        UUID ticket = store(ledger, 0);
        // A directory where the temporary file goes: the disk refusing the write.
        Files.createDirectory(directory.resolve(creature + ".tmp"));
        assertThrows(IOException.class, () -> release(ledger));
        assertEquals(State.STORED, ledger.get(creature).state());
        assertEquals(Verdict.OK, check(ledger, ticket));
    }
}
