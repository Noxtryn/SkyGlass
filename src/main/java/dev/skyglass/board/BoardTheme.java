package dev.skyglass.board;

import java.util.Locale;

/** The border colour of each category card of the glass scoreboard (by the category's heading). */
public final class BoardTheme {
	private BoardTheme() {
	}

	/** Turns colours that are too close in hue away from each other, in place (greys stay): no two cards of one panel share a colour. */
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
			if (Math.min(d, 1f - d) < 0.07f) return true;
		}
		return false;
	}

	public static int color(String title) {
		String s = title.toLowerCase(Locale.ROOT).strip();
		if (s.startsWith("players")) return 0x6BE68A;
		if (s.startsWith("info")) return 0x62C4FF;
		if (s.startsWith("stats")) return 0xFF7A8A;
		if (s.startsWith("essence")) return 0xC77DFF;
		if (s.startsWith("upgrades")) return 0xFFC94D;
		if (s.startsWith("island")) return 0x62C4FF;
		if (s.startsWith("alert")) return 0xFF6A5C;
		if (s.startsWith("wallet")) return 0xFFD166;
		if (s.startsWith("perk")) return 0xB48CFF;
		if (s.startsWith("powder")) return 0xFF7EB6;
		if (s.startsWith("mining")) return 0xFF8A3D;
		if (s.startsWith("commission")) return 0x3FD6C6;
		if (s.startsWith("forge")) return 0xFF6B6B;
		if (s.startsWith("slayer")) return 0xFF5C6C;
		if (s.startsWith("garden") || s.startsWith("pests") || s.startsWith("farming")) return 0x6BE68A;
		if (s.startsWith("foraging")) return 0x4FD1A0;
		if (s.startsWith("fishing")) return 0x5BA8FF;
		if (s.startsWith("the end")) return 0xC8A2FF;
		if (s.startsWith("spider")) return 0xD98E73;
		if (s.startsWith("crimson")) return 0xFF6B4A;
		if (s.startsWith("kuudra")) return 0xFF4D4D;
		if (s.startsWith("dungeon") || s.startsWith("combat")) return 0xC77DFF;
		if (s.startsWith("rift")) return 0xFF7AF0;
		if (s.startsWith("event")) return 0xFF7EC8;
		if (s.startsWith("mayor")) return 0xB6E04A;
		if (s.startsWith("account")) return 0x8EE3EF;
		if (s.startsWith("objective")) return 0xFFE066;
		if (s.contains(" xp") || s.startsWith("skill")) return 0x9CDB6B;
		if (s.startsWith("session")) return 0x5B9BFF;
		if (s.startsWith("other")) return 0x9AA7BA;
		// anything else (a heading from a module that names itself): a stable colour from the name
		float hue = Math.floorMod(s.hashCode(), 360) / 360f;
		return java.awt.Color.HSBtoRGB(hue, 0.45f, 0.95f) & 0xFFFFFF;
	}
}
