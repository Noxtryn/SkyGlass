package dev.skyglass.events;
import com.google.gson.JsonObject;
import dev.skyglass.board.ModApi;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.hud.CrownAvariceHud;
import dev.skyglass.hud.PetHud;
import dev.skyglass.mmm.MoneySession;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.roles.Achievements;
import dev.skyglass.track.Tracker;
import dev.skyglass.util.Mc;
import dev.skyglass.util.Num;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import static dev.skyglass.events.DianaSolver.*;
import static dev.skyglass.events.DianaCard.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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

	static final Pattern SPHINX_OPTION = Pattern.compile("^([ABC])\\) (.+)$");
	static final String[] RARE = {"Minos Inquisitor", "Sphinx", "King Minos", "Manticore"};
	static final int GOLD = 0xFFAA00, WIDTH = 184;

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
		/** The best Magic Find seen for each loot id (for the SBO !mf answer). */
		Map<String, Long> bestMfBy = new HashMap<>();
		/** The time you spent digging (the clock stands still 15 seconds after the last burrow you clicked). */
		long activeMs;
		/**
		 * 6.4, what came from helping others (the way SBO counts it): the rare mobs of theirs you got a loot share for, the big drops among
		 * them (part of {@link #loot} too), and how many such mobs since the last of each.
		 */
		Map<String, Long> mobLs = new HashMap<>(), lootLs = new HashMap<>(), sinceLs = new HashMap<>();
		/** 6.4: how long your own rare mobs took, from digging them out to their death: the best time, all of them together, how many. */
		Map<String, Long> killBest = new HashMap<>(), killSum = new HashMap<>(), kills = new HashMap<>();

		void fill() {
			if (mobLs == null) mobLs = new HashMap<>();
			if (lootLs == null) lootLs = new HashMap<>();
			if (sinceLs == null) sinceLs = new HashMap<>();
			if (killBest == null) killBest = new HashMap<>();
			if (killSum == null) killSum = new HashMap<>();
			if (kills == null) kills = new HashMap<>();
			if (rare == null) rare = new HashMap<>();
			if (since == null) since = new HashMap<>();
			if (loot == null) loot = new HashMap<>();
			if (mobKinds == null) mobKinds = new HashMap<>();
			if (sinceDrop == null) sinceDrop = new HashMap<>();
			if (bestMfBy == null) bestMfBy = new HashMap<>();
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

	static Stats eventBase = new Stats();
	static long eventLastAt;
	static List<String> past = new ArrayList<>();
	/** A new event begins when you have not dug for this long (Diana's term is five days; between two of hers lie weeks). */
	static final long EVENT_GAP_MS = 3L * 24 * 60 * 60 * 1000;

	static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	static final dev.skyglass.mmm.MoneySession MONEY = new dev.skyglass.mmm.MoneySession("Diana", GOLD);
	static Stats session = new Stats(), total = new Stats();
	static Path file;
	static boolean dirty;
	static long lastAt, activeMs, chainAt;
	static int chainNow, chainMax;
	/** 6.2 (asked for): the longest chain the spade in your inventory can make (Ancestral 4, Archaic 6, Deific 8, +2 with Erudite), read from its lore. */
	static int spadeMax;
	/**
	 * The play clock (asked for, 1.12.2026: "nach 15 Sekunden kein Burrow mehr anklicken ... playtime paused"): it runs from one burrow
	 * you clicked (or one use of the spade) to the next and stands still 15 seconds after the last - so burrows per hour are per hour
	 * of digging, not of standing around. {@code playAt}: the last such moment (0: none).
	 */
	static final long PAUSE_MS = 15_000;
	static long playAt;

	/** True while the Diana activity clock is still running (15 seconds after the last burrow action). */
	public static boolean burrowActive(long now) {
		return playAt > 0 && now - playAt < PAUSE_MS;
	}
	/** The chains that are open, each with how far it is. */
	static final DianaChains CHAINS = new DianaChains();

	/** You clicked a burrow or used the spade: the clock runs on from the last time, by 15 seconds at most. */
	static void played(long now) {
		long add = tail(now);
		activeMs += add;
		total.activeMs += add;
		playAt = now;
		dirty = true;
	}

	/** The part of the clock that is still running: since the last burrow, 15 seconds at most. */
	static long tail(long now) {
		return playAt > 0 ? Math.max(0, Math.min(now - playAt, PAUSE_MS)) : 0;
	}

	/** How many chains are open (begun, not finished and not left lying - see {@link DianaChains}). */
	static int openChains(long now) {
		return CHAINS.open(now);
	}
	static final Map<String, Long> LIT = new HashMap<>();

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
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(DianaSolver::cacheHubTerrain);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(DianaRoll::tick);
		UseItemCallback.EVENT.register((player, lvl, hand) -> {
			Minecraft mc = Minecraft.getInstance();
			if (lvl.isClientSide() && player == mc.player && hand == InteractionHand.MAIN_HAND && GlassConfig.get().diana && GlassConfig.get().dianaGuess && inHub()) {
				String id = SbKey.idOf(player.getItemInHand(hand));
				if (id != null && id.endsWith("_SPADE") && (id.startsWith("ANCESTRAL") || id.startsWith("ARCHAIC") || id.startsWith("DEIFIC"))) {
					spadeUsed(mc);
					griffinCheck();
				}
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

	static boolean inHub() {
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
	static boolean active(long now) {
		return lastAt > 0 && now - lastAt < 180_000;
	}

	/** Returns whether Diana owns the reward animation for this server message. */
	private static long griffinWarnedAt;

	/** 5.2 (phase 16): the spade used while another pet than a Griffin is out - one warning, then a pause of two minutes. */
	private static void griffinCheck() {
		if (!GlassConfig.get().dianaGriffinWarn) return;
		String pet = dev.skyglass.hud.PetHud.activeName();
		long now = System.currentTimeMillis();
		if (pet == null || pet.isEmpty() || pet.contains("Griffin") || now - griffinWarnedAt < 120_000) return; // not known: no warning
		griffinWarnedAt = now;
		dev.skyglass.gui.LuckShow.alert("NO GRIFFIN", pet + " is out", 0xFF8A5C);
	}

	public static boolean onChat(String t) {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana) return false;
		long now = System.currentTimeMillis();
		if (t.contains("dug out") || t.contains("Griffin") || t.contains("burrow") || t.contains("arrows") || t.startsWith("RARE DROP!") || t.contains("Sphinx")) DianaScan.recordChat(t);
		if (t.startsWith("Poof! You have cleared your griffin burrows")) { // none is left: nothing to mark, no chain open
			CHAINS.clear();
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
				CHAINS.dug(chainNow, chainMax, now);
				picked = 0;
				// asked for: more confirmation - every burrow answers with a tone that climbs with the chain, the last with a title
				if (chainNow >= chainMax) DianaScan.tone(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 1.3f); // no title (asked for)
				else DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f + 1.0f * chainNow / Math.max(1, chainMax));
			} else DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2f); // a line without the chain's count is heard too
			burrowDug(b.group(2) == null ? 0 : chainNow, b.group(2) == null ? 0 : chainMax);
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
				for (String drop : DianaFacts.dropsOf(mob)) st.sinceDrop.merge(drop, 1L, Long::sum);
			}
			boolean rare = rare(mob);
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
					// the one you must not miss: a deep bell and a rising tone, also with the burrow tones off
					mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 1f, 0.6f);
					mc.player.playSound(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, 0.7f, 0.7f);
				}
				if (mob.equals("Sphinx")) sphinxUntil = now + 120_000;
			}
			// your party hears of it at once, when it is a mob you chose (a switch) - else the title says how to tell them
			Minecraft mcp = Minecraft.getInstance();
			if (mcp.player != null) DianaParty.ownMob(mob, mcp.player.position(), now);
			boolean told = DianaParty.dug(mob, now);
			if (rare) DianaColors.title(mob, "", (after > 0 ? "after " + after + " mobs  ·  " : "") + (told ? "your party knows" : shareKey() + " tells your party"));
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
		String helped = PartyTalk.assisted(t);
		if (helped != null) helped(helped, now);
		if (trackingLoot(now)) {
			DianaRewards.Item drop = DianaRewards.mobDrop(t);
			if (drop != null) {
				confirmLoot(drop, now, t);
				return true;
			}
		}
		if (active(now) && now < sphinxUntil) {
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
		// the party (events/DianaParty): a shared mob becomes a waypoint, a "!" command is answered
		DianaParty.News news = DianaParty.onChat(t, now, now - lastAt < 600_000);
		if (news != null) {
			Minecraft mc = Minecraft.getInstance();
			DianaFacts.Warp w = mc.player != null && burrowTarget == null ? warpFor(mc.player.position(), news.pos()) : null;
			DianaColors.title(news.mob(), "", news.who() + "  ·  " + news.coords() + (w != null ? "  ·  warp " + w.name() + " " + warpKey() : ""));
			DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f);
		}
		return false;
	}

	/** Whether a mob is one of the four rare ones. */
	static boolean rare(String mob) {
		for (String r : RARE) if (r.equals(mob)) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ loot shares and kill times (6.4)

	/** What drops within two seconds of a loot share came from the mob you helped with, not from one of yours. */
	private static final long SHARE_MS = 2000;
	private static long shareAt;
	private static String sharedBy = "";

	static boolean sharing(long now) {
		return shareAt > 0 && now - shareAt <= SHARE_MS;
	}

	/** "LOOT SHARE You received ... for assisting Steve!": Steve's rare mob is counted, and its waypoint goes. */
	private static void helped(String who, long now) {
		boolean again = who.equalsIgnoreCase(sharedBy) && sharing(now); // one mob can write a line for each thing it gave
		shareAt = now;
		sharedBy = who;
		if (again || !inHub()) return;
		String mob = DianaParty.assisted(who, now);
		if (mob == null) mob = DianaMobs.fallen(now); // nobody told of it: the one around you that just went down
		if (!rare(mob)) return;
		for (Stats st : new Stats[] {session, total}) {
			st.mobLs.merge(mob, 1L, Long::sum);
			for (String drop : DianaFacts.dropsOf(mob)) if (SboBridge.sharedApart(drop)) st.sinceLs.merge(drop, 1L, Long::sum);
		}
		dirty = true;
		cardAt = 0;
	}

	/** Your own rare mob is down, {@code took} milliseconds after you dug it out (-1: nobody saw it, no time is kept). */
	static void ownMobDown(String mob, long took) {
		if (took <= 0 || !rare(mob)) return;
		long best = total.killBest.getOrDefault(mob, 0L);
		for (Stats st : new Stats[] {session, total}) {
			st.killBest.merge(mob, took, Math::min);
			st.killSum.merge(mob, took, Long::sum);
			st.kills.merge(mob, 1L, Long::sum);
		}
		dirty = true;
		if (!GlassConfig.get().dianaMobs) return;
		DianaColors.title(mob, "down", SboBridge.killTime(took) + (best == 0 ? "" : took < best ? "  ·  new best, was " + SboBridge.killTime(best) : "  ·  best " + SboBridge.killTime(best)));
		DianaScan.tone(net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, best > 0 && took < best ? 1.9f : 1.6f);
	}

	static final DianaRewards.Receipts RECEIPTS = new DianaRewards.Receipts();
	static final Map<String, String> NAMES = new HashMap<>();

	static boolean trackingLoot(long now) {
		return GlassConfig.get().diana && (active(now) || sharing(now)) && inHub();
	}

	/** The quantity gained in inventory or sacks can supplement the reward messages. */
	public static void onItem(String key, String name, long delta) {
		if (delta <= 0 || key == null) return;
		String id = itemKey(key, name);
		if (!DianaRewards.known(id)) return;
		long now = System.currentTimeMillis();
		if (trackingLoot(now)) loot(id, lootName(id, name), RECEIPTS.newAmount(id, delta, false, now), -1, now, null);
	}

	/** Shards can arrive directly in the Hunting Box without going through the inventory. */
	public static boolean onShard(String name, long amount, String key) {
		String id = itemKey(key, name + " Shard");
		long now = System.currentTimeMillis();
		if (!id.startsWith("SHARD_") || !DianaRewards.known(id) || amount <= 0 || !trackingLoot(now)) return false;
		confirmLoot(new DianaRewards.Item(id, name + " Shard", amount, -1), now);
		return true;
	}

	static String itemKey(String key, String name) {
		String id = DianaRewards.canonicalKey(key);
		return DianaRewards.known(id) ? id : DianaRewards.keyForName(name);
	}

	static void confirmLoot(DianaRewards.Item item, long now) { confirmLoot(item, now, null); }

	static void confirmLoot(DianaRewards.Item item, long now, String chat) {
		String id = item.key();
		for (Stats stats : new Stats[] {session, total}) {
			if (item.magicFind() > stats.bestMfBy.getOrDefault(id, 0L)) stats.bestMfBy.put(id, item.magicFind());
			if (item.magicFind() <= stats.bestMf) continue;
			stats.bestMf = item.magicFind();
			stats.bestMfItem = item.name();
			dirty = true;
			cardAt = 0;
		}
		loot(id, item.name(), RECEIPTS.newAmount(id, item.amount(), true, now), item.magicFind(), now, chat);
	}

	static void loot(String id, String name, long delta, long magicFind, long now, String chat) {
		boolean rolling = DianaRoll.offer(id, name, delta, chat, now);
		if (delta <= 0) return;
		session.loot.merge(id, delta, Long::sum);
		total.loot.merge(id, delta, Long::sum);
		String mob = DianaFacts.mobOf(id);
		boolean shared = sharing(now) && SboBridge.sharedApart(id);
		long waited = 0;
		if (shared) { // from a mob you helped with: counted apart, and your own wait for one goes on
			waited = total.sinceLs.getOrDefault(id, 0L);
			for (Stats st : new Stats[] {session, total}) {
				st.lootLs.merge(id, delta, Long::sum);
				st.sinceLs.put(id, 0L);
			}
		} else if (mob != null) {
			waited = total.sinceDrop.getOrDefault(id, 0L);
			session.sinceDrop.put(id, 0L);
			total.sinceDrop.put(id, 0L);
		}
		NAMES.putIfAbsent(id, name);
		MONEY.gain(id, name, delta);
		if (!id.equals(DianaRewards.HILT)) LIT.put(id, now);
		dirty = true;
		cardAt = 0;
		if (!rolling) DianaRewardsFx.item(id, name, delta, mob, waited, shared, magicFind);
	}

	static String lootName(String id, String observed) {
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

	/** Your numbers the way SBO keeps them, for the answers in its words (events/SboBridge): this event, all time or this session. */
	static SboBridge.Data sboData(SboBridge.Span span) {
		long now = System.currentTimeMillis();
		Stats s = span == SboBridge.Span.SESSION ? session : span == SboBridge.Span.TOTAL ? total : event();
		SboBridge.Data d = new SboBridge.Data();
		d.burrows = s.burrows;
		d.mobs = s.mobs;
		d.coins = Math.round(s.coins);
		d.playtimeMs = (span == SboBridge.Span.SESSION ? activeMs : s.activeMs) + tail(now);
		d.hours = d.playtimeMs / 3_600_000.0;
		d.profit = s.coins;
		for (Map.Entry<String, Long> e : s.loot.entrySet()) {
			d.profit += sboPrice(e.getKey()) * e.getValue();
			long ls = Math.min(e.getValue(), s.lootLs.getOrDefault(e.getKey(), 0L));
			d.drop.put(e.getKey(), e.getValue() - ls);
			if (ls > 0) d.dropLs.put(e.getKey(), ls);
		}
		d.mob.putAll(s.mobKinds);
		d.mobLs.putAll(s.mobLs);
		// what counts on from event to event: the waits, the best Magic Find, the kill times
		d.bestMf.putAll(total.bestMfBy);
		for (String r : RARE) d.since.put(r, total.since.getOrDefault(r, 0L));
		d.sinceDrop.putAll(total.sinceDrop);
		d.sinceLs.putAll(total.sinceLs);
		d.killBest.putAll(total.killBest);
		for (Map.Entry<String, Long> e : total.killSum.entrySet()) d.killAverage.put(e.getKey(), e.getValue() / Math.max(1, total.kills.getOrDefault(e.getKey(), 1L)));
		return d;
	}

	/** What SBO counts one for: a sell offer in the bazaar or the average lowest BIN, whichever is more - or the NPC, when that one pays better. */
	private static double sboPrice(String id) {
		double[] bazaar = Prices.bazaar(id);
		double price = bazaar == null ? 0 : bazaar[0];
		if (!id.equals(DianaRewards.LOOTING)) {
			Double auction = Prices.avg(id, 1);
			if (auction == null) auction = Prices.bin(id);
			if (auction != null) price = Math.max(price, auction);
		}
		Double npc = Prices.npc(id);
		return npc == null ? price : Math.max(price, npc);
	}

	static void touch(long now) {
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

	// ------------------------------------------------------------------------------------------------ rare mobs, the party, warps

	static long sphinxUntil;
	static Vec3 burrowTarget;
	static boolean burrowTargetEstimated;

	/** Only suggest a warp when the closest enabled landing point brings you closer (never farther) and saves at least the set blocks (0: any). */
	static DianaFacts.Warp warpFor(Vec3 me, Vec3 to) {
		DianaFacts.Warp warp = nearestWarp(to);
		if (warp == null) return null;
		double saved = savedDistance(warp, me, to);
		return saved > 0 && saved >= GlassConfig.get().dianaWarpMin ? warp : null;
	}

	static double savedDistance(DianaFacts.Warp warp, Vec3 me, Vec3 to) {
		return me.distanceTo(to) - Math.sqrt(warp.distanceSquared(to));
	}

	static DianaFacts.Warp nearestWarp(Vec3 to) {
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

	/** The key that tells the party, as "[M]" - or the command when no key is set. */
	static String shareKey() {
		Integer k = GlassConfig.get().keybinds == null ? null : GlassConfig.get().keybinds.get("@dianaShare");
		if (k == null || k < 0) return "/sg diana share";
		return "[" + dev.skyglass.util.Mc.keyName(k) + "]";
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
		Map<String, Long> waits = new HashMap<>(total.sinceDrop);
		waits.remove(DianaRewards.LOOTING); // the profile knows the eight big drops
		o.add("sinceDrop", GSON.toJsonTree(waits));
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

	/** /skyglass diana share: one party line with where your rare mob is (the format every Diana mod reads). Only on your word. */
	public static String share() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.currentTimeMillis();
		String mob = mc.player == null ? null : DianaParty.latestOwn(now);
		if (mob == null) return no("You dug out no rare mob in the last five minutes that is still alive.");
		if (!DianaParty.tell(mob, now, true)) return no("That line is on its way already.");
		DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), 1.8f);
		return "Told your party where the " + mob + " is.";
	}

	/** The warp worth taking to the place the way leads to (your warps, the blocks it has to save), what it saves, since when. */
	static DianaFacts.Warp hint;
	static long hintAt, hintSince, hintSaved;

	/** The key the warp is on, as "[Z]" - or the command when no key is set. */
	static String warpKey() {
		Integer k = GlassConfig.get().keybinds == null ? null : GlassConfig.get().keybinds.get("@dianaWarp");
		if (k == null || k < 0) return "/sg diana warp";
		return "[" + dev.skyglass.util.Mc.keyName(k) + "]";
	}

	/** A key or command of yours that could do nothing: a low tone with its answer. */
	static String no(String answer) {
		DianaScan.tone(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), 0.6f);
		return answer;
	}

	/** The place to dig you last reached (its tone is played once). */
	static Vec3 arrived;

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
		if (savedDistance(w, mc.player.position(), destination) <= 0) return no("No warp gets you closer than you are now."); // asked for: never land farther
		mc.player.connection.sendCommand("warp " + w.command());
		DianaScan.tone(net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, 1.2f);
		String label = burrowTarget != null ? burrowTargetEstimated ? "estimated burrow" : "burrow" : targetName;
		return "Requested warp to " + w.name() + " · " + Math.round(Math.sqrt(w.distanceSquared(destination))) + " blocks from the " + label + ".";
	}

	// ------------------------------------------------------------------------------------------------ numbers (D4)

	/** This event's numbers: all time minus where all time stood when the event began. */
	static Stats event() {
		Stats e = new Stats();
		e.burrows = total.burrows - eventBase.burrows;
		e.mobs = total.mobs - eventBase.mobs;
		e.coins = total.coins - eventBase.coins;
		e.activeMs = Math.max(0, total.activeMs - eventBase.activeMs);
		minus(total.mobLs, eventBase.mobLs, e.mobLs);
		minus(total.lootLs, eventBase.lootLs, e.lootLs);
		minus(total.rare, eventBase.rare, e.rare);
		minus(total.loot, eventBase.loot, e.loot);
		minus(total.mobKinds, eventBase.mobKinds, e.mobKinds);
		return e;
	}

	static void minus(Map<String, Long> a, Map<String, Long> b, Map<String, Long> out) {
		for (Map.Entry<String, Long> en : a.entrySet()) {
			long v = en.getValue() - b.getOrDefault(en.getKey(), 0L);
			if (v > 0) out.put(en.getKey(), v);
		}
	}

	/** "1,204 burrows, 880 mobs, 9 Minos Inquisitor, 1 Chimera, 2.1M coins dug out". */
	static String summary(Stats s) {
		StringBuilder b = new StringBuilder(dev.skyglass.util.Num.grouped(s.burrows) + " burrows, " + dev.skyglass.util.Num.grouped(s.mobs) + " mobs");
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
				.forEach(e -> out.add("Loot · " + lootName(e.getKey(), NAMES.get(e.getKey())) + " ×" + dev.skyglass.util.Num.grouped(e.getValue())));
		List<String> waits = new ArrayList<>();
		for (String[] d : DianaFacts.BIG_DROPS) {
			long n = total.sinceDrop.getOrDefault(d[0], 0L);
			if (n > 0) waits.add(n + " " + d[1] + " since " + d[2]);
		}
		if (!waits.isEmpty()) out.add("Waiting: " + String.join(" · ", waits));
		if (total.bestMf > 0) out.add("Best Magic Find on a big drop: " + total.bestMf + "% (" + total.bestMfItem + ")");
		List<String> shares = new ArrayList<>(), kills = new ArrayList<>();
		for (String r : RARE) {
			long n = total.mobLs.getOrDefault(r, 0L), best = total.killBest.getOrDefault(r, 0L);
			if (n > 0) shares.add(n + " " + r);
			if (best > 0) kills.add(r + " " + SboBridge.killTime(best) + " (avg " + SboBridge.killTime(total.killSum.getOrDefault(r, best) / Math.max(1, total.kills.getOrDefault(r, 1L))) + ")");
		}
		for (Map.Entry<String, Long> e : total.lootLs.entrySet()) shares.add(e.getValue() + " " + lootName(e.getKey(), NAMES.get(e.getKey())));
		if (!shares.isEmpty()) out.add("From loot shares: " + String.join(" · ", shares));
		if (!kills.isEmpty()) out.add("Best kill times: " + String.join(" · ", kills));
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
		dev.skyglass.hud.CrownAvariceHud.reset();
		activeMs = 0;
		chainNow = chainMax = 0;
		CHAINS.clear();
		LIT.clear();
		clearGuess();
		cardAt = 0;
		return "Diana: a new session.";
	}

	/** Resets only the Crown of Avarice HUD baseline, without touching Diana statistics. */
	public static String resetCrown() {
		dev.skyglass.hud.CrownAvariceHud.reset();
		return "Crown of Avarice HUD reset.";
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

	// ------------------------------------------------------------------------------------------------ the places, their order, the way

	/** One marked place as it is drawn: worked out ten times a second, drawn every frame. */
	static final class Mark {
		AABB box;
		Vec3 top, beamTop, labelAt;
		/** The four corners of the block's top, in the order that shows its upper side. */
		Vec3[] face;
		GizmoStyle faceStyle;
		/** Whether the burrow is surely on this block; else a ring says "about here", and {@code others} are the other places it can be. */
		boolean sure;
		List<AABB> others = List.of();
		String label;
		/** The label's width, and the label with the arrow towards an off-screen place (4.15: not measured every frame). */
		int width = -1, edgeWidth;
		String edgeArrow, edgeLabel;
		int rgb, alpha;
		boolean loaded, closing, mobOpened;
		long key;
		GizmoStyle boxStyle;
	}

	static final List<DianaPick.Spot> SPOTS = new ArrayList<>();
	static final List<Mark> MARKS = new ArrayList<>();
	/** The burrows seen by their own particles, worked out again with each pick. */
	private static final List<Vec3> SEEN = new ArrayList<>();
	static long picked;
	/** How high the line above a marked burrow goes. */
	static final double BEAM = 90;

	/**
	 * The places to dig, all marked and ordered by distance ({@link DianaPick}): the burrows whose particles were seen and
	 * the blocks the spade and the arrows pointed at. A guess goes when the burrow itself shows up next to it, when it is old, or when
	 * you held the spade next to it and no burrow sent its particles (an arrow's guess then moves to the next block on its line).
	 */
	static void pick(GlassConfig cfg, Vec3 me, long now) {
		boolean spade = DianaScan.spadeHeld(now, 0);
		SEEN.clear();
		if (cfg.dianaBurrows) DianaScan.seen(SEEN);
		for (int i = GUESSES.size() - 1; i >= 0; i--) {
			Guess g = GUESSES.get(i);
			boolean there = false; // its burrow shows itself: the burrow's own box takes the guess's place
			for (Vec3 s : SEEN) if (DianaPick.guessed(s, g.pos, g.more)) {
				there = true;
				if (g.of > 0) stepOf(blockUnder(s).asLong(), g.step, g.of); // and it keeps its place in the chain
			}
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
				s.step = g.step;
				s.of = g.of;
				if (!g.exact) s.more = g.more;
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
		boolean full = open >= DianaPick.chainLimit(cfg.dianaMaxChains);
		MARKS.clear();
		SOURCES.clear();
		var world = Minecraft.getInstance().level;
		for (int i = 0; i < n; i++) {
			DianaPick.Spot s = SPOTS.get(i);
			Mark m = new Mark();
			boolean first = i == 0, waits = full && !first && DianaPick.waits(s); // enough chains are open: marked, but quieter
			// asked for: a mob fox red, a treasure gold, everything else (a start, a burrow whose kind is not known yet) blue
			m.rgb = s.closing ? DianaScan.CLOSE : s.kind == 2 ? DianaScan.MOB : s.kind == 3 ? DianaScan.TREASURE : DianaScan.START;
			m.alpha = first ? 0xF0 : waits ? 0x70 : s.sure ? 0xB0 : 0x80;
			m.top = new Vec3(s.x, s.y, s.z);
			m.key = s.key;
			m.closing = s.closing;
			m.mobOpened = s.mobOpened;
			m.loaded = world.isLoaded(blockUnder(m.top));
			m.sure = s.sure;
			m.box = blockBox(m.top);
			int line = m.alpha << 24 | m.rgb;
			if (s.sure) {
				m.boxStyle = GizmoStyle.strokeAndFill(line, first ? 2.8f : 2f, (m.alpha / 4) << 24 | m.rgb);
				double y = s.y + 0.01; // the side you dig: brighter than the rest of the block
				m.face = new Vec3[] {new Vec3(s.x - 0.5, y, s.z + 0.5), new Vec3(s.x + 0.5, y, s.z + 0.5), new Vec3(s.x + 0.5, y, s.z - 0.5), new Vec3(s.x - 0.5, y, s.z - 0.5)};
				m.faceStyle = GizmoStyle.fill((int) (m.alpha * 0.42) << 24 | dev.skyglass.gui.Glass.lighten(m.rgb, 0.25f) & 0xFFFFFF);
			} else {
				m.boxStyle = GizmoStyle.stroke(line, first ? 2.4f : 1.6f);
				if (!s.more.isEmpty()) {
					m.others = new ArrayList<>(s.more.size());
					for (Vec3 o : s.more) if (world.isLoaded(blockUnder(o))) m.others.add(blockBox(o));
				}
			}
			m.beamTop = s.closing ? null : m.top.add(0, BEAM, 0);
			m.labelAt = new Vec3(s.x, s.y + 1.6, s.z);
			m.label = DianaLabel.text(s, first, m.loaded, s.y - me.y, first && w != null ? "warp " + w.name() + " " + warpKey() : null);
			MARKS.add(m);
			if (m.loaded && !waits) SOURCES.add(new BurrowSparks.Source(s.x, s.y, s.z, m.rgb, s.closing ? BurrowSparks.CLOSE : s.kind, s.sure));
		}
	}

	/** The block whose top's middle a place is. */
	private static AABB blockBox(Vec3 top) {
		return new AABB(top.x - 0.5, top.y - 1, top.z - 0.5, top.x + 0.5, top.y, top.z + 0.5);
	}

	/** The marked burrows as the particles want them, and the particles. */
	private static final List<BurrowSparks.Source> SOURCES = new ArrayList<>();
	static final BurrowSparks SPARKS = new BurrowSparks();

	/**
	 * The particles on the marked burrows - SkyGlass's own (23.12.2026): there whatever the game's particle setting says. Not with
	 * "Effects: Off". With "Effects: Minimal" only a few of them (amount 1); the full amount ({@code dianaParticles}) is for "Effects: Full".
	 */
	private static void sparks(Minecraft mc, GlassConfig cfg, long now) {
		if (cfg.dianaParticles <= 0 || cfg.effects <= 0) return;
		var cam = mc.gameRenderer.mainCamera();
		var fw = cam.forwardVector();
		var lv = cam.leftVector();
		Vec3 forward = new Vec3(fw.x(), fw.y(), fw.z()).normalize(), right = new Vec3(-lv.x(), -lv.y(), -lv.z()).normalize();
		int amount = cfg.effects >= 2 ? cfg.dianaParticles : 1; // Minimal: few; Full: the chosen amount
		if (SPARKS.update(SOURCES, cam.position(), forward, right, now, amount)) Gizmos.addGizmo(SPARKS).setAlwaysOnTop();
	}

	/**
	 * The places to dig: all known targets, each loaded place with a box and a line in the burrow's colour
	 * (a mob fox red, a treasure gold, the rest blue) and what it is with how far - and the way to the first of them. Only in the Hub.
	 */
	public static void emit() {
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.diana || !cfg.dianaGuess && !cfg.dianaBurrows) {
			MARKS.clear();
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || !inHub()) return;
		syncGuessLevel(mc);
		long now = System.currentTimeMillis();
		Vec3 me = mc.player.position();
		if (now - picked >= 100) {
			picked = now;
			pick(cfg, me, now);
		}
		sparks(mc, cfg, now); // also with nothing marked any more: the last one's sparks fly apart
		if (MARKS.isEmpty()) return;
		for (int i = 0; i < MARKS.size(); i++) {
			Mark m = MARKS.get(i);
			// Do not draw a physical block at an unverified location. The HUD still marks it.
			if (!m.loaded) continue;
			Gizmos.cuboid(m.box, m.boxStyle).setAlwaysOnTop();
			if (m.face != null) Gizmos.rect(m.face[0], m.face[1], m.face[2], m.face[3], m.faceStyle).setAlwaysOnTop();
			if (!m.sure) { // about here: a ring around it, and the other places the arrow can have meant
				Gizmos.circle(m.top.add(0, 0.05, 0), 1.7f, GizmoStyle.stroke(m.alpha << 24 | m.rgb, 2f)).setAlwaysOnTop();
				for (AABB o : m.others) Gizmos.cuboid(o, GizmoStyle.stroke(0x70000000 | m.rgb, 1.5f)).setAlwaysOnTop();
			}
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
	static boolean pendingClick(long key, long now) {
		for (BurrowClick click : BURROW_CLICKS) {
			if (DianaLines.pending(key, click.pos().asLong(), now - click.at())) return true;
		}
		return false;
	}

	static final int WAY_PIECES = 28;

	/**
	 * The way to the next place to dig (3.2, asked for): an arc from just under your crosshair up and over to the target - no straight line - as thick
	 * as the commission path, always in the colour of the burrow it leads to. It starts at the camera's place of this very frame (not
	 * the player's place of the last tick), so it glides with you instead of jumping twenty times a second. A soft light runs along
	 * it towards the burrow (not with Effects: Off). 28 short lines. Without the switch: one straight line in the same colour.
	 */
	static void way(Minecraft mc, Vec3 to, boolean arc, int rgb) {
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		Vec3 look = mc.player.getViewVector(1.0F);
		double flat = Math.sqrt(look.x * look.x + look.z * look.z);
		Vec3 from = new Vec3(cam.x + look.x * 1.6, cam.y + look.y * 1.6 - 0.45, cam.z + look.z * 1.6);
		if (!arc) {
			Gizmos.line(from, to, -402653184 | rgb, 8.0F).setAlwaysOnTop();
		} else {
			double scale = DianaLines.arcScale(cam.distanceToSqr(to));
			double lift = 9.0 * scale;
			double side = 4.0 * scale;
			Vec3 mid = new Vec3(
				(from.x + to.x) / 2.0 - (flat > 0.001 ? look.z / flat * side : 0.0),
				(from.y + to.y) / 2.0 + lift * 2.0,
				(from.z + to.z) / 2.0 + (flat > 0.001 ? look.x / flat * side : 0.0)
			);
			boolean fx = !Fx.none();
			float run = fx ? (float)(System.currentTimeMillis() % 1800L) / 1800.0F : 0.0F;
			Vec3 prev = from;

			for (int i = 1; i <= 28; i++) {
				double t = i / 28.0;
				double u = 1.0 - t;
				Vec3 p = new Vec3(
					u * u * from.x + 2.0 * u * t * mid.x + t * t * to.x,
					u * u * from.y + 2.0 * u * t * mid.y + t * t * to.y,
					u * u * from.z + 2.0 * u * t * mid.z + t * t * to.z
				);
				float wave = fx ? Math.max(0.0F, 1.0F - Math.abs((float)t - run) * 5.0F) : 0.0F;
				Gizmos.line(prev, p, -268435456 | Glass.lighten(rgb, wave * 0.55F) & 16777215, 8.0F).setAlwaysOnTop();
				prev = p;
			}
		}
	}
}
