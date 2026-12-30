package dev.skyglass.combat;

import dev.skyglass.pace.Beat;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Titles;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Slayer and fishing alerts.
 *
 * <p>Slayer: a title when your boss spawns, when it is slain (with the time the fight took) and when the quest fails; your own boss
 * glows red (found by the "Spawned by: you" tag over it), minibosses glow orange (found by their name tags).
 *
 * <p>Fishing: a title and a ping when something bites (the "!!!" tag Hypixel shows at the bobber), and a title for rare sea creatures.
 *
 * <p>The miniboss names and the sea creatures' catch messages are data of the SkyHanni-REPO (MIT, see the licence files next to them).
 */
public final class Alerts {
	private Alerts() {
	}

	private record Creature(String name, String rarity, boolean rare) {
	}

	static final List<String> MINIBOSSES = new ArrayList<>();
	private static final Map<String, Creature> CREATURES = new HashMap<>();
	/**
	 * 1.59.31 (asked for): the sea creatures that get a title when you catch them, and the rarity whose colour it takes - the owner's
	 * list from Feesh with Feesh's rarities (data/rare_catches.json, Apache-2.0). Empty: the data's own rule (rare, legendary, mythic).
	 */
	private static final Map<String, String> RARE_CATCHES = new HashMap<>();

	/** For a sea creature's catch line: {name, rarity colour, rarity, rare}; null for any other line. */
	public static Object[] creatureInfo(String chatLine) {
		Creature c = CREATURES.get(lineKey(chatLine));
		return c == null ? null : new Object[] {c.name(), rarityColor(c.rarity()), c.rarity(), c.rare()};
	}

	/**
	 * A catch line as a key (1.56.28): letters and digits in lower case, words split by one space, everything else left out - so a
	 * different apostrophe, dash or "…" still matches. Before, the lines had to be exactly equal and the Puddle Jumper (whose line holds
	 * a dash the data has as a broken character) never matched.
	 */
	static String lineKey(String s) {
		StringBuilder b = new StringBuilder(s.length());
		boolean gap = false;
		for (int i = 0; i < s.length(); i++) {
			char ch = s.charAt(i);
			if (Character.isLetterOrDigit(ch)) {
				if (gap && !b.isEmpty()) b.append(' ');
				b.append(Character.toLowerCase(ch));
				gap = false;
			} else if (Character.isWhitespace(ch)) gap = true;
		}
		return b.toString();
	}

	/**
	 * A rare sea creature came out of the water (1.56.28, asked for): its name as a title over "RARE CATCH · LEGENDARY" ("DOUBLE HOOK"
	 * when there are two) and a sound - it is one you have to fight. A title of its own, not pushed away by the bite countdown. A mythic
	 * one makes a bigger entrance instead (fishing/RareCatchFx, 1.56.30).
	 */
	private static void rareTitle(String name, String rarity, boolean doubleHook) {
		String sub = (doubleHook ? "DOUBLE HOOK" : "RARE CATCH") + "  ·  " + rarity;
		if (dev.skyglass.gui.Fx.none()) Titles.act(name.toUpperCase(Locale.ROOT), sub, rarityColor(rarity));
		else Titles.act(name.toUpperCase(Locale.ROOT), sub, rarityColor(rarity));
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.PLAYER_LEVELUP, 0.7f, 1.3f);
	}
	/** Entity id → glow colour, worked out a few times a second. */
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static final int RAINBOW = 0x1000000;
	/** "RARE DROP! Foul Flesh (+186% ✯ Magic Find)", "CRAZY RARE DROP! (Scythe Blade) (+...)", "PET DROP! 2x ..." */
	private static final java.util.regex.Pattern RARE_DROP = java.util.regex.Pattern.compile(
			"^(RARE|VERY RARE|CRAZY RARE|INSANE|PET|RNGESUS INCARNATE|PRAY TO RNGESUS) DROP!\\s+\\(?(?:(\\d+)x )?([^()]+?)\\)?(?:\\s+\\(\\+[^)]*\\))?\\s*$");

	/** A drop line's parts {kind, count, item}, or null for any other line (and for a sentence: "RARE DROP! You dug out a Griffin Feather!"). */
	private static String[] dropOf(String t) {
		if (!t.contains(" DROP!")) return null; // most chat lines end here, without the pattern
		java.util.regex.Matcher m = RARE_DROP.matcher(t);
		if (!m.matches()) return null;
		String item = m.group(3).strip();
		if (item.isEmpty() || item.startsWith("You ")) return null;
		return new String[] {m.group(1), m.group(2) == null ? "1" : m.group(2), item};
	}

	/**
	 * Whether a chat line is a drop that flies into your inventory instead (1.56.10, asked for): the fly says the same, so the line is
	 * left out of the chat. Not when the drops do not fly (the switch, or Effects: Off).
	 */
	public static boolean dropLineHidden(String plain) {
		boolean fly = GlassConfig.get().dropFly && !dev.skyglass.gui.Fx.none();
		if (!fly && !GlassConfig.get().hideCheapDrops) return false;
		String[] d = dropOf(plain);
		if (d == null || dev.skyglass.events.DianaChat.ownsLoot(plain)) return false;
		String id = dev.skyglass.garden.Visitors.idOf(d[2]);
		int n = Integer.parseInt(d[1]);
		boolean show = worthShowing(d[0], id, n);
		// 5.2: a cheap plain drop while slaying is left out when chosen
		if (SlayerQuiet.hidesDrop(d[0], show, worth(id) * n)) return true;
		return fly && show;
	}

	/**
	 * (2.1, asked for) Whether a drop is rare enough for a show: everything above a plain "RARE DROP!" (VERY RARE, CRAZY RARE, PET,
	 * RNGesus ...), and a plain one only when the item itself is Epic or better, or worth a million. Enchanted Ender Pearls, Enchanted Ice and
	 * the like stay a normal chat line - they come far too often to be a moment.
	 */
	static boolean worthShowing(String kind, String id, int n) {
		if (!kind.equals("RARE")) return true;
		String tier = dev.skyglass.data.Icons.tier(id);
		if (tier.equals("EPIC") || tier.equals("LEGENDARY") || tier.equals("MYTHIC") || tier.equals("DIVINE") || tier.equals("SPECIAL")
				|| tier.equals("VERY_SPECIAL")) return true;
		return !GlassConfig.get().ironman() && worth(id) * n >= 1_000_000;
	}

	/** The colour of a kind of drop, for an item whose rarity is not known. */
	private static int kindColor(String kind) {
		return kind.contains("RNGESUS") ? 0xFF55FF : kind.equals("INSANE") ? 0xFF4D4D : kind.equals("CRAZY RARE") || kind.equals("PET") ? 0xFF7AD9
				: kind.equals("VERY RARE") ? 0xC060FF : 0x6CB8FF;
	}

	/** What an item is worth: Bazaar sell, else lowest BIN, else NPC (0: unknown). */
	public static double worthOf(String id) {
		return worth(id);
	}

	static double worth(String id) {
		if (id == null) return 0;
		if (GlassConfig.get().ironman()) { // 1.57.0: an Ironman sells to the NPC only
			Double npc = dev.skyglass.data.Prices.npc(id);
			return npc == null ? 0 : npc;
		}
		double[] bz = dev.skyglass.data.Prices.bazaar(id);
		if (bz != null && bz[1] > 0) return bz[1];
		Double bin = dev.skyglass.data.Prices.bin(id);
		if (bin != null && bin > 0) return bin;
		Double npc = dev.skyglass.data.Prices.npc(id);
		return npc == null ? 0 : npc;
	}
	private static int lastSbLevel;
	private static long lastSbLevelAt;
	private static final java.util.regex.Pattern PET_LEVEL = java.util.regex.Pattern.compile("^Your (.+) leveled up to level (\\d+)!$");
	private static final java.util.regex.Pattern DRAGON = java.util.regex.Pattern.compile("The (\\w+) Dragon has spawned!");
	/** 6.12.2026: when the ground last shook for the Endstone Protector (its "has risen" then needs no second title). */
	private static long protectorAt;
	/** Zealots: killed near you this session, since the last special one, and how many specials came. */
	public static int zealotKills, sinceSpecial, specials;
	private static final Map<Integer, Vec3> ZEALOTS = new HashMap<>();
	private static final dev.skyglass.board.BestiaryWatch ZEALOT_KILLS = new dev.skyglass.board.BestiaryWatch("Zealot");
	/** The Voidgloom's beacon (Yang Glyph), while it stands. */
	private static net.minecraft.core.BlockPos beacon;
	private static boolean bossUp;
	private static long bossAt;
	private static boolean doubleHook;
	private static int ticks = dev.skyglass.pace.Beat.phase();
	private static boolean chatErrorLogged;

	/** A chat line a handler could not read: skipped, the first such error is logged (called by Weirdos and Visitors). */
	public static void chatError(RuntimeException e) {
		dev.skyglass.debug.DebugLog.error("chat handler", e);
		if (chatErrorLogged) return;
		chatErrorLogged = true;
		SkyGlass.LOGGER.warn("A chat line could not be read (further ones are not logged): {}", e.toString(), e);
	}

	private static final java.util.regex.Pattern TROPHY = java.util.regex.Pattern.compile("TROPHY (?:FISH|FROG)! You caught (?:an? )?(.+?)(?: (BRONZE|SILVER|GOLD|DIAMOND))?[!.]?$");

	public static void init() {
		try (InputStream in = Alerts.class.getResourceAsStream("/assets/skyglass/data/slayer.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (JsonElement e : o.getAsJsonArray("mini_bosses")) MINIBOSSES.add(e.getAsString());
		} catch (Throwable t) {
			SkyGlass.LOGGER.warn("Slayer data missing: {}", t.toString());
		}
		try (InputStream in = Alerts.class.getResourceAsStream("/assets/skyglass/data/sea_creatures.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (JsonElement e : o.getAsJsonArray("sea_creatures")) {
				JsonObject c = e.getAsJsonObject();
				Creature cr = new Creature(c.get("name").getAsString(), c.get("rarity").getAsString(), c.get("rare").getAsBoolean());
				CREATURES.put(lineKey(c.get("chat").getAsString()), cr);
				dev.skyglass.fishing.SeaCreatures.known(cr.name());
				if (cr.rare() || cr.rarity().equals("LEGENDARY") || cr.rarity().equals("MYTHIC")) dev.skyglass.fishing.SeaCreatures.rare(cr.name());
			}
		} catch (Throwable t) {
			SkyGlass.LOGGER.warn("Sea creature data missing: {}", t.toString());
		}
		try (InputStream in = Alerts.class.getResourceAsStream("/assets/skyglass/data/rare_catches.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("rare_catches").entrySet()) RARE_CATCHES.put(e.getKey(), e.getValue().getAsString());
		} catch (Throwable t) {
			SkyGlass.LOGGER.warn("Rare catch list missing, the data's own rule decides: {}", t.toString());
		}
		Beat.end("combat.Alerts", Alerts::tick);
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) for (String line : dev.skyglass.util.Rx.noCodes(message.getString()).split("\n")) onChat(line); // one message can hold several lines
		});
	}

	/** The outline colour of a slayer boss or miniboss, or -1. */
	public static int glowColor(Entity e) {
		int whip = WhipBeam.glowColor(e); // a mob your whip's beam just reached flashes in its colour (1.56.28)
		if (whip >= 0) return whip;
		int extra = dev.skyglass.Addons.glow(e); // an extra part's own glow (1.59.38: none in the public build)
		if (extra >= 0) return extra;
		int sea = dev.skyglass.fishing.SeaCreatures.glowColor(e);
		if (sea >= 0) return sea;
		int mini = MiniTag.glowColor(e); // a miniboss you have not hit yet (1.57.12)
		if (mini >= 0) return mini;
		int sl = SlayerHelper.glowColor(e); // pups, and a Demonlord in its attunement's colour
		if (sl >= 0) return sl;
		int gh = Ghosts.glowColor(e); // a ghost's outline (1.56.22: glow instead of a box)
		if (gh >= 0) return gh;
		if (glow.isEmpty()) return -1;
		int c = glow.getOrDefault(e.getId(), -1);
		if (c == RAINBOW) { // every zealot the same colour at the same time, once through the rainbow in twelve seconds
			float h = (System.currentTimeMillis() % 12_000L) / 12_000f;
			return java.awt.Color.HSBtoRGB(h, 0.85f, 1f) & 0xFFFFFF;
		}
		return c;
	}

	// ---------------------------------------------------------------------------------------------- chat --

	/** A chat line (plain text) came in. */
	public static void onChat(String plain) {
		GlassConfig cfg = GlassConfig.get();
		String t = plain.trim();
		dev.skyglass.fishing.PartyCatch.onChat(t); // the party's state, and a party member's rare catch (1.59.32)
		Cooldowns.onChat(t);
		dev.skyglass.mining.CommissionHud.onChat(t); // 15.12.2026: a finished commission counts at once
		dev.skyglass.inventory.TradeAlerts.onChat(t);
		if (dev.skyglass.foraging.Shards.onChat(t)) return; // a shard line: its own moment, nothing else
		dev.skyglass.fishing.FishingExtras.onChat(t);
		dev.skyglass.seal.BeachBall.onChat(t); // 27.12.2026: the beach balls of the Year of the Seal
		dev.skyglass.mining.MetalDetector.onChat(t);
		boolean dianaDrop = dev.skyglass.events.Diana.onChat(t);
		dev.skyglass.events.CrimsonAlerts.onChat(t);
		dev.skyglass.events.HeavyPearls.onChat(t);
		dev.skyglass.events.Hoppity.onChat(t);
		dev.skyglass.mining.MiningFx.onChat(t);
		dev.skyglass.desert.PeltGuide.onChat(t); // 1.59.39: Trevor's hunt
		dev.skyglass.board.DailyBuff.onChat(t);
		dev.skyglass.social.People.onChat(t);
		dev.skyglass.party.PartyBoard.onChat(t); // 6.4: the invite of a leader you asked in SBO's party finder
		dev.skyglass.events.RiftFinds.onChat(t);
		dev.skyglass.rift.RiftRun.chat(t);
		dev.skyglass.rift.RiftQuests.chat(t);
		dev.skyglass.events.EventNotes.onChat(t);
		dev.skyglass.board.OtherEffects.onChat(t);
		dev.skyglass.events.ReadyAgain.onChat(t);
		dev.skyglass.planner.Ironman.onChat(t);
		boolean ghostDrop = dev.skyglass.combat.Ghosts.onChat(t); // a ghost drop flies into the inventory: not the usual drop show as well
		java.util.regex.Matcher pl = PET_LEVEL.matcher(t);
		if (pl.matches()) {
			int lv = Integer.parseInt(pl.group(2));
			String pet = pl.group(1).replaceFirst("^\\[Lvl \\d+\\] ", "").strip();
			if (cfg.petMaxShow && (lv == 100 || lv == 200)) { // the top level: the big show in the pet's rarity colour
				int col = dev.skyglass.hud.PetHud.colorFor(pet);
				if (col < 0) col = 0xFFAA00;
				dev.skyglass.gui.LuckShow.pet(pet, col, dev.skyglass.hud.PetHud.pictureOf(pet, col), lv);
			} else if (cfg.petLevelTitle && dev.skyglass.gui.LuckShow.on()) {
				Titles.show("LEVEL " + lv, pet, 0x6BE68A);
			}
		}
		if (cfg.skyblockLevelShow && t.startsWith("SKYBLOCK LEVEL UP")) { // "SKYBLOCK LEVEL UP Level 199 -> 200": the last number is the new level
			java.util.regex.Matcher num = dev.skyglass.util.Rx.p("(\\d+)").matcher(t);
			int lv = -1;
			while (num.find()) lv = Integer.parseInt(num.group(1));
			long now = System.currentTimeMillis();
			if (lv > 0 && (lv != lastSbLevel || now - lastSbLevelAt > 10_000)) {
				lastSbLevel = lv;
				lastSbLevelAt = now;
				dev.skyglass.gui.LuckShow.skyblockLevel(lv);
			}
		}
		ServerAlerts.onChat(t);
		if (t.equals("SLAYER QUEST COMPLETE!") || t.equals("SLAYER QUEST FAILED!")) {
			bossAt = 0;
			bossUp = false;
		}
		SlayerHelper.onChat(t); // minibosses, kills, best times, levels, RNG meter, Hellion, cocoon
		Deployables.onChat(t); // 6.12.2026: your orb or lantern ran out
		if (cfg.zealotAlert && t.toLowerCase(Locale.ROOT).contains("special zealot") && t.toLowerCase(Locale.ROOT).contains("spawned")) {
			Titles.act("SPECIAL ZEALOT", sinceSpecial > 0 ? "after " + sinceSpecial + " zealots" : "", 0xFFAA00);
			specials++;
			sinceSpecial = 0;
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
		}
		if (t.startsWith("ENDER NODE! You found ")) EndHud.node();
		if (cfg.vanquisherAlert && t.equals("A Vanquisher is spawning nearby!")) {
			Titles.act("VANQUISHER", "spawning nearby", 0xAA00AA);
			dev.skyglass.fishing.PartyCatch.own("Vanquisher", false); // your party gets where you are (1.59.32)
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
		}
		if (cfg.dragonAlert) {
			java.util.regex.Matcher dm = DRAGON.matcher(t);
			if (dm.find()) {
				String kind = dm.group(1);
				int col = switch (kind) {
					case "Superior" -> 0xFFAA00;
					case "Strong" -> 0xFF5555;
					case "Unstable" -> 0xAA00AA;
					case "Wise" -> 0x55FFFF;
					case "Young" -> 0xFFFFFF;
					case "Old" -> 0xFFFF55;
					case "Protector" -> 0xAAAAAA;
					default -> 0xE08CFF;
				};
				Titles.act(kind.toUpperCase(Locale.ROOT) + " DRAGON", "has spawned", col);
			}
			// 6.12.2026 (docs/PHASES-53.md phase 3): the Endstone Protector - the ground shakes about 20 s before it rises (owner's logs)
			long now = System.currentTimeMillis();
			if (t.equals("The ground begins to shake as an End Stone Protector rises from below!")) {
				protectorAt = now;
				Titles.act("ENDSTONE PROTECTOR", "is rising", 0xAAAAAA);
			} else if (t.equals("BEWARE - An Endstone Protector has risen!") && now - protectorAt > 60_000) {
				Titles.act("ENDSTONE PROTECTOR", "has risen", 0xAAAAAA);
			}
		}
		String[] drop = ghostDrop || dianaDrop ? null : dropOf(t);
		if (drop != null) {
			String kind = drop[0], item = drop[2];
			int n = Integer.parseInt(drop[1]);
			String id = dev.skyglass.garden.Visitors.idOf(item);
			net.minecraft.world.item.ItemStack pic = dev.skyglass.data.Icons.of(id);
			double v = worth(id) * n;
			boolean rarer = !kind.equals("RARE");
			// a sea creature's drop: after how many of it since the one before ("after 23 Jawbus", 1.57.2) - counted always, shown with its switch
			String after = dev.skyglass.fishing.SeaCreatures.dropAfter(item);
			if (!cfg.fishingSinceEach) after = null;
			boolean show = worthShowing(kind, id, n); // 2.1: only the really rare ones get a show, the rest stays a chat line
			if (!show) {
				// nothing: a common drop
			} else if (cfg.dropFly && !dev.skyglass.gui.Fx.none()) {
				// the drop flies into the inventory with "+1 Foul Flesh" under it (1.56.10) - its chat line is left out, see dropLineHidden
				int rgb = dev.skyglass.data.Rarity.rgbOf(dev.skyglass.data.Icons.tier(id), kindColor(kind)); // the item's rarity, else by the kind of drop
				String sub = rarer ? kind + " DROP" : "";
				if (after != null) sub = sub.isEmpty() ? after : sub + " · " + after;
				dev.skyglass.gui.DropFly.show(pic, "+" + n + " " + item, sub, rgb, rarer);
			} else if (cfg.luckDrops && dev.skyglass.gui.LuckShow.on()) dev.skyglass.gui.LuckShow.drop(kind, (n > 1 ? n + "x " : "") + item, pic, v);
			else if (cfg.rareDropTitles && rarer) Titles.show(item, kind + " DROP" + (after == null ? "" : " · " + after), 0xAA00AA);
			SlayerHelper.drop(item, pic, v);
			if (cfg.slayerGoalRows) SlayerGoal.onDrop(id, item, pic);
		}
		if (cfg.fishingAlerts) {
			if (t.startsWith("It's a Double Hook!")) {
				doubleHook = true;
				dev.skyglass.fishing.RareCatchFx.doubleHook();
				return;
			}
			Creature c = CREATURES.get(lineKey(t));
			if (c != null) {
				// which ones get a title and in which colour: the owner's list from Feesh with Feesh's rarities (1.59.31)
				String listed = RARE_CATCHES.get(c.name());
				boolean big = RARE_CATCHES.isEmpty() ? c.rare() || c.rarity().equals("LEGENDARY") || c.rarity().equals("MYTHIC") : listed != null;
				String rarity = listed != null ? listed : c.rarity();
				// a mythic one (Lord Jawbus, Grim Reaper ...) makes an entrance (1.56.30); every other rare one gets its title - and so does
				// a mythic one when the entrance does not play (switched off, Effects Off)
				boolean titles = cfg.fishingRareTitles, entrance = big && titles && rarity.equals("MYTHIC")
						&& dev.skyglass.fishing.RareCatchFx.play(c.name(), rarityColor(rarity), rarity, doubleHook);
				if (big && titles && !entrance) rareTitle(c.name(), rarity, doubleHook);
				if (big) dev.skyglass.fishing.PartyCatch.own(c.name(), doubleHook); // your party gets where you are (1.59.32)
				dev.skyglass.fishing.SeaCreatures.caught(c.name(), rarityColor(rarity), big, doubleHook);
				doubleHook = false;
			} else if (t.contains("TROPHY FISH!") || t.contains("TROPHY FROG!")) {
				java.util.regex.Matcher m = TROPHY.matcher(t);
				if (m.find()) {
					if (m.group(1).equalsIgnoreCase("Golden Fish")) dev.skyglass.Addons.goldenFishCaught();
					String tier = m.group(2) == null ? "" : m.group(2);
					int col = switch (tier) {
						case "DIAMOND" -> 0x55FFFF;
						case "GOLD" -> 0xFFAA00;
						case "SILVER" -> 0xC8D2E0;
						case "BRONZE" -> 0xC47A3A;
						default -> 0x6BE68A;
					};
					boolean frog = t.contains("FROG");
					if (frog) dev.skyglass.fishing.TrophyCard.frog();
					dev.skyglass.fishing.TrophyCard.caught();
					dev.skyglass.track.Tracker.fishEvent();
					boolean fresh = dev.skyglass.fishing.Trophies.caught(m.group(1), tier.isEmpty() ? "ANY" : tier);
					dev.skyglass.fishing.TrophyShow.play(m.group(1), tier.isEmpty() ? "BRONZE" : tier, fresh, frog);
					if (fresh) { // this tier for the first time, whatever you had before
						Titles.showInstant("NEW DISCOVERY", m.group(1) + (tier.isEmpty() ? "" : " " + tier), col);
						Minecraft mc = Minecraft.getInstance();
						if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.PLAYER_LEVELUP, 0.8f, 1.4f);
					} else if (!dev.skyglass.fishing.TrophyShow.on() && (!tier.equals("BRONZE") || GlassConfig.get().fishingTrophyBronze)) {
						// with the trophy show on, the fish itself is the message: text only for a new discovery
						Titles.showInstant(m.group(1), (tier.isEmpty() ? "trophy" : tier + " trophy") + (frog ? " frog" : " fish"), col);
					}
				}
			} else if (t.contains("Golden Fish")) {
				Minecraft mc = Minecraft.getInstance();
				if (t.startsWith("You spot a Golden Fish")) {
					dev.skyglass.Addons.goldenFishSpotted();
					dev.skyglass.fishing.SeaCreatures.goldenFish();
					if (GlassConfig.get().fishingMoments) {
						dev.skyglass.gui.LuckShow.alert("GOLDEN FISH", "throw your rod at it", 0xFFAA00);
					} else {
						Titles.act("GOLDEN FISH", "throw your rod at it", 0xFFAA00);
					}
					if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.PLAYER_LEVELUP, 1f, 1.2f);
				} else if (t.contains("is weak")) {
					dev.skyglass.Addons.goldenFishWeak();
					Titles.act("GOLDEN FISH", "weak - reel it in!", 0x55FF55);
					if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1.8f);
				} else if (t.contains("escapes your hook")) {
					dev.skyglass.Addons.goldenFishEscaped();
					Titles.act("GOLDEN FISH", "hit - again", 0xFFE066);
				} else if (t.contains("swims back")) {
					dev.skyglass.Addons.goldenFishCaught();
					Titles.showInstant("GOLDEN FISH", "gone", 0xFF5555);
				}
			}
		}
	}

	/** The rarity whose colour a rare catch's title takes (the Feesh list), any case of the name; null when it is not on the list. */
	public static String rareCatchRarity(String name) {
		for (Map.Entry<String, String> e : RARE_CATCHES.entrySet()) if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
		return null;
	}

	public static int rarityColor(String r) {
		return switch (r) {
			case "MYTHIC" -> 0xFF55FF;
			case "LEGENDARY" -> 0xFFAA00;
			case "EPIC" -> 0xAA00AA;
			case "RARE" -> 0x5555FF;
			case "UNCOMMON" -> 0x55FF55;
			default -> 0xFFFFFF;
		};
	}



	// ---------------------------------------------------------------------------------------------- tick --

	private static void tick(Minecraft mc) {
		ServerAlerts.tick(mc);
		dev.skyglass.fishing.PartyCatch.tick(); // "Lootshare!" a moment after a Yeti's party line (1.59.33)
		if (mc.player == null || mc.level == null) {
			glow = new Int2IntOpenHashMap();
			return;
		}
		ticks++;
		GlassConfig cfg = GlassConfig.get();
		dev.skyglass.fishing.SeaCreatures.tick(mc);
		// the boss is there when the board says "Slay the boss!"
		if (cfg.slayerAlerts) {
			BoardState st = BoardReader.state();
			boolean up = st != null && st.slayerStatus != null && st.slayerStatus.toLowerCase(Locale.ROOT).startsWith("slay the boss"); // 5.2: never an estimate
			if (up && !bossUp) {
				bossAt = System.currentTimeMillis();
				SlayerHelper.bossUp(st.slayerBoss);
			}
			bossUp = up;
		}
		if (beacon != null) { // 2.1: the beacon's countdown stands in the middle while it is there
			double left = beaconLeft();
			Titles.hold("BEACON " + String.format(Locale.ROOT, "%.1fs", left), "break it", left < 2 ? 0xFF3030 : 0xFF7A3C);
		}
		if (ticks % 5 == 0) {
			Int2IntOpenHashMap next = new Int2IntOpenHashMap();
			Map<Integer, Vec3> seen = new HashMap<>();
			BoardState quest = BoardReader.state();
			boolean slaying = quest != null && quest.slayerBoss != null && !quest.slayerBoss.isEmpty() && SlayerHelper.slaying();
			if (cfg.slayerGlow && slaying) { // looking through every name tag only makes sense while you do slayer
				String mine = ("Spawned by: " + mc.player.getGameProfile().name()).toLowerCase(Locale.ROOT);
				for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
					String name = dev.skyglass.world.NameCache.plain(e); // Hypixel writes these tags with colour codes
					int color = -1;
					// 5.2: only a slayer boss's stack - Diana's mobs and what you hunt with a Black Hole carry "Spawned by" too
					if (name.toLowerCase(Locale.ROOT).contains(mine)) color = SlayerHelper.slayerBoss(SlayerHelper.columnName(mc, e)) ? 0xFF4040 : -1;
					else {
						for (String m : MINIBOSSES) {
							if (name.contains(m)) {
								color = 0xFFA030;
								break;
							}
						}
					}
					if (color < 0) continue;
					Entity body = under(mc, e);
					if (body != null && !next.containsKey(body.getId())) next.put(body.getId(), color);
				}
			}
			// The End: zealots (found by their name tags) glow in a slow rainbow; a special one - it carries an end portal frame - in gold
			if (cfg.zealotGlow && BoardReader.island() == dev.skyglass.board.Island.END) {
				for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof ArmorStand) || !e.hasCustomName() || !dev.skyglass.world.NameCache.plain(e).contains("Zealot")) continue;
					Entity body = under(mc, e);
					if (body == null) continue;
					// 5.2 (phase 17): a Zealot Bruiser (the Dragon's Nest's stronger one) in a colour of its own
					boolean bruiser = dev.skyglass.world.NameCache.plain(e).contains("Bruiser");
					boolean special = body instanceof net.minecraft.world.entity.monster.EnderMan em && em.getCarriedBlock() != null // #mc26.2
					//#mc26.3 boolean special = body instanceof net.minecraft.world.entity.monster.Enderman em && em.getCarriedBlock() != null
							&& em.getCarriedBlock().is(net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME);
					next.put(body.getId(), special ? 0xFFAA00 : bruiser ? 0xFF6A3D : RAINBOW);
					seen.put(body.getId(), body.position());
				}
			}
			// 6.12.2026: the Spider's Den - Arachne red, her brood orange, her keepers violet (only with the soft cheats unlocked)
			if (cfg.arachneGlow && dev.skyglass.world.Soft.on() && BoardReader.island() == dev.skyglass.board.Island.SPIDER) {
				for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
					int c = Arachne.glow(dev.skyglass.world.NameCache.plain(e));
					if (c < 0) continue;
					Entity body = under(mc, e);
					if (body != null && !next.containsKey(body.getId())) next.put(body.getId(), c);
				}
			}
			// your zealot kills: from the bestiary widget when the tab list shows Zealots (only your own kills move it - 1.57.0: kills of
			// other players next to you counted too); without it a zealot that was there a moment ago and is dead now, close to you
			int fromTab = BoardReader.island() == dev.skyglass.board.Island.END ? ZEALOT_KILLS.read() : 0;
			if (fromTab > 0) {
				zealotKills += fromTab;
				sinceSpecial += fromTab;
			}
			boolean byTab = ZEALOT_KILLS.live();
			for (Map.Entry<Integer, Vec3> z : ZEALOTS.entrySet()) {
				if (byTab || seen.containsKey(z.getKey())) continue;
				Entity gone = mc.level.getEntity(z.getKey());
				boolean dead = gone == null || !gone.isAlive();
				if (dead && z.getValue().distanceTo(mc.player.position()) < 20) {
					zealotKills++;
					sinceSpecial++;
				}
			}
			ZEALOTS.clear();
			ZEALOTS.putAll(seen);
			// Voidgloom Seraph: the beacon it throws has to be destroyed in a few seconds
			net.minecraft.core.BlockPos found = null;
			if (cfg.slayerBeacon && bossUp && quest != null && quest.slayerBoss != null && quest.slayerBoss.contains("Voidgloom")) {
				net.minecraft.core.BlockPos c = mc.player.blockPosition();
				for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-16, -6, -16), c.offset(16, 6, 16))) {
					if (mc.level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.BEACON)) {
						found = p.immutable();
						break;
					}
				}
			}
			if (found != null && (beacon == null || !beacon.equals(found))) {
				beaconAt = System.currentTimeMillis(); // 2.1: its clock starts when it lands
				dev.skyglass.sound.Tones.play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.5f);
			}
			beacon = found;
			glow = next;
		}
		// the bite (title, sound, ring) lives in one place since 1.56.25: fishing/BiteRing - this used to show every number near the
		// bobber as a big title (damage, other players' timers: "19", "100")
	}

	/** In the world: the Voidgloom's beacon in a red box, seen through everything. */
	public static void emit() {
		net.minecraft.core.BlockPos b = beacon;
		if (b == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !mc.level.getBlockState(b).is(net.minecraft.world.level.block.Blocks.BEACON)) return; // broken: gone this frame
		net.minecraft.gizmos.Gizmos.cuboid(new net.minecraft.world.phys.AABB(b), net.minecraft.gizmos.GizmoStyle.strokeAndFill(0xFFFF4040, 4f, 0x50FF4040)).setAlwaysOnTop();
		// 2.1 (asked for): a line from you to it and its seconds over it
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		Vec3 from = cam.add(mc.player.getViewVector(1f).scale(0.6)).add(0, -0.08, 0);
		Vec3 to = Vec3.atCenterOf(b);
		double left = beaconLeft();
		int c = left < 2 ? 0xFFFF3030 : 0xFFFF7A3C;
		net.minecraft.gizmos.Gizmos.line(from, to, c, 3.5f).setAlwaysOnTop();
		net.minecraft.gizmos.Gizmos.billboardText(String.format(Locale.ROOT, "%.1fs", left), to.add(0, 1.1, 0),
				net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(c).withScale(0.45f)).setAlwaysOnTop();
	}

	/** The Yang Glyph goes off five seconds after it lands (wiki); when it landed is when the scan first saw it. */
	private static final long BEACON_MS = 5000;
	private static long beaconAt;

	private static double beaconLeft() {
		return Math.max(0, (BEACON_MS - (System.currentTimeMillis() - beaconAt)) / 1000.0);
	}

	/** The mob a name tag belongs to: the nearest living thing right under it. */
	private static Entity under(Minecraft mc, Entity tag) {
		Entity best = null;
		double bd = Double.MAX_VALUE;
		Vec3 p = tag.position();
		for (Entity e : mc.level.getEntities(tag, tag.getBoundingBox().inflate(1.5, 4, 1.5), x -> x instanceof LivingEntity && !(x instanceof ArmorStand) && x != mc.player)) {
			if (e instanceof Player pl && pl.getGameProfile().name().matches("\\w{3,16}") && mc.getConnection() != null && mc.getConnection().getPlayerInfo(pl.getUUID()) != null
					&& pl.getUUID().version() == 4) continue; // a real player standing there
			double dx = e.getX() - p.x, dz = e.getZ() - p.z;
			double d = dx * dx + dz * dz + Math.abs(e.getY() - p.y) * 0.05;
			if (d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}
}
