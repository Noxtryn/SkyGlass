package dev.skyglass.seal;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.planner.PlannerStore;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What you see of a beach ball game (27.12.2026): the ring on the ground where the ball comes down - a second one closes on it as it falls -, its way through the air, the
 * same as a small compass around the crosshair for when you look up, and a card with the bounces and what they bring. Green: you stand right. Red: a wall, a ceiling or
 * no ground is in the way.
 */
public final class BeachView {
	private BeachView() {
	}

	/** The colour of the event. */
	static final int SEA = 0x4FC3F7;
	/** GUI pixels for a block in the compass, and how far out it goes. */
	private static final float BLOCK = 16, REACH = 46;
	private static final long AFTER_MS = 9000;

	private static Vec3 drawn;
	private static long drawnAt;

	private static int color(BeachBall.Game g, boolean right) {
		return g.way != BeachBall.Way.FREE ? Hues.BAD : right ? Hues.GOOD : SEA;
	}

	/** The spot as it is drawn: it slides there while the first places of a flight still move it a little. */
	private static Vec3 slide(Vec3 to) {
		long now = System.nanoTime();
		double dt = Math.min(0.1, (now - drawnAt) / 1e9);
		drawnAt = now;
		drawn = drawn == null || drawn.distanceToSqr(to) > 16 || dt >= 0.1 ? to : drawn.add(to.subtract(drawn).scale(Math.min(1, dt * 16)));
		return drawn;
	}

	// ------------------------------------------------------------------------------------------------------- in the world

	public static void emit() {
		BeachBall.Game g = BeachBall.game();
		Minecraft mc = Minecraft.getInstance();
		if (g == null || g.spot == null || !g.up() || mc.player == null || !GlassConfig.get().sealBall) return;
		draw(Gizmos::line, slide(g.spot), g.zone(), color(g, g.off(mc.player.position()) <= g.zone()), g.track.flight(), BeachBall.now(), g.down);
	}

	/** A line in the world: from, to, colour, width in pixels. */
	interface Pen {
		void line(Vec3 a, Vec3 b, int argb, float width);
	}

	static void draw(Pen pen, Vec3 spot, double zone, int rgb, BallFlight f, double now, BallFlight.Landing l) {
		Vec3 at = spot.add(0, 0.06, 0);
		ring(pen, at, zone, 0xFF000000 | rgb, 4f, 24);
		double left = l == null ? 0 : l.tick() - now;
		if (left <= 0) return;
		ring(pen, at, zone + Math.min(left, 40) * 0.05, 0xA0000000 | rgb, 2f, 32);
		// its way: brighter the closer it is to you
		Vec3 a = f.where(now);
		int n = Math.clamp((int) Math.ceil(left / 2), 1, 20);
		for (int i = 1; i <= n; i++) {
			Vec3 b = f.where(now + left * i / n);
			pen.line(a, b, 0x40 + 0x90 * i / n << 24 | rgb, 2f);
			a = b;
		}
		pen.line(a, at, 0x50000000 | rgb, 1.5f); // from your head down to the ring
	}

	private static void ring(Pen pen, Vec3 c, double r, int argb, float width, int parts) {
		Vec3 a = new Vec3(c.x + r, c.y, c.z);
		for (int i = 1; i <= parts; i++) {
			double t = Math.PI * 2 * i / parts;
			Vec3 b = new Vec3(c.x + Math.cos(t) * r, c.y, c.z + Math.sin(t) * r);
			pen.line(a, b, argb, width);
			a = b;
		}
	}

	// ------------------------------------------------------------------------------------------------------- on the screen

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.gui.screen() != null) return;
		GlassConfig cfg = GlassConfig.get();
		BeachBall.Game game = BeachBall.game();
		if (game != null && game.spot != null && game.up() && cfg.sealBall && cfg.sealGuide) {
			Vec3 me = mc.player.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)), to = drawn == null ? game.spot : drawn;
			double yaw = Math.toRadians(mc.player.getYRot()), dx = to.x - me.x, dz = to.z - me.z;
			float right = (float) -(Math.cos(yaw) * dx + Math.sin(yaw) * dz), ahead = (float) (Math.cos(yaw) * dz - Math.sin(yaw) * dx);
			float left = game.down == null ? -1 : (float) (game.down.tick() - BeachBall.now());
			compass(g, mc.font, right, ahead, (float) game.zone(), left, color(game, Math.hypot(dx, dz) <= game.zone()), game.way.word);
		}
		if (!cfg.sealCard) return;
		long now = System.currentTimeMillis();
		if (card == null || now - cardAt > 100) {
			cardAt = now;
			card = build(mc, now);
			if (card != null) card.layout(mc.font);
		}
		if (card != null && !card.isEmpty()) card.show(g, mc.font, 6, Math.max(4, g.guiHeight() - 230)); // it ends right over the chat (its ten lines begin 130 above the bottom)
	}

	/**
	 * The way to the spot as seen from above, ahead is up: the small circle is where you have to stand, the dot is the spot. The arc runs down with the time.
	 *
	 * @param right how many blocks it is to your right, {@code ahead} how many ahead of you
	 * @param left the ticks until it comes down; below 0: not known
	 */
	static void compass(GuiGraphicsExtractor g, Font font, float right, float ahead, float zone, float left, int rgb, String word) {
		float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f, x = right * BLOCK, y = -ahead * BLOCK, far = (float) Math.hypot(x, y), r = Math.max(6, zone * BLOCK);
		if (far > REACH) {
			x *= REACH / far;
			y *= REACH / far;
			far = REACH;
		}
		boolean there = far <= r;
		Fx.arc(g, cx, cy, r, 1.5f, 0, 360, (there ? 0xFF000000 : 0x70000000) | (there ? rgb : 0xFFFFFF));
		if (left > 0) Fx.arc(g, cx, cy, r + 4.5f, 2f, 0, Math.min(1, left / 30) * 360, 0xE0000000 | rgb);
		if (!there) {
			float from = (r + 7) / far, to = (far - 5) / far;
			if (to > from) Glass.line(g, cx + x * from, cy + y * from, cx + x * to, cy + y * to, 1.5f, 0x90000000 | rgb);
			Fx.arc(g, cx + x, cy + y, 2, 4, 0, 360, 0xFF000000 | rgb);
		}
		if (!word.isEmpty()) Fx.textCentered(g, font, word, cx, cy + REACH + 10, 1f, 0xFF000000 | Hues.BAD);
	}

	// ------------------------------------------------------------------------------------------------------- the card

	private static Widget card;
	private static long cardAt;

	private static Widget build(Minecraft mc, long now) {
		BeachBall.Game g = BeachBall.game();
		BallMemory m = BeachBall.memory();
		if (g != null) {
			if (!g.giant) return playing(g.bounces(), m.best);
			return giant(g.bounces(), Math.max(0, BeachText.GIANT_TIME - (now - g.at) / 1000), g.heads.size(), g.mine, g.heads.contains(mc.player.getId()));
		}
		BeachBall.Result r = BeachBall.result();
		if (r != null && now - r.at() < AFTER_MS) return over(r, m, now);
		int held = held(mc.player);
		if (held == 0) return null;
		if (now - lookedAt > 500) {
			lookedAt = now;
			place = place(mc, m);
		}
		return ready(held == 2, place, count(mc.player, held), PlannerStore.have(BeachText.TREAT), m, SealYear.slot(now).running(now) ? SealYear.slot(now).end() - now : 0);
	}

	static Widget playing(int bounces, int best) {
		int treats = BeachText.treats(bounces), next = BeachText.toNext(bounces);
		Widget w = Widget.of("beach", Signs.FISH, SEA, "Beach Ball", 156).hero(String.valueOf(bounces), bounces == 1 ? "bounce" : "bounces").heroColor(0xFF000000 | (next == 0 ? Hues.GOOD : SEA));
		w.bar(null, "Treats", Ui.FIELD, String.valueOf(treats), "of 20", Math.min(1, bounces / (float) BeachText.ENOUGH), next == 0 ? Hues.GOOD : SEA).sign(Signs.STAR, SEA);
		if (next > 0) w.row("Next treat", "in " + next).sign(Signs.UP);
		else w.row("All treats", "done").sign(Signs.CHECK, Hues.GOOD);
		if (best > 0) w.row("Best", String.valueOf(Math.max(best, bounces)), bounces > best ? "new" : "").sign(Signs.TROPHY, Hues.MONEY);
		return w;
	}

	static Widget giant(int bounces, long left, int players, boolean mine, boolean hit) {
		Widget w = Widget.of("beach", Signs.FISH, SEA, "Giant Beach Ball", 156).trailing(String.format(Locale.ROOT, "0:%02d", left), left < 10 ? 0xFF000000 | Hues.BAD : Ui.SECONDARY)
				.hero(String.valueOf(bounces), bounces == 1 ? "bounce" : "bounces").heroColor(0xFF000000 | SEA);
		if (mine) {
			int more = BeachText.nextCrowd(players);
			w.row("Players", String.valueOf(players), BeachText.crowdTreats(players) + " treats").sign(Signs.PEOPLE);
			if (more > 0) w.row("With " + more, "", BeachText.crowdTreats(more) + " treats").sign(Signs.UP);
		} else if (hit) w.row("Your treat", "safe").sign(Signs.CHECK, Hues.GOOD);
		else w.row("Bounce it once", "1 treat").sign(Signs.STAR, SEA);
		return w;
	}

	static Widget over(BeachBall.Result r, BallMemory m, long now) {
		BeachText.End e = r.end();
		Widget w = Widget.of("beach", Signs.FISH, SEA, e.giant() ? "Giant Beach Ball" : "Beach Ball", 156);
		if (e.treats() >= 0) w.hero("+" + e.treats(), e.treats() == 1 ? "treat" : "treats").heroColor(0xFF000000 | Hues.GOOD);
		w.row("Bounces", String.valueOf(e.bounces()), r.best() ? "best" : "").sign(Signs.UP).extraColor(0xFF000000 | Hues.MONEY);
		// the mixin adds three to every game: without them it was not active
		if (!e.giant() && e.treats() >= 0 && e.treats() == BeachText.treats(e.bounces())) w.row("Blended Fish Mixin", "", "+3 each").sign(Signs.POTION);
		w.row("This year", String.format(Locale.ROOT, "%,d", m.treats), m.balls + (m.balls == 1 ? " ball" : " balls")).sign(Signs.CALENDAR);
		return w;
	}

	static Widget ready(boolean giant, Place p, int balls, long treats, BallMemory m, long left) {
		Widget w = Widget.of("beach", Signs.FISH, SEA, giant ? "Giant Beach Ball" : "Beach Ball", 156).trailing(left > 0 ? time(left) : "");
		w.row("Place", p.word()).sign(p.good() ? Signs.CHECK : Signs.PIN, p.good() ? Hues.GOOD : Hues.BAD);
		if (balls > 1) w.row("Balls", String.valueOf(balls)).sign(Signs.BAG);
		w.row("Fishy Treats", String.format(Locale.ROOT, "%,d", treats)).sign(Signs.STAR, SEA);
		if (m.best > 0 && !giant) w.row("Best", String.valueOf(m.best), "bounces").sign(Signs.TROPHY, Hues.MONEY);
		return w;
	}

	/** "4d 3h", "3h 20m", "12m". */
	static String time(long ms) {
		long min = Math.max(1, ms / 60_000);
		return min >= 1440 ? min / 1440 + "d " + min % 1440 / 60 + "h" : min >= 60 ? min / 60 + "h " + min % 60 + "m" : min + "m";
	}

	// ------------------------------------------------------------------------------------------------------- before you throw it

	private static ItemStack lastHeld;
	private static int lastKind;

	/** 1 a beach ball is in your hand, 2 a giant one, 0 none - looked up once per stack. */
	private static int held(LocalPlayer p) {
		ItemStack s = p.getMainHandItem();
		if (s == lastHeld) return lastKind;
		lastHeld = s;
		return lastKind = kind(s);
	}

	private static int kind(ItemStack s) {
		String id = s.isEmpty() ? null : SbKey.idOf(s);
		return BeachText.BALL.equals(id) ? 1 : BeachText.GIANT.equals(id) ? 2 : 0;
	}

	private static int count(LocalPlayer p, int kind) {
		int n = 0;
		for (int i = 0; i < 36; i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (kind(s) == kind) n += s.getCount();
		}
		return n;
	}

	/** Whether the ball has room where you stand. */
	record Place(String word, boolean good) {
	}

	private static Place place = new Place("", true);
	private static long lookedAt;

	private static Place place(Minecraft mc, BallMemory m) {
		Island island = BoardReader.island();
		if (island == Island.PRIVATE || island == Island.GARDEN || island == Island.HOLLOWS) return new Place("not here", false);
		Vec3 me = mc.player.position();
		double need = m.high > 0 ? m.high + 1.5 : 10, up = need, wall = 3;
		for (int i = 0; i < 5; i++) {
			Vec3 a = me.add(i == 1 ? 1 : i == 2 ? -1 : 0, 2, i == 3 ? 1 : i == 4 ? -1 : 0);
			up = Math.min(up, 2 + free(mc, a, a.add(0, need - 2, 0)));
		}
		boolean edge = false;
		for (int i = 0; i < 8; i++) {
			double x = Math.cos(Math.PI / 4 * i), z = Math.sin(Math.PI / 4 * i);
			for (double h : new double[] {1.2, 3.5}) {
				Vec3 a = me.add(0, h, 0);
				wall = Math.min(wall, free(mc, a, a.add(x * 3, 0, z * 3)));
			}
			double f = BeachBall.floor(mc.level, me.x + x * 1.5, me.y, me.z + z * 1.5);
			edge |= Double.isNaN(f) || f < me.y - 1.3;
		}
		if (up < need) return new Place("ceiling " + Math.round(up) + " up", false);
		if (wall < 3) return new Place("wall " + Math.max(1, Math.round(wall)) + " away", false);
		return edge ? new Place("edge near you", false) : new Place("good", true);
	}

	private static double free(Minecraft mc, Vec3 a, Vec3 b) {
		HitResult h = mc.level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
		return h.getType() == HitResult.Type.MISS ? a.distanceTo(b) : a.distanceTo(h.getLocation());
	}
}
