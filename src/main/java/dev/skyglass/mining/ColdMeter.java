package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.BoardParser;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Titles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The cold of the Glacite Tunnels and mineshafts (1.56.0): the scoreboard's "Cold: -45❄" counts towards -100, where the cold throws you
 * out. SkyGlass measures how fast it falls where you are ({@link ColdClock}) and says how long you have: on the scoreboard row ("-45 · 2:10"), as a title at
 * the cold you chose ({@link GlassConfig#coldWarnAt}, -50 unless changed; 1.57.1: it was always -50) and once more at -75 when that is
 * colder still (at -90 Hypixel shows its own FROSTBITE title) - the title says to use an Ascension Rope - and as frost creeping in from
 * the edges of the screen (from -40 on, stronger the colder it gets; with Effects off only the titles).
 */
public final class ColdMeter {
	private ColdMeter() {
	}

	private static final int ICE = 0x9FE7FF;
	private static final ColdClock CLOCK = new ColdClock();
	private static int cold;
	private static boolean inShaft;
	private static int warned;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ColdMeter::tick);
	}

	/** The cold as a positive number (0 to 100), 0 when there is none. */
	public static int cold() {
		return cold;
	}

	/** Seconds until -100, or -1 while it does not fall. */
	public static int eta() {
		if (cold <= 0) return -1;
		long now = System.currentTimeMillis();
		double s = CLOCK.left(inShaft ? ShaftTimer.colder() : 0, inShaft ? ShaftTimer.untilColder(now) : -1, now);
		return s < 0 ? -1 : (int) Math.ceil(s);
	}

	/** "2:10" or "45s". */
	public static String etaText() {
		int s = eta();
		if (s < 0) return "";
		return s >= 60 ? (s / 60) + ":" + String.format("%02d", s % 60) : s + "s";
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 4 != 0) return;
		boolean shaft = BoardReader.island() == dev.skyglass.board.Island.MINESHAFT;
		if (shaft != inShaft) {
			inShaft = shaft;
			CLOCK.pause();
			if (shaft) ShaftTimer.arrived();
		}
		BoardState st = BoardReader.state();
		BoardState.Entry e = st == null ? null : st.stats.get(BoardState.Stat.COLD);
		double v = e == null ? Double.NaN : BoardParser.number(e.value());
		int now = Double.isNaN(v) ? 0 : (int) Math.round(Math.min(100, Math.abs(v)));
		long t = System.currentTimeMillis();
		cold = now;
		if (now <= 0) {
			CLOCK.pause();
			warned = 0;
			return;
		}
		CLOCK.read(now, shaft ? ShaftTimer.colder() : 0, t);
		GlassConfig cfg = GlassConfig.get();
		int at = cfg.coldWarnAt;
		if (now < Math.min(40, at - 10)) warned = 0; // warmed up well below the warning: the next time it warns again
		if (!cfg.coldMeter) return;
		// your own warning (1.57.1: it was fixed at -50), and -75 as a last one when that comes later; at -90 Hypixel shows its own
		// FROSTBITE title
		int step = at < 75 && now >= 75 ? 75 : now >= at ? at : 0;
		if (step > warned) {
			warned = step;
			String left = etaText();
			Titles.show("COLD -" + step, "Use an Ascension Rope" + (left.isEmpty() ? "" : " · " + left + " until -100"), ICE);
		}
	}

	/** Frost from the edges of the screen, from -40 on. */
	public static void render(GuiGraphicsExtractor g) {
		if (cold < 40 || !GlassConfig.get().coldMeter || Fx.none()) return;
		float k = Math.min(1f, (cold - 40) / 60f);
		if (Fx.full() && cold >= 80) k *= 0.85f + 0.15f * (float) Math.sin(System.currentTimeMillis() / 400.0); // a slow shiver when it is bad
		int a = Math.round(0x78 * k);
		if (a <= 2) return;
		int w = g.guiWidth(), h = g.guiHeight();
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("hud.ColdMeter.render");
		int edge = Math.round(Math.min(w, h) * (0.06f + 0.08f * k));
		g.fillGradient(0, 0, w, edge, (a << 24) | ICE, ICE);
		g.fillGradient(0, h - edge, w, h, ICE, (a << 24) | ICE);
		int strips = 6; // the sides in a few steps (few elements: every one costs in a frame)
		int sw = Math.max(1, edge / strips);
		for (int i = 0; i < strips; i++) {
			float f = 1f - i / (float) strips;
			int sa = Math.round(a * f * f);
			if (sa <= 1) continue;
			g.fill(i * sw, edge, (i + 1) * sw, h - edge, (sa << 24) | ICE);
			g.fill(w - (i + 1) * sw, edge, w - i * sw, h - edge, (sa << 24) | ICE);
		}
	}
}
