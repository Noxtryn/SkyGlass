package dev.skyglass.planner;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The Ironman side of the dashboard: the forge slots as the tab list shows them (kept with their finishing times, so "ready to claim" is
 * known on other islands too), the commissions of the day, one plan over all goals, the automatic todos that follow from it, and the small
 * "Today" card on the HUD with the next three things to do.
 */
public final class Ironman {
	private Ironman() {
	}

	/** An automatic todo: what to do, whether it is done, its colour and the item it is about (for the picture; may be null). */
	public record Auto(String text, boolean done, int color, String id) {
	}

	private static final Pattern SLOT = Pattern.compile("^(\\d+)\\)\\s*(.*)$");
	private static final Pattern PART = Pattern.compile("(\\d+)\\s*([dhms])");
	private static final Pattern COMMISSION = Pattern.compile("^(.+?) Commission Complete!");
	private static int ticks;

	public static void init() {
		// a todo ticked just before quitting is not lost
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			PlannerStore.flush();
			dev.skyglass.combat.Ghosts.flush();
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || ++ticks % 40 != 0) return; // twice a second is plenty: the forge shows minutes
			PlannerStore.rollDay();
			readForge();
			if (ticks % 400 == 0) PlannerStore.flush();
		});
	}

	// ------------------------------------------------------------------------------------------------ what happens --

	/** A chat line (without colour codes): a finished commission counts for today. */
	public static void onChat(String t) {
		if (!t.contains("Commission Complete!") || !COMMISSION.matcher(t).find()) return;
		PlannerStore.rollDay();
		PlannerStore.get().commToday++;
		PlannerStore.touched();
		autoAt = 0;
	}

	/** The "Forges:" widget of the tab list: every slot with what is in it and when it is done. */
	static void readForge() {
		TabInfo tab = BoardReader.tab();
		if (tab == null) return;
		List<String> lines = tab.lines("forges");
		if (lines.isEmpty()) return;
		long now = System.currentTimeMillis();
		List<PlannerStore.Slot> out = new ArrayList<>();
		for (String raw : lines) {
			String l = raw.strip();
			Matcher m = SLOT.matcher(l);
			PlannerStore.Slot s = new PlannerStore.Slot();
			s.number = m.matches() ? Integer.parseInt(m.group(1)) : out.size() + 1;
			String t = m.matches() ? m.group(2) : l;
			String up = t.toUpperCase(Locale.ROOT);
			if (up.contains("LOCKED")) continue;
			if (up.contains("EMPTY") || up.contains("NOTHING")) {
				s.empty = true;
				out.add(s);
				continue;
			}
			int c = t.lastIndexOf(':');
			s.name = (c > 0 ? t.substring(0, c) : t).strip();
			String val = c > 0 ? t.substring(c + 1).strip() : "";
			if (up.contains("READY") || up.contains("DONE")) s.readyAt = previousReady(s.number, s.name, now);
			else {
				long sec = seconds(val);
				s.readyAt = sec > 0 ? now + sec * 1000 : 0;
			}
			out.add(s);
		}
		PlannerStore.Data d = PlannerStore.get();
		d.forge = out;
		d.forgeSeen = now;
		PlannerStore.touched();
	}

	/** A slot that says "Ready": keep when it was done, if it was known already. */
	private static long previousReady(int number, String name, long now) {
		for (PlannerStore.Slot s : PlannerStore.get().forge) if (s.number == number && s.name.equals(name) && s.readyAt > 0 && s.readyAt <= now) return s.readyAt;
		return now;
	}

	/** "3h 4m", "41m", "1d 2h", "59s" in seconds (0 when it is none of these). */
	static long seconds(String s) {
		Matcher m = PART.matcher(s);
		long sec = 0;
		while (m.find()) {
			long n = Long.parseLong(m.group(1));
			sec += switch (m.group(2)) {
				case "d" -> n * 86400;
				case "h" -> n * 3600;
				case "m" -> n * 60;
				default -> n;
			};
		}
		return sec;
	}

	/** Whether the forge slots are known (read from the tab list in the last twelve hours). */
	public static boolean forgeKnown() {
		PlannerStore.Data d = PlannerStore.get();
		return !d.forge.isEmpty() && System.currentTimeMillis() - d.forgeSeen < 12 * 3_600_000L;
	}

	// ------------------------------------------------------------------------------------------------ the plans --

	private static ForgePlan all;
	private static long allKey = -1;
	private static final Map<String, ForgePlan> SINGLE = new HashMap<>();
	private static long singleKey = -1;

	/** One plan over all goals (they share what you have); null without goals. */
	public static ForgePlan plan() {
		PlannerStore.Data d = PlannerStore.get();
		if (d.goals.isEmpty()) return null;
		long key = PlannerStore.planKey();
		if (all == null || key != allKey) {
			List<ForgeData.Ing> g = new ArrayList<>();
			for (PlannerStore.Goal x : d.goals) g.add(new ForgeData.Ing(x.id, x.qty));
			all = ForgePlan.ofGoals(g, PlannerStore.haveAll(), d.stop, d.slots, d.quickForge);
			allKey = key;
		}
		return all;
	}

	/** The plan of one goal on its own (everything you have for it alone). */
	public static ForgePlan plan(PlannerStore.Goal g) {
		long key = PlannerStore.planKey();
		if (key != singleKey) {
			SINGLE.clear();
			singleKey = key;
		}
		PlannerStore.Data d = PlannerStore.get();
		return SINGLE.computeIfAbsent(g.id + "×" + g.qty, k -> ForgePlan.of(g.id, g.qty, PlannerStore.haveAll(), d.stop, d.slots, d.quickForge));
	}

	// ------------------------------------------------------------------------------------------------ todos --

	private static List<Auto> auto = List.of();
	private static long autoAt;

	/** What follows from the commissions, the forge and the goals, worked out at most once a second. */
	public static List<Auto> autoTodos() {
		long now = System.currentTimeMillis();
		if (now - autoAt < 1000) return auto;
		autoAt = now;
		PlannerStore.rollDay();
		PlannerStore.Data d = PlannerStore.get();
		List<Auto> out = new ArrayList<>();
		out.add(new Auto("Commissions today  " + d.commToday + "/" + d.commGoal, d.commToday >= d.commGoal, 0x6BE68A, null));
		ForgePlan p = plan();
		int free = 0;
		if (forgeKnown()) {
			for (PlannerStore.Slot s : d.forge) {
				if (s.empty) free++;
				else if (s.readyAt > 0 && s.readyAt <= now) out.add(new Auto("Claim " + s.name + " from the forge", false, 0xFFD76B, ForgeData.idOf(s.name)));
			}
		}
		if (p != null) {
			int shown = 0;
			for (ForgePlan.Step s : p.ready) {
				if (shown >= 2) break;
				if (s.forge() && forgeKnown() && free == 0) continue; // no slot free for it right now
				String what = ForgeData.recipe(s.id()).verb() + " " + DashboardScreen.compact(s.possible()) + "× " + ForgeData.name(s.id());
				out.add(new Auto(what + (s.forge() && free > 0 ? "  (" + free + " slot" + (free == 1 ? "" : "s") + " free)" : ""), false, s.forge() ? 0xFF9A5C : 0x9FD3FF, s.id()));
				shown++;
			}
			for (int i = 0; i < Math.min(2, p.collectNext.size()); i++) {
				ForgePlan.Line l = p.collectNext.get(i);
				out.add(new Auto("Collect " + DashboardScreen.num(l.missing()) + " " + ForgeData.name(l.id), false, 0xC9D3E3, l.id));
			}
			if (p.complete && p.order.isEmpty()) out.add(new Auto("Every goal is done", true, 0x6BE68A, null));
		}
		auto = List.copyOf(out);
		return auto;
	}

	/** Your todos in the order to do them: important first, then as you sorted them; done ones last. */
	public static List<PlannerStore.Todo> ownSorted() {
		List<PlannerStore.Todo> out = new ArrayList<>(PlannerStore.get().todos);
		out.sort((a, b) -> a.done != b.done ? (a.done ? 1 : -1) : Integer.compare(b.prio, a.prio));
		return out;
	}

	// ------------------------------------------------------------------------------------------------ the HUD card --

	private record Line(String text, int color) {
	}

	private static List<Line> card = List.of();
	private static int open;
	private static long cardAt;

	/** The "Today" card: your next three open todos, then what the mining asks for. At home, in the Hub and on the mining islands. */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().todayHud || mc.player == null || mc.gui.screen() != null) return;
		Island here = BoardReader.island();
		if (here != Island.PRIVATE && here != Island.HUB && here != Island.DWARVEN && here != Island.HOLLOWS && here != Island.MINESHAFT) return;
		long now = System.currentTimeMillis();
		if (now - cardAt > 1000) {
			cardAt = now;
			List<Line> out = new ArrayList<>();
			int n = 0;
			for (PlannerStore.Todo t : ownSorted()) {
				if (t.done) continue;
				n++;
				if (out.size() < 3) out.add(new Line(t.text, t.prio > 0 ? 0xFF6B6B : t.prio < 0 ? 0x8A96A8 : 0xE4EAF4));
			}
			Island is = BoardReader.island();
			if (is == Island.DWARVEN || is == Island.HOLLOWS || is == Island.MINESHAFT) {
				for (Auto a : autoTodos()) {
					if (a.done()) continue;
					n++;
					if (out.size() < 3) out.add(new Line(a.text(), a.color()));
				}
			}
			card = List.copyOf(out);
			open = n;
		}
		if (card.isEmpty()) return;
		Font font = mc.font;
		int w = 150, h = 18 + card.size() * 12;
		int x = 6, y = Math.round(g.guiHeight() * 0.60f);
		HudLayout.begin(g, "today", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, 7);
			Glass.begin();
			for (int i = 0; i < card.size(); i++) Glass.round(g, x + 8, y + 19 + i * 12, 4, 4, 2, 0xFF000000 | card.get(i).color());
			Glass.end(g);
			g.text(font, "Today", x + 8, y + 5, 0xFFFFFFFF, true);
			String c = open + " open";
			g.text(font, c, x + w - 8 - font.width(c), y + 5, 0x90B8C4D6, false);
			for (int i = 0; i < card.size(); i++) g.text(font, Glass.ellipsize(font, card.get(i).text(), w - 26), x + 17, y + 17 + i * 12, 0xFFE4EAF4, false);
		} finally {
			HudLayout.end(g);
		}
	}

	/** Something changed that the card shows: draw it anew in the next frame. */
	public static void cardChanged() {
		cardAt = 0;
		autoAt = 0;
	}
}
