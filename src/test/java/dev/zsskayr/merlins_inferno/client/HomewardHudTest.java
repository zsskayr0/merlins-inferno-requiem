package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.network.HomewardPayload;
import dev.zsskayr.merlins_inferno.network.HomewardPayload.Entry;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class HomewardHudTest {
    private static Entry one(int id, float left) { return new Entry(new UUID(0, id), "Vhagar", "bone", left); }
    private static void run(HomewardHud.Stack stack, List<Entry> all, int ms) { for (int i = 0; i < ms; i += 10) stack.update(all, 100, true, 4, 10, 1); }

    /** A layer may only stand on one of the game's, or on one that is there already: the game does not start otherwise. */
    @Test void itsLayerStandsOnTheParty() {
        var layers = new java.util.ArrayList<net.neoforged.neoforge.client.gui.GuiLayerManager.NamedLayer>();
        layers.add(new net.neoforged.neoforge.client.gui.GuiLayerManager.NamedLayer(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR, (g, delta) -> {}));
        PartyHud.layers(new net.neoforged.neoforge.client.event.RegisterGuiLayersEvent(layers));
        assertEquals(List.of("hotbar", "party", "homeward"), layers.stream().map(layer -> layer.name().getPath()).toList());
        assertTrue(java.util.Arrays.stream(HomewardHud.class.getDeclaredMethods()).noneMatch(m -> m.isAnnotationPresent(net.neoforged.bus.api.SubscribeEvent.class)
                && List.of(m.getParameterTypes()).contains(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent.class)), "it would be there twice");
    }

    @Test void itFillsUpOnTheWayAndGoesOnceItIsHome() {
        var stack = new HomewardHud.Stack();
        run(stack, List.of(one(1, 1000)), 1000);
        var slip = stack.slips.getFirst();
        assertEquals(1, slip.out);
        assertEquals(0, slip.share, .01);
        run(stack, List.of(one(1, 500)), 6000);
        assertEquals(.5, slip.share, .01);
        run(stack, List.of(one(1, 520)), 3000); // counted from here on, a little behind
        assertEquals(.5, slip.share, .01);
        run(stack, List.of(one(1, 20)), 6000);
        run(stack, List.of(), 800);
        assertEquals(1, slip.out, "it is seen to arrive");
        assertTrue(slip.share > .98);
        run(stack, List.of(), 600);
        assertTrue(stack.slips.isEmpty());
    }
    @Test void oneThatIsCalledBackGoesAtOnce() {
        var stack = new HomewardHud.Stack();
        run(stack, List.of(one(1, 1000)), 1000);
        run(stack, List.of(), 300);
        assertTrue(stack.slips.isEmpty());
    }
    @Test void theyComeOneAfterTheOtherAndCloseUp() {
        var stack = new HomewardHud.Stack();
        var all = IntStream.range(0, 6).mapToObj(i -> one(i, 900)).toList();
        stack.update(all, 100, false, 4, 10, 1);
        assertTrue(stack.slips.isEmpty(), "the page comes first");
        stack.update(all, 100, true, 4, 10, 1);
        assertEquals(1, stack.slips.size());
        run(stack, all, 2000);
        assertEquals(4, stack.slips.size());
        assertEquals(2, stack.more);
        for (int i = 0; i < 4; i++) assertEquals(100 + i * HomewardHud.STEP, stack.slips.get(i).y, .5);
        run(stack, all.subList(1, 3), 3000);
        assertEquals(2, stack.slips.size());
        assertEquals(100, stack.slips.getFirst().y, .5);
        assertEquals(0, stack.more);
    }
    @Test void itArrivesAsItWasSent() {
        var told = new HomewardPayload(List.of(one(1, 3200), new Entry(new UUID(5, 6), "", "bone", 0)));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        HomewardPayload.CODEC.encode(buf, told);
        assertEquals(told, HomewardPayload.CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }
}
