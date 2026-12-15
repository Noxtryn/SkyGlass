package dev.skyglass.track;

import dev.skyglass.board.BoardTracker;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import dev.skyglass.mining.PowderChests;
import dev.skyglass.mmm.MoneyCards;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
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

/** The profit tracker's pickup log on the HUD, and the rows it adds to the money making cards (4.28: out of {@link Tracker}). */
public final class TrackerCard {
	private TrackerCard() {
	}

	// -------------------------------------------------------------------------------------------------- draw --

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		GlassConfig cfg = GlassConfig.get();
		if (cfg.pickupLog) pickupLog(g, mc.font, cfg);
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
		// a quiet list: the item, +N in green (or -N in red), the name in its colour, its value in grey; each line has a field of green or red, and fades as it goes
		int w = pickupWidth + 16 + 13;
		int h = pickups.size() * 11 + 9;
		int x = g.guiWidth() / 2 + 100, y = g.guiHeight() - 28 - h;
		HudLayout.begin(g, "pickup", x, y, w, h);
		try {
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, w, h, Math.max(6, Math.min(12, cfg.cornerRadius + 4)));
				for (int i = 0; i < pickups.size() && !dev.skyglass.gui.Theme.classic(); i++) {
					int c = pickups.get(i).amount().startsWith("+") ? Hues.GOOD : Hues.BAD;
					float fade = Math.max(0f, Math.min(1f, (life - (now - pickups.get(i).rec().at)) / 600f));
					Bands.box(g, x + 1, y + 4 + i * 11, w - 2, 10, Glass.argb(Math.round(0x50 * fade), c), Glass.argb(0x06, c));
				}
			} finally {
				Glass.end(g);
			}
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
				g.text(font, r.name(), x + 19 + r.amountWidth() + 4, ry, Glass.mulAlpha(MoneyCards.color(r.rec().key), fade), false);
				if (!r.worth().isEmpty()) g.text(font, r.worth(), x + w - 8 - r.worthWidth(), ry, Glass.mulAlpha(dev.skyglass.ui.Ui.SECONDARY, fade), false);
			}
		} finally {
			HudLayout.end(g);
		}
	}

	/** What this session's activity has besides its items (pests, commissions, corpses, powder chests, summoning eyes), on the card of its method. */
	public static void extraRows(dev.skyglass.ui.Widget w) {
		String scen = scenario();
		Session ses = scen == null ? null : SESSIONS.get(scen);
		if (ses == null) return;
		ProfitRules.Activity act = activityOf(scen);
		double hours = ses.activeMs / 3_600_000.0;
		if (scen.startsWith("Garden") && BoardTracker.counter("pests") > 0) {
			w.band(Signs.BUG, "Pests", Hues.BAD);
			w.row("Pests killed", String.valueOf(BoardTracker.counter("pests"))).sign(Signs.BUG);
			if (GlassConfig.get().pestProfit && dev.skyglass.garden.PestProfit.any()) dev.skyglass.garden.PestProfit.rows(w);
		}
		if (act == ProfitRules.Activity.MINING) {
			w.band(Signs.PICKAXE, "This session", Hues.MINING);
			if (BoardTracker.counter("commissions") > 0) w.row("Commissions", String.valueOf(BoardTracker.counter("commissions"))).sign(Signs.CHECK, Hues.COMMISSIONS);
			if (scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) dev.skyglass.mining.ShaftRun.rows(w); // 15.12.2026: the mineshafts of the session
			if ((scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) && dev.skyglass.mining.CorpseProfit.looted() > 0) {
				dev.skyglass.mining.CorpseProfit.rows(w); // the corpses by kind, with what their keys cost
			}
			if (scen.startsWith("Glacite Tunnels") || scen.startsWith("Mineshaft")) { // 15.12.2026: the Fossil Excavator, and the best of both
				dev.skyglass.mining.Excavations.rows(w);
				dev.skyglass.mining.Finds.rows(w);
			}
			if (scen.startsWith("Crystal Hollows") && PowderChests.opened > 0 && System.currentTimeMillis() - chestAt < 300_000) {
				w.row("Powder chests", String.valueOf(PowderChests.opened)).sign(Signs.CHEST, MoneyCards.GOLD);
				if (PowderChests.gemstone > 0) w.row("Gemstone powder", "+" + Prices.fmt(PowderChests.gemstone)).sign(Signs.POWDER, Hues.POWDER);
				if (PowderChests.mithril > 0) w.row("Mithril powder", "+" + Prices.fmt(PowderChests.mithril)).sign(Signs.POWDER, Hues.GOOD);
			}
		}
		if (scen.startsWith("The End")) { // summoning eyes: how many, and how many an hour at this pace
			Entry eye = ses.items.get("SUMMONING_EYE");
			if (eye != null && eye.count > 0) w.row("Summoning Eyes", String.valueOf(eye.count), hours > 0.008 ? String.format(Locale.ROOT, "%.1f/h", eye.count / hours) : "").sign(Signs.EYE);
		}
	}
}
