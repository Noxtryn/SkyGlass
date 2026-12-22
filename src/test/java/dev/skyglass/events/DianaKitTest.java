package dev.skyglass.events;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 21.12.2026: with a spade and a Daedalus weapon in the inventory the Diana card wins over the combat card. */
class DianaKitTest {
	@Test void spadeAndDaedalusMakeTheKit() {
		assertTrue(DianaCard.ritualKit(List.of("", "ANCESTRAL_SPADE", "ASPECT_OF_THE_VOID", "DAEDALUS_BLADE")));
		assertTrue(DianaCard.ritualKit(List.of("STARRED_DAEDALUS_AXE", "DEIFIC_SPADE")));
		assertTrue(DianaCard.ritualKit(List.of("DAEDALUS_AXE", "ARCHAIC_SPADE")));
	}

	@Test void oneAloneIsNot() {
		assertFalse(DianaCard.ritualKit(List.of("ANCESTRAL_SPADE")));
		assertFalse(DianaCard.ritualKit(List.of("DAEDALUS_BLADE", "HYPERION")));
		assertFalse(DianaCard.ritualKit(List.of("DAEDALUS_STICK", "ANCESTRAL_SPADE")), "the Minotaur's drop is no weapon");
		assertFalse(DianaCard.ritualKit(List.of()));
	}
}
