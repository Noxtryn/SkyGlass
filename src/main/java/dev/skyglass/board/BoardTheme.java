package dev.skyglass.board;

import dev.skyglass.ui.Hues;
import java.util.Locale;

/** The colour of each category of the scoreboard (and of the tab list's columns), by its heading: {@link Hues}, so it is the same on every island and card. */
public final class BoardTheme {
	private BoardTheme() {
	}

	/** Turns colours that are nearly the same away from each other, in place (greys stay): no two cards of one panel share a colour. */
	public static void spread(int[] rgb) {
		java.util.List<Float> used = new java.util.ArrayList<>();
		for (int i = 0; i < rgb.length; i++) {
			float[] hsb = java.awt.Color.RGBtoHSB((rgb[i] >> 16) & 255, (rgb[i] >> 8) & 255, rgb[i] & 255, null);
			if (hsb[1] <= 0.2f) continue;
			float hue = hsb[0];
			for (int t = 0; t < 12 && near(hue, used); t++) hue = (hue + 0.09f) % 1f;
			used.add(hue);
			rgb[i] = java.awt.Color.HSBtoRGB(hue, hsb[1], hsb[2]) & 0xFFFFFF;
		}
	}

	private static boolean near(float hue, java.util.List<Float> others) {
		for (float o : others) {
			float d = Math.abs(hue - o);
			if (Math.min(d, 1f - d) < 0.035f) return true;
		}
		return false;
	}

	/** Whether a category has a colour of its own. */
	static boolean known(String title) {
		return own(title) >= 0;
	}

	public static int color(String title) {
		int own = own(title);
		if (own >= 0) return own;
		// anything else (a heading from a module that names itself): a stable colour from the name
		float hue = Math.floorMod(title.toLowerCase(Locale.ROOT).strip().hashCode(), 360) / 360f;
		return java.awt.Color.HSBtoRGB(hue, 0.45f, 0.95f) & 0xFFFFFF;
	}

	private static int own(String title) {
		String s = title.toLowerCase(Locale.ROOT).strip();
		if (s.startsWith("players")) return 0x6BE68A;
		if (s.startsWith("info")) return 0x62C4FF;
		if (s.startsWith("stats")) return 0xFF7A8A;
		if (s.startsWith("essence")) return 0xC77DFF;
		if (s.startsWith("upgrades")) return 0xFFC94D;
		if (s.startsWith("island")) return Hues.ISLAND;
		if (s.startsWith("alert")) return Hues.ALERT;
		if (s.startsWith("wallet")) return Hues.MONEY;
		if (s.startsWith("perk")) return Hues.PERKS;
		if (s.startsWith("powder")) return Hues.POWDER;
		if (s.startsWith("mining")) return Hues.MINING;
		if (s.startsWith("commission")) return Hues.COMMISSIONS;
		if (s.startsWith("forge")) return Hues.FORGE;
		if (s.startsWith("slayer")) return Hues.SLAYER;
		if (s.startsWith("garden") || s.startsWith("pests") || s.startsWith("farming")) return Hues.FARMING;
		if (s.startsWith("foraging")) return Hues.FORAGING;
		if (s.startsWith("whispers")) return Hues.WHISPERS;
		if (s.startsWith("fishing")) return Hues.FISHING;
		if (s.startsWith("the end")) return Hues.END;
		if (s.startsWith("spider")) return Hues.SPIDER;
		if (s.startsWith("crimson") || s.startsWith("kuudra")) return Hues.CRIMSON;
		if (s.startsWith("dungeon") || s.startsWith("combat")) return Hues.DUNGEON;
		if (s.startsWith("rift")) return Hues.RIFT;
		if (s.startsWith("event")) return Hues.EVENTS;
		if (s.startsWith("mayor")) return Hues.MAYOR;
		if (s.startsWith("account")) return Hues.ACCOUNT;
		if (s.startsWith("objective")) return Hues.OBJECTIVE;
		if (s.contains(" xp") || s.startsWith("skill")) return Hues.SKILL;
		if (s.startsWith("session")) return Hues.SESSION;
		if (s.startsWith("other")) return 0x9AA7BA;
		return -1;
	}
}
