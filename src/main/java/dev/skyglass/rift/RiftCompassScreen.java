package dev.skyglass.rift;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import dev.skyglass.world.Soft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

public final class RiftCompassScreen extends Screen {
	private record Goal(String id, String label, String hint, int color) {}
	private static final Goal[] GOALS = {
		new Goal("terminal", "Kloon terminal", "West Village", 0x59D6FF),
		new Goal("effigy", "Blood Effigy", "Wait for a ready effigy", 0xFF718F),
		new Goal("metal", "Living Metal", "Near ore in Living Cave", 0x78ABFF),
		new Goal("berberis", "Wilted Berberis", "Hold the Farming Wand", 0xC393FF),
		new Goal("puff", "Puff", "Mountaintop", 0x79E6FF),
		new Goal("blob", "Blobbercyst", "Bacte fight", 0x75FFAF),
		new Goal("buttons", "Wooden buttons", "Dreadfarm", 0xFFC45C),
		new Goal("race", "Race checkpoint", "After Gunther's start", 0xFFD45C),
		new Goal("orb", "Motes orb", "Find an orb nearby", 0xFFB36C)
	};
	private final Screen parent;
	private final Button[] rows = new Button[GOALS.length];
	private Button close, stop;
	private String notice = "";

	public RiftCompassScreen(Screen parent) {
		super(Component.literal("Rift routes"));
		this.parent = parent;
	}
	private int span() { return Math.min(380, width - 18); }
	private int stride() { return Math.clamp((height - 82) / rows.length, 13, 28); }
	private int top() { return (height - 68 - rows.length * stride()) / 2; }
	private boolean ready() { return Soft.on() && !Soft.sightOnly() && RiftRun.here(); }

	@Override protected void init() {
		int w = span(), x = (width - w) / 2, y = top();
		close = addWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x + w - 56, y + 8, 46, 17).build());
		stop = addWidget(Button.builder(Component.literal("Stop"), b -> notice = RiftPath.start("stop"))
				.bounds(x + w - 56, y + 44 + stride() * rows.length, 46, 17).build());
		for (int i = 0; i < rows.length; i++) {
			Goal goal = GOALS[i];
			rows[i] = addWidget(Button.builder(Component.literal(goal.label), b -> {
				notice = RiftPath.start(goal.id);
				if (RiftPath.active(goal.id)) minecraft.gui.setScreen(null);
			}).bounds(x + 10, y + 40 + i * stride(), w - 20, stride() - 3).build());
		}
	}

	private void tile(GuiGraphicsExtractor g, Button b, int mx, int my, int color, boolean selected) {
		boolean hot = b.active && (b.isMouseOver(mx, my) || b.isFocused());
		Glass.card(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), Ui.R_CONTROL, hot ? 1f : 0f, selected, color);
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int w = span(), x = (width - w) / 2, y = top();
		int total = 0;
		Vec3[] points = new Vec3[rows.length];
		boolean enabled = ready();
		stop.active = !RiftPath.status().isEmpty();
		Glass.begin();
		try {
			Glass.window(g, x, y, w, 68 + rows.length * stride());
			tile(g, close, mx, my, Ui.MINT, false);
			tile(g, stop, mx, my, 0xFF758A, false);
			for (int i = 0; i < rows.length; i++) {
				Button b = rows[i];
				Goal goal = GOALS[i];
				points[i] = enabled ? RiftMarks.destination(goal.id) : null;
				b.active = points[i] != null;
				if (b.active) total++;
				tile(g, b, mx, my, goal.color, RiftPath.active(goal.id));
				int cy = b.getY() + b.getHeight() / 2;
				if (b.active) Glass.round(g, x + 15, cy - 5, 10, 10, 5, Ui.argb(55, goal.color));
				Glass.round(g, x + 17, cy - 3, 6, 6, 3, b.active ? Ui.argb(255, goal.color) : Ui.TERTIARY);
			}
			double pulse = GlassConfig.get().riftMotion ? RiftLight.phase(System.currentTimeMillis()) : .5;
			for (int i = 0; i < 36; i++) {
				int px = x + 14 + i * (w - 30) / 35;
				int alpha = 54 + (int)(184 * Math.max(0, 1 - Math.abs(pulse - i / 35.0) * 6));
				Glass.round(g, px, y + 31, 3, 2, 1, Ui.argb(alpha, i < 18 ? 0x62F4D6 : 0xB790FF));
			}
		} finally { Glass.end(g); }
		g.text(font, "Rift routes", x + 14, y + 12, Ui.LABEL, false);
		g.text(font, total + "/" + GOALS.length + " ready", x + 90, y + 12, 0xFF75EACD, false);
		g.text(font, "Done", close.getX() + 10, close.getY() + 4, Ui.LABEL, false);
		g.text(font, "Stop", stop.getX() + 10, stop.getY() + 4, stop.active ? 0xFFFF9DA9 : Ui.SECONDARY, false);
		for (int i = 0; i < rows.length; i++) {
			Button b = rows[i];
			Goal goal = GOALS[i];
			int ty = b.getY() + (b.getHeight() - 9) / 2;
			String note = points[i] == null ? goal.hint : Math.round(minecraft.player.position().distanceTo(points[i])) + " m  ›";
			note = Texts.fit(font, note, (w - 48) / 2);
			g.text(font, Texts.fit(font, goal.label, (w - 48) / 2), x + 31, ty, b.active ? Ui.LABEL : Ui.FIELD, false);
			g.text(font, note, x + w - 20 - font.width(note), ty, b.active ? Ui.argb(255, goal.color) : Ui.SECONDARY, false);
		}
		String hint = !enabled ? "Requires Rift ESP outside streamer mode" : !notice.isEmpty() ? notice
				: stop.active ? RiftPath.status() : "Select a detected target to start walking guidance";
		g.text(font, Texts.fit(font, hint, w - 78), x + 14, stop.getY() + 4, Ui.FIELD, false);
	}

	@Override public void onClose() { minecraft.gui.setScreen(parent); }
}
