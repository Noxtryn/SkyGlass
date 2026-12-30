package dev.skyglass.nav;

import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Spring;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

/**
 * The route's HUD card (docs/ROUTES-DASHBOARD.md, R5): one card that is as large as it needs to be.
 * <ul>
 * <li><b>In rhythm</b> - you reach waypoint after waypoint and the next one is near: a small pill. A ring that fills with the
 * route, an arrow in it that points at the next waypoint, the distance, and the lap's time.</li>
 * <li><b>Away from it</b> - the next waypoint is far, or you reached none for a while: the card grows. The same ring, larger, the
 * waypoint's name, the distance large, and "Back to the route" when you have left it.</li>
 * </ul>
 * It grows and shrinks on a spring. Hidden while a menu of the game or the routes window is open. It is the HUD element "route":
 * moved and scaled in the HUD editor like every card, and switched with the route HUD's own switch.
 * <p>One glass pane and a few quads in one batch; the words are built when the numbers change, not every frame.
 */
final class RouteHud {
	private RouteHud() {
	}

	/** Closer than this and reached something lately: in rhythm. */
	static final double NEAR = 28, LOST = 45;
	static final long RHYTHM_MS = 25_000;

	private static final Spring grow = new Spring(1f);
	private static final Texts texts = new Texts();
	private static long frameAt;
	// the words, and what they were built from
	/** The large card's three lines (name, far, count) and the small one's two (lap: the distance, small: where you are and the lap's time). */
	private static String name = "", far = "", count = "", lap = "", small = "";
	private static int builtFor = -1, builtDist = -1, builtLapS = -1;
	private static Object builtRoute;
	private static boolean builtOff, builtLapShown;

	/** Whether the card is the small pill: the next waypoint is near and one was reached not long ago. */
	static boolean inRhythm(double distance, long sinceReached) {
		return distance <= NEAR && sinceReached <= RHYTHM_MS;
	}

	/** Whether you have left the route: far from its next waypoint and nothing reached for a while. */
	static boolean off(double distance, long sinceReached) {
		return distance > LOST && sinceReached > RHYTHM_MS;
	}

	/** "1:42" (minutes and seconds); "–" before a lap was timed. */
	static String clock(long ms) {
		if (ms < 0) return "–";
		long s = ms / 1000;
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	/** Where the next waypoint is, as an angle on the screen: 0 straight ahead, 90 to your right, in degrees. */
	static float bearing(double dx, double dz, float yaw) {
		double to = Math.toDegrees(Math.atan2(-dx, dz));
		return (float) (((to - yaw) % 360 + 540) % 360 - 180);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** {@code lapMs}: how long the running lap has taken; {@code lastLap}: the last full lap's time (0: none yet). */
	static void render(GuiGraphicsExtractor g, RouteLibrary.Saved route, List<Point> points, int next, int number, long reachedAt, long lapMs, long lastLap) {
		Minecraft mc = Minecraft.getInstance();
		var screen = mc.gui.screen();
		if (screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> || screen instanceof RouteScreen) return;
		Point target = points.get(next);
		Vec3 me = mc.player.position();
		double dx = target.x() + 0.5 - me.x, dy = target.y() + 0.5 - me.y, dz = target.z() + 0.5 - me.z;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		long now = System.currentTimeMillis(), since = reachedAt <= 0 ? Long.MAX_VALUE / 2 : now - reachedAt;
		boolean off = off(dist, since);
		grow.target(inRhythm(dist, since) ? 0f : 1f);
		float s = grow.update(frameAt == 0 ? 0f : Math.min(0.1f, (now - frameAt) / 1000f));
		frameAt = now;

		Font font = mc.font;
		int d = (int) Math.round(dist), lapS = (int) (lapMs / 1000);
		boolean lapShown = lastLap > 0 && lapMs < 6000 && !off; // a lap was just finished: its time stands in the name's place for a moment
		if (builtRoute != route || builtFor != next * 1000 + number || builtDist != d || builtLapS != lapS || builtOff != off || builtLapShown != lapShown) { // the words, only when a number changed
			builtRoute = route;
			builtFor = next * 1000 + number;
			builtDist = d;
			builtLapS = lapS;
			builtOff = off;
			builtLapShown = lapShown;
			String up = Math.abs(dy) > 3 ? (dy > 0 ? " ↑" : " ↓") + Math.round(Math.abs(dy)) : "";
			far = d + " m";
			count = Texts.fit(font, number + " / " + points.size() + "  ·  " + clock(lapMs) + up, 94);
			lap = Texts.fit(font, far + up, 70);
			small = Texts.fit(font, number + "/" + points.size() + " · " + clock(lapMs), 70);
			String label = target.name().isBlank() || target.name().matches("\\d{1,4}") ? route.name() : target.name();
			name = off ? "Back to the route" : lapShown ? "Lap " + clock(lastLap) : Texts.fit(font, label, 94);
		}

		int w = Math.round(lerp(106, 150, s)), h = Math.round(lerp(26, 56, s));
		int x = 8, y = 92;
		float cx = x + lerp(13, 27, s), cy = y + h / 2f, rOut = lerp(9, 18, s), rIn = rOut - lerp(2.4f, 3.4f, s);
		int rgb = target.rgb() >= 0 ? target.rgb() : route.color() >= 0 ? route.color() : GlassConfig.get().accent & 0xFFFFFF;
		float pulse = dev.skyglass.gui.Fx.none() || since > 450 ? 0f : 1f - since / 450f; // a waypoint was just reached: the ring lights up
		HudLayout.begin(g, "route", x, y, w, h);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, w, h, Math.min(h / 2, 12), 1f, off ? Ui.ORANGE & 0xFFFFFF : rgb & 0xFFFFFF);
				dev.skyglass.ui.Bands.field(g, x, y, w, h, Math.min(h / 2, 12), off ? Ui.ORANGE : rgb, 1f); // 7.12.2026: in the waypoint's colour, as every head
				Glass.ring(g, cx, cy, rIn, rOut, 0x30FFFFFF);
				arc(g, cx, cy, rIn, rOut, (number - 1) / (float) points.size(), Glass.lerp(0xFF000000 | rgb, 0xFFFFFFFF, pulse * .7f));
				arrow(g, cx, cy, rIn * .78f, bearing(dx, dz, mc.player.getYRot()), off ? 0xFF000000 | Ui.ORANGE : 0xFFFFFFFF);
			} finally {
				Glass.end(g);
			}
			int tx = Math.round(cx + rOut + 7);
			if (s > 0.5f) { // the large card: name, the distance large, where you are in the route and the lap
				float a = (s - 0.5f) * 2f;
				texts.add(name, tx, y + 7, Ui.fade(off ? 0xFF000000 | Ui.ORANGE : lapShown ? 0xFF000000 | Ui.GREEN : 0xFF000000 | dev.skyglass.ui.Bands.bandName(rgb), a));
				texts.add(far, tx, y + 19, Ui.fade(Ui.LABEL, a), 2);
				texts.add(count, tx, y + 40, Ui.fade(Ui.SECONDARY, a));
			} else {
				float a = (0.5f - s) * 2f;
				texts.add(lap, tx, y + 5, Ui.fade(lapShown ? 0xFF000000 | Ui.GREEN : 0xFF000000 | dev.skyglass.ui.Bands.bandName(rgb), a));
				texts.add(small, tx, y + 15, Ui.fade(Ui.SECONDARY, a));
			}
			texts.flush(g, font);
		} finally {
			HudLayout.end(g);
		}
	}

	/** The filled part of the ring, from the top clockwise. */
	private static void arc(GuiGraphicsExtractor g, float cx, float cy, float rIn, float rOut, float frac, int color) {
		frac = Ui.clamp01(frac);
		if (frac <= 0.001f) return;
		int steps = Math.max(2, Math.round(40 * frac));
		float px = 0, py = -1;
		for (int i = 1; i <= steps; i++) {
			double a = Math.PI * 2 * frac * i / steps;
			float nx = (float) Math.sin(a), ny = (float) -Math.cos(a);
			Glass.quad(g, cx + px * rIn, cy + py * rIn, color, cx + px * rOut, cy + py * rOut, color, cx + nx * rOut, cy + ny * rOut, color, cx + nx * rIn, cy + ny * rIn, color);
			px = nx;
			py = ny;
		}
	}

	/** An arrowhead in the ring that points {@code degrees} to the right of straight ahead. */
	private static void arrow(GuiGraphicsExtractor g, float cx, float cy, float size, float degrees, int color) {
		double a = Math.toRadians(degrees);
		float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
		// tip, right wing, notch, left wing - turned clockwise by the angle (two triangles, both the way round a rectangle is)
		float wing = size * .72f, low = size * .62f, notch = size * .22f;
		float tx = cx + size * sin, ty = cy - size * cos;
		float rx = cx + wing * cos - low * sin, ry = cy + wing * sin + low * cos;
		float nx = cx - notch * sin, ny = cy + notch * cos;
		float lx = cx - wing * cos - low * sin, ly = cy - wing * sin + low * cos;
		Glass.quad(g, tx, ty, color, rx, ry, color, nx, ny, color, nx, ny, color);
		Glass.quad(g, tx, ty, color, nx, ny, color, lx, ly, color, lx, ly, color);
	}
}
