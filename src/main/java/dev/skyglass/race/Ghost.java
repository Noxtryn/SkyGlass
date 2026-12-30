package dev.skyglass.race;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Theme;
import dev.skyglass.gui.Titles;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.pace.Beat;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Roll;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/**
 * Ghost race (SkyGlass 7, phase 5): your own best run beside you as a see-through figure, and by how much you are ahead of it. Whoever knows when a run
 * begins and ends says so - a route's laps, Guildford's races, the Rift's, and courses of your own (/sg race) - and everything else is here. It is kept
 * on this PC only, and it moves nothing: a figure to look at, hidden behind walls like everything else.
 */
public final class Ghost {
	private Ghost() {
	}

	private static final int AHEAD = 0x6BE68A, BEHIND = 0xFF7A6B, BODY = 0x9FD8FF;
	/** Shorter than this is no run. */
	private static final int LEAST = 4000;

	private static String key = "", name = "";
	private static long from;
	private static Run run, best;
	/** Where on the best run's time you are now, and by how much you are ahead (below nothing) or behind; {@link #UNKNOWN} when there is nothing to compare. */
	private static int place;
	private static final int UNKNOWN = Integer.MIN_VALUE;
	private static int delta = UNKNOWN;
	private static int ticks;

	public static void init() {
		Beat.end("race.Ghost", Ghost::tick);
	}

	private static Path dir() {
		return FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("ghosts");
	}

	/** A file name for a run: its words and coordinates are nobody's business but still have to be told apart. */
	static Path file(Path dir, String key) {
		return dir.resolve(java.util.UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".run");
	}

	// ------------------------------------------------------------------------------------------------ a run

	/** Whether the run of this name goes on just now. */
	public static boolean runs(String k) {
		return run != null && key.equals(k);
	}

	/** A run began at {@code at} (now, or a moment ago when the game tells its time). */
	public static void begin(String k, String title, long at) {
		if (!GlassConfig.get().ghostRace) return;
		if (!key.equals(k)) best = Run.load(file(dir(), k));
		key = k;
		name = title;
		from = at;
		run = new Run();
		place = 0;
		delta = UNKNOWN;
	}

	/** It is over at {@code at}: kept when it is the best one so far. */
	public static void end(String k, long at) {
		if (!runs(k)) return;
		Minecraft mc = Minecraft.getInstance();
		int took = (int) (at - from);
		if (mc.player != null) sample(mc.player.position(), mc.player.getYRot(), took);
		Run done = run;
		run = null;
		if (took < LEAST || done.size() < 10) return;
		int was = best == null ? 0 : best.time();
		if (was > 0 && took >= was) {
			Titles.news(clock(took), signed(took - was) + " to your best", BEHIND);
			return;
		}
		best = done;
		Path file = file(dir(), k);
		Thread.ofVirtual().name("SkyGlass ghost").start(() -> {
			try {
				done.save(file);
			} catch (IOException e) {
				SkyGlass.LOGGER.warn("The ghost of this run could not be saved", e);
			}
		});
		Titles.news(clock(took), was > 0 ? "New best, " + signed(took - was) : "Your first run: beat it", AHEAD);
	}

	/** Given up, or it can no longer be compared. */
	public static void drop(String k) {
		if (runs(k)) run = null;
	}

	/** "1:42.3" */
	static String clock(long ms) {
		return ms / 60_000 + ":" + String.format(Locale.ROOT, "%04.1f", Math.floor(ms % 60_000 / 100.0) / 10);
	}

	/** "-1.2s": you are that much ahead. */
	static String signed(int ms) {
		return (ms < 0 ? "-" : "+") + String.format(Locale.ROOT, "%.1f", Math.abs(ms) / 1000.0) + "s";
	}

	private static void sample(Vec3 p, float yaw, int ms) {
		run.add(ms, p.x, p.y, p.z, yaw);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 2 != 0) return;
		if (mc.player == null || mc.level == null || !GlassConfig.get().ghostRace) {
			run = null;
			return;
		}
		Vec3 p = mc.player.position();
		long now = System.currentTimeMillis();
		courses(p, now);
		if (run == null) return;
		int t = (int) (now - from);
		if (run.size() >= Run.MOST) { // forgotten somewhere
			run = null;
			return;
		}
		sample(p, mc.player.getYRot(), t);
		if (best == null || ticks % 4 != 0) return;
		int then = best.passed(p.x, p.y, p.z, place);
		if (then < 0) {
			delta = UNKNOWN;
			place = Math.max(place, Math.min(t, best.time()) - 6000); // you may join its way again further on
			return;
		}
		place = then;
		delta = t - then;
	}

	// ------------------------------------------------------------------------------------------------ courses of your own

	private static List<Course> own;
	private static Course open;

	private static List<Course> own() {
		if (own != null) return own;
		own = new ArrayList<>();
		Path f = dir().resolve("courses.json");
		if (Files.isRegularFile(f)) try {
			List<Course> read = new Gson().fromJson(Files.readString(f), new TypeToken<List<Course>>() {
			}.getType());
			if (read != null) for (Course c : read) if (c != null && c.from != null && c.from.length == 3 && c.to != null && c.to.length == 3 && c.island != null) own.add(c);
		} catch (IOException | RuntimeException e) {
			SkyGlass.LOGGER.warn("Your courses could not be read", e);
		}
		return own;
	}

	private static void keep() {
		try {
			Files.createDirectories(dir());
			Files.writeString(dir().resolve("courses.json"), new Gson().toJson(own()));
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Your courses could not be saved", e);
		}
	}

	private static String here() {
		Island i = BoardReader.island();
		return i == null ? "" : i.name();
	}

	/** {@code /sg race} and its key: the first time the start is where you stand, the second time the finish. Says what it did. */
	public static String mark(Minecraft mc) {
		if (mc.player == null) return "";
		if (!GlassConfig.get().ghostRace) return "Ghost race is off";
		Vec3 p = mc.player.position();
		String island = here();
		long now = System.currentTimeMillis();
		if (open == null || !open.island.equals(island) || !runs("own:new")) {
			open = new Course(island, p.x, p.y, p.z);
			begin("own:new", "Your course", now);
			return "Start set. Run it, then press again at the finish";
		}
		if (now - from < LEAST) return "Too short: run a little further";
		Course c = open;
		open = null;
		c.to = new double[] {p.x, p.y, p.z};
		own().removeIf(o -> o.island.equals(c.island) && Math.hypot(o.from[0] - c.from[0], o.from[2] - c.from[2]) < 2 * Course.START && Math.abs(o.from[1] - c.from[1]) < 3); // the same start again: a new course in its place
		own().add(c);
		keep();
		Run first = run;
		key = c.key();
		best = null;
		run = first;
		end(key, now);
		return "";
	}

	public static void key(Minecraft mc) {
		String said = mark(mc);
		if (!said.isEmpty()) dev.skyglass.gui.LuckShow.say(said, BODY);
	}

	/** {@code /sg race clear}: the courses of this island, and their ghosts. */
	public static String clear() {
		String island = here();
		int n = 0;
		for (Course c : List.copyOf(own())) if (c.island.equals(island)) {
			own().remove(c);
			drop(c.key());
			if (key.equals(c.key())) key = "";
			try {
				Files.deleteIfExists(file(dir(), c.key()));
			} catch (IOException e) {
				SkyGlass.LOGGER.warn("A ghost could not be deleted", e);
			}
			n++;
		}
		open = null;
		drop("own:new");
		if (n > 0) keep();
		return n == 0 ? "No course of yours on this island" : n == 1 ? "Your course here is gone" : n + " courses here are gone";
	}

	private static void courses(Vec3 p, long now) {
		if (own().isEmpty()) return;
		String island = here();
		for (Course c : own()) {
			if (!c.island.equals(island)) {
				c.rest();
				drop(c.key());
				continue;
			}
			switch (c.step(p.x, p.y, p.z)) {
				case BEGIN -> {
					if (run == null || key.startsWith("own:") && !key.equals("own:new")) begin(c.key(), "Your course", now);
				}
				case END -> end(c.key(), now);
				default -> {
				}
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the figure

	/** Called with the other drawings in the world: the ghost where it was at this moment of its run. */
	public static void emit() {
		if (run == null || best == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		double t = System.currentTimeMillis() - from;
		if (t > best.time() + 1500) return;
		double[] a = best.at(t);
		Vec3 eye = mc.gameRenderer.mainCamera().position();
		double far = eye.distanceTo(new Vec3(a[0], a[1] + 1, a[2]));
		if (far > 96) return;
		double[] before = best.at(Math.max(0, t - 120));
		double pace = Math.min(1, Math.hypot(a[0] - before[0], a[2] - before[2]) / 0.5);
		int alpha = (int) (110 * Math.clamp((far - 1.2) / 2.5, 0, 1)); // you never look through its inside
		if (alpha > 6) figure(a, pace * Math.sin(t / 95) * 0.7, alpha);
	}

	/** A figure of six blocks, turned the way it looked, its legs and arms swinging. */
	private static void figure(double[] a, double swing, int alpha) {
		part(a, 0, 1.40, 0, 0.25, 0.48, 0.25, 0, alpha + 30); // head
		part(a, 0, 1.40, 0, 0.25, -0.70, 0.13, 0, alpha); // body
		part(a, 0.13, 0.70, 0, 0.12, -0.70, 0.12, swing, alpha);
		part(a, -0.13, 0.70, 0, 0.12, -0.70, 0.12, -swing, alpha);
		part(a, 0.37, 1.38, 0, 0.11, -0.66, 0.11, -swing, alpha);
		part(a, -0.37, 1.38, 0, 0.11, -0.66, 0.11, swing, alpha);
	}

	/** A block that hangs from (or stands on) a joint: half as wide and deep as given, {@code h} high, swung forward by {@code tilt}. */
	private static void part(double[] a, double x, double y, double z, double w, double h, double d, double tilt, int alpha) {
		double yaw = Math.toRadians(a[3]), c = Math.cos(yaw), s = Math.sin(yaw), ct = Math.cos(tilt), st = Math.sin(tilt);
		Vec3[] v = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			double px = x + ((i & 1) == 0 ? -w : w), py = (i & 2) == 0 ? 0 : h, pz = (i & 4) == 0 ? -d : d;
			double ty = py * ct - pz * st, tz = py * st + pz * ct + z;
			v[i] = new Vec3(a[0] + px * c - tz * s, a[1] + y + ty, a[2] + px * s + tz * c);
		}
		GizmoStyle side = GizmoStyle.fill(alpha << 24 | BODY), light = GizmoStyle.fill(alpha << 24 | Glass.lighten(BODY, 0.35f)), dark = GizmoStyle.fill(alpha << 24 | Glass.lerp(0xFF000000 | BODY, 0xFF000000, 0.25f) & 0xFFFFFF);
		face(v[0], v[1], v[3], v[2], side);
		face(v[4], v[5], v[7], v[6], side);
		face(v[0], v[2], v[6], v[4], dark);
		face(v[1], v[3], v[7], v[5], dark);
		face(v[2], v[3], v[7], v[6], light);
		face(v[0], v[1], v[5], v[4], light);
	}

	private static void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, GizmoStyle s) {
		Gizmos.rect(a, b, c, d, s); // a face is drawn from its front only
		Gizmos.rect(d, c, b, a, s);
	}

	// ------------------------------------------------------------------------------------------------ the number

	private static final Roll ROLL = new Roll();

	/** By how much you are ahead, small, under the crosshair; only while a run goes on. */
	public static void render(GuiGraphicsExtractor g) {
		if (run == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		int x = g.guiWidth() / 2 - W / 2, y = g.guiHeight() / 2 + 34;
		HudLayout.begin(g, "ghost", x, y, W, H);
		try {
			draw(g, mc.font, x, y, (int) (now - from), best == null ? 0 : best.time(), delta, now);
		} finally {
			HudLayout.end(g);
		}
	}

	static final int W = 86, H = 27;

	private static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int t, int whole, int ahead, long now) {
		boolean known = whole > 0 && ahead != UNKNOWN;
		int rgb = !known ? BODY : ahead <= 0 ? AHEAD : BEHIND;
		ROLL.set(known ? signed(ahead / 100 * 100) : whole > 0 ? "off its way" : "first run", now);
		boolean shadow = Theme.plain() || Theme.textShadow();
		Glass.begin();
		try {
			if (Theme.classic()) Glass.surface(g, x, y, W, H, 0, 1f, 0);
			else {
				GlassKit.pane(g, x, y, W, H, 8, 1f, rgb);
				Bands.field(g, x, y, W, H, 8, rgb, 1f);
			}
			if (whole > 0) Bands.meter(g, x + 7, y + H - 6, W - 14, Math.min(1f, place / (float) whole), rgb, 1f);
		} finally {
			Glass.end(g);
		}
		String time = clock(t);
		ROLL.draw(g, font, x + 7, y + 5, 0xFF000000 | Bands.bandName(rgb), shadow, now);
		float s = 0.75f;
		g.pose().pushMatrix();
		g.pose().translate(x + W - 7 - font.width(time) * s, y + 6);
		g.pose().scale(s, s);
		g.text(font, time, 0, 0, 0xFFC6CEDC, shadow);
		g.pose().popMatrix();
	}
}
