package dev.skyglass.fishing;

import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Sea creatures: a card that counts what you catch - per creature with its share, in total and per hour, with the double hooks - for the
 * session or for all time, and under it the rare creatures that are near you right now with their health. Those glow as well.
 * <p>
 * 1.56.29: the card's lines are worked out once a second (and right after a catch), per frame only the numbers ease and the bars grow;
 * the numbers are written at most every 30 seconds and when the game closes, not on every catch inside the chat packet.
 */
public final class SeaCreatures {
	private SeaCreatures() {
	}

	private static final class Stats {
		Map<String, Integer> counts = new HashMap<>();
		int total, doubleHooks;
		long activeMs;
		/** 1.57.2, all time only: per rare creature the total right after its last catch - so "after 312" is per creature. */
		Map<String, Integer> lastAt = new HashMap<>();
		/** 1.57.2, all time only: per rare drop the count of its creature at the drop before ("Radioactive Vial · after 23 Jawbus"). */
		Map<String, Integer> dropAt = new HashMap<>();
	}

	/**
	 * Rare drops of sea creatures and the creature each comes from - game facts only, pairs that are sure - with the creature's name in the
	 * line for one and for many (1.57.2). The drops of the other creatures are left out until they are sure.
	 */
	private static final String[][] DROPS = {
			{"Radioactive Vial", "Lord Jawbus", "Jawbus", "Jawbus"},
			{"Baby Yeti", "Yeti", "Yeti", "Yetis"},
			{"Megalodon", "Great White Shark", "Great White", "Great Whites"},
			{"Titanoboa Shed", "Titanoboa", "Titanoboa", "Titanoboas"}};

	/** One row of the board's fishing part (1.57.2), made in the tick: the board only copies them. */
	public record BoardRow(String key, String label, String value, int color, String hint) {
	}

	private static final Gson GSON = new Gson();
	private static final Pattern HP = Pattern.compile("([\\d.,]+)([kKmMbB]?)/([\\d.,]+)([kKmMbB]?)");
	private static Stats session = new Stats(), all = new Stats();
	private static final Map<String, Integer> COLORS = new HashMap<>();
	private static final List<String> RARE = new ArrayList<>();
	private static final List<String> KNOWN = new ArrayList<>();
	/** Sea creatures standing near you, and since when there are any (they have to be killed before they pile up or run out of time). */
	private static String totem;
	private static boolean totemLow;
	private static long totemAt;
	private static int nearbyCount;
	private static long nearbySince;
	private static boolean warned;
	/** A rare creature near you: its name, its health as Hypixel writes it and as a share (read in the tick), and both widths. */
	private record Near(String name, String hp, float frac, int nameW, int hpW) {
	}
	private static List<Near> NEARBY = List.of();
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static long lastCatch, lastTick;
	/** When each catch of this session came (for the per-minute bars), and the last one (for the row that lights up). */
	private static final java.util.ArrayDeque<Long> HISTORY = new java.util.ArrayDeque<>();
	private static String lastName = "";
	private static boolean lastDouble;
	private static long lastNameAt;
	/** Rare creatures being fought: their name tag's id -> {name, first seen, x, y, z}. */
	private static final Map<Integer, Object[]> FIGHTS = new HashMap<>();
	/**
	 * What the lootshare ring is drawn around: a rare creature's body (or its tag, two blocks lower, when no body is found) - where it is
	 * now, and not once it is gone (1.56.29: a spot kept from the last look, up to half a second after the creature died).
	 */
	private record Ring(Entity e, double dy) {
	}
	private static List<Ring> RARE_AT = List.of();
	/** The Totem of Corruption's tag: its ring stands where the totem is, and goes with it. */
	private static Entity totemTag;
	private static int sinceRare, prevSinceRare;
	/** Catches in a row (no more than 45 seconds apart), the best of this session, and the rare ones of this session. */
	static int streak, bestStreak, rares;
	static long streakAt;
	static boolean recapShown;
	private static Path file;
	private static boolean dirty;
	private static long savedAt;
	private static int ticks;
	/** 1.57.2: the totem's time left in seconds (-1: not known), and the totem (its tag's id) the 30-second title was for. */
	private static int totemSecs = -1, totemWarned = -1;
	private static final Pattern TOTEM_CLOCK = Pattern.compile("(\\d{1,3}):(\\d{2})"), TOTEM_MIN = Pattern.compile("(\\d{1,3})\\s*m"),
			TOTEM_SEC = Pattern.compile("(\\d{1,4})\\s*s");
	/** 1.57.2: the last rare creature killed near you - its name, how long the fight took, when. */
	private static String lastKillName = "";
	private static double lastKillSecs;
	private static long lastKillAt;
	/** 1.57.2: the rare creature just caught, the catches since the last one of it before (-1: none seen yet), and when it came. */
	private static String rareName = "";
	private static int rareAfter = -1;
	private static long rareAt;
	/** 1.57.2: the drop just counted and its "after 23 Jawbus", for its chat line a moment later. */
	private static String noteItem = "", noteText = "";
	private static long noteAt;
	private static List<BoardRow> BOARD = List.of();

	public static void init() {
		file = FabricLoader.getInstance().getConfigDir().resolve("skyglass").resolve("fishing.json");
		try {
			if (Files.exists(file)) {
				Stats s = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Stats.class);
				if (s != null && s.counts != null) all = s;
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Fishing stats could not be read: {}", e.toString());
		}
		if (all.lastAt == null) all.lastAt = new HashMap<>(); // a file from before 1.57.2
		if (all.dropAt == null) all.dropAt = new HashMap<>();
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> flush());
	}

	/** A rare creature by name (the alerts class knows the list): its tags are looked for near you. */
	public static void rare(String name) {
		RARE.add(name);
	}

	/** Any sea creature by name: its tags are counted near you. */
	public static void known(String name) {
		KNOWN.add(name);
	}

	/** The rare sea creature a name tag belongs to ("[Lv600] Lord Jawbus 100M/100M❤" → "Lord Jawbus"), or null (1.57.1). */
	public static String rareIn(String tag) {
		for (String r : RARE) if (tag.contains(r)) return r;
		return null;
	}

	/** One catch (two creatures with a double hook). */
	public static void caught(String name, int rgb, boolean rareOne, boolean doubleHook) {
		int n = doubleHook ? 2 : 1;
		for (Stats s : new Stats[] {session, all}) {
			s.counts.merge(name, n, Integer::sum);
			s.total += n;
			if (doubleHook) s.doubleHooks++;
		}
		COLORS.put(name, rgb);
		long nowC = System.currentTimeMillis();
		streak = nowC - lastCatch < 45_000 ? streak + n : n;
		streakAt = nowC;
		bestStreak = Math.max(bestStreak, streak);
		if (rareOne) {
			rares++;
			// since the last one of this creature, over all sessions (1.57.2): the total had it right after that one
			Integer at = all.lastAt.get(name);
			rareAfter = at == null ? -1 : Math.max(0, all.total - n - at);
			rareName = name;
			rareAt = nowC;
			all.lastAt.put(name, all.total);
		}
		FishingFestival.caught(name, n);
		recapShown = false;
		prevSinceRare = sinceRare;
		sinceRare = rareOne ? 0 : sinceRare + n;
		lastCatch = System.currentTimeMillis();
		for (int i = 0; i < n; i++) HISTORY.addLast(lastCatch);
		while (!HISTORY.isEmpty() && lastCatch - HISTORY.peekFirst() > 30 * 60_000L) HISTORY.pollFirst();
		lastName = name;
		lastDouble = doubleHook;
		lastNameAt = lastCatch;
		dev.skyglass.track.Tracker.fishEvent();
		dirty = true; // written from the tick (at most every 30 s) and when the game closes
		rowsAt = 0; // the card shows the catch at once
	}

	/** Writes the all-time numbers when they changed. */
	public static void flush() {
		if (!dirty || file == null) return;
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(all), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Fishing stats could not be saved: {}", e.toString());
		}
	}

	/** How many of this creature (this session / all time), the share of all catches, and the catches since the last rare one. */
	public static int count(String name, boolean allTime) {
		return (allTime ? all : session).counts.getOrDefault(name, 0);
	}

	public static int total(boolean allTime) {
		return (allTime ? all : session).total;
	}

	/** The catches since the rare one before the last catch (what a rare catch came "after"). */
	public static int prevSinceRare() {
		return prevSinceRare;
	}

	/**
	 * (1.57.2) For the rare creature just caught: the catches since the last one of it - counted over all sessions - or -1 when SkyGlass has
	 * not seen one before (its first one, or the first since the counting began).
	 */
	public static int sinceLast(String name) {
		return name.equals(rareName) && System.currentTimeMillis() - rareAt < 3000 ? rareAfter : -1;
	}

	/**
	 * (1.57.2) A rare drop, from its chat line before the line reaches the chat: for a drop of a known sea creature ({@link #DROPS}), how many
	 * of that creature you caught since the drop before - "after 23 Jawbus" - else null (another drop, the first one SkyGlass sees, or no
	 * new catch in between). Always counted; the caller shows it with its switch.
	 */
	public static String dropAfter(String item) {
		String[] d = null;
		for (String[] x : DROPS) {
			if (item.equals(x[0]) || item.endsWith(" " + x[0])) {
				d = x;
				break;
			}
		}
		if (d == null) return null;
		int have = all.counts.getOrDefault(d[1], 0);
		Integer at = all.dropAt.put(d[0], have);
		dirty = true;
		noteText = "";
		if (at == null || have <= at) return null;
		int after = have - at;
		noteItem = d[0];
		noteText = "after " + after + " " + (after == 1 ? d[2] : d[3]);
		noteAt = System.currentTimeMillis();
		return noteText;
	}

	/** (1.57.2) The "after 23 Jawbus" of the drop just counted, for its chat line (which comes right after it); null for any other line. */
	public static String dropNote(String plain) {
		if (noteText.isEmpty() || System.currentTimeMillis() - noteAt > 3000 || !plain.contains(noteItem)) return null;
		return noteText;
	}

	/** (1.57.2) The rows of the board's fishing part, as the tick made them (each only while it has a value). */
	public static List<BoardRow> boardRows() {
		return BOARD;
	}

	/** This session in numbers, for the recap: {catches, per hour, double hooks, rare ones, best streak, minutes}; and the top creature. */
	public static double[] sessionNumbers() {
		double hours = session.activeMs / 3_600_000.0;
		return new double[] {session.total, hours > 0.008 ? session.total / hours : 0, session.doubleHooks, rares, bestStreak, session.activeMs / 60_000.0};
	}

	public static String topCreature() {
		String best = null;
		int n = 0;
		for (Map.Entry<String, Integer> e : session.counts.entrySet()) {
			if (e.getValue() > n) {
				n = e.getValue();
				best = e.getKey();
			}
		}
		return best == null ? "-" : best + " (" + n + ")";
	}

	static long lastCatchAt() {
		return lastCatch;
	}

	/**
	 * (1.57.2) Whether you fish in SkyGlass's own sense: a sea creature caught in the last five minutes, the time they live. The board asks
	 * it besides the skill - killing them gives Combat XP, and the fishing rows matter most in exactly that fight.
	 */
	public static boolean fishingActive() {
		return lastCatch > 0 && System.currentTimeMillis() - lastCatch < 300_000;
	}

	/** Whether the last catch (within two seconds) was this creature on a double hook. */
	public static boolean wasDouble(String name) {
		return lastDouble && name.equals(lastName) && System.currentTimeMillis() - lastNameAt < 2000;
	}

	public static int glowColor(Entity e) {
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}

	/** Twice a second while you fish: the rare creatures around you. */
	public static void tick(Minecraft mc) {
		FishingRecap.tick(mc);
		long now = System.currentTimeMillis();
		boolean fishing = mc.player.fishing != null || now - lastCatch < 300_000;
		if (fishing && now - lastCatch < 120_000) {
			session.activeMs += Math.min(1000, now - lastTick);
			all.activeMs += Math.min(1000, now - lastTick);
		}
		lastTick = now;
		if (dirty && now - savedAt > 30_000) flush();
		if (goldenFrom == 0 && mc.player.fishing != null && mc.player.fishing.isInLava() && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON) goldenFrom = now;
		if (goldenFrom > 0 && now - lastCatch > 600_000 && mc.player.fishing == null) goldenFrom = 0; // stopped fishing
		if (++ticks % 10 != 0) return;
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		java.util.Set<Integer> seenFights = new java.util.HashSet<>();
		List<Near> near = new ArrayList<>();
		List<Ring> rareAt = new ArrayList<>();
		// the name tags around you, looked up once for the rare creatures, the totem and the cap together (1.56.24: was three searches)
		GlassConfig c0 = GlassConfig.get();
		List<Entity> tags = (fishing && (c0.fishingNearby && !RARE.isEmpty() || c0.fishingCapAlert)) || c0.fishingTotem
				? mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(32), x -> x instanceof ArmorStand && x.hasCustomName()) : List.of();
		if (fishing && c0.fishingNearby && !RARE.isEmpty()) {
			Font font = mc.font;
			for (Entity e : tags) {
				String tag = dev.skyglass.world.NameCache.plain(e);
				if (!tag.contains("❤")) continue;
				for (String r : RARE) {
					if (!tag.contains(r)) continue;
					String hp = tag.substring(tag.indexOf(r) + r.length()).trim();
					near.add(new Near(r, hp, hpFraction(hp), font.width(r), font.width(hp))); // its health read here, not every frame
					seenFights.add(e.getId());
					FIGHTS.computeIfAbsent(e.getId(), k -> new Object[] {r, now, 0.0, 0.0, 0.0});
					Object[] f = FIGHTS.get(e.getId());
					f[2] = e.getX();
					f[3] = e.getY();
					f[4] = e.getZ();
					// its body: the mob right under the tag (1.56.29: the first living thing near it - not the nearest, a player too)
					Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
					if (body != null) {
						next.put(body.getId(), 0xFF55FF);
						rareAt.add(new Ring(body, 0));
					} else {
						rareAt.add(new Ring(e, -2.0));
					}
					break;
				}
				if (near.size() >= 5) break;
			}
		}
		NEARBY = near;
		glow = next;
		RARE_AT = rareAt;
		// a rare creature whose tag is gone while you stood close to it: it died - how long the fight took
		for (java.util.Iterator<Map.Entry<Integer, Object[]>> it = FIGHTS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Object[]> f = it.next();
			if (seenFights.contains(f.getKey())) continue;
			it.remove();
			Object[] v = f.getValue();
			Entity still = mc.level.getEntity(f.getKey());
			double d = mc.player.position().distanceTo(new Vec3((Double) v[2], (Double) v[3], (Double) v[4]));
			if (still == null && d < 30 && c0.fishingKillTime) {
				double secs = (now - (Long) v[1]) / 1000.0;
				// the board's "Last kill" row (1.57.2); a stamp with the creature and the time as well while the moments are on
				lastKillName = (String) v[0];
				lastKillSecs = secs;
				lastKillAt = now;
				dev.skyglass.gui.LuckShow.flash("SLAIN", v[0] + "  " + String.format(Locale.ROOT, "%.1fs", secs), 0xFF7AD9);
			}
		}
		// a Totem of Corruption near you: the time it has left stands on a tag beside it
		String left = null;
		Entity totemNow = null;
		if (c0.fishingTotem) {
			for (Entity e : tags) {
				if (e.distanceToSqr(mc.player) > 20 * 20 || !dev.skyglass.world.NameCache.plain(e).contains("Totem of Corruption")) continue;
				for (Entity o : mc.level.getEntities(e, e.getBoundingBox().inflate(1, 3, 1), x -> x instanceof ArmorStand && x.hasCustomName())) {
					String tag = dev.skyglass.world.NameCache.plain(o);
					if (tag.startsWith("Remaining: ")) left = tag.substring(11).trim();
				}
				if (left != null) {
					totemNow = e;
					break;
				}
			}
		}
		if (left == null && totem != null && totemLow && now - totemAt < 3000) {
			dev.skyglass.gui.Titles.show("TOTEM", "has run out", 0xAA00AA);
			totemLow = false;
		}
		if (left != null) {
			totemAt = now;
			totemLow = !left.contains("m");
		}
		totem = left;
		totemTag = totemNow;
		totemSecs = left == null ? -1 : seconds(left);
		// half a minute before it runs out: a title once per totem - you have to place a new one (1.57.2)
		if (totemNow != null && c0.fishingTotemWarn && totemSecs > 0 && totemSecs <= 30 && totemNow.getId() != totemWarned) {
			totemWarned = totemNow.getId();
			String sub = totemSecs + "s left - place a new one";
			if (Fx.none()) dev.skyglass.gui.Titles.showInstant("TOTEM", sub, 0xC792EA);
			else dev.skyglass.gui.LuckShow.alert("TOTEM", sub, 0xC792EA);
		}
		// how many sea creatures stand around you, and for how long: the cap and the despawn clock
		int count = 0;
		if (fishing && c0.fishingCapAlert) {
			for (Entity e : tags) {
				if (e.distanceToSqr(mc.player) > 30 * 30) continue;
				String tag = dev.skyglass.world.NameCache.plain(e);
				if (!tag.contains("❤")) continue;
				for (String k : KNOWN) {
					if (tag.contains(k)) {
						count++;
						break;
					}
				}
			}
		}
		if (count > 0 && nearbyCount == 0) nearbySince = now;
		if (count == 0) warned = false;
		nearbyCount = count;
		if (count > 0) dev.skyglass.track.Tracker.fishEvent(); // their drops belong to fishing
		int cap = c0.fishingCap;
		boolean full = count >= cap, old = count > 0 && now - nearbySince > 300_000;
		if ((full || old) && !warned) {
			warned = true;
			dev.skyglass.gui.Titles.show("KILL", full ? count + " sea creatures" : "5 minutes are up", 0xFF5555);
			RareCatchFx.capWarning();
			mc.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.5f);
		}
		BOARD = c0.fishingBoardRows && c0.boardEnabled && c0.boardFishing ? board(c0, now) : List.of();
	}

	/** "2m 41s", "45s" or "2:41" (the totem's "Remaining:" tag) in seconds; -1 when it is none of these. */
	static int seconds(String left) {
		Matcher c = TOTEM_CLOCK.matcher(left);
		if (c.find()) return Integer.parseInt(c.group(1)) * 60 + Integer.parseInt(c.group(2));
		Matcher m = TOTEM_MIN.matcher(left), s = TOTEM_SEC.matcher(left);
		boolean hasM = m.find(), hasS = s.find();
		if (!hasM && !hasS) return -1;
		return (hasM ? Integer.parseInt(m.group(1)) * 60 : 0) + (hasS ? Integer.parseInt(s.group(1)) : 0);
	}

	/**
	 * The board's fishing rows (1.57.2), twice a second with the rest of the tick - what this class reads anyway, without the card: the
	 * sea creatures around you and their clock, the rare ones' health, the totem, the Golden Fish, the festival, the Spirit Mask and the
	 * last kill. Each row only while it has a value, the ones to act on first (the balanced board keeps six lines of a card).
	 */
	private static List<BoardRow> board(GlassConfig c, long now) {
		List<BoardRow> out = new ArrayList<>(8);
		// in the Crystal Hollows the mining card's worm row says "7/10 around" already while you fish worms (1.57.1): not twice
		boolean wormRow = c.wormFishing && c.boardMining && c.boardMineExtra && dev.skyglass.mining.WormTracker.fishWorms() > 0
				&& dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.HOLLOWS;
		if (nearbyCount > 0 && !wormRow) {
			long sec = (now - nearbySince) / 1000;
			int cap = Math.max(1, c.fishingCap);
			float fill = nearbyCount / (float) cap;
			int col = fill >= 1f || sec >= 300 ? 0xFF5555 : fill > 0.7f || sec >= 240 ? 0xFFB454 : 0x6BE68A;
			out.add(new BoardRow("fi:near", "Nearby", nearbyCount + "/" + cap + " · " + mmss(sec), col, ""));
		}
		List<Near> near = NEARBY;
		for (int i = 0; i < near.size() && i < 3; i++) {
			Near n = near.get(i);
			float f = n.frac();
			int col = f < 0 ? 0xFF7AD9 : f > 0.5f ? 0x6BE68A : f > 0.2f ? 0xFFC94A : 0xFF5555;
			out.add(new BoardRow("fi:rare:" + i, n.name(), f < 0 ? n.hp() : Math.round(f * 100) + "%", col, ""));
		}
		if (totem != null) {
			boolean low = totemSecs >= 0 ? totemSecs < 60 : totemLow;
			out.add(new BoardRow("fi:totem", "Totem", totemSecs >= 0 ? mmss(totemSecs) : totem, low ? 0xFF6A5C : 0xC792EA, ""));
		}
		if (c.fishingGoldenTimer && goldenFrom > 0 && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON) {
			int weak = FishingAlerts.weakened(); // 5.2: how often it escaped weakened
			out.add(new BoardRow("fi:golden", "Golden Fish", mmss((now - goldenFrom) / 1000), 0xFFC94A, weak > 0 ? "weakened " + weak + "x" : ""));
		}
		String nearRow = c.fishingLegionRow ? FishingAlerts.nearby() : null; // 5.2: Legion / Bobbin' Time - the others within 30 blocks
		if (nearRow != null) out.add(new BoardRow("fi:near", "Within 30", nearRow, 0x9FD3FF, ""));
		String fest = FishingFestival.row(now);
		if (fest != null) out.add(new BoardRow("fi:fest", "Festival", fest, 0x4FC3F7, ""));
		long mask = FishingExtras.spiritMaskLeft(now);
		if (mask > 0) out.add(new BoardRow("fi:mask", "Spirit Mask", mmss((mask + 999) / 1000), 0xAAAAFF, ""));
		if (c.fishingKillTime && lastKillAt > 0 && now - lastKillAt < 600_000) {
			out.add(new BoardRow("fi:kill", "Last kill", String.format(Locale.ROOT, "%.1f s", lastKillSecs), 0xE4EAF4, lastKillName));
		}
		return out.isEmpty() ? List.of() : out;
	}

	/** Lava fishing on the Crimson Isle: since when (for the golden fish), reset when one shows. */
	private static long goldenFrom;

	public static void goldenFish() {
		goldenFrom = System.currentTimeMillis();
		FishingAlerts.goldenShown();
	}

	/** "500k/1.2M": the share of health left, -1 when it is no health (the tag's text has no colour codes: NameCache). */
	private static float hpFraction(String hp) {
		Matcher m = HP.matcher(hp);
		if (!m.find()) return -1;
		double cur = dev.skyglass.combat.SlayerHelper.value(m.group(1), m.group(2)), max = dev.skyglass.combat.SlayerHelper.value(m.group(3), m.group(4));
		return max <= 0 ? -1 : (float) Math.max(0, Math.min(1, cur / max));
	}

	// ------------------------------------------------------------------------------------------------ the card --

	/** One creature's line, made once a second; its two easings live on by its name, so the numbers keep moving smoothly. */
	private static final class Line {
		final String name, pct;
		final int count, color, nameColor;
		final float share;
		final Fx.Smooth shareEase, countEase;
		int shownN = Integer.MIN_VALUE, rightW;
		String right = "";

		Line(String name, int count, int color, float share, Fx.Smooth[] ease) {
			this.name = name;
			this.count = count;
			this.color = color;
			this.nameColor = 0xFF000000 | Glass.lighten(color, 0.25f);
			this.share = share;
			this.pct = String.format(Locale.ROOT, "  %.1f%%", share * 100);
			this.shareEase = ease[0];
			this.countEase = ease[1];
		}
	}

	private static final String[] TILE_LABELS = {"CATCHES", "PER HOUR", "DOUBLE"};
	private static final int BARS = 20;
	/** Per creature: {its share bar, its count}. */
	private static final Map<String, Fx.Smooth[]> EASE = new HashMap<>();
	private static final Map<String, Fx.Smooth> HP_EASE = new HashMap<>();
	private static final Fx.Smooth[] BAR_EASE = new Fx.Smooth[BARS];
	private static final Fx.Smooth TOTAL_EASE = new Fx.Smooth(), HOUR_EASE = new Fx.Smooth(), DOUBLE_EASE = new Fx.Smooth(), CAP_EASE = new Fx.Smooth();
	static {
		for (int i = 0; i < BARS; i++) BAR_EASE[i] = new Fx.Smooth();
	}
	/** The catches per minute of the last twenty minutes (newest last) and the highest of them. */
	private static final int[] PER = new int[BARS];
	private static int perMax = 1;
	private static List<Line> lines = List.of();
	private static int more, rowsLimit = -1;
	private static long rowsAt;
	private static boolean rowsAll;
	private static String moreText = "", sinceText = "";
	/** The rod in the header, made at the first draw (never in a static initializer: the items are not there yet). */
	private static ItemStack rod;
	// texts kept with the number they show: made again only when it changes
	private static int totalN = Integer.MIN_VALUE, hourN = Integer.MIN_VALUE, doubleN = Integer.MIN_VALUE, streakN = Integer.MIN_VALUE, capW, goldenW, streakW;
	private static String totalText = "", hourText = "", doubleText = "", streakText = "", capText = "", goldenText = "";
	private static long capKey = Long.MIN_VALUE, goldenKey = Long.MIN_VALUE;

	/** The lines (sorted by count), the "+ N more" and the per-minute bars: once a second, and right after a catch. */
	private static void build(Stats s, GlassConfig cfg, long now) {
		rowsAt = now;
		rowsAll = cfg.fishingTrackerTotal;
		rowsLimit = cfg.fishingTrackerRows;
		List<Map.Entry<String, Integer>> top = new ArrayList<>(s.counts.entrySet());
		top.sort((x1, x2) -> x2.getValue() - x1.getValue());
		int rows = Math.max(0, Math.min(cfg.fishingTrackerRows, top.size()));
		List<Line> out = new ArrayList<>(rows);
		for (int i = 0; i < rows; i++) {
			Map.Entry<String, Integer> e = top.get(i);
			Fx.Smooth[] ease = EASE.computeIfAbsent(e.getKey(), k -> new Fx.Smooth[] {new Fx.Smooth(), new Fx.Smooth()});
			out.add(new Line(e.getKey(), e.getValue(), COLORS.getOrDefault(e.getKey(), 0xE4EAF4), e.getValue() / (float) Math.max(1, s.total), ease));
		}
		lines = out;
		more = top.size() - rows;
		moreText = more > 0 ? "+ " + more + " more" : "";
		java.util.Arrays.fill(PER, 0);
		for (long t : HISTORY) {
			int ago = (int) ((now - t) / 60_000L);
			if (ago < BARS) PER[BARS - 1 - ago]++;
		}
		int max = 1;
		for (int v : PER) max = Math.max(max, v);
		perMax = max;
		sinceText = String.valueOf(sinceRare);
	}

	private static String mmss(long secs) {
		long s = secs % 60;
		return secs / 60 + (s < 10 ? ":0" : ":") + s;
	}

	/**
	 * The fishing card: a header with the rod, three tiles (catches, per hour, double hooks with a ring), the catches per minute of the last
	 * twenty minutes as bars, the creatures with share bars (the one just caught lights up), and the state around you - since rare, the
	 * cap with its clock, the totem and the rare creatures with their health. Numbers count up, bars grow.
	 */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.fishingTracker || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		Stats s = cfg.fishingTrackerTotal ? all : session;
		boolean active = mc.player.fishing != null || now - lastCatch < 300_000;
		List<Near> near = NEARBY;
		if (!active || (session.total == 0 && near.isEmpty() && nearbyCount == 0 && totem == null)) return;
		Font font = mc.font;
		if (now - rowsAt > 1000 || rowsAll != cfg.fishingTrackerTotal || rowsLimit != cfg.fishingTrackerRows) build(s, cfg, now);
		List<Line> ls = lines;
		int rows = ls.size();
		int w = 176;
		boolean goldenRow = cfg.fishingGoldenTimer && goldenFrom > 0 && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON;
		int statusRows = 1 + (nearbyCount > 0 ? 1 : 0) + (totem != null ? 1 : 0) + near.size() + (goldenRow ? 1 : 0);
		int h = 18 + 28 + 18 + rows * 11 + (more > 0 ? 9 : 0) + 4 + statusRows * 11 + 4;
		int x = 6, y = Math.round(g.guiHeight() * 0.30f);
		HudLayout.begin(g, "fishing", x, y, w, h);
		try {
			int accent = cfg.accent & 0xFFFFFF;
			float pulse = Fx.light() ? Math.max(0f, 1f - (now - lastCatch) / 900f) : 0f; // a catch makes the card breathe for a moment
			GlassKit.pane(g, x, y, w, h, Math.max(4, cfg.cornerRadius));
			if (pulse > 0) Glass.outline(g, x, y, w, h, Math.max(4, cfg.cornerRadius), Glass.argb((int) (0xA0 * pulse), 0x7FD7FF));
			// header: rod, title, mode
			if (rod == null) rod = new ItemStack(Items.FISHING_ROD); // once (1.56.29: a new one every frame)
			g.pose().pushMatrix();
			g.pose().translate(x + 5, y + 3);
			g.pose().scale(0.75f, 0.75f);
			g.item(rod, 0, 0);
			g.pose().popMatrix();
			Glass.text(g, font, "Fishing", x + 19, y + 5, 0xFF9BE3FF);
			// the streak: catches in a row, hotter as it grows; it bounces when it rises
			int st = now - lastCatch < 45_000 ? streak : 0;
			if (st >= 3) {
				if (st != streakN) {
					streakN = st;
					streakText = "×" + st;
					streakW = font.width(streakText);
				}
				int heat = st >= 50 ? 0xFF4A4A : st >= 25 ? 0xFF8A2E : st >= 10 ? 0xFFC94A : 0xFFFFFF;
				int sx = x + 19 + font.width("Fishing") + 6;
				float bounce = Math.max(0f, 1f - (now - streakAt) / 400f);
				Fx.sprite(g, Fx.GLOW, sx + streakW / 2f + 3, y + 9, 26 + 10 * bounce, heat, 0.35f + 0.25f * bounce);
				g.pose().pushMatrix();
				g.pose().translate(sx + 3, y + 5);
				g.pose().scale(1f + 0.25f * bounce, 1f + 0.25f * bounce);
				g.text(font, streakText, 0, 0, 0xFF000000 | heat, true);
				g.pose().popMatrix();
			}
			String mode = cfg.fishingTrackerTotal ? "all time" : "session";
			int mw = font.width(mode) + 8;
			Glass.round(g, x + w - 5 - mw, y + 4, mw, 10, 5, cfg.fishingTrackerTotal ? 0x50FF7AD9 : 0x506BE68A);
			Glass.text(g, font, mode, x + w - 1 - mw, y + 5, cfg.fishingTrackerTotal ? 0xFFFFB0E8 : 0xFFB6F5C4);
			// three tiles
			int ty = y + 18, tw = (w - 12 - 8) / 3;
			double hours = s.activeMs / 3_600_000.0;
			float perHour = hours > 0.008 ? (float) (s.total / hours) : 0f;
			float dhRate = s.total - s.doubleHooks > 0 ? (float) s.doubleHooks / (s.total - s.doubleHooks) : 0f;
			for (int i = 0; i < 3; i++) {
				int tx = x + 6 + i * (tw + 4);
				Glass.round(g, tx, ty, tw, 25, 5, 0x30FFFFFF, 0x14FFFFFF);
				Glass.textScaled(g, font, TILE_LABELS[i], tx + 4, ty + 3, 0.7f, 0xFFA9B4C6);
				String v;
				int col;
				if (i == 0) {
					int n = Math.round(TOTAL_EASE.to(s.total, 8f));
					if (n != totalN) {
						totalN = n;
						totalText = String.format(Locale.ROOT, "%,d", n);
					}
					v = totalText;
					col = 0xFFFFFFFF;
				} else if (i == 1) {
					if (perHour > 0) {
						int n = Math.round(HOUR_EASE.to(perHour, 3f));
						if (n != hourN) {
							hourN = n;
							hourText = String.format(Locale.ROOT, "%,d", n);
						}
						v = hourText;
					} else v = "-";
					col = 0xFFFFC94A;
				} else {
					float r = DOUBLE_EASE.to(dhRate, 4f);
					int n = Math.round(r * 100);
					if (n != doubleN) {
						doubleN = n;
						doubleText = n + "%";
					}
					v = doubleText;
					col = 0xFF76D8FF;
					// a small ring: the share of catches that were double hooks
					float cx2 = tx + tw - 9, cy2 = ty + 15;
					Fx.arc(g, cx2, cy2, 5.5f, 2f, 0, 360, 0x30FFFFFF);
					Fx.arc(g, cx2, cy2, 5.5f, 2f, 0, Math.min(360f, r * 360f), 0xFF76D8FF);
				}
				float bump = i == 0 ? pulse : 0f;
				g.pose().pushMatrix();
				g.pose().translate(tx + 4, ty + 12);
				g.pose().scale(1f + 0.15f * bump, 1f + 0.15f * bump);
				g.text(font, v, 0, 0, col, true);
				g.pose().popMatrix();
			}
			// catches per minute, the last twenty minutes, newest on the right: all bars as one element (1.56.29: 40 single fills)
			int by = ty + 30, bh = 12, bw = (w - 12) / BARS;
			Glass.begin();
			try {
				for (int i = 0; i < BARS; i++) {
					float hgt = BAR_EASE[i].to(PER[i] / (float) perMax, 6f) * bh;
					int bx = x + 6 + i * bw;
					Glass.rect(g, bx, by + bh - 1, bx + bw - 1, by + bh, 0x20FFFFFF);
					if (hgt >= 0.5f) {
						int c1 = Glass.lerp(0x4FC3F7, 0x9BE3FF, i / (float) BARS);
						if (i == BARS - 1) c1 = Glass.lerp(c1, 0xFFFFFF, pulse);
						Glass.grad(g, bx, Math.round(by + bh - hgt), bx + bw - 1, by + bh, 0xE0000000 | c1, 0x60000000 | c1);
					}
				}
			} finally {
				Glass.end(g);
			}
			// the creatures: first all their bars as one element, then the words
			int ry0 = by + bh + 6, rw = w - 12;
			Glass.begin();
			try {
				int ry = ry0;
				for (Line l : ls) {
					float sw = l.shareEase.to(l.share, 5f);
					Glass.round(g, x + 6, ry - 1, Math.max(4, Math.round(rw * sw)), 10, 3, Glass.argb(0x38, l.color));
					float flash = l.name.equals(lastName) ? Math.max(0f, 1f - (now - lastNameAt) / 1500f) : 0f;
					if (flash > 0) Glass.round(g, x + 6, ry - 1, rw, 10, 3, Glass.argb((int) (0x70 * flash), 0xFFFFFF));
					Glass.rect(g, x + 9, ry + 3, x + 12, ry + 6, 0xFF000000 | l.color);
					ry += 11;
				}
			} finally {
				Glass.end(g);
			}
			int ry = ry0;
			for (Line l : ls) {
				g.text(font, l.name, x + 15, ry + 1, l.nameColor, true);
				int n = Math.round(l.countEase.to(l.count, 8f));
				if (n != l.shownN) {
					l.shownN = n;
					l.right = n + l.pct;
					l.rightW = font.width(l.right);
				}
				g.text(font, l.right, x + w - 8 - l.rightW, ry + 1, 0xFFE4EAF4, true);
				ry += 11;
			}
			if (more > 0) {
				Glass.textScaled(g, font, moreText, x + 15, ry, 0.7f, 0xFF8A94A6);
				ry += 9;
			}
			g.fill(x + 6, ry + 1, x + w - 6, ry + 2, Glass.argb(0x40, accent));
			ry += 5;
			// around you
			int sr = sinceRare;
			int srCol = sr < 60 ? 0xFF6BE68A : sr < 160 ? 0xFFFFC94A : 0xFFFF6A5C;
			g.text(font, "Since rare", x + 6, ry, 0xFFC9D3E3, true);
			String srs = sinceText;
			g.text(font, srs, x + w - 6 - font.width(srs), ry, srCol, true);
			ry += 11;
			if (nearbyCount > 0) {
				long sec = (now - nearbySince) / 1000;
				float fill = Math.min(1f, nearbyCount / (float) Math.max(1, cfg.fishingCap));
				int cc = fill >= 1f || sec >= 300 ? 0xFF5555 : fill > 0.7f || sec >= 240 ? 0xFFB454 : 0x6BE68A;
				g.text(font, "Nearby", x + 6, ry, 0xFFC9D3E3, true);
				int barX = x + 46, barW = w - 46 - 50;
				Glass.round(g, barX, ry + 2, barW, 5, 2, 0x30FFFFFF);
				Glass.round(g, barX, ry + 2, Math.max(3, Math.round(barW * CAP_EASE.to(fill, 6f))), 5, 2, 0xFF000000 | cc);
				long key = (sec << 32) | ((long) (nearbyCount & 0xFFFF) << 16) | (cfg.fishingCap & 0xFFFF);
				if (key != capKey) {
					capKey = key;
					capText = nearbyCount + "/" + cfg.fishingCap + " " + mmss(sec);
					capW = font.width(capText);
				}
				g.text(font, capText, x + w - 6 - capW, ry, 0xFF000000 | cc, true);
				ry += 11;
			}
			if (totem != null) {
				float blink = totemLow ? 0.6f + 0.4f * (float) Math.sin(now / 150.0) : 1f;
				g.text(font, "Totem", x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, totem, x + w - 6 - font.width(totem), ry, Glass.mulAlpha(totemLow ? 0xFFFF6A5C : 0xFFC792EA, blink), true);
				ry += 11;
			}
			for (Near n : near) {
				float glowA = Fx.full() ? 0.55f + 0.45f * (float) Math.sin(now / 220.0) : 0.8f;
				g.fill(x + 7, ry + 2, x + 10, ry + 6, Glass.mulAlpha(0xFFFF7AD9, glowA));
				g.text(font, n.name(), x + 13, ry, 0xFFFF7AD9, true);
				// "500k/1.2M❤": a bar that drains with its health
				float frac = n.frac();
				if (frac >= 0) {
					int barX = x + 13 + n.nameW() + 5, barW = x + w - 8 - n.hpW() - 4 - barX;
					if (barW > 12) {
						Glass.round(g, barX, ry + 2, barW, 5, 2, 0x30FFFFFF);
						int hc = frac > 0.5f ? 0x6BE68A : frac > 0.2f ? 0xFFC94A : 0xFF5555;
						Fx.Smooth ease = HP_EASE.computeIfAbsent(n.name(), k -> new Fx.Smooth());
						Glass.round(g, barX, ry + 2, Math.max(2, Math.round(barW * ease.to(frac, 8f))), 5, 2, 0xFF000000 | hc);
					}
				}
				g.text(font, n.hp(), x + w - 6 - n.hpW(), ry, 0xFFFF6A5C, true);
				ry += 11;
			}
			if (goldenRow) {
				long since = (now - goldenFrom) / 1000;
				if (since != goldenKey) {
					goldenKey = since;
					goldenText = mmss(since);
					goldenW = font.width(goldenText);
				}
				g.text(font, "Golden fish", x + 6, ry, 0xFFC9D3E3, true);
				g.text(font, goldenText, x + w - 6 - goldenW, ry, 0xFFFFC94A, true);
				ry += 11;
			}
		} finally {
			HudLayout.end(g);
		}
	}

	/** In the world: the lootshare range around rare creatures (green while you are inside it), and the reach of a Totem of Corruption. */
	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		float pulse = Fx.full() ? 0.6f + 0.4f * (float) Math.sin(now / 300.0) : 0.85f;
		if (cfg.fishingLootshareRing) {
			for (Ring r : RARE_AT) {
				Entity e = r.e();
				if (dev.skyglass.world.EspLive.gone(e)) continue; // dead: its ring goes this frame
				Vec3 at = new Vec3(e.getX(), e.getY() + r.dy(), e.getZ());
				boolean inside = mc.player.position().distanceTo(at) <= 30;
				int c = inside ? 0x6BE68A : 0xFF5555;
				int a = (int) (0xC0 * pulse);
				net.minecraft.gizmos.Gizmos.circle(at.add(0, 0.05, 0), 30f, net.minecraft.gizmos.GizmoStyle.stroke((a << 24) | c, 2.5f)).setAlwaysOnTop();
			}
		}
		Entity t = totemTag;
		if (cfg.fishingTotemRing && t != null && !dev.skyglass.world.EspLive.gone(t)) {
			int c = totemLow ? 0xFF5555 : 0xC792EA;
			Vec3 at = new Vec3(t.getX(), t.getY() - 1.5 + 0.05, t.getZ());
			net.minecraft.gizmos.Gizmos.circle(at, 16f, net.minecraft.gizmos.GizmoStyle.strokeAndFill(0xD0000000 | c, 2.5f, ((int) (0x18 * pulse) << 24) | c)).setAlwaysOnTop();
		}
	}
}
