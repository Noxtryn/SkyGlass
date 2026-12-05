package dev.skyglass.desert;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.nav.IslandGraph;
import dev.skyglass.nav.Navigator;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * Trevor the Trapper's hunt in the Mushroom Desert (1.59.39, asked for): pelts without searching.
 * <ul>
 * <li><b>The way:</b> when Trevor says "You can find your TRACKABLE animal near the Oasis." the navigator leads there along the island's
 * paths (the SkyHanni-REPO's graph of the Farming Islands, MIT) - from place to place of that area, the nearest first, until the animal
 * is seen; a place you came close to counts as searched.</li>
 * <li><b>The animal:</b> found by its name tag (its rarity word and a health heart), it glows through walls in its rarity's colour, and
 * the way leads straight to it and follows it while it runs.</li>
 * <li><b>Back:</b> after the kill ("Killing the animal rewarded you 4 pelts.") or when it got away, the way leads back to Trevor.</li>
 * </ul>
 * A hunt lasts ten minutes (Trevor's own words). Stopping the way ({@code /sg goto stop}) ends the guiding for this hunt; the glow
 * stays. It only shows the way and the animal: it never walks, aims or hits for you.
 */
public final class PeltGuide {
	private PeltGuide() {
	}

	/** Trevor's lines and the reward lines (wording: wiki "Trevor" and the SkyHanni-REPO's patterns, MIT); read without their colours. */
	private static final Pattern FIND = Pattern.compile("Trevor: You can find your (\\w+) animal near the (.+?)\\.?\\s*$", Pattern.CASE_INSENSITIVE);
	private static final Pattern PELTS = Pattern.compile("(?:rewarded you|you are rewarded) ([\\d,]+) pelts", Pattern.CASE_INSENSITIVE);
	/** 5.2 (phase 14): the hunts and pelts of this game, the animals by rarity, since when. */
	private static int hunts, pelts;
	private static final int[] BY_RARITY = new int[5];
	private static long firstAt;
	/** "You ran out of time and the animal disappeared!" and "Return to the Trapper soon to get a new animal to hunt!". */
	private static final String GONE = "the animal disappeared", RETURN = "Return to the Trapper";
	private static final long HUNT_MS = 10 * 60_000;
	/** The longer word first: "untrackable" holds "trackable". */
	private static final String[] RARITIES = {"Untrackable", "Trackable", "Undetected", "Endangered", "Elusive"};
	private static final int[] COLORS = {0x55FF55, 0xE8ECF4, 0x5599FF, 0xC060FF, 0xFFAA00};
	private static final String[] ANIMALS = {"Cow", "Pig", "Sheep", "Rabbit", "Chicken", "Horse"};
	private static final int TREVOR = 0x8EE07C;
	/** A place of the area counts as searched from this near: the animal would have been seen from there. */
	private static final double SEARCHED = 24;

	private static boolean hunting, guiding;
	private static long startedAt;
	private static int rarity = 1;
	private static String area = "", label = "";
	/** The places of the area in the island's graph, which of them are searched, and the one the way leads to now. */
	private static List<Vec3> places = List.of();
	private static final BitSet searched = new BitSet();
	private static int heading = -1;
	private static Entity animal;
	private static int glowId = -1;
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(PeltGuide::tick);
	}

	/** A chat line (plain text). */
	public static void onChat(String t) {
		GlassConfig c = GlassConfig.get();
		if (!c.peltGuide && !c.peltEsp) return;
		if (t.indexOf("Trevor") >= 0) {
			Matcher m = FIND.matcher(t);
			if (m.find()) {
				start(m.group(1), m.group(2).strip());
				return;
			}
		}
		Matcher p = PELTS.matcher(t);
		if (p.find()) count(rarity, Integer.parseInt(p.group(1).replace(",", ""))); // 5.2: also when the guide was stopped
		if (!hunting) return;
		if (t.contains(GONE) || t.contains(RETURN) || p.find(0)) end(true);
	}

	/** 5.2: a hunt rewarded with pelts - counted for the scoreboard. */
	static void count(int rarityIndex, int n) {
		long now = System.currentTimeMillis();
		if (firstAt == 0 || now - lastCountAt > 30 * 60_000) { // a new session after half an hour without a hunt
			hunts = pelts = 0;
			java.util.Arrays.fill(BY_RARITY, 0);
			firstAt = now;
		}
		lastCountAt = now;
		hunts++;
		pelts += n;
		if (rarityIndex >= 0 && rarityIndex < BY_RARITY.length) BY_RARITY[rarityIndex]++;
	}

	private static long lastCountAt;

	/** "5 hunts · 20 pelts · 48/h" for the scoreboard (the rate after five minutes); null before the first hunt. */
	public static String sessionRow() {
		if (hunts == 0) return null;
		long ms = System.currentTimeMillis() - firstAt;
		String rate = ms >= 5 * 60_000 ? " · " + Math.round(pelts * 3_600_000.0 / ms) + "/h" : "";
		return hunts + (hunts == 1 ? " hunt · " : " hunts · ") + pelts + " pelts" + rate;
	}

	/** "Untrackable 2 · Trackable 3 · Elusive 1" - the animals of this session by rarity; null before the first. */
	public static String raritiesRow() {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < BY_RARITY.length; i++) {
			if (BY_RARITY[i] == 0) continue;
			if (b.length() > 0) b.append(" · ");
			b.append(RARITIES[i]).append(' ').append(BY_RARITY[i]);
		}
		return b.length() == 0 ? null : b.toString();
	}

	private static void start(String rarityWord, String where) {
		rarity = 1;
		for (int i = 0; i < RARITIES.length; i++) if (RARITIES[i].equalsIgnoreCase(rarityWord)) rarity = i;
		area = where;
		label = RARITIES[rarity] + " animal · " + where;
		hunting = true;
		guiding = true;
		startedAt = System.currentTimeMillis();
		animal = null;
		tagOf = null;
		glowId = -1;
		searched.clear();
		heading = -1;
		started = false;
		Navigator.Target cur = Navigator.target();
		if (cur != null && mine(cur)) Navigator.stop(); // the way back to Trevor, or the last hunt's
		List<Vec3> found = new ArrayList<>();
		for (int[] n : IslandGraph.all(Island.FARMING, where)) found.add(new Vec3(n[0] + 0.5, n[1], n[2] + 0.5));
		if (found.isEmpty()) { // not the area's exact name: the place that fits it best, if any
			Vec3 p = IslandGraph.find(Island.FARMING, where);
			if (p != null) found.add(p);
		}
		places = found;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("chat.desert.PeltGuide");
	}

	/** The hunt is over (killed, died, got away, or its ten minutes passed): the glow goes; with {@code back} the way leads to Trevor. */
	private static void end(boolean back) {
		boolean wasGuiding = guiding;
		hunting = false;
		guiding = false;
		animal = null;
		tagOf = null;
		glowId = -1;
		places = List.of();
		heading = -1;
		Minecraft mc = Minecraft.getInstance();
		if (!wasGuiding || !GlassConfig.get().peltGuide || mc.player == null) return;
		Navigator.Target cur = Navigator.target();
		if (cur != null && !mine(cur)) return; // you are on another way of your own: it stays
		if (back && BoardReader.island() == Island.FARMING && IslandGraph.go("Trevor", TREVOR) != null) {
			lastSet = "Trevor";
			return;
		}
		if (cur != null) Navigator.stop();
	}

	/** The name of the navigator's target this class set last (the area's way, the animal, Trevor): only that one is ever replaced. */
	private static String lastSet = "";

	private static boolean mine(Navigator.Target t) {
		return t.name().equals(lastSet);
	}

	/** "Elusive Horse" once the animal is seen (its kind is on its tag), else "Elusive animal". */
	private static String animalName() {
		if (animal != null) {
			String tag = dev.skyglass.world.NameCache.plain(animal).toLowerCase(Locale.ROOT);
			Entity t = tagOf;
			if (t != null) tag = dev.skyglass.world.NameCache.plain(t).toLowerCase(Locale.ROOT);
			for (String a : ANIMALS) if (tag.contains(a.toLowerCase(Locale.ROOT))) return RARITIES[rarity] + " " + a;
		}
		return RARITIES[rarity] + " animal";
	}

	/** The name tag the animal was found by (an armor stand over it, or the animal itself). */
	private static Entity tagOf;

	private static void tick(Minecraft mc) {
		if (++ticks % 10 != 0) return;
		if (!hunting) return;
		GlassConfig c = GlassConfig.get();
		if (System.currentTimeMillis() - startedAt > HUNT_MS + 5_000) { // its ten minutes are over and the line that says so was missed
			end(false);
			return;
		}
		if (mc.player == null || mc.level == null || BoardReader.island() != Island.FARMING || (!c.peltGuide && !c.peltEsp)) {
			animal = null;
			glowId = -1;
			return;
		}
		// 2.0: where the animal is, is only known while the soft cheats are unlocked - and in streamer mode only while it is in sight.
		// Locked, the way leads through the places of the area as before it is seen, and back to Trevor after the kill.
		if (dev.skyglass.world.Soft.on()) look(mc);
		else {
			animal = null;
			tagOf = null;
		}
		if (animal != null && dev.skyglass.world.Soft.sightOnly() && !dev.skyglass.world.Soft.sees(animal)) {
			animal = null;
			tagOf = null;
		}
		glowId = animal != null && c.peltEsp ? animal.getId() : -1;
		if (!c.peltGuide || !guiding) return;
		Navigator.Target cur = Navigator.target();
		if (animal != null) {
			if (cur != null && !mine(cur)) return; // another way of your own
			lastSet = animalName();
			Navigator.follow(new Navigator.Target(lastSet, animal.position(), COLORS[rarity], 2.5, true));
			if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("esp.desert.PeltGuide");
			return;
		}
		search(mc, cur);
	}

	/** The animal among what is loaded: a name tag with a rarity word and a health heart, and the body it belongs to. */
	private static void look(Minecraft mc) {
		if (animal != null && !animal.isRemoved() && animal.isAlive() && tagOf != null && !tagOf.isRemoved() && isTag(dev.skyglass.world.NameCache.plain(tagOf))) return;
		animal = null;
		tagOf = null;
		double r = Math.min(64, GlassConfig.get().espRange);
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(r), Entity::hasCustomName)) {
			if (!isTag(dev.skyglass.world.NameCache.plain(e))) continue;
			Entity body = e instanceof ArmorStand ? dev.skyglass.combat.MobEsp.under(mc, e) : e instanceof LivingEntity ? e : null;
			if (body == null) continue;
			animal = body;
			tagOf = e;
			return;
		}
	}

	/** A trapper animal's tag: one of the rarity words, and a health heart or the animal's kind (so a player's name never fits). */
	private static boolean isTag(String tag) {
		if (tag.isEmpty()) return false;
		String low = tag.toLowerCase(Locale.ROOT);
		boolean rare = false;
		for (String r : RARITIES) {
			if (low.contains(r.toLowerCase(Locale.ROOT))) {
				rare = true;
				break;
			}
		}
		if (!rare) return false;
		if (tag.indexOf('❤') >= 0) return true;
		for (String a : ANIMALS) if (low.contains(a.toLowerCase(Locale.ROOT))) return true;
		return false;
	}

	/** Not seen yet: along the island's paths to the nearest place of the area that is not searched; all searched: once more. */
	private static void search(Minecraft mc, Navigator.Target cur) {
		if (places.isEmpty()) return; // the area is not in the graph: the glow still finds the animal when it is in reach
		boolean onMyWay = cur != null && cur.name().equals(label);
		if (cur != null && !onMyWay && !mine(cur)) return; // another way of your own: it is left alone
		Vec3 me = mc.player.position();
		for (int i = 0; i < places.size(); i++) if (!searched.get(i) && places.get(i).distanceTo(me) < SEARCHED) searched.set(i);
		if (heading >= 0 && !searched.get(heading)) {
			if (onMyWay) return; // on the way there
			if (cur == null && started) { // the way is gone before its place was reached: you stopped it - no more guiding in this hunt
				guiding = false;
				return;
			}
		}
		if (searched.cardinality() >= places.size()) { // every place searched and still not seen: once more - but not the ones you stand at
			searched.clear();
			for (int i = 0; i < places.size(); i++) if (places.get(i).distanceTo(me) < SEARCHED) searched.set(i);
			if (searched.cardinality() >= places.size()) { // nowhere else to look: wait here, the glow shows it when it comes into reach
				heading = -1;
				return;
			}
		}
		int best = -1;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < places.size(); i++) {
			if (searched.get(i)) continue;
			double d = places.get(i).distanceToSqr(me);
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		heading = best;
		started = best >= 0 && IslandGraph.goPoint(label, places.get(best), COLORS[rarity]);
		if (started) lastSet = label;
	}

	/** The way to {@link #heading} was started (so a target that is gone before the place is searched means: stopped by you). */
	private static boolean started;

	/** The outline colour of your trapper animal, or -1. */
	public static int glowColor(Entity e) {
		return glowId >= 0 && e.getId() == glowId ? COLORS[rarity] : -1;
	}

	/** For /sg status: what the hunt is doing. */
	public static String status() {
		if (!hunting) return "no hunt";
		long left = Math.max(0, HUNT_MS - (System.currentTimeMillis() - startedAt)) / 1000;
		return RARITIES[rarity] + " near " + area + ", " + (animal != null ? "seen" : "searching " + searched.cardinality() + "/" + places.size()) + ", " + left / 60 + ":"
				+ String.format("%02d", left % 60) + " left" + (guiding ? "" : ", way stopped");
	}
}
