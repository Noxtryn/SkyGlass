package dev.skyglass.garden;

import org.junit.jupiter.api.Test;

import static dev.skyglass.garden.GreenhousePlan.*;
import static org.junit.jupiter.api.Assertions.*;

class GreenhousePlanTest {
	private static Cell cell(Plant plant) {
		return new Cell(Soil.FARMLAND, plant);
	}

	@Test void keepsExistingIngredientsAndNeverReplacesUnknownPlants() {
		Cell[][] bed = {{cell(Plant.WHEAT), cell(Plant.UNKNOWN)}, {cell(Plant.EMPTY), cell(Plant.EMPTY)}};
		Recipe dustgrain = RECIPES.getFirst();
		Result plan = best(bed, dustgrain, true, new Tile(0, 1));
		assertEquals(1, plan.keep().size());
		assertEquals(new Tile(1, 1), plan.changes().getFirst().tile());
		assertEquals(Plant.WHEAT, plan.changes().getFirst().after());
		assertTrue(plan.missing().isEmpty());
		assertNull(best(bed, dustgrain, true, new Tile(1, 0)));
	}

	@Test void reportsMissingIngredientsWhenTheSoilCannotSupportThem() {
		Cell[][] bed = {{cell(Plant.EMPTY), new Cell(Soil.SAND, Plant.EMPTY)}};
		Result plan = best(bed, RECIPES.getFirst(), false, new Tile(0, 0));
		assertEquals(2, plan.missing().get(Plant.WHEAT));
		assertTrue(plan.changes().isEmpty());
	}
}
