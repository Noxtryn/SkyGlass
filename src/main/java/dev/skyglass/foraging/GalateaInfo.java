package dev.skyglass.foraging;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.board.TabInfo;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Titles;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What helps on Galatea besides the trees (1.54.6) - all of it only shown, nothing done for you:
 * <ul>
 * <li><b>Weather</b> - Moonglade's Moonfall comes every hour from :35 to :55 (UTC; +10 Foraging Fortune), every third one is a
 * Thunderstorm (02:35, 05:35 … UTC; +25 Foraging Fortune, +10% Whispers): a row on the Foraging card shortly before and while it lasts,
 * and a title when it starts while you are on Galatea.</li>
 * <li><b>Honeyhives</b> - a hive you looted ("You stick your hand into the honeyhive …") refills after an hour: over it, through walls,
 * how long it still takes, green "ready" when it is full again (a Queen Bee refills it at once). Kept between starts.</li>
 * <li><b>Helix trees</b> - cut the beige blocks first (Stripped Birch Wood), then the red ones (Stripped Mangrove Wood): the wrong order
 * gives half the logs. Near a Helix tree the blocks to cut now get a box.</li>
 * <li><b>Ruby Veilshroom</b> - one you picked grows back after 50-55 seconds: a countdown where it stood.</li>
 * <li><b>Huntraps</b> - the tab list's "Full Traps": a title when a trap caught something, and which ones are full on the card.</li>
 * <li><b>Starlyn contests</b> - the bracket you reached (Agatha's, Miria's) as a moment.</li>
 * </ul>
 * The facts (times, orders) are the Hypixel wiki's, the game's lines the SkyHanni-REPO's (MIT).
 */
public final class GalateaInfo {
	private GalateaInfo() {
	}

	private static final Pattern BRACKET = Pattern.compile("^\\[NPC\\] (.+?): You reached the (\\w+) Bracket in my contest!$");
	private static final Pattern POINTS = Pattern.compile("^\\[NPC\\] (.+?): You earned a total of ([\\d,]+) points!");
	private static final Pattern TRAP = Pattern.compile("#(\\d)");
	private static final Pattern LOTTERY = Pattern.compile("^Gain \\+(\\d+) (Fig Fortune|Helix Fortune|Mangrove Fortune|Sweep)\\.$");
	private static final Pattern STACKS = Pattern.compile("(\\d+) Stacks?");
	private static final long HIVE_MS = 60 * 60_000L, VEIL_MS = 55_000L, SKYBLOCK_DAY = 20 * 60_000L;
	/** The Heart of the Forest's lottery buff of this SkyBlock day, and when it came. */
	private static String lottery = "";
	private static long lotteryAt;
	/** The beacons' stacks at the last look (tab list: "Moonglade Beacon: 2 Stacks"). */
	private static final Map<String, Integer> BEACONS = new HashMap<>();
	/** Hives already announced as ready (until they are looted again). */
	private static final Set<String> READY_SHOWN = new java.util.HashSet<>();

	private static int ticks;
	private static long lastWeatherTitle;
	/** The hive you clicked last (the loot line names none) and when. */
	private static BlockPos pendingHive;
	private static long pendingAt;
	/** Ruby Veilshrooms seen at the last look, and the spots of picked ones with when they grow back. */
	private static Set<BlockPos> veils = Set.of();
	private static final Map<BlockPos, Long> REGROW = new HashMap<>();
	/** Helix: the blocks to cut now, and whether they are the first (beige) ones. */
	private static List<BlockPos> helix = List.of();
	private static boolean helixFirst;
	/** The traps the tab list calls full. */
	private static Set<String> fullTraps = new LinkedHashSet<>();
	private static boolean trapsKnown;
	private static String trapsRow = "";

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(GalateaInfo::tick);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player) {
				BlockState s = level.getBlockState(hit.getBlockPos());
				if (s.is(Blocks.BEE_NEST) || s.is(Blocks.BEEHIVE)) {
					pendingHive = hit.getBlockPos().immutable();
					pendingAt = System.currentTimeMillis();
				}
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean galatea() {
		Island is = BoardReader.island();
		return is == Island.GALATEA || is == Island.TORRHUS;
	}

	// ------------------------------------------------------------------------------------------------ chat

	/** A chat line (colours taken out). */
	static void onChat(String s) {
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (cfg.hiveTimers && pendingHive != null && now - pendingAt < 4000) {
			if (s.equals("You stick your hand into the honeyhive and feel around...")) {
				cfg.honeyhives.put(key(pendingHive), now);
				READY_SHOWN.remove(key(pendingHive));
				GlassConfig.save();
			} else if (s.equals("QUEEN BEE! The Honeyhive instantly refilled with loot!")) {
				cfg.honeyhives.remove(key(pendingHive));
				GlassConfig.save();
			}
		}
		Matcher lt = LOTTERY.matcher(s);
		if (lt.matches()) { // the Heart of the Forest's lottery: one buff for this SkyBlock day
			lottery = "+" + lt.group(1) + " " + lt.group(2);
			lotteryAt = now;
		}
		if (!cfg.foragingMoments) return;
		Matcher b = BRACKET.matcher(s);
		if (b.find()) {
			String bracket = b.group(2).toUpperCase(Locale.ROOT);
			LuckShow.flash(bracket + " BRACKET", b.group(1) + "'s contest", bracketColor(bracket));
			return;
		}
		Matcher p = POINTS.matcher(s);
		if (p.find()) LuckShow.pop("+" + p.group(2) + " contest points", 0xFFC93C, null);
	}

	/** The colour of a contest bracket ("GOLD"); bronze for anything else. */
	static int bracketColor(String upper) {
		return switch (upper) {
			case "DIAMOND" -> 0x55FFFF;
			case "PLATINUM" -> 0x8FE3D6;
			case "GOLD" -> 0xFFC93C;
			case "SILVER" -> 0xDDE3EC;
			default -> 0xE08A50;
		};
	}

	private static String key(BlockPos p) {
		return p.getX() + "," + p.getY() + "," + p.getZ();
	}

	private static BlockPos pos(String k) {
		String[] a = k.split(",");
		try {
			return a.length == 3 ? new BlockPos(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])) : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	// ------------------------------------------------------------------------------------------------ the tick

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) return;
		GlassConfig cfg = GlassConfig.get();
		if (!galatea()) {
			helix = List.of();
			veils = Set.of();
			REGROW.clear();
			trapsKnown = false;
			return;
		}
		ticks++;
		long now = System.currentTimeMillis();
		if (cfg.weatherTimer && ticks % 20 == 0) weatherTitle(now);
		if (ticks % 20 == 0) {
			traps(cfg);
			beacons(cfg);
			readyHives(cfg, now);
			unlooted(cfg, now);
		}
		if (cfg.helixOrder && ticks % 10 == 0) helix(mc);
		if (cfg.veilshroomTimer && ticks % 20 == 0) veils(mc, now);
		if (ticks % 1200 == 0) cfg.honeyhives.values().removeIf(t -> now - t > 3 * HIVE_MS); // long refilled: forgotten
	}

	// ------------------------------------------------------------------------------------------------ weather (UTC)

	/** Minutes until the next Moonfall starts and whether that one is a Thunderstorm; or minutes left of the one going on (negative). */
	private static int[] weather() {
		ZonedDateTime t = ZonedDateTime.now(ZoneOffset.UTC);
		int m = t.getMinute(), h = t.getHour();
		if (m >= 35 && m < 55) return new int[] {-(55 - m), h % 3 == 2 ? 1 : 0}; // going on
		int until = m < 35 ? 35 - m : 60 - m + 35;
		int startHour = m < 35 ? h : (h + 1) % 24;
		return new int[] {until, startHour % 3 == 2 ? 1 : 0};
	}

	/** The row for the Foraging card (shortly before and while it lasts), or "". */
	static String weatherRow() {
		if (!GlassConfig.get().weatherTimer || BoardReader.island() != Island.GALATEA) return "";
		int[] w = weather();
		String name = w[1] == 1 ? "Thunderstorm" : "Moonfall";
		if (w[0] < 0) return name + " · " + -w[0] + " min left";
		return w[0] <= 15 ? name + " in " + w[0] + " min" : "";
	}

	private static void weatherTitle(long now) {
		if (BoardReader.island() != Island.GALATEA || now - lastWeatherTitle < 30 * 60_000L) return;
		ZonedDateTime t = ZonedDateTime.now(ZoneOffset.UTC);
		if (t.getMinute() != 35) return; // the minute it starts
		lastWeatherTitle = now;
		if (t.getHour() % 3 == 2) Titles.show("THUNDERSTORM", "+25 Foraging Fortune, +10% Whispers for 20 min", 0x7FB8FF);
		else Titles.show("MOONFALL", "+10 Foraging Fortune for 20 min", 0xC9B6FF);
	}

	// ------------------------------------------------------------------------------------------------ huntraps

	private static void traps(GlassConfig cfg) {
		TabInfo tab = BoardReader.tab();
		String v = tab == null ? null : tab.kv.get("full traps"); // read without "touching": the board still shows the line
		Set<String> now = new LinkedHashSet<>();
		if (v != null) {
			Matcher m = TRAP.matcher(v);
			while (m.find()) now.add(m.group(1));
		}
		// a trap that became full since the last look (not the ones that were full already when you came)
		if (cfg.huntrapAlert && trapsKnown) for (String n : now) if (!fullTraps.contains(n)) Titles.show("HUNTRAP #" + n, "caught something", 0x6BE68A);
		trapsKnown = v != null;
		fullTraps = now;
		trapsRow = now.isEmpty() ? "" : "#" + String.join(", #", now);
	}

	/** "#1, #3" when traps are full, else "". */
	static String trapsRow() {
		return GlassConfig.get().huntrapAlert ? trapsRow : "";
	}

	// ------------------------------------------------------------------------------------------------ beacons, lottery, ready hives

	/** A beacon that runs out of stacks (tab list "Moonglade Beacon: N Stacks"): a title, so you tune it again. */
	private static void beacons(GlassConfig cfg) {
		TabInfo tab = BoardReader.tab();
		if (tab == null) return;
		for (Map.Entry<String, String> e : tab.kv.entrySet()) {
			if (!e.getKey().endsWith(" beacon")) continue;
			Matcher m = STACKS.matcher(e.getValue());
			if (!m.find()) continue;
			int n = Integer.parseInt(m.group(1));
			Integer before = BEACONS.put(e.getKey(), n);
			if (cfg.beaconAlert && before != null && before > 0 && n == 0) {
				String name = Character.toUpperCase(e.getKey().charAt(0)) + e.getKey().substring(1);
				Titles.show("BEACON EMPTY", name + " has no stacks - tune it again", 0xFFD60A);
			}
		}
	}

	/** The lottery buff of this SkyBlock day ("+50 Fig Fortune"), or "" when there is none (any more). */
	static String lottery() {
		return !lottery.isEmpty() && System.currentTimeMillis() - lotteryAt < SKYBLOCK_DAY ? lottery : "";
	}

	/** A looted hive that is full again: a title once (on Galatea). */
	private static void readyHives(GlassConfig cfg, long now) {
		if (!cfg.hiveTimers) return;
		int fresh = 0;
		for (Map.Entry<String, Long> e : cfg.honeyhives.entrySet())
			if (now - e.getValue() >= HIVE_MS && READY_SHOWN.add(e.getKey())) fresh++;
		if (fresh > 0) Titles.show("HONEYHIVE READY", (fresh == 1 ? "a hive" : fresh + " hives") + " full again - /sg hives shows the way", 0xFFC94A);
	}

	/** The looted hive (its timer's key) at a hive spot of the island data, or null. */
	private static String lootedAt(GlassConfig cfg, BlockPos spot) {
		for (String k : cfg.honeyhives.keySet()) {
			BlockPos p = pos(k);
			if (p != null && p.distSqr(spot) <= 8 * 8) return k;
		}
		return null;
	}

	/** The hives of Torrhus you have not looted in the last hour (worked out once a second, drawn every frame). */
	private static List<BlockPos> unlooted = List.of();

	private static void unlooted(GlassConfig cfg, long now) {
		if (!cfg.hiveTimers || BoardReader.island() != Island.TORRHUS) {
			unlooted = List.of();
			return;
		}
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos spot : ForagingSpots.hives()) {
			String k = lootedAt(cfg, spot);
			if (k == null) out.add(spot); // a looted one draws its own countdown
		}
		unlooted = out;
	}

	/**
	 * {@code /sg hives}: the navigator's path to the nearest honeyhive you can loot - in Torrhus Canyon every hive is known (the
	 * SkyHanni-REPO's island data), so also the ones you never looted; elsewhere the looted ones that are full again. What to say back.
	 */
	public static String routeToHive() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "Not in a world.";
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		List<BlockPos> ready = new ArrayList<>();
		Set<String> covered = new java.util.HashSet<>();
		long soonest = Long.MAX_VALUE;
		if (BoardReader.island() == Island.TORRHUS) {
			for (BlockPos spot : ForagingSpots.hives()) {
				String k = lootedAt(cfg, spot);
				if (k != null) {
					covered.add(k);
					long left = cfg.honeyhives.get(k) + HIVE_MS - now;
					if (left > 0) {
						soonest = Math.min(soonest, left);
						continue;
					}
				}
				ready.add(spot);
			}
		}
		for (Map.Entry<String, Long> e : cfg.honeyhives.entrySet()) { // looted hives the data does not know
			if (covered.contains(e.getKey())) continue;
			BlockPos p = pos(e.getKey());
			if (p == null) continue;
			long left = e.getValue() + HIVE_MS - now;
			if (left > 0) soonest = Math.min(soonest, left);
			else ready.add(p);
		}
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : ready) {
			double d = mc.player.blockPosition().distSqr(p);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		if (best == null) {
			if (soonest != Long.MAX_VALUE) return "No honeyhive is ready yet - the next one in " + Math.max(1, (soonest + 59_999) / 60_000) + " min.";
			return BoardReader.island() == Island.TORRHUS ? "No honeyhive known." : "The honeyhives are in Torrhus Canyon - /sg hives there shows every one.";
		}
		dev.skyglass.nav.Navigator.go(new dev.skyglass.nav.Navigator.Target("Honeyhive", Vec3.atCenterOf(best), 0xFFC94A, 2.5, false));
		return "Showing the way to the nearest honeyhive you can loot (" + ready.size() + " ready).";
	}

	// ------------------------------------------------------------------------------------------------ helix and veilshrooms

	private static void helix(Minecraft mc) {
		boolean near = false;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(24), x -> x instanceof ArmorStand && x.hasCustomName())) {
			if (dev.skyglass.world.NameCache.plain(e).strip().startsWith("HELIX TREE")) {
				near = true;
				break;
			}
		}
		if (!near) {
			helix = List.of();
			return;
		}
		List<BlockPos> first = new ArrayList<>(), second = new ArrayList<>();
		dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 12, 12, 16, s -> s.is(Blocks.STRIPPED_BIRCH_WOOD) || s.is(Blocks.STRIPPED_MANGROVE_WOOD),
				(p, s) -> (s.is(Blocks.STRIPPED_BIRCH_WOOD) ? first : second).add(p), 300);
		helixFirst = !first.isEmpty();
		helix = helixFirst ? first : second;
	}

	private static void veils(Minecraft mc, long now) {
		Set<BlockPos> seen = new java.util.HashSet<>();
		dev.skyglass.world.BlockScan.around(mc.level, mc.player.blockPosition(), 48, 16, 24, s -> s.is(Blocks.CRIMSON_FUNGUS), (p, s) -> seen.add(p), 300);
		for (BlockPos p : veils) {
			if (seen.contains(p)) continue;
			if (mc.level.isLoaded(p) && mc.level.getBlockState(p).is(Blocks.CRIMSON_FUNGUS)) seen.add(p); // only out of the look's reach
			else if (mc.level.isLoaded(p)) REGROW.putIfAbsent(p, now + VEIL_MS); // picked
		}
		REGROW.entrySet().removeIf(e -> seen.contains(e.getKey()) || now > e.getValue() + 15_000); // back (or long overdue)
		veils = seen;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	public static void emit() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || !galatea()) return;
		GlassConfig cfg = GlassConfig.get();
		float w = Math.max(1, Math.min(12, cfg.espLineWidth));
		Vec3 me = mc.player.position();
		long now = System.currentTimeMillis();
		// the honeyhives you looted: how long they still take, through walls
		if (cfg.hiveTimers) {
			for (Map.Entry<String, Long> e : cfg.honeyhives.entrySet()) {
				BlockPos p = pos(e.getKey());
				if (p == null || Vec3.atCenterOf(p).distanceToSqr(me) > 64 * 64) continue;
				long left = e.getValue() + HIVE_MS - now;
				boolean ready = left <= 0;
				int c = ready ? 0x6BE68A : 0xC9B27A;
				if (ready) Gizmos.cuboid(new AABB(p).deflate(0.02), GizmoStyle.strokeAndFill(0xFF000000 | c, w, 0x40000000 | c)).setAlwaysOnTop();
				String text = ready ? "Honeyhive ready" : "Honeyhive " + Math.max(1, (left + 59_999) / 60_000) + " min";
				Gizmos.billboardText(text, Vec3.atCenterOf(p).add(0, 1, 0), TextGizmo.Style.forColorAndCentered(0xFF000000 | c).withScale(0.5f)).setAlwaysOnTop();
			}
			for (BlockPos p : unlooted) { // Torrhus' hives you have not looted: where they are
				Vec3 at = Vec3.atBottomCenterOf(p).add(0, 2.2, 0);
				if (at.distanceToSqr(me) > 96 * 96) continue;
				Gizmos.billboardText("Honeyhive", at, TextGizmo.Style.forColorAndCentered(0xFFFFC94A).withScale(0.5f)).setAlwaysOnTop();
			}
		}
		ForagingSpots.emit(mc, me); // protected trees, the hideout route
		// Helix: the blocks to cut now
		if (cfg.helixOrder) {
			int c = helixFirst ? 0x6BE68A : 0xFF9F0A;
			for (BlockPos p : helix) {
				BlockState s = level.getBlockState(p);
				if (!(s.is(Blocks.STRIPPED_BIRCH_WOOD) || s.is(Blocks.STRIPPED_MANGROVE_WOOD))) continue; // cut: gone this frame
				Gizmos.cuboid(new AABB(p).deflate(0.02), GizmoStyle.stroke(0xFF000000 | c, w)).setAlwaysOnTop();
			}
		}
		// picked veilshrooms: when they grow back
		if (cfg.veilshroomTimer) {
			for (Map.Entry<BlockPos, Long> e : REGROW.entrySet()) {
				long left = Math.max(0, e.getValue() - now);
				String text = left > 0 ? "Veilshroom " + (left + 999) / 1000 + "s" : "Veilshroom soon";
				Gizmos.billboardText(text, Vec3.atCenterOf(e.getKey()).add(0, 0.6, 0), TextGizmo.Style.forColorAndCentered(0xFFB45CFF).withScale(0.45f)).setAlwaysOnTop();
			}
		}
	}

	/** Shown at all: used by the Foraging card to know whether it has something to say. */
	static boolean any() {
		return !weatherRow().isEmpty() || !trapsRow().isEmpty() || readyHives() > 0 || !lottery().isEmpty();
	}

	static int readyHives() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.hiveTimers) return 0;
		long now = System.currentTimeMillis();
		int n = 0;
		for (long t : cfg.honeyhives.values()) if (now - t >= HIVE_MS) n++;
		return n;
	}
}
