package dev.skyglass.settings;

import dev.skyglass.config.DashWidget;
import dev.skyglass.config.GlassConfig;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Client-thread history. Capture a gesture at its ends, keeping only the changed values.
 * As with AI undo, a later change from elsewhere wins. A new profile replaces the config. */
public final class SettingsHistory {
	private static final ArrayDeque<List<Runnable>> steps = new ArrayDeque<>();
	private static GlassConfig owner;
	private final GlassConfig config = GlassConfig.get();
	private final Map<Opt, Double> values;
	private final Map<String, Position> positions = positions(config);
	private final Map<String, Integer> keys;
	private final Map<String, List<String>> packs, areas;
	private final List<Tile> tiles;
	private final String theme = config.theme;
	private final int accent = config.accent, tint = config.tint, beam = config.whipColor;

	private record Position(float x, float y, float scale) {
		GlassConfig.HudPos make() {
			var p = new GlassConfig.HudPos();
			p.fx = x;
			p.fy = y;
			p.scale = scale;
			return p;
		}
	}

	private record Tile(String kind, String title, int color, int size, List<String> options) {
		DashWidget make() {
			return new DashWidget(kind, title, color, size, options.toArray(String[]::new));
		}
	}

	private static List<Tile> tiles(GlassConfig c) {
		return c.dashboard == null ? null : c.dashboard.stream().map(t -> new Tile(t.kind, t.title, t.color, t.size, List.copyOf(t.opts))).toList();
	}

	private static Map<String, Position> positions(GlassConfig c) {
		Map<String, Position> out = new HashMap<>();
		c.hudPos.forEach((id, p) -> out.put(id, new Position(p.fx, p.fy, p.scale)));
		return out;
	}

	private SettingsHistory(boolean hudOnly) {
		values = hudOnly ? null : AiSettings.snapshot();
		keys = hudOnly ? null : new HashMap<>(config.keybinds);
		packs = hudOnly ? null : new HashMap<>(config.packMine);
		areas = hudOnly ? null : new HashMap<>(config.areaMemory);
		tiles = hudOnly ? null : tiles(config);
	}

	static SettingsHistory begin() {
		return new SettingsHistory(false);
	}

	public static SettingsHistory hud() {
		return new SettingsHistory(true);
	}

	private static <T> void change(List<Runnable> step, T before, T after, Supplier<T> current, Consumer<T> set) {
		if (!Objects.equals(before, after)) step.add(() -> {
			if (Objects.equals(current.get(), after)) set.accept(before);
		});
	}

	private static <T> void entries(List<Runnable> step, Map<String, T> before, Map<String, T> after) {
		var ids = new HashSet<>(before.keySet());
		ids.addAll(after.keySet());
		for (String id : ids) change(step, before.get(id), after.get(id), () -> after.get(id), old -> {
			if (old == null) after.remove(id);
			else after.put(id, old);
		});
	}

	public void finish() {
		if (config != GlassConfig.get()) return;
		List<Runnable> step = new ArrayList<>();
		var now = positions(config);
		var ids = new HashSet<>(positions.keySet());
		ids.addAll(now.keySet());
		GlassConfig c = config;
		for (String id : ids) change(step, positions.get(id), now.get(id), () -> positions(c).get(id), old -> {
			if (old == null) c.hudPos.remove(id);
			else c.hudPos.put(id, old.make());
		});
		if (values != null) {
			var after = AiSettings.snapshot();
			values.forEach((o, old) -> {
				// Raw colours also cover custom shades with no index in the palette.
				if (o.kind != Opt.Kind.SWATCHES && after.containsKey(o))
					change(step, old, after.get(o), () -> AiSettings.read(o), v -> AiSettings.write(o, v));
			});
			change(step, accent, c.accent, () -> c.accent, v -> c.accent = v);
			change(step, tint, c.tint, () -> c.tint, v -> c.tint = v);
			change(step, beam, c.whipColor, () -> c.whipColor, v -> c.whipColor = v);
			change(step, theme, c.theme, () -> c.theme, v -> c.theme = v);
			entries(step, keys, c.keybinds);
			entries(step, packs, c.packMine);
			entries(step, areas, c.areaMemory);
			change(step, tiles, tiles(c), () -> tiles(c), old -> c.dashboard = old == null ? null : new ArrayList<>(old.stream().map(Tile::make).toList()));
		}
		if (step.isEmpty()) return;
		checkProfile();
		if (steps.size() == 20) steps.removeFirst();
		steps.addLast(step);
	}

	private static void checkProfile() {
		if (owner != GlassConfig.get()) {
			steps.clear();
			owner = GlassConfig.get();
		}
	}

	static boolean available() {
		checkProfile();
		return !steps.isEmpty();
	}

	static void undo() {
		if (!available()) return;
		steps.removeLast().forEach(Runnable::run);
		Opt.dirty = true;
	}
}
