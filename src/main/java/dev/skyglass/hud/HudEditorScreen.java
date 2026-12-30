package dev.skyglass.hud;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.settings.SettingsHistory;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * The HUD editor ({@code /skyglass hud}, or HUD > Move HUD elements): every HUD element as a frame over the game. Drag one anywhere (it snaps
 * to the screen edges, the middle and the other elements; hold Shift to place it freely), scroll over it to make it smaller or larger,
 * right-click it to put it back to its own spot. Arrow keys nudge the selected one (Shift: 10 at a time), R puts it back.
 * 2.1 (asked for): only what is on screen right now is listed, so the editor stays clean; "Show all" brings the others as grey stand-ins.
 */
public final class HudEditorScreen extends Screen {
	private final Screen parent;
	private HudLayout.Element selected;
	private HudLayout.Element dragging;
	private SettingsHistory movement;
	private float grabX;
	private float grabY;
	/** Snap lines to draw while dragging: {0, x} vertical, {1, y} horizontal. */
	private final List<int[]> guides = new ArrayList<>();
	/** The two buttons of the help card: x, y, w, h, action (0 reset all, 1 done). */
	private final List<int[]> buttons = new ArrayList<>();
	private static final int SNAP = 5;
	/** What was on screen when the editor opened (the HUD's own cards stop drawing while a screen is open). */
	private final java.util.Set<String> onScreen = new java.util.HashSet<>();
	private boolean showAll;

	public HudEditorScreen(Screen parent) {
		super(Component.literal("HUD editor"));
		this.parent = parent;
		for (HudLayout.Element e : HudLayout.ELEMENTS) if (HudLayout.onScreenInGame(e.id())) onScreen.add(e.id());
	}

	/** Whether the editor lists this element: it is (or was, when the editor opened) on screen - or "Show all" is on. */
	private boolean listed(HudLayout.Element e) {
		return showAll || e.previewWhenIdle() || live(e);
	}

	/** The elements the editor lists. */
	private List<HudLayout.Element> elements() {
		List<HudLayout.Element> out = new ArrayList<>();
		for (HudLayout.Element e : HudLayout.ELEMENTS) if (listed(e)) out.add(e);
		return out;
	}

	/** Shown right now, or (with the editor open) shown when it opened. */
	private boolean live(HudLayout.Element e) {
		return onScreen.contains(e.id()) || HudLayout.visible(e.id());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		// no blur: the HUD has to stay visible; a faint grid and the middle lines
		g.fill(0, 0, width, height, 0x30000000);
		for (int x = 0; x < width; x += 16) g.fill(x, 0, x + 1, height, 0x09FFFFFF);
		for (int y = 0; y < height; y += 16) g.fill(0, y, width, y + 1, 0x09FFFFFF);
		g.fill(width / 2, 0, width / 2 + 1, height, 0x1CFFFFFF);
		g.fill(0, height / 2, width, height / 2 + 1, 0x1CFFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		super.extractRenderState(g, mx, my, partial);
		int accent = GlassConfig.get().accent;
		HudLayout.Element hover = dragging != null ? dragging : at(mx, my);
		for (HudLayout.Element e : order()) {
			HudLayout.Box b = HudLayout.shown(e, width, height);
			int x = Math.round(b.x()), y = Math.round(b.y()), w = Math.max(8, Math.round(b.w())), h = Math.max(8, Math.round(b.h()));
			boolean shown = live(e);
			boolean sel = e == selected;
			boolean hov = e == hover;
			if (!shown) {
				// a stand-in; over a real element it stays faint and wordless, so the real one can still be read
				boolean over = false;
				for (HudLayout.Element o : elements()) {
					if (o == e || !live(o)) continue;
					HudLayout.Box ob = HudLayout.shown(o, width, height);
					if (ob.x() < x + w && ob.x() + ob.w() > x && ob.y() < y + h && ob.y() + ob.h() > y) over = true;
				}
				Glass.round(g, x, y, w, h, 4, over ? 0x28303744 : 0x70303744, over ? 0x28171B22 : 0x70171B22);
				String n = "not shown right now";
				if (!over && w > font.width(n) + 6 && h > 12) g.text(font, n, x + (w - font.width(n)) / 2, y + (h - 8) / 2, 0x90C9D3E3, false);
			}
			g.fill(x, y, x + w, y + h, sel ? Glass.argb(0x24, accent) : hov ? 0x16FFFFFF : 0x08FFFFFF);
			Glass.outline(g, x - 1, y - 1, w + 2, h + 2, 3, sel ? Glass.argb(0xFF, accent) : hov ? 0xFFFFFFFF : 0x88FFFFFF);
			// the name on a small tag above the frame (inside it when there is no room above)
			float sc = HudLayout.scale(e);
			String name = e.name() + (Math.abs(sc - 1f) > 0.01f ? "  " + Math.round(sc * 100) + "%" : "");
			int tw = font.width(name) + 8;
			int tx = Math.max(0, Math.min(width - tw, x));
			int ty = y - 12 >= 0 ? y - 12 : y + 1;
			Glass.round(g, tx, ty, tw, 11, 3, sel ? Glass.argb(0xF0, accent) : 0xD0101418);
			g.text(font, name, tx + 4, ty + 2, sel ? 0xFF0B0F14 : 0xFFFFFFFF, false);
		}
		for (int[] gl : guides) {
			if (gl[0] == 0) g.fill(gl[1], 0, gl[1] + 1, height, Glass.argb(0xC8, accent));
			else g.fill(0, gl[1], width, gl[1] + 1, Glass.argb(0xC8, accent));
		}
		if (dragging == null) help(g, mx, my);
	}

	/** The two buttons at the bottom of the screen (nothing sits in the middle: that is where the fishing countdown lives). */
	private void help(GuiGraphicsExtractor g, int mx, int my) {
		buttons.clear();
		String[] labels = {"Reset all", showAll ? "On screen" : "Show all", "Done"};
		int bw = 62, gap = 8, by = height - 22;
		int w = bw * 3 + gap * 2 + 16 + 18, x = (width - w) / 2;
		Glass.window(g, x, by - 5, w, 24);
		dev.skyglass.gui.Logo.draw(g, x + 6, by - 1, 16);
		int bx = x + 18 + (w - 18 - (bw * 3 + gap * 2)) / 2;
		for (int i = 0; i < 3; i++) {
			int x0 = bx + i * (bw + gap);
			boolean hov = mx >= x0 && my >= by && mx < x0 + bw && my < by + 14;
			Glass.button(g, font, x0, by, bw, 14, labels[i], i == 2, hov ? 1f : 0f);
			buttons.add(new int[] {x0, by, bw, 14, i});
		}
	}

	/** Drawing order: stand-ins of hidden elements first, then the shown ones, the selected one last (on top). */
	private List<HudLayout.Element> order() {
		List<HudLayout.Element> out = new ArrayList<>();
		List<HudLayout.Element> all = elements();
		for (HudLayout.Element e : all) if (!live(e) && e != selected) out.add(e);
		for (HudLayout.Element e : all) if (live(e) && e != selected) out.add(e);
		if (selected != null && listed(selected)) out.add(selected);
		return out;
	}

	/** The element under the mouse: the one drawn on top. */
	private HudLayout.Element at(double mx, double my) {
		List<HudLayout.Element> all = order();
		for (int i = all.size() - 1; i >= 0; i--) if (HudLayout.shown(all.get(i), width, height).contains(mx, my)) return all.get(i);
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		for (int[] b : buttons) {
			if (e.x() < b[0] || e.y() < b[1] || e.x() >= b[0] + b[2] || e.y() >= b[1] + b[3]) continue;
			if (b[4] == 0) {
				var reset = SettingsHistory.hud();
				GlassConfig.get().hudPos.clear(); // back to the default layout
				GlassConfig.get().hudPos.putAll(GlassConfig.defaultHudPos());
				reset.finish();
				GlassConfig.save();
			} else if (b[4] == 1) {
				showAll = !showAll;
				if (selected != null && !listed(selected)) selected = null;
			} else onClose();
			return true;
		}
		HudLayout.Element el = at(e.x(), e.y());
		selected = el;
		if (el == null) return true;
		if (dev.skyglass.util.Mc.button(e) == 1) {
			var reset = SettingsHistory.hud();
			HudLayout.reset(el);
			reset.finish();
			return true;
		}
		if (dev.skyglass.util.Mc.button(e) == 0) {
			HudLayout.Box b = HudLayout.shown(el, width, height);
			movement = SettingsHistory.hud();
			dragging = el;
			grabX = (float) e.x() - b.x();
			grabY = (float) e.y() - b.y();
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(e, dx, dy);
		HudLayout.Box b = HudLayout.shown(dragging, width, height);
		float x = (float) e.x() - grabX;
		float y = (float) e.y() - grabY;
		guides.clear();
		if (!e.hasShiftDown()) {
			x = snapX(dragging, x, b.w());
			y = snapY(dragging, y, b.h());
		}
		HudLayout.moveTo(dragging, x, y, width, height);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		finishMovement();
		if (dragging != null) GlassConfig.save();
		dragging = null;
		guides.clear();
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		HudLayout.Element el = at(mx, my);
		if (el == null) el = selected;
		if (el == null || sy == 0) return true;
		selected = el;
		var resize = SettingsHistory.hud();
		HudLayout.rescale(el, HudLayout.scale(el) + (sy > 0 ? 0.05f : -0.05f), width, height);
		resize.finish();
		GlassConfig.save();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (selected != null) {
			int step = e.hasShiftDown() ? 10 : 1;
			HudLayout.Box b = HudLayout.shown(selected, width, height);
			var edit = SettingsHistory.hud();
			switch (e.key()) {
				case InputConstants.KEY_LEFT -> HudLayout.moveTo(selected, b.x() - step, b.y(), width, height);
				case InputConstants.KEY_RIGHT -> HudLayout.moveTo(selected, b.x() + step, b.y(), width, height);
				case InputConstants.KEY_UP -> HudLayout.moveTo(selected, b.x(), b.y() - step, width, height);
				case InputConstants.KEY_DOWN -> HudLayout.moveTo(selected, b.x(), b.y() + step, width, height);
				case InputConstants.KEY_R, InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE -> HudLayout.reset(selected);
				default -> {
					return super.keyPressed(e);
				}
			}
			edit.finish();
			GlassConfig.save();
			return true;
		}
		return super.keyPressed(e);
	}

	private void finishMovement() {
		if (movement != null) movement.finish();
		movement = null;
	}

	@Override
	public void onClose() {
		finishMovement();
		GlassConfig.save();
		this.minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------------------------------------- snapping --

	private float snapX(HudLayout.Element el, float x, float w) {
		List<Float> lines = new ArrayList<>(List.of(0f, 4f, width / 2f, width - 4f, (float) width));
		for (HudLayout.Element o : elements()) {
			if (o == el) continue;
			HudLayout.Box b = HudLayout.shown(o, width, height);
			lines.add(b.x());
			lines.add(b.x() + b.w());
			lines.add(b.x() + b.w() / 2f);
		}
		float[] best = snap(lines, x, w);
		if (best != null) guides.add(new int[] {0, Math.round(best[1])});
		return best == null ? x : best[0];
	}

	private float snapY(HudLayout.Element el, float y, float h) {
		List<Float> lines = new ArrayList<>(List.of(0f, 4f, height / 2f, height - 4f, (float) height));
		for (HudLayout.Element o : elements()) {
			if (o == el) continue;
			HudLayout.Box b = HudLayout.shown(o, width, height);
			lines.add(b.y());
			lines.add(b.y() + b.h());
			lines.add(b.y() + b.h() / 2f);
		}
		float[] best = snap(lines, y, h);
		if (best != null) guides.add(new int[] {1, Math.round(best[1])});
		return best == null ? y : best[0];
	}

	/** The nearest line one of the three edges (start, middle, end) of a span at {@code pos} of length {@code len} can sit on: {new pos, line}. */
	private static float[] snap(List<Float> lines, float pos, float len) {
		float[] best = null;
		float bestD = SNAP + 0.5f;
		float[] offsets = {0f, len / 2f, len};
		for (float line : lines) {
			for (float off : offsets) {
				float d = Math.abs(pos + off - line);
				if (d < bestD) {
					bestD = d;
					best = new float[] {line - off, line};
				}
			}
		}
		return best;
	}
}
