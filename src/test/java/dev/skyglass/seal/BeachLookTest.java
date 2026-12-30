package dev.skyglass.seal;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.look.Easel;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Widget;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A beach ball game as it looks, in both themes: the ring on the ground with the ball's way, the compass around the crosshair and the cards. The pictures lie in build/look. */
class BeachLookTest {
	/** A picture of the world from behind you: 90 degrees wide, from a little above your head. */
	private record Camera(Vec3 at, double pitch, double cx, double cy, double zoom) {
		double[] see(Vec3 p) {
			double x = p.x - at.x, y = p.y - at.y, z = p.z - at.z, c = Math.cos(pitch), s = Math.sin(pitch), depth = z * c - y * s, up = y * c + z * s;
			return depth < 0.1 ? null : new double[] {cx - x / depth * zoom, cy - up / depth * zoom};
		}
	}

	private static BallFlight flight(Vec3 from, Vec3 speed, int ticks) {
		BallFlight f = new BallFlight(new BallMemory());
		Vec3 p = from, v = speed;
		for (int i = 0; i < ticks; i++) {
			f.add(i, p);
			p = p.add(v);
			v = v.add(0, -0.04, 0);
		}
		return f;
	}

	/** One moment of a game as you see it: the ball on its way down, the ring it comes down on a step beside you, the compass and the card. */
	@Test
	void theMoment() throws Exception {
		GlassConfig c = GlassConfig.get();
		String theme = c.theme;
		boolean hides = c.hudHideOnTab;
		c.hudHideOnTab = false;
		try {
			for (String id : new String[] {"glassy", "classic"}) {
				c.theme = id;
				Easel e = Easel.of(640, 360);
				e.world();
				Theme.hud = true;
				Camera cam = new Camera(new Vec3(0, 2.6, -4.2), Math.toRadians(3), 320, 180, 250);
				BeachView.Pen pen = (a, b, argb, width) -> {
					double[] s = cam.see(a), t = cam.see(b);
					if (s != null && t != null) Glass.line(e, (float) s[0], (float) s[1], (float) t[0], (float) t[1], width / 2, argb);
				};
				BallFlight f = flight(new Vec3(-0.3, 2.1, 0.2), new Vec3(-0.035, 0.42, 0.045), 14);
				BallFlight.Landing l = f.down(2.1);
				Vec3 spot = new Vec3(l.at().x, 0, l.at().z);
				Glass.begin();
				BeachView.draw(pen, spot, 0.35, BeachView.SEA, f, 13, l);
				Glass.end(e);
				double[] ball = cam.see(f.where(13)), edge = cam.see(f.where(13).add(0.3, 0, 0));
				float r = (float) Math.abs(ball[0] - edge[0]);
				for (int i = 0; i < 6; i++) dev.skyglass.gui.Fx.arc(e, (float) ball[0], (float) ball[1], r / 2, r, i * 60, 60, new int[] {0xFFE8574A, 0xFFF4F4F4, 0xFF3FA7E0, 0xFFF4F4F4, 0xFFF2C53D, 0xFFF4F4F4}[i]);
				// you stand at 0 0, looking ahead
				BeachView.compass(e, e.font(), (float) -spot.x, (float) spot.z, 0.35f, (float) (l.tick() - 13), BeachView.SEA, "");
				Widget w = BeachView.playing(23, 57);
				w.layout(e.font());
				w.show(e, e.font(), 6, Math.round(e.guiHeight() * 0.66f));
				e.save("beach-moment-" + id);
			}
		} finally {
			Theme.hud = false;
			c.theme = theme;
			c.hudHideOnTab = hides;
		}
	}

	@Test
	void theGame() throws Exception {
		GlassConfig c = GlassConfig.get();
		String theme = c.theme;
		boolean hides = c.hudHideOnTab;
		c.hudHideOnTab = false;
		BallMemory m = new BallMemory();
		m.best = 57;
		m.balls = 9;
		m.treats = 143;
		long now = 1_000_000;
		Widget[] cards = {BeachView.playing(12, 57), BeachView.playing(61, 57), BeachView.giant(38, 27, 3, true, true), BeachView.giant(21, 8, 0, false, false),
				BeachView.over(new BeachBall.Result(new BeachText.End(false, 34, 18, -1), now, false), m, now), BeachView.over(new BeachBall.Result(new BeachText.End(false, 61, 23, -1), now, true), m, now),
				BeachView.ready(false, new BeachView.Place("good", true), 4, 143, m, 99 * 3_600_000L), BeachView.ready(true, new BeachView.Place("ceiling 7 up", false), 1, 1143, m, 200 * 60_000L)};
		try {
			for (String id : new String[] {"glassy", "classic"}) {
				c.theme = id;
				Easel e = Easel.of(960, 600);
				e.world();
				Theme.hud = true;
				float cx = e.guiWidth() / 2f, cy = e.guiHeight() / 2f;
				// left: the world, seen from behind
				Camera cam = new Camera(new Vec3(0, 3.1, -6), Math.toRadians(4), 480, 330, 330);
				BeachView.Pen pen = (a, b, argb, width) -> {
					double[] s = cam.see(a), t = cam.see(b);
					if (s != null && t != null) Glass.line(e, (float) s[0], (float) s[1], (float) t[0], (float) t[1], width / 2, argb);
				};
				Glass.begin();
				Vec3 thrown = new Vec3(0.2, 2.1, 0.1);
				BallFlight f = flight(thrown, new Vec3(-0.045, 0.52, 0.05), 12);
				BallFlight.Landing l = f.down(2.1);
				BeachView.draw(pen, new Vec3(l.at().x, 0, l.at().z), 0.35, BeachView.SEA, f, 11, l);
				BallFlight g = flight(new Vec3(3.2, 2.1, 0.4), new Vec3(0.01, 0.52, 0.01), 20);
				BallFlight.Landing k = g.down(2.1);
				BeachView.draw(pen, new Vec3(k.at().x, 0, k.at().z), 0.35, Hues.GOOD, g, 19, k);
				BallFlight w = flight(new Vec3(-3.4, 2.1, 0.4), new Vec3(-0.06, 0.52, 0.03), 12);
				BallFlight.Landing n = w.down(2.1);
				BeachView.draw(pen, new Vec3(n.at().x, 0, n.at().z), 0.35, Hues.BAD, w, 11, n);
				Glass.end(e);
				// the compass, four times
				float[][] ways = {{1.2f, 1.6f, 18}, {-0.1f, 0.15f, 9}, {-4, -3, 27}, {0.6f, -1.1f, 14}};
				int[] rgb = {BeachView.SEA, Hues.GOOD, BeachView.SEA, Hues.BAD};
				for (int i = 0; i < 4; i++) {
					e.pose().pushMatrix();
					e.pose().translate(-360 + i * 150, 210);
					BeachView.compass(e, e.font(), ways[i][0], ways[i][1], 0.35f, ways[i][2], rgb[i], i == 3 ? "Wall" : "");
					e.pose().popMatrix();
				}
				for (int i = 0; i < cards.length; i++) {
					cards[i].layout(e.font());
					cards[i].show(e, e.font(), i < 4 ? 8 + i * 166 : 8 + (i - 4) * 166, i < 4 ? 8 : 112);
				}
				e.save("beach-" + id);
			}
		} finally {
			Theme.hud = false;
			c.theme = theme;
			c.hudHideOnTab = hides;
		}
	}
}
