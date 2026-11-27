package dev.skyglass.combat;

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
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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

	/** For a sea creature's catch line: {name, rarity colour, rarity, rare}; null for any other line. */
	public static Object[] creatureInfo(String chatLine) {
		Creature c = CREATURES.get(chatLine);
		return c == null ? null : new Object[] {c.name(), rarityColor(c.rarity()), c.rarity(), c.rare()};
	}
	/** Entity id → glow colour, worked out a few times a second. */
	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	private static final int RAINBOW = 0x1000000;
	/** "RARE DROP! Foul Flesh (+186% ✯ Magic Find)", "CRAZY RARE DROP! (Scythe Blade) (+...)", "PET DROP! 2x ..." */
	private static final java.util.regex.Pattern RARE_DROP = java.util.regex.Pattern.compile(
			"^(RARE|VERY RARE|CRAZY RARE|INSANE|PET|RNGESUS INCARNATE|PRAY TO RNGESUS) DROP!\\s+\\(?(?:(\\d+)x )?([^()]+?)\\)?(?:\\s+\\(\\+[^)]*\\))?\\s*$");

	/** What an item is worth: Bazaar sell, else lowest BIN, else NPC (0: unknown). */
	public static double worthOf(String id) {
		return worth(id);
	}

	static double worth(String id) {
		if (id == null) return 0;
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
	/** Zealots: killed near you this session, since the last special one, and how many specials came. */
	public static int zealotKills, sinceSpecial, specials;
	private static final Map<Integer, Vec3> ZEALOTS = new HashMap<>();
	/** The Voidgloom's beacon (Yang Glyph), while it stands. */
	private static net.minecraft.core.BlockPos beacon;
	private static boolean bossUp;
	private static long bossAt;
	private static boolean biting;
	private static boolean doubleHook;
	private static int ticks;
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
				CREATURES.put(c.get("chat").getAsString(), cr);
				dev.skyglass.fishing.SeaCreatures.known(cr.name());
				if (cr.rare() || cr.rarity().equals("LEGENDARY") || cr.rarity().equals("MYTHIC")) dev.skyglass.fishing.SeaCreatures.rare(cr.name());
			}
		} catch (Throwable t) {
			SkyGlass.LOGGER.warn("Sea creature data missing: {}", t.toString());
		}
		ClientTickEvents.END_CLIENT_TICK.register(Alerts::tick);
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) for (String line : message.getString().replaceAll("\u00a7.", "").split("\n")) onChat(line); // one message can hold several lines
		});
	}

	/** The outline colour of a slayer boss or miniboss, or -1. */
	public static int glowColor(Entity e) {
		int sea = dev.skyglass.fishing.SeaCreatures.glowColor(e);
		if (sea >= 0) return sea;
		int sl = SlayerHelper.glowColor(e); // pups, and a Demonlord in its attunement's colour
		if (sl >= 0) return sl;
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
		Cooldowns.onChat(t);
		dev.skyglass.inventory.TradeAlerts.onChat(t);
		if (dev.skyglass.foraging.Shards.onChat(t)) return; // a shard line: its own moment, nothing else
		dev.skyglass.fishing.FishingExtras.onChat(t);
		dev.skyglass.mining.MetalDetector.onChat(t);
		dev.skyglass.events.Diana.onChat(t);
		dev.skyglass.events.CrimsonAlerts.onChat(t);
		dev.skyglass.events.Hoppity.onChat(t);
		dev.skyglass.mining.MiningFx.onChat(t);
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
		if (cfg.zealotAlert && t.toLowerCase(Locale.ROOT).contains("special zealot") && t.toLowerCase(Locale.ROOT).contains("spawned")) {
			Titles.show("SPECIAL ZEALOT", sinceSpecial > 0 ? "after " + sinceSpecial + " zealots" : "", 0xFFAA00);
			specials++;
			sinceSpecial = 0;
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
		}
		if (t.startsWith("ENDER NODE! You found ")) EndHud.node();
		if (cfg.vanquisherAlert && t.equals("A Vanquisher is spawning nearby!")) {
			Titles.show("VANQUISHER", "spawning nearby", 0xAA00AA);
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.6f);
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
				Titles.show(kind.toUpperCase(Locale.ROOT) + " DRAGON", "has spawned", col);
			}
		}
		if (cfg.rareDropTitles) {
			java.util.regex.Matcher rd = RARE_DROP.matcher(t);
			if (rd.matches() && !ghostDrop) {
				String kind = rd.group(1);
				int n = rd.group(2) != null ? Integer.parseInt(rd.group(2)) : 1;
				String item = rd.group(3).strip();
				String id = dev.skyglass.garden.Visitors.idOf(item);
				net.minecraft.world.item.ItemStack pic = dev.skyglass.data.Icons.of(id);
				double v = worth(id) * n;
				if (cfg.luckDrops && dev.skyglass.gui.LuckShow.on()) dev.skyglass.gui.LuckShow.drop(kind, (n > 1 ? n + "x " : "") + item, pic, v);
				else if (!kind.equals("RARE")) Titles.show(item, kind + " DROP", 0xAA00AA);
				SlayerHelper.drop(item, pic, v);
			}
		}
		if (cfg.fishingAlerts) {
			if (t.startsWith("It's a Double Hook!")) {
				doubleHook = true;
				dev.skyglass.fishing.RareCatchFx.doubleHook();
				return;
			}
			Creature c = CREATURES.get(t);
			if (c != null) {
				boolean big = c.rare() || c.rarity().equals("LEGENDARY") || c.rarity().equals("MYTHIC");
				if (big && !dev.skyglass.fishing.RareCatchFx.play(c.name(), rarityColor(c.rarity()), c.rarity(), doubleHook))
					Titles.showInstant(c.name(), (doubleHook ? "Double Hook · " : "") + c.rarity(), rarityColor(c.rarity()));
				dev.skyglass.fishing.SeaCreatures.caught(c.name(), rarityColor(c.rarity()), big, doubleHook);
				doubleHook = false;
			} else if (t.contains("TROPHY FISH!") || t.contains("TROPHY FROG!")) {
				java.util.regex.Matcher m = TROPHY.matcher(t);
				if (m.find()) {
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
						if (mc.player != null) mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.8f, 1.4f);
					} else if ((!GlassConfig.get().trophyShow || !dev.skyglass.gui.LuckShow.on()) && (!tier.equals("BRONZE") || GlassConfig.get().fishingTrophyBronze)) {
						// with the trophy show on, the fish itself is the message: text only for a new discovery
						Titles.showInstant(m.group(1), (tier.isEmpty() ? "trophy" : tier + " trophy") + (frog ? " frog" : " fish"), col);
					}
				}
			} else if (t.contains("Golden Fish")) {
				Minecraft mc = Minecraft.getInstance();
				if (t.startsWith("You spot a Golden Fish")) {
					dev.skyglass.fishing.SeaCreatures.goldenFish();
					if (GlassConfig.get().fishingMoments) {
						dev.skyglass.gui.LuckShow.alert("GOLDEN FISH", "throw your rod at it", 0xFFAA00);
					} else {
						Titles.showInstant("GOLDEN FISH", "throw your rod at it", 0xFFAA00);
					}
					if (mc.player != null) mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 1f, 1.2f);
				} else if (t.contains("is weak")) {
					Titles.showInstant("GOLDEN FISH", "weak - reel it in!", 0x55FF55);
					if (mc.player != null) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1.8f);
				} else if (t.contains("escapes your hook")) {
					Titles.showInstant("GOLDEN FISH", "hit - again", 0xFFE066);
				} else if (t.contains("swims back")) {
					Titles.showInstant("GOLDEN FISH", "gone", 0xFF5555);
				}
			}
		}
	}

	private static int rarityColor(String r) {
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
			boolean up = st != null && st.slayerStatus != null && st.slayerStatus.toLowerCase(Locale.ROOT).startsWith("slay the boss");
			if (up && !bossUp) {
				bossAt = System.currentTimeMillis();
				SlayerHelper.bossUp(st.slayerBoss);
			}
			bossUp = up;
		}
		if (ticks % 5 == 0) {
			Int2IntOpenHashMap next = new Int2IntOpenHashMap();
			Map<Integer, Vec3> seen = new HashMap<>();
			BoardState quest = BoardReader.state();
			boolean slaying = quest != null && quest.slayerBoss != null && !quest.slayerBoss.isEmpty();
			if (cfg.slayerGlow && slaying) { // looking through every name tag only makes sense while a slayer quest runs
				String mine = ("Spawned by: " + mc.player.getGameProfile().name()).toLowerCase(Locale.ROOT);
				for (Entity e : mc.level.entitiesForRendering()) {
					if (!(e instanceof ArmorStand) || !e.hasCustomName()) continue;
					String name = dev.skyglass.world.NameCache.plain(e); // Hypixel writes these tags with colour codes
					int color = -1;
					if (name.toLowerCase(Locale.ROOT).contains(mine)) color = 0xFF4040;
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
					boolean special = body instanceof net.minecraft.world.entity.monster.EnderMan em && em.getCarriedBlock() != null
							&& em.getCarriedBlock().is(net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME);
					next.put(body.getId(), special ? 0xFFAA00 : RAINBOW);
					seen.put(body.getId(), body.position());
				}
			}
			// a zealot that was there a moment ago and is dead now, close to you: a kill
			for (Map.Entry<Integer, Vec3> z : ZEALOTS.entrySet()) {
				if (seen.containsKey(z.getKey())) continue;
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
				for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-12, -6, -12), c.offset(12, 6, 12))) {
					if (mc.level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.BEACON)) {
						found = p.immutable();
						break;
					}
				}
			}
			if (found != null && beacon == null) {
				Titles.show("BEACON", "Break it", 0xFF5555);
				mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 0.5f);
			}
			beacon = found;
			glow = next;
		}
		// a bite: the "!!!" tag at the bobber
		if (cfg.fishingAlerts) { // every tick: the bite title is there and gone with the tag
			boolean now = false;
			Entity hook = mc.player.fishing;
			if (hook != null) {
				for (Entity e : mc.level.getEntities(hook, hook.getBoundingBox().inflate(4), x -> x instanceof ArmorStand && x.hasCustomName())) {
					String tag = dev.skyglass.world.NameCache.plain(e).trim();
					if (tag.equals("!!!")) {
						now = true;
						break;
					}
					if (tag.matches("\\d+(\\.\\d+)?")) Titles.hold(tag, "", 0xFFE64D); // the countdown, as large as the bite title, in yellow
				}
			}
			if (now) Titles.hold("!!!", "", 0xFF5555); // there as long as the bite lasts
			if (now && !biting) mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1.6f);
			biting = now;
		}
	}

	/** In the world: the Voidgloom's beacon in a red box, seen through everything. */
	public static void emit() {
		net.minecraft.core.BlockPos b = beacon;
		if (b == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !mc.level.getBlockState(b).is(net.minecraft.world.level.block.Blocks.BEACON)) return; // broken: gone this frame
		net.minecraft.gizmos.Gizmos.cuboid(new net.minecraft.world.phys.AABB(b), net.minecraft.gizmos.GizmoStyle.strokeAndFill(0xFFFF4040, 4f, 0x50FF4040)).setAlwaysOnTop();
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
