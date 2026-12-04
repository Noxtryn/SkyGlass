package dev.skyglass.nav;

import dev.skyglass.gui.Glass;
import dev.skyglass.nav.RouteCatalog.Listing;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The route catalog (5.0): the public routes of waypointermod.com, in the look of the waypoint library. With an empty search it
 * shows the picks - one route per material; typing searches the site (half a second after the last key). Install downloads the
 * chosen route into the library. Nothing is asked of the site before the player types or installs.
 */
final class RouteCatalogScreen extends Screen {
	private final RouteScreen parent;
	private List<Listing> rows = RouteCatalog.picks();
	private String query = "", status = "One route per material. Type to search all public routes.";
	private int selected = -1, offset, asked;
	private long searchAt;
	private boolean busy;
	private Button install;

	RouteCatalogScreen(RouteScreen parent) {
		super(Component.literal("Route catalog"));
		this.parent = parent;
	}

	private int panelWidth() { return Math.min(524, width - 18); }
	private int left() { return (width - panelWidth()) / 2; }
	private int visible() { return Math.max(0, (height - 112) / 22); }

	@Override protected void init() {
		int x = left(), w = panelWidth();
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(x + w - 55, 12, 45, 18).build());
		var search = new EditBox(font, x + 10, 35, w - 20, 18, Component.literal("Search"));
		search.setHint(Component.literal("Search waypointermod.com: ruby, fig, relics …"));
		search.setValue(query);
		search.setResponder(s -> {
			if (s.equals(query)) return;
			query = s;
			searchAt = System.currentTimeMillis() + 500;
		});
		addRenderableWidget(search);
		install = addRenderableWidget(Button.builder(Component.literal("Install"), b -> install()).bounds(x + 10, height - 46, 60, 18).build());
	}

	@Override public void tick() {
		if (searchAt == 0 || System.currentTimeMillis() < searchAt) return;
		searchAt = 0;
		selected = -1;
		offset = 0;
		String q = query.strip();
		int mine = ++asked;
		if (q.isEmpty()) {
			rows = RouteCatalog.picks();
			status = "One route per material. Type to search all public routes.";
			return;
		}
		status = "Searching…";
		RouteCatalog.search(q, "").whenComplete((found, failure) -> minecraft.execute(() -> {
			if (mine != asked) return;
			if (failure != null) {
				status = "The catalog could not be reached.";
				return;
			}
			rows = found;
			status = found.isEmpty() ? "No public route for \"" + q + "\"." : found.size() + " route(s), most downloaded first.";
		}));
	}

	private void install() {
		if (busy || selected < 0 || selected >= rows.size()) return;
		Listing pick = rows.get(selected);
		busy = true;
		status = "Downloading \"" + pick.title() + "\"…";
		RouteCatalog.read(pick.id()).whenComplete((imported, failure) -> minecraft.execute(() -> {
			busy = false;
			if (failure != null) {
				Throwable cause = failure.getCause() == null ? failure : failure.getCause();
				status = cause instanceof IllegalArgumentException && cause.getMessage() != null ? cause.getMessage() : "The route could not be downloaded.";
				return;
			}
			try {
				RouteLibrary.putAll(imported);
			} catch (IllegalStateException e) {
				status = e.getMessage();
				return;
			}
			parent.installed(imported);
			status = "Installed \"" + pick.title() + "\" by " + pick.author() + ".";
		}));
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int x = left(), w = panelWidth();
		install.active = !busy && selected >= 0 && selected < rows.size();
		Glass.round(g, x, 6, w, height - 12, Ui.R_WINDOW, 0xFA202027);
		dev.skyglass.settings.App.draw(g, dev.skyglass.settings.App.ROUTE, x + 10, 10, 20, 0xFFFFFFFF);
		g.text(font, "Route catalog", x + 34, 17, Ui.LABEL, false);
		offset = Math.clamp(offset, 0, Math.max(0, rows.size() - visible()));
		for (int i = 0; i < visible() && i + offset < rows.size(); i++) {
			int index = i + offset, y = 58 + i * 22;
			Listing r = rows.get(index);
			Glass.round(g, x + 10, y, w - 20, 20, Ui.R_CONTROL, index == selected ? Ui.argb(64, Ui.accent()) : 0x15FFFFFF);
			String label = r.material().isEmpty() ? r.title() : r.material() + "  ·  " + r.title();
			String sub = "by " + r.author() + "  ·  " + r.zoneName() + "  ·  " + r.points() + " points" + (r.downloads() >= 0 ? "  ·  " + r.downloads() + " ↓" : "");
			g.text(font, Texts.fit(font, label, w / 2 - 22), x + 16, y + 6, Ui.LABEL, false);
			g.text(font, Texts.fit(font, sub, w / 2 - 18), x + w / 2, y + 6, Ui.SECONDARY, false);
		}
		g.text(font, Texts.fit(font, "Routes belong to their authors on waypointermod.com.", w - 100), x + 78, height - 41, Ui.SECONDARY, false);
		g.text(font, Texts.fit(font, status, w - 22), x + 11, height - 21, Ui.SECONDARY, false);
		super.extractRenderState(g, mx, my, partial);
	}

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (dev.skyglass.util.Mc.button(e) != 0 || e.x() < left() + 10 || e.x() >= left() + panelWidth() - 10 || e.y() < 58)
			return super.mouseClicked(e, doubleClick);
		int row = (int) (e.y() - 58) / 22;
		if (row >= visible() || row + offset >= rows.size()) return super.mouseClicked(e, doubleClick);
		selected = row + offset;
		if (doubleClick) install();
		return true;
	}

	@Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
		offset = Math.clamp(offset - (int) Math.signum(sy) * 3, 0, Math.max(0, rows.size() - visible()));
		return true;
	}

	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
