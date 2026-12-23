package dev.skyglass.events;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.board.ModApi;
import java.util.ArrayDeque;
import java.util.UUID;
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
	private static final Pattern COOP = Pattern.compile("^(?:Co-?op) > (?:\\[[^\\]]+] )?(\\w{2,16})[^:]{0,12}: (.*)$");
	// Public chat: a plain "[rank] Name: ..." line. Only ever acted on when it carries real coordinates and names a mob you show.
	private static final Pattern PUBLIC = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{2,16})(?: \\[[^\\]]+])?: (.*)$");
	static final int PARTY_CH = 0, COOP_CH = 1, PUBLIC_CH = 2;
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

	private static final Pattern DOWN = Pattern.compile("\\b(?:down|dead|killed)\\b", Pattern.CASE_INSENSITIVE);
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
		return DOWN.matcher(payload(text)).find();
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

	/** A party, co-op or public chat line: who wrote it, the text, and which channel it came on. */
	record Channelled(String who, String text, int channel) {
	}

	static Channelled lineOf(String chat) {
		Matcher m = PARTY.matcher(chat);
		if (m.matches()) return new Channelled(m.group(1), m.group(2).strip(), PARTY_CH);
		m = COOP.matcher(chat);
		if (m.matches()) return new Channelled(m.group(1), m.group(2).strip(), COOP_CH);
		m = PUBLIC.matcher(chat);
		if (m.matches()) return new Channelled(m.group(1), m.group(2).strip(), PUBLIC_CH);
		return null;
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
			return new Share((int) Math.floor(dx), (int) Math.floor(dy), (int) Math.floor(dz), mob(payload(text)), health(payload(text)));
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

	/** A party line's command and its argument ("!since chim" -> {"since","chim"}), or null. Letters and digits only in the name. */
	record Cmd(String name, String arg) {
	}

	static Cmd parseCommand(String text) {
		if (text == null || text.length() < 2 || text.charAt(0) != '!') return null;
		String body = text.substring(1).strip();
		int sp = body.indexOf(' ');
		String name = (sp < 0 ? body : body.substring(0, sp)).toLowerCase(Locale.ROOT);
		if (name.isEmpty() || name.length() > 18) return null;
		for (int i = 0; i < name.length(); i++) {
			char ch = name.charAt(i);
			if ((ch < 'a' || ch > 'z') && (ch < '0' || ch > '9')) return null;
		}
		String arg = sp < 0 ? null : body.substring(sp + 1).strip();
		return new Cmd(name, arg == null || arg.isEmpty() ? null : arg);
	}

	// ------------------------------------------------------------------------------------------------ the party, the waypoints

	/** One shared mob as it is drawn. */
	private static final class Shared {
		String mob, who, label = "", health = "";
		/** Last health report and last local positive observation (not a death timeout). */
		long healthAt, observedAt;
		Vec3 observedPos;
		Share anchor;
		String server = "";
		UUID tag;
		Vec3 pos, beamTop, labelAt;
		AABB box;
		long at;
	}

	private static final List<Shared> SHARED = new ArrayList<>();
	private static Shared own;
	private record Death(String owner, Share anchor, String server, long at) {
		String line() {
			return anchor.mob() + " down | " + coords(anchor) + " | owner: " + owner + serverSuffix(server);
		}
	}
	private static final ArrayDeque<Death> DEATHS = new ArrayDeque<>();
	private static final ArrayDeque<Death> RECENT_DEATHS = new ArrayDeque<>();
	private static final Pattern OWNER = Pattern.compile("(?:^|\\|)\\s*owner: (\\w{2,16})(?=\\s*(?:\\||$))", Pattern.CASE_INSENSITIVE);
	private static final Pattern SERVER = Pattern.compile("(?:^|\\|)\\s*server: ([a-zA-Z0-9_-]{1,32})(?=\\s*(?:\\||$))", Pattern.CASE_INSENSITIVE);

	private static String payload(String text) {
		Matcher owner = OWNER.matcher(text), server = SERVER.matcher(text);
		int end = text.length();
		if (owner.find()) end = Math.min(end, owner.start());
		if (server.find()) end = Math.min(end, server.start());
		return text.substring(0, end);
	}

	static String owner(String text) {
		Matcher m = OWNER.matcher(text);
		return m.find() ? m.group(1) : null;
	}

	static String server(String text) {
		Matcher m = SERVER.matcher(text);
		return m.find() ? m.group(1) : "";
	}

	static boolean sameAnchor(Share a, Share b) {
		return a != null && b != null && a.mob() != null && a.mob().equals(b.mob())
				&& a.x() == b.x() && a.y() == b.y() && a.z() == b.z();
	}

	static boolean compatibleServer(String a, String b) {
		return a.isEmpty() || b.isEmpty() || a.equalsIgnoreCase(b);
	}

	private static String coords(Share s) {
		return "x: " + s.x() + ", y: " + s.y() + ", z: " + s.z();
	}

	static String serverSuffix(String server) {
		return server.matches("[a-zA-Z0-9_-]{1,32}") ? " | server: " + server : "";
	}

	private static Share at(String mob, Vec3 pos) {
		return new Share((int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z), mob, "");
	}

	private static boolean near(Share a, Share b, int radius) {
		if (a == null || b == null || a.mob() == null || !a.mob().equals(b.mob())) return false;
		double x = (double) a.x() - b.x(), y = (double) a.y() - b.y(), z = (double) a.z() - b.z();
		return x*x + y*y + z*z <= radius*radius;
	}

	static boolean deathMatches(String actualOwner, Share anchor, Share current, String actualServer,
			String reportedOwner, Share reported, String reportedServer, boolean explicitOwner) {
		return actualOwner.equalsIgnoreCase(reportedOwner) && compatibleServer(actualServer, reportedServer)
				&& (sameAnchor(anchor, reported) || !explicitOwner && (near(anchor, reported, 60) || near(current, reported, 60)));
	}

	private static boolean matches(Shared w, String who, Share s, String server, boolean explicit) {
		return deathMatches(w.who, w.anchor, at(w.mob, w.pos), w.server, who, s, server, explicit);
	}

	private static void rememberDeath(Death d) {
		RECENT_DEATHS.addLast(d);
		while (RECENT_DEATHS.size() > 32) RECENT_DEATHS.removeFirst();
	}

	private static void receiveDeath(String who, Share s, String server, boolean explicit, long now) {
		rememberDeath(new Death(who, s, server, now));
		SHARED.removeIf(w -> matches(w, who, s, server, explicit));
		if (own != null && matches(own, who, s, server, explicit)) { Diana.sharedMobDied(own.mob); own = null; waiting = ""; }
		DEATHS.removeIf(d -> deathMatches(d.owner(), d.anchor(), d.anchor(), d.server(), who, s, server, explicit));
	}

	/** Only a positive death observation may relay; losing an entity from tracking is not a death. */
	private static void confirm(Shared w, long now) {
		if (w.anchor == null || w.anchor.mob() == null) return;
		SHARED.remove(w);
		if (own == w) { own = null; waiting = ""; Diana.sharedMobDied(w.mob); }
		Death d = new Death(w.who, w.anchor, w.server, now);
		rememberDeath(d);
		// #full
		if (!GlassConfig.get().dianaSharedDeath || noParty) return;
		if (DEATHS.stream().noneMatch(o -> o.owner().equalsIgnoreCase(d.owner()) && sameAnchor(o.anchor(), d.anchor()))) {
			DEATHS.addLast(d);
			if (DEATHS.size() > 16) DEATHS.removeFirst();
		}
		// #end
	}

	static boolean watching(long now) {
		return own != null && now - own.at < KEEP_MS || GlassConfig.get().dianaShared && latest(now) != null;
	}

	static void ownShare(String mob, Vec3 pos, long now) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mob == null || pos == null) return;
		own = new Shared();
		own.mob = mob;
		own.who = mc.player.getGameProfile().name();
		own.pos = pos;
		own.anchor = at(mob, pos);
		own.server = ModApi.server();
		own.at = now;
	}

	record Observation(String mob, UUID tag, Vec3 pos, boolean dead) { }

	private static boolean nearObservation(Shared w, Observation o) {
		return w.mob.equals(o.mob()) && w.pos.distanceToSqr(o.pos()) <= 16 * 16;
	}

	/** Bind only an unambiguous nearby name tag; follow its UUID even when the mob moves. */
	static void observe(List<Observation> observations, long now) {
		if (observations.isEmpty()) return; // local removal always runs; only relaying a death to the party waits on the switch
		String server = ModApi.server();
		List<Shared> candidates = new ArrayList<>();
		if (GlassConfig.get().dianaShared) candidates.addAll(SHARED);
		if (own != null) candidates.add(own);
		candidates.removeIf(w -> now - w.at >= KEEP_MS || !compatibleServer(w.server, server));
		for (Shared w : candidates) {
			Observation found = null;
			if (w.tag != null) {
				for (Observation o : observations) if (w.tag.equals(o.tag()) && w.mob.equals(o.mob())) { found = o; break; }
			} else {
				for (Observation o : observations) {
					if (!nearObservation(w, o)) continue;
					boolean ambiguous = false;
					for (Shared other : candidates) if (other != w && (o.tag().equals(other.tag)
							|| other.tag == null && nearObservation(other, o))) { ambiguous = true; break; }
					if (ambiguous || found != null) { found = null; break; }
					found = o;
				}
			}
			if (found == null) continue;
			w.tag = found.tag();
			w.observedAt = now;
			w.observedPos = found.pos();
			if (w.server.isEmpty()) w.server = server;
			if (found.dead()) confirm(w, now);
		}
	}

	static void disconnect() {
		SHARED.clear(); own = null; DEATHS.clear(); RECENT_DEATHS.clear();
		waiting = ""; noParty = false; inParty = false; sentAt = 0; lastSent = "";
	}

	static void resetObservations() {
		own = null;
		for (Shared w : SHARED) { w.tag = null; w.observedPos = null; w.observedAt = 0; }
	}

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

	/** Which shared mobs you show a waypoint for (separate from the ones you tell the party about). */
	private static boolean shows(String mob) {
		java.util.Set<String> set = GlassConfig.get().dianaShowMobs;
		if (set == null) set = GlassConfig.get().dianaPartyMobs; // older config: show what you tell until you choose
		return set != null && set.contains(mob == null ? COORDS : mob);
	}

	public static boolean showing(GlassConfig c, String mob) {
		return c.dianaShowMobs != null && c.dianaShowMobs.contains(mob);
	}

	public static void showSet(GlassConfig c, String mob, boolean on) {
		if (c.dianaShowMobs == null) c.dianaShowMobs = new java.util.HashSet<>();
		if (on) c.dianaShowMobs.add(mob);
		else c.dianaShowMobs.remove(mob);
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
			DEATHS.clear();
			RECENT_DEATHS.clear();
			SHARED.clear();
			own = null;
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
			Minecraft client = Minecraft.getInstance();
			// A local loot-share confirmation is useful even if the name tag disappeared before 0 HP.
			if (client.player != null && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.HUB) {
				for (Shared w : new ArrayList<>(SHARED)) {
					if (w.who.equalsIgnoreCase(helped) && w.anchor != null && w.anchor.mob() != null
							&& now - w.at < KEEP_MS && compatibleServer(w.server, ModApi.server())
							&& (w.pos.distanceToSqr(client.player.position()) <= 36 * 36 || w.observedPos != null && now - w.observedAt < 5000 && w.observedPos.distanceToSqr(client.player.position()) <= 36 * 36)) confirm(w, now);
				}
			}
			return null;
		}
		Channelled l = lineOf(t);
		if (l == null) return null;
		if (l.channel() == PARTY_CH) {
			inParty = true;
			noParty = false;
		}
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return null;
		Cmd cmd = l.channel() != PUBLIC_CH ? parseCommand(l.text()) : null; // commands work in party and co-op chat
		if (cmd != null) {
			// answered in SBO's own words and maths, from your numbers, so a player on SBO sees the line they expect (each asker every ten seconds)
			// #full
			if (cfg.dianaPartyCommands) {
				String reply = SboBridge.answer(cmd.name(), cmd.arg(), Diana.sboData());
				if (reply != null && mayAnswer(l.who(), now)) sayTo(mc, l.channel(), "[SBO] " + reply, now);
			}
			// #end
			return null;
		}
		Share s = share(l.text());
		if (s != null && s.mob() != null && down(l.text())) { // "Sphinx down": its waypoint goes (asked for)
			String owner = owner(l.text());
			receiveDeath(owner == null ? l.who() : owner, s, server(l.text()), owner != null, now);
			return null;
		}
		if (!cfg.dianaShared || l.who().equalsIgnoreCase(mc.player.getGameProfile().name())) return null;
		if (s == null) return null;
		if (l.channel() == PUBLIC_CH && s.mob() == null) return null; // from public chat, only an explicitly named mob
		if (!shows(s.mob()) || s.mob() == null && !recent) return null;
		// A delayed HP line must not recreate a waypoint which just received a death confirmation.
		RECENT_DEATHS.removeIf(d -> now - d.at() > 15_000);
		if (!s.health().isEmpty() && RECENT_DEATHS.stream().anyMatch(d -> d.owner().equalsIgnoreCase(l.who())
				&& compatibleServer(d.server(), server(l.text())) && near(d.anchor(), s, 60))) return null;
		if (s.health().isEmpty()) RECENT_DEATHS.removeIf(d -> d.owner().equalsIgnoreCase(l.who()) && sameAnchor(d.anchor(), s));
		Shared w = null;
		// told again: the same player at the same place - or the same player's same mob, which has moved (a line with its health)
		for (Shared o : SHARED) if (o.who.equalsIgnoreCase(l.who()) && compatibleServer(o.server, server(l.text()))
				&& (sameAnchor(o.anchor, s) || s.mob() == null && o.anchor.mob() == null && o.pos.distanceToSqr(new Vec3(s.x(), s.y(), s.z())) < 36
				|| !s.health().isEmpty() && near(at(o.mob, o.pos), s, 60))) w = o;
		boolean again = w != null && !s.health().isEmpty(); // its health, told while they fight: no title for every line
		if (w == null) {
			String sender = l.who();
			SHARED.removeIf(o -> o.who.equalsIgnoreCase(sender)); // a new mob of theirs: the one before is over (asked for: the old ones go)
			if (SHARED.size() >= 6) SHARED.remove(0);
			SHARED.add(w = new Shared());
		}
		if (w.mob == null && s.mob() != null) TOLD.computeIfAbsent(l.who(), k -> new java.util.LinkedHashMap<>()).merge(s.mob(), 1, Integer::sum);
		if (w.anchor == null) w.anchor = s;
		if (!server(l.text()).isEmpty()) w.server = server(l.text());
		w.mob = s.mob() == null ? "Shared spot" : s.mob();
		w.who = l.who();
		w.pos = new Vec3(s.x() + 0.5, s.y(), s.z() + 0.5);
		w.box = new AABB(s.x(), s.y(), s.z(), s.x() + 1, s.y() + 2, s.z() + 1);
		w.beamTop = w.pos.add(0, 90, 0);
		w.labelAt = w.pos.add(0, 3, 0);
		w.at = now;
		w.health = s.health();
		w.healthAt = s.health().isEmpty() ? 0 : now;
		labelsAt = 0;
		return again ? null : new String[] {w.mob, w.who, s.x() + " " + s.y() + " " + s.z()};
	}

	/** You dug a mob out: one party line with where it is, when you are in a party, chose this mob and left the switch on. */
	static boolean dug(String mob, Vec3 pos, long now) {
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		// #full
		if (!cfg.dianaAutoShare || noParty || mc.player == null || pos == null || !chosen(mob)) return false;
		if (say(mc, coords(at(mob, pos)) + " | " + mob, now)) {
			ownShare(mob, pos, now);
			autoAt = now;
			return true;
		}
		// #end
		return false;
	}

	/** A line that could not go out yet (one a second): it goes with the next look ({@link #flush}). */
	private static String waiting = "";
	private static long waitingSince;

	/** Your rare mob's health to the party by itself (events/DianaMobs, at half, a quarter and a tenth - and when it is down). */
	static void autoHealth(String line, long now) {
		Minecraft mc = Minecraft.getInstance();
		// #full
		if (!GlassConfig.get().dianaAutoHealth || noParty || mc.player == null) return;
		if (say(mc, line, now)) {
			autoAt = now;
			waiting = "";
		} else {
			waiting = line; // the newest counts: "down" replaces a health line that did not get out
			waitingSince = now;
		}
		// #end
	}

	/** Sends queued party messages, prioritizing death reports (called each client tick). */
	static void flush(long now, boolean enabled) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().diana || !GlassConfig.get().dianaSharedDeath || mc.player == null || noParty) DEATHS.clear();

		// #full
		while (!DEATHS.isEmpty() && now - DEATHS.peekFirst().at() > 10_000) DEATHS.removeFirst();
		if (!DEATHS.isEmpty()) {
			if (say(mc, DEATHS.peekFirst().line(), now)) {
				autoAt = now;
				DEATHS.removeFirst();
			}
			return; // deaths take priority over health announcements
		}
		if (waiting.isEmpty()) return;
		if (!enabled || mc.player == null || noParty || now - waitingSince > 10_000) waiting = "";
		else if (say(mc, waiting, now)) {
			autoAt = now;
			waiting = "";
		}
		// #end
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

	private static final java.util.Map<String, Long> ASKED = new java.util.HashMap<>();
	static final long ASK_EVERY_MS = 10_000;

	/** The cooldown on its own: each player gets one command answer every {@link #ASK_EVERY_MS}; saying yes counts. */
	static boolean mayAnswer(String who, long now) {
		ASKED.values().removeIf(at -> now - at >= ASK_EVERY_MS || now < at);
		return ASKED.putIfAbsent(who.toLowerCase(java.util.Locale.ROOT), now) == null;
	}

	/** The older gate (kept for the tests): only in the Hub while you dig, then the cooldown. */
	static boolean mayAnswer(String who, boolean hub, boolean digging, long now) {
		return hub && digging && mayAnswer(who, now);
	}

	/** One line to the party - at most one a second, and never the same twice in a row within ten seconds. */
	private static boolean say(Minecraft mc, String text, long now) {
		return sayTo(mc, PARTY_CH, text, now);
	}

	/** One line to the party or the co-op - at most one a second, and never the same twice in a row within ten seconds. */
	private static boolean sayTo(Minecraft mc, int channel, String text, long now) {
		if (now - sentAt < 1000 || text.equals(lastSent) && now - sentAt < 10_000) return false;
		sentAt = now;
		lastSent = text;
		String command = channel == COOP_CH ? "cc " : "pc ";
		mc.player.connection.sendCommand(command + (text.length() > 240 ? text.substring(0, 240) : text));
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
		if (SHARED.isEmpty() || mc.player == null || !GlassConfig.get().dianaShared) return;
		Vec3 me = mc.player.position();
		boolean labels = now - labelsAt > 250;
		if (labels) labelsAt = now;
		for (int i = SHARED.size() - 1; i >= 0; i--) {
			Shared w = SHARED.get(i);
			double d2 = w.pos.distanceToSqr(me);
			// Never infer a death from distance, a missing name tag or old health. Party death lines remove it immediately.
			if (now - w.at > KEEP_MS) {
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
