package dev.zsskayr.merlins_inferno.vessel;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/**
 * The authority on every creature that has ever been in a Soul Vessel: one file per creature, written atomically the
 * moment something changes, independent of the autosave. Knows nothing about entities or items, so every crash and
 * duplication case can be tested without a game.
 *
 * <p>Two tokens keep a creature single. The <b>ticket</b> is what a filled vessel carries: it opens the record once. The
 * <b>seal</b> is what a creature in the world carries: it goes up every time the creature is materialised, so an older
 * copy that resurfaces (a chunk that missed its save, a restored region file) is recognised as stale.
 *
 * <p>Server thread only.
 */
public final class VesselLedger {
    public enum State { STORED, WORLD, DEAD }
    public enum Verdict {
        /** Release it. */
        OK,
        /** Release it: the world was lost in a crash before the last materialisation was saved. */
        OK_ROLLBACK,
        /** This vessel's ticket no longer opens anything: a copy, or one already used. */
        HOLLOW,
        DEAD,
        NOT_OWNER,
        /** No record at all. The vessel is left untouched: the file may be restored from a backup. */
        MISSING
    }
    /** What to do with a creature that is entering a level, and the seal it has to carry if it stays. */
    public record Join(boolean keep, long seal) {
        static final Join DISCARD = new Join(false, 0);
    }

    public static final int FORMAT = 1;
    /** Saves of its level a materialised creature has to live through before its vessel is dead for good. */
    private static final int CONFIRMING_SAVES = 2;

    /** A record. Unknown keys are carried along untouched. */
    public static final class Entry {
        private final CompoundTag tag;
        private Entry(CompoundTag tag) { this.tag = tag; }
        public UUID creature() { return tag.getUUID("Creature"); }
        public UUID owner() { return tag.getUUID("Owner"); }
        public State state() { return State.valueOf(tag.getString("State")); }
        public long seal() { return tag.getLong("Seal"); }
        public UUID ticket() { return tag.hasUUID("Ticket") ? tag.getUUID("Ticket") : null; }
        public boolean unconfirmed() { return tag.getBoolean("Unconfirmed"); }
        public CompoundTag entity() { return tag.getCompound("Entity").copy(); }
        public int dataVersion() { return tag.getInt("DataVersion"); }
        public long storedAt() { return tag.getLong("StoredAt"); }
        /** Free text for the administrator: species, name and where it was last materialised. */
        public String label() { return tag.getString("Label"); }
        public String place() { return tag.getString("Place"); }
        /** What the vessel showed when it was filled, so a recovered one looks the same. */
        public CompoundTag summary() { return tag.getCompound("Summary").copy(); }
    }

    private final Path directory;
    private final UUID session;
    private final Map<UUID, Entry> cache = new HashMap<>();
    /** Stored, materialised or dead during this session and not yet confirmed: saves of the level seen so far. */
    private final Map<UUID, Integer> pending = new HashMap<>();

    public VesselLedger(Path directory, UUID session) {
        this.directory = directory;
        this.session = session;
    }

    // Reading

    /** Null when the creature has no record. Throws when there is one that cannot be read. */
    public Entry get(UUID creature) throws IOException {
        Entry cached = cache.get(creature);
        if (cached != null) return new Entry(cached.tag.copy());
        Path main = file(creature), backup = backup(creature);
        if (!Files.exists(main) && !Files.exists(backup)) return null;
        Entry entry;
        try {
            entry = read(main, creature);
        } catch (IOException broken) {
            if (!Files.exists(backup)) throw broken;
            entry = read(backup, creature);
        }
        cache.put(creature, entry);
        return new Entry(entry.tag.copy());
    }

    /** Every creature with a file, readable or not. */
    public List<UUID> creatures() throws IOException {
        List<UUID> found = new ArrayList<>();
        if (!Files.isDirectory(directory)) return found;
        try (var files = Files.newDirectoryStream(directory, "*.{dat,bak}")) {
            for (Path path : files) {
                String name = path.getFileName().toString();
                try {
                    UUID id = UUID.fromString(name.substring(0, name.length() - 4));
                    if (!found.contains(id)) found.add(id);
                } catch (IllegalArgumentException notOurs) {
                    // Someone else's file in our folder.
                }
            }
        }
        return found;
    }

    private static Entry read(Path path, UUID creature) throws IOException {
        CompoundTag tag;
        try {
            tag = NbtIo.readCompressed(new ByteArrayInputStream(Files.readAllBytes(path)), NbtAccounter.unlimitedHeap());
        } catch (RuntimeException broken) {
            throw new IOException("Unreadable Soul Vessel record " + path, broken);
        }
        if (tag.getInt("Format") > FORMAT) throw new IOException("Soul Vessel record from a newer version: " + path);
        if (!tag.hasUUID("Creature") || !tag.getUUID("Creature").equals(creature) || !tag.hasUUID("Owner")
                || !tag.contains("Entity", Tag.TAG_COMPOUND)) {
            throw new IOException("Incomplete Soul Vessel record " + path);
        }
        try { State.valueOf(tag.getString("State")); }
        catch (IllegalArgumentException unknown) { throw new IOException("Unknown state in " + path, unknown); }
        return new Entry(tag);
    }

    // Operations. Each one is durable on return, or has thrown and changed nothing.

    /**
     * A creature goes into a vessel.
     *
     * @return the ticket for the vessel
     * @throws IOException when the record cannot be written, or the creature may not be stored
     */
    public UUID store(UUID creature, UUID owner, long entitySeal, CompoundTag entity, int dataVersion,
                      String label, CompoundTag summary, long gameTime, String dimension) throws IOException {
        Entry old = get(creature);
        if (old != null && old.state() == State.STORED) throw new IOException("Creature is already stored: " + creature);
        if (old != null && entitySeal < old.seal()) throw new IOException("Stale copy of a creature: " + creature);
        CompoundTag tag = old == null ? new CompoundTag() : old.tag.copy();
        tag.putInt("Format", FORMAT);
        tag.putUUID("Creature", creature);
        tag.putUUID("Owner", owner);
        tag.putString("State", State.STORED.name());
        tag.putLong("Seal", old == null ? entitySeal : Math.max(entitySeal, old.seal()));
        UUID ticket = UUID.randomUUID();
        tag.putUUID("Ticket", ticket);
        tag.put("Entity", entity.copy());
        tag.putInt("DataVersion", dataVersion);
        tag.putString("Label", label);
        tag.put("Summary", summary.copy());
        tag.putLong("StoredAt", gameTime);
        unsaved(tag, dimension);
        write(new Entry(tag));
        pending.put(creature, 0);
        return ticket;
    }

    /** May this vessel open this record, for this player. */
    public Verdict check(Entry entry, UUID ticket, UUID player) {
        if (entry == null) return Verdict.MISSING;
        if (!entry.owner().equals(player)) return Verdict.NOT_OWNER;
        if (entry.state() == State.DEAD) return Verdict.DEAD;
        if (ticket == null || !ticket.equals(entry.ticket())) return Verdict.HOLLOW;
        if (entry.state() == State.STORED) return Verdict.OK;
        return lost(entry) ? Verdict.OK_ROLLBACK : Verdict.HOLLOW;
    }

    /**
     * Whether the last change was never seen reaching the world: it comes from a session that ended without saving,
     * so the chunks may still show how things were before it.
     */
    public boolean lost(Entry entry) {
        return entry.unconfirmed() && !(entry.tag.hasUUID("Session") && session.equals(entry.tag.getUUID("Session")));
    }

    private void unsaved(CompoundTag tag, String dimension) {
        tag.putBoolean("Unconfirmed", true);
        tag.putUUID("Session", session);
        tag.putString("Dimension", dimension);
    }

    /** The creature is in the world with this seal. Its vessel stays usable until the world is saved. */
    public void released(UUID creature, long seal, String dimension, String place) throws IOException {
        CompoundTag tag = require(creature).tag.copy();
        tag.putString("State", State.WORLD.name());
        tag.putLong("Seal", seal);
        unsaved(tag, dimension);
        tag.putString("Place", place);
        write(new Entry(tag));
        pending.put(creature, 0);
    }

    /**
     * A creature is entering a level. {@code fromDisk} tells a chunk being loaded from something newly spawned.
     * Nothing is ever lost by a discard: the record still holds the creature, or a newer one is out there.
     */
    public Join join(UUID creature, long entitySeal, boolean fromDisk) {
        Join asItIs = new Join(true, entitySeal);
        Entry entry;
        try {
            entry = get(creature);
        } catch (IOException unreadable) {
            return asItIs; // The copy in the world may be the only good one.
        }
        if (entry == null) return asItIs;
        long seal = entry.seal();
        // A crash rolled the world back past the last change: whatever the chunks still hold is the best copy there
        // is, however old its seal. It takes a seal above all others, so any second copy loses to it.
        if (fromDisk && lost(entry)) return adopt(entry, entitySeal >= seal ? entitySeal : seal + 1);
        if (entitySeal < seal) {
            // Something newly spawned from a live creature (another mod rebuilding it) is not a stale chunk.
            return !fromDisk && entry.state() != State.STORED ? new Join(true, seal) : Join.DISCARD;
        }
        if (entitySeal > seal) return adopt(entry, entitySeal); // the record is older than the world
        return switch (entry.state()) {
            case STORED -> Join.DISCARD;
            case WORLD -> asItIs;
            case DEAD -> adopt(entry, entitySeal);
        };
    }

    /** The world wins: the record follows this copy, and whatever vessel is out there goes hollow. */
    private Join adopt(Entry entry, long seal) {
        CompoundTag tag = entry.tag.copy();
        tag.putString("State", State.WORLD.name());
        tag.putLong("Seal", seal);
        tag.remove("Ticket");
        tag.remove("Unconfirmed");
        tag.remove("Session");
        try {
            write(new Entry(tag));
        } catch (IOException failed) {
            return Join.DISCARD; // Keeping it while the vessel still works would make two.
        }
        pending.remove(entry.creature());
        return new Join(true, seal);
    }

    public void died(UUID creature, String dimension) throws IOException {
        Entry entry = get(creature);
        if (entry == null || entry.state() != State.WORLD) return;
        CompoundTag tag = entry.tag.copy();
        tag.putString("State", State.DEAD.name());
        tag.remove("Ticket");
        unsaved(tag, dimension);
        write(new Entry(tag));
        pending.put(creature, 0);
    }

    /** A level has been saved: changes made in it are one save closer to being confirmed. */
    public void levelSaved(String dimension) throws IOException {
        for (UUID creature : List.copyOf(pending.keySet())) {
            Entry entry = get(creature);
            if (entry == null || !entry.tag.getString("Dimension").equals(dimension)) continue;
            int seen = pending.merge(creature, 1, Integer::sum);
            if (seen >= CONFIRMING_SAVES) confirm(entry);
        }
    }

    /** The server closed cleanly, with everything written. */
    public void confirmAll() throws IOException {
        for (UUID creature : creatures()) {
            Entry entry;
            try { entry = get(creature); }
            catch (IOException unreadable) { continue; }
            if (entry != null && entry.unconfirmed() && !lost(entry)) confirm(entry);
        }
    }

    private void confirm(Entry entry) throws IOException {
        CompoundTag tag = entry.tag.copy();
        if (entry.state() == State.WORLD) tag.remove("Ticket"); // a stored one is still in its vessel
        tag.remove("Unconfirmed");
        tag.remove("Session");
        write(new Entry(tag));
        pending.remove(entry.creature());
    }

    /**
     * Administrative recovery: puts the record back into a vessel with a new ticket. For a creature that was out in
     * the world the seal also goes up, so whatever copy is still on disk is discarded when it loads.
     */
    public UUID recover(UUID creature) throws IOException {
        CompoundTag tag = require(creature).tag.copy();
        UUID ticket = UUID.randomUUID();
        if (!State.STORED.name().equals(tag.getString("State"))) tag.putLong("Seal", tag.getLong("Seal") + 1);
        tag.putString("State", State.STORED.name());
        tag.putUUID("Ticket", ticket);
        tag.remove("Unconfirmed");
        tag.remove("Session");
        write(new Entry(tag));
        pending.remove(creature);
        return ticket;
    }

    private Entry require(UUID creature) throws IOException {
        Entry entry = get(creature);
        if (entry == null) throw new IOException("No Soul Vessel record for " + creature);
        return entry;
    }

    // Writing

    private Path file(UUID creature) { return directory.resolve(creature + ".dat"); }
    private Path backup(UUID creature) { return directory.resolve(creature + ".bak"); }

    /**
     * Temporary file, flushed to the disk, then swapped in: a crash at any point leaves the old record or the new one.
     * The one being replaced is kept beside it.
     */
    private void write(Entry entry) throws IOException {
        Files.createDirectories(directory);
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(entry.tag, bytes);
        Path main = file(entry.creature()), temporary = directory.resolve(entry.creature() + ".tmp");
        try (var channel = FileChannel.open(temporary, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            var buffer = ByteBuffer.wrap(bytes.toByteArray());
            while (buffer.hasRemaining()) channel.write(buffer);
            channel.force(true);
        }
        read(temporary, entry.creature()); // Never swap in something that cannot be read back.
        if (Files.exists(main)) {
            try {
                read(main, entry.creature());
                Files.copy(main, backup(entry.creature()), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException broken) {
                // A damaged file must not overwrite the good backup. Set it aside for inspection.
                Files.move(main, directory.resolve(entry.creature() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        try {
            Files.move(temporary, main, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temporary, main, StandardCopyOption.REPLACE_EXISTING);
        }
        cache.put(entry.creature(), new Entry(entry.tag.copy()));
    }
}
