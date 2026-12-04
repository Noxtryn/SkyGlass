package dev.skyglass.nav;

import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.nav.RouteLibrary.Saved;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class RouteScreen extends Screen {
	private final Screen parent;
	private String selected, query = "", status = "";
	private int point = -1, offset;
	private boolean pointsView;
	private Button open, edit, add, remove, previous, next, sort;

	public RouteScreen(Screen parent) { this(parent, null); }
	public RouteScreen(Screen parent, String selected) {
		super(Component.literal("Waypoints")); this.parent = parent; this.selected = selected; this.pointsView = selected != null;
	}
	private int panelWidth() { return Math.min(524, width - 18); }
	private int left() { return (width - panelWidth()) / 2; }
	private int visible() { return Math.max(0, (height - 135) / 22); }
	private Saved saved() { return RouteLibrary.lookup(selected); }

	@Override protected void init() {
		int x = left(), w = panelWidth();
		button("Library", x + 10, 35, 54, () -> view(false));
		button("Points", x + 68, 35, 52, () -> run(() -> { if (saved() != null) view(true); }));
		button("New route", x + 124, 35, 65, () -> form(false, RouteLibrary.create("New route", Waypoints.island(), List.of())));
		button("Paste import", x + 193, 35, 76, this::fromClipboard);
		button("Catalog", x + 273, 35, 52, () -> minecraft.gui.setScreen(new RouteCatalogScreen(this)));
		button("Done", x + w - 55, 12, 45, this::onClose);
		button("Stop", x + w - 102, 12, 44, () -> { Route.stop(); status = "Route stopped."; });
		button("‹", x + w - 146, 12, 19, () -> { Route.skip(-1); status = Route.status(); });
		button("›", x + w - 124, 12, 19, () -> { Route.skip(1); status = Route.status(); });
		button("Auto-skip", x + w - 73, 35, 63, () -> {
			GlassConfig.get().routeAutoSkip = !GlassConfig.get().routeAutoSkip;
			GlassConfig.save(); status = GlassConfig.get().routeAutoSkip ? "Auto-skip enabled." : "Auto-skip disabled.";
		});
		var search = new EditBox(font, x + 10, 58, w - 20, 18, Component.literal("Search"));
		search.setHint(Component.literal("Search routes or points"));
		search.setValue(query);
		search.setResponder(s -> { query = s; offset = 0; });
		addRenderableWidget(search);
		int bottom = height - 46;
		open = button("Start", x + 10, bottom, 39, () -> run(() -> { if (saved() != null) status = Route.start(saved()); }));
		edit = button("Edit", x + 52, bottom, 39, () -> run(() -> { if (saved() != null) form(pointsView, saved()); }));
		add = button("+ Here", x + 94, bottom, 50, () -> run(() -> {
			if (minecraft.player == null) return;
			Saved route = saved();
			if (route == null || !pointsView) route = RouteLibrary.marker("Waypoint", Waypoints.island(), List.of());
			point = -1;
			form(true, route);
		}));
		remove = button("Delete", x + 147, bottom, 48, this::confirmDelete);
		previous = button("↑", x + 198, bottom, 22, () -> shift(-1));
		next = button("↓", x + 223, bottom, 22, () -> shift(1));
		sort = button("Sort A–Z", x + 248, bottom, 52, this::sort);
		button("Copy JSON", x + w - 72, bottom, 62, () -> run(() -> {
			if (saved() != null) {
				minecraft.keyboardHandler.setClipboard(RouteLibrary.export(saved()));
				status = "Route copied.";
			}
		}));
	}

	private void view(boolean points) {
		pointsView = points; point = -1; offset = 0;
	}

	private Button button(String text, int x, int y, int width, Runnable action) {
		return addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, y, width, 18).build());
	}

	private void run(Runnable action) {
		try { action.run(); } catch (IllegalArgumentException | IllegalStateException e) { status = e.getMessage(); }
	}

	private void fromClipboard() {
		run(() -> {
			String clipboard = minecraft.keyboardHandler.getClipboard();
			String link = RouteCatalog.shareId(clipboard);
			if (link == null) {
				saveImported(RouteImport.read(clipboard, Waypoints.island()));
				return;
			}
			status = "Reading Waypointer catalog…";
			RouteCatalog.read(link).whenComplete((imported, failure) -> minecraft.execute(() -> {
				if (minecraft.gui.screen() != this) return;
				if (failure != null) {
					Throwable cause = failure.getCause() == null ? failure : failure.getCause();
					status = cause.getMessage() == null ? "Could not read the Waypointer catalog." : cause.getMessage();
					return;
				}
				minecraft.gui.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(ok -> {
					if (ok) run(() -> saveImported(imported));
					minecraft.gui.setScreen(this);
				}, Component.literal("Import this catalog route?"), Component.literal(imported.getFirst().name())));
			}));
		});
	}

	private void saveImported(List<Saved> imported) {
		RouteLibrary.putAll(imported);
		selected = imported.getFirst().id(); query = ""; view(false);
		status = "Imported " + imported.size() + " route(s).";
	}

	private List<Saved> routes() {
		return RouteLibrary.all().stream().filter(r -> matches(r.name() + " " + r.island()))
				.sorted(Comparator.comparing(Saved::name, String.CASE_INSENSITIVE_ORDER)).toList();
	}
	private List<Integer> indices(Saved route) {
		if (route == null) return List.of();
		return java.util.stream.IntStream.range(0, route.points().size()).boxed().filter(i -> {
			Point p = route.points().get(i);
			return matches((i + 1) + " " + p.name() + " " + coords(p));
		}).toList();
	}
	private boolean matches(String s) { return s.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT)); }
	private static String coords(Point p) { return p.x() + "  " + p.y() + "  " + p.z(); }

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int x = left(), w = panelWidth();
		Saved route = saved();
		boolean hasPoint = route != null && point >= 0 && point < route.points().size();
		open.active = route != null && !route.points().isEmpty();
		edit.active = route != null && (!pointsView || hasPoint);
		add.active = minecraft.player != null;
		remove.active = edit.active;
		previous.active = pointsView && hasPoint && point > 0;
		next.active = pointsView && hasPoint && point + 1 < route.points().size();
		sort.active = pointsView && route != null && route.points().size() > 1;
		Glass.round(g, x, 6, w, height - 12, Ui.R_WINDOW, 0xFA202027);
		String title = pointsView && route != null ? route.name() : "Waypoint library";
		dev.skyglass.settings.App.draw(g, pointsView ? dev.skyglass.settings.App.ROUTE : dev.skyglass.settings.App.WAYPOINTS,
				x + 10, 10, 20, 0xFFFFFFFF);
		g.text(font, Texts.fit(font, title, w - 188), x + 34, 17, Ui.LABEL, false);
		List<Saved> routes = pointsView ? List.of() : routes();
		List<Integer> indices = pointsView ? indices(route) : List.of();
		int count = pointsView ? indices.size() : routes.size();
		offset = Math.clamp(offset, 0, Math.max(0, count - visible()));
		for (int i = 0; i < visible() && i + offset < count; i++) {
			int index = i + offset, y = 81 + i * 22;
			Saved item = pointsView ? route : routes.get(index);
			Point p = pointsView ? item.points().get(indices.get(index)) : null;
			boolean selectedRow = pointsView ? point == indices.get(index) : item.id().equals(selected);
			Glass.round(g, x + 10, y, w - 20, 20, Ui.R_CONTROL, selectedRow ? Ui.argb(64, Ui.accent()) : 0x15FFFFFF);
			String label = pointsView ? (indices.get(index) + 1) + "   " + p.name() : item.name();
			String sub = pointsView ? coords(p) : item.points().size() + " points  ·  " + (item.island().isBlank() ? "Automatic" : item.island());
			int color = p != null && p.rgb() >= 0 ? p.rgb() : item.color() >= 0 ? item.color() : Ui.accent();
			Glass.round(g, x + 16, y + 6, 8, 8, 4, Ui.argb(255, color));
			g.text(font, Texts.fit(font, label, w / 2 - 30), x + 31, y + 6, Ui.LABEL, false);
			g.text(font, Texts.fit(font, sub, w / 2 - 18), x + w / 2, y + 6, Ui.SECONDARY, false);
		}
		if (count == 0) g.text(font, pointsView ? "Add a point at your position." : "Create a route or import from your clipboard.", x + 13, 89, Ui.SECONDARY, false);
		g.text(font, Texts.fit(font, status, w - 22), x + 11, height - 21, Ui.SECONDARY, false);
		super.extractRenderState(g, mx, my, partial);
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (dev.skyglass.util.Mc.button(e) != 0 || e.x() < left() + 10 || e.x() >= left() + panelWidth() - 10 || e.y() < 81)
			return super.mouseClicked(e, doubleClick);
		int row = (int) (e.y() - 81) / 22;
		if (row >= visible()) return super.mouseClicked(e, doubleClick);
		int index = row + offset;
		if (pointsView) {
			var indices = indices(saved());
			if (index >= indices.size()) return false;
			point = indices.get(index);
			if (doubleClick) form(true, saved());
		} else {
			var routes = routes();
			if (index >= routes.size()) return false;
			selected = routes.get(index).id();
			if (doubleClick) view(true);
		}
		return true;
	}

	@Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
		offset = Math.clamp(offset - (int) Math.signum(sy) * 3, 0,
				Math.max(0, (pointsView ? indices(saved()).size() : routes().size()) - visible()));
		return true;
	}

	private void shift(int step) {
		run(() -> {
			Saved route = saved();
			if (route == null || point < 0 || point + step < 0 || point + step >= route.points().size()) return;
			var points = new ArrayList<>(route.points());
			Collections.swap(points, point, point + step);
			RouteLibrary.put(route.withPoints(points));
			point += step;
		});
	}

	private void sort() {
		run(() -> {
			Saved route = saved();
			var points = new ArrayList<>(route.points());
			points.sort(Comparator.comparing(Point::name, String.CASE_INSENSITIVE_ORDER));
			RouteLibrary.put(route.withPoints(points));
			point = -1;
		});
	}

	private void confirmDelete() {
		Saved route = saved();
		int index = point;
		boolean deletePoint = pointsView;
		if (route == null || deletePoint && (index < 0 || index >= route.points().size())) return;
		minecraft.gui.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(ok -> {
			if (ok) run(() -> {
				if (deletePoint) {
					var points = new ArrayList<>(route.points());
					points.remove(index);
					RouteLibrary.put(route.withPoints(points));
					point = -1;
				} else {
					RouteLibrary.remove(route.id());
					selected = null;
				}
			});
			minecraft.gui.setScreen(this);
		}, Component.literal(deletePoint ? "Delete this waypoint?" : "Delete this route?"), Component.literal(route.name())));
	}
	private void form(boolean editPoint, Saved route) {
		minecraft.gui.setScreen(new RouteEditScreen(this, route, editPoint, editPoint ? point : -1));
	}
	/** Routes that came from the catalog are in the library now. */
	void installed(List<Saved> imported) {
		selected = imported.getFirst().id(); query = ""; view(false);
		status = "Installed " + imported.size() + " route(s) from the catalog.";
	}
	void saved(Saved route, boolean showPoints) {
		RouteLibrary.put(route);
		selected = route.id(); query = ""; view(showPoints); status = "Saved.";
		minecraft.gui.setScreen(this);
	}
	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
