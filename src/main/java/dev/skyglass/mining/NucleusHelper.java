package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

/**
 * Crystal Nucleus runs (1.56.0): a card in the Crystal Hollows with the five crystals - placed, found (go and place it) or still missing,
 * and for a missing one where it comes from and how far that structure is (once SkyGlass has seen it in this lobby). {@code /sg nucleus}
 * shows the way to the next missing crystal's structure, or to the Nucleus once all are found. Finished runs are counted with their time.
 * Read from the tab list's "Crystals" widget (switch it on in /tab) and the run's chat lines; nothing is done for you.
 */
public final class NucleusHelper {
	private NucleusHelper() {
	}

	/** The five crystals: name, colour, the structure it comes from (HollowsStructures' name) and what that structure asks for. */
	record Crystal(String name, int color, String structure, String needs) {
	}

	static final Crystal[] CRYSTALS = {
			new Crystal("Jade", 0x5BEA6A, "Mines of Divan", "a Keeper's Metal Detector, then the four scavenged tools"),
			new Crystal("Amber", 0xFFA43C, "Goblin Queen's Den", "a Goblin Egg for King Yolkar: King's Scent"),
			new Crystal("Amethyst", 0xB56BFF, "Jungle Temple", "a Jungle Key for the Door Guardian, then parkour"),
			new Crystal("Sapphire", 0x5AC8FF, "Lost Precursor City", "six robot parts for Professor Robot"),
			new Crystal("Topaz", 0xFFE14D, "Khazad-dûm", "kill Bal (he comes every minute)")};

	/** Professor Robot's six parts (or one Precursor Apparatus instead). */
	private static final String[] PARTS = {"ELECTRON_TRANSMITTER", "FTX_3070", "ROBOTRON_REFLECTOR", "SUPERLITE_MOTOR", "CONTROL_SWITCH", "SYNTHETIC_HEART"};

	/** The middle of the Crystal Nucleus (the centre of the Crystal Hollows). */
	static final Vec3 NUCLEUS = new Vec3(513.5, 107, 513.5);

	enum State { MISSING, FOUND, PLACED }

	/** Where each crystal is placed in the Nucleus (from the island graph; Vec3.ZERO: not known) and its label. */
	private static final Vec3[] PLACES = new Vec3[5];
	private static final String[] PLACE_TEXT = new String[5];

	private static final State[] STATE = {State.MISSING, State.MISSING, State.MISSING, State.MISSING, State.MISSING};
	private static boolean known;
	private static int runs;
	private static long runStart, lastRunMs;
	private static int ticks;
	private static Widget card;
	private static long cardAt;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(NucleusHelper::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay || BoardReader.island() != Island.HOLLOWS) return;
			String t = dev.skyglass.util.Rx.noCodes(msg.getString()).strip();
			if (t.contains("CRYSTAL NUCLEUS LOOT BUNDLE")) { // a run is done
				long now = System.currentTimeMillis();
				runs++;
				if (runStart > 0) lastRunMs = now - runStart;
				runStart = now;
				if (GlassConfig.get().nucleusHelper) dev.skyglass.gui.LuckShow.big("NUCLEUS RUN", lastRunMs > 0 ? "done in " + time(lastRunMs) : "done", 0xFF6BD8, null, 0, false);
			}
		});
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null || ++ticks % 20 != 0 || BoardReader.island() != Island.HOLLOWS) return;
		TabInfo tab = BoardReader.tab();
		TabInfo.Widget w = tab == null ? null : tab.widgets.get("crystals");
		if (w == null) return;
		known = true;
		for (String line : w.lines()) {
			String t = line.strip();
			int colon = t.indexOf(':');
			if (colon <= 0) continue;
			String gem = t.substring(0, colon).strip();
			String st = t.substring(colon + 1).toUpperCase(Locale.ROOT);
			for (int i = 0; i < CRYSTALS.length; i++) {
				if (!CRYSTALS[i].name().equalsIgnoreCase(gem)) continue;
				// the widget says "Not Found", "Not Placed" (found, to place) or "Placed"
				STATE[i] = st.contains("NOT FOUND") ? State.MISSING : st.contains("NOT PLACED") ? State.FOUND : st.contains("PLACED") ? State.PLACED
						: st.contains("FOUND") ? State.FOUND : STATE[i];
			}
		}
		if (runStart == 0) runStart = System.currentTimeMillis();
	}

	/** The next crystal to get (the first missing one whose structure is known, else the first missing), or -1. */
	private static int next() {
		int first = -1;
		for (int i = 0; i < CRYSTALS.length; i++) {
			if (STATE[i] != State.MISSING) continue;
			if (first < 0) first = i;
			HollowsStructures.Found f = HollowsStructures.get(CRYSTALS[i].structure());
			if (f != null && f.anchor() != null) return i;
		}
		return first;
	}

	/** In the Nucleus: over the place of each crystal you found but did not place yet, "Place the Jade Crystal here" (1.56.2). */
	public static void emitPlaces(Vec3 me) {
		if (!GlassConfig.get().nucleusHelper || !known) return;
		for (int i = 0; i < CRYSTALS.length; i++) {
			if (STATE[i] != State.FOUND) continue;
			if (PLACES[i] == null) { // looked up once: the label's spot and its text
				Vec3 found = dev.skyglass.nav.IslandGraph.find(Island.HOLLOWS, CRYSTALS[i].name() + " Crystal");
				PLACES[i] = found == null ? Vec3.ZERO : found.add(0, 2.2, 0);
				PLACE_TEXT[i] = "Place the " + CRYSTALS[i].name() + " Crystal here";
			}
			Vec3 at = PLACES[i];
			if (at == Vec3.ZERO || at.distanceToSqr(me) > 160 * 160) continue;
			net.minecraft.gizmos.Gizmos.billboardText(PLACE_TEXT[i], at,
					net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(0xFF000000 | CRYSTALS[i].color()).withScale(0.55f)).setAlwaysOnTop();
		}
	}

	/** {@code /sg nucleus}: the way to the next crystal's structure, or to the Nucleus once all are found; what to say back. */
	public static String route() {
		if (BoardReader.island() != Island.HOLLOWS) return "Only in the Crystal Hollows.";
		int n = next();
		if (n < 0) {
			String r = dev.skyglass.nav.IslandGraph.go("Center of Crystal Nucleus", 0xFF6BD8); // along the paths (1.56.2)
			if (r == null) dev.skyglass.nav.Navigator.go(new dev.skyglass.nav.Navigator.Target("Crystal Nucleus", NUCLEUS, 0xFF6BD8, 6, false));
			return "All crystals found - " + (r != null ? r : "showing the way to the Nucleus.");
		}
		Crystal c = CRYSTALS[n];
		String r = HollowsStructures.guide(c.structure());
		return c.name() + " Crystal: " + r;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().nucleusHelper || !GlassConfig.get().nucleusCard || !known || mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.HOLLOWS) return;
		long now = System.currentTimeMillis();
		if (card == null || now - cardAt > 500) {
			card = build(mc);
			card.layout(mc.font);
			cardAt = now;
		}
		int x = g.guiWidth() - 4 - WIDTH, y = g.guiHeight() / 3;
		HudLayout.begin(g, "nucleus", x, y, WIDTH, card.height());
		try {
			card.draw(g, mc.font, x, y);
		} finally {
			HudLayout.end(g);
		}
	}

	private static final int PINK = 0xFF6BD8, WIDTH = 168;

	private static Widget build(Minecraft mc) {
		int placed = 0, found = 0;
		for (State s : STATE) {
			if (s == State.PLACED) placed++;
			if (s != State.MISSING) found++;
		}
		Widget w = Widget.of("nucleus", Signs.GEM, PINK, "Crystal Nucleus", WIDTH).trailing(runs > 0 ? runs + (runs == 1 ? " run" : " runs") : "");
		w.hero(placed + "/5", "placed").heroColor(0xFF000000 | (placed == 5 ? Hues.GOOD : Bands.readable(PINK)));
		if (lastRunMs > 0) w.row("Last run", time(lastRunMs)).sign(Signs.CLOCK);
		w.band(Signs.GEM, "Crystals", PINK);
		Vec3 me = mc.player.position();
		for (int i = 0; i < CRYSTALS.length; i++) {
			Crystal c = CRYSTALS[i];
			String value, extra = "";
			int col = Ui.SECONDARY, sign = Signs.DOT;
			switch (STATE[i]) {
				case PLACED -> {
					value = "placed";
					col = 0xFF000000 | Hues.GOOD;
					sign = Signs.CHECK;
				}
				case FOUND -> {
					value = "place it";
					col = 0xFFFFD60A;
					sign = Signs.GEM;
				}
				default -> {
					HollowsStructures.Found f = HollowsStructures.get(c.structure());
					Vec3 a = f == null ? null : f.anchor();
					value = a != null ? Math.round(a.distanceTo(me)) + " m" : "not seen";
					if (a != null) col = Ui.LABEL;
					if (i == 3) { // Sapphire: the robot parts you carry
						int have = 0;
						for (String p : PARTS) if (dev.skyglass.planner.Stock.seen(p) > 0) have++;
						extra = have + "/6 parts";
					} else if (i == 2 && dev.skyglass.planner.Stock.seen("JUNGLE_KEY") > 0) extra = "key ✔";
				}
			}
			w.row(null, c.name(), 0xFF000000 | c.color(), value, extra, col).sign(sign, c.color());
		}
		int n = next();
		if (n >= 0) {
			w.band(Signs.PIN, "Next", CRYSTALS[n].color());
			w.row(null, CRYSTALS[n].name(), 0xFF000000 | CRYSTALS[n].color(), CRYSTALS[n].structure(), "").sign(Signs.PIN);
			w.foot(CRYSTALS[n].needs());
		} else if (found == 5 && placed < 5) w.row(null, "All found", 0xFF000000 | Hues.GOOD, "to the Nucleus", "").sign(Signs.FLAG);
		w.foot("/sg nucleus shows the way");
		return w;
	}

	private static String time(long ms) {
		long s = ms / 1000;
		return s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
	}
}
