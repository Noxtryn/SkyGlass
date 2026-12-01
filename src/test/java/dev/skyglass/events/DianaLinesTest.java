package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DianaLinesTest {
    @Test void normalBeamKeepsFiveBlockRule() {
        assertFalse(DianaLines.beam(false, false, false, 25));
        assertTrue(DianaLines.beam(false, false, false, 25.01));
    }
    @Test void clickImmediatelyHidesBothLines() {
        assertFalse(DianaLines.beam(false, false, true, 100));
        assertFalse(DianaLines.path(false, true));
    }
    @Test void closingNeverHasSkyBeam() {
        assertFalse(DianaLines.beam(true, false, false, 10000));
        assertTrue(DianaLines.path(false, false)); // treasure Close remains navigable
    }
    @Test void mobOpeningHidesBothLinesEvenAfterClickExpires() {
        assertFalse(DianaLines.beam(true, true, false, 10000));
        assertFalse(DianaLines.path(true, false));
    }
    @Test void clickOnlyAffectsItsOwnBlockAndExpires() {
        assertTrue(DianaLines.pending(1, 1, 0));
        assertTrue(DianaLines.pending(1, 1, 2500));
        assertFalse(DianaLines.pending(2, 1, 0));
        assertFalse(DianaLines.pending(1, 1, 2501));
        assertFalse(DianaLines.pending(1, 1, -1));
    }
}
