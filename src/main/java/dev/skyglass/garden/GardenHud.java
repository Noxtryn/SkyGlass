package dev.skyglass.garden;
import dev.skyglass.data.SbKey;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.minecraft.client.gui.screens.ChatScreen;

import dev.skyglass.board.BoardParser;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.Rates;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.events.SbEvents;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Num;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The Garden's cards (6.12.2026, asked for: "HUDs like crop milestones and everything else"), each with its own switch and place, with
 * SkyGlass's own farming icons ({@link FarmIcons}):
 * <ul>
 * <li><b>Crop milestone</b> - the crop in your hand: its tier, how far to the next one, the crops and the time left at your rate, your
 * fortune, the tool's level, today's blocks ({@link FarmingHud#lower}) and the other crops you farm by the time to their next tier
 * ({@link CropCounts}).</li>
 * <li><b>Pests</b> - alive, on which plots, the cooldown, the fortune for killed ones, the last ones, spray, vinyl, traps, and the loadout to
 * wear ({@link Loadouts}).</li>
 * <li><b>Jacob's contest</b> - shortly before and while one runs: its time, its crops and how fast you farm them ({@link Contests}).</li>
 * <li><b>Farming weight</b> - your weight, your rank and who is next ({@link EliteRanks}; only where that may be asked for).</li>
 * <li><b>Visitors</b> - the next one, who waits, and what they want against what you have.</li>
 * <li><b>Composter</b> - organic matter, fuel, the time left.</li>
 * </ul>
 * Only on the Garden and only without a menu. Everything comes from the tab list, the scoreboard and the menus you open. What a card shows
 * leaves the scoreboard, so nothing stands there twice ({@link dev.skyglass.board.BoardModules}). Built twice a second, drawn every frame.
 */
public final class GardenHud {
	private GardenHud() {
	}

	private static final int W = 156, GOOD = 0x6BE68A, BAD = 0xFF5A4E, WARN = 0xFFC94A, PURPLE = 0xC77DFF, GOLD = 0xFFD76B;

	/** One card: what was built last, and when. */
	private static final class Card {
		final Function<Minecraft, Widget> build;
		Widget widget;
		long at;

		Card(Function<Minecraft, Widget> build) {
			this.build = build;
		}

		void show(GuiGraphicsExtractor g, boolean on) {
			Minecraft mc = Minecraft.getInstance();
			// the weight's card stays while you write in the chat: its link to Elite can be clicked then
			boolean free = mc.gui.screen() == null || this == WEIGHT && mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen;
			if (!on || mc.player == null || !free || BoardReader.island() != Island.GARDEN) return;
			long now = System.currentTimeMillis();
			if (now - at >= 500 || now < at) {
				at = now;
				Widget w = build.apply(mc);
				widget = w == null ? null : w.layout(mc.font);
			}
			if (widget == null) return;
			int[] p = spot(widget.id, g.guiWidth(), g.guiHeight());
			widget.show(g, mc.font, p[0], Math.max(2, Math.min(p[1], g.guiHeight() - widget.height() - 4)));
		}
	}

	private static final Card MILESTONE = new Card(GardenHud::milestone), PESTS = new Card(GardenHud::pests), CONTEST = new Card(GardenHud::contest),
			VISITORS = new Card(GardenHud::visitors), COMPOSTER = new Card(GardenHud::composter), WEIGHT = new Card(GardenHud::weight);

	/** A window lower than this (GUI pixels) has no room for a card over the scoreboard. */
	static final int LOW = 450;

	/**
	 * Where a card sits before it is moved, also for the HUD editor: {x, y}. A second column beside the farming and the profit card (that one is
	 * 196 wide) with the milestone and under it the contest; the pests over the scoreboard, the others beside them. In a low window the
	 * pests take the contest's place and the contest goes to the left edge.
	 */
	public static int[] spot(String id, int sw, int sh) {
		boolean low = sh < LOW;
		int second = 206, right = sw - W - 6, beside = right - W - 6;
		return switch (id) {
			case "milestone" -> new int[] {second, Math.round(sh * 0.08f)};
			case "pests" -> low ? new int[] {second, Math.round(sh * 0.62f)} : new int[] {right, Math.round(sh * 0.02f)};
			case "contest" -> low ? new int[] {6, Math.round(sh * 0.72f)} : new int[] {second, Math.round(sh * 0.55f)};
			case "weight" -> new int[] {low ? right : beside, Math.round(sh * 0.02f)};
			case "visitors" -> new int[] {low ? right : beside, Math.round(sh * 0.29f)};
			default -> low ? new int[] {6, Math.round(sh * 0.52f)} : new int[] {beside, Math.round(sh * 0.52f)}; // the composter
		};
	}

	public static void renderMilestone(GuiGraphicsExtractor g) {
		MILESTONE.show(g, GlassConfig.get().milestoneHud);
	}

	public static void renderPests(GuiGraphicsExtractor g) {
		PESTS.show(g, GlassConfig.get().pestHud);
	}

	public static void renderContest(GuiGraphicsExtractor g) {
		CONTEST.show(g, GlassConfig.get().contestHud);
	}

	public static void renderVisitors(GuiGraphicsExtractor g) {
		VISITORS.show(g, GlassConfig.get().visitorHud);
	}

	public static void renderComposter(GuiGraphicsExtractor g) {
		COMPOSTER.show(g, GlassConfig.get().composterHud);
	}

	public static void renderWeight(GuiGraphicsExtractor g) {
		WEIGHT.show(g, EliteRanks.on());
	}

	/** The weight's card links to Elite: with the chat open (the mouse is free then) a click on it opens their site. */
	public static void init() {
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof net.minecraft.client.gui.screens.ChatScreen)
				net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> {
					var box = HudLayout.visible("weight") ? HudLayout.last("weight") : null;
					if (box == null || !box.contains(e.x(), e.y())) return true;
					EliteRanks.openSite();
					return false;
				});
		});
	}

	/** A line with one of SkyGlass's pictures; nothing without a value. */
	private static void line(Widget w, int cell, String label, String value, String extra) {
		if (!value.isEmpty()) w.row(label, value, extra).pic(FarmIcons.pic(cell));
	}

	// ------------------------------------------------------------------------------------------------ crop milestone

	/** The crop you farm: of the tool in your hand - or just had -, null without one. */
	private static Crop crop(Minecraft mc) {
		Crop c = FarmingHud.held(mc);
		if (c == null && (FarmingHud.farming(30_000) || Crop.farmingTool(dev.skyglass.data.SbKey.idOf(mc.player.getMainHandItem())))) { // a tool for any crop: the tab list knows
			CropMilestones.Progress p = CropMilestones.now();
			c = p != null ? p.crop() : FarmingHud.farming(30_000) ? FarmingHud.crop() : null;
		}
		return c;
	}

	private static Widget milestone(Minecraft mc) {
		Crop c = crop(mc);
		if (c == null) return null; // only with a farming tool in hand, or just after farming
		GlassConfig cfg = GlassConfig.get();
		CropCounts.fromTab();
		CropCounts.Stand s = CropCounts.now(c);
		Widget w = Widget.of("milestone", Signs.WHEAT, c.color(), c.label(), W).picture(FarmIcons.pic(c));
		if (s == null) w.trailing("Milestone").foot("Open Crop Milestones once (Desk > Garden Milestones)");
		else {
			long rate = CropCounts.rate(c), eta = CropCounts.time(s.left(), rate), all = toLast(GardenData.milestones(c), s);
			w.trailing(s.label()).hero(String.format(Locale.ROOT, "%.1f%%", s.pct()), "to " + s.next()).heroColor(0xFF000000 | Bands.readable(c.color()));
			w.bar(null, "Crops left", Ui.FIELD, Rates.compact(s.left()), "", (float) (s.pct() / 100.0), c.color()).pic(FarmIcons.pic(c));
			line(w, FarmIcons.COOLDOWN, "Time left", eta < 0 ? "" : Rates.duration(eta), "");
			line(w, FarmIcons.HOE, "Crops / min", rate <= 0 ? "" : Rates.compact(rate / 60.0), "");
			if (all > 0 && rate > 0) line(w, FarmIcons.MILESTONE, "To tier " + s.last(), Rates.duration(CropCounts.time(all, rate)), Rates.compact(all));
		}
		double weight = cfg.weightPerHour ? FarmWeight.perHour() : 0;
		if (weight > 0) line(w, FarmIcons.WEIGHT, "Weight / h", String.format(Locale.ROOT, "%.1f", weight), "");
		String[] l = FarmingHud.lower(mc, cfg, c);
		w.rule();
		line(w, FarmIcons.FORTUNE, "Fortune", l[0], "");
		line(w, FarmIcons.TOOL_LEVEL, "Tool level", l[1], "");
		line(w, FarmIcons.GARDEN, "Blocks today", l[2], "");
		if (cfg.farmingRare) w.foot(FarmLuck.line()); // the rare crops of this session
		if (cfg.milestoneOthers) {
			List<CropCounts.Next> next = CropCounts.next(c, mc.getWindow().getGuiScaledHeight() < LOW ? 2 : 4);
			w.band(Signs.CLOCK, "The other crops", Hues.MONEY);
			for (CropCounts.Next n : next) w.row(null, n.crop().label(), 0xFF000000 | Bands.readable(n.crop().color()), Rates.duration(n.etaMs()), "").pic(FarmIcons.pic(n.crop()));
		}
		return w;
	}

	/** The crops from where a milestone stands to the game's last tier; 0 at the last tier and past it. */
	static long toLast(long[] steps, CropCounts.Stand s) {
		if (s.over()) return 0;
		long sum = s.left();
		for (int i = s.tier() + 1; i < steps.length; i++) sum += steps[i];
		return s.tier() + 1 >= steps.length ? 0 : sum; // one tier before the last: the same number as "Crops left"
	}

	// ------------------------------------------------------------------------------------------------ farming weight

	private static Widget weight(Minecraft mc) {
		Crop c = crop(mc);
		if (c == null) return null;
		if (FarmingHud.farming(60_000)) EliteRanks.refresh(c);
		Widget w = Widget.of("weight", Signs.TROPHY, GOLD, "Farming weight", W).picture(FarmIcons.pic(FarmIcons.WEIGHT));
		if (!EliteRanks.mode().isEmpty()) w.trailing("Ironman");
		EliteRanks.Place p = EliteRanks.place(EliteRanks.WEIGHT);
		double now = p == null ? EliteRanks.weightNow() : EliteRanks.now(p, EliteRanks.WEIGHT, null);
		if (now <= 0) return w.foot(EliteRanks.state());
		int rank = p == null ? -1 : EliteRanks.rank(p, now);
		w.hero(String.format(Locale.ROOT, "%,.1f", now), rank > 0 ? "#" + Num.grouped(rank) : "").heroColor(0xFF000000 | GOLD);
		if (p != null && rank < 1 && now < p.minimum()) line(w, FarmIcons.RANKS, "Ranks from", String.format(Locale.ROOT, "%,.0f", p.minimum()), "");
		double perHour = FarmWeight.perHour();
		EliteRanks.Entry next = p == null || rank < 1 ? null : EliteRanks.next(p, now);
		if (next != null) {
			w.band(Signs.TROPHY, "Who is next", GOLD);
			line(w, FarmIcons.RANKS, "Next", next.name(), "");
			double gap = next.amount() - now;
			line(w, FarmIcons.COOLDOWN, "Behind", String.format(Locale.ROOT, "%,.2f", gap) + (perHour > 0 ? " · " + Rates.duration((long) (gap / perHour * 3_600_000)) : ""), "");
		}
		EliteRanks.Place crop = EliteRanks.place(EliteRanks.board(c));
		int of = crop == null ? -1 : EliteRanks.rank(crop, EliteRanks.now(crop, EliteRanks.board(c), c));
		if (of > 0) w.row(null, c.label(), 0xFF000000 | Bands.readable(c.color()), "#" + Num.grouped(of), "").pic(FarmIcons.pic(c));
		return w.foot("eliteskyblock.com"); // their data: their link (a click on the card while the chat is open)
	}

	// ------------------------------------------------------------------------------------------------ pests

	private static int cooldownMost;

	private static Widget pests(Minecraft mc) {
		TabInfo tab = BoardReader.tab();
		Map<String, String> p = tab == null ? Map.of() : tab.pairs("pests");
		if (p.isEmpty()) return null;
		double alive = BoardParser.number(p.get("Alive"));
		boolean some = !Double.isNaN(alive) && alive > 0;
		Widget w = Widget.of("pests", Signs.BUG, BAD, "Pests", W).picture(FarmIcons.pic(FarmIcons.PEST))
				.trailing(Double.isNaN(alive) ? "" : some ? Math.round(alive) + " alive" : "none", some ? 0xFF000000 | BAD : Ui.SECONDARY);
		String text = p.get("Cooldown");
		int cd = Loadouts.cooldown(text);
		if (text != null) {
			if (cd <= 0) cooldownMost = 0;
			else cooldownMost = Math.max(cooldownMost, cd); // the longest one since the last end: what the bar is measured with
			float done = cd == 0 ? 1 : cd < 0 || cooldownMost <= 0 ? 0 : 1 - cd / (float) cooldownMost;
			w.bar(null, "Cooldown", Ui.FIELD, cd == 0 ? "Ready" : cd < 0 ? text : Rates.duration(cd * 1000L), "", done, cd == 0 ? GOOD : WARN).pic(FarmIcons.pic(FarmIcons.COOLDOWN));
		}
		String worn = Loadouts.worn(), wanted = GlassConfig.get().loadoutRemind ? Loadouts.wanted() : "";
		if (!wanted.isEmpty()) w.row(null, "Loadout", Ui.FIELD, "→ " + wanted, "", 0xFF000000 | PURPLE).pic(FarmIcons.pic(FarmIcons.LOADOUT));
		else if (!worn.isEmpty()) w.row("Loadout", worn).pic(FarmIcons.pic(FarmIcons.LOADOUT));
		String plots = p.get("Plots");
		if (some && plots != null && !plots.isBlank()) w.row(null, "Plots", Ui.FIELD, plots, "", 0xFF000000 | BAD).pic(FarmIcons.pic(FarmIcons.GARDEN));
		String[] bonus = GardenAlerts.bonus(p.get("Bonus"));
		if (bonus != null) w.row(null, "Bonus", Ui.FIELD, bonus[0].isEmpty() ? "inactive" : bonus[1].isEmpty() ? bonus[0] : bonus[0] + " · " + bonus[1], "", bonus[0].isEmpty() ? 0xFF000000 | WARN : 0xFF000000 | GOOD).pic(FarmIcons.pic(FarmIcons.FORTUNE));
		long last = GardenAlerts.lastSpawnAt();
		if (last > 0) line(w, FarmIcons.PEST, "Last pests", GardenAlerts.ago(System.currentTimeMillis() - last), "");
		w.band(Signs.DROP, "Spray and traps", Hues.SKILL);
		String spray = p.get("Spray");
		if (spray == null && tab != null) spray = tab.pairs("plot").get("Spray");
		if (spray != null && !spray.isBlank()) w.row("Spray", spray).pic(FarmIcons.pic(FarmIcons.SPRAY));
		Pest vinyl = GardenAlerts.vinyl();
		if (vinyl != null) line(w, FarmIcons.VINYL, "Vinyl", vinyl.label(), "");
		Map<String, String> traps = tab == null ? Map.of() : tab.pairs("pest traps");
		trap(w, "Full traps", traps.get("Full Traps"));
		trap(w, "No bait", traps.get("No Bait"));
		return w;
	}

	private static void trap(Widget w, String label, String v) {
		if (v != null && !v.isBlank() && !v.equalsIgnoreCase("None")) w.row(null, label, Ui.FIELD, v, "", 0xFF000000 | WARN).pic(FarmIcons.pic(FarmIcons.TRAP));
	}

	// ------------------------------------------------------------------------------------------------ Jacob's contest

	/** Whether the contest card has something to say now (the scoreboard then leaves its line out). */
	public static boolean contestShown() {
		if (!GlassConfig.get().contestHud) return false;
		long now = System.currentTimeMillis();
		return Contests.next(now).start() - now <= GlassConfig.get().contestLead * 60_000L;
	}

	private static Widget contest(Minecraft mc) {
		if (!contestShown()) {
			return null;
		} else {
			long now = System.currentTimeMillis();
			SbEvents.Slot slot = Contests.next(now);
			boolean running = slot.running(now);
			Widget w = Widget.of("contest", 61, 16766827, "Jacob's contest", 156)
				.picture(FarmIcons.pic(17))
				.trailing(running ? Rates.clockText(slot.end() - now) + " left" : "in " + Rates.clockText(slot.start() - now), running ? -9705846 : -6840917);
			List<String> board = running ? Contests.board() : List.of();

			for (String l : board) {
				Crop c = Contests.crop(l);
				w.row(null, l, -10389, "", "").pic(c != null ? FarmIcons.pic(c) : FarmIcons.pic(17));
			}

			MedalDistance.Goal goal = running ? MedalDistance.current() : null;
			if (goal != null) {
				w.row(null, goal.label(), 16766827, goal.value(), goal.historical() ? "previous contest" : "").sign(61);
			}

			List<Crop> crops = Contests.crops(slot.start());
			w.band(45, "Crops", 7002959);

			for (int i = 0; i < crops.size(); i++) {
				Crop c = crops.get(i);
				long rate = CropCounts.rate(c);
				w.row(null, c.label(), 0xFF000000 | Bands.readable(c.color()), rate > 0L ? Rates.compact(rate) + "/h" : "", i == 0 ? "bonus" : "").pic(FarmIcons.pic(c));
				if (i == 0) {
					w.extraColor(-9705846);
				}
			}

			if (crops.isEmpty() && board.isEmpty()) {
				w.foot("Open Jacob's menu once: then its crops stand here");
			}

			return w;
		}
	}

	// ------------------------------------------------------------------------------------------------ visitors

	private static Widget visitors(Minecraft mc) {
		TabInfo tab = BoardReader.tab();
		if (tab == null || !tab.has("visitors") && tab.get("next visitor") == null) return null;
		List<String> names = tab.lines("visitors");
		int count = Math.max(tab.count("visitors"), names.size());
		Widget w = Widget.of("visitors", Signs.PERSON, 0xFFD796, "Visitors", W).picture(FarmIcons.pic(FarmIcons.VISITOR)).trailing(count + " waiting");
		String next = tab.get("next visitor");
		if (next != null) {
			boolean full = Visitors.full(next);
			w.row(null, "Next", Ui.FIELD, full ? "Queue full" : next, "", full ? 0xFF000000 | WARN : Ui.LABEL).pic(FarmIcons.pic(FarmIcons.COOLDOWN));
		}
		w.band(Signs.PERSON, "Who is there", 0xFFD796);
		for (int i = 0; i < Math.min(6, names.size()); i++) {
			int rc = GardenData.rarityColor(names.get(i));
			Crop wants = GardenData.wants(names.get(i)); // what it asks for, before you have spoken to it
			w.row(null, names.get(i), 0xFF000000 | Bands.readable(rc >= 0 ? rc : 0xB8C4D6), "", "").pic(wants != null ? FarmIcons.pic(wants) : FarmIcons.pic(FarmIcons.VISITOR));
		}
		List<Object[]> shop = Visitors.shopping();
		if (!shop.isEmpty()) {
			w.band(Signs.BAG, "What they want", Hues.MONEY);
			for (int i = 0; i < Math.min(6, shop.size()); i++) {
				String name = (String) shop.get(i)[0];
				long need = (Long) shop.get(i)[1], have = Visitors.have(name);
				String id = Visitors.idOf(name);
				boolean ok = have >= need;
				w.item(id == null ? null : Icons.of(id), name, Ui.LABEL, have < 0 ? Num.grouped(need) : ok ? "✔ " + Num.grouped(need) : Rates.compact(have) + " / " + Num.grouped(need), "",
						0xFF000000 | (have < 0 ? 0xFFFFFF : ok ? GOOD : BAD));
			}
			if (shop.size() > 6) w.foot((shop.size() - 6) + " more items");
		}
		return w;
	}

	// ------------------------------------------------------------------------------------------------ composter

	private static Widget composter(Minecraft mc) {
		TabInfo tab = BoardReader.tab();
		Map<String, String> c = tab == null ? Map.of() : tab.pairs("composter");
		if (c.isEmpty()) return null;
		String left = c.get("Time Left");
		int secs = GardenAlerts.seconds(left);
		Widget w = Widget.of("composter", Signs.SPROUT, 0xD9B77A, "Composter", W).picture(FarmIcons.pic(FarmIcons.COMPOSTER));
		if (left != null) w.trailing(left, secs >= 0 && secs <= GardenAlerts.COMPOSTER_SECS ? 0xFF000000 | BAD : Ui.SECONDARY);
		for (Map.Entry<String, String> e : c.entrySet()) {
			if (e.getKey().equals("Time Left")) continue;
			double[] f = fraction(e.getValue());
			boolean fuel = e.getKey().contains("Fuel");
			if (f == null) w.row(e.getKey(), e.getValue());
			else w.bar(null, e.getKey(), Ui.FIELD, Rates.compact(f[0]), "/ " + Rates.compact(f[1]), (float) (f[0] / f[1]), fuel ? Hues.FORGE : Hues.FARMING);
			w.sign(fuel ? Signs.DROP : e.getKey().contains("Organic") ? Signs.SPROUT : Signs.DOT, fuel ? Hues.FORGE : Hues.FARMING);
		}
		return w;
	}

	/** "8,450/20,000" - both numbers; null for anything else. */
	static double[] fraction(String v) {
		int cut = v == null ? -1 : v.indexOf('/');
		if (cut <= 0) return null;
		double a = BoardParser.number(v.substring(0, cut)), b = BoardParser.number(v.substring(cut + 1));
		return Double.isNaN(a) || Double.isNaN(b) || b <= 0 ? null : new double[] {a, b};
	}
}
