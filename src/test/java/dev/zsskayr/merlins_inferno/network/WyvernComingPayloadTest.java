package dev.zsskayr.merlins_inferno.network;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.network.WyvernComingPayload.Said;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class WyvernComingPayloadTest {
    @Test void itArrivesAsItWasSent() {
        for (var told : new WyvernComingPayload[]{new WyvernComingPayload(Said.COMING, new UUID(3, 4), "Vhagar", "burnt_black", 17, -1200.5, 88, 3200, 451.5F, 600),
                new WyvernComingPayload(Said.COMING, new UUID(3, 4), "", "bone", -1, 0, 0, 12, 0, 0), WyvernComingPayload.of(Said.NONE, null, "", "", -1), WyvernComingPayload.of(Said.OVER, new UUID(3, 4), "", "", 0)}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            WyvernComingPayload.CODEC.encode(buf, told);
            assertEquals(told, WyvernComingPayload.CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
        assertFalse(Said.COMING.refusal() || Said.OVER.refusal());
        assertTrue(Said.NONE.refusal() && Said.LOST.refusal());
    }
}
