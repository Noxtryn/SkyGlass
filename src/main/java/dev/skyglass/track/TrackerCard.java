package dev.skyglass.track;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.board.SlayerCalc;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.PowderChests;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import static dev.skyglass.track.Tracker.*;

/** The profit tracker: its card and the pickup log on the HUD (4.28: out of {@link Tracker}). */
public final class TrackerCard {
	private TrackerCard() {
	}

	// -------------------------------------------------------------------------------------------------- draw --

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GlassConfig cfg = GlassConfig.get();
		if (cfg.pickupLog) pickupLog(g, mc.font, cfg);
		if (cfg.profitTracker) profit(g, mc, cfg);
	}

	record Pickup(Recent rec, String amount, String name, String worth, int amountWidth, int worthWidth, net.minecraft.world.item.ItemStack picture) {
	}

	static List<Pickup> pickups = List.of();
	static long pickupsAt;
	static int pickupsFor, pickupWidth;

	static void pickupLog(GuiGraphicsExtractor g, Font font, GlassConfig cfg) {
		long now = System.currentTimeMillis();
		long life = cfg.pickupLogSeconds * 1000L;
		if (RECENT.isEmpty()) return;
		if (now - pickupsAt >= 200 || RECENT.size() != pickupsFor) { // 4.15: not text, prices and pictures again every frame
			pickupsAt = now;
			RECENT.values().removeIf(r -> now - r.at > life);
			pickupsFor = RECENT.size();
			List<Recent> list = new ArrayList<>(RECENT.values());
			if (list.size() > 8) list = list.subList(list.size() - 8, list.size());
			List<Pickup> next = new ArrayList<>(list.size());
			int widest = 0;
			for (Recent r : list) {
				double v = price(r.key) * r.delta;
				String a = (r.delta > 0 ? "+" : "-") + String.format(Locale.ROOT, "%,d", Math.abs(r.delta));
				String val = Math.abs(v) >= 1 ? Prices.fmt(Math.abs(v)) : "";
				String name = Glass.ellipsize(font, r.name, 120);
				Pickup p = new Pickup(r, a, name, val, font.width(a), val.isEmpty() ? 0 : font.width(val), dev.skyglass.data.Icons.of(r.key));
				next.add(p);
				widest = Math.max(widest, p.amountWidth() + 4 + font.width(name) + (val.isEmpty() ? 0 : 10 + p.worthWidth()));
			}
			pickups = next;
			pickupWidth = widest;
		}
		if (pickups.isEmpty()) return;
		// a quiet list in the system look: the item, +N in green (or -N in red), the name, its value in grey; each line fades as it goes
		int w = pickupWidth + 16 + 13;
		int h = pickups.size() * 11 + 9;
		int x = g.guiWidth() / 2 + 100, y = g.guiHeight() - 28 - h;
		HudLayout.begin(g, "pickup", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(6, Math.min(12, cfg.cornerRadius + 4)));
			for (int i = 0; i < pickups.size(); i++) {
				Pickup r = pickups.get(i);
				float fade = Math.max(0f, Math.min(1f, (life - (now - r.rec().at)) / 600f));
				int ry = y + 5 + i * 11;
				if (r.picture() != null) {
					g.pose().pushMatrix();
					g.pose().translate(x + 7, ry - 1);
					g.pose().scale(0.5f, 0.5f);
					g.item(r.picture(), 0, 0);
					g.pose().popMatrix();
				}
				boolean plus = r.amount().startsWith("+");
				g.text(font, r.amount(), x + 19, ry, Glass.mulAlpha(0xFF000000 | (plus ? dev.skyglass.ui.Ui.GREEN : dev.skyglass.ui.Ui.RED), fade), false);
				g.text(font, r.name(), x + 19 + r.amountWidth() + 4, ry, Glass.mulAlpha(dev.skyglass.ui.Ui.LABEL, fade), false);
				if (!r.worth().isEmpty()) g.text(font, r.worth(), x + w - 8 - r.worthWidth(), ry, Glass.mulAlpha(dev.skyglass.ui.Ui.SECONDARY, fade), false);
			}
		} finally {
			HudLayout.end(g);
		}
	}

	static dev.skyglass.ui.Widget profitCard;
	static long profitAt;
	static Session profitSes;
	static String profitScen = "";

	/**
	 * The profit card (2.2): the island's total (big) with its pace and time, a pill per activity tracked on this island (the current one
	 * in the accent colour), then the items of the current activity - picture, white name, how many, what they are worth - and its own
	 * rows (slayer quests, pests, corpses, powder chests, commissions).
	 */
	static void profit(GuiGraphicsExtractor g, Minecraft mc, GlassConfig cfg) {
		long now = System.currentTimeMillis();
		boolean inv = mc.gui.screen() instanceof InventoryScreen;
		String scen = scenario();
		if (scen == null) {
			if (!inv || lastScen == null) return; // doing nothing tracked: the card of the last activity only in the inventory
			scen = lastScen;
		}
		if (dev.skyglass.mmm.MoneyHud.running()) return; // a money making method has its own card: one, not two
		if (dev.skyglass.mining.PowderLoot.active()) return; // 1.59.35: the same with the powder card while chests are being opened
		boolean all = cfg.trackerAllTime;
		Session live = SESSIONS.computeIfAbsent(scen, k -> new Session());
		Session ses = all ? TOTALS.computeIfAbsent(scen, k -> new Session()) : live;
		if (ses.items.isEmpty() || (!inv && (live.lastGainAt == 0 || now - live.lastGainAt > 180_000))) return;
		lastScen = scen;
		if (profitCard == null || now - profitAt >= 500 || profitSes != ses || !scen.equals(profitScen)) { // twice a second, not every frame
			profitAt = now;
			profitSes = ses;
			profitScen = scen;
			profitCard = buildProfit(mc.font, cfg, scen, all, now, live.lastGainAt);
		}
		if (profitCard == null) return;
		int y = Math.round(g.guiHeight() * 0.62f);
		if (y + profitCard.height() > g.guiHeight() - 4) y = g.guiHeight() - 4 - profitCard.height();
		profitCard.show(g, mc.font, 6, y);
	}

	static String lastScen;
	static final Map<ProfitRules.Activity, ItemStack> TOOL = new java.util.EnumMap<>(ProfitRules.Activity.class);

	/** The picture of an activity's pill (made on first use: no item may be made while the game starts). */
	static ItemStack tool(ProfitRules.Activity a) {
		return TOOL.computeIfAbsent(a, k -> new ItemStack(switch (k) {
			case MINING -> net.minecraft.world.item.Items.DIAMOND_PICKAXE;
			case FARMING -> net.minecraft.world.item.Items.GOLDEN_HOE;
			case FORAGING -> net.minecraft.world.item.Items.IRON_AXE;
			case FISHING -> net.minecraft.world.item.Items.FISHING_ROD;
			case COMBAT -> net.minecraft.world.item.Items.IRON_SWORD;
			case SLAYER -> net.minecraft.world.item.Items.NETHERITE_SWORD;
			case COMMISSIONS -> net.minecraft.world.item.Items.GOLDEN_SWORD;
		}));
	}

	/** What a tracker's items are worth (only those that fit it - an item saved before a rule changed drops out). */
	static double worth(Session s, String scen) {
		double t = 0;
		for (Entry e : s.items.values()) if (e.count != 0 && fits(scen, e.id, e.name)) t += price(e.id) * e.count;
		return t;
	}

	static dev.skyglass.ui.Widget buildProfit(Font font, GlassConfig cfg, String scen, boolean all, long now, long lastGainAt) {
		String place = scen.substring(0, scen.lastIndexOf(SEP));
		ProfitRules.Activity act = activityOf(scen);
		Map<String, Session> src = all ? TOTALS : SESSIONS;
		Session ses = src.get(scen);
		if (ses == null) return null;
		// the island: every activity tracked on it, with what it brought
		List<dev.skyglass.ui.Widget.Chip> chips = new ArrayList<>();
		double islandTotal = 0;
		long islandMs = 0;
		for (ProfitRules.Activity a : ProfitRules.Activity.values()) {
			String k = place + SEP + a.label;
			Session s = src.get(k);
			if (s == null || s.items.isEmpty()) continue;
			double v = worth(s, k) - extraCosts(k, a, all);
			islandTotal += v;
			islandMs += s.activeMs;
			chips.add(new dev.skyglass.ui.Widget.Chip(tool(a), a.label, Prices.fmt(v), a == act));
		}
		List<Object[]> valued = new ArrayList<>(); // each price looked up once, not in every comparison
		double total = 0;
		for (Entry e : ses.items.values()) {
			if (e.count == 0 || !fits(scen, e.id, e.name)) continue;
			double v = price(e.id) * e.count;
			total += v;
			valued.add(new Object[] {e, v});
		}
		valued.sort((a, b) -> Double.compare(Math.abs((Double) b[1]), Math.abs((Double) a[1])));
		double hours = islandMs / 3_600_000.0;
		long sec = islandMs / 1000;
		String time = (sec >= 3600 ? sec / 3600 + "h " : "") + (sec / 60 % 60) + "m" + (now - lastGainAt > AFK_MS ? " \u00b7 paused" : "");
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("profit", dev.skyglass.ui.Symbols.CHART, dev.skyglass.ui.Ui.GREEN, place, 196)
				.trailing(all ? "all time" : time);
		w.hero(Prices.fmt(islandTotal), "coins").caption(hours > 0.008 ? Prices.fmt(islandTotal / hours) + " per hour" : "just started");
		if (chips.size() > 1 || chips.size() == 1 && !chips.get(0).active()) w.chips(chips);
		else if (act != null) w.chips(List.of(new dev.skyglass.ui.Widget.Chip(tool(act), act.label, "", true)));
		w.rule();
		int shown = Math.min(cfg.profitItems, valued.size());
		for (int i = 0; i < shown; i++) {
			Entry e = (Entry) valued.get(i)[0];
			double v = (Double) valued.get(i)[1];
			boolean fresh = now - e.changedAt < 4000;
			// the name always in clear white (asked for); a fresh gain shows in its value, green for a moment
			w.item(dev.skyglass.data.Icons.of(e.id), e.name, dev.skyglass.ui.Ui.LABEL, Math.abs(v) >= 1 ? Prices.fmt(v) : "-",
					String.format(Locale.ROOT, "%,d\u00d7", e.count), fresh ? 0xFF6BE68A : 0xFFE4EAF4);
		}
		if (valued.size() > shown) w.row(null, "+ " + (valued.size() - shown) + " more", dev.skyglass.ui.Ui.SECONDARY, "", "");
		activityRows(w, cfg, scen, act, all, ses, hours);
		return w.layout(font);
	}

	/** What an activity cost that is no item: the slayer quests of this session. */
	static double extraCosts(String scen, ProfitRules.Activity a, boolean all) {
		if (all || a != ProfitRules.Activity.SLAYER) return 0;
		SlayerCalc.Info si = BoardTracker.slayer.info();
		double c = si == null ? 0 : si.coinsSpent();
		if (scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) c += dev.skyglass.mining.CorpseProfit.keysSpent;
		return c;
	}

	/**
	 * The profit card's rows that are no items (pests, commissions, corpses, powder chests, summoning eyes) for what you do now - for the
	 * money making cards that stand in its place.
	 */
	public static void extraRows(dev.skyglass.ui.Widget w) {
		String scen = scenario();
		Session ses = scen == null ? null : SESSIONS.get(scen);
		if (ses == null) return;
		activityRows(w, GlassConfig.get(), scen, activityOf(scen), false, ses, ses.activeMs / 3_600_000.0);
	}

	/** The rows of the current activity that are no items (the items are in the list above). */
	static void activityRows(dev.skyglass.ui.Widget w, GlassConfig cfg, String scen, ProfitRules.Activity act, boolean all, Session ses, double hours) {
		if (act == ProfitRules.Activity.SLAYER && !all) {
			SlayerCalc.Info si = BoardTracker.slayer.info();
			if (si != null && si.coinsSpent() > 0) w.row("Slayer quests (" + si.bosses() + ")", "-" + Prices.fmt(si.coinsSpent()));
		}
		if (scen.startsWith("Garden") && BoardTracker.counter("pests") > 0) {
			w.row("Pests killed", String.valueOf(BoardTracker.counter("pests")));
			if (!all && cfg.pestProfit && dev.skyglass.garden.PestProfit.any()) dev.skyglass.garden.PestProfit.rows(w);
		}
		if (act == ProfitRules.Activity.MINING) {
			if (BoardTracker.counter("commissions") > 0) w.row("Commissions", String.valueOf(BoardTracker.counter("commissions")));
			if (!all && (scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) && dev.skyglass.mining.CorpseProfit.looted() > 0) {
				dev.skyglass.mining.CorpseProfit.rows(w); // the corpses by kind; their keys come off the total (extraCosts)
			}
			if (!all && scen.startsWith("Crystal Hollows") && PowderChests.opened > 0 && System.currentTimeMillis() - chestAt < 300_000) {
				w.row("Powder chests", String.valueOf(PowderChests.opened));
				if (PowderChests.gemstone > 0) w.row("Gemstone powder", "+" + Prices.fmt(PowderChests.gemstone));
				if (PowderChests.mithril > 0) w.row("Mithril powder", "+" + Prices.fmt(PowderChests.mithril));
			}
		}
		if (scen.startsWith("The End")) { // summoning eyes: how many, and how many an hour at this pace
			Entry eye = ses.items.get("SUMMONING_EYE");
			if (eye != null && eye.count > 0) w.row("Summoning Eyes", String.valueOf(eye.count), hours > 0.008 ? String.format(Locale.ROOT, "%.1f/h", eye.count / hours) : "");
		}
	}
}
