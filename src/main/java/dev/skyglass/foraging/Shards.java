package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.hud.HudLayout;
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

	private static final Pattern CAPTURE = Pattern.compile("^CAPTURE! You (?:caught an?|found) .+ and (?:gained|as a reward (?:he|she|they|it) gave you) (?:an?|(\\d+)x) (.+) Shard!$");
	private static final Pattern FISHED = Pattern.compile("^.*?CATCH! You caught(?: an?)? (.+) Shard(?: x(\\d+))?!$");
	private static final Pattern CAUGHT = Pattern.compile("^You caught(?: an?)?(?: x(\\d+))? (.+) Shards?!$");
	private static final Pattern CHARM = Pattern.compile("^CHARM! You charmed the .+ and received (\\d+) (.+) Shards?!$");
	private static final Pattern FLOOR = Pattern.compile("^FLOOR DROP! You found (.+) Shard on the ground!$");
	private static final Pattern FUSION = Pattern.compile("^FUSION! You obtained(?: an?)? (.+) Shard(?: x(\\d+))?!( NEW!)?$");
	private static final Pattern BOSS = Pattern.compile("^SHARD! Your contribution earned you the (.+) Shard!$");
	private static final Pattern SHARE = Pattern.compile("^LOOT SHARE!? You received (?:an?|(\\d+)x?) (.+) Shards? (?:for assisting .*|from .*)!$");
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

	private static int n(String s) {
		try {
			return s == null ? 1 : Math.max(1, Integer.parseInt(s));
		} catch (NumberFormatException e) {
			return 1;
		}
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

	private static double worth(String name) {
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
		Font font = mc.font;
		List<Map.Entry<String, int[]>> list = new ArrayList<>(GOT.entrySet());
		list.sort((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0]));
		int rows = Math.min(5, list.size());
		int w = 150, h = 26 + rows * 12 + (value >= 1 ? 10 : 0);
		int x = 6, y = Math.round(g.guiHeight() * 0.62f) - h - 6;
		HudLayout.begin(g, "shards", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(4, Math.min(10, cfg.cornerRadius)));
			g.item(new ItemStack(net.minecraft.world.item.Items.PRISMARINE_SHARD), x + 4, y + 3);
			g.text(font, "Shards", x + 22, y + 7, 0xFF55FFFF, true);
			double hours = Math.max(1, now - firstAt) / 3_600_000.0;
			String right = total + (hours > 0.02 ? "  " + Math.round(total / hours) + "/h" : "");
			g.text(font, right, x + w - 6 - font.width(right), y + 7, 0xFFC9D3E3, true);
			int ly = y + 22;
			for (int i = 0; i < rows; i++) {
				Map.Entry<String, int[]> e = list.get(i);
				boolean fresh = e.getKey().equals(lastName) && now - lastAt < 1500;
				if (fresh) Fx.sprite(g, Fx.GLOW, x + 12, ly + 3, 24, 0x55FFFF, 0.6f * (1 - (now - lastAt) / 1500f));
				g.pose().pushMatrix();
				g.pose().translate(x + 6, ly - 2);
				g.pose().scale(0.62f, 0.62f);
				g.item(icon(e.getKey()), 0, 0);
				g.pose().popMatrix();
				g.text(font, Glass.ellipsize(font, e.getKey(), w - 60), x + 20, ly, fresh ? 0xFFFFFFFF : 0xFFE4EAF4, true);
				String c = "×" + e.getValue()[0];
				g.text(font, c, x + w - 6 - font.width(c), ly, 0xFF55FFFF, true);
				ly += 12;
			}
			if (value >= 1) Fx.textCentered(g, font, "worth " + Prices.fmt(value), x + w / 2f, y + h - 5, 0.7f, 0xFFFFC93A);
		} finally {
			HudLayout.end(g);
		}
	}
}
