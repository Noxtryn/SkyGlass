package dev.skyglass.debug;
import java.lang.StackWalker.StackFrame;
import java.util.Collections;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.BufferedWriter;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.chat.Component;

/**
 * The debug session recorder ({@code /sg debug start | stop | mark <text>}): while it runs, everything the game sends and what SkyGlass
 * made of it goes into {@code config/skyglass/debug/session-<time>.log} - one event per line, each with its time and a short tag - so a
 * developer can see afterwards which feature did not react. Nothing is ever sent anywhere.
 * <p>
 * Off, every hook costs one check of {@link #on}. On, the hooks hand over cheap data to a queue; a writer thread formats and writes
 * (never the render or network thread). The file rolls to {@code -2}, {@code -3} ... at 40 MB; a line repeated within a second is counted
 * instead of written again.
 * <p>
 * The samplers (board, tab list, menus, the world around you, performance) are in {@link DebugProbe}.
 */
public final class DebugLog {
	private DebugLog() {
	}

	/** Whether a recording runs. The one check every hook makes. */
	public static volatile boolean on;

	// ------------------------------------------------------------------------------------------------ keys ---

	/** The glow chain of mixin/EntityMixin, in its order. */
	public static final String[] GLOW = new String[]{
		"glow.data.RarityGlow",
		"glow.combat.MobEsp",
		"glow.mining.MineshaftEsp",
		"glow.combat.Alerts",
		"glow.dungeon.DungeonEsp",
		"glow.foraging.Foraging",
		"glow.foraging.HuntingEsp",
		"glow.nav.GardenPests",
		"glow.mining.MiningFx",
		"glow.mining.CommissionMobs",
		"glow.events.FrozenTreasure",
		"glow.desert.PeltGuide",
		"glow.social.People",
		"glow.events.RiftFinds"
	};

	/**
	 * Every heartbeat key that is known before it fires, so the summary can list the ones that never did. {@code hud.*}: a HUD element
	 * drew (hud/HudLayout.begin); {@code esp.*}: a feature added boxes / lines this frame (mixin/LevelRendererMixin); {@code glow.*}: a
	 * feature gave an entity its outline colour; {@code show.*}: a feature showed a title, alert or pop (gui/Titles, gui/LuckShow, by its
	 * caller); {@code chat.*}: a chat handler's pattern matched; {@code tip.*}: lines added to a tooltip; {@code slot.*}: a mark or number
	 * painted on a slot; {@code board.*}: a board module produced rows; {@code menu.*}: a card or panel beside a menu.
	 */
	private static final String[] KEYS = new String[]{
		"hud.board",
		"hud.commissions",
		"hud.stats",
		"hud.hollows_map",
		"hud.nav",
		"hud.boss",
		"hud.bars",
		"hud.vitality",
		"hud.charges",
		"hud.fuel",
		"hud.arrows",
		"hud.bait",
		"hud.inventory",
		"hud.pickup",
		"hud.profit",
		"hud.end",
		"hud.pet",
		"hud.deploy",
		"hud.farming",
		"hud.slayerboss",
		"hud.slayersession",
		"hud.foraging",
		"hud.lasso",
		"hud.diana",
		"hud.trophies",
		"hud.sacks",
		"hud.shards",
		"hud.hoppity",
		"hud.fishing",
		"hud.bite",
		"hud.today",
		"hud.ghosts",
		"hud.safari",
		"hud.treetitle",
		"hud.breaktimer",
		"hud.bosstimer",
		"hud.beach",
		"hud.worms",
		"hud.nucleus",
		"hud.Titles.render",
		"hud.DamageNumbers.render",
		"hud.DropFly.render",
		"hud.ColdMeter.render",
		"hud.BiteRing.render",
		"hud.TrophyShow.render",
		"hud.RareCatchFx.render",
		"esp.mining.MineshaftEsp",
		"esp.events.FrozenTreasure",
		"esp.mining.OreEsp",
		"esp.mining.DwarvenHelpers",
		"esp.dungeon.Weirdos",
		"esp.dungeon.BossFights",
		"esp.seal.BeachView",
		"esp.teleport.TeleportPreview",
		"esp.mining.PowderChests",
		"esp.nav.Navigator",
		"esp.nav.Waypoints",
		"esp.nav.FairySouls",
		"esp.nav.GardenPests",
		"esp.mining.HollowsMap",
		"esp.mining.HollowsStructures",
		"esp.combat.Alerts",
		"esp.dungeon.DungeonEsp",
		"esp.combat.SlayerHelper",
		"esp.combat.Ghosts",
		"esp.combat.WhipBeam",
		"esp.foraging.Foraging",
		"esp.foraging.HuntingEsp",
		"esp.foraging.SafariEsp",
		"esp.foraging.GalateaInfo",
		"esp.mining.MetalDetector",
		"esp.fishing.SeaCreatures",
		"esp.fishing.FishingExtras",
		"esp.fishing.Geysers",
		"esp.fishing.BobberTimer",
		"esp.mining.HollowsSolvers",
		"esp.mining.ShaftPortal",
		GLOW[0],
		GLOW[1],
		GLOW[2],
		GLOW[3],
		GLOW[4],
		GLOW[5],
		GLOW[6],
		GLOW[7],
		GLOW[8],
		GLOW[9],
		GLOW[10],
		GLOW[11],
		GLOW[12],
		GLOW[13],
		"glow.mining.BlockGlow",
		"esp.desert.GlowingMushrooms",
		"esp.mining.EnderNodes",
		"esp.desert.PeltGuide",
		"chat.desert.PeltGuide",
		"show.SkyGlass",
		"show.nav.GardenPests",
		"show.planner.Ironman",
		"show.garden.Visitors",
		"show.dungeon.Weirdos",
		"show.dungeon.Professor",
		"show.dungeon.Livid",
		"show.seal.BeachBall",
		"show.fishing.BiteRing",
		"show.garden.FarmingHud",
		"show.mining.ColdMeter",
		"show.mining.CommissionGuide",
		"show.fishing.TrophyShow",
		"show.fishing.FishingExtras",
		"show.mining.CorpseProfit",
		"show.fishing.SeaCreatures",
		"show.events.Diana",
		"show.foraging.Shards",
		"show.events.CrimsonAlerts",
		"show.foraging.SafariRun",
		"show.events.RiftTime",
		"show.mining.DwarvenHelpers",
		"show.fishing.RareCatchFx",
		"show.events.ChocolateFactory",
		"show.events.Reminders",
		"show.events.Hoppity",
		"show.events.EventReminders",
		"show.mining.HollowsSolvers",
		"show.chat.GlassChat",
		"show.foraging.SafariGuide",
		"show.foraging.ForagingSpots",
		"show.mining.MetalDetector",
		"show.foraging.GalateaInfo",
		"show.foraging.Foraging",
		"show.foraging.HuntingEsp",
		"show.mining.OreEsp",
		"show.data.Keybinds",
		"show.mining.WormTracker",
		"show.mining.NucleusHelper",
		"show.gui.DropFly",
		"show.inventory.TradeAlerts",
		"show.mining.MiningFx",
		"show.inventory.SackFetch",
		"show.combat.SlayerHelper",
		"show.combat.ServerAlerts",
		"show.combat.MobEsp",
		"show.combat.Ghosts",
		"show.combat.Cooldowns",
		"show.board.Effects",
		"show.combat.Alerts",
		"show.chat.ChatPipeline",
		"chat.pipeline.treeGift",
		"chat.pipeline.split",
		"chat.FishingChat.hide",
		"chat.FishingChat.rewrite",
		"chat.Foraging.onChat",
		"chat.HuntingChat.rewrite",
		"chat.ChatFilter.hidden",
		"chat.Alerts.dropLineHidden",
		"chat.pipeline.stash",
		"chat.Titles.onChat",
		"chat.pipeline.emptyLine",
		"chat.PlayerLine.clean",
		"chat.Waypoints.goButton",
		"chat.pipeline.block",
		"chat.ChatBlocks.compact",
		"chat.pipeline.counter",
		"chat.WormTracker.spawn",
		"chat.WormTracker.pet",
		"chat.Tracker.modify",
		"tip.data.PriceTooltip",
		"tip.data.EnchantColors",
		"tip.events.EventPanel",
		"tip.garden.Visitors",
		"tip.inventory.ShopValue",
		"tip.mining.HotmCalc",
		"slot.SlotText.draw",
		"slot.SlotMarks.fuel",
		"slot.SlotMarks.charges",
		"slot.ItemLock.mark",
		"slot.Rarity.paint",
		"slot.Cooldowns.paint",
		"board.Island",
		"board.Alerts",
		"board.Wallet",
		"board.Perks",
		"board.Mining",
		"board.Slayer",
		"board.Garden",
		"board.Foraging",
		"board.Fishing",
		"board.Combat",
		"board.Rift",
		"board.Events",
		"board.Skill",
		"board.Mayor",
		"board.Info",
		"board.row.worms",
		"menu.overlay.render",
		"menu.UnderTooltip.card",
		"mining.WormTracker.tick",
		"mining.WormTracker.render",
		"mining.WormTracker.boardLine",
		"mining.WormTracker.detect",
		"combat.MobEsp.scan",
		"combat.MobEsp.match"
	};

	private static final class Count {
		int minute;
		long total;
	}

	private static final ConcurrentHashMap<String, Count> COUNTS = new ConcurrentHashMap<>();
	private static final List<String> ORDER = java.util.Collections.synchronizedList(new ArrayList<>());

	static {
		for (String k : KEYS) key(k);
	}

	/** Makes a key known (it is listed in the summary even when it never fires). */
	public static void key(String k) {
		if (COUNTS.putIfAbsent(k, new Count()) == null) ORDER.add(k);
	}

	public static int keyCount() {
		return ORDER.size();
	}

	/** A feature's heartbeat: counted per key, written once a minute and in the summary. */
	public static void hit(String key) {
		if (!on) return;
		Count c = COUNTS.get(key);
		if (c == null) {
			key(key);
			c = COUNTS.get(key);
		}
		c.minute++;
		c.total++;
	}

	// ----------------------------------------------------------------------------------------- hud and esp ---

	private static final ConcurrentHashMap<String, String> HUD_KEY = new ConcurrentHashMap<>();
	private static final ConcurrentHashMap<String, long[]> HUD_SEEN = new ConcurrentHashMap<>();

	/** A HUD element starts drawing (hud/HudLayout.begin). */
	public static void hud(String id) {
		if (!on) return;
		String k = HUD_KEY.get(id);
		if (k == null) {
			k = "hud." + id;
			HUD_KEY.put(id, k);
		}
		hit(k);
		long[] seen = HUD_SEEN.get(id);
		if (seen == null) HUD_SEEN.put(id, seen = new long[1]);
		seen[0] = System.currentTimeMillis();
	}

	private static final Map<String, Boolean> HUD_SHOWN = new HashMap<>();

	/** Once a second: which HUD elements came or went ("state hud.worms shown=false"). */
	static void hudStates(long now, String context) {
		for (String k : KEYS) {
			if (!k.startsWith("hud.") || k.endsWith(".render")) continue;
			HUD_SEEN.computeIfAbsent(k.substring(4), x -> new long[1]);
		}
		for (Map.Entry<String, long[]> e : HUD_SEEN.entrySet()) {
			boolean shown = now - e.getValue()[0] < 1000;
			Boolean before = HUD_SHOWN.put(e.getKey(), shown);
			if (before == null ? shown : before != shown) log("state", "hud." + e.getKey() + " shown=" + shown + "  (" + context + ")");
		}
	}

	private static String scope;
	private static boolean scopeHit;

	/** The feature whose boxes come next (mixin/LevelRendererMixin); null after the last. */
	public static void scope(String key) {
		scope = key;
		scopeHit = false;
	}

	/** A gizmo was added (mixin/GizmosMixin): the feature in scope did draw this frame. */
	public static void gizmo() {
		if (!on || scopeHit || scope == null) return;
		scopeHit = true;
		hit(scope);
	}

	// ------------------------------------------------------------------------------------------------ shows ---

	private static final StackWalker WALKER = StackWalker.getInstance();

	/** The SkyGlass class that called into gui/Titles or gui/LuckShow ("mining.WormTracker"). */
	private static String caller() {
		try {
			return WALKER.walk(s -> s.map(StackWalker.StackFrame::getClassName)
					.filter(n -> !n.startsWith("dev.skyglass.debug.") && !n.equals("dev.skyglass.gui.LuckShow") && !n.equals("dev.skyglass.gui.Titles") || n.isEmpty())
					.findFirst().map(DebugLog::shortClass).orElse("?"));
		} catch (RuntimeException e) {
			return "?";
		}
	}

	private static String shortClass(String n) {
		int d = n.indexOf('$');
		if (d > 0) n = n.substring(0, d);
		return n.startsWith("dev.skyglass.") ? n.substring(13) : n;
	}

	/** A title, alert or pop is asked for: who asked, what it says and whether it is really shown. */
	public static void show(String how, String title, String sub, boolean suppressed) {
		if (!on) return;
		String by = caller();
		hit("show." + by);
		log("show", how + " \"" + title + "\"" + (sub == null || sub.isEmpty() ? "" : " | \"" + sub + "\"") + "  by " + by + (suppressed ? "  [NOT SHOWN: moments archived or effects off]" : ""));
	}

	// ------------------------------------------------------------------------------------------- the events ---

	private record Ev(long at, String tag, Object what) {
	}

	private static final Object STOP = new Object();
	private static final LinkedBlockingQueue<Ev> QUEUE = new LinkedBlockingQueue<>(50_000);
	private static volatile int dropped;
	private static Thread writer;
	private static Path file;
	private static long startedAt;
	private static boolean hookAdded;

	/** One line (or block) with a tag. {@code what}: a String, a Component (written with its colours) or anything with a toString - turned into text on the writer thread. */
	public static void log(String tag, Object what) {
		if (!on) return;
		if (!QUEUE.offer(new Ev(System.currentTimeMillis(), tag, what))) dropped++;
	}

	private static final ConcurrentHashMap<String, String> STATE = new ConcurrentHashMap<>();

	/** A feature's condition, written only when it changes: {@code state mining.WormTracker.card shown=false why=island HUB}. */
	public static void state(String key, boolean shown, String why) {
		if (!on) return;
		String now = "shown=" + shown + (why == null || why.isEmpty() ? "" : " why=" + why);
		String before = STATE.put(key, now);
		if (!now.equals(before)) log("state", key + " " + now);
	}

	private static final ConcurrentHashMap<String, long[]> DUE = new ConcurrentHashMap<>();

	/** True at most once a second per key: for a feature's detail line. */
	public static boolean due(String key) {
		if (!on) return false;
		long now = System.currentTimeMillis();
		long[] t = DUE.computeIfAbsent(key, k -> new long[1]);
		if (now - t[0] < 1000) return false;
		t[0] = now;
		return true;
	}

	/** What the chat pipeline did with a line (hidden, replaced, compacted) and which step did it. */
	public static void chat(String step, String plain) {
		if (!on) return;
		hit("chat." + step);
		log("chat>", step + "  ⟵  " + plain);
	}

	private static final ConcurrentHashMap<String, int[]> ERRORS = new ConcurrentHashMap<>();

	/** An exception one of SkyGlass's guards caught. With its stack trace, at most 20 times per place and first frame. */
	public static void error(String where, Throwable t) {
		if (!on || t == null) return;
		StackTraceElement[] st = t.getStackTrace();
		String kind = where + "|" + t.getClass().getName() + "|" + (st.length > 0 ? st[0] : "");
		int[] n = ERRORS.computeIfAbsent(kind, k -> new int[1]);
		n[0]++;
		if (n[0] > 20) {
			if (n[0] == 21 || n[0] % 1000 == 0) log("error", where + ": " + t + "  (" + n[0] + " times, traces left out from here on)");
			return;
		}
		StringWriter sw = new StringWriter();
		t.printStackTrace(new PrintWriter(sw));
		log("error", where + " #" + n[0] + ": " + sw.toString().stripTrailing());
	}

	// counts per minute: sounds played and particle packets by kind
	private static final ConcurrentHashMap<String, int[]> SOUNDS = new ConcurrentHashMap<>(), PARTICLES = new ConcurrentHashMap<>();

	public static void sound(String path) {
		if (on) SOUNDS.computeIfAbsent(path, k -> new int[1])[0]++;
	}

	public static void particle(net.minecraft.core.particles.ParticleOptions p, int count) {
		if (!on || p == null) return;
		var id = net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(p.getType());
		PARTICLES.computeIfAbsent(id == null ? "?" : id.getPath(), k -> new int[2])[0]++;
	}

	// frames
	private static long frameAt, frameWorst, frameSum;
	private static int frames;

	/** Once per frame (mixin/HudMixin). */
	public static void frame() {
		long now = System.nanoTime();
		if (frameAt != 0) {
			long d = now - frameAt;
			if (d > frameWorst) frameWorst = d;
			frameSum += d;
			frames++;
		}
		frameAt = now;
	}

	/** "fps avg=142 worst=38ms" of the frames since the last call. */
	static String takeFrames() {
		String s = frames == 0 ? "fps avg=- worst=-" : String.format(java.util.Locale.ROOT, "fps avg=%.0f worst=%.1fms (%.0f fps) frames=%d", frames * 1e9 / Math.max(1, frameSum), frameWorst / 1e6,
				1e9 / Math.max(1, frameWorst), frames);
		frames = 0;
		frameSum = 0;
		frameWorst = 0;
		return s;
	}

	/** Once a minute: the heartbeats, sounds and particles of that minute. */
	static void minute() {
		StringBuilder b = new StringBuilder();
		TreeMap<String, Integer> fired = new TreeMap<>();
		for (Map.Entry<String, Count> e : COUNTS.entrySet()) {
			if (e.getValue().minute > 0) fired.put(e.getKey(), e.getValue().minute);
			e.getValue().minute = 0;
		}
		for (Map.Entry<String, Integer> e : fired.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append("  ");
		log("beat", fired.isEmpty() ? "(nothing fired in this minute)" : b.toString().stripTrailing());
		for (String l : dev.skyglass.pace.Cost.report(net.minecraft.client.Minecraft.getInstance().getFps())) log("cost", l);
		log("snd", counts(SOUNDS));
		log("part", counts(PARTICLES));
	}

	private static String counts(ConcurrentHashMap<String, int[]> m) {
		TreeMap<String, Integer> t = new TreeMap<>();
		for (Iterator<Map.Entry<String, int[]>> it = m.entrySet().iterator(); it.hasNext();) {
			Map.Entry<String, int[]> e = it.next();
			if (e.getValue()[0] > 0) t.put(e.getKey(), e.getValue()[0]);
			it.remove();
		}
		if (t.isEmpty()) return "(none in this minute)";
		StringBuilder b = new StringBuilder();
		for (Map.Entry<String, Integer> e : t.entrySet()) b.append(e.getKey()).append('=').append(e.getValue()).append("  ");
		return b.toString().stripTrailing();
	}

	// ------------------------------------------------------------------------------------------ start / stop ---

	public static void init() {
		DebugProbe.init();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			if (on) stop("the game is closing");
		});
	}

	/** Starts a recording; the answer for the chat. */
	public static synchronized String start() {
		if (on) return "Already recording to " + file;
		try {
			Path dir = GlassConfig.dir().resolve("debug");
			Files.createDirectories(dir);
			file = dir.resolve("session-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".log");
			Sink sink = new Sink(file);
			QUEUE.clear();
			dropped = 0;
			for (Count c : COUNTS.values()) {
				c.minute = 0;
				c.total = 0;
			}
			STATE.clear();
			HUD_SHOWN.clear();
			HUD_SEEN.clear();
			ERRORS.clear();
			SOUNDS.clear();
			PARTICLES.clear();
			DUE.clear();
			frameAt = 0;
			takeFrames();
			startedAt = System.currentTimeMillis();
			writer = new Thread(() -> write(sink), "SkyGlass debug log");
			writer.setDaemon(true);
			writer.setPriority(Thread.MIN_PRIORITY);
			on = true;
			writer.start();
			if (!hookAdded) { // the game dies without CLIENT_STOPPING (a crash, the window's X): the file is still closed properly
				hookAdded = true;
				Runtime.getRuntime().addShutdownHook(new Thread(() -> {
					if (on) stop("the game's process ended");
				}, "SkyGlass debug log close"));
			}
			LogTap.attach();
			DebugProbe.started();
			return "Recording to " + file + "  (/sg debug stop ends it, /sg debug mark <text> sets a mark)";
		} catch (IOException | RuntimeException e) {
			on = false;
			return "Could not start the recording: " + e;
		}
	}

	/** Ends the recording (summary, flush, close); the answer for the chat. */
	public static synchronized String stop(String why) {
		if (!on) return "No recording is running. /sg debug start";
		try {
			minute();
			summary(why);
		} catch (RuntimeException e) {
			log("error", "summary: " + e);
		}
		on = false;
		LogTap.detach();
		QUEUE.offer(new Ev(System.currentTimeMillis(), "stop", STOP));
		Thread w = writer;
		writer = null;
		if (w != null && w != Thread.currentThread()) {
			try {
				w.join(3000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		return "Recording stopped: " + file;
	}

	public static String mark(String text) {
		if (!on) return "No recording is running. /sg debug start";
		log("MARK", "==================== " + text + " ====================");
		return "Marked: " + text;
	}

	public static String status() {
		if (!on) return "Not recording. /sg debug start | stop | mark <text>   (files: " + GlassConfig.dir().resolve("debug") + ")";
		long s = (System.currentTimeMillis() - startedAt) / 1000;
		return "Recording for " + s / 60 + "m " + s % 60 + "s to " + file + (dropped > 0 ? "  (" + dropped + " lines dropped)" : "");
	}

	private static void summary(String why) {
		long s = (System.currentTimeMillis() - startedAt) / 1000;
		log("sum", "==================== summary: " + why + " after " + s / 60 + "m " + s % 60 + "s, " + dropped + " lines dropped ====================");
		List<String> never = new ArrayList<>();
		List<String> order;
		synchronized (ORDER) {
			order = new ArrayList<>(ORDER);
		}
		for (String k : order) {
			long total = COUNTS.get(k).total;
			if (total == 0) never.add(k);
			else log("sum", String.format(java.util.Locale.ROOT, "fired %10d  %s", total, k));
		}
		for (String k : never) log("sum", "NEVER             " + k);
		log("sum", order.size() + " keys, " + (order.size() - never.size()) + " fired, " + never.size() + " never");
		for (Map.Entry<String, int[]> e : ERRORS.entrySet()) log("sum", "error x" + e.getValue()[0] + "  " + e.getKey());
	}

	// ---------------------------------------------------------------------------------------------- writing ---

	private static final long ROLL_BYTES = 40L * 1024 * 1024;
	private static final int MAX_PARTS = 12;
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault());

	/** The open file: counts its bytes and rolls to the next part when it is full. */
	private static final class Sink {
		final Path first;
		int part = 1;
		long bytes;
		BufferedWriter out;

		Sink(Path first) throws IOException {
			this.first = first;
			open(first);
		}

		void open(Path p) throws IOException {
			bytes = 0;
			out = new BufferedWriter(new OutputStreamWriter(new FilterOutputStream(Files.newOutputStream(p)) {
				@Override
				public void write(byte[] b, int off, int len) throws IOException {
					out.write(b, off, len);
					bytes += len;
				}

				@Override
				public void write(int b) throws IOException {
					out.write(b);
					bytes++;
				}
			}, StandardCharsets.UTF_8), 1 << 16);
		}

		/** @return false when the last part is full: the recording ends */
		boolean roll() throws IOException {
			if (bytes < ROLL_BYTES) return true;
			out.flush();
			if (part >= MAX_PARTS) return false;
			part++;
			String n = first.getFileName().toString();
			Path next = first.resolveSibling(n.substring(0, n.length() - 4) + "-" + part + ".log");
			out.write(TIME.format(Instant.now()) + " info   continues in " + next.getFileName() + "\n");
			out.close();
			open(next);
			return true;
		}
	}

	private static void write(Sink sink) {
		// a line seen in the last second: counted, not written again
		LinkedHashMap<String, long[]> recent = new LinkedHashMap<>();
		StringBuilder b = new StringBuilder(512);
		long flushed = System.currentTimeMillis();
		try {
			while (true) {
				Ev e = QUEUE.poll(250, TimeUnit.MILLISECONDS);
				long now = System.currentTimeMillis();
				if (e == null || now - flushed > 1000) {
					sweep(sink, recent, now, b);
					sink.out.flush();
					flushed = now;
					if (e == null) continue;
				}
				if (e.what() == STOP) break;
				String text;
				try {
					text = e.what() instanceof Component c ? styled(c) : String.valueOf(e.what() instanceof java.util.function.Supplier<?> s ? s.get() : e.what());
				} catch (RuntimeException ex) {
					text = "(could not be written: " + ex + ")";
				}
				if (text.indexOf('\n') < 0 && text.length() < 2000 && !e.tag().equals("sum") && !e.tag().equals("MARK")) {
					String key = e.tag() + '\u0000' + text;
					long[] d = recent.get(key);
					if (d != null && e.at() - d[0] < 1000) {
						d[1]++;
						continue;
					}
					if (d != null) {
						dup(sink, key, d, b);
						recent.remove(key); // back in at the end: the map stays in the order of the times
					}
					recent.put(key, new long[] {e.at(), 0});
				}
				line(sink, e.at(), e.tag(), text, b);
				if (!sink.roll()) {
					line(sink, now, "info", "the last part is full (" + MAX_PARTS + " x 40 MB): the recording ends here", b);
					on = false;
					break;
				}
			}
			sweep(sink, recent, Long.MAX_VALUE, b);
			if (dropped > 0) line(sink, System.currentTimeMillis(), "info", dropped + " lines were dropped (the queue was full)", b);
			line(sink, System.currentTimeMillis(), "info", "end of the recording", b);
		} catch (IOException | InterruptedException ex) {
			on = false;
			SkyGlass.LOGGER.warn("The debug recording stopped: {}", ex.toString());
		} finally {
			try {
				sink.out.close();
			} catch (IOException ignored) {
				// nothing left to do
			}
			QUEUE.clear();
		}
	}

	private static void sweep(Sink sink, LinkedHashMap<String, long[]> recent, long now, StringBuilder b) throws IOException {
		for (Iterator<Map.Entry<String, long[]>> it = recent.entrySet().iterator(); it.hasNext();) {
			Map.Entry<String, long[]> en = it.next();
			if (now - en.getValue()[0] < 1000) break; // in the order they came: the rest is newer
			dup(sink, en.getKey(), en.getValue(), b);
			it.remove();
		}
	}

	private static void dup(Sink sink, String key, long[] d, StringBuilder b) throws IOException {
		if (d[1] <= 0) return;
		int cut = key.indexOf('\u0000');
		String text = key.substring(cut + 1);
		line(sink, d[0], "dup", "x" + d[1] + " more within 1s  [" + key.substring(0, cut) + "] " + (text.length() > 160 ? text.substring(0, 160) + " …" : text), b);
		d[1] = 0;
	}

	/** Writes one event; a text of several lines gets the time and the tag on each of them. */
	private static void line(Sink sink, long at, String tag, String text, StringBuilder b) throws IOException {
		b.setLength(0);
		String time = TIME.format(Instant.ofEpochMilli(at));
		int from = 0;
		while (true) {
			int nl = text.indexOf('\n', from);
			b.append(time).append(' ').append(tag);
			for (int i = tag.length(); i < 6; i++) b.append(' ');
			b.append(' ').append(text, from, nl < 0 ? text.length() : nl);
			if (b.length() > 0 && b.charAt(b.length() - 1) == '\r') b.setLength(b.length() - 1);
			b.append('\n');
			if (nl < 0) break;
			from = nl + 1;
		}
		sink.out.append(b);
	}

	/** A text with its colours as notes: "{#FFAA00}Foxtrot {#555555}[Lv5]"; § codes inside the text stay as they are. */
	public static String styled(Component c) {
		if (c == null) return "";
		StringBuilder b = new StringBuilder();
		int[] last = {-2};
		c.visit((style, text) -> {
			if (text.isEmpty()) return java.util.Optional.empty();
			int col = style.getColor() == null ? -1 : style.getColor().getValue() & 0xFFFFFF;
			int key = col | (style.isBold() ? 0x1000000 : 0) | (style.isStrikethrough() ? 0x2000000 : 0) | (style.isObfuscated() ? 0x4000000 : 0);
			if (key != last[0]) {
				last[0] = key;
				b.append('{');
				if (col >= 0) b.append('#').append(String.format("%06X", col));
				if (style.isBold()) b.append('b');
				if (style.isStrikethrough()) b.append('s');
				if (style.isObfuscated()) b.append('k');
				b.append('}');
			}
			b.append(text);
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return b.toString().replace("\n", "\\n");
	}
}
