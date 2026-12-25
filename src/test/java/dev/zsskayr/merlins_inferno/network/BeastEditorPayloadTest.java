package dev.zsskayr.merlins_inferno.network;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastSheet;
import dev.zsskayr.merlins_inferno.network.BeastSheetPayload.Line;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class BeastEditorPayloadTest {
    private static BeastSheet full() {
        var s = new BeastSheet();
        s.name = "Morrigan";
        s.dyes = "umber-dun.01.2.1.-35";
        s.female = true;
        s.age = 25 * 24000L;
        s.nature = "bold;robust,powerful";
        s.health = .5F;
        s.stamina = .25F;
        s.hunger = 80;
        s.shielded = true;
        s.litter = 14400;
        s.rounds = -1;
        s.owner = new UUID(1, 2);
        s.bond = 4;
        s.order = 2;
        s.hunting = true;
        s.stays = true;
        return s;
    }
    private static byte[] bytes(BeastSheet s) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        s.write(buf);
        byte[] all = new byte[buf.readableBytes()];
        buf.readBytes(all);
        return all;
    }

    @Test void aChangeArrivesAsItWasSent() {
        for (var sheet : List.of(full(), new BeastSheet())) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            BeastEditPayload.CODEC.encode(buf, new BeastEditPayload(new UUID(7, 8), 3, BeastSheet.AGE | BeastSheet.RANDOM, sheet));
            var got = BeastEditPayload.CODEC.decode(buf);
            assertEquals(0, buf.readableBytes());
            assertEquals(new UUID(7, 8), got.target());
            assertEquals(3, got.serial());
            assertEquals(BeastSheet.AGE | BeastSheet.RANDOM, got.parts());
            assertArrayEquals(bytes(sheet), bytes(got.sheet()));
        }
    }
    @Test void theCreatureArrivesAsItIs() {
        var lines = List.of(new Line("Length", 5.5F, "%s blocks", 1), new Line("Charge cost", 18, "%s stamina", -1));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        BeastSheetPayload.CODEC.encode(buf, new BeastSheetPayload(12, -1, full(), 150, 150, 24000, "Someone", lines));
        var got = BeastSheetPayload.CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(-1, got.serial());
        assertEquals("Someone", got.ownerName());
        assertEquals(lines, got.lines());
        assertArrayEquals(bytes(full()), bytes(got.sheet()));
    }
    @Test void onlyThePartsNamedAreTaken() {
        for (int part = 0; part < 16; part++) {
            var s = new BeastSheet();
            s.take(full(), 1 << part);
            assertFalse(java.util.Arrays.equals(bytes(new BeastSheet()), bytes(s)) && 1 << part != BeastSheet.ROUNDS, "part " + part + " took nothing");
            s.take(new BeastSheet(), 1 << part);
            assertArrayEquals(bytes(new BeastSheet()), bytes(s), "part " + part + " left something behind");
        }
        assertArrayEquals(bytes(full()), bytes(full().copy()));
    }
    @Test void aNameIsCleanOrRefused() {
        assertEquals("Orm", BeastSheet.properName("  Orm "));
        assertEquals("", BeastSheet.properName(" "));
        assertNull(BeastSheet.properName("\u00a7cRed"));
        assertNull(BeastSheet.properName("a\nb"));
        assertNull(BeastSheet.properName("x".repeat(33)));
    }
}
