package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.MountNotice.State;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.network.OrderToldPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class MountNoticeTest {
    private static final OrderToldPayload GUARD = new OrderToldPayload(Order.GUARD, "Garm", "hyde/basalt", 7, 1, -2.5);

    private static void run(State s, int ms) { for (int i = 0; i < ms; i += 10) s.update(10, 1); }

    @Test void onlyWhatIsSaidOfTheMountsIsPutOnPaper() {
        for (String key : new String[]{"hyde.bond", "krandal.winded", "wyvern.no_room", "mount.no_pack", "nest.wants", "ties.friends"}) assertTrue(MountNotice.ours(Component.translatable("message.merlins_inferno." + key)), key);
        assertFalse(MountNotice.ours(Component.translatable("message.merlins_inferno.oblivion_locked")));
        assertFalse(MountNotice.ours(Component.translatable("sleep.not_possible")));
        assertFalse(MountNotice.ours(Component.literal("Wyvern")));
        assertFalse(MountNotice.ours(Component.empty()));
        assertTrue(MountNotice.ours(Component.empty().append(Component.translatable("message.merlins_inferno.wyvern.sent_home", "Vhagar"))));
        assertFalse(MountNotice.ours(Component.empty().append(Component.literal("a"))));
    }
    @Test void itComesStaysAndGoes() {
        var s = new State();
        assertTrue(s.idle());
        s.hear(GUARD);
        run(s, 400);
        assertEquals(1, s.out);
        run(s, (int) State.SHORT - 500);
        assertEquals(1, s.out);
        run(s, 500);
        assertEquals(0, s.out);
        assertTrue(s.idle());
    }
    @Test void theNextOneIsWrittenOnTheSlipThatIsThere() {
        var s = new State();
        s.hear(GUARD);
        run(s, 2000);
        s.hear("Out of breath.");
        assertNull(s.order);
        run(s, 2000);
        assertEquals(1, s.out, "it does not go in and out for it");
        s.hear(GUARD);
        assertEquals("", s.words);
        assertSame(GUARD, s.order);
    }
    @Test void aSentenceStaysLonger() {
        var s = new State();
        s.hear("Too young to carry a rider or a saddle. Wait until it is a Teen.");
        run(s, 4000);
        assertEquals(1, s.out);
    }
    @Test void anOrderArrivesAsItWasGiven() {
        for (var told : new OrderToldPayload[]{GUARD, new OrderToldPayload(null, "", "bone", -1, 0, 0), new OrderToldPayload(Order.WANDER, "Vhagar", "burnt_black", 0, -12000.5, 88)}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            OrderToldPayload.CODEC.encode(buf, told);
            assertEquals(told, OrderToldPayload.CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
    }
}
