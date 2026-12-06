package dev.skyglass.garden;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Titles;
import dev.skyglass.util.Rx;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * The Garden's short titles (5.2, phase 9 of {@code docs/PHASES-5X.md}), each on its own switch - the wording is the game's, from the
 * owner's logs and his cached items:
 * <ul>
 * <li><b>Pests spawned</b> - "YUCK! 3 ൠ Pest have spawned in Plot - 1!" (also "EWW!"): a title, and the scoreboard says how long ago.</li>
 * <li><b>The pest cooldown ends</b> - the tab list's "Cooldown: 1m 12s" passes the seconds you chose.</li>
 * <li><b>A pest trap</b> is full or has no bait - the tab list's "Full Traps:" / "No Bait:" stop saying "None".</li>
 * <li><b>The composter runs out</b> - its "Time Left:" falls under five minutes.</li>
 * <li><b>A spray is over</b> (6.12.2026) - the tab list says the time of the plot you stand on; SkyGlass keeps it for every plot you stood on,
 * so the title comes wherever you are on the Garden.</li>
 * </ul>
 * And what the pest ESP colours: the pest your vacuum's vinyl calls ("Now Playing: Slow and Groovy (Slug)") and the pests of the
 * running Jacob's contest's crop.
 */
public final class GardenAlerts {
	private GardenAlerts() {
	}

	/**
	 * The lines of pests that spawned: "YUCK! 3 ൠ Pests have spawned in Plot - 1!" (the owner's logs) and - 6.12.2026, the SkyHanni-REPO's
	 * patterns (MIT) - a single one, "EWW! A ൠ Pest has appeared in Plot - 5!", and the same "in The Barn!". Before, one pest alone went unseen.
	 */
	private static final Pattern SPAWNED = Pattern.compile("^[A-Z]+! (\\d+|A) .{0,3}Pests? ha(?:ve|s) (?:spawned|appeared) in (?:Plot - )?(The Barn|\\S+?)!$");
	/** The time in the tab list's "Spray: Compost (12m 5s)". */
	private static final Pattern IN_BRACKETS = Pattern.compile("\\(([\\dhms ]+)\\)");
	/** The Farming Fortune killing pests gave you, in the tab list's pest widget: "+66☘ 28m 12s" (or "INACTIVE"). */
	private static final Pattern BONUS = Pattern.compile("^\\+(\\d+)\\D* ?((?:\\d+[hms] ?)*)$");
	private static final Pattern TIME = Pattern.compile("^(?:(\\d+)h)? ?(?:(\\d+)m)? ?(?:(\\d+)s)?$");
	private static final Pattern BAG = Pattern.compile("^Vacuum Bag: (\\d[\\d,]*) .{0,3}Pests?$");
	private static final Pattern PLAYING = Pattern.compile("^Now Playing: .+\\((.+)\\)$");
	/** The composter's warning: under five minutes left. */
	static final int COMPOSTER_SECS = 300;

	private static long lastSpawnAt;
	private static int ticks, cooldownWas = -1, composterWas = -1;
	private static String fullWas, baitWas;
	private static Pest vinyl;
	private static Crop contest;
	private static ItemStack vinylFrom;

	// ------------------------------------------------------------------------------------------------ the game's words (tested)

	/** "YUCK! 3 ൠ Pest have spawned in Plot - 1!" - {count, plot} (the barn: "The Barn"); null for any other line. */
	static String[] spawned(String plain) {
		Matcher m = SPAWNED.matcher(plain);
		return m.matches() ? new String[] {m.group(1).equals("A") ? "1" : m.group(1), m.group(2)} : null;
	}

	/** The fortune for killed pests: {"+66", "28m 12s"}, {"", ""} when it is not running; null without the line. */
	static String[] bonus(String v) {
		if (v == null || v.isBlank()) return null;
		Matcher m = BONUS.matcher(v.strip());
		return m.matches() ? new String[] {"+" + m.group(1), m.group(2).strip()} : new String[] {"", ""};
	}

	/** The seconds left of "Compost (12m 5s)"; 0 for "None"; -1 when the tab list does not say. */
	static int sprayLeft(String spray) {
		if (spray == null || spray.isBlank()) return -1;
		Matcher m = IN_BRACKETS.matcher(spray);
		return m.find() ? Math.max(0, seconds(m.group(1).strip())) : 0;
	}

	/** "1m 12s", "45s", "1h 2m 3s" - in seconds; -1 for anything else ("INACTIVE", "READY"). */
	static int seconds(String s) {
		if (s == null) return -1;
		Matcher m = TIME.matcher(s.strip());
		if (!m.matches() || m.group(1) == null && m.group(2) == null && m.group(3) == null) return -1;
		int h = m.group(1) == null ? 0 : Integer.parseInt(m.group(1)), mi = m.group(2) == null ? 0 : Integer.parseInt(m.group(2)),
				se = m.group(3) == null ? 0 : Integer.parseInt(m.group(3));
		return h * 3600 + mi * 60 + se;
	}

	/** A vacuum's "Vacuum Bag: 15,886 Pests" - the number; -1 when the lore has none. */
	public static long bag(List<String> lore) {
		for (String l : lore) {
			Matcher m = BAG.matcher(l.strip());
			if (m.matches()) return Long.parseLong(m.group(1).replace(",", ""));
		}
		return -1;
	}

	/** A vacuum's "Now Playing: Slow and Groovy (Slug)" - the pest its vinyl calls; null when none plays. */
	static Pest playing(List<String> lore) {
		for (String l : lore) {
			Matcher m = PLAYING.matcher(l.strip());
			if (m.matches()) return Pest.of(m.group(1));
		}
		return null;
	}

	/** The crop of the running Jacob's contest: the line after "Jacob's Contest" on the scoreboard names it; null when none runs. */
	static Crop contestCrop(List<String> lines) {
		for (int i = 0; i + 1 < lines.size(); i++) {
			if (!lines.get(i).startsWith("Jacob's Contest")) continue;
			String next = lines.get(i + 1).toLowerCase(Locale.ROOT);
			Crop best = null;
			for (Crop c : Crop.values()) if (next.contains(c.label().toLowerCase(Locale.ROOT)) && (best == null || c.label().length() > best.label().length())) best = c;
			return best;
		}
		return null;
	}

	/** "3m 12s ago" - how long ago, short. */
	public static String ago(long ms) {
		long s = Math.max(0, ms / 1000);
		return (s >= 3600 ? s / 3600 + "h " + s % 3600 / 60 + "m" : s >= 60 ? s / 60 + "m " + s % 60 + "s" : s + "s") + " ago";
	}

	// ------------------------------------------------------------------------------------------------ in the game

	/** When pests last spawned (0: not seen since the start). */
	public static long lastSpawnAt() {
		return lastSpawnAt;
	}

	/** The pest your vacuum's vinyl calls right now (null: none). */
	public static Pest vinyl() {
		return vinyl;
	}

	/** The crop of the running Jacob's contest (null: none). */
	public static Crop contest() {
		return contest;
	}

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			try {
				String text = message.getString();
				if (!text.contains("Pest") || !text.contains(" in ")) return;
				String[] s = spawned(Rx.noCodes(text).strip());
				if (s == null) return;
				lastSpawnAt = System.currentTimeMillis();
				if (GlassConfig.get().pestSpawnTitle) Titles.show(s[0].equals("1") ? "PEST" : "PESTS", (s[0].equals("1") ? "" : s[0] + " ") + "in " + (s[1].equals("The Barn") ? "the barn" : "plot " + s[1]), 0xFF5A5A);
			} catch (RuntimeException e) {
				dev.skyglass.combat.Alerts.chatError(e); // never out of the chat packet's handler
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(GardenAlerts::tick);
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 20 != 0) return;
		if (mc.player == null || BoardReader.island() != Island.GARDEN) {
			cooldownWas = composterWas = -1;
			fullWas = baitWas = null;
			return;
		}
		try {
			GlassConfig cfg = GlassConfig.get();
			TabInfo tab = BoardReader.tab();
			if (tab != null) {
				int cd = seconds(tab.pairs("pests").get("Cooldown"));
				int warn = Math.max(1, cfg.pestCooldownSecs);
				if (cfg.pestCooldownWarn && cd >= 0 && cooldownWas > warn && cd <= warn && !Loadouts.speaksNow(cfg)) Titles.show("PEST COOLDOWN", "over in " + cd + "s", 0xFFD76B);
				cooldownWas = cd;
				java.util.Map<String, String> traps = tab.pairs("pest traps");
				String full = traps.get("Full Traps"), bait = traps.get("No Bait");
				if (cfg.pestTrapAlerts) {
					if (changedToSome(fullWas, full)) Titles.show("TRAP FULL", full, 0xFFD76B);
					if (changedToSome(baitWas, bait)) Titles.show("NO BAIT", bait, 0xFF8A5C);
				}
				fullWas = full;
				baitWas = bait;
				int left = seconds(tab.pairs("composter").get("Time Left"));
				if (cfg.composterLow && left > 0 && composterWas > COMPOSTER_SECS && left <= COMPOSTER_SECS)
					Titles.show("COMPOSTER", "runs out in " + Math.max(1, left / 60) + "m", 0xD9B77A);
				composterWas = left;
				sprays(cfg, tab);
			}
			if (ticks % 40 == 0) {
				vinyl = vinylNow(mc);
				BoardState st = BoardReader.state();
				contest = st == null ? null : contestCrop(st.lines);
			}
		} catch (RuntimeException e) {
			dev.skyglass.debug.DebugLog.error("garden.GardenAlerts", e);
		}
	}

	/** A value that said "None" (or was not known yet: no title on the first look) and now names something. */
	static boolean changedToSome(String before, String now) {
		return before != null && now != null && before.equalsIgnoreCase("None") && !now.equalsIgnoreCase("None") && !now.isBlank();
	}

	/** The spray's time of the plot you stand on is kept; a title when the time of any plot has run out. */
	private static void sprays(GlassConfig cfg, TabInfo tab) {
		String spray = tab.pairs("pests").get("Spray");
		if (spray == null) spray = tab.pairs("plot").get("Spray");
		BoardState here = BoardReader.state();
		String plot = here == null || here.location == null ? "" : here.location.strip();
		long now = System.currentTimeMillis();
		java.util.Map<String, Long> kept = dev.skyglass.board.BoardTracker.garden().sprays;
		String over = spraysOver(kept, plot.startsWith("Plot - ") ? plot : "", sprayLeft(spray), now);
		if (over == null) return;
		dev.skyglass.board.BoardTracker.gardenChanged();
		if (cfg.sprayOverTitle && !over.isEmpty()) Titles.show("SPRAY OVER", over, 0x8AF0FF);
	}

	/**
	 * Keeps {@code kept} (plot - when its spray ends) up to date with what the tab list says about {@code plot} ({@code left} as
	 * {@link #sprayLeft} reads it). Returns the plots whose spray ran out just now ("Plot - 5, Plot - 9"), "" when only a time was added or
	 * taken away, null when nothing changed.
	 */
	static String spraysOver(java.util.Map<String, Long> kept, String plot, int left, long now) {
		boolean changed = false;
		if (!plot.isEmpty() && left > 0) {
			Long had = kept.get(plot);
			long until = now + left * 1000L;
			if (had == null || Math.abs(had - until) > 90_000) changed = true; // the tab list rounds to the minute: the first time stays
			if (had == null || Math.abs(had - until) > 90_000) kept.put(plot, until);
		} else if (!plot.isEmpty() && left == 0 && kept.containsKey(plot) && kept.get(plot) - now > 90_000) {
			kept.remove(plot); // washed off long before its time
			changed = true;
		}
		StringBuilder over = new StringBuilder();
		for (java.util.Iterator<java.util.Map.Entry<String, Long>> it = kept.entrySet().iterator(); it.hasNext(); ) {
			java.util.Map.Entry<String, Long> e = it.next();
			boolean gone = e.getKey().equals(plot) && left >= 0 ? left == 0 : e.getValue() <= now;
			if (!gone) continue;
			if (now - e.getValue() < 60_000) over.append(over.length() > 0 ? ", " : "").append(e.getKey()); // not one that ended while you were away
			it.remove();
			changed = true;
		}
		return changed ? over.toString() : null;
	}

	/** The vinyl of the vacuum in your inventory - its lore read again only when the vacuum's stack changed. */
	private static Pest vinylNow(Minecraft mc) {
		var inv = mc.player.getInventory();
		for (int i = 0; i < 36; i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty() || !SbKey.idOf(s).contains("VACUUM")) continue;
			if (s != vinylFrom) {
				vinylFrom = s;
				vinyl = playing(ItemUtil.lore(s));
			}
			return vinyl;
		}
		vinylFrom = null;
		return null;
	}
}
