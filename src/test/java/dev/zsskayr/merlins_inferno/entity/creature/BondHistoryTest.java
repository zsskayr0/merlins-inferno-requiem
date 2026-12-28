package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.BondHistory.Mark;
import dev.zsskayr.merlins_inferno.network.BondLinePayload;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** A value a day, the last day closer together, and nothing of note lost when there are too many of them. */
class BondHistoryTest {
    private static final long DAY = CreatureBond.DAY;
    private static final UUID ME = new UUID(1, 2);

    @Test void aDayIsWhatItWasAtItsEnd() {
        var all = new BondHistory();
        for (int i = 0; i <= 30; i++) all.mark(ME, i, i * DAY / 10);
        assertEquals(List.of(new Mark(0, 0), new Mark(9 * DAY / 10, 9), new Mark(19 * DAY / 10, 19), new Mark(29 * DAY / 10, 29), new Mark(3 * DAY, 30)), all.days());
    }
    @Test void latelyIsTheLastDayOnly() {
        var all = new BondHistory();
        all.mark(ME, 20, 0);
        assertEquals(0, all.lately());
        for (int i = 1; i <= 200; i++) all.mark(ME, 20 + i * .015F, i * 100L);
        assertEquals(3, all.lately());
        all.mark(ME, 15, 20100);
        assertEquals(-5, all.lately());
        all.mark(ME, 15, 20100 + DAY + 1200);
        assertEquals(0, all.lately());
    }
    @Test void itStartsAnewWithAnotherOwner() {
        var all = new BondHistory();
        all.mark(ME, 50, 5 * DAY);
        all.mark(new UUID(3, 4), 1, 100);
        assertEquals(List.of(new Mark(100, 1)), all.days());
        assertEquals(0, all.lately());
    }
    @Test void timeCountedAnewKeepsTheLine() {
        var all = new BondHistory();
        all.mark(ME, 1, 0);
        all.mark(ME, 9, 3 * DAY);
        all.mark(ME, 9, 10);
        assertEquals(new Mark(10 - 3 * DAY, 1), all.days().getFirst());
        for (int i = 1; i < all.days().size(); i++) assertTrue(all.days().get(i - 1).at() <= all.days().get(i).at());
    }
    @Test void aFallIsStillThereAfterAThousandDays() {
        var all = new BondHistory();
        for (int d = 0; d < 1000; d++) all.mark(ME, d < 100 ? d * .8F : d == 400 ? 45 : 80, d * DAY);
        assertTrue(all.days().size() <= BondHistory.MOST);
        assertEquals(0, all.days().getFirst().at());
        assertEquals(999 * DAY, all.days().getLast().at());
        assertTrue(all.days().contains(new Mark(400 * DAY, 45)));
    }
    @Test void everyStageIsAsHigh() {
        assertEquals(0, BondHistory.height(0));
        assertEquals(1, BondHistory.height(10));
        assertEquals(1.5F, BondHistory.height(20));
        assertEquals(3.5F, BondHistory.height(75));
        assertEquals(5, BondHistory.height(100));
    }
    @Test void itIsSavedAndSentWhole() {
        var all = new BondHistory();
        for (int i = 0; i < 40; i++) all.mark(ME, i * 2, i * DAY / 3);
        var back = BondHistory.CODEC.parse(NbtOps.INSTANCE, BondHistory.CODEC.encodeStart(NbtOps.INSTANCE, all).getOrThrow()).getOrThrow();
        assertEquals(all.days(), back.days());
        assertEquals(all.lately(), back.lately());
        back.mark(ME, 80, 14 * DAY); // still the same owner's
        assertTrue(back.days().size() > 2);
        var empty = new BondHistory();
        assertEquals(List.of(), BondHistory.CODEC.parse(NbtOps.INSTANCE, BondHistory.CODEC.encodeStart(NbtOps.INSTANCE, empty).getOrThrow()).getOrThrow().days());
        var told = new BondLinePayload(3, BondLinePayload.Line.of(all));
        var buf = Unpooled.buffer();
        BondLinePayload.CODEC.encode(buf, told);
        assertEquals(told, BondLinePayload.CODEC.decode(buf));
    }
}
