package dev.skyglass.rift;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parsing is independent of the client so server examples can be replayed as unit tests. */
public final class RiftLogic {
	private RiftLogic() {}
	private static final Pattern TIME = Pattern.compile("(?i)^(?:Rift Time|Time Left) *:? *([0-9]+)(?::([0-5][0-9])|m(?: *([0-9]+)s)?|s)(?:\\s.*)?$");
	private static final Pattern CRUX = Pattern.compile("(?i).*?\\b(Shy|Shadow|Volt|Scribe|Frozille|Splatter|Puff) *: *(MAXED|[0-9,]+/[0-9,]+).*");
	private static final Pattern CATCH = Pattern.compile("(?i)^You vacuumed (?:a |an )?(Silverfish|Spider|Fly)!$");
	private static final Pattern TERMINAL = Pattern.compile("^You've set the color of this terminal to ([A-Z]+)!$");
	private static final Pattern FRACTION = Pattern.compile("(?i).*?(?:progress|completed|objectives|quests)[^0-9]*([0-9]{1,4})/([0-9]{1,4}).*");

	public static int seconds(String line) {
		Matcher m = TIME.matcher(line.strip());
		if (!m.matches() || m.group(1).length() > 5) return -1;
		int first = Integer.parseInt(m.group(1));
		if (m.group(2) != null) return first * 60 + Integer.parseInt(m.group(2));
		if (m.group(3) != null) return first * 60 + Integer.parseInt(m.group(3));
		return line.toLowerCase(Locale.ROOT).contains(m.group(1) + "m") ? first * 60 : first;
	}

	public static String clock(long seconds) {
		long s = Math.max(0, seconds);
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	public static final class Visit {
		public int left = -1, peak, bonus, lost;
		public long earned, spent, started = -1;
		private long lastTime, balance = -1;
		public void sample(int remaining, long motes, long now) {
			if (started < 0) started = now;
			if (remaining >= 0) {
				if (left >= 0 && remaining != left && now >= lastTime && now - lastTime < 5000) {
					int delta = remaining - left + (int)Math.round((now - lastTime) / 1000.0);
					if (delta > 2) bonus += delta;
					if (delta < -2) lost -= delta;
				}
				if (left != remaining) lastTime = now;
				left = remaining;
				peak = Math.max(peak, left);
			}
			if (motes >= 0) {
				if (balance >= 0) {
					earned += Math.max(0, motes - balance);
					spent += Math.max(0, balance - motes);
				}
				balance = motes;
			}
		}
		public double rate(long now) {
			return started < 0 || now - started < 15000 ? Double.NaN : earned * 3600000.0 / (now - started);
		}
	}

	public static int vermin(String line) {
		Matcher m = CATCH.matcher(line);
		return m.matches() ? List.of("silverfish", "spider", "fly").indexOf(m.group(1).toLowerCase(Locale.ROOT)) : -1;
	}

	public static String terminal(String line) {
		Matcher m = TERMINAL.matcher(line);
		return m.matches() ? m.group(1) : "";
	}

	public static String crux(String line) {
		Matcher m = CRUX.matcher(line);
		return m.matches() ? m.group(1) + " " + m.group(2) : "";
	}

	public static boolean transferable(String line) {
		String s = line.strip().toLowerCase(Locale.ROOT);
		return (s.contains("rift-transferable") || s.contains("rift transferable"))
				&& !s.contains("not ") && !s.contains("non-") && !s.contains("✖");
	}

	public static String guide(List<String> lore) {
		for (String line : lore) {
			if (line.contains("Not completed yet")) return "!";
			if (line.contains("Click to claim")) return "GET";
			Matcher m = FRACTION.matcher(line);
			if (m.matches()) {
				int left = Integer.parseInt(m.group(2)) - Integer.parseInt(m.group(1));
				return left <= 0 ? "OK" : String.valueOf(left);
			}
		}
		return "";
	}

	public static int hackTarget(int slot) {
		return slot < 9 || slot >= 54 ? -1 : 1 + slot / 9;
	}

	private static final Pattern TARGET = Pattern.compile("(?i).*?\\b(Shy|Shadow|Volt|Scribe|Frozille|Splatter|Autonull|Autocap|Autochest|Autopants|Autoboots)\\b.*");
	public static int target(String tag, boolean bacte, boolean targets, boolean blood) {
		if (bacte && tag.contains("Blobbercyst")) return 0x79F78C;
		if (bacte && tag.contains("Bacte Tentacle")) return 0xE392FF;
		if (blood && (tag.contains("Killer Spring") || tag.contains("Blood Ichor"))) return 0xFF596D;
		if (targets && tag.contains("❤") && TARGET.matcher(tag).matches()) return 0x65DAFF;
		return -1;
	}

	/** The Mirrorverse repeats four movements and adds punches in the last four rounds. */
	public static String dance(int n) {
		if (n < 0 || n >= 49) return "";
		if (n < 5) return "Move";
		if (n < 13) return n % 2 == 1 ? "Sneak" : "Stand";
		String step = switch ((n - 13) % 4) {
			case 0 -> "Sneak + Jump";
			case 1 -> "Jump";
			case 2 -> "Sneak";
			default -> "Stand";
		};
		return n < 33 ? step : step.equals("Stand") ? "Punch" : step + " + Punch";
	}

	public static int beat(String sound, float pitch, float volume) {
		if (sound.equals("block.note_block.bass") && Math.abs(volume - 1) < .01
				&& (Math.abs(pitch - .6984) < .01 || Math.abs(pitch - .5238) < .01)) return 1;
		if (sound.equals("entity.player.burp") && Math.abs(volume - .8) < .01
				|| sound.equals("entity.player.levelup") && Math.abs(pitch - 1.8413) < .01 && Math.abs(volume - 1) < .01) return -1;
		return 0;
	}

	public enum Warning {
		STAKE("STAKE", "Use Steak Stake", 0xFF657D),
		CLAWS("TWINCLAWS", "Use Holy Ice", 0x71DDFF),
		MANIA("MANIA", "Move into the safe ring", 0xCD94FF),
		SPRING("KILLER SPRING", "Break the spring", 0xFF9850),
		ICHOR("BLOOD ICHOR", "Destroy the ichor", 0xFF657D),
		HEAL("LOW HEALTH", "Healing Melon", 0x7DF09F),
		SHY("SHY", "Look away", 0xFEBD64);
		public final String title, hint;
		public final int color;
		Warning(String title, String hint, int color) { this.title = title; this.hint = hint; this.color = color; }
	}

	public static Warning warning(String tag, boolean vampire, boolean shy) {
		if (shy && switch (tag) {
			case "I'm ugly! :(", "Eek!", "Don't look at me!", "Look away!" -> true;
			default -> false;
		}) return Warning.SHY;
		if (!vampire) return null;
		String s = tag.toUpperCase(Locale.ROOT);
		if (s.contains("BLOODFIEND") && s.contains("҉")) return Warning.STAKE;
		if (s.contains("TWINCLAWS")) return Warning.CLAWS;
		if (s.contains("MANIA")) return Warning.MANIA;
		if (s.contains("KILLER SPRING")) return Warning.SPRING;
		if (s.contains("BLOOD ICHOR")) return Warning.ICHOR;
		return null;
	}
}
