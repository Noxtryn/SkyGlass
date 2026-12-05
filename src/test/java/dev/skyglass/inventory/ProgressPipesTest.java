package dev.skyglass.inventory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** 5.2: which panes are steps of a progress path (names from the recorded SkyBlock Leveling and skill menus). */
class ProgressPipesTest {
	@Test void stateByColour() {
		assertEquals(ProgressPipes.OPEN, ProgressPipes.state("lime_stained_glass_pane"));
		assertEquals(ProgressPipes.LOCKED, ProgressPipes.state("yellow_stained_glass_pane"));
		assertEquals(ProgressPipes.LOCKED, ProgressPipes.state("red_stained_glass_pane"));
		assertEquals(ProgressPipes.NONE, ProgressPipes.state("black_stained_glass_pane"), "a filler");
	}

	@Test void aStepIsANameWithALevel() {
		assertArrayEquals(new String[] {"level", "290"}, ProgressPipes.step("Level 290"));
		assertArrayEquals(new String[] {"farming", "20"}, ProgressPipes.step("Farming XX"));
		assertArrayEquals(new String[] {"bestiary milestone", "7"}, ProgressPipes.step("Bestiary Milestone 7"));
		assertNull(ProgressPipes.step("Close"));
		assertNull(ProgressPipes.step("Bestiary Milestone"));
	}
}
