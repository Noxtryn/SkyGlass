package dev.skyglass.events;

import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.ModApi;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.world.Soft;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Diana in a party (3.4, asked for 1.12.2026; the reading of the lines is {@link PartyTalk}, the row of what goes out {@link PartyOutbox}):
 * <ul>
 * <li><b>Shared mobs</b>: a line in party, co-op or public chat with a place and a mob you chose becomes a waypoint in that mob's colour
 * with its name, the player's and how far it is. The moment the mob is down the waypoint is gone (6.4): the owner's mod says so (SBO's
 * and SkyGlass's lines), a player writes it, the owner dies, you get your loot share, its name tag reads zero - or you stand there and
 * there is none. Without any sign of life it stays two minutes.</li>
 * <li><b>Your mob</b> goes out as one party line the moment you dig it out (a switch; only the mobs you chose) - in the "x: , y: , z: |
 * mob" form every Diana mod reads -, and one more when it is down, which makes SBO's waypoint go as well.</li>
 * <li><b>Party commands</b>: "!burrows", "!since", "!chim" ... are answered from your own numbers (a switch, {@link SboBridge}). Only
 * commands that tell - none that does something (no warp, no invite).</li>
 * </ul>
 */
public final class DianaParty {
	private DianaParty() {
	}

	/** The mobs a waypoint can be chosen for, and the entry for a line with a place but no mob's name. */
	public static final String[] MOBS = {"Minos Inquisitor", "Sphinx", "King Minos", "Manticore", "Minotaur", "Minos Champion", "Gaia Construct"};
	public static final String COORDS = "Coordinates";
	/** Without a sign of life a mob's waypoint stays two minutes, a place without a mob one; your own mob can be told of for five. */
	private static final long KEEP_MS = 120_000, SPOT_MS = 60_000, OWN_MS = 300_000;
	/** How long a mob may be there without a health to read: a Sphinx asks its riddle first, one of yours has only just come out. */
	private static final long RIDDLE_MS = 60_000, HATCH_MS = 10_000;

	/** This session, by player: the mobs they told of (by mob), and how often you got a loot share for helping them. */
	private static final Map<String, Map<String, Integer>> TOLD = new LinkedHashMap<>();
	private static final Map<String, Integer> SHARES = new LinkedHashMap<>();

	/** /skyglass diana who: who in your party dug out what this session, and the loot shares you got from each. */
	public static List<String> overview() {
		List<String> out = new ArrayList<>();
		Set<String> names = new LinkedHashSet<>(TOLD.keySet());
		names.addAll(SHARES.keySet());
		for (String n : names) {
			StringBuilder b = new StringBuilder(n + ": ");
			boolean any = false;
			for (Map.Entry<String, Integer> e : TOLD.getOrDefault(n, Map.of()).entrySet()) {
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

	// ------------------------------------------------------------------------------------------------ the marked mobs

	/** One shared mob (or place) as it is drawn, or a mob of your own as it is followed. */
	private static final class Shared {
		final String mob, who;
		final PartyTalk.Share anchor;
		final DianaColors.Look look;
		final MobWatch watch = new MobWatch();
		String label = "", health = "", server;
		/** Its name tag, once it was in sight, and whether it is right now. */
		UUID tag;
		boolean here;
		/** Your own one, and whether your party was told of it. */
		boolean own, told;
		/** Where it was last known to stand (the watch looks there), and where its mark is drawn. */
		Vec3 spot, pos, beamTop, labelAt;
		AABB box;
		/** When it was told of, and the last sign of it: a line, its health, its name tag. */
		final long at;
		long signAt;

		Shared(String mob, String who, PartyTalk.Share anchor, String server, long now) {
			this.mob = mob;
			this.who = who;
			this.anchor = anchor;
			this.server = server;
			this.look = DianaColors.of(mob);
			this.at = this.signAt = now;
		}

		void place(Vec3 at) {
			pos = at;
			box = new AABB(at.x - 0.5, at.y, at.z - 0.5, at.x + 0.5, at.y + 2, at.z + 0.5);
			beamTop = at.add(0, 90, 0);
			labelAt = at.add(0, 3, 0);
		}

		boolean over(long now) {
			return now - signAt > (own ? OWN_MS : mob == null ? SPOT_MS : KEEP_MS);
		}
	}

	/** What the others told of, and the rare mobs you dug out yourself and that are still alive (the newest last). */
	private static final List<Shared> SHARED = new ArrayList<>(), OWN = new ArrayList<>();

	/** A mob that went down: whose, where it had been told of, on which server, when. */
	private record Gone(String owner, PartyTalk.Share anchor, String server, long at) {
	}

	/** The last ones (a late health line must not bring a waypoint back), and those your party may still have to hear of. */
	private static final ArrayDeque<Gone> RECENT = new ArrayDeque<>(), RELAY = new ArrayDeque<>();
	/** How long the owner's own mod gets to say it first. */
	private static final long RELAY_MS = 1500;
	private static long labelsAt;

	static boolean sameAnchor(PartyTalk.Share a, PartyTalk.Share b) {
		return a != null && b != null && a.mob() != null && a.mob().equals(b.mob()) && a.x() == b.x() && a.y() == b.y() && a.z() == b.z();
	}

	static boolean compatibleServer(String a, String b) {
		return a.isEmpty() || b.isEmpty() || a.equalsIgnoreCase(b);
	}

	private static String coords(PartyTalk.Share s) {
		return "x: " + s.x() + ", y: " + s.y() + ", z: " + s.z();
	}

	private static String serverSuffix(String server) {
		return server.matches("[a-zA-Z0-9_-]{1,32}") ? " | server: " + server : "";
	}

	private static PartyTalk.Share at(String mob, Vec3 pos) {
		return new PartyTalk.Share((int) Math.floor(pos.x), (int) Math.floor(pos.y), (int) Math.floor(pos.z), mob, "");
	}

	private static boolean near(PartyTalk.Share a, PartyTalk.Share b, int radius) {
		if (a == null || b == null || a.mob() == null || !a.mob().equals(b.mob())) return false;
		double x = (double) a.x() - b.x(), y = (double) a.y() - b.y(), z = (double) a.z() - b.z();
		return x * x + y * y + z * z <= radius * radius;
	}

	/** Whether a death line with a place means this mob: the same player's, on the same server, told of there (or now standing there). */
	static boolean deathMatches(String actualOwner, PartyTalk.Share anchor, PartyTalk.Share current, String actualServer,
			String reportedOwner, PartyTalk.Share reported, String reportedServer, boolean explicitOwner) {
		return actualOwner.equalsIgnoreCase(reportedOwner) && compatibleServer(actualServer, reportedServer)
				&& (sameAnchor(anchor, reported) || !explicitOwner && (near(anchor, reported, 60) || near(current, reported, 60)));
	}

	private static boolean matches(Shared w, String owner, PartyTalk.Down d) {
		return w.mob != null && deathMatches(w.who, w.anchor, at(w.mob, w.spot), w.server, owner, d.at(), d.server(), d.owner() != null);
	}

	/** A line says a mob is down: its waypoint goes at once. */
	private static void toldDown(String writer, PartyTalk.Down d, long now) {
		String owner = d.owner() == null ? writer : d.owner();
		RELAY.removeIf(g -> g.owner().equalsIgnoreCase(owner) && g.anchor().mob().equals(d.mob()));
		if (d.at() != null) {
			remember(new Gone(owner, d.at(), d.server(), now));
			SHARED.removeIf(w -> matches(w, owner, d));
			for (Shared w : new ArrayList<>(OWN)) if (matches(w, owner, d)) ownDown(w, now, false);
			return;
		}
		Shared w = newest(owner, d.mob());
		if (w == null && d.took().isEmpty() && !d.quiet()) { // "inq dead", written by a helper: when only one is marked it is that one
			int marked = 0;
			for (Shared o : SHARED) if (d.mob().equals(o.mob)) {
				marked++;
				w = o;
			}
			if (marked != 1) w = null;
		}
		if (w == null) return;
		SHARED.remove(w);
		remember(new Gone(w.who, w.anchor, w.server, now));
	}

	private static Shared newest(String who, String mob) {
		for (int i = SHARED.size() - 1; i >= 0; i--) {
			Shared w = SHARED.get(i);
			if (mob.equals(w.mob) && w.who.equalsIgnoreCase(who)) return w;
		}
		return null;
	}

	private static void remember(Gone g) {
		RECENT.addLast(g);
		while (RECENT.size() > 32) RECENT.removeFirst();
	}

	/** You saw it go down (or got your loot share for it): the waypoint goes, and - with the switch - your party hears of it when its owner says nothing. */
	private static void sawDown(Shared w, long now) {
		if (w.own) {
			if (w.watch.seen()) ownDown(w, now, true);
			else OWN.remove(w); // its name tag was never in sight: nothing is known of it, so nothing is said
			return;
		}
		SHARED.remove(w);
		Gone g = new Gone(w.who, w.anchor, w.server, now);
		remember(g);
		// #full
		if (GlassConfig.get().dianaSharedDeath && !noParty && w.watch.seen()) RELAY.addLast(g);
		// #end
	}

	/** Your own mob is down (or you are, which ends it too): one line, and everybody's waypoint of it is gone - SBO's as well. */
	private static void ownDown(Shared w, long now, boolean seen) {
		if (!OWN.remove(w)) return;
		OUT.drop(PartyOutbox.Kind.HEALTH);
		Diana.ownMobDown(w.mob, seen && w.watch.seen() && now - w.signAt < 2500 ? w.signAt - w.at : -1); // its last sign is when it died
		// #full
		if (w.told && !noParty) OUT.offer(PartyOutbox.Kind.DOWN, PartyTalk.PARTY, Diana.rare(w.mob) ? "[SBO] " + w.mob + " died" : w.mob + " down | " + coords(w.anchor), now);
		// #end
	}

	/** Whether a mob is marked whose name tag is worth a closer look (events/DianaMobs). */
	static boolean watching(long now) {
		for (Shared w : OWN) if (!w.over(now)) return true;
		if (GlassConfig.get().dianaShared) for (Shared w : SHARED) if (w.mob != null && !w.over(now)) return true;
		return false;
	}

	/** A Diana mob's name tag: which mob, the tag, where the mob's feet are, the health it reads and whether that is none. */
	record Observation(String mob, UUID tag, Vec3 feet, String health, boolean dead) {
	}

	/** What the name tags around you say about the marked mobs: they follow the mob they mean, and one that is gone takes its waypoint along. */
	static void observe(List<Observation> seen, long now) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		Vec3 me = mc.player.position();
		String server = ModApi.server();
		List<Shared> all = new ArrayList<>(OWN);
		all.addAll(SHARED);
		Set<UUID> taken = new HashSet<>();
		for (Shared w : all) if (w.tag != null) taken.add(w.tag);
		for (Shared w : all) {
			if (w.mob == null || !compatibleServer(w.server, server)) continue;
			Observation o = tagOf(w, seen, taken);
			boolean near = w.spot.distanceToSqr(me) <= MobWatch.NEAR * MobWatch.NEAR && mc.level.isLoaded(BlockPos.containing(w.spot));
			switch (w.watch.look(o != null, o != null && o.dead(), near, now - w.at < (w.mob.equals("Sphinx") ? RIDDLE_MS : w.own ? HATCH_MS : 0), now)) {
				case ALIVE -> {
					w.tag = o.tag();
					taken.add(w.tag);
					w.here = true;
					w.signAt = now;
					w.health = o.health();
					w.spot = o.feet();
					if (Soft.on() && !Soft.sightOnly()) w.place(w.spot); // the mark walks along only where mobs may be shown through walls; else it stays where it was told of
				}
				case DOWN -> sawDown(w, now);
				case UNKNOWN -> w.here = false;
			}
		}
	}

	/** Its own name tag; before that one was seen the nearest free one of such a mob around the place. */
	private static Observation tagOf(Shared w, List<Observation> seen, Set<UUID> taken) {
		Observation best = null;
		double reach = w.tag == null ? MobWatch.AROUND : 8, nearest = reach * reach;
		for (Observation o : seen) {
			if (!o.mob().equals(w.mob)) continue;
			if (o.tag().equals(w.tag)) return o;
			double d = o.feet().distanceToSqr(w.spot);
			if (d > nearest || taken.contains(o.tag())) continue;
			nearest = d;
			best = o;
		}
		return best;
	}

	static void disconnect() {
		SHARED.clear();
		OWN.clear();
		RECENT.clear();
		RELAY.clear();
		ASKED.clear();
		OUT.clear();
		noParty = false;
		autoAt = askedAt = 0;
	}

	/** Another world: your own mobs stayed behind, and what was in sight there is not here. */
	static void resetObservations() {
		OWN.clear();
		for (Shared w : SHARED) {
			w.tag = null;
			w.here = false;
			w.watch.reset();
		}
	}

	// ------------------------------------------------------------------------------------------------ which mobs

	private static boolean chosen(String mob) {
		Set<String> set = GlassConfig.get().dianaPartyMobs;
		return set != null && set.contains(mob == null ? COORDS : mob);
	}

	/** Which shared mobs you show a waypoint for (separate from the ones you tell the party about). */
	private static boolean shows(String mob) {
		Set<String> set = GlassConfig.get().dianaShowMobs;
		if (set == null) set = GlassConfig.get().dianaPartyMobs; // older config: show what you tell until you choose
		return set != null && set.contains(mob == null ? COORDS : mob);
	}

	public static boolean showing(GlassConfig c, String mob) {
		return c.dianaShowMobs != null && c.dianaShowMobs.contains(mob);
	}

	public static void showSet(GlassConfig c, String mob, boolean on) {
		if (c.dianaShowMobs == null) c.dianaShowMobs = new HashSet<>();
		if (on) c.dianaShowMobs.add(mob);
		else c.dianaShowMobs.remove(mob);
	}

	/** Whether a mob is one you chose (for the settings). */
	public static boolean on(GlassConfig c, String mob) {
		return c.dianaPartyMobs != null && c.dianaPartyMobs.contains(mob);
	}

	public static void set(GlassConfig c, String mob, boolean on) {
		if (c.dianaPartyMobs == null) c.dianaPartyMobs = new HashSet<>();
		if (on) c.dianaPartyMobs.add(mob);
		else c.dianaPartyMobs.remove(mob);
	}

	// ------------------------------------------------------------------------------------------------ the chat

	/**
	 * Whether you are surely in no party: not known until the chat says so. While it is not known SkyGlass tells anyway (asked for: "soll
	 * immer geschickt werden") - Hypixel answers "You are not in a party" once, that line is left out, and from then on nothing is told
	 * until a party shows itself.
	 */
	private static boolean noParty;
	/** When SkyGlass last wrote a line for you, and when you asked for one yourself. */
	private static long autoAt, askedAt;

	/** A mob that just became a waypoint, for its title. */
	record News(String mob, String who, Vec3 pos, String coords) {
	}

	/**
	 * A chat line (events/Diana): keeps track of whether you are in a party, marks a shared mob or takes its mark away, answers a command.
	 * Returns the mob that became a waypoint, or null.
	 */
	static News onChat(String t, long now, boolean recent) {
		if (t.startsWith("You left the party") || t.startsWith("The party was disbanded") || t.startsWith("You have been kicked from the party")
				|| t.startsWith("You are not currently in a party") || t.startsWith("You are not in a party")) {
			noParty = true;
			OUT.clear();
			RELAY.clear();
			RECENT.clear();
			SHARED.clear();
			for (Shared w : OWN) w.told = false;
			return null;
		}
		if (t.startsWith("You have joined ") && t.contains("party") || t.contains(" joined the party.") || t.startsWith("Party Members") || t.startsWith("Party Leader")) noParty = false;
		// #full
		if (t.startsWith("You cannot say the same message twice")) {
			OUT.refused(now);
			return null;
		}
		// #end
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return null;
		String me = me(), fell = PartyTalk.fallen(t);
		if (fell != null) { // whoever dug a mob out and dies loses it: it is gone for everybody
			if (fell.equals("You") || fell.equalsIgnoreCase(me)) for (Shared w : new ArrayList<>(OWN)) ownDown(w, now, false);
			else SHARED.removeIf(w -> w.mob != null && w.who.equalsIgnoreCase(fell));
			return null;
		}
		PartyTalk.Line l = PartyTalk.line(t);
		if (l == null) return null;
		if (l.channel() == PartyTalk.PARTY) noParty = false;
		boolean mine = l.who().equalsIgnoreCase(me);
		PartyTalk.Cmd cmd = l.channel() != PartyTalk.PUBLIC ? PartyTalk.command(l.text()) : null; // commands work in party and co-op chat
		if (cmd != null) {
			// #full
			answer(l, cmd, mine, now);
			// #end
			return null;
		}
		PartyTalk.Down down = PartyTalk.down(l.text());
		if (down != null) {
			if (l.channel() != PartyTalk.PUBLIC || newest(l.who(), down.mob()) != null) toldDown(l.who(), down, now); // a stranger only speaks for the own mob
			return null;
		}
		return GlassConfig.get().dianaShared && !mine ? mark(l, now, recent) : null;
	}

	/** A line with a place: a new waypoint, or the news about one that is there. */
	private static News mark(PartyTalk.Line l, long now, boolean recent) {
		PartyTalk.Share s = PartyTalk.share(l.text());
		if (s == null || l.channel() == PartyTalk.PUBLIC && s.mob() == null) return null; // from public chat only a named mob
		if (!shows(s.mob()) || s.mob() == null && !recent) return null;
		String server = PartyTalk.server(l.text());
		// a late health line must not bring back the waypoint of a mob that just went down
		RECENT.removeIf(g -> now - g.at() > 15_000);
		if (!s.health().isEmpty() && RECENT.stream().anyMatch(g -> g.owner().equalsIgnoreCase(l.who()) && compatibleServer(g.server(), server) && near(g.anchor(), s, 60))) return null;
		if (s.health().isEmpty()) RECENT.removeIf(g -> g.owner().equalsIgnoreCase(l.who()) && sameAnchor(g.anchor(), s));
		Vec3 place = new Vec3(s.x() + 0.5, s.y(), s.z() + 0.5);
		Shared w = null;
		// told again: the same player at the same place - or the same player's same mob, which has moved (a line with its health)
		for (Shared o : SHARED) if (o.who.equalsIgnoreCase(l.who()) && compatibleServer(o.server, server)
				&& (sameAnchor(o.anchor, s) || s.mob() == null && o.mob == null && o.spot.distanceToSqr(place) < 36
				|| s.mob() != null && o.mob != null && !s.health().isEmpty() && near(at(o.mob, o.spot), s, 60))) w = o;
		boolean again = w != null; // told while they fight: no title for every line
		if (w == null) {
			SHARED.removeIf(o -> o.who.equalsIgnoreCase(l.who()) && (o.mob == null) == (s.mob() == null)); // a new mob of theirs: the one before is over (asked for)
			if (SHARED.size() >= 6) SHARED.remove(0);
			SHARED.add(w = new Shared(s.mob(), l.who(), s, server, now));
			if (s.mob() != null) TOLD.computeIfAbsent(l.who(), k -> new LinkedHashMap<>()).merge(s.mob(), 1, Integer::sum);
		}
		if (!server.isEmpty()) w.server = server;
		if (!w.here) { // while its name tag is in sight, that is the better answer to where it is
			w.spot = place;
			w.place(place);
			w.health = s.health();
		}
		w.signAt = now;
		labelsAt = 0;
		return again ? null : new News(w.mob, w.who, w.pos, s.x() + " " + s.y() + " " + s.z());
	}

	private static String me() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? "" : mc.player.getGameProfile().name();
	}

	/** Your loot share for helping somebody: their mob is down, wherever its name tag went. Returns the mob it was when a waypoint says so, else null. */
	static String assisted(String helped, long now) {
		SHARES.merge(helped, 1, Integer::sum);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || BoardReader.island() != Island.HUB) return null;
		String mob = null;
		for (Shared w : new ArrayList<>(SHARED)) {
			if (w.mob == null || !w.who.equalsIgnoreCase(helped) || !compatibleServer(w.server, ModApi.server()) || w.spot.distanceToSqr(mc.player.position()) > 40 * 40) continue;
			mob = w.mob;
			sawDown(w, now);
		}
		return mob;
	}

	// ------------------------------------------------------------------------------------------------ what your party hears from you

	private static final PartyOutbox OUT = new PartyOutbox();

	/** You dug out a rare mob (or one you tell of): it is followed from here on - how long it takes, when it is down. */
	static void ownMob(String mob, Vec3 pos, long now) {
		if (pos == null || !Diana.rare(mob) && !chosen(mob)) return;
		Shared w = new Shared(mob, me(), at(mob, pos), ModApi.server(), now);
		w.spot = pos;
		w.place(pos);
		w.own = true;
		if (OWN.size() >= 4) OWN.remove(0);
		OWN.add(w);
	}

	/** Your party hears of the mob you just dug out: when you chose this mob and left the switch on. */
	static boolean dug(String mob, long now) {
		// #full
		if (GlassConfig.get().dianaAutoShare && !noParty && chosen(mob)) return tell(mob, now, false);
		// #end
		return false;
	}

	/** The mob of yours that came last and still lives as far as anybody knows, or null. */
	static String latestOwn(long now) {
		OWN.removeIf(w -> w.over(now));
		return OWN.isEmpty() ? null : OWN.get(OWN.size() - 1).mob;
	}

	/**
	 * One party line with where your own mob is - in the form every Diana mod reads (SBO draws its own waypoint from it).
	 *
	 * @param asked it was your own key or command: then Hypixel's answer to it stays in the chat
	 */
	static boolean tell(String mob, long now, boolean asked) {
		for (int i = OWN.size() - 1; i >= 0; i--) {
			Shared w = OWN.get(i);
			if (!w.mob.equals(mob)) continue;
			w.told = true;
			if (asked) askedAt = now;
			boolean said = OUT.offer(PartyOutbox.Kind.SHARE, PartyTalk.PARTY, coords(w.anchor) + " | " + w.mob, now);
			pump(now);
			return said;
		}
		return false;
	}

	/** Whether this name tag belongs to a mob you dug out. */
	static boolean isOwn(UUID tag) {
		for (Shared w : OWN) if (tag.equals(w.tag)) return true;
		return false;
	}

	/** Your rare mob's health to the party by itself (events/DianaMobs, at half, a quarter and a tenth). */
	static void autoHealth(String line, long now) {
		// #full
		if (GlassConfig.get().dianaAutoHealth && !noParty) OUT.offer(PartyOutbox.Kind.HEALTH, PartyTalk.PARTY, line, now);
		// #end
	}

	/** Each client tick: what is old goes, what waits is written, one line a second. */
	static void tick(long now) {
		OWN.removeIf(w -> w.over(now));
		// #full
		if (!GlassConfig.get().diana || !GlassConfig.get().dianaSharedDeath) RELAY.clear();
		while (!RELAY.isEmpty() && now - RELAY.peekFirst().at() >= RELAY_MS) {
			Gone g = RELAY.removeFirst();
			OUT.offer(PartyOutbox.Kind.DOWN, PartyTalk.PARTY, g.anchor().mob() + " down | " + coords(g.anchor()) + " | owner: " + g.owner() + serverSuffix(g.server()), now);
		}
		// #end
		pump(now);
	}

	private static void pump(long now) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		PartyOutbox.Out o = OUT.next(now);
		if (o == null) return;
		autoAt = now;
		String text = o.text().length() > 240 ? o.text().substring(0, 240) : o.text();
		mc.player.connection.sendCommand((o.channel() == PartyTalk.COOP ? "cc " : "pc ") + text);
	}

	/** Hypixel's answer to a line SkyGlass wrote - you are in no party, or it has just seen that line and it goes again -: not shown (events/DianaChat). */
	public static boolean swallow(String plain) {
		if (plain == null) return false;
		long now = System.currentTimeMillis();
		// #full
		if (plain.startsWith("You cannot say the same message twice")) return OUT.justSent(now);
		// #end
		return now - autoAt < 3000 && now - askedAt >= 3000 && (plain.startsWith("You are not in a party") || plain.startsWith("You are not currently in a party"));
	}

	/** /skyglass diana hp (and its key): the health of the rare mob near you to the party, when you say so. */
	public static String health() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "Not in a world.";
		if (!GlassConfig.get().dianaMobs && !GlassConfig.get().dianaAutoHealth) return "Switch on \"Rare mobs: health, loot share ring, titles\" first (Settings > Events > Diana).";
		String line = DianaMobs.healthLine();
		if (line == null) return "No rare mob in sight.";
		long now = askedAt = System.currentTimeMillis();
		if (!OUT.offer(PartyOutbox.Kind.HEALTH, PartyTalk.PARTY, line, now)) return "Just told them - wait a second.";
		pump(now);
		return "Told your party: " + line;
	}

	// ------------------------------------------------------------------------------------------------ commands

	// #full
	/** Answers in SBO's own words and maths, from your numbers, so a player on SBO sees the line they expect. */
	private static void answer(PartyTalk.Line l, PartyTalk.Cmd cmd, boolean mine, long now) {
		if (!GlassConfig.get().dianaPartyCommands) return;
		if (SboBridge.forOnePlayer(cmd.name()) && (cmd.arg() == null ? !mine : !cmd.arg().equalsIgnoreCase(me()))) return; // "!stats" is the writer's own, "!stats Steve" is Steve's
		String reply = cmd.name().equals("version") && cmd.arg() == null ? "[SkyGlass] SkyGlass " + SkyGlass.version() + " | Minecraft " + SharedConstants.getCurrentVersion().name()
				: SboBridge.answer(cmd.name(), cmd.arg(), Diana::sboData);
		if (reply != null && mayAnswer(l.who(), cmd.name() + " " + cmd.arg(), now)) OUT.offer(PartyOutbox.Kind.ANSWER, l.channel(), reply, now);
	}
	// #end

	private static final Map<String, Long> ASKED = new HashMap<>();
	static final long ASK_EVERY_MS = 10_000;
	private static final int ASK_AT_ONCE = 5;

	/** The same player gets the same command answered once in ten seconds, and five different ones at most; saying yes counts. */
	static boolean mayAnswer(String who, String command, long now) {
		ASKED.values().removeIf(at -> now - at >= ASK_EVERY_MS || now < at);
		String player = who.toLowerCase(Locale.ROOT) + " ";
		int asked = 0;
		for (String k : ASKED.keySet()) if (k.startsWith(player)) asked++;
		return asked < ASK_AT_ONCE && ASKED.putIfAbsent(player + command, now) == null;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	/** The newest shared mob that is still marked (for the warp), or null. */
	static Vec3 latest(long now) {
		for (int i = SHARED.size() - 1; i >= 0; i--) if (!SHARED.get(i).over(now)) return SHARED.get(i).pos;
		return null;
	}

	static String latestName(long now) {
		for (int i = SHARED.size() - 1; i >= 0; i--) if (!SHARED.get(i).over(now)) return name(SHARED.get(i).mob);
		return "";
	}

	static String name(String mob) {
		return mob == null ? "Shared spot" : mob;
	}

	/**
	 * The shared mobs, each in its colour: box, name with its health, the player and how far, and the line up - which hides within five
	 * blocks, like a burrow's. While the mob itself is marked through walls (events/DianaMobs) its place needs no mark of its own.
	 */
	static void emit(Minecraft mc, long now) {
		if (SHARED.isEmpty() || mc.player == null || !GlassConfig.get().dianaShared) return;
		Vec3 me = mc.player.position();
		boolean labels = now - labelsAt > 250;
		if (labels) labelsAt = now;
		for (int i = SHARED.size() - 1; i >= 0; i--) {
			Shared w = SHARED.get(i);
			double d2 = w.pos.distanceToSqr(me);
			if (w.over(now) || w.mob == null && d2 < 5 * 5) { // old - or a plain place you have reached
				SHARED.remove(i);
				continue;
			}
			if (w.here && DianaMobs.marks(w.tag)) continue;
			if (labels) w.label = name(w.mob) + (w.health.isEmpty() ? "" : " " + w.health) + "  ·  " + w.who + "  " + Math.round(Math.sqrt(d2)) + "m";
			int line = w.look.line();
			Gizmos.cuboid(w.box, GizmoStyle.strokeAndFill(0xF0000000 | line, 2.6f, 0x38000000 | line)).setAlwaysOnTop();
			if (DianaLines.beam(false, false, false, d2)) Gizmos.line(w.pos, w.beamTop, 0xE0000000 | line, 5f).setAlwaysOnTop();
			Gizmos.billboardText(w.label, w.labelAt, TextGizmo.Style.forColorAndCentered(0xFF000000 | w.look.text()).withScale(d2 > 40 * 40 ? 1.2f : 0.8f)).setAlwaysOnTop();
		}
	}

	/** /skyglass diana clear: every waypoint of a shared mob goes now. */
	public static String clearShared() {
		int n = SHARED.size();
		SHARED.clear();
		return n == 0 ? "No shared mob is marked." : n == 1 ? "Removed the shared mob's waypoint." : "Removed " + n + " waypoints of shared mobs.";
	}
}
