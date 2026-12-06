package dev.skyglass.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 6.12.2026 (docs/PHASES-53.md phase 5): the experiments' claims as his logs show them, in one line. */
class ExperimentClaimsTest {
	@BeforeEach
	void clean() {
		ExperimentClaims.reset();
	}

	@Test
	void theLinesOfTheClaims() {
		assertEquals("Superpairs", ExperimentClaims.experiment("You claimed the Superpairs rewards!"));
		assertEquals("Chronomatron", ExperimentClaims.experiment("You claimed the Chronomatron rewards!"));
		assertEquals("Ultrasequencer", ExperimentClaims.experiment("You claimed the Ultrasequencer rewards!"));
		assertNull(ExperimentClaims.experiment("You claimed the Spooky Pie!"));
		assertNull(ExperimentClaims.experiment("You claimed Carnival Ticket x5!"));
	}

	@Test
	void oneLineThatGrows() {
		assertFalse(ExperimentClaims.add("Chronomatron", 1_000), "the first claim starts the line");
		assertTrue(ExperimentClaims.add("Ultrasequencer", 20_000));
		assertTrue(ExperimentClaims.add("Superpairs", 50_000));
		assertTrue(ExperimentClaims.add("Superpairs", 90_000));
		assertEquals("Experiment rewards claimed: Chronomatron · Ultrasequencer · Superpairs ×2", ExperimentClaims.line());
	}

	@Test
	void aClaimMuchLaterStartsANewLine() {
		ExperimentClaims.add("Chronomatron", 0);
		assertFalse(ExperimentClaims.add("Superpairs", ExperimentClaims.JOIN_MS + 1));
		assertEquals("Experiment rewards claimed: Superpairs", ExperimentClaims.line());
	}
}
