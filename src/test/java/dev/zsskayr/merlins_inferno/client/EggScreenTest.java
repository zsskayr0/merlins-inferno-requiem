package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.nest.EggPage;
import java.util.List;
import org.junit.jupiter.api.Test;

class EggScreenTest {
    @Test void theNestStaysClearOfThePaper() {
        for (int[] window : new int[][]{{640, 360}, {960, 540}, {860, 360}, {1146, 480}, {480, 270}}) {
            double paper = Math.max(18, (window[0] - 900) / 2.0) + EggScreen.W, block = EggScreen.share(window[0], window[1], paper) * window[1];
            assertTrue(block > 0 && (window[0] < 600 || window[0] / 2.0 - .95 * block >= paper), window[0] + "x" + window[1]);
        }
    }
    @Test void theLensGivesABlockItsShare() {
        double away = 2.6, share = .39, tan = EggView.tan(away, share);
        assertEquals(share, 1 / away / tan / 2, 1e-9);
    }
    @Test void thePaperIsAsTallAsWhatIsOnIt() {
        EggPage plain = new EggPage(1.5F, 24, EggPage.State.WARMS, List.of(), "", true), stalled = new EggPage(1.5F, 0, EggPage.State.UNFINISHED, List.of(), "", true);
        assertEquals(15, EggScreen.tall(stalled) - EggScreen.tall(plain));
    }
}
