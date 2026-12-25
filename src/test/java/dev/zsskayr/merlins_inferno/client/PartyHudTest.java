package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.network.PartyPayload.Entry;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PartyHudTest {
    private static final int STEP = PartyHud.STEP;
    private static Entry one(int id, Order order, boolean member, boolean hears) { return new Entry(new UUID(0, id), "", "bone", order, 20, 90, 100, member, hears, ""); }

    @Test void thoseWhoGoAlongHaveACardAndTheOthersOnlyWhileAnOrderIsChosen() {
        var all = List.of(one(1, Order.FOLLOW, false, false), one(2, Order.STAY, false, true), one(3, Order.WANDER, true, true), one(4, Order.STAY, false, false), one(5, Order.GUARD, false, true));
        assertEquals(List.of(1L, 3L, 5L), PartyHud.shown(all, false, null).stream().map(e -> e.id().getLeastSignificantBits()).toList());
        assertEquals(List.of(1L, 2L, 3L, 5L), PartyHud.shown(all, true, null).stream().map(e -> e.id().getLeastSignificantBits()).toList());
        assertEquals(List.of(3L, 5L), PartyHud.shown(all, false, new UUID(0, 1)).stream().map(e -> e.id().getLeastSignificantBits()).toList());
    }
    @Test void theyComeOneAfterTheOtherAndCloseUpWhenOneLeaves() {
        var stack = new PartyHud.Stack();
        var all = List.of(one(1, Order.FOLLOW, false, true), one(2, Order.FOLLOW, false, true), one(3, Order.FOLLOW, false, true));
        stack.update(all, 100, 0, false, false, PartyHud.CARDS, null, 16, 1);
        assertTrue(stack.slips.isEmpty(), "the page comes first");
        stack.update(all, 100, 0, true, false, PartyHud.CARDS, null, 16, 1);
        assertEquals(1, stack.slips.size());
        for (int i = 0; i < 80; i++) stack.update(all, 100, 0, true, false, PartyHud.CARDS, null, 16, 1);
        assertEquals(3, stack.slips.size());
        for (int i = 0; i < 3; i++) assertEquals(100 + i * STEP, stack.slips.get(i).y, .5);
        for (int i = 0; i < 200; i++) stack.update(all.subList(1, 3), 100, 0, true, false, PartyHud.CARDS, null, 16, 1);
        assertEquals(2, stack.slips.size());
        assertEquals(100, stack.slips.getFirst().y, .5);
        for (int i = 0; i < 200; i++) stack.update(all.subList(1, 3), 100, 1, true, false, PartyHud.CARDS, null, 16, 1); // one that was called has the first place
        assertEquals(100 + STEP, stack.slips.getFirst().y, .5);
        for (int i = 0; i < 80; i++) stack.update(List.of(), 100, 0, true, false, PartyHud.CARDS, null, 16, 1);
        assertTrue(stack.slips.isEmpty());
    }
    @Test void moreThanFitAreCounted() {
        var stack = new PartyHud.Stack();
        var all = java.util.stream.IntStream.range(0, 7).mapToObj(i -> one(i, Order.FOLLOW, false, true)).toList();
        stack.update(all, 0, 0, true, false, PartyHud.CARDS, null, 16, 0);
        assertEquals(3, stack.more);
        assertEquals(PartyHud.CARDS, stack.slips.size());
        stack.update(all, 0, 1, true, false, PartyHud.CARDS, null, 16, 0);
        assertEquals(4, stack.more);
        assertEquals(PartyHud.CARDS - 1, stack.slips.size());
    }
    @Test void oneThatWasCalledGoesOnOnTheCardItCameOn() {
        var stack = new PartyHud.Stack();
        var others = List.of(one(2, Order.FOLLOW, false, true));
        for (int i = 0; i < 80; i++) stack.update(others, 100, 1, true, false, PartyHud.CARDS, null, 16, 1);
        assertEquals(100 + STEP, stack.slips.getFirst().y, .5);
        var all = List.of(one(1, Order.FOLLOW, false, true), one(2, Order.FOLLOW, false, true));
        stack.update(all, 100, 0, true, false, PartyHud.CARDS, new UUID(0, 1), 16, 1);
        assertEquals(2, stack.slips.size());
        assertEquals(1, stack.slips.getFirst().out);
        assertEquals(100, stack.slips.getFirst().y, .5);
        assertTrue(stack.slips.getFirst().turns < .1, "its way gives place to its order");
        assertEquals(100 + STEP, stack.slips.get(1).y, .5, "the others stay where they are");
    }
    @Test void inTheAirOnlyTheWyvernsThatFollowOrGuardAreSeen() {
        var hyde = new Entry(new UUID(0, 9), "", "hyde/quartz", Order.FOLLOW, 20, 90, 100, true, true, "");
        assertFalse(dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.of(hyde.coat()).flies());
        var all = List.of(one(1, Order.FOLLOW, false, false), one(2, Order.STAY, false, false), one(3, Order.WANDER, false, false), one(4, Order.GUARD, false, false), hyde);
        assertEquals(List.of(1L, 4L), PartyHud.along(all, null).stream().map(e -> e.id().getLeastSignificantBits()).toList());
        assertEquals(List.of(4L), PartyHud.along(all, new UUID(0, 1)).stream().map(e -> e.id().getLeastSignificantBits()).toList());
    }
    @Test void outOfTheSaddleTheTallOnesGoBeforeTheLowOnesCome() {
        var stack = new PartyHud.Stack();
        var all = List.of(one(1, Order.FOLLOW, false, true), one(2, Order.FOLLOW, false, true));
        for (int i = 0; i < 80; i++) stack.update(all, 100, 0, true, false, PartyHud.CARDS, null, 16, 1);
        stack.update(all, 74, 0, true, true, PartyHud.CARDS, null, 16, 1);
        assertFalse(stack.low);
        assertEquals(2, stack.slips.size());
        for (int i = 0; i < 80; i++) stack.update(all, 74, 0, true, true, PartyHud.CARDS, null, 16, 1);
        assertTrue(stack.low);
        assertEquals(74, stack.slips.getFirst().y, .5);
        assertEquals(74 + PartyHud.LOW_STEP, stack.slips.get(1).y, .5);
    }
    @Test void theOneThatFallsBehindIsSeenToCatchUp() {
        var stack = new PartyHud.Stack();
        float[] far = {17, 800, 400, 20};
        float[] share = new float[4];
        for (int k = 0; k < 4; k++) {
            var all = List.of(new Entry(new UUID(0, 1), "", "bone", Order.FOLLOW, far[k], 90, 100, false, false, ""));
            for (int i = 0; i < 600; i++) stack.update(all, 74, 0, true, true, PartyHud.CARDS, null, 16, 1);
            share[k] = stack.slips.getFirst().share();
        }
        assertEquals(1, share[0], "by the player's side");
        assertEquals(0, share[1], .01);
        assertEquals(.51, share[2], .02);
        assertEquals(1, share[3]);
    }
    @Test void theFirstCardIsWellClearOfWhatIsOverIt() {
        // a card's banner stands two over it, and what is over it has a shadow
        int slip = SpeedGauge.Y + dev.zsskayr.merlins_inferno.client.paper.PaperPiece.MOUNT_SLIP.height + 3, wings = WingsHud.Y + dev.zsskayr.merlins_inferno.client.paper.PaperPiece.WINGS_SLIP.height - 2 + WingsHud.DOWN + 1;
        assertTrue(MountHud.PACK_Y - 2 - Math.max(slip, MountHud.BANNER_H + 3) >= 10);
        assertTrue(CallNotice.UNDER_WINGS - 2 - wings >= 10);
    }
}
