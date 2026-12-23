package dev.skyglass.nav;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.properties.Property;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The fairy soul guide: {@code /sg souls} always leads to the soul that is the shortest <b>walk</b> away of those you have not found, along
 * the island's paths ({@link IslandGraph}), and marks it with a dark purple box. "SOUL! You found a Fairy Soul!" and "You have already found
 * that Fairy Soul!" mark the soul nearest to you (within 10 blocks), and it goes on to the next. The "Fairy Souls Guide" menu marks an
 * island whose souls are all found; {@code /sg souls reset} and {@code /sg souls foundall} do it by hand.
 * <p>
 * The souls: the NotEnoughUpdates-REPO's list (MIT); the path point beside each of them: the SkyHanni-REPO's island graphs (MIT) - both
 * fetched together by tools/shrepo_graphs.py, as Hypixel rebuilds islands now and then (23.12.2026: 12 of the Hub's souls and all of the Gold
 * Mine's and the Deep Caverns' stood where nothing is any more). A listed soul that is not there when you stand beside it is passed over.
 * What is found is remembered per island in config/skyglass/fairysouls.json.
 */
public final class FairySouls {
	private FairySouls() {
	}

	private static final int PURPLE = 0xAA00AA;
	/** What the guide's targets are called: "12/81 Fairy Souls (14.8%)". */
	private static final String NAME = " Fairy Souls (";
	private static final Pattern NEW = Pattern.compile("^SOUL! You found a Fairy Soul!$");
	private static final Pattern AGAIN = Pattern.compile("^You have already found that Fairy Soul!$");
	private static final Pattern GUIDE = Pattern.compile("Fairy Souls: (\\d+)\\s*/\\s*(\\d+)");

	private static Map<String, Set<Long>> found = new HashMap<>();
	private static Path file;
	private static boolean guiding;
	private static int ticks;

	/** The souls left to find on this island and in this level, worked out again when one of the two changes; null: not worked out. */
	private static List<BlockPos> left;
	private static String leftOn;
	private static Object leftIn;
	/** The soul the guide leads to, and the spot its box is drawn at. */
	private static BlockPos aim;
	private static Vec3 shown;
	/** The ways from where you are: worked out again every two seconds, and sooner once you walked on. */
	private static IslandGraph.Ways ways;
	private static Vec3 waysFrom = Vec3.ZERO;
	private static int waysAge;
	/** Listed souls that are not there any more; a soul was seen at its listed place (so SkyGlass knows how one looks); looks that saw none. */
	private static final Set<BlockPos> GONE = new HashSet<>();
	private static boolean proven, told;
	private static int blank;

	public static void init() {
		file = GlassConfig.dir().resolve("fairysouls.json");
		load();
		ClientTickEvents.END_CLIENT_TICK.register(FairySouls::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (overlay) return;
			String t = dev.skyglass.util.Rx.noCodes(msg.getString()).strip();
			if (NEW.matcher(t).matches() || AGAIN.matcher(t).matches()) foundNearby();
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs) || !screen.getTitle().getString().contains("Fairy Souls Guide")) return;
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (mc.player != null && mc.player.tickCount % 20 == 0) readGuide(mc, cs);
			});
		});
	}

	public static String texture(ItemStack head) {
		ResolvableProfile p = (ResolvableProfile) head.get(DataComponents.PROFILE);
		if (p == null) return "";
		for (Property prop : p.partialProfile().properties().get("textures")) {
			try {
				JsonObject o = JsonParser.parseString(new String(Base64.getDecoder().decode(prop.value()))).getAsJsonObject();
				String url = o.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
				return url.substring(url.lastIndexOf('/') + 1);
			} catch (RuntimeException ignored) {
			}
		}
		return "";
	}

	// ------------------------------------------------------------------------------------------------ souls ---

	/** Every fairy soul of each island: the NotEnoughUpdates-REPO's list (MIT, fairy_souls.json), by island name, as blocks. */
	private static Map<String, List<BlockPos>> known;

	static List<BlockPos> souls(String island) {
		if (known == null) {
			known = new HashMap<>();
			try (var in = FairySouls.class.getResourceAsStream("/assets/skyglass/data/fairy_souls.json")) {
				if (in != null) {
					JsonObject o = JsonParser.parseReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
					for (var e : o.entrySet()) {
						List<BlockPos> l = new ArrayList<>();
						for (var p : e.getValue().getAsJsonArray()) {
							var a = p.getAsJsonArray();
							l.add(new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()));
						}
						known.put(e.getKey(), List.copyOf(l));
					}
				}
			} catch (Exception e) {
				SkyGlass.LOGGER.warn("Fairy soul list could not be read: {}", e.toString());
			}
		}
		return known.getOrDefault(island, List.of());
	}

	private static Set<Long> foundOn(String island) {
		return found.computeIfAbsent(island, k -> new HashSet<>());
	}

	/** Found: the very block, or one within 3 blocks (older SkyGlass versions remembered where a soul was seen live). */
	static boolean isFound(Set<Long> f, BlockPos s) {
		if (f.contains(s.asLong())) return true;
		for (long l : f) {
			int dx = BlockPos.getX(l) - s.getX(), dy = BlockPos.getY(l) - s.getY(), dz = BlockPos.getZ(l) - s.getZ();
			if (dx * dx + dy * dy + dz * dz <= 9) return true;
		}
		return false;
	}

	/** The soul a "SOUL!" message is about: the nearest of all the island's souls within 10 blocks of {@code me} (or of {@code alt}). */
	static BlockPos nearest(List<BlockPos> souls, Vec3 me, Vec3 alt) {
		for (Vec3 p : alt == null ? List.of(me) : List.of(me, alt)) {
			BlockPos best = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos s : souls) {
				double d = Vec3.atCenterOf(s).distanceToSqr(p);
				if (d < bd) {
					bd = d;
					best = s;
				}
			}
			if (best != null && bd < 100) return best;
		}
		return null;
	}

	/**
	 * Where a soul is seen: its head sits in the upper half of the block under the one the list names (16 of 16 souls of the Hub that
	 * SkyGlass saw live, 23.12.2026). The bottom of its box.
	 */
	static Vec3 place(BlockPos soul) {
		return new Vec3(soul.getX() + 0.5, soul.getY() - 0.8, soul.getZ() + 0.5);
	}

	/** The soul itself, once it is loaded: the armour stand with a soul's head at its listed place; the bottom of its box, or null. */
	private static Vec3 seen(Minecraft mc, BlockPos soul) {
		for (ArmorStand a : mc.level.getEntitiesOfClass(ArmorStand.class, new AABB(soul).inflate(4))) {
			ItemStack head = a.getItemBySlot(EquipmentSlot.HEAD);
			if (!head.isEmpty() && GlassConfig.get().fairySoulTextures.contains(texture(head))) return a.position().add(0, a.isSmall() ? 0.4 : 1.2, 0);
		}
		return null;
	}

	/** How far it is to walk to a soul; without paths on this island as the crow flies. */
	private static double blocks(BlockPos soul, Vec3 me) {
		return ways == null ? Vec3.atCenterOf(soul).distanceTo(me) : ways.blocks(IslandGraph.soulNode(ways.g, soul));
	}

	// ------------------------------------------------------------------------------------------------- tick ---

	private static void tick(Minecraft mc) {
		if (!guiding || mc.level == null || mc.player == null || ++ticks % 10 != 0) return;
		if (!GlassConfig.get().fairySouls) {
			stop();
			return;
		}
		String island = Waypoints.island();
		if (island.isEmpty()) return;
		if (left == null || !island.equals(leftOn) || mc.level != leftIn) {
			leave();
			leftOn = island;
			leftIn = mc.level;
			Set<Long> f = foundOn(island);
			left = new ArrayList<>(souls(island).stream().filter(s -> !isFound(f, s) && !GONE.contains(s)).toList());
			if (left.isEmpty() && !souls(island).isEmpty()) say("All " + souls(island).size() + " Fairy Souls on " + island + " are found.");
		}
		Navigator.Target cur = Navigator.target();
		boolean mine = cur != null && cur.name().contains(NAME);
		if (left.isEmpty() || cur != null && !mine) return; // a way you chose yourself stays
		look(mc);
		if (left.isEmpty()) return;
		Vec3 me = mc.player.position();
		if (ways == null || ++waysAge >= 4 || waysFrom.distanceTo(me) > 6) {
			ways = IslandGraph.ways(mc);
			waysFrom = me;
			waysAge = 0;
		}
		BlockPos next = IslandGraph.nearest(left, s -> blocks(s, me), aim);
		if (next == null) { // no path from here leads to any of them
			if (BoardReader.island() == Island.DWARVEN) {
				otherHalf(me);
				return;
			}
			next = IslandGraph.nearest(left, s -> Vec3.atCenterOf(s).distanceTo(me), aim); // its box at least
		} else told = false;
		int total = (int) souls(island).stream().filter(s -> !GONE.contains(s)).count(), have = total - left.size();
		String label = have + "/" + total + NAME + String.format(Locale.ROOT, "%.1f", 100.0 * have / total) + "%)";
		if (mine && next.equals(aim) && cur.name().equals(label)) return;
		if (!next.equals(aim)) blank = 0;
		aim = next;
		Vec3 live = seen(mc, next);
		shown = live != null ? live : place(next);
		if (ways == null || !IslandGraph.goNode(label, ways.g, IslandGraph.soulNode(ways.g, next), shown, PURPLE, 2))
			Navigator.go(new Navigator.Target(label, shown, PURPLE, 2, true));
	}

	/**
	 * Looks at the soul the guide leads to: its box goes to the soul itself, and one that is not there although you stand beside it for two
	 * and a half seconds is passed over - but only once a soul was seen where the list has it, or a new look of theirs would hide them all.
	 */
	private static void look(Minecraft mc) {
		if (aim == null) return;
		double d = place(aim).distanceTo(mc.player.position());
		Vec3 live = d > 48 ? null : seen(mc, aim);
		if (live != null) {
			proven = true;
			blank = 0;
			if (!live.equals(shown)) IslandGraph.box(shown = live);
		} else if (d > 10 || !mc.level.isLoaded(aim)) blank = 0;
		else if (++blank >= 5 && proven) {
			GONE.add(aim);
			left.remove(aim);
			leave();
			dev.skyglass.gui.LuckShow.say("No Fairy Soul here any more - on to the next", 0xD58BFF);
		}
	}

	/** The Dwarven Mines and the Glacite Tunnels are one island for Hypixel, but no path leads from one to the other. Said once. */
	private static void otherHalf(Vec3 me) {
		if (told) return;
		told = true;
		boolean in = IslandGraph.inTunnels(me);
		dev.skyglass.gui.LuckShow.say(left.size() + " more in the " + (in ? "Dwarven Mines - /warp mines" : "Glacite Tunnels - /warp base"), 0xD58BFF);
	}

	/** "SOUL!" or "already found": the soul nearest to you counts as found, and the route goes on. */
	private static void foundNearby() {
		Minecraft mc = Minecraft.getInstance();
		String island = Waypoints.island();
		if (mc.player == null || island.isEmpty()) return;
		Vec3 me = mc.player.position();
		BlockPos s = nearest(souls(island), me, mc.player.onGround() ? null : me.add(0, 10, 0));
		if (s == null) return;
		if (foundOn(island).add(s.asLong())) save();
		if (left == null || !island.equals(leftOn) || !left.remove(s) || !guiding) return;
		leave(); // on to the next, from here
		ticks = 9;
		if (left.isEmpty()) say("Found all " + souls(island).size() + " Fairy Souls on " + island + "!");
	}

	/** The "Fairy Souls Guide" menu: an island whose souls it says are all found ("Fairy Souls: 12/12") is marked so. */
	private static void readGuide(Minecraft mc, AbstractContainerScreen<?> cs) {
		boolean changed = false;
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			String island = dev.skyglass.util.Rx.noCodes(slot.getItem().getHoverName().getString()).strip();
			List<BlockPos> all = souls(island);
			ItemLore lore = slot.getItem().get(DataComponents.LORE);
			if (all.isEmpty() || lore == null) continue;
			for (Component l : lore.lines()) {
				Matcher m = GUIDE.matcher(dev.skyglass.util.Rx.noCodes(l.getString()));
				if (!m.find()) continue;
				int have = Integer.parseInt(m.group(1)), total = Integer.parseInt(m.group(2));
				if (total > 0 && have >= total) {
					Set<Long> f = foundOn(island);
					for (BlockPos s : all) changed |= f.add(s.asLong());
				}
				break;
			}
		}
		if (changed) {
			save();
			left = null; // worked out again
		}
	}

	// --------------------------------------------------------------------------------------------- commands ---

	/** Whether the guide is on (switched with /sg souls). */
	public static boolean active() {
		return guiding;
	}

	/** /sg souls: the way to this island's souls, one after the other - or, the second time, off again. */
	public static String toggle() {
		if (guiding) {
			stop();
			return "Fairy soul guide off.";
		}
		String island = Waypoints.island();
		if (souls(island).isEmpty()) return "No fairy souls are known on " + (island.isEmpty() ? "this island" : island) + ".";
		guiding = true;
		told = false;
		left = null;
		long left = souls(island).stream().filter(s -> !isFound(foundOn(island), s)).count();
		return left == 0 ? "All fairy souls on " + island + " are found already (/sg souls reset to start over)."
				: "Fairy soul guide on: " + left + " of " + souls(island).size() + " left on " + island + ".";
	}

	/** /sg souls reset (SkyHanni's /shsoulsreset): this island's souls count as not found. */
	public static String reset() {
		String island = Waypoints.island();
		if (island.isEmpty()) return "Not on an island.";
		foundOn(island).clear();
		GONE.clear();
		save();
		left = null;
		return "Reset found Fairy Souls on " + island + ".";
	}

	/** /sg souls foundall (SkyHanni's /shsoulsfoundall): every soul of this island counts as found. */
	public static String foundAll() {
		String island = Waypoints.island();
		if (souls(island).isEmpty()) return "No fairy souls are known here.";
		Set<Long> f = foundOn(island);
		for (BlockPos s : souls(island)) f.add(s.asLong());
		save();
		left = null;
		return "Marked all " + souls(island).size() + " Fairy Souls as found on " + island + ".";
	}

	private static void stop() {
		guiding = false;
		leave();
	}

	/** The way goes; the guide stays on and looks for the next one from where you are. */
	private static void leave() {
		Navigator.Target t = Navigator.target();
		if (t != null && t.name().contains(NAME)) Navigator.stop();
		aim = null;
		ways = null;
		blank = 0;
	}

	private static void say(String text) {
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal("[SkyGlass] " + text));
	}

	private static void load() {
		if (!Files.exists(file)) return;
		try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Map<String, Set<Long>> m = new Gson().fromJson(r, new TypeToken<Map<String, Set<Long>>>() { }.getType());
			if (m != null) found = new HashMap<>(m);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not read fairysouls.json: {}", e.toString());
		}
	}

	private static void save() {
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			new Gson().toJson(found, w);
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Could not save fairysouls.json: {}", e.toString());
		}
	}
}
