package dev.skyglass.nav;

import dev.skyglass.ai.RouteText;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.gui.Glass;
import dev.skyglass.nav.RouteLibrary.Saved;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RouteEditScreen extends Screen {
	private final RouteScreen parent;
	private final Saved route;
	private final boolean point;
	private final int index;
	private EditBox name, location, color, radius;
	private boolean loop;
	private String error = "";

	RouteEditScreen(RouteScreen parent, Saved route, boolean point, int index) {
		super(Component.literal(point ? "Edit waypoint" : "Edit route"));
		this.parent = parent; this.route = route; this.point = point; this.index = index; this.loop = route.loop();
	}

	private int panelWidth() { return Math.min(304, width - 18); }
	private int top() { return Math.max(4, (height - 208) / 2); }
	private int left() { return (width - panelWidth()) / 2; }

	@Override protected void init() {
		int y = top();
		Point initial = index >= 0 ? route.points().get(index) : null;
		var here = minecraft.player == null ? net.minecraft.core.BlockPos.ZERO : minecraft.player.blockPosition();
		name = field("Name", point ? initial != null ? initial.name() : route.points().isEmpty() ? "Waypoint" : "" : route.name(), y + 34, 64);
		location = field(point ? "X Y Z" : "Island", point ? initial != null
				? initial.x() + " " + initial.y() + " " + initial.z() : here.getX() + " " + here.getY() + " " + here.getZ() : route.island(), y + 65, 64);
		int rgb = point ? initial == null ? -1 : initial.rgb() : route.color();
		color = field("Color · #RRGGBB", rgb < 0 ? "" : "#%06X".formatted(rgb), y + 96, 7);
		if (!point) {
			radius = field("Reach radius", Double.toString(route.radius()), y + 127, 8);
			addRenderableWidget(Button.builder(Component.literal(loop ? "Loop on" : "Loop off"), b -> {
				loop = !loop; b.setMessage(Component.literal(loop ? "Loop on" : "Loop off"));
			}).bounds(left() + 10, y + 163, 58, 18).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(left() + panelWidth() - 115, y + 163, 52, 18).build());
		addRenderableWidget(Button.builder(Component.literal("Save"), b -> save()).bounds(left() + panelWidth() - 60, y + 163, 50, 18).build());
	}

	private EditBox field(String label, String value, int y, int limit) {
		var box = new EditBox(font, left() + 11, y, panelWidth() - 22, 18, Component.literal(label));
		box.setMaxLength(limit);
		box.setValue(value);
		addRenderableWidget(box);
		return box;
	}

	private void save() {
		try {
			String rgb = color.getValue().strip().replaceFirst("^#", "");
			if (!rgb.isEmpty() && !rgb.matches("[0-9A-Fa-f]{6}")) throw new IllegalArgumentException("Use a six-digit hex color.");
			int tint = rgb.isEmpty() ? -1 : Integer.parseInt(rgb, 16);
			if (point) {
				var raw = location.getValue().trim();
				if (!raw.matches("-?\\d+[,\\s]+-?\\d+[,\\s]+-?\\d+")) throw new IllegalArgumentException("Enter X Y Z as whole numbers.");
				var pts = RouteText.parse(raw);
				if (pts.isEmpty()) throw new IllegalArgumentException("Coordinates are outside the supported range.");
				var loc = pts.getFirst();
				var points = new ArrayList<>(route.points());
				var edited = new Point(loc.x(), loc.y(), loc.z(), name.getValue().strip(), tint);
				if (index < 0) points.add(edited);
				else points.set(index, edited);
				Saved updated = new Saved(route.id(), RouteLibrary.lookup(route.id()) == null ? name.getValue() : route.name(),
						route.island(), route.loop(), route.radius(), route.color(), points);
				parent.saved(updated, true);
			} else {
				String island = location.getValue().strip();
				if (!island.isBlank() && RouteText.island(island) == null) throw new IllegalArgumentException("Enter a SkyBlock island name.");
				if (!radius.getValue().matches("\\d+(?:\\.\\d+)?")) throw new IllegalArgumentException("Enter a reach radius from 0.5 to 24.");
				double reach = Double.parseDouble(radius.getValue());
				if (reach < 0.5 || reach > 24) throw new IllegalArgumentException("Enter a reach radius from 0.5 to 24.");
				parent.saved(new Saved(route.id(), name.getValue(), island, loop, reach, tint, route.points()), false);
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			error = e.getMessage();
		}
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int x = left(), y = top();
		Glass.round(g, x, y, panelWidth(), 208, Ui.R_WINDOW, 0xFA202027);
		g.text(font, getTitle(), x + 11, y + 10, Ui.LABEL, false);
		g.text(font, "Name", x + 11, y + 23, Ui.SECONDARY, false);
		g.text(font, point ? "X Y Z" : "Island · blank for automatic", x + 11, y + 54, Ui.SECONDARY, false);
		g.text(font, "Color · #RRGGBB", x + 11, y + 85, Ui.SECONDARY, false);
		if (!point) g.text(font, "Reach radius", x + 11, y + 116, Ui.SECONDARY, false);
		g.text(font, Texts.fit(font, error, panelWidth() - 22), x + 11, y + 188, Ui.SECONDARY, false);
		super.extractRenderState(g, mx, my, partial);
	}
	@Override public void onClose() { minecraft.gui.setScreen(parent); }
	@Override public boolean isPauseScreen() { return false; }
}
