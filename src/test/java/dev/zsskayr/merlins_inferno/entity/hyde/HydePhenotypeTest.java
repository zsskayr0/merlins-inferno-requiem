package dev.zsskayr.merlins_inferno.entity.hyde;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydePhenotypeTest {
    @Test void coatsRoundTripByStableId() {
        for (var coat : HydePhenotype.values()) {
            assertSame(coat, HydePhenotype.fromId(coat.id()));
            assertEquals(coat.id(), HydePhenotype.canonicalId(coat.id()));
        }
    }

    @Test void earlierLabelsMigrateToCurrentNames() {
        assertEquals("quartz", HydePhenotype.canonicalId(" Ashen "));
        assertEquals("carmite", HydePhenotype.canonicalId("FAWN"));
    }

    @Test void missingOrFutureCoatsRenderSafely() {
        assertEquals("basalt", HydePhenotype.canonicalId(""));
        assertSame(HydePhenotype.BASALT, HydePhenotype.fromId(null));
        assertSame(HydePhenotype.BASALT, HydePhenotype.fromId("future:coat"));
        assertEquals("future:coat", HydePhenotype.canonicalId("future:coat"));
    }
}
