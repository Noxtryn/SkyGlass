package dev.skyglass.planner;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
	private static int ticks = dev.skyglass.pace.Beat.phase();

	public static void init() {
		// a todo ticked just before quitting is not lost
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			PlannerStore.flush();
			dev.skyglass.track.Tracker.flush(); // 7.12.2026: the profit cards' numbers of all time, to the last drop
			dev.skyglass.mining.PowderLoot.flush();
			dev.skyglass.mmm.Grinds.flush();
			dev.skyglass.combat.Ghosts.flush();
			dev.skyglass.events.DianaCard.flush();
		});
		Beat.end("planner.Ironman", mc -> {
			if (mc.player == null || ++ticks % 40 != 0) return; // twice a second is plenty: the forge shows minutes
			PlannerStore.rollDay();
			readForge();
			forgeReady();
			if (ticks % 400 == 0) PlannerStore.flush();
		});
	}

	/** (1.57.1) The forge slots seen still at work ("number|item"): one of them that is done now gets its title, once. */
	private static final java.util.Set<String> FORGING = new java.util.HashSet<>();

	/**
	 * (1.57.1) "FORGE READY" with the item, once, when a forge slot finishes - on any island: the slots are kept with their finishing
	 * times (the tab list shows them only in the mines), so the time alone says it. Only a slot seen still at work in this game counts:
	 * what finished while you were away is on the "Today" card ("Claim ... from the forge"), it gets no title on every join. Off SkyBlock
	 * it waits until you are back. Off the mines the time comes from the tab list's minutes, so it can be up to a minute off.
	 */
	private static void forgeReady() {
		dev.skyglass.board.BoardState st = BoardReader.state();
		if (st == null || !st.skyblock) return;
		long now = System.currentTimeMillis();
		String first = null;
		int done = 0;
		for (PlannerStore.Slot s : PlannerStore.get().forge) {
			if (s.empty || s.readyAt <= 0 || s.name == null || s.name.isEmpty()) continue;
			String key = s.number + "|" + s.name;
			if (s.readyAt > now) FORGING.add(key);
			else if (FORGING.remove(key)) {
				if (first == null) first = s.name;
				done++;
			}
		}
		// slots done at the same moment share one title: a second one would only replace the first
		if (done > 0 && GlassConfig.get().forgeReadyTitle) dev.skyglass.gui.LuckShow.alert("FORGE READY", first + (done > 1 ? " + " + (done - 1) + " more" : ""), 0xFFD76B);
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

	private static dev.skyglass.ui.Widget card;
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
			dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("today", Signs.CHECK, Hues.ISLAND, "Today", 168);
			int n = 0, shown = 0;
			for (PlannerStore.Todo t : ownSorted()) {
				if (t.done) continue;
				n++;
				if (shown++ < 3) w.row(null, t.text, 0xFF000000 | (t.prio > 0 ? 0xFF6B6B : t.prio < 0 ? 0x8A96A8 : 0xE4EAF4), "", "").sign(t.prio > 0 ? Signs.FLAG : Signs.CHECK);
			}
			if (here == Island.DWARVEN || here == Island.HOLLOWS || here == Island.MINESHAFT) {
				for (Auto a : autoTodos()) {
					if (a.done()) continue;
					n++;
					if (shown++ < 3) w.row(null, a.text(), 0xFF000000 | a.color(), "", "").sign(Signs.PICKAXE);
				}
			}
			card = n == 0 ? null : w.trailing(n + " open").layout(mc.font);
		}
		if (card != null) card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.60f));
	}

	/** Something changed that the card shows: draw it anew in the next frame. */
	public static void cardChanged() {
		cardAt = 0;
		autoAt = 0;
	}
}
