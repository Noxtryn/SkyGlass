package dev.skyglass.rift;

import java.util.regex.Pattern;

/** Only trust a boss label with its health bar, or the exact server growth message. */
public final class RiftSignals {
	private static final Pattern BOSS = Pattern.compile("(?i)(?:^|\\s)(B|Ba|Bac|Bact|Bacte)\\s+([0-9,]{1,5})\\s*/\\s*1,?000(?![0-9])");
	private static final Pattern GROW = Pattern.compile("^(B|Ba|Bac|Bact) is growing into (Ba|Bac|Bact|Bacte)!$");
	private int phase;
	private long lastSeen, started, puffUntil, gravityUntil;
	private static final Pattern PUFF = Pattern.compile("(?i)\\bPuff(?:s)?\\b");
	public static boolean isPuff(String label) { return PUFF.matcher(label).find(); }
	static String layout(boolean grid, boolean bagFirst) {
		return "SG-RIFT-1/" + (grid ? "grid" : "list") + "/" + (bagFirst ? "bag" : "pages");
	}
	static boolean validLayout(String code) { return code.matches("SG-RIFT-1/(grid|list)/(bag|pages)"); }

	public static int boss(String label) {
		var m = BOSS.matcher(label);
		if (!m.find()) return 0;
		String number = m.group(2).replace(",", "");
		if (number.isEmpty()) return 0;
		int hp = Integer.parseInt(number);
		if (hp == 0 || hp > 1000) return 0;
		return Math.max(m.group(1).length(), 5 - (hp - 1) / 200);
	}
	public static int growth(String line) {
		var m = GROW.matcher(line);
		return m.matches() && m.group(2).equals(m.group(1) + "Bacte".charAt(m.group(1).length())) ? m.group(2).length() : 0;
	}
	boolean phase(int n, long now) {
		if (n < 1 || n > 5) return false;
		if (now - lastSeen > 18000) phase = 0;
		if (n < phase) return false;
		lastSeen = now;
		if (n == phase) return false;
		phase = n;
		started = now;
		return true;
	}
	String stage(long now) {
		return phase == 0 || now - lastSeen > 18000 ? "" : phase + "/5 · " + RiftLogic.clock((now - started) / 1000);
	}
	boolean puff(long now) {
		if (now < puffUntil) return false;
		puffUntil = now + 25000;
		return true;
	}
	void gravity(long now) { gravityUntil = now + 600000; }
	String mountain(long now) {
		long cooldown = (puffUntil - now + 999) / 1000;
		long gravity = (gravityUntil - now + 999) / 1000;
		String s = cooldown > 22 ? "Puff now!" : cooldown > 0 ? "Puff " + cooldown + "s" : "";
		return gravity <= 0 ? s : s + (s.isEmpty() ? "" : " · ") + "Gravity ~" + RiftLogic.clock(gravity);
	}
}
