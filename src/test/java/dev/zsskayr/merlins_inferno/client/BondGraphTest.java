package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.network.BondLinePayload.Dot;
import java.util.List;
import org.junit.jupiter.api.Test;

class BondGraphTest {
    @Test void theLineGoesThroughEveryDayAndNeverBeyond() {
        var days = List.of(new Dot(0, 0), new Dot(1, 1.2F), new Dot(2, 1.1F), new Dot(2, 1.1F), new Dot(9, 3), new Dot(10, 2.5F));
        var line = BondGraph.curve(days, .1F);
        for (Dot d : days) assertTrue(line.stream().anyMatch(p -> Math.abs(p.day() - d.day()) < 1e-3 && Math.abs(p.height() - d.height()) < 1e-3), d.toString());
        for (Dot p : line) {
            assertTrue(p.height() >= -1e-4 && p.height() <= 3 + 1e-4, p.toString());
            if (p.day() >= 2.1 && p.day() <= 9) assertTrue(p.height() >= 1.1 - 1e-3, p.toString());
        }
        for (int i = 1; i < line.size(); i++) assertTrue(line.get(i).day() >= line.get(i - 1).day() - 1e-4);
    }
    @Test void aSingleDayIsADot() { assertEquals(1, BondGraph.curve(List.of(new Dot(0, 2)), .1F).size()); }
}
