package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Diana in a party (3.4, docs/PARTY-ROLES-PLAN.md phase P1 - asked for, 1.12.2026):
 * <ul>
 * <li><b>Shared mobs</b>: a party member's line with coordinates and a mob you chose in the settings becomes a waypoint named after
 * the mob and the player - a box, a line straight up (not within five blocks, like the burrows') and how far it is. Several at once,
 * five minutes each.</li>
 * <li><b>Your mob</b> goes out as one party line the moment you dig it out (a switch; only in a party, only the mobs you chose) - in
 * the "x: , y: , z: | mob" form every Diana mod reads.</li>
 * <li><b>Party commands</b>: "!burrows", "!since", "!chim" ... in the party chat are answered with one party line from your own
 * numbers (a switch). Only commands that tell - none that does something (no warp, no invite).</li>
 * </ul>
 * The reading of the lines is pure and tested; the rest draws and sends.
 */
public final class DianaParty {
	private DianaParty() {
	}

	/** The mobs a waypoint can be chosen for, and the entry for a line with coordinates but no mob's name. */
	public static final String[] MOBS = {"Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Minotaur", "Minos Champion", "Gaia Construct"};
	public static final String COORDS = "Coordinates";
	/** What a mob is called in a party line besides its name. */
	private static final String[][] WORDS = {{"inquis", "Minos Inquisitor"}, {" inq", "Minos Inquisitor"}, {"sphinx", "Sphinx"}, {"king", "King Minos"},
			{"manti", "Manticore"}, {"minotaur", "Minotaur"}, {"champ", "Minos Champion"}, {"gaia", "Gaia Construct"}};

	// Hypixel writes the channel as "Party >" or, with its short channel names, as "P >" (the owner's log, 1.12.2026: with "P >" no
	// party line was ever read - no waypoint, no title, no answer to a command)
	private static final Pattern PARTY = Pattern.compile("^(?:Party|P) > (?:\\[[^\\]]+] )?(\\w{2,16})[^:]{0,12}: (.*)$");
	private static final Pattern XYZ = Pattern.compile("x: ?(-?\\d+(?:\\.\\d+)?),? y: ?(-?\\d+(?:\\.\\d+)?),? z: ?(-?\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);
	private static final Pattern COORDS_AT = Pattern.compile("at Coords (-?\\d+) (-?\\d+) (-?\\d+)", Pattern.CASE_INSENSITIVE);
	private static final Pattern ASSIST = Pattern.compile("^LOOT SHARE!? You received .*? for assisting (?:\\[[^\\]]+] )?(\\w{2,16})");
	private static final int GOLD = 0xFFAA00;
	/** This session, by player: the mobs they told of (by mob), and how often you got a loot share for helping them. */
	private static final java.util.Map<String, java.util.Map<String, Integer>> TOLD = new java.util.LinkedHashMap<>();
	private static final java.util.Map<String, Integer> SHARES = new java.util.LinkedHashMap<>();

	/** /skyglass diana who: who in your party dug out what this session, and the loot shares you got from each. */
	public static List<String> overview() {
		List<String> out = new ArrayList<>();
		java.util.Set<String> names = new java.util.LinkedHashSet<>(TOLD.keySet());
		names.addAll(SHARES.keySet());
		for (String n : names) {
			StringBuilder b = new StringBuilder(n + ": ");
			java.util.Map<String, Integer> m = TOLD.getOrDefault(n, java.util.Map.of());
			boolean any = false;
			for (java.util.Map.Entry<String, Integer> e : m.entrySet()) {
				b.append(any ? ", " : "").append(e.getValue()).append("x ").append(e.getKey());
				any = true;
			}
			int sh = SHARES.getOrDefault(n, 0);
			if (sh > 0) b.append(any ? "  ·  " : "").append(sh).append(sh == 1 ? " loot share" : " loot shares");
			out.add(b.toString());
		}
		if (out.isEmpty()) out.add("Nobody in your party shared a mob this session yet.");
		return out;
	}
	private static final long KEEP_MS = 300_000;

	/** A party line: who wrote it and what. */
	record Line(String who, String text) {
	}

	/** Coordinates in a party line, the mob it names (null: none) and the health it tells ("12%", "" when it tells none). */
	record Share(int x, int y, int z, String mob, String health) {
	}

	private static final Pattern HEALTH = Pattern.compile("\\b(\\d{1,3})%");

	/** "12%" as 12; 100 for anything else. */
	static int percent(String health) {
		try {
			return health.endsWith("%") ? Integer.parseInt(health.substring(0, health.length() - 1)) : 100;
		} catch (NumberFormatException e) {
			return 100;
		}
	}

	/** Whether a line says the mob is dead ("Sphinx down | x: ..."). */
	static boolean down(String text) {
		String low = text.toLowerCase(Locale.ROOT);
		return low.contains(" down") || low.contains(" dead") || low.contains(" killed");
	}

	/** The health a line tells ("Minos Inquisitor 12% - 1.2M left | x: ..."), or "". */
	static String health(String text) {
		Matcher m = HEALTH.matcher(text);
		return m.find() && Integer.parseInt(m.group(1)) <= 100 ? m.group(1) + "%" : "";
	}

	static Line line(String chat) {
		Matcher m = PARTY.matcher(chat);
		return m.matches() ? new Line(m.group(1), m.group(2).strip()) : null;
	}

	/** The coordinates a party line carries, with the mob it names; null when it carries none. */
	static Share share(String text) {
		Matcher m = XYZ.matcher(text);
		String x, y, z;
		if (m.find()) {
			x = m.group(1);
			y = m.group(2);
			z = m.group(3);
		} else {
			m = COORDS_AT.matcher(text);
			if (!m.find()) return null;
			x = m.group(1);
			y = m.group(2);
			z = m.group(3);
		}
		try {
			double dx = Double.parseDouble(x), dy = Double.parseDouble(y), dz = Double.parseDouble(z);
			if (Math.abs(dx) > 30_000_000 || Math.abs(dz) > 30_000_000 || dy < -64 || dy > 400) return null;
			return new Share((int) Math.floor(dx), (int) Math.floor(dy), (int) Math.floor(dz), mob(text), health(text));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	/** The mob a text names ("Inquisitor", "inq", "King Minos" ...), or null. */
	static String mob(String text) {
		String low = " " + text.toLowerCase(Locale.ROOT);
		for (String[] w : WORDS) if (low.contains(w[0])) return w[1];
		return null;
	}

	/** The command of a party line ("!burrows" -> "burrows"), or null: one word after the "!", nothing else in the line. */
	static String command(String text) {
		if (text.length() < 2 || text.length() > 20 || text.charAt(0) != '!') return null;
		String c = text.substring(1).toLowerCase(Locale.ROOT);
		for (int i = 0; i < c.length(); i++) if (c.charAt(i) < 'a' || c.charAt(i) > 'z') return null;
		return c;
	}

	// ------------------------------------------------------------------------------------------------ the party, the waypoints

	/** One shared mob as it is drawn. */
	private static final class Shared {
		String mob, who, label = "", health = "";
		/** When its health was last told, and since when you stand at it without seeing the mob (0: you do not). */
		long healthAt, emptySince;
		Vec3 pos, beamTop, labelAt;
		AABB box;
		long at;
	}

	private static final List<Shared> SHARED = new ArrayList<>();
	/**
	 * Whether you are in a party: not known until the chat says so. While it is not known SkyGlass tells anyway (asked for: "soll
	 * immer geschickt werden") - Hypixel answers "You are not in a party" once, that line is left out, and from then on nothing is
	 * told until a party shows itself.
	 */
	private static boolean inParty, noParty;
	private static long sentAt, labelsAt, autoAt;
	private static String lastSent = "";

	private static boolean chosen(String mob) {
		java.util.Set<String> set = GlassConfig.get().dianaPartyMobs;
		return set != null && set.contains(mob == null ? COORDS : mob);
	}

	/** Whether a mob is one you chose (for the settings). */
	public static boolean on(GlassConfig c, String mob) {
		return c.dianaPartyMobs != null && c.dianaPartyMobs.contains(mob);
	}

	public static void set(GlassConfig c, String mob, boolean on) {
		if (c.dianaPartyMobs == null) c.dianaPartyMobs = new java.util.HashSet<>();
		if (on) c.dianaPartyMobs.add(mob);
		else c.dianaPartyMobs.remove(mob);
	}

	/**
	 * A chat line (events/Diana): keeps track of whether you are in a party, makes a waypoint of a shared mob, answers a command.
	 *
	 * @return the mob that became a waypoint as {mob, player, "x y z"} for the title, or null
	 */
	static String[] onChat(String t, long now, boolean recent) {
		if (t.startsWith("You left the party") || t.startsWith("The party was disbanded") || t.startsWith("You have been kicked from the party")
				|| t.startsWith("You are not currently in a party") || t.startsWith("You are not in a party")) {
			inParty = false;
			noParty = true;
			waiting = "";
			return null;
		}
		if (t.startsWith("You have joined ") && t.contains("party") || t.contains(" joined the party.") || t.startsWith("Party Members") || t.startsWith("Party Leader")) {
			inParty = true;
			noParty = false;
		}
		Matcher as = ASSIST.matcher(t);
		if (as.find()) {
			SHARES.merge(as.group(1), 1, Integer::sum);
			String helped = as.group(1);
			SHARED.removeIf(o -> o.who.equals(helped)); // you got your share: their mob is dead
			return null;
		}
		Line l = line(t);
		if (l == null) return null;
		inParty = true;
		noParty = false;
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return null;
		String cmd = command(l.text());
		if (cmd != null) {
			if (cfg.dianaPartyCommands) {
				String reply = Diana.partyReply(cmd);
				if (reply != null) say(mc, reply, now);
			}
			return null;
		}
		if (!cfg.dianaShared || l.who().equals(mc.player.getGameProfile().name())) return null;
		Share s = share(l.text());
		if (s != null && s.mob() != null && down(l.text())) { // "Sphinx down": its waypoint goes (asked for)
			String who = l.who(), mob = s.mob();
			SHARED.removeIf(o -> o.who.equals(who) && mob.equals(o.mob));
			return null;
		}
		if (s == null || !chosen(s.mob()) || s.mob() == null && !recent) return null;
		Shared w = null;
		// told again: the same player at the same place - or the same player's same mob, which has moved (a line with its health)
		for (Shared o : SHARED) if (o.who.equals(l.who()) && (Math.abs(o.pos.x - s.x()) < 6 && Math.abs(o.pos.z - s.z()) < 6
				|| s.mob() != null && s.mob().equals(o.mob) && Math.abs(o.pos.x - s.x()) < 60 && Math.abs(o.pos.z - s.z()) < 60)) w = o;
		boolean again = w != null && !s.health().isEmpty(); // its health, told while they fight: no title for every line
		if (w == null) {
			String sender = l.who();
			SHARED.removeIf(o -> o.who.equals(sender)); // a new mob of theirs: the one before is over (asked for: the old ones go)
			if (SHARED.size() >= 6) SHARED.remove(0);
			SHARED.add(w = new Shared());
		}
		if (w.mob == null && s.mob() != null) TOLD.computeIfAbsent(l.who(), k -> new java.util.LinkedHashMap<>()).merge(s.mob(), 1, Integer::sum);
		w.mob = s.mob() == null ? "Shared spot" : s.mob();
		w.who = l.who();
		w.pos = new Vec3(s.x() + 0.5, s.y(), s.z() + 0.5);
		w.box = new AABB(s.x(), s.y(), s.z(), s.x() + 1, s.y() + 2, s.z() + 1);
		w.beamTop = w.pos.add(0, 90, 0);
		w.labelAt = w.pos.add(0, 3, 0);
		w.at = now;
		w.health = s.health();
		w.healthAt = s.health().isEmpty() ? 0 : now;
		w.emptySince = 0;
		labelsAt = 0;
		return again ? null : new String[] {w.mob, w.who, s.x() + " " + s.y() + " " + s.z()};
	}

	/** You dug a mob out: one party line with where it is, when you are in a party, chose this mob and left the switch on. */
	static boolean dug(String mob, Vec3 pos, long now) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.dianaAutoShare || noParty || mc.player == null || pos == null || !chosen(mob)) return false;
		if (!say(mc, "x: " + (int) Math.floor(pos.x) + ", y: " + (int) Math.floor(pos.y) + ", z: " + (int) Math.floor(pos.z) + " | " + mob, now)) return false;
		autoAt = now;
		return true;
	}

	/** A line that could not go out yet (one a second): it goes with the next look ({@link #flush}). */
	private static String waiting = "";
	private static long waitingSince;

	/** Your rare mob's health to the party by itself (events/DianaMobs, at half, a quarter and a tenth - and when it is down). */
	static void autoHealth(String line, long now) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().dianaAutoHealth || noParty || mc.player == null) return;
		if (say(mc, line, now)) {
			autoAt = now;
			waiting = "";
		} else {
			waiting = line; // the newest counts: "down" replaces a health line that did not get out
			waitingSince = now;
		}
	}

	/** Sends the line that had to wait (events/DianaMobs calls it four times a second). */
	static void flush(long now, boolean enabled) {
		if (waiting.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || noParty || now - waitingSince > 10_000) waiting = "";
		else if (say(mc, waiting, now)) {
			autoAt = now;
			waiting = "";
		}
	}

	/** Hypixel's "You are not in a party" as the answer to a line SkyGlass sent by itself: not shown (events/DianaChat). */
	public static boolean swallow(String plain) {
		return plain != null && System.currentTimeMillis() - autoAt < 3000 && (plain.startsWith("You are not in a party") || plain.startsWith("You are not currently in a party"));
	}

	/** /skyglass diana hp (and its key): the health of the rare mob near you to the party, when you say so. */
	public static String health() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "Not in a world.";
		if (!GlassConfig.get().dianaMobs && !GlassConfig.get().dianaAutoHealth) return "Switch on \"Rare mobs: health, loot share ring, titles\" first (Settings > Events > Diana).";
		String line = DianaMobs.healthLine();
		if (line == null) return "No rare mob in sight.";
		return say(mc, line, System.currentTimeMillis()) ? "Told your party: " + line : "Just told them - wait a second.";
	}

	/** One line to the party - at most one a second, and never the same twice in a row within ten seconds. */
	private static boolean say(Minecraft mc, String text, long now) {
		if (now - sentAt < 1000 || text.equals(lastSent) && now - sentAt < 10_000) return false;
		sentAt = now;
		lastSent = text;
		mc.player.connection.sendCommand("pc " + (text.length() > 240 ? text.substring(0, 240) : text));
		return true;
	}

	/** The newest shared mob that is still marked (for the warp), or null. */
	static Vec3 latest(long now) {
		for (int i = SHARED.size() - 1; i >= 0; i--) if (now - SHARED.get(i).at < KEEP_MS) return SHARED.get(i).pos;
		return null;
	}

	static String latestName(long now) {
		for (int i = SHARED.size() - 1; i >= 0; i--) if (now - SHARED.get(i).at < KEEP_MS) return SHARED.get(i).mob;
		return "";
	}

	/** The shared mobs: box, name with the player and how far, and the line up - which hides within five blocks, like a burrow's. */
	static void emit(Minecraft mc, long now) {
		if (SHARED.isEmpty() || mc.player == null) return;
		Vec3 me = mc.player.position();
		boolean labels = now - labelsAt > 250;
		if (labels) labelsAt = now;
		for (int i = SHARED.size() - 1; i >= 0; i--) {
			Shared w = SHARED.get(i);
			double d2 = w.pos.distanceToSqr(me);
			// it goes when it is old - when it was almost dead and nothing was heard of it for twenty seconds - or when you stand
			// there and the mob is not (seen only while the rare mobs are looked for)
			boolean lowAndSilent = w.healthAt > 0 && now - w.healthAt > 20_000 && percent(w.health) <= 10;
			if (d2 < 24 * 24 && DianaMobs.looking() && !DianaMobs.sees(w.mob)) {
				if (w.emptySince == 0) w.emptySince = now;
			} else w.emptySince = 0;
			if (now - w.at > KEEP_MS || lowAndSilent || w.emptySince > 0 && now - w.emptySince > 4000) {
				SHARED.remove(i);
				continue;
			}
			if (labels) w.label = w.mob + (w.health.isEmpty() ? "" : " " + w.health) + "  ·  " + w.who + "  " + Math.round(Math.sqrt(d2)) + "m";
			Gizmos.cuboid(w.box, GizmoStyle.strokeAndFill(0xE0000000 | GOLD, 2.4f, 0x30000000 | GOLD)).setAlwaysOnTop();
			if (DianaLines.beam(false, false, false, d2)) Gizmos.line(w.pos, w.beamTop, 0xE0000000 | GOLD, 5f).setAlwaysOnTop();
			Gizmos.billboardText(w.label, w.labelAt, TextGizmo.Style.forColorAndCentered(0xFF000000 | GOLD).withScale(d2 > 40 * 40 ? 1.2f : 0.8f)).setAlwaysOnTop();
		}
	}

	static void clear() {
		SHARED.clear();
	}

	/** /skyglass diana clear: every waypoint of a shared mob goes now. */
	public static String clearShared() {
		int n = SHARED.size();
		SHARED.clear();
		return n == 0 ? "No shared mob is marked." : n == 1 ? "Removed the shared mob's waypoint." : "Removed " + n + " waypoints of shared mobs.";
	}
}
