package dev.zsskayr.merlins_inferno.network;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.network.WyvernListPayload.Card;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class WyvernListPayloadTest {
    @Test void theListArrivesAsItWasSent() {
        var sent = new WyvernListPayload(List.of(
                new Card(new UUID(1, 2), "Vhagar", "burnt_black", true, Level.OVERWORLD, 3600.5, -12, true, false, Order.GUARD, true, false, true, false),
                new Card(new UUID(3, 4), "", "bone", false, Level.NETHER, 0, 9, false, true, null, false, true, false, true)));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        WyvernListPayload.CODEC.encode(buf, sent);
        assertEquals(sent, WyvernListPayload.CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }
    @Test void everyOrderHasAnActOfItsOwn() {
        var acts = new java.util.HashSet<>(List.of(WyvernCallPayload.CALL, WyvernCallPayload.KEEP, WyvernCallPayload.LET, WyvernCallPayload.CANCEL, WyvernCallPayload.LIST, WyvernCallPayload.HOME));
        for (Order order : Order.values()) assertTrue(acts.add(WyvernCallPayload.order(order)));
    }
    @Test void thePartyArrivesAsItWasSent() {
        var sent = new PartyPayload(List.of(
                new PartyPayload.Entry(new UUID(1, 2), "Mytra", "burnt_black", Order.FOLLOW, 17.5F, 90, 130, false, true, ""),
                new PartyPayload.Entry(new UUID(3, 4), "", "krandal/basalt", Order.GUARD, 120, 40.5F, 200, true, false, "Hades")));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        PartyPayload.CODEC.encode(buf, sent);
        assertEquals(sent, PartyPayload.CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }
    @Test void aCallNamesOneOrNone() {
        for (var call : List.of(WyvernCallPayload.latest(), WyvernCallPayload.home(null), WyvernCallPayload.home(new UUID(7, 8)), new WyvernCallPayload(WyvernCallPayload.CANCEL, Optional.of(new UUID(5, 6))))) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            WyvernCallPayload.CODEC.encode(buf, call);
            assertEquals(call, WyvernCallPayload.CODEC.decode(buf));
        }
    }
}
