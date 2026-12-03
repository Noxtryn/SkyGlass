package dev.skyglass.events;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Titles;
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
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Diana's Mythological Ritual (rebuilt in 3.2, docs/DIANA-PLAN.md phase D1 - the owner: "voll auf Diana, SBO ersetzen"):
 * <ul>
 * <li><b>The card</b> in the look of the powder card: what the session made (coins dug out plus every drop at its price) counting up,
 * burrows and burrows per hour, where you are in the chain, the mobs, each of the four rare ones (Minos Inquisitor, Sphinx, King
 * Minos, Manticore) with how many you dug out and how many mobs since the last, the loot most valuable first, the best Magic Find a
 * big drop came with. All-time numbers in config/skyglass/diana.json.</li>
 * <li><b>Rare mobs</b>: a title when you dig one out (after how many mobs), {@code /skyglass diana share} tells your party where it is
 * (one line, only when you say so), a party member's shared mob becomes a waypoint.</li>
 * <li><b>Sphinx</b>: the answer to her riddle as a title.</li>
 * <li><b>The spade</b>: its trail becomes a line; a second use a few blocks away gives where the lines meet - the burrow's place,
 * marked. {@code /skyglass diana warp} takes the enabled warp whose landing point is closest to it or to a shared mob.</li>
 * </ul>
 * Chat formats and warp places from the SkyHanni-REPO (MIT, data/ghosts.LICENSE.txt is the same licence text); mobs, drops and riddles
 * are facts of the game (community wiki). Nothing is sent or clicked by itself.
 */
public final class Diana {
	private Diana() {
	}

	// 1.56.29: a number is digits with at most one decimal point ("1.2.3" made Double.parseDouble throw out of the chat handler)
	private static final Pattern SHARE = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{2,16}): x: (-?\\d+(?:\\.\\d+)?),? y: (-?\\d+(?:\\.\\d+)?),? z: (-?\\d+(?:\\.\\d+)?)(.*)$");
	private static final Pattern SHARE2 = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{2,16}): A MINOS INQUISITOR has spawned near \\[(.*)] at Coords (-?\\d+) (-?\\d+) (-?\\d+)");
	private static final Pattern SPHINX_OPTION = Pattern.compile("^([ABC])\\) (.+)$");
	static final String[] RARE = {"Minos Inquisitor", "Sphinx", "King Minos", "Manticore"};
	private static final int GOLD = 0xFFAA00, WIDTH = 184;

	/** The numbers of all time (kept) - the session's are the same kind. */
	static final class Stats {
		long burrows, mobs;
		double coins;
		Map<String, Long> rare = new HashMap<>();
		Map<String, Long> since = new HashMap<>();
		Map<String, Long> loot = new HashMap<>();
		/** Every kind of mob you dug out, by name (without the Griffin's prefix). */
		Map<String, Long> mobKinds = new HashMap<>();
		/** A big drop's id -> how many of the mob that drops it you dug out since the last one ("Inquisitors since Chimera"). */
		Map<String, Long> sinceDrop = new HashMap<>();
		long bestMf;
		String bestMfItem = "";
		/** The time you spent digging (the clock stands still 15 seconds after the last burrow you clicked). */
		long activeMs;

		void fill() {
			if (rare == null) rare = new HashMap<>();
			if (since == null) since = new HashMap<>();
			if (loot == null) loot = new HashMap<>();
			if (mobKinds == null) mobKinds = new HashMap<>();
			if (sinceDrop == null) sinceDrop = new HashMap<>();
			if (bestMfItem == null) bestMfItem = "";
			Long oldChimera = loot.remove("ULTIMATE_CHIMERA;1");
			if (oldChimera != null) loot.merge(DianaRewards.CHIMERA, oldChimera, Long::sum);
			Long oldWait = sinceDrop.remove("ULTIMATE_CHIMERA;1");
			if (oldWait != null) sinceDrop.putIfAbsent(DianaRewards.CHIMERA, oldWait);
		}
	}

	/** What is kept (3.2, D4): all time, where all time stood when this event began, when you last dug, and the events before. */
	static final class Saved {
		Stats total = new Stats();
		Stats eventBase = new Stats();
		long eventLastAt;
		List<String> past = new ArrayList<>();
	}

	private static Stats eventBase = new Stats();
	private static long eventLastAt;
	private static List<String> past = new ArrayList<>();
	/** A new event begins when you have not dug for this long (Diana's term is five days; between two of hers lie weeks). */
	private static final long EVENT_GAP_MS = 3L * 24 * 60 * 60 * 1000;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final dev.skyglass.mmm.MoneySession MONEY = new dev.skyglass.mmm.MoneySession("Diana", GOLD);
	private static Stats session = new Stats(), total = new Stats();
	private static Path file;
	private static boolean dirty;
	private static long lastAt, activeMs, chainAt;
	private static int chainNow, chainMax;
	/**
	 * The play clock (asked for, 1.12.2026: "nach 15 Sekunden kein Burrow mehr anklicken ... playtime paused"): it runs from one burrow
	 * you clicked (or one use of the spade) to the next and stands still 15 seconds after the last - so burrows per hour are per hour
	 * of digging, not of standing around. {@code playAt}: the last such moment (0: none).
	 */
	private static final long PAUSE_MS = 15_000;
	private static long playAt;
	/** When each chain that is still open was begun ("(1/4)"); its last burrow takes the oldest out. */
	private static final java.util.ArrayDeque<Long> OPEN = new java.util.ArrayDeque<>();

	/** You clicked a burrow or used the spade: the clock runs on from the last time, by 15 seconds at most. */
	private static void played(long now) {
		long add = tail(now);
		activeMs += add;
		total.activeMs += add;
		playAt = now;
		dirty = true;
	}

	/** The part of the clock that is still running: since the last burrow, 15 seconds at most. */
	private static long tail(long now) {
		return playAt > 0 ? Math.max(0, Math.min(now - playAt, PAUSE_MS)) : 0;
	}

	/** How many chains are open (begun and not finished; one nobody finished in half an hour is forgotten). */
	private static int openChains(long now) {
		while (!OPEN.isEmpty() && now - OPEN.peekFirst() > 1_800_000) OPEN.pollFirst();
		return OPEN.size();
	}
	private static final Map<String, Long> LIT = new HashMap<>();

	public static void init() {
		file = GlassConfig.dir().resolve("diana.json");
		try {
			if (Files.exists(file)) {
				String json = Files.readString(file, StandardCharsets.UTF_8);
				if (json.contains("eventBase")) {
					Saved sv = GSON.fromJson(json, Saved.class);
					if (sv != null && sv.total != null) {
						total = sv.total;
						eventBase = sv.eventBase == null ? new Stats() : sv.eventBase;
						eventLastAt = sv.eventLastAt;
						past = sv.past == null ? new ArrayList<>() : sv.past;
					}
				} else { // the file of the first version: only the all-time numbers
					Stats s = GSON.fromJson(json, Stats.class);
					if (s != null) total = s;
					eventBase = GSON.fromJson(GSON.toJson(total), Stats.class);
				}
				total.fill();
				eventBase.fill();
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Diana numbers could not be read: {}", e.toString());
		}
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(Diana::cacheHubTerrain);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(DianaRoll::tick);
		UseItemCallback.EVENT.register((player, lvl, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (lvl.isClientSide() && player == mc.player && hand == InteractionHand.MAIN_HAND && GlassConfig.get().diana && GlassConfig.get().dianaGuess && inHub()) {
				String id = SbKey.idOf(player.getItemInHand(hand));
				if (id != null && id.endsWith("_SPADE") && (id.startsWith("ANCESTRAL") || id.startsWith("ARCHAIC") || id.startsWith("DEIFIC"))) spadeUsed(mc);
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, lvl, hand, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			if (lvl.isClientSide() && player == mc.player && hand == InteractionHand.MAIN_HAND
					&& GlassConfig.get().diana && DianaScan.holdingSpade(mc) && inHub()) {
				if (GlassConfig.get().dianaGuess) spadeUsed(mc);
				if (!lvl.getBlockState(hit.getBlockPos()).is(Blocks.GRASS_BLOCK)) return InteractionResult.PASS;
				syncGuessLevel(mc);
				long now = System.currentTimeMillis();
				if (!BURROW_CLICKS.isEmpty() && BURROW_CLICKS.peekLast().pos().equals(hit.getBlockPos())) BURROW_CLICKS.removeLast();
				BURROW_CLICKS.addLast(new BurrowClick(hit.getBlockPos(), now));
				while (BURROW_CLICKS.size() > 12) BURROW_CLICKS.removeFirst();
				picked = 0; // refresh immediately on a dig attempt
				played(now);
				if (!GlassConfig.get().dianaGuess) DianaScan.recordUse(mc);
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean inHub() {
		try {
			return BoardReader.island() == Island.HUB;
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Whether you dug in the last ten minutes (the rare mobs are looked for only then). */
	static boolean recent() {
		return lastAt > 0 && System.currentTimeMillis() - lastAt < 600_000;
	}

	/** Digging right now: something of the ritual happened in the last three minutes. */
	private static boolean active(long now) {
		return lastAt > 0 && now - lastAt < 180_000;
	}

	/** Returns whether Diana owns the reward animation for this server message. */
	public static boolean onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana) return false;
		long now = System.currentTimeMillis();
		if (t.contains("dug out") || t.contains("Griffin") || t.contains("burrow") || t.contains("arrows") || t.startsWith("RARE DROP!") || t.contains("Sphinx")) DianaScan.recordChat(t);
		if (t.startsWith("Poof! You have cleared your griffin burrows")) { // none is left: nothing to mark, no chain open
			OPEN.clear();
			clearGuess();
			DianaScan.clear();
			chainNow = chainMax = 0;
			return false;
		}
		Matcher b = DianaChat.BURROW.matcher(t);
		if (b.find()) {
			touch(now);
			session.burrows++;
			total.burrows++;
			if (b.group(2) != null) {
				chainNow = Integer.parseInt(b.group(2));
				chainMax = Integer.parseInt(b.group(3));
				chainAt = now;
				if (chainNow == 1) OPEN.addLast(now); // a start burrow: one more chain is open
				if (chainNow >= chainMax) OPEN.pollFirst();
				picked = 0; // a chain's last burrow: one less
				// asked for: more confirmation - every burrow answers with a tone that climbs with the chain, the last with a title
				if (chainNow >= chainMax) DianaScan.tone(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 1.3f); // no title (asked for)
				else DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f + 1.0f * chainNow / Math.max(1, chainMax));
			} else DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2f); // a line without the chain's count is heard too
			burrowDug();
			return false;
		}
		Matcher m = DianaChat.MOB.matcher(t);
		if (m.matches()) {
			touch(now);
			String mob = DianaFacts.plainMob(m.group(1).strip());
			session.mobs++;
			total.mobs++;
			for (Stats st : new Stats[] {session, total}) {
				st.mobKinds.merge(mob, 1L, Long::sum);
				for (String[] d : DianaFacts.BIG_DROPS) if (d[1].equals(mob)) st.sinceDrop.merge(d[0], 1L, Long::sum);
			}
			boolean rare = false;
			for (String r : RARE) if (mob.equals(r)) rare = true;
			long after = -1;
			for (String r : RARE) { // every rare one counts the mobs since its last
				if (r.equals(mob)) {
					after = total.since.getOrDefault(r, 0L);
					total.since.put(r, 0L);
					session.since.put(r, 0L);
				} else {
					total.since.merge(r, 1L, Long::sum);
					session.since.merge(r, 1L, Long::sum);
				}
			}
			if (rare) {
				session.rare.merge(mob, 1L, Long::sum);
				total.rare.merge(mob, 1L, Long::sum);
				LIT.put(mob, now);
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) {
					rareMob = mob;
					rareAt = now;
					rarePos = mc.player.position();
					// the one you must not miss: a deep bell and a rising tone, also with the burrow tones off
					mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 0.6f);
					mc.player.playSound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 0.7f, 0.7f);
				}
				if (mob.equals("Sphinx")) sphinxUntil = now + 120_000;
			}
			// your party hears of it at once, when it is a mob you chose (a switch) - else the title says how to tell them
			Minecraft mcp = Minecraft.getInstance();
			boolean told = mcp.player != null && DianaParty.dug(mob, mcp.player.position(), now);
			if (rare) Titles.show(mob.toUpperCase(Locale.ROOT), (after > 0 ? "after " + after + " mobs  ·  " : "") + (told ? "your party knows" : shareKey() + " tells your party"), GOLD);
			opened(true);
			return false;
		}
		double coins = DianaRewards.coins(t);
		if (coins > 0) {
			touch(now);
			session.coins += coins;
			total.coins += coins;
			MONEY.coins(coins);
			LIT.put("coins", now);
			DianaRewardsFx.coins(coins, MONEY);
			opened(false);
			return true;
		}
		DianaRewards.Item treasure = DianaRewards.treasure(t);
		if (treasure != null) {
			touch(now);
			confirmLoot(treasure, now);
			opened(false);
			return true;
		}
		if (active(now)) {
			DianaRewards.Item drop = DianaRewards.mobDrop(t);
			if (drop != null && inHub()) {
				mobDrop = true;
				try {
					confirmLoot(drop, now);
				} finally {
					mobDrop = false;
				}
				return true;
			}
			if (now < sphinxUntil) {
				Matcher sa = SPHINX_OPTION.matcher(t);
				if (sa.matches() && DianaFacts.sphinxRight(sa.group(2))) {
					dev.skyglass.gui.LuckShow.alert(sa.group(1) + ")  " + sa.group(2).strip(), "Sphinx - the right answer", GOLD);
					return false;
				}
				String answer = DianaFacts.sphinxAnswer(t);
				if (answer != null) {
					dev.skyglass.gui.LuckShow.alert(answer, "Sphinx - the right answer", GOLD);
					return false;
				}
			}
		}
		// the party (events/DianaParty): a shared mob becomes a waypoint, a "!" command is answered
		String[] shared = DianaParty.onChat(t, now, now - lastAt < 600_000);
		if (shared != null) {
			Minecraft mc = Minecraft.getInstance();
			DianaFacts.Warp w = mc.player != null && burrowTarget == null ? warpFor(mc.player.position(), DianaParty.latest(now)) : null;
			Titles.show(shared[0].toUpperCase(Locale.ROOT), shared[1] + "  ·  " + shared[2] + (w != null ? "  ·  warp " + w.name() + " " + warpKey() : ""), GOLD);
			DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f);
		}
		return false;
	}

	private static final DianaRewards.Receipts RECEIPTS = new DianaRewards.Receipts();
	private static final Map<String, String> NAMES = new HashMap<>();

	static boolean trackingLoot(long now) {
		return GlassConfig.get().diana && active(now) && inHub();
	}

	/** The quantity gained in inventory or sacks can supplement the reward messages. */
	public static void onItem(String key, String name, long delta) {
		if (delta <= 0 || key == null) return;
		String id = itemKey(key, name);
		if (!DianaRewards.known(id)) return;
		long now = System.currentTimeMillis();
		if (trackingLoot(now)) loot(id, lootName(id, name), RECEIPTS.newAmount(id, delta, false, now), -1, now);
	}

	/** Shards can arrive directly in the Hunting Box without going through the inventory. */
	public static boolean onShard(String name, long amount, String key) {
		String id = itemKey(key, name + " Shard");
		long now = System.currentTimeMillis();
		if (!id.startsWith("SHARD_") || !DianaRewards.known(id) || amount <= 0 || !trackingLoot(now)) return false;
		confirmLoot(new DianaRewards.Item(id, name + " Shard", amount, -1), now);
		return true;
	}

	private static String itemKey(String key, String name) {
		String id = DianaRewards.canonicalKey(key);
		return DianaRewards.known(id) ? id : DianaRewards.keyForName(name);
	}

	private static void confirmLoot(DianaRewards.Item item, long now) {
		String id = item.key();
		for (Stats stats : new Stats[] {session, total}) {
			if (item.magicFind() <= stats.bestMf) continue;
			stats.bestMf = item.magicFind();
			stats.bestMfItem = item.name();
			dirty = true;
			cardAt = 0;
		}
		loot(id, item.name(), RECEIPTS.newAmount(id, item.amount(), true, now), item.magicFind(), now);
	}

	private static void loot(String id, String name, long delta, long magicFind, long now) {
		if (delta <= 0) return;
		session.loot.merge(id, delta, Long::sum);
		long totalAmount = total.loot.merge(id, delta, Long::sum);
		String mob = null;
		long waited = 0;
		for (String[] d : DianaFacts.BIG_DROPS) if (d[0].equals(id)) {
			mob = d[1];
			waited = total.sinceDrop.getOrDefault(id, 0L);
			session.sinceDrop.put(id, 0L);
			total.sinceDrop.put(id, 0L);
			break;
		}
		NAMES.putIfAbsent(id, name);
		MONEY.gain(id, name, delta);
		if (!id.equals(DianaRewards.HILT)) LIT.put(id, now);
		dirty = true;
		cardAt = 0;
		// the loot of a mob as a roll (3.4, asked for): the row runs, stops on what you got - then the drop flies in as always, with a
		// title for the great ones. Not for what every mob leaves; without the roll: the plain way at once
		final String fmob = mob;
		final long fwaited = waited;
		boolean great = mob != null || id.equals(DianaRewards.LOOTING);
		boolean rolls = (great || mobDrop) && DianaRewards.canRoll(id);
		int rgb = dev.skyglass.data.Rarity.rgbOf(Icons.tier(id), GOLD);
		if (rolls && DianaRoll.start(id, name, delta, rgb, () -> {
			DianaRewardsFx.item(id, name, delta, totalAmount, fmob, fwaited, magicFind, MONEY);
			if (great && GlassConfig.get().dropFly) Titles.show(name.toUpperCase(Locale.ROOT), fmob != null && fwaited > 0 ? "after " + fwaited + " " + fmob + "s" : "", rgb);
		})) return;
		DianaRewardsFx.item(id, name, delta, totalAmount, mob, waited, magicFind, MONEY);
	}

	/** The loot being counted came from a mob's drop line (not from a burrow). */
	private static boolean mobDrop;

	private static String lootName(String id, String observed) {
		if (id.equals(DianaRewards.CHIMERA)) return "Chimera I";
		if (id.equals(DianaRewards.LOOTING)) return "Looting VII";
		String name = Icons.clean(observed);
		return name.isEmpty() ? dev.skyglass.planner.ForgeData.name(id) : name;
	}

	/** /skyglass diana party: one party line with this session's numbers. Only on your word. */
	public static String partyStats() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || session.burrows == 0) return "Nothing dug this session yet.";
		String line = "Diana: " + summary(session);
		mc.player.connection.sendCommand("pc " + (line.length() > 240 ? line.substring(0, 240) : line));
		return "Told your party this session's numbers.";
	}

	private static void touch(long now) {
		if (eventLastAt > 0 && now - eventLastAt > EVENT_GAP_MS) { // a new event: the last one goes to the list, this one starts at zero
			Stats ev = event();
			if (ev.burrows > 0) {
				past.add(0, java.time.Instant.ofEpochMilli(eventLastAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() + ": " + summary(ev));
				while (past.size() > 12) past.remove(past.size() - 1);
			}
			eventBase = GSON.fromJson(GSON.toJson(total), Stats.class);
			eventBase.fill();
		}
		eventLastAt = now;
		played(now);
		lastAt = now;
		dirty = true;
		cardAt = 0;
	}

	/** A number from a chat line; NaN when it is none (never an exception in the chat handler, 1.56.29). */
	private static double number(String s) {
		try {
			return Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	/** A shared coordinate, rounded down; null when it is no number or outside the world (a typo in a party message). */
	private static Integer coord(String s) {
		double v = number(s);
		return Double.isNaN(v) || Math.abs(v) > 30_000_000 ? null : (int) Math.floor(v);
	}

	// ------------------------------------------------------------------------------------------------ rare mobs, the party, warps

	private static String rareMob = "";
	private static long rareAt, sphinxUntil;
	private static Vec3 rarePos;
	private static Vec3 burrowTarget;
	private static boolean burrowTargetEstimated;

	/** Only suggest a warp when the closest enabled landing point saves enough distance. */
	private static DianaFacts.Warp warpFor(Vec3 me, Vec3 to) {
		DianaFacts.Warp warp = nearestWarp(to);
		return warp != null && savedDistance(warp, me, to) >= GlassConfig.get().dianaWarpMin ? warp : null;
	}

	private static double savedDistance(DianaFacts.Warp warp, Vec3 me, Vec3 to) {
		return me.distanceTo(to) - Math.sqrt(warp.distanceSquared(to));
	}

	private static DianaFacts.Warp nearestWarp(Vec3 to) {
		GlassConfig cfg = GlassConfig.get();
		return DianaFacts.nearestWarp(to, name -> switch (name) {
			case "hub" -> cfg.dianaWarpHub;
			case "castle" -> cfg.dianaWarpCastle;
			case "crypt" -> cfg.dianaWarpCrypt;
			case "da" -> cfg.dianaWarpDa;
			case "museum" -> cfg.dianaWarpMuseum;
			case "wizard" -> cfg.dianaWarpWizard;
			case "stonks" -> cfg.dianaWarpStonks;
			case "taylor" -> cfg.dianaWarpTaylor;
			default -> false;
		});
	}

	/** The mobs your party shared (events/DianaParty): only in the Hub. */
	public static void emitTarget() {
		if (!GlassConfig.get().diana) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !inHub()) return;
		DianaParty.emit(mc, System.currentTimeMillis());
	}

	/** The rare mob you dug out in the last five minutes ("" - none): its health is yours to tell. */
	static void sharedMobDied(String mob) {
		if (mob.equals(rareMob)) { rareMob = ""; rarePos = null; rareAt = 0; }
	}

	static String myRare(long now) {
		return now - rareAt < 300_000 ? rareMob : "";
	}

	/** The key that tells the party, as "[M]" - or the command when no key is set. */
	private static String shareKey() {
		Integer k = GlassConfig.get().keybinds == null ? null : GlassConfig.get().keybinds.get("@dianaShare");
		if (k == null || k < 0) return "/sg diana share";
		return "[" + com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString() + "]";
	}

	/** The all-time numbers as the profile on the service keeps them (roles/RolesCloud): counts only, with the profit at today's prices. */
	public static com.google.gson.JsonObject cloudNumbers() {
		com.google.gson.JsonObject o = new com.google.gson.JsonObject();
		o.addProperty("burrows", total.burrows);
		o.addProperty("mobs", total.mobs);
		o.addProperty("coins", Math.round(total.coins));
		o.addProperty("playMs", total.activeMs + tail(System.currentTimeMillis()));
		o.addProperty("bestMf", Math.max(0, total.bestMf));
		double profit = total.coins;
		for (Map.Entry<String, Long> e : total.loot.entrySet()) profit += dev.skyglass.track.Tracker.price(e.getKey()) * e.getValue();
		o.addProperty("profit", Math.round(profit));
		o.add("rare", GSON.toJsonTree(total.rare));
		o.add("since", GSON.toJsonTree(total.since));
		o.add("loot", GSON.toJsonTree(total.loot));
		o.add("sinceDrop", GSON.toJsonTree(total.sinceDrop));
		o.add("mobKinds", GSON.toJsonTree(total.mobKinds));
		return o;
	}

	/** What the achievements look at (roles/Achievements). */
	public static dev.skyglass.roles.Achievements.Numbers achievementNumbers(boolean styled) {
		boolean all = true;
		for (String r : RARE) all &= total.rare.getOrDefault(r, 0L) > 0;
		return new dev.skyglass.roles.Achievements.Numbers(total.burrows, total.rare.getOrDefault("Minos Inquisitor", 0L), total.loot.getOrDefault(DianaRewards.CHIMERA, 0L),
				total.loot.getOrDefault(DianaRewards.FEATHER, 0L), all, styled);
	}

	private static String clock(long ms) {
		long secs = ms / 1000;
		return (secs >= 3600 ? secs / 3600 + "h " : "") + (secs / 60 % 60) + "m";
	}

	/**
	 * The answer to a party command (asked for, 1.12.2026: "!playtime, burrows die Stunde, since inq, since chim ... wie SBO"): one
	 * line from your own all-time numbers, or null for a word that is no command of ours.
	 */
	static String partyReply(String cmd) {
		long now = System.currentTimeMillis();
		long ms = total.activeMs + tail(now);
		double hours = ms / 3_600_000.0;
		String perHourOk = ms >= 60_000 ? "" : null;
		long inqs = total.rare.getOrDefault("Minos Inquisitor", 0L), chims = total.loot.getOrDefault(DianaRewards.CHIMERA, 0L);
		switch (cmd) {
			case "playtime", "time":
				return "Diana playtime: " + clock(ms);
			case "burrows", "burrow":
				return "Burrows: " + fmt(total.burrows) + (perHourOk != null ? " (" + fmt(Math.round(total.burrows / hours)) + "/h)" : "");
			case "mobs", "mob":
				return "Mobs: " + fmt(total.mobs) + (perHourOk != null ? " (" + fmt(Math.round(total.mobs / hours)) + "/h)" : "");
			case "since", "inq", "inquis":
				return "Inquisitors: " + fmt(inqs) + " - " + fmt(total.since.getOrDefault("Minos Inquisitor", 0L)) + " mobs since the last";
			case "chim", "chimera":
				return "Chimeras: " + fmt(chims) + " from " + fmt(inqs) + " Inquisitors - " + fmt(total.sinceDrop.getOrDefault(DianaRewards.CHIMERA, 0L)) + " Inquisitors since the last";
			case "sphinx", "king", "manti", "manticore": {
				String mob = cmd.equals("sphinx") ? "Sphinx" : cmd.equals("king") ? "King Minos" : "Manticore";
				return mob + ": " + fmt(total.rare.getOrDefault(mob, 0L)) + " - " + fmt(total.since.getOrDefault(mob, 0L)) + " mobs since the last";
			}
			case "stick", "relic", "wool", "crown", "core", "stinger", "food": {
				String word = cmd.equals("core") ? "manti" : cmd;
				for (String[] d : DianaFacts.BIG_DROPS) {
					if (!d[2].toLowerCase(Locale.ROOT).contains(word)) continue;
					return d[2] + ": " + fmt(total.loot.getOrDefault(d[0], 0L)) + " - " + fmt(total.sinceDrop.getOrDefault(d[0], 0L)) + " " + d[1] + "s since the last";
				}
				return null;
			}
			case "feathers", "feather":
				return "Griffin Feathers: " + fmt(total.loot.getOrDefault(DianaRewards.FEATHER, 0L));
			case "profit":
				return "Diana profit this session: " + Prices.fmt(MONEY.profit()) + (MONEY.perHour() > 0 ? " (" + Prices.fmt(MONEY.perHour()) + "/h)" : "");
			case "stats", "diana":
				return "Diana: " + clock(ms) + ", " + summary(total);
			case "sg", "skyglass":
				return "SkyGlass Diana: !playtime !burrows !mobs !since !chim !stick !relic !feathers !profit !stats";
			default:
				return null;
		}
	}

	/** /skyglass diana share: one party line with where your rare mob is (the format every Diana mod reads). Only on your word. */
	public static String share() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		if (mc.player == null || rareMob.isEmpty() || rarePos == null || now - rareAt > 300_000) return no("You dug out no rare mob in the last five minutes.");
		mc.player.connection.sendCommand("pc x: " + (int) Math.floor(rarePos.x) + ", y: " + (int) Math.floor(rarePos.y) + ", z: " + (int) Math.floor(rarePos.z) + " | " + rareMob + DianaParty.serverSuffix(dev.skyglass.board.ModApi.server()));
		DianaParty.ownShare(rareMob, rarePos, now);
		DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.8f);
		return "Told your party where the " + rareMob + " is.";
	}

	/** The warp worth taking to the place the way leads to (your warps, the blocks it has to save), what it saves, since when. */
	private static DianaFacts.Warp hint;
	private static long hintAt, hintSince, hintSaved;

	/** The key the warp is on, as "[Z]" - or the command when no key is set. */
	private static String warpKey() {
		Integer k = GlassConfig.get().keybinds == null ? null : GlassConfig.get().keybinds.get("@dianaWarp");
		if (k == null || k < 0) return "/sg diana warp";
		return "[" + com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString() + "]";
	}

	/** A key or command of yours that could do nothing: a low tone with its answer. */
	private static String no(String answer) {
		DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f);
		return answer;
	}

	/** The place to dig you last reached (its tone is played once). */
	private static Vec3 arrived;

	/** /skyglass diana warp: the enabled warp with the closest landing point to the selected destination. */
	public static String warp() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !inHub()) return no("This is for the Hub.");
		long now = System.currentTimeMillis();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana) return no("Diana is disabled.");
		syncGuessLevel(mc);
		pick(cfg, mc.player.position(), now);
		Vec3 target = DianaParty.latest(now);
		String targetName = DianaParty.latestName(now);
		Vec3 destination = burrowTarget != null ? burrowTarget : target;
		if (destination == null) return no("No reachable burrow or shared mob is marked.");
		DianaFacts.Warp w = nearestWarp(destination);
		if (w == null) return no("Enable a Diana warp in settings first.");
		mc.player.connection.sendCommand("warp " + w.command());
		DianaScan.tone(net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, 1.2f);
		String label = burrowTarget != null ? burrowTargetEstimated ? "estimated burrow" : "burrow" : targetName;
		return "Requested warp to " + w.name() + " · " + Math.round(Math.sqrt(w.distanceSquared(destination))) + " blocks from the " + label + ".";
	}

	// ------------------------------------------------------------------------------------------------ numbers (D4)

	/** This event's numbers: all time minus where all time stood when the event began. */
	private static Stats event() {
		Stats e = new Stats();
		e.burrows = total.burrows - eventBase.burrows;
		e.mobs = total.mobs - eventBase.mobs;
		e.coins = total.coins - eventBase.coins;
		minus(total.rare, eventBase.rare, e.rare);
		minus(total.loot, eventBase.loot, e.loot);
		minus(total.mobKinds, eventBase.mobKinds, e.mobKinds);
		return e;
	}

	private static void minus(Map<String, Long> a, Map<String, Long> b, Map<String, Long> out) {
		for (Map.Entry<String, Long> en : a.entrySet()) {
			long v = en.getValue() - b.getOrDefault(en.getKey(), 0L);
			if (v > 0) out.put(en.getKey(), v);
		}
	}

	/** "1,204 burrows, 880 mobs, 9 Minos Inquisitor, 1 Chimera, 2.1M coins dug out". */
	private static String summary(Stats s) {
		StringBuilder b = new StringBuilder(fmt(s.burrows) + " burrows, " + fmt(s.mobs) + " mobs");
		for (String r : RARE) {
			long n = s.rare.getOrDefault(r, 0L);
			if (n > 0) b.append(", ").append(n).append(' ').append(r);
		}
		for (String[] d : DianaFacts.BIG_DROPS) {
			long n = s.loot.getOrDefault(d[0], 0L);
			if (n > 0) b.append(", ").append(n).append(' ').append(d[2]);
		}
		if (s.coins > 0) b.append(", ").append(Prices.fmt(s.coins)).append(" coins dug out");
		return b.toString();
	}

	/** /skyglass diana stats: the session, this event and all time, and how long each big drop has been waited for. */
	public static List<String> stats() {
		List<String> out = new ArrayList<>();
		out.add("Session: " + summary(session));
		out.add("This event: " + summary(event()));
		out.add("All time: " + summary(total));
		total.loot.entrySet().stream().filter(e -> e.getValue() > 0)
				.sorted(java.util.Comparator.comparing(e -> lootName(e.getKey(), NAMES.get(e.getKey()))))
				.forEach(e -> out.add("Loot · " + lootName(e.getKey(), NAMES.get(e.getKey())) + " ×" + fmt(e.getValue())));
		List<String> waits = new ArrayList<>();
		for (String[] d : DianaFacts.BIG_DROPS) {
			long n = total.sinceDrop.getOrDefault(d[0], 0L);
			if (n > 0) waits.add(n + " " + d[1] + " since " + d[2]);
		}
		if (!waits.isEmpty()) out.add("Waiting: " + String.join(" · ", waits));
		if (total.bestMf > 0) out.add("Best Magic Find on a big drop: " + total.bestMf + "% (" + total.bestMfItem + ")");
		return out;
	}

	/** /skyglass diana events: the events before this one, the newest first. */
	public static List<String> events() {
		return past.isEmpty() ? List.of("No earlier event kept yet - the list starts with this one.") : List.copyOf(past);
	}

	/** The best Magic Find a big drop came with (for the chances when none is given). */
	public static long bestMf() {
		return total.bestMf;
	}

	/** /skyglass diana reset: a new session (the all-time numbers stay). */
	public static String reset() {
		session = new Stats();
		MONEY.reset();
		RECEIPTS.clear();
		DianaRewardsFx.reset();
		activeMs = 0;
		chainNow = chainMax = 0;
		OPEN.clear();
		LIT.clear();
		clearGuess();
		cardAt = 0;
		return "Diana: a new session.";
	}

	/**
	 * /skyglass diana reset card (asked for, 1.12.2026: the numbers per hour were wrong - the burrows had been counted long before the
	 * clock was): the card starts at zero, the tracker and the play time. The numbers before are kept beside the file.
	 */
	public static String resetCard() {
		try {
			if (file != null && Files.exists(file)) Files.copy(file, file.resolveSibling("diana-before-reset.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Diana numbers could not be copied: {}", e.toString());
		}
		total = new Stats();
		eventBase = new Stats();
		session = new Stats();
		MONEY.reset();
		RECEIPTS.clear();
		activeMs = 0;
		playAt = 0;
		DianaRewardsFx.reset();
		LIT.clear();
		card = null;
		cardAt = 0;
		save();
		return "Diana: the card starts at zero - tracker and play time. The numbers before are in diana-before-reset.json.";
	}

	// ------------------------------------------------------------------------------------------------ the spade: one use, one block

	/** The spade's particles come every tenth of a second; one much later belongs to another use. */
	private static final long USE_MS = 1500, TRAIL_MS = 4500, POINT_GAP_MS = 300, GUESS_KEEP_MS = 900_000;
	private static long trailAt, lastPointAt, lastUseAt;
	private static final List<double[]> TRAIL = new ArrayList<>();
	private record SpadeUse(long at, Vec3 eye, double[] look) {
	}
	private static final java.util.ArrayDeque<SpadeUse> USES = new java.util.ArrayDeque<>();
	private static SpadeCurve curve;
	private record BurrowClick(BlockPos pos, long at) {
	}
	private static final java.util.ArrayDeque<BurrowClick> BURROW_CLICKS = new java.util.ArrayDeque<>();

	/** A block the spade pointed at: the top centre of it, whether the trail fitted it exactly, and when. */
	private static final class Guess {
		Vec3 pos;
		boolean exact;
		boolean exactTrail;
		long at;
		/** Since when you stand on it (0: you do not). */
		long nearSince;
		/** From an arrow: the other blocks on its line, farther along. */
		final List<Vec3> more = new ArrayList<>(0);
		/** Found while no chain was open: it is a start burrow. */
		boolean start;
		/** An arrow pointed at it: the next burrow of an open chain. */
		boolean arrow;

		/** Whether one of the other blocks on the arrow's line is within {@code r} blocks of a place. */
		boolean has(Vec3 p, double r) {
			for (Vec3 m : more) if (m.distanceToSqr(p) < r * r) return true;
			return false;
		}
	}

	/**
	 * Every block the spade pointed at and that is not dug yet (3.2, asked for: several chains at once - start a few burrows and each
	 * use of the spade adds the burrow it points at). All are marked; the way leads to the nearest.
	 */
	private static final List<Guess> GUESSES = new ArrayList<>();

	/** At most ten guesses are kept (asked for): before an eleventh comes, the oldest one that is not being worked out goes. */
	private static void roomForGuess() {
		while (GUESSES.size() >= DianaPick.MAX_MARKERS) {
			Guess oldest = null;
			for (Guess g : GUESSES) if (g != current && (oldest == null || g.at < oldest.at)) oldest = g;
			if (oldest == null) return;
			GUESSES.remove(oldest);
		}
	}
	/** The guess of the spade use that is running: it moves while more particles come in. */
	private static Guess current;
	private static boolean guessSaid;
	private static Object level;
	private static final DianaHubTerrain HUB_TERRAIN = new DianaHubTerrain();
	private static int terrainCursor, terrainColumn, terrainX, terrainZ;
	private static boolean terrainScanning;
	private static final int TERRAIN_RADIUS = 8;

	private static void spadeUsed(Minecraft mc) {
		syncGuessLevel(mc);
		long now = System.currentTimeMillis();
		// UseBlock and UseItem can both fire for one click; a single queue entry is enough.
		if (now - lastUseAt < 25) return;
		lastUseAt = now;
		DianaScan.recordUse(mc);
		played(now);
		USES.addLast(new SpadeUse(now, mc.player.getEyePosition(), SpadeCurve.look(mc.player.getYRot(), mc.player.getXRot())));
		while (USES.size() > 12) USES.pollFirst();
	}

	private static void syncGuessLevel(Minecraft mc) {
		if (mc.level != level) {
			level = mc.level;
			HUB_TERRAIN.clear();
			terrainCursor = terrainColumn = 0;
			terrainScanning = false;
			clearGuess();
		}
	}

	private static void clearGuess() {
		TRAIL.clear();
		USES.clear();
		lastUseAt = 0;
		GUESSES.clear();
		MARKS.clear();
		ARROW.clear();
		ARROWS.clear();
		curve = null;
		current = null;
		BURROW_CLICKS.clear();
		arrived = null;
		picked = 0;
		burrowTarget = null;
	}

	private static BlockPos recentClick(Minecraft mc, int kind) {
		long now = System.currentTimeMillis();
		while (!BURROW_CLICKS.isEmpty() && now - BURROW_CLICKS.peekFirst().at() > DianaLines.CLICK_MS) BURROW_CLICKS.removeFirst();
		BlockPos best = null;
		int confidence = -1;
		for (BurrowClick click : BURROW_CLICKS) {
			if (mc.player.position().distanceToSqr(topOf(click.pos())) > 12 * 12) continue;
			boolean smoked = DianaScan.recentlyDug(click.pos());
			if (smoked && kind != 1) continue;
			int score = smoked ? 3 : DianaScan.clickConfidence(click.pos(), kind);
			// Prefer a known match. With no particle evidence, use the most recent click.
			if (score > confidence || score == confidence && score == 0) {
				best = click.pos();
				confidence = score;
			}
		}
		return best;
	}

	/**
	 * The guess a click on a burrow belongs to: the one you stand at - or, when none is that near, an arrow's guess that has another
	 * block of its line here (the arrow's burrow was this one, not the block marked first). It is taken out of the list.
	 */
	private static Guess takeGuess(Vec3 me, BlockPos click) {
		Vec3 place = click == null ? me : topOf(click);
		Guess near = null;
		double bd = click == null ? 6 * 6 : 1.5 * 1.5;
		for (Guess g : GUESSES) {
			double d = g.pos.distanceToSqr(place);
			if (d < bd) {
				bd = d;
				near = g;
			}
		}
		if (near == null) for (Guess g : GUESSES) if (g.has(place, click == null ? 5 : 1.5)) near = g;
		if (near != null) {
			GUESSES.remove(near);
			if (near == current) current = null;
		}
		return near;
	}

	/** A burrow was dug: the guess you stand at was for it (the others stay - they are other chains). */
	private static void burrowDug() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			syncGuessLevel(mc);
			BlockPos click = recentClick(mc, 1);
			DianaScan.dug(click, mc.player.position());
			takeGuess(mc.player.position(), click);
			if (click != null) BURROW_CLICKS.removeIf(candidate -> candidate.pos().equals(click));
		}
		burrowTarget = null;
		picked = 0;
	}

	/**
	 * A mob or a treasure came out of the burrow you clicked: the burrow is still there - it has to be clicked again to close it (after
	 * a treasure too: in the recording of 1.12.2026 its particles went on, as a plain burrow's, until the second click). The guess you
	 * stand at becomes that burrow, marked "Close" in its own colour.
	 */
	private static void opened(boolean mob) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		syncGuessLevel(mc);
		Vec3 me = mc.player.position();
		BlockPos click = recentClick(mc, mob ? 2 : 3);
		Guess near = takeGuess(me, click);
		DianaScan.closing(click, near == null ? null : blockUnder(near.pos), me, mob);
		picked = 0;
	}

	static BlockPos blockUnder(Vec3 top) {
		return BlockPos.containing(top.x, top.y - 0.5, top.z);
	}

	private static Vec3 topOf(BlockPos pos) {
		return new Vec3(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
	}

	/** Learn loaded Hub grass gradually, including grass beneath overhangs. Never force-load chunks. */
	private static void cacheHubTerrain(Minecraft mc) {
		syncGuessLevel(mc);
		if (mc.level == null || mc.player == null || !GlassConfig.get().diana || !inHub()) return;
		if (terrainScanning && mc.level.getChunkSource().getChunk(terrainX, terrainZ, false) == null) terrainScanning = false;
		if (!terrainScanning) {
			int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
			int width = TERRAIN_RADIUS * 2 + 1, total = width * width;
			for (int i = 0; i < total; i++) {
				int index = terrainCursor++ % total;
				if (terrainCursor >= total) terrainCursor = 0;
				int x = cx + index % width - TERRAIN_RADIUS, z = cz + index / width - TERRAIN_RADIUS;
				if (!DianaHubTerrain.islandChunk(x,z) || HUB_TERRAIN.scanned(DianaHubTerrain.chunkKey(x,z))
						|| mc.level.getChunkSource().getChunk(x,z,false) == null) continue;
				terrainX = x; terrainZ = z; terrainColumn = 0; terrainScanning = true; break;
			}
		}
		if (!terrainScanning) return;
		// Amortize the complete vertical scan over eight ticks (32 columns each).
		int end = Math.min(256, terrainColumn + 32);
		for (; terrainColumn < end; terrainColumn++) {
			int x = terrainX * 16 + terrainColumn % 16, z = terrainZ * 16 + terrainColumn / 16;
			int high = Math.min(DianaHubTerrain.MAX_Y, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z) - 1);
			for (int y = Math.max(DianaHubTerrain.MIN_Y, mc.level.getMinY()); y <= high; y++) {
				if (!DianaHubTerrain.inside(x,y,z)) continue;
				BlockPos pos = new BlockPos(x,y,z);
				if (mc.level.getBlockState(pos).is(Blocks.GRASS_BLOCK)) diggable(pos, false);
			}
		}
		if (terrainColumn == 256) {
			HUB_TERRAIN.scannedChunk(DianaHubTerrain.chunkKey(terrainX,terrainZ));
			terrainScanning = false;
			picked = 0;
		}
	}

	/** The solver and ESP share the same island constraint, including unloaded chunks. */
	private static boolean canHold(int x, int y, int z) {
		return diggable(new BlockPos(x,y,z), true);
	}

	/** Validate actual loaded grass. Unknown terrain inside the measured footprint may be estimated. */
	static boolean diggable(BlockPos pos, boolean allowUnloaded) {
		var world = Minecraft.getInstance().level;
		if (world == null || !DianaHubTerrain.inside(pos.getX(),pos.getY(),pos.getZ())
				|| pos.getY() < world.getMinY() || pos.getY() >= world.getMaxY()) return false;
		syncGuessLevel(Minecraft.getInstance());
		if (!world.isLoaded(pos)) return allowUnloaded && HUB_TERRAIN.allowsUnloaded(pos.getX(),pos.getY(),pos.getZ(),pos.asLong());
		BlockPos above = pos.above();
		var state = world.getBlockState(above);
		boolean valid = world.getBlockState(pos).is(Blocks.GRASS_BLOCK)
				&& state.getFluidState().isEmpty() && state.getCollisionShape(world, above).isEmpty();
		HUB_TERRAIN.observe(pos.asLong(), valid, valid && world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) == pos.getY() + 1);
		return valid;
	}

	private static boolean validGuess(Vec3 top, boolean exactTrail) {
		BlockPos pos = blockUnder(top);
		return diggable(pos, true) && !DianaScan.recentlyDug(pos);
	}

	private static boolean visibleGuess(Guess guess) {
		return validGuess(guess.pos, guess.exactTrail);
	}

	/**
	 * The spade's trail (D2b): dripping lava, two per packet at speed -0.5, one every tenth of a second, on a curve that ends on the
	 * burrow ({@link SpadeCurve}). From the fourth particle on the block is worked out - and set right if a later particle says so.
	 */
	public static void onParticle(ClientboundLevelParticlesPacket packet) {
		if (packet.getParticle().getType() == ParticleTypes.DUST) {
			arrowParticle(packet);
			return;
		}
		if (packet.getParticle().getType() != ParticleTypes.DRIPPING_LAVA || packet.getCount() != 2 || packet.getMaxSpeed() != -0.5f) return;
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (mc.player == null || !cfg.diana || !cfg.dianaGuess || !inHub()) return;
		syncGuessLevel(mc);
		long now = System.currentTimeMillis();
		double[] p = {packet.getX(), packet.getY(), packet.getZ()};
		double[] last = TRAIL.isEmpty() ? null : TRAIL.get(TRAIL.size() - 1);
		double stepSquared = last == null ? Double.POSITIVE_INFINITY : new Vec3(p[0], p[1], p[2]).distanceToSqr(last[0], last[1], last[2]);
		boolean continuous = now - trailAt <= TRAIL_MS && now - lastPointAt <= POINT_GAP_MS && stepSquared <= 3 * 3;
		if (continuous && stepSquared == 0) return;
		if (!continuous) {
			if (!startTrail(p, now)) return;
		}
		TRAIL.add(p);
		lastPointAt = now;
		if (TRAIL.size() < 3 || current != null && current.exact && TRAIL.size() > 12) return;
		SpadeCurve.Result r = curve.solve(TRAIL, Diana::canHold);
		if (r == null || r.error() > 0.05 || !r.exact() && TRAIL.size() < 4) return;
		Vec3 at = new Vec3(r.x() + 0.5, r.y() + 1, r.z() + 0.5);
		boolean exactTrail = r.exact() && TRAIL.size() >= 6;
		if (!validGuess(at, exactTrail) || DianaScan.at(at)) return;
		if (current == null) { // this use's guess: the one already standing there (or an arrow's whose line holds this block), or a new one
			for (Guess g : GUESSES) if (g.pos.distanceToSqr(at) < 2 * 2 || g.has(at, 2)) current = g;
			if (current == null) {
				roomForGuess();
				GUESSES.add(current = new Guess());
				current.start = openChains(now) == 0; // no chain open: what the spade finds is a start burrow
			}
		}
		current.pos = at;
		current.exact = r.exact();
		current.exactTrail = exactTrail;
		current.at = now;
		current.nearSince = 0;
		picked = 0;
		if (current.exact) current.more.clear(); // the spade names the block: the arrow's other blocks are off
		if (!guessSaid && (current.exact || TRAIL.size() >= 6)) { // said once per use, when it is sure (or as sure as it gets)
			guessSaid = true;
			picked = 0;
			DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f); // the spade found its burrow
			// no title for it (asked for: too much on the screen) - the tone, the box and the way say it
		}
	}

	/** Match a trail to its first particle, so clicks with no reply never reset a trail already in flight. */
	private static boolean startTrail(double[] first, long now) {
		while (!USES.isEmpty() && now - USES.peekFirst().at() > USE_MS) USES.pollFirst();
		SpadeUse match = null;
		double[] look = null;
		double best = 0.35;
		Vec3 start = new Vec3(first[0], first[1], first[2]);
		for (SpadeUse use : USES) {
			Vec3 offset = start.subtract(use.eye());
			double distance = offset.length();
			if (distance < 0.5 || distance > 1.5) continue;
			double[] aim = use.look();
			double agreement = (offset.x * aim[0] + offset.y * aim[1] + offset.z * aim[2]) / distance;
			double score = Math.abs(distance - 1) + 0.25 * (1 - agreement);
			if (score <= best) {
				match = use;
				best = score;
				look = Math.abs(distance - 1) < 0.03 ? new double[] {offset.x / distance, offset.y / distance, offset.z / distance} : aim;
			}
		}
		if (match == null) return false;
		while (USES.peekFirst() != match) USES.removeFirst();
		USES.removeFirst();
		TRAIL.clear();
		trailAt = now;
		curve = new SpadeCurve(first, look);
		current = null;
		guessSaid = false;
		return true;
	}

	// ------------------------------------------------------------------------------------------------ the arrow: no spade needed

	private static final List<double[]> ARROW = new ArrayList<>();
	/** The arrows that are worked out (the block they stand above -> when): an arrow is drawn many times, and several at once. */
	private static final Map<Long, Long> ARROWS = new HashMap<>();
	private static long arrowAt, arrowKey;
	private static int arrowMin;
	private static boolean arrowSkip;

	/**
	 * The arrow above a burrow you closed (asked for: the next burrow at once, without using the spade again): its dust comes several
	 * times a second, all of one arrow in the same moment - the first particle one block above the burrow, the first twelve the shaft.
	 * Each arrow is worked out once ({@link DianaArrow}), also when several chains have theirs up at the same time; the block it points
	 * at is marked like one the spade found.
	 */
	private static void arrowParticle(ClientboundLevelParticlesPacket packet) {
		if (packet.getCount() != 0 || packet.getMaxSpeed() != 1f) return;
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana || !cfg.dianaGuess) return;
		syncGuessLevel(Minecraft.getInstance());
		long now = System.currentTimeMillis();
		double x = packet.getX(), y = packet.getY(), z = packet.getZ();
		if (DianaArrow.origin(x, y, z)) { // every arrow begins here
			ARROW.clear();
			arrowAt = now;
			arrowMin = DianaArrow.minBlocks(packet.getXDist(), packet.getYDist());
			arrowKey = net.minecraft.core.BlockPos.asLong((int) Math.floor(x), (int) Math.round(y), (int) Math.floor(z));
			Long done = ARROWS.get(arrowKey);
			arrowSkip = done != null && now - done < 600_000;
		} else if (ARROW.isEmpty() || ARROW.size() >= DianaArrow.SHAFT || now - arrowAt > 100) return;
		if (arrowSkip) return;
		ARROW.add(new double[] {x, y, z});
		if (ARROW.size() < DianaArrow.SHAFT) return;
		if (!DianaArrow.shaft(ARROW) || !inHub()) return; // other dust
		if (ARROWS.size() > 64) ARROWS.clear();
		ARROWS.put(arrowKey, now);
		List<DianaArrow.Result> on = DianaArrow.solve(ARROW, arrowMin, Diana::canHold);
		if (on.isEmpty()) return;
		// of the blocks on its line: the one that is marked already (the spade found it, or its own particles show it) - else the nearest
		Vec3 at = null;
		Guess guess = null;
		List<Vec3> all = new ArrayList<>(Math.min(8, on.size()));
		for (int i = 0; i < on.size() && i < 8; i++) all.add(new Vec3(on.get(i).x() + 0.5, on.get(i).y() + 1, on.get(i).z() + 0.5));
		for (Vec3 c : all) {
			if (DianaScan.near(c, 2)) return; // the burrow itself is known: nothing to guess
			for (Guess o : GUESSES) if (guess == null && o.pos.distanceToSqr(c) < 2 * 2) {
				guess = o;
				at = o.exact ? o.pos : c;
			}
		}
		if (guess == null) {
			roomForGuess();
			GUESSES.add(guess = new Guess());
			at = all.get(0);
		}
		boolean known = guess.exact && !guess.arrow && guess.pos == at; // the spade named the block already
		guess.pos = at;
		guess.arrow = true;
		guess.start = false;
		guess.at = now;
		guess.nearSince = 0;
		guess.more.clear(); // the other blocks on the arrow's line, farther along: tried when this one turns out to be empty
		if (!known) {
			guess.exact = all.size() == 1;
			for (Vec3 c : all) if (c.distanceToSqr(at) > 1) guess.more.add(c);
		}
		picked = 0;
		DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.5f);
	}

	// ------------------------------------------------------------------------------------------------ the places, their order, the way

	/** One marked place as it is drawn: worked out ten times a second, drawn every frame. */
	private static final class Mark {
		AABB box;
		Vec3 top, beamTop, labelAt;
		String label;
		int rgb, alpha;
		boolean loaded, closing, mobOpened;
		long key;
		GizmoStyle boxStyle;
	}

	private static final List<DianaPick.Spot> SPOTS = new ArrayList<>();
	private static final List<Mark> MARKS = new ArrayList<>();
	private static long picked;
	/** How high the line above a marked burrow goes. */
	private static final double BEAM = 90;

	/**
	 * The places to dig, all marked and ordered by distance ({@link DianaPick}): the burrows whose particles were seen and
	 * the blocks the spade and the arrows pointed at. A guess goes when the burrow itself shows up next to it, when it is old, or when
	 * you held the spade next to it and no burrow sent its particles (an arrow's guess then moves to the next block on its line).
	 */
	private static void pick(GlassConfig cfg, Vec3 me, long now) {
		boolean spade = DianaScan.spadeHeld(now, 0);
		for (int i = GUESSES.size() - 1; i >= 0; i--) {
			Guess g = GUESSES.get(i);
			boolean there = cfg.dianaBurrows && (g.exact ? DianaScan.at(g.pos) : DianaScan.near(g.pos, 2));
			if ((g != current || now - lastPointAt > POINT_GAP_MS) && spade && !there && Minecraft.getInstance().level.isLoaded(blockUnder(g.pos)) && g.pos.distanceToSqr(me) < 6 * 6) {
				if (g.nearSince == 0) g.nearSince = now;
			} else g.nearSince = 0;
			boolean empty = g.nearSince > 0 && now - g.nearSince > DianaScan.GONE_MS;
			boolean blocked = !validGuess(g.pos, g.exactTrail);
			if ((empty || blocked) && !g.more.isEmpty()) {
				g.more.removeIf(candidate -> !validGuess(candidate, false));
				if (!g.more.isEmpty()) {
					g.pos = g.more.remove(0);
					g.exact = g.more.isEmpty();
					g.exactTrail = false;
					g.nearSince = 0;
					g.at = now;
					continue;
				}
			}
			if (there || empty || blocked || now - g.at > GUESS_KEEP_MS) {
				GUESSES.remove(i);
				if (g == current) current = null;
			}
		}
		SPOTS.clear();
		if (cfg.dianaBurrows || cfg.dianaGuess) DianaScan.spots(SPOTS, cfg.dianaBurrows);
		int open = openChains(now), theirs = 0; // how many of the open chains have their next burrow known
		for (DianaPick.Spot s : SPOTS) if (!s.start) theirs++;
		if (cfg.dianaGuess) {
			for (Guess g : GUESSES) if (g.arrow && visibleGuess(g)) theirs++;
			java.util.Set<Long> seen = new java.util.HashSet<>();
			for (DianaPick.Spot s : SPOTS) seen.add(s.key);
			for (Guess g : GUESSES) {
				if (!visibleGuess(g)) continue;
				BlockPos block = blockUnder(g.pos);
				long key = block.asLong();
				if (!seen.add(key)) continue;
				DianaPick.Spot s = new DianaPick.Spot();
				s.x = g.pos.x;
				s.y = g.pos.y;
				s.z = g.pos.z;
				// what the spade found is a start burrow when no chain was open - or when every open chain's burrow is known already
				s.start = !g.arrow && (g.start || theirs >= open);
				s.sure = g.exact;
				s.key = key;
				// Unloaded candidates inside the measured footprint are shown with a question mark.
				SPOTS.add(s);
			}
		}
		DianaPick.select(SPOTS, me.x, me.y, me.z, open, cfg.dianaMaxChains, cfg.dianaMaxShown, cfg.dianaPrefer);
		if (SPOTS.isEmpty()) burrowTarget = null;
		else {
			DianaPick.Spot s = SPOTS.get(0);
			if (burrowTarget == null || burrowTarget.x != s.x || burrowTarget.y != s.y || burrowTarget.z != s.z) {
				burrowTarget = new Vec3(s.x, s.y, s.z);
			}
		}
		burrowTargetEstimated = burrowTarget != null && (!SPOTS.get(0).sure
				|| !Minecraft.getInstance().level.isLoaded(blockUnder(burrowTarget)));
		DianaFacts.Warp w = burrowTarget != null ? warpFor(me, burrowTarget) : null;
		if (w != null) {
			if (hint != w) {
				hintSince = now;
				cardAt = 0; // the card shows it at once
			}
			hintSaved = Math.round(savedDistance(w, me, burrowTarget));
			hintAt = now;
		} else if (hint != null) cardAt = 0;
		hint = w;
		int n = SPOTS.size();
		MARKS.clear();
		for (int i = 0; i < n; i++) {
			DianaPick.Spot s = SPOTS.get(i);
			Mark m = new Mark();
			boolean first = i == 0;
			// asked for: a mob fox red, a treasure gold, everything else (a start, a burrow whose kind is not known yet) blue
			m.rgb = s.closing ? DianaScan.CLOSE : s.kind == 2 ? DianaScan.MOB : s.kind == 3 ? DianaScan.TREASURE : DianaScan.START;
			m.alpha = first ? 0xF0 : s.sure ? 0xB0 : 0x80;
			m.top = new Vec3(s.x, s.y, s.z);
			m.key = s.key;
			m.closing = s.closing;
			m.mobOpened = s.mobOpened;
			m.loaded = Minecraft.getInstance().level.isLoaded(blockUnder(m.top));
			m.box = new AABB(s.x - 0.5, s.y - 1, s.z - 0.5, s.x + 0.5, s.y, s.z + 0.5);
			m.boxStyle = GizmoStyle.strokeAndFill(m.alpha << 24 | m.rgb, first ? 2.8f : 2f, (m.alpha / 3) << 24 | m.rgb);
			m.beamTop = s.closing ? null : m.top.add(0, BEAM, 0);
			m.labelAt = new Vec3(s.x, s.y + 1.6, s.z);
			String what = s.closing ? "Close" : s.kind == 2 ? "Mob" : s.kind == 3 ? "Treasure" : s.start ? "Start" : "Burrow";
			m.label = (first ? "Next: " : "") + what + (s.sure && m.loaded ? "" : "?") + "  " + Math.round(s.dist) + "m"
					+ (first && w != null ? "  ·  warp " + w.name() + " " + warpKey() : "");
			MARKS.add(m);
		}
	}

	/**
	 * The places to dig: all known targets, each loaded place with a box and a line in the burrow's colour
	 * (a mob fox red, a treasure gold, the rest blue) and what it is with how far - and the way to the first of them. Only in the Hub.
	 */
	public static void emit() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana || !cfg.dianaGuess && !cfg.dianaBurrows) { MARKS.clear(); return; }
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || !inHub()) return;
		syncGuessLevel(mc);
		long now = System.currentTimeMillis();
		Vec3 me = mc.player.position();
		if (now - picked >= 100) {
			picked = now;
			pick(cfg, me, now);
		}
		if (MARKS.isEmpty()) return;
		for (int i = 0; i < MARKS.size(); i++) {
			Mark m = MARKS.get(i);
			// Do not draw a physical block at an unverified location. The HUD still marks it.
			if (!m.loaded) continue;
			Gizmos.cuboid(m.box, m.boxStyle).setAlwaysOnTop();
			if (m.beamTop != null && DianaLines.beam(m.closing, m.mobOpened, pendingClick(m.key, now), m.top.distanceToSqr(me))) {
				Gizmos.line(m.top, m.beamTop, m.alpha << 24 | m.rgb, i == 0 ? 6f : 4f).setAlwaysOnTop();
			}
		}
		Mark next = MARKS.get(0);
		if (next.loaded && next.top.distanceTo(me) <= 3) { // you are there: one soft tone per place
			if (arrived == null || arrived.distanceToSqr(next.top) > 1) {
				arrived = next.top;
				DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HARP.value(), 1.8f);
			}
		} else {
			if (arrived != null && arrived.distanceToSqr(me) > 8 * 8) arrived = null;
			if (DianaLines.path(next.mobOpened, pendingClick(next.key, now)))
				way(mc, next.top, cfg.dianaRainbow, next.rgb); // only the nearest, never back to an opened mob burrow
		}
	}

	/** A dig attempt hides that block's lines immediately; a missing server reply lets them return. */
	private static boolean pendingClick(long key, long now) {
		for (BurrowClick click : BURROW_CLICKS) {
			if (DianaLines.pending(key, click.pos().asLong(), now - click.at())) return true;
		}
		return false;
	}

	private static final int WAY_PIECES = 28;

	/**
	 * The way to the next place to dig (3.2, asked for): an arc from just under your crosshair up and over to the target - no straight line - as thick
	 * as the commission path, always in the colour of the burrow it leads to. It starts at the camera's place of this very frame (not
	 * the player's place of the last tick), so it glides with you instead of jumping twenty times a second. A soft light runs along
	 * it towards the burrow (not with Effects: Off). 28 short lines. Without the switch: one straight line in the same colour.
	 */
	private static void way(Minecraft mc, Vec3 to, boolean arc, int rgb) {
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		Vec3 look = mc.player.getViewVector(1f);
		double flat = Math.sqrt(look.x * look.x + look.z * look.z);
		// asked for: always on your screen - it starts a little ahead of the camera, just under the crosshair, wherever you look
		// (from the feet it was out of sight as soon as you looked up or away)
		Vec3 from = new Vec3(cam.x + look.x * 1.6, cam.y + look.y * 1.6 - 0.45, cam.z + look.z * 1.6);
		if (!arc) {
			Gizmos.line(from, to, 0xE8000000 | rgb, 8f).setAlwaysOnTop();
			return;
		}
		double dist = from.distanceTo(to);
		// the arc: its highest point above the middle, higher the farther the target (a few blocks at most), a little to your right
		double lift = Math.min(9, 1.2 + dist * 0.12), side = Math.min(4, dist * 0.06);
		Vec3 mid = new Vec3((from.x + to.x) / 2 - (flat > 1e-3 ? look.z / flat * side : 0), (from.y + to.y) / 2 + lift * 2, (from.z + to.z) / 2 + (flat > 1e-3 ? look.x / flat * side : 0));
		boolean fx = !dev.skyglass.gui.Fx.none();
		float run = fx ? (System.currentTimeMillis() % 1800L) / 1800f : 0f;
		Vec3 prev = from;
		for (int i = 1; i <= WAY_PIECES; i++) {
			double t = i / (double) WAY_PIECES, u = 1 - t;
			Vec3 p = new Vec3(u * u * from.x + 2 * u * t * mid.x + t * t * to.x, u * u * from.y + 2 * u * t * mid.y + t * t * to.y, u * u * from.z + 2 * u * t * mid.z + t * t * to.z);
			// the light: brightest where it is right now, running from you to the burrow
			float wave = fx ? Math.max(0f, 1f - Math.abs((float) t - run) * 5f) : 0f;
			Gizmos.line(prev, p, 0xF0000000 | (dev.skyglass.gui.Glass.lighten(rgb, wave * 0.55f) & 0xFFFFFF), 8f).setAlwaysOnTop(); // as thick as the commission path
			prev = p;
		}
	}

	// ------------------------------------------------------------------------------------------------ the card

	private static dev.skyglass.ui.Widget card;
	private static long cardAt;

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		if (!cfg.diana || mc.player == null || mc.level == null || mc.gui.screen() != null || !inHub()) return;
		syncGuessLevel(mc);
		if (cfg.dianaGuess || cfg.dianaBurrows) renderMarkers(g, mc);
		// Marker visibility must not depend on the loot card's activity timer.
		if (lastAt == 0 || now - lastAt > 600_000) return;
		if (card == null || now - cardAt > (MONEY.counting(now) ? 33 : 1000)) card = build(now, mc.font);
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.36f));
		if (dirty && now - savedAt > 30_000) save();
	}


	/** Screen-space ESP: no world-render distance or frustum cutoff. Offscreen targets get directional edge labels. */
	private static void renderMarkers(GuiGraphicsExtractor g, Minecraft mc) {
		if (MARKS.isEmpty()) return;
		var cam = mc.gameRenderer.mainCamera();
		var fw = cam.forwardVector();
		var lv = cam.leftVector();
		Vec3 forward = new Vec3(fw.x(), fw.y(), fw.z()).normalize();
		Vec3 right = new Vec3(-lv.x(), -lv.y(), -lv.z()).normalize();
		Vec3 up = right.cross(forward).normalize();
		double fov = cam.getFov();
		if (fov < 5 || fov > 170) fov = mc.options.fov().get();
		int w = g.guiWidth(), h = g.guiHeight();
		if (w < 40 || h < 40) return;
		// Place nearest first; offset overlapping labels vertically without hiding them.
		List<int[]> used = new ArrayList<>();
		for (int i = 0; i < MARKS.size(); i++) {
			Mark m = MARKS.get(i);
			Vec3 rel = m.labelAt.subtract(cam.position());
			int width = mc.font.width(m.label) + 18;
			DianaEsp.Point p = DianaEsp.project(rel.dot(right), rel.dot(up), rel.dot(forward), fov, w, h, width / 2.0 + 4);
			String label = (p.edge() ? p.arrow() + " " : "") + m.label;
			int tw = mc.font.width(label);
			int x = Math.max(2, Math.min(w - tw - 2, (int) Math.round(p.x()) - tw / 2));
			int y = DianaEsp.freeY(x, tw, (int) Math.round(p.y()) - 4, h, used);
			used.add(new int[] {x - 2, y - 2, x + tw + 2, y + 10});
			g.fill(x - 2, y - 2, x + tw + 2, y + 10, 0xB0101622);
			g.text(mc.font, label, x, y, 0xFF000000 | m.rgb, true);
		}
	}

	private static long savedAt;

	private static int bright(int rgb) {
		return 0xFF000000 | dev.skyglass.gui.Glass.lighten(rgb, 0.2f);
	}

	private static String fmt(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	/** Each rare mob in a colour of its own. */
	private static int rareColor(String mob) {
		return switch (mob) {
			case "Minos Inquisitor" -> 0xFFFFAA00;
			case "Sphinx" -> 0xFFFFE35A;
			case "King Minos" -> 0xFFC77DFF;
			default -> 0xFFFF6A5C; // Manticore
		};
	}

	/**
	 * The card (asked for, 1.12.2026): it never starts over - the big number is everything the ritual ever made you (the coins dug out
	 * and every drop at today's price), counting up as a drop pays in, with the profit per hour and the burrows per hour of all your
	 * digging time under it. Every line is all time too. Like the powder card: each line in its own colour, names bold, side notes in
	 * italics.
	 */
	private static dev.skyglass.ui.Widget build(long now, Font font) {
		cardAt = now;
		long live = tail(now), allMs = total.activeMs + live; // the clock: what is kept plus the part still running
		boolean paused = playAt == 0 || now - playAt > PAUSE_MS;
		MONEY.update(activeMs + live);
		boolean fx = !dev.skyglass.gui.Fx.none();
		// all time: what was there before this session at today's prices, plus what this session made (that part counts up)
		double before = total.coins - session.coins;
		List<Object[]> loot = new ArrayList<>(); // id, count, value
		for (Map.Entry<String, Long> e : total.loot.entrySet()) {
			if (e.getValue() <= 0) continue;
			double price = dev.skyglass.track.Tracker.price(e.getKey());
			before += price * (e.getValue() - session.loot.getOrDefault(e.getKey(), 0L));
			loot.add(new Object[] {e.getKey(), e.getValue(), price * e.getValue()});
		}
		loot.sort(java.util.Comparator.<Object[], Boolean>comparing(row -> !DianaRewards.FEATHER.equals(row[0]))
				.thenComparing(row -> now - LIT.getOrDefault(row[0], 0L) >= 1_500)
				.thenComparing((a, b) -> Double.compare((Double) b[2], (Double) a[2])));
		String shownSession = MONEY.shownText(now); // moves the number on; its value is read below
		double allTime = before + MONEY.profit(), shown = fx ? before + MONEY.shownValue() : allTime;
		double hours = allMs / 3_600_000.0;
		long secs = allMs / 1000;
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("diana", dev.skyglass.ui.Symbols.STAR, GOLD, "Diana", WIDTH)
				.trailing("§o" + (secs >= 3600 ? secs / 3600 + "h " : "") + (secs / 60 % 60) + "m " + (secs % 60 < 10 ? "0" : "") + secs % 60 + "s" + (paused ? " · paused" : ""));
		float fresh = fx ? MONEY.fresh(now) : 0f;
		w.hero(shown >= 100_000_000 ? Prices.fmt(shown) : fmt(Math.round(shown)), "coins")
				.heroColor(dev.skyglass.gui.Glass.lerp(0xFF000000 | 0xFFC94A, 0xFF6BE68A, fresh * 0.8f));
		w.caption(allMs < 60_000 ? "§oall time  ·  per hour after the first minute"
				: "§oall time  ·  §6" + Prices.fmt(allTime / hours) + "/h§7§o  ·  §a" + fmt(Math.round(total.burrows / hours)) + " burrows/h");
		if (GlassConfig.get().mmmGoals) {
			float progress = MONEY.shownGoalProgress(fx);
			w.bar(null, "§oSession goal", 0xFFFFC93A, Prices.fmt(MONEY.shownGoal(fx)),
					Math.round(progress * 100) + "%", progress, GOLD);
		}
		long flashAt = DianaRewardsFx.flashAt();
		if (flashAt > 0 && now - flashAt < 1500) w.flash(flashAt, GOLD);
		String chain = chainMax > 0 && now - chainAt < 600_000 ? "chain " + chainNow + "/" + chainMax : "";
		w.row(null, "§lBurrows", 0xFF6BE68A, fmt(total.burrows), allMs >= 60_000 ? "§o" + fmt(Math.round(total.burrows / hours)) + "/h" : "");
		// the warp worth taking to the place the way leads to (asked for: shown, with its key)
		if (hint != null && now - hintAt < 2000) w.row(null, "§lWarp " + hint.name(), 0xFF55E6FF, warpKey(), "§osaves " + hintSaved + "m").lit(hintSince);
		int open = openChains(now);
		if (!chain.isEmpty()) w.bar(null, "§oChain", chainNow >= chainMax ? 0xFFFFD25A : 0xFF9FE7FF, chainNow + "/" + chainMax, open > 1 ? "§o" + open + " open" : "",
				chainNow / (float) Math.max(1, chainMax), chainNow >= chainMax ? 0xFFD25A : 0x9FE7FF);
		w.row(null, "§lMobs", 0xFFFF8A80, fmt(total.mobs), allMs >= 60_000 ? "§o" + fmt(Math.round(total.mobs / hours)) + "/h" : "");
		for (String r : RARE) { // the four rare ones, each in its colour: how many, and how many mobs since the last
			long n = total.rare.getOrDefault(r, 0L), since = total.since.getOrDefault(r, 0L);
			if (n == 0 && since == 0 && !r.equals("Minos Inquisitor")) continue;
			w.row(null, "§l" + r, n > 0 ? rareColor(r) : 0xFFC9D3E3, n + "×", "§o" + since + " since").lit(LIT.getOrDefault(r, 0L));
		}
		long inqs = total.rare.getOrDefault("Minos Inquisitor", 0L), sinceChim = total.sinceDrop.getOrDefault(DianaRewards.CHIMERA, 0L);
		if (inqs > 0 && sinceChim > 0) w.row(null, "§oInquisitors since Chimera", sinceChim >= 40 ? 0xFFFF6A5C : 0xFFFFD25A, String.valueOf(sinceChim), "");
		if (total.coins > 0) w.row(null, "§lCoins dug out", 0xFFFFC93A, Prices.fmt(total.coins), "").lit(LIT.getOrDefault("coins", 0L));
		String crown = crown();
		if (!crown.isEmpty()) w.row(null, "§oCrown of Avarice", 0xFFFFD25A, crown, "§ocollected");
		// the loot of all time, the most valuable first, each bold in its rarity's colour
		int max = Math.max(3, GlassConfig.get().profitItems), shownRows = 0, rest = 0;
		double restValue = 0;
		for (Object[] l : loot) {
			String id = (String) l[0];
			double value = (Double) l[2];
			if (shownRows >= max) {
				rest++;
				restValue += value;
				continue;
			}
			shownRows++;
			String name = lootName(id, NAMES.get(id));
			int rgb = dev.skyglass.data.Rarity.rgbOf(Icons.tier(id), 0xFFC94A);
			w.item(Icons.of(id), "§l" + Icons.clean(name), bright(rgb), value >= 1 ? Prices.fmt(value) : "-", "§o" + fmt((Long) l[1]) + "×", dev.skyglass.ui.Ui.LABEL).lit(LIT.getOrDefault(id, 0L));
		}
		if (rest > 0) w.row(null, "§o+ " + rest + " · /sg diana stats", dev.skyglass.ui.Ui.SECONDARY,
				restValue >= 1 ? Prices.fmt(restValue) : "", "", dev.skyglass.ui.Ui.SECONDARY);
		List<String> parts = new ArrayList<>();
		if (total.bestMf > 0) parts.add("§obest MF " + total.bestMf + "% (" + total.bestMfItem + ")");
		if (session.burrows > 0) parts.add("§othis session " + fmt(session.burrows) + " burrows, " + Prices.fmt(MONEY.profit()));
		if (!parts.isEmpty()) w.foot(String.join(" · ", parts));
		return w.layout(font);
	}

	private static net.minecraft.world.item.ItemStack crownStack;
	private static String crownValue = "";
	private static final Pattern CROWN = Pattern.compile("Collected Coins:? ([\\d,.]+[kKmMbB]?)");

	/** The coins the Crown of Avarice on your head has collected, as its own lore says it ("" without the crown). Read once per item. */
	private static String crown() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return "";
		net.minecraft.world.item.ItemStack head = mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
		if (head != crownStack) {
			crownStack = head;
			crownValue = "";
			if (!head.isEmpty() && head.getHoverName().getString().contains("Crown of Avarice")) {
				for (String line : dev.skyglass.data.ItemUtil.lore(head)) {
					Matcher m = CROWN.matcher(line);
					if (m.find()) crownValue = m.group(1);
				}
			}
		}
		return crownValue;
	}

	private static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		if (file == null) return;
		try {
			Saved sv = new Saved();
			sv.total = total;
			sv.eventBase = eventBase;
			sv.eventLastAt = eventLastAt;
			sv.past = past;
			Files.writeString(file, GSON.toJson(sv), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Diana numbers could not be saved: {}", e.toString());
		}
	}

	/** Writes the all-time numbers now (the game is closing). */
	public static void flush() {
		if (playAt > 0) { // the running part of the clock goes into the kept time
			long add = tail(System.currentTimeMillis());
			activeMs += add;
			total.activeMs += add;
			playAt = 0;
			dirty = true;
		}
		if (dirty) save();
	}
}
