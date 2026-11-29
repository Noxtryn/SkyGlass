package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Diana's Mythological Ritual: a card with the burrows you dug (and per hour), the mobs, Inquisitors and mobs since the last one, coins and
 * feathers; a title for every rare mob you dig out (an Inquisitor's says after how many mobs it came), and a waypoint for an Inquisitor a
 * party member shares.
 */
public final class Diana {
	private Diana() {
	}

	private static final Pattern BURROW = Pattern.compile("^You (?:dug out a Griffin Burrow!|finished the Griffin burrow chain!)(?: \\((\\d+)/(\\d+)\\))?");
	private static final Pattern MOB = Pattern.compile("^(?:Oh|Uh oh|Yikes|Oi|Good Grief|Danger|Woah)! You dug out (?:a )?([\\w\\s]+)!$");
	private static final Pattern COINS = Pattern.compile("^Wow! You dug out (\\d[\\d,]*(?:\\.\\d+)?) coins!$");
	// 1.56.29: a number is digits with at most one decimal point ("1.2.3" made Double.parseDouble throw out of the chat handler)
	private static final Pattern SHARE = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{2,16}): x: (-?\\d+(?:\\.\\d+)?),? y: (-?\\d+(?:\\.\\d+)?),? z: (-?\\d+(?:\\.\\d+)?)(.*)$");
	private static final Pattern SHARE2 = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{2,16}): A MINOS INQUISITOR has spawned near \\[(.*)] at Coords (-?\\d+) (-?\\d+) (-?\\d+)");
	private static final String[] RARE = {"Minos Inquisitor", "Sphinx", "Manticore", "King Minos"};

	private static int burrows, mobs, inquisitors, sinceInq, feathers;
	private static long coins, startedAt, lastAt;

	public static void onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana) return;
		long now = System.currentTimeMillis();
		if (BURROW.matcher(t).find()) {
			touch(now);
			burrows++;
			return;
		}
		Matcher m = MOB.matcher(t);
		if (m.matches()) {
			touch(now);
			mobs++;
			String mob = m.group(1).strip();
			boolean rare = false;
			for (String r : RARE) if (mob.equals(r)) rare = true;
			int after = -1;
			if (mob.equals("Minos Inquisitor")) {
				inquisitors++;
				after = sinceInq;
				sinceInq = 0;
			} else sinceInq++;
			if (rare) {
				// 1.56.29: no chat line with a [Share] button any more (SkyGlass writes no info lines) - the title says it
				Titles.show(mob.toUpperCase(Locale.ROOT), after >= 0 ? "dug out after " + after + " mobs" : "dug out", 0xFFAA00);
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
			}
			return;
		}
		Matcher c = COINS.matcher(t);
		if (c.matches()) {
			touch(now);
			double v = number(c.group(1).replace(",", ""));
			if (v > 0) coins += (long) v;
			return;
		}
		if (t.equals("RARE DROP! You dug out a Griffin Feather!")) {
			touch(now);
			feathers++;
			return;
		}
		// a party member shares a rare mob: a waypoint for it
		Minecraft mc = Minecraft.getInstance();
		Matcher s = SHARE.matcher(t);
		Matcher s2 = SHARE2.matcher(t);
		String who = null;
		int x = 0, y = 0, z = 0;
		if (s.matches() && (s.group(5).contains("Inquisitor") || s.group(5).contains("Sphinx") || s.group(5).contains("Manticore") || s.group(5).contains("King Minos")
				|| now - lastAt < 600_000)) {
			Integer cx = coord(s.group(2)), cy = coord(s.group(3)), cz = coord(s.group(4));
			if (cx != null && cy != null && cz != null) {
				who = s.group(1);
				x = cx;
				y = cy;
				z = cz;
			}
		} else if (s2.find()) {
			Integer cx = coord(s2.group(3)), cy = coord(s2.group(4)), cz = coord(s2.group(5));
			if (cx != null && cy != null && cz != null) {
				who = s2.group(1);
				x = cx;
				y = cy;
				z = cz;
			}
		}
		if (who != null && mc.player != null && !who.equals(mc.player.getGameProfile().name()) && cfg.dianaShared) {
			// named by the mob the line names; a line with bare coordinates (shared while digging) is a "shared spot", not an
			// Inquisitor (1.57.0: every party coordinate in the ten minutes after digging was called INQUISITOR)
			String label = "Shared spot";
			for (String r : RARE) {
				if (t.contains(r) || r.equals("Minos Inquisitor") && t.contains("Inquisitor")) {
					label = r;
					break;
				}
			}
			dev.skyglass.nav.Waypoints.add(label + " (" + who + ")", x, y, z);
			Titles.show(label.toUpperCase(Locale.ROOT), who + " - " + x + " " + y + " " + z, 0xFFAA00);
		}
	}

	/** A number from a chat line; NaN when it is none (never an exception in the chat handler, 1.56.29). */
	private static double number(String s) {
		try {
			return Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	/** A shared coordinate, rounded down; null when it is no number or outside the world (a typo in a party message). */
	private static Integer coord(String s) {
		double v = number(s);
		return Double.isNaN(v) || Math.abs(v) > 30_000_000 ? null : (int) Math.floor(v);
	}

	private static void touch(long now) {
		if (startedAt == 0) startedAt = now;
		lastAt = now;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (!cfg.diana || mc.player == null || mc.gui.screen() != null || lastAt == 0 || now - lastAt > 600_000) return;
		if (dev.skyglass.board.BoardReader.island() != dev.skyglass.board.Island.HUB) return; // Diana's burrows are in the Hub: the card stays there
		if (card == null || now - cardAt > 1000) {
			cardAt = now;
			double h = Math.max(1e-6, (now - startedAt) / 3_600_000.0);
			dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("diana", dev.skyglass.ui.Symbols.STAR, 0xFFAA00, "Diana", 140)
					.hero(String.format(Locale.ROOT, "%,d", burrows), "burrows").caption(h > 0.02 ? String.format(Locale.ROOT, "%,d an hour", Math.round(burrows / h)) : "");
			w.row("Mobs", String.valueOf(mobs));
			w.row(null, "Inquisitors", 0xFFFFAA00, String.valueOf(inquisitors), "");
			w.row(null, "Since Inquisitor", 0xFF000000 | (sinceInq >= 100 ? 0xFF6A5C : 0xFFC94A), String.valueOf(sinceInq), "");
			if (coins > 0) w.row("Coins", String.format(Locale.ROOT, "%,d", coins));
			if (feathers > 0) w.row("Feathers", String.valueOf(feathers));
			card = w.layout(mc.font);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
	}

	private static dev.skyglass.ui.Widget card;
	private static long cardAt;
}
