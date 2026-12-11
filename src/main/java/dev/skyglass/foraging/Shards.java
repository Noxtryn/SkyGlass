package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.events.Diana;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Attribute shards, wherever they come from - caught while hunting, charmed, found on the floor, fished, shared, fused, earned from a boss.
 * Each one pops up with its picture and what it is worth; a new shard from the fusion machine, a boss shard and a maxed attribute get a
 * bigger moment. A session card lists what came (most first), how many in all, what they are worth and how many an hour.
 */
public final class Shards {
	private Shards() {
	}

	// CAPTURE, CAUGHT, CHARM and SHARE are read by HuntingChat too (the short chat lines): the amount is group 1, the shard group 2
	static final Pattern CAPTURE = Pattern.compile("^CAPTURE! You (?:caught an?|found) .+ and (?:gained|as a reward (?:he|she|they|it) gave you) (?:an?|(\\d+)x) (.+) Shard!$");
	private static final Pattern FISHED = Pattern.compile("^.*?CATCH! You caught(?: an?)? (.+) Shard(?: x(\\d+))?!$");
	static final Pattern CAUGHT = Pattern.compile("^You caught(?: an?)?(?: x(\\d+))? (.+) Shards?!$");
	static final Pattern CHARM = Pattern.compile("^CHARM! You charmed the .+ and received (\\d+) (.+) Shards?!$");
	private static final Pattern FLOOR = Pattern.compile("^FLOOR DROP! You found (.+) Shard on the ground!$");
	private static final Pattern FUSION = Pattern.compile("^FUSION! You obtained(?: an?)? (.+) Shard(?: x(\\d+))?!( NEW!)?$");
	private static final Pattern BOSS = Pattern.compile("^SHARD! Your contribution earned you the (.+) Shard!$");
	static final Pattern SHARE = Pattern.compile("^LOOT SHARE!? You received (?:an?|(\\d+)x?) (.+) Shards? (?:for assisting .*|from .*)!$");
	private static final Pattern ATTR = Pattern.compile("^\\+(\\d+) (.+) Attribute \\(Level (\\d+)\\)(?: - (\\d+) more to upgrade!| MAXED)$");

	private static final Map<String, int[]> GOT = new LinkedHashMap<>();
	private static final Map<String, Integer> ATTR_LEVEL = new java.util.HashMap<>();
	private static double value;
	private static int total;
	private static long firstAt, lastAt;
	private static String lastName = "";

	/** A chat line (plain). Returns true when it was a shard line (other handlers leave it alone). */
	public static boolean onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (!t.contains("Shard") && !t.contains("Attribute")) return false;
		Matcher m;
		if ((m = CAPTURE.matcher(t)).matches()) return got(m.group(2), n(m.group(1)), "CAPTURE", cfg);
		if ((m = CHARM.matcher(t)).matches()) return got(m.group(2), n(m.group(1)), "CHARM", cfg);
		if ((m = FLOOR.matcher(t)).matches()) return got(m.group(1), 1, "FLOOR DROP", cfg);
		if ((m = BOSS.matcher(t)).matches()) return got(m.group(1), 1, "BOSS", cfg);
		if ((m = SHARE.matcher(t)).matches()) return got(m.group(2), n(m.group(1)), "LOOT SHARE", cfg);
		if ((m = FUSION.matcher(t)).matches()) return got(m.group(1), n(m.group(2)), m.group(3) != null ? "NEW" : "FUSION", cfg);
		if ((m = FISHED.matcher(t)).matches()) return got(m.group(1), n(m.group(2)), "CATCH", cfg);
		if ((m = CAUGHT.matcher(t)).matches()) return got(m.group(2), n(m.group(1)), "CATCH", cfg);
		if ((m = ATTR.matcher(t)).matches()) {
			String name = m.group(2);
			int lv = Integer.parseInt(m.group(3));
			Integer old = ATTR_LEVEL.put(name, lv);
			if (cfg.shardMoments) {
				if (m.group(4) == null) LuckShow.big("MAXED", name + " Attribute - level " + lv, 0xFFC93A, icon(name), 0, true);
				else if (old != null && lv > old) LuckShow.flash("LVL " + lv, name + " Attribute", 0x55FFFF);
			}
			return true;
		}
		return false;
	}

	static int n(String s) {
		try {
			return s == null ? 1 : Math.max(1, Integer.parseInt(s));
		} catch (NumberFormatException e) {
			return 1;
		}
	}

	/** The id of a shard by its name, for other parts of SkyGlass. */
	public static String idOfShard(String name) {
		return idOf(name);
	}

	/** The id of a shard by its name ("Littlefoot" -> SHARD_LITTLEFOOT). */
	static String idOf(String name) {
		String byName = Icons.idOf("Shard " + name);
		if (byName != null) return byName;
		return "SHARD_" + name.strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
	}

	private static ItemStack icon(String name) {
		ItemStack st = Icons.of(idOf(name));
		return st != null ? st : new ItemStack(net.minecraft.world.item.Items.PRISMARINE_SHARD);
	}

	/** What one shard sells for at the Bazaar (0: unknown). */
	static double worth(String name) {
		double[] bz = Prices.bazaar(idOf(name));
		return bz != null && bz[1] > 0 ? bz[1] : 0;
	}

	private static boolean got(String rawName, int n, String how, GlassConfig cfg) {
		String name = rawName.strip();
		long now = System.currentTimeMillis();
		if (firstAt == 0 || now - lastAt > 15 * 60_000) { // a new session after a quarter of an hour without shards
			GOT.clear();
			value = 0;
			total = 0;
			firstAt = now;
		}
		lastAt = now;
		lastName = name;
		GOT.computeIfAbsent(name, k -> new int[1])[0] += n;
		total += n;
		double v = worth(name) * n;
		value += v;
		String id = idOf(name);
		if (dev.skyglass.combat.Ghosts.onShard(name, n, id, icon(name))) return true; // a Ghost Shard in the Mist: the ghost card shows it
		if (!how.equals("FUSION") && !how.equals("NEW") && Diana.onShard(name, n, id)) return true;
		if (!cfg.shardMoments) return true;
		String vs = v >= 1 ? "  " + Prices.fmt(v) : "";
		switch (how) {
			case "NEW" -> LuckShow.big("NEW SHARD", name + vs, 0xFF7AD9, icon(name), v, true);
			case "BOSS" -> LuckShow.stamp("BOSS SHARD", name + vs, 0xFFC93A, icon(name));
			case "FLOOR DROP" -> LuckShow.stamp("FLOOR DROP", name + vs, 0x6BE68A, icon(name));
			default -> LuckShow.pop("+" + (n > 1 ? n + " " : "") + name + " Shard" + vs, how.equals("CHARM") ? 0xFF7AD9 : 0x55FFFF, icon(name));
		}
		return true;
	}

	/** The shards card: while shards came in the last ten minutes. */
	public static void render(GuiGraphicsExtractor g) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (!cfg.shardCard || GOT.isEmpty() || now - lastAt > 10 * 60_000 || mc.gui.screen() != null) return;
		if (card == null || now - cardAt > 500) {
			cardAt = now;
			List<Map.Entry<String, int[]>> list = new ArrayList<>(GOT.entrySet());
			list.sort((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0]));
			double hours = Math.max(1, now - firstAt) / 3_600_000.0;
			dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("shards", Signs.SHARD, 0x4FE0F0, "Shards", 164).hero(String.valueOf(total), "shards").heroColor(0xFF6FE8F5);
			if (hours > 0.02) w.row(null, "Per hour", dev.skyglass.ui.Ui.FIELD, String.valueOf(Math.round(total / hours)), "", 0xFF000000 | Hues.GOOD).sign(Signs.UP);
			if (value >= 1) w.row(null, "Worth", dev.skyglass.ui.Ui.FIELD, Prices.fmt(value), "", 0xFF000000 | dev.skyglass.mmm.MoneyCards.GOLD).sign(Signs.COIN);
			w.band(Signs.SHARD, "What came", 0x4FE0F0);
			for (int i = 0; i < Math.min(5, list.size()); i++) {
				Map.Entry<String, int[]> e = list.get(i);
				boolean fresh = e.getKey().equals(lastName) && now - lastAt < 1500; // the one that just came, a moment brighter
				w.row(icon(e.getKey()), e.getKey(), fresh ? 0xFF9FFFFF : dev.skyglass.ui.Ui.LABEL, "×" + e.getValue()[0], "").sign(Signs.SHARD);
			}
			card = w.layout(mc.font);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.62f) - card.height() - 6);
	}

	private static dev.skyglass.ui.Widget card;
	private static long cardAt;
}
