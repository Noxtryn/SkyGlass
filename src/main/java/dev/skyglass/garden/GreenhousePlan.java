package dev.skyglass.garden;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Mutation layouts for one observed bed. The solver only proposes changes the snapshot supports. */
final class GreenhousePlan {
	static final int MAX_SIDE = 10;
	private static final int REPLACE = 20, MISSING = 1000, FORBIDDEN = 10_000;

	enum Soil {
		FARMLAND("Farmland"), DIRT("Dirt"), SAND("Sand"), SOUL_SAND("Soul Sand"), MYCELIUM("Mycelium"), END_STONE("End Stone"), BLOCKED("Unavailable");

		final String label;
		Soil(String label) { this.label = label; }
	}

	enum Plant {
		EMPTY("Empty"), UNKNOWN("Unknown plant"),
		WHEAT("Wheat", Soil.FARMLAND), CARROT("Carrot", Soil.FARMLAND), POTATO("Potato", Soil.FARMLAND), PUMPKIN("Pumpkin", Soil.FARMLAND),
		MELON("Melon", Soil.FARMLAND), COCOA_BEANS("Cocoa Beans", Soil.FARMLAND), SUGAR_CANE("Sugar Cane", Soil.FARMLAND, Soil.DIRT, Soil.SAND),
		CACTUS("Cactus", Soil.SAND), NETHER_WART("Nether Wart", Soil.SOUL_SAND), RED_MUSHROOM("Red Mushroom", Soil.MYCELIUM, Soil.DIRT),
		BROWN_MUSHROOM("Brown Mushroom", Soil.MYCELIUM, Soil.DIRT), SUNFLOWER("Sunflower", Soil.FARMLAND), MOONFLOWER("Moonflower", Soil.FARMLAND),
		WILD_ROSE("Wild Rose", Soil.FARMLAND), DEAD_PLANT("Dead Plant"), FERMENTO("Fermento"),
		ASHWREATH("Ashwreath"), CHOCONUT("Choconut"), DUSTGRAIN("Dustgrain"), GLOOMGOURD("Gloomgourd"), LONELILY("Lonelily"),
		SCOURROOT("Scourroot"), SHADEVINE("Shadevine"), VEILSHROOM("Veilshroom"), WITHERBLOOM("Witherbloom"),
		CHOCOBERRY("Chocoberry"), CINDERSHADE("Cindershade"), COALROOT("Coalroot"), CREAMBLOOM("Creambloom"), DUSKBLOOM("Duskbloom"),
		THORNSHADE("Thornshade"), BLASTBERRY("Blastberry"), CHEESEBITE("Cheesebite"), CHLORONITE("Chloronite"),
		DO_NOT_EAT_SHROOM("Do-not-eat-shroom"), FLESHTRAP("Fleshtrap"), MAGIC_JELLYBEAN("Magic Jellybean"), NOCTILUME("Noctilume"),
		SNOOZLING("Snoozling"), SOGGYBUD("Soggybud"), TURTLELLINI("Turtlellini"), CHORUS_FRUIT("Chorus Fruit"), PLANTBOY_ADVANCE("PlantBoy Advance"),
		PUFFERCLOUD("Puffercloud"), SHELLFRUIT("Shellfruit"), STARTLEVINE("Startlevine"), STOPLIGHT_PETAL("Stoplight Petal"), THUNDERLING("Thunderling"),
		ZOMBUD("Zombud"), ALL_IN_ALOE("All-in Aloe"), DEVOURER("Devourer"), GLASSCORN("Glasscorn"), GODSEED("Godseed"), JERRYFLOWER("Jerryflower"),
		PHANTOMLEAF("Phantomleaf"), TIMESTALK("Timestalk");

		final String label;
		private final List<Soil> plantingSoils;
		Plant(String label, Soil... plantingSoils) {
			this.label = label;
			this.plantingSoils = List.of(plantingSoils);
		}

		boolean crop() { return !plantingSoils.isEmpty(); }

		boolean canPlant(Soil soil) {
			return plantingSoils.contains(soil) || RECIPES.stream().anyMatch(recipe -> recipe.plant() == this && recipe.size() == 1 && recipe.soils().contains(soil));
		}
	}

	record Tile(int x, int z) {
		String label() { return Character.toString('A' + x) + (z + 1); }
	}
	record Cell(Soil soil, Plant plant) { }
	record Recipe(Plant plant, int size, List<Soil> soils, Map<Plant, Integer> needs, boolean clearNeighbors) { }
	record Change(Tile tile, Plant before, Plant after) {
		String label() {
			if (after == Plant.EMPTY) return "Clear " + before.label;
			return (before == Plant.EMPTY ? "Plant " : "Replace with ") + after.label;
		}
	}
	record Result(List<Tile> target, List<Tile> keep, List<Change> changes, Map<Plant, Integer> missing, int score) { }

	// Observed spreading requirements, including the simpler starter mutations and several later chains.
	static final List<Recipe> RECIPES = List.of(
			recipe(Plant.DUSTGRAIN, Soil.FARMLAND, Map.of(Plant.WHEAT, 2)),
			recipe(Plant.ASHWREATH, Soil.SOUL_SAND, Map.of(Plant.NETHER_WART, 2)),
			recipe(Plant.CHOCONUT, Soil.FARMLAND, Map.of(Plant.COCOA_BEANS, 2)),
			recipe(Plant.GLOOMGOURD, Soil.FARMLAND, Map.of(Plant.PUMPKIN, 1, Plant.MELON, 1)),
			new Recipe(Plant.LONELILY, 1, List.of(Soil.FARMLAND, Soil.DIRT), Map.of(), true),
			recipe(Plant.SCOURROOT, Soil.FARMLAND, Map.of(Plant.CARROT, 1, Plant.POTATO, 1)),
			recipe(Plant.SHADEVINE, Soil.FARMLAND, Map.of(Plant.CACTUS, 1, Plant.SUGAR_CANE, 1)),
			recipe(Plant.VEILSHROOM, Soil.MYCELIUM, Map.of(Plant.RED_MUSHROOM, 1, Plant.BROWN_MUSHROOM, 1)),
			recipe(Plant.WITHERBLOOM, Soil.SOUL_SAND, Map.of(Plant.DEAD_PLANT, 4)),
			recipe(Plant.CHOCOBERRY, Soil.FARMLAND, Map.of(Plant.CHOCONUT, 6, Plant.GLOOMGOURD, 2)),
			recipe(Plant.CINDERSHADE, Soil.SOUL_SAND, Map.of(Plant.ASHWREATH, 4, Plant.WITHERBLOOM, 4)),
			recipe(Plant.COALROOT, Soil.FARMLAND, Map.of(Plant.ASHWREATH, 5, Plant.SCOURROOT, 3)),
			recipe(Plant.CREAMBLOOM, Soil.FARMLAND, Map.of(Plant.CHOCONUT, 8)),
			recipe(Plant.DUSKBLOOM, Soil.FARMLAND, Map.of(Plant.MOONFLOWER, 2, Plant.SUNFLOWER, 2, Plant.SHADEVINE, 2, Plant.DUSTGRAIN, 2)),
			recipe(Plant.BLASTBERRY, Soil.SAND, Map.of(Plant.CHOCOBERRY, 5, Plant.ASHWREATH, 3)),
			recipe(Plant.CHEESEBITE, Soil.FARMLAND, Map.of(Plant.CREAMBLOOM, 4, Plant.FERMENTO, 4)),
			recipe(Plant.CHLORONITE, Soil.FARMLAND, Map.of(Plant.COALROOT, 6, Plant.THORNSHADE, 2)),
			recipe(Plant.SOGGYBUD, Soil.FARMLAND, Map.of(Plant.MELON, 2, Plant.GLOOMGOURD, 2)),
			new Recipe(Plant.SNOOZLING, 3, List.of(Soil.FARMLAND), Map.of(Plant.CREAMBLOOM, 4, Plant.DUSTGRAIN, 3,
					Plant.WITHERBLOOM, 3, Plant.DUSKBLOOM, 3, Plant.THORNSHADE, 3), false),
			new Recipe(Plant.PLANTBOY_ADVANCE, 2, List.of(Soil.FARMLAND), Map.of(Plant.SNOOZLING, 6, Plant.THUNDERLING, 6), false));

	private GreenhousePlan() { }

	private static Recipe recipe(Plant plant, Soil soil, Map<Plant, Integer> needs) {
		return new Recipe(plant, 1, List.of(soil), needs, false);
	}

	static Plant identify(String text) {
		if (text == null || text.isBlank()) return Plant.UNKNOWN;
		String clean = dev.skyglass.util.Rx.noCodes(text).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
		clean = clean.replaceFirst("^(?:GREENHOUSE_|MUTATION_)", "");
		if (clean.equals("COCOA") || clean.equals("INK_SACK_3")) return Plant.COCOA_BEANS;
		if (clean.equals("MELON_SLICE") || clean.equals("MELON_STEM") || clean.equals("ATTACHED_MELON_STEM")) return Plant.MELON;
		if (clean.equals("WHEAT_SEEDS")) return Plant.WHEAT;
		if (clean.equals("PUMPKIN_STEM") || clean.equals("ATTACHED_PUMPKIN_STEM")) return Plant.PUMPKIN;
		for (Plant plant : Plant.values()) {
			if (plant == Plant.EMPTY || plant == Plant.UNKNOWN) continue;
			if (clean.equals(plant.name()) || clean.startsWith(plant.name() + "_STAGE_")) return plant;
		}
		return Plant.UNKNOWN;
	}

	static Result best(Cell[][] bed, Recipe recipe, boolean replace, Tile pinned) {
		int width = bed[0].length, depth = bed.length;
		Result best = null;
		for (int z = 0; z + recipe.size() <= depth; z++) {
			for (int x = 0; x + recipe.size() <= width; x++) {
				if (pinned != null && (pinned.x() != x || pinned.z() != z)) continue;
				Result candidate = at(bed, recipe, replace, x, z);
				if (candidate != null && (best == null || candidate.score() < best.score())) best = candidate;
				if (best != null && best.score() == 0) return best;
			}
		}
		return best;
	}

	private static Result at(Cell[][] bed, Recipe recipe, boolean replace, int x, int z) {
		List<Tile> target = new ArrayList<>(), neighbors = new ArrayList<>(), keep = new ArrayList<>();
		List<Change> changes = new ArrayList<>();
		int size = recipe.size();
		for (int row = z - 1; row <= z + size; row++) {
			for (int col = x - 1; col <= x + size; col++) {
				if (row < 0 || col < 0 || row >= bed.length || col >= bed[0].length) continue;
				Cell cell = bed[row][col];
				Tile tile = new Tile(col, row);
				if (col >= x && col < x + size && row >= z && row < z + size) {
					if (!recipe.soils().contains(cell.soil()) || !canClear(cell, replace)) return null;
					target.add(tile);
					if (cell.plant() != Plant.EMPTY) changes.add(new Change(tile, cell.plant(), Plant.EMPTY));
				} else if (cell.soil() != Soil.BLOCKED) {
					neighbors.add(tile);
				}
			}
		}
		if (recipe.clearNeighbors()) {
			for (Tile tile : neighbors) {
				Cell cell = bed[tile.z()][tile.x()];
				if (!canClear(cell, replace)) return null;
				if (cell.plant() != Plant.EMPTY) changes.add(new Change(tile, cell.plant(), Plant.EMPTY));
			}
			return new Result(List.copyOf(target), List.of(), List.copyOf(changes), Map.of(), changes.size() * REPLACE);
		}

		List<Plant> need = new ArrayList<>();
		for (Plant plant : Plant.values()) {
			for (int i = 0; i < recipe.needs().getOrDefault(plant, 0); i++) need.add(plant);
		}
		int score = changes.size() * REPLACE;
		int[][] costs = new int[need.size()][neighbors.size() + need.size()];
		for (int i = 0; i < need.size(); i++) {
			Arrays.fill(costs[i], MISSING);
			for (int j = 0; j < neighbors.size(); j++) {
				Tile tile = neighbors.get(j);
				Cell cell = bed[tile.z()][tile.x()];
				Plant plant = need.get(i);
				costs[i][j] = cell.plant() == plant ? 0 : canClear(cell, replace) && plant.canPlant(cell.soil())
						? cell.plant() == Plant.EMPTY ? 1 : REPLACE : FORBIDDEN;
			}
		}
		Map<Plant, Integer> missing = new EnumMap<>(Plant.class);
		int[] assignment = assign(costs);
		for (int i = 0; i < assignment.length; i++) {
			int j = assignment[i];
			score += costs[i][j];
			if (j >= neighbors.size()) missing.merge(need.get(i), 1, Integer::sum);
			else {
				Tile tile = neighbors.get(j);
				Plant before = bed[tile.z()][tile.x()].plant();
				if (before == need.get(i)) keep.add(tile);
				else changes.add(new Change(tile, before, need.get(i)));
			}
		}
		return new Result(List.copyOf(target), List.copyOf(keep), List.copyOf(changes), Map.copyOf(missing), score);
	}

	private static boolean canClear(Cell cell, boolean replace) {
		return cell.plant() == Plant.EMPTY || replace && cell.plant().crop();
	}

	/** Minimum-cost assignment of required plants to distinct neighbors, including a dummy slot for each unmet requirement. */
	private static int[] assign(int[][] cost) {
		int rows = cost.length, cols = cost[0].length;
		int[] rowCost = new int[rows + 1], columnCost = new int[cols + 1], matched = new int[cols + 1], prev = new int[cols + 1];
		for (int row = 1; row <= rows; row++) {
			matched[0] = row;
			int[] distance = new int[cols + 1];
			Arrays.fill(distance, Integer.MAX_VALUE);
			boolean[] seen = new boolean[cols + 1];
			int column = 0;
			do {
				seen[column] = true;
				int active = matched[column], step = Integer.MAX_VALUE, next = 0;
				for (int j = 1; j <= cols; j++) {
					if (seen[j]) continue;
					int reduced = cost[active - 1][j - 1] - rowCost[active] - columnCost[j];
					if (reduced < distance[j]) {
						distance[j] = reduced;
						prev[j] = column;
					}
					if (distance[j] < step) {
						step = distance[j];
						next = j;
					}
				}
				for (int j = 0; j <= cols; j++) {
					if (seen[j]) {
						rowCost[matched[j]] += step;
						columnCost[j] -= step;
					} else distance[j] -= step;
				}
				column = next;
			} while (matched[column] != 0);
			do {
				int before = prev[column];
				matched[column] = matched[before];
				column = before;
			} while (column != 0);
		}
		int[] result = new int[rows];
		for (int col = 1; col <= cols; col++) if (matched[col] != 0) result[matched[col] - 1] = col - 1;
		return result;
	}
}
