package dev.skyglass.mining;

import dev.skyglass.data.Prices;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Num;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

/**
 * The Fossil Excavator's digs (5.2, phase 12): what one "EXCAVATION COMPLETE" block's rewards are worth (the corpse profit's prices - on
 * Ironman what the NPC pays) minus the Suspicious Scrap it took, and the digs and their net worth since the game started. The chat's
 * one line for the block says both.
 * <p>
 * 15.12.2026: they are read here, whatever the chat does with the block, and stand on the mining card: the digs, what they brought, the fossils,
 * the Glacite Powder and the Fossil Essence. A dig that found nothing costs its scrap all the same.
 */
public final class Excavations {
	private Excavations() {
	}

	private static final Pattern AMOUNT = Pattern.compile("(?:^\\+?(\\d[\\d,]{0,11})x? .*)|(?:.* x(\\d[\\d,]{0,11})$)");
	private static int digs, fossils;
	private static double net;
	private static long powder, essence;
	private static double[] last;
	private static List<String> lastRewards = List.of();
	private static long lastAt;
	/** The block being read (null: none), and when it began. */
	private static List<String> block;
	private static long blockAt;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			String t = message.getString();
			if (block == null && !t.contains("EXCAVATION COMPLETE") && !t.contains("You didn't find anything")) return;
			onLine(Rx.noCodes(t), System.currentTimeMillis());
		});
	}

	static void onLine(String raw, long now) {
		String t = raw.strip();
		if (t.equals("EXCAVATION COMPLETE")) {
			block = new ArrayList<>();
			blockAt = now;
		} else if (t.startsWith("You didn't find anything. Maybe next time")) {
			block = null;
			add(List.of("nothing"));
		} else if (block != null) {
			if (t.startsWith("▬▬▬") || now - blockAt > 2500) {
				List<String> b = block;
				block = null;
				if (!b.isEmpty()) add(b);
			} else if (raw.startsWith("  ") && !t.isEmpty() && !t.equalsIgnoreCase("REWARDS")) block.add(t);
		}
	}

	/**
	 * {this dig's net, digs so far, their net} - the dig counted. {@code rewards}: the block's reward lines, plain. The same block a moment later
	 * (the chat's line asks, too) is not counted again.
	 */
	public static double[] add(List<String> rewards) {
		long now = System.currentTimeMillis();
		if (last != null && now - lastAt < 3000 && rewards.equals(lastRewards)) return last;
		double sum = 0;
		for (String r : rewards) {
			double v = CorpseProfit.lineValue(r);
			sum += v;
			if (r.contains("Glacite Powder")) powder += amount(r);
			else if (r.contains("Fossil Essence")) essence += amount(r);
			else if (!r.equals("nothing")) {
				if (r.endsWith(" Fossil")) fossils++;
				Finds.add(r, v);
			}
		}
		double v = sum - dev.skyglass.data.ItemValue.unit("SUSPICIOUS_SCRAP");
		digs++;
		net += v;
		lastAt = now;
		lastRewards = List.copyOf(rewards);
		return last = new double[] {v, digs, net};
	}

	/** "Glacite Powder x1,500" or "+1,500 Glacite Powder": 1500; 1 without a number. */
	static long amount(String line) {
		Matcher m = AMOUNT.matcher(line);
		if (!m.matches()) return 1;
		return Long.parseLong((m.group(1) != null ? m.group(1) : m.group(2)).replace(",", ""));
	}

	static void reset() {
		digs = fossils = 0;
		net = 0;
		powder = essence = 0;
		last = null;
	}

	/** A new session (/skyglass profit reset): the digs and the best finds. */
	public static void newSession() {
		reset();
		Finds.reset();
	}

	/** The rows of the mining card. */
	public static void rows(Widget w) {
		if (digs == 0) return;
		String worth = Math.abs(net) >= 1 ? (net >= 0 ? "+" : "-") + Prices.fmt(Math.abs(net)) : "";
		w.row("Excavations", String.valueOf(digs), worth).sign(Signs.SHOVEL);
		if (fossils > 0) w.row("Fossils", String.valueOf(fossils), "1 in " + Math.round(digs / (double) fossils)).sign(Signs.EGG);
		if (powder > 0) w.row("Powder dug up", "+" + Num.grouped(powder), "Glacite").sign(Signs.POWDER, Hues.POWDER);
		if (essence > 0) w.row("Fossil Essence", "+" + Num.grouped(essence)).sign(Signs.ESSENCE_FOSSIL);
	}
}
