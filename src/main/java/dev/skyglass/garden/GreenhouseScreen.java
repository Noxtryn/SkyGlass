package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.garden.GreenhousePlan.Cell;
import dev.skyglass.garden.GreenhousePlan.Change;
import dev.skyglass.garden.GreenhousePlan.Plant;
import dev.skyglass.garden.GreenhousePlan.Recipe;
import dev.skyglass.garden.GreenhousePlan.Result;
import dev.skyglass.garden.GreenhousePlan.Soil;
import dev.skyglass.garden.GreenhousePlan.Tile;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A live-bed snapshot on the left, mutation requirements and the changes to make on the right. */
final class GreenhouseScreen extends Screen {
	private static final int DONE = 1, SCAN = 2, REFRESH = 3, CHOOSE = 4, TILE = 5, OPTION = 6, REPLACE = 7, CORRECT = 8,
			USE_SCAN = 9, PIN = 10, GUIDE = 11;
	private static final int TARGET = Ui.MINT, KEEP = Ui.GREEN, CHANGE = Ui.ORANGE;
	private static final List<Plant> PLANTS = Arrays.stream(Plant.values()).sorted(Comparator.comparing(p -> p.label)).toList();
	private static final List<Recipe> RECIPES = GreenhousePlan.RECIPES.stream().sorted(Comparator.comparing(r -> r.plant().label)).toList();
	private static Recipe lastGoal = GreenhousePlan.RECIPES.getFirst();

	private enum Panel { PLAN, GOALS, CORRECTIONS }
	private record Layout(int x, int y, int w, int h, int gridX, int gridY, int slot, int sidebar, int sideWidth) { }
	private record Row(String label, String value, int color, Tile tile) { }

	private final Screen parent;
	private final Hits hits = new Hits();
	private final Texts texts = new Texts();
	private final Map<Plant, ItemStack> icons = new EnumMap<>(Plant.class);
	private final Cell[][] empty = new Cell[0][];
	private Cell[][] bed = empty;
	private Recipe goal = lastGoal;
	private Result result;
	private Tile selected, pinned;
	private boolean replace;
	private Panel panel = Panel.PLAN;
	private int scroll, maxScroll;
	private List<Row> rows = List.of();

	GreenhouseScreen(Screen parent) {
		super(Component.literal("Greenhouse Planner"));
		this.parent = parent;
		reload();
	}

	private void reload() {
		Cell[][] scanned = Greenhouse.bed();
		bed = scanned == null ? empty : scanned;
		updatePlan();
	}

	private void updatePlan() {
		result = bed.length == 0 ? null : GreenhousePlan.best(bed, goal, replace, pinned);
		List<Row> content = new ArrayList<>();
		if (goal.clearNeighbors()) content.add(new Row("Leave the surrounding tiles empty", "", Ui.SECONDARY, null));
		for (Plant plant : Plant.values()) {
			int quantity = goal.needs().getOrDefault(plant, 0);
			if (quantity == 0) continue;
			int missing = result == null ? 0 : result.missing().getOrDefault(plant, 0);
			String value = missing == 0 ? quantity + "×" : missing + " missing";
			content.add(new Row(plant.label, value, missing > 0 ? Ui.argb(255, CHANGE) : Ui.SECONDARY, null));
		}
		if (result != null && result.missing().isEmpty()) {
			for (Change change : result.changes()) content.add(new Row(change.label(), change.tile().label(), Ui.argb(255, CHANGE), change.tile()));
		}
		rows = List.copyOf(content);
		scroll = 0;
		Greenhouse.clearMarker();
	}

	private Layout layout() {
		int w = Math.min(640, width - 16), h = Math.min(400, height - 16);
		int x = (width - w) / 2, y = (height - h) / 2;
		int slot = Math.max(10, Math.min(28, Math.min((w - 168) / 10, (h - 84) / 10)));
		int sidebar = x + 24 + slot * 10;
		return new Layout(x, y, w, h, x + 12, y + 57, slot, sidebar, x + w - sidebar - 12);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		Layout l = layout();
		hits.clear();
		Glass.begin();
		try {
			Glass.shadow(g, l.x(), l.y(), l.w(), l.h(), Ui.R_WINDOW, 10, 0x90);
			Glass.round(g, l.x(), l.y(), l.w(), l.h(), Ui.R_WINDOW, 0xFA242429, 0xFA18181D);
			Glass.outline(g, l.x(), l.y(), l.w(), l.h(), Ui.R_WINDOW, 0x2EFFFFFF);
			texts.add("Greenhouse Planner", l.gridX(), l.y() + 14, Ui.LABEL, l.w() >= 410 ? 2 : 1);
			button(g, l.x() + l.w() - 52, l.y() + 12, 40, "Done", DONE, 0, mx, my);
			if (Greenhouse.inGarden()) button(g, l.gridX(), l.y() + 34, 60, "Scan bed", SCAN, 0, mx, my);
			if (bed.length > 0) button(g, l.gridX() + 64, l.y() + 34, 53, "Refresh", REFRESH, 0, mx, my);
			if (bed.length > 0) grid(g, l);
			else {
				int side = l.slot() * 10;
				Controls.group(g, l.gridX(), l.gridY(), side, side, 1f);
				String prompt = Greenhouse.inGarden() ? "Scan two opposite planting tiles to load your bed." : "Open in the Garden to scan a bed.";
				int y = l.gridY() + 12;
				for (String line : Texts.wrap(font, prompt, side - 20)) {
					texts.add(line, l.gridX() + 10, y, Ui.SECONDARY);
					y += 12;
				}
			}
			if (panel == Panel.PLAN) plan(g, l, mx, my);
			else options(g, l, mx, my);
		} finally {
			Glass.end(g);
		}
		drawPlants(g, l);
		texts.flush(g, font);
	}

	private void grid(GuiGraphicsExtractor g, Layout l) {
		for (int row = 0; row < bed.length; row++) {
			for (int col = 0; col < bed[row].length; col++) {
				Tile tile = new Tile(col, row);
				Cell cell = bed[row][col];
				int x = l.gridX() + col * l.slot(), y = l.gridY() + row * l.slot(), size = l.slot() - 2;
				int color = tileColor(tile);
				Glass.round(g, x, y, size, size, 4, color == 0 ? cell.soil() == Soil.BLOCKED ? 0x09FFFFFF : 0x20FFFFFF : Ui.argb(0x33, color));
				if (color != 0 || tile.equals(selected)) Glass.outline(g, x, y, size, size, 4, Ui.argb(0xDD, tile.equals(selected) ? Ui.accent() : color));
				if (cell.soil() != Soil.BLOCKED) hits.add(x, y, size, size, TILE, row * bed[0].length + col, null);
			}
		}
		int y = Math.min(l.y() + l.h() - 16, l.gridY() + bed.length * l.slot() + 6);
		if (selected != null) {
			Cell cell = bed[selected.z()][selected.x()];
			String label = selected.label() + " · " + cell.plant().label + (Greenhouse.corrected(selected) ? " · edited" : "");
			texts.add(Texts.fit(font, label, l.slot() * 10), l.gridX(), y, Ui.LABEL);
		} else {
			int x = l.gridX();
			for (String label : List.of("Target", "Keep", "Change")) {
				texts.add(label, x, y, Ui.argb(255, label.equals("Target") ? TARGET : label.equals("Keep") ? KEEP : CHANGE));
				x += font.width(label) + 10;
			}
		}
	}

	private int tileColor(Tile tile) {
		if (result == null) return 0;
		if (result.target().contains(tile)) return TARGET;
		if (result.keep().contains(tile)) return KEEP;
		if (result.missing().isEmpty()) for (Change change : result.changes()) if (change.tile().equals(tile)) return CHANGE;
		return 0;
	}

	private void drawPlants(GuiGraphicsExtractor g, Layout l) {
		for (int row = 0; row < bed.length; row++) {
			for (int col = 0; col < bed[row].length; col++) {
				Cell cell = bed[row][col];
				if (cell.soil() == Soil.BLOCKED || cell.plant() == Plant.EMPTY) continue;
				int x = l.gridX() + col * l.slot(), y = l.gridY() + row * l.slot();
				ItemStack icon = icons.computeIfAbsent(cell.plant(), plant -> {
					ItemStack stack = Icons.of(plant.name());
					return stack == null ? ItemStack.EMPTY : stack;
				});
				if (icon.isEmpty() || l.slot() < 18) {
					String mark = cell.plant() == Plant.UNKNOWN ? "?" : cell.plant().label.substring(0, 1);
					texts.add(mark, x + (l.slot() - 2 - font.width(mark)) / 2, y + (l.slot() - 10) / 2, Ui.SECONDARY);
				} else g.item(icon, x + (l.slot() - 18) / 2, y + (l.slot() - 18) / 2);
			}
		}
	}

	private void plan(GuiGraphicsExtractor g, Layout l, int mx, int my) {
		int x = l.sidebar(), w = l.sideWidth(), y = l.y() + 34;
		button(g, x, y, w, Texts.fit(font, goal.plant().label + "  ›", w - 12), CHOOSE, 0, mx, my);
		String ground = String.join(" / ", goal.soils().stream().map(soil -> soil.label).toList());
		if (goal.size() > 1) ground += " · " + goal.size() + "×" + goal.size();
		texts.add(Texts.fit(font, ground, w), x, y + 22, Ui.SECONDARY);
		if (bed.length > 0) {
			button(g, x, y + 35, w, replace ? "Replace regular crops: On" : "Preserve existing crops", REPLACE, 0, mx, my);
			if (selected != null) {
				button(g, x, y + 56, w / 2 - 3, "Correct tile", CORRECT, 0, mx, my);
				button(g, x + w / 2, y + 56, w - w / 2, pinned == null ? "Target here" : "Best spot", PIN, 0, mx, my);
			}
		}
		int statusY = y + (bed.length == 0 ? 37 : selected == null ? 57 : 78);
		String status = bed.length == 0 ? "Required neighbors" : result == null ? "No available target soil"
				: !result.missing().isEmpty() ? "More space or ingredients needed" : result.changes().isEmpty() ? "Ready for a growth cycle"
						: result.changes().size() + " changes · select a step to mark it";
		texts.add(Texts.fit(font, status, w), x, statusY, Ui.LABEL);
		int top = statusY + 13, bottom = l.y() + l.h() - 12;
		if (result != null && result.missing().isEmpty() && result.changes().isEmpty() && bed.length > 0) {
			button(g, x, top, w, "Mark target in world", GUIDE, 0, mx, my);
			maxScroll = 0;
			return;
		}
		rowBounds(rows.size(), top, bottom, 16);
		for (int i = scroll; i < rows.size() && top + 16 <= bottom; i++, top += 16) {
			Row row = rows.get(i);
			if (row.tile() != null) {
				Glass.round(g, x, top, w, 14, 4, Ui.argb(24, CHANGE));
				hits.add(x, top, w, 14, GUIDE, 1, row.tile());
			}
			int value = font.width(row.value());
			texts.add(Texts.fit(font, row.label(), w - value - 11), x + 3, top + 3, Ui.LABEL);
			texts.add(row.value(), x + w - value - 3, top + 3, row.color());
		}
	}

	private void options(GuiGraphicsExtractor g, Layout l, int mx, int my) {
		int x = l.sidebar(), w = l.sideWidth(), y = l.y() + 34;
		button(g, x, y, w, panel == Panel.GOALS ? "‹ Mutations" : "‹ Set observed plant", CHOOSE, 0, mx, my);
		if (panel == Panel.CORRECTIONS) button(g, x, y + 19, w, "Use scan result", USE_SCAN, 0, mx, my);
		int first = y + (panel == Panel.GOALS ? 20 : 39), bottom = l.y() + l.h() - 12;
		int count = panel == Panel.GOALS ? RECIPES.size() : PLANTS.size();
		rowBounds(count, first, bottom, 17);
		for (int i = scroll; i < count && first + 17 <= bottom; i++, first += 17) {
			Plant plant = panel == Panel.GOALS ? RECIPES.get(i).plant() : PLANTS.get(i);
			button(g, x, first, w, Texts.fit(font, plant.label, w - 10), OPTION, i, mx, my);
		}
	}

	private void rowBounds(int count, int top, int bottom, int rowHeight) {
		maxScroll = Math.max(0, count - Math.max(1, (bottom - top) / rowHeight));
		scroll = Math.clamp(scroll, 0, maxScroll);
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int kind, int index, int mx, int my) {
		Controls.button(g, font, texts, x, y, w, Controls.CONTROL_H, Texts.fit(font, label, w - 8), Controls.Style.TINTED,
				mx >= x && mx < x + w && my >= y && my < y + Controls.CONTROL_H ? 1f : 0f, 1f);
		hits.add(x, y, w, Controls.CONTROL_H, kind, index, null);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int hit = hits.find(event.x(), event.y());
		if (dev.skyglass.util.Mc.button(event) != 0 || hit < 0) return super.mouseClicked(event, doubleClick);
		switch (hits.kind(hit)) {
			case DONE -> onClose();
			case SCAN -> Greenhouse.beginScan(parent);
			case REFRESH -> { Greenhouse.refresh(); reload(); }
			case CHOOSE -> { panel = panel == Panel.PLAN ? Panel.GOALS : Panel.PLAN; scroll = 0; }
			case CORRECT -> { panel = Panel.CORRECTIONS; scroll = 0; }
			case USE_SCAN -> correct(null);
			case REPLACE -> { replace = !replace; updatePlan(); }
			case PIN -> { pinned = pinned == null ? selected : null; updatePlan(); }
			case TILE -> {
				int index = hits.index(hit);
				selected = new Tile(index % bed[0].length, index / bed[0].length);
			}
			case OPTION -> {
				if (panel == Panel.GOALS) {
					goal = lastGoal = RECIPES.get(hits.index(hit));
					pinned = null;
					panel = Panel.PLAN;
					updatePlan();
				} else correct(PLANTS.get(hits.index(hit)));
			}
			case GUIDE -> {
				Tile tile = hits.index(hit) == 0 ? result.target().getFirst() : (Tile) hits.ref(hit);
				Greenhouse.show(tile, hits.index(hit) == 0 ? TARGET : CHANGE);
				minecraft.gui.setScreen(null);
			}
		}
		return true;
	}

	private void correct(Plant plant) {
		if (selected == null) return;
		Greenhouse.correct(selected, plant);
		panel = Panel.PLAN;
		reload();
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (mx < layout().sidebar() || sy == 0 || maxScroll == 0) return false;
		scroll = Math.clamp(scroll + (sy > 0 ? -1 : 1), 0, maxScroll);
		return true;
	}

	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
