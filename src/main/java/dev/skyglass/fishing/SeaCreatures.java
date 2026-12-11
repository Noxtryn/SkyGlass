package dev.skyglass.fishing;

import com.google.gson.Gson;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * Sea creatures: a card that counts what you catch - per creature with its share, in total and per hour, with the double hooks - for the
 * session or for all time, and under it the rare creatures that are near you right now with their health. Those glow as well.
 * <p>
 * 1.56.29: the numbers are written at most every 30 seconds and when the game closes, not on every catch inside the chat packet.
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
	/** A rare creature near you: its name, its health as Hypixel writes it and as a share (read in the tick). */
	private record Near(String name, String hp, float frac) {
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
		cardAt = 0; // the card shows the catch at once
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
			for (Entity e : tags) {
				String tag = dev.skyglass.world.NameCache.plain(e);
				if (!tag.contains("❤")) continue;
				for (String r : RARE) {
					if (!tag.contains(r)) continue;
					String hp = tag.substring(tag.indexOf(r) + r.length()).trim();
					near.add(new Near(r, hp, hpFraction(hp))); // its health read here, not every frame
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

	/** The minutes the little chart goes back. */
	private static final int BARS = 20;
	private static Widget card;
	private static long cardAt;

	private static String mmss(long secs) {
		long s = secs % 60;
		return secs / 60 + (s < 10 ? ":0" : ":") + s;
	}

	private static String grouped(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/**
	 * The fishing card (6.12.2026: one of the common cards, so it has both themes): your catches with the streak, how many an hour and how many
	 * were double hooks, the catches per minute of the last twenty minutes as a small chart, the creatures - each tinted as far as it is of all
	 * catches, the one just caught lights up -, and the state around you: since rare, the cap with its clock, the totem and the rare creatures
	 * with their health. 7.12.2026: in the scoreboard's look.
	 */
	private static Widget build(Stats s, GlassConfig cfg, long now, List<Near> near) {
		Widget w = Widget.of("fishing", Signs.FISH, Hues.FISHING, "Fishing", 176).flash(lastCatch, 0x7FD7FF);
		int st = now - lastCatch < 45_000 ? streak : 0; // catches in a row, hotter as it grows
		if (st >= 3) w.trailing("×" + st, 0xFF000000 | (st >= 50 ? 0xFF4A4A : st >= 25 ? 0xFF8A2E : st >= 10 ? 0xFFC94A : 0xFFFFFF));
		if (s.total > 0) {
			double hours = s.activeMs / 3_600_000.0;
			int twice = s.total - s.doubleHooks > 0 ? Math.round(100f * s.doubleHooks / (s.total - s.doubleHooks)) : 0;
			w.hero(grouped(s.total), cfg.fishingTrackerTotal ? "catches, all time" : "catches").heroColor(0xFF000000 | Bands.readable(Hues.FISHING));
			if (hours > 0.008) w.row(null, "Per hour", Ui.FIELD, grouped(Math.round(s.total / hours)), twice > 0 ? twice + "% double" : "", 0xFF000000 | Hues.GOOD).sign(Signs.UP, Hues.GOOD);
		}
		int[] per = new int[BARS];
		int max = 0;
		for (long t : HISTORY) {
			int ago = (int) ((now - t) / 60_000L);
			if (ago >= 0 && ago < BARS) max = Math.max(max, ++per[BARS - 1 - ago]);
		}
		if (max > 0) {
			float[] parts = new float[BARS];
			for (int i = 0; i < BARS; i++) parts[i] = per[i] / (float) max;
			w.graph(parts, Hues.FISHING);
		}
		List<Map.Entry<String, Integer>> top = new ArrayList<>(s.counts.entrySet());
		top.sort((a, b) -> b.getValue() - a.getValue());
		int rows = Math.max(0, Math.min(cfg.fishingTrackerRows, top.size()));
		for (Map.Entry<String, Integer> e : top.subList(0, rows)) {
			w.row(null, e.getKey(), 0xFF000000 | Glass.lighten(COLORS.getOrDefault(e.getKey(), 0xE4EAF4), 0.25f), grouped(e.getValue()),
					String.format(Locale.ROOT, "%.1f%%", 100f * e.getValue() / Math.max(1, s.total))).sign(Signs.FISH).share(e.getValue() / (double) Math.max(1, s.total));
			if (e.getKey().equals(lastName)) w.lit(lastNameAt);
		}
		if (top.size() > rows) w.row(null, "+ " + (top.size() - rows) + " more", Ui.SECONDARY, "", "");
		w.band(Signs.TARGET, "Around you", Hues.SKILL);
		w.row(null, "Since rare", Ui.FIELD, grouped(sinceRare), "", sinceRare < 60 ? 0xFF6BE68A : sinceRare < 160 ? 0xFFFFC94A : 0xFFFF6A5C).sign(Signs.HOURGLASS);
		if (nearbyCount > 0) {
			long sec = (now - nearbySince) / 1000;
			float fill = Math.min(1f, nearbyCount / (float) Math.max(1, cfg.fishingCap));
			w.bar(null, "Nearby", Ui.FIELD, nearbyCount + "/" + cfg.fishingCap, mmss(sec), fill, fill >= 1f || sec >= 300 ? 0xFF5555 : fill > 0.7f || sec >= 240 ? 0xFFB454 : 0x6BE68A)
					.sign(Signs.PEOPLE, fill >= 1f || sec >= 300 ? 0xFF5555 : fill > 0.7f || sec >= 240 ? 0xFFB454 : 0x6BE68A);
		}
		if (totem != null) w.row(null, "Totem", Ui.FIELD, totem, "", totemLow ? 0xFFFF6A5C : 0xFFC792EA).sign(Signs.FLAME);
		for (Near n : near) { // "500k/1.2M❤": a bar that drains with its health
			if (n.frac() < 0) w.row(null, n.name(), 0xFFFF7AD9, n.hp(), "");
			else w.bar(null, n.name(), 0xFFFF7AD9, n.hp(), "", n.frac(), n.frac() > 0.5f ? 0x6BE68A : n.frac() > 0.2f ? 0xFFC94A : 0xFF5555);
			w.sign(Signs.SKULL);
		}
		if (cfg.fishingGoldenTimer && goldenFrom > 0 && dev.skyglass.board.BoardReader.island() == dev.skyglass.board.Island.CRIMSON)
			w.row(null, "Golden fish", Ui.FIELD, mmss((now - goldenFrom) / 1000), "", 0xFFFFC94A).sign(Signs.STAR);
		return w;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.fishingTracker || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		boolean active = mc.player.fishing != null || now - lastCatch < 300_000;
		List<Near> near = NEARBY;
		if (!active || (session.total == 0 && near.isEmpty() && nearbyCount == 0 && totem == null)) return;
		if (card == null || now - cardAt >= 250) { // four times a second: the health of a rare creature is on it
			cardAt = now;
			card = build(cfg.fishingTrackerTotal ? all : session, cfg, now, near).layout(mc.font);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.30f));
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
