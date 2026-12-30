package dev.skyglass.foraging;

import dev.skyglass.pace.Beat;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.BoardState;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Titles;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * One trip into the Critter Safari (1.54.3): it starts when you get there (back within two minutes is the same trip) and keeps what you
 * caught - each kind once, from your capture lines in the chat - your capsules, the quest items you carry, and the time (the Safari
 * closes after about an hour). From that: the Safari card on the HUD (capsules, minutes left, how many caught, the kinds per biome as
 * bars, what the big ones still need), a small pop for every new kind, a title when the Wumpa can come (one of every other Icy critter
 * caught), at 10 and 5 minutes left, and when the capsules run out (with the key for /warp torrhus if you set one under Keys) - and a
 * short recap when you leave. Nothing is sent: you play, SkyGlass keeps count.
 */
public final class SafariRun {
	private SafariRun() {
	}

	private static final Pattern CAPTURED = Pattern.compile("Captured Mobs: (\\d[\\d,]*)");
	private static final String[] ITEM_NAMES = {"Soothing Incense", "Orange Gem", "Purple Gem", "Lime Gem", "Shining Coin", "Yogi Berry", "Wriggleworm",
			"Bag of Seeds", "Wholesale Wheat", "Flavor-packed Fish", "Lush Lily Pad"};
	private static final long HOUR = 60 * 60_000L;

	private static boolean active, endShown, wumpaShown, warned10, warned5;
	/** When the trip started; since when you hold no capsule (0: you hold some). */
	private static long since, zeroSince;
	private static int captured = -1, capsules = -1, ticks, away, there;
	/** So many ticks in a row it has to be the Safari: right after you left it, the board still says so for a moment. */
	private static final int SURE = 40;
	private static Object lastLevel;
	private static final Set<String> CAUGHT = new LinkedHashSet<>();
	private static final Map<String, Integer> ITEMS = new HashMap<>();
	private static Widget card;
	private static long cardAt;

	public static void init() {
		Beat.end("foraging.SafariRun", SafariRun::tick);
		ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
			if (!overlay && active) chat(msg.getString().strip());
		});
	}

	static boolean active() {
		return active;
	}

	static boolean caught(String name) {
		return CAUGHT.contains(name);
	}

	static int item(String name) {
		return ITEMS.getOrDefault(name, 0);
	}

	private static int caughtIn(SafariData.Biome b) {
		int n = 0;
		for (String s : CAUGHT) {
			SafariData.Critter c = SafariData.byName(s);
			if (c != null && c.biome() == b) n++;
		}
		return n;
	}

	/** The Icy critters still missing before the Wumpa comes (one of every other one). */
	private static int icyLeft() {
		int n = 0;
		for (SafariData.Critter c : SafariData.ALL) if (c.biome() == SafariData.Biome.ICY && !c.name().equals("Wumpa") && !CAUGHT.contains(c.name())) n++;
		return n;
	}

	// ------------------------------------------------------------------------------------------------ the trip

	private static void tick(Minecraft mc) {
		if (mc.level != lastLevel) { // another world: leaving the Safari ends the trip at once (no reading of the next world's inventory)
			lastLevel = mc.level;
			there = 0;
			if (active) end();
		}
		if (mc.player == null || mc.level == null) return;
		long now = System.currentTimeMillis();
		if (HuntingEsp.inSafari()) {
			away = 0;
			if (!active && ++there > SURE) start(now);
		} else {
			there = 0;
			if (active && ++away > 60) end();
		}
		if (!active || ++ticks % 10 != 0) return;
		BoardState st = BoardReader.state();
		if (st != null) {
			for (String l : st.lines) {
				Matcher m = CAPTURED.matcher(l);
				if (!m.find()) continue;
				try {
					captured = Integer.parseInt(m.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
					// an odd line: keep the last count
				}
			}
		}
		// the capsules and the quest items you carry
		int caps = 0;
		ITEMS.clear();
		Inventory inv = mc.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			if (SbKey.idOf(s).contains("CRITTER_CAPSULE")) {
				caps += s.getCount();
				continue;
			}
			String name = ItemUtil.name(s).toLowerCase(Locale.ROOT);
			for (String n : ITEM_NAMES) if (name.contains(n.toLowerCase(Locale.ROOT))) ITEMS.merge(n, s.getCount(), Integer::sum);
		}
		// out of capsules: only after seven seconds without one - a capsule that missed comes back after five
		if (caps > 0) {
			zeroSince = 0;
			endShown = false;
		} else if (capsules > 0 || zeroSince > 0) {
			if (zeroSince == 0) zeroSince = now;
			if (!endShown && now - zeroSince > 7_000 && now - since > 30_000) {
				endShown = true;
				String key = keyName("warp torrhus");
				Titles.act("Out of capsules", key != null ? "Press " + key + " for /warp torrhus" : "/warp torrhus takes you back", Ui.ORANGE);
			}
		}
		capsules = caps;
		long in = now - since;
		if (in > HOUR - 10 * 60_000L && !warned10) {
			warned10 = true;
			Titles.show("10 minutes left", "the Critter Safari closes after an hour", Ui.ORANGE);
		} else if (in > HOUR - 5 * 60_000L && !warned5) {
			warned5 = true;
			Titles.show("5 minutes left", "in the Critter Safari", Ui.RED);
		}
	}

	/** A new trip (you cannot go back into a Safari you left, so every start is a new one). */
	private static void start(long now) {
		since = now;
		zeroSince = 0;
		CAUGHT.clear();
		captured = -1;
		capsules = -1;
		endShown = wumpaShown = warned10 = warned5 = false;
		card = null;
		active = true;
	}

	private static void end() {
		active = false;
		int n = captured > 0 ? captured : CAUGHT.size();
		if (n > 0 && GlassConfig.get().safariHud) LuckShow.flash("Safari done", n + " caught · " + CAUGHT.size() + " of 37 kinds", Ui.MINT);
	}

	/** A capture line of yours ("CAPTURE! You caught a Foxtrot …", your SPARKLING catch): that kind is caught. */
	private static void chat(String t) {
		Minecraft mc = Minecraft.getInstance();
		boolean mine = t.startsWith("CAPTURE!") || t.contains("You caught") || t.contains("You captured")
				|| t.startsWith("You sent ") && t.contains("to your Hunting Box") // a caught critter's shard goes to the box
				|| mc.player != null && t.startsWith("SPARKLING! " + mc.player.getGameProfile().name() + " ");
		if (!mine) return;
		SafariData.Critter c = SafariData.in(t);
		if (c == null || !CAUGHT.add(c.name())) return;
		LuckShow.pop("New: " + c.name() + " · " + c.biome().title + " " + caughtIn(c.biome()) + "/" + SafariData.count(c.biome()), c.rarity().rgb, null);
		card = null;
		if (!wumpaShown && icyLeft() == 0 && !CAUGHT.contains("Wumpa")) {
			wumpaShown = true;
			LuckShow.alert("WUMPA", "every Icy critter caught - it comes now", dev.skyglass.data.Rarity.LEGENDARY.rgb);
		}
	}

	/** The key set for a command under Keys ("warp torrhus"), or null. */
	private static String keyName(String command) {
		Integer code = GlassConfig.get().keybinds.get(command);
		if (code == null || code < 0) return null;
		return dev.skyglass.util.Mc.keyName(code);
	}

	// ------------------------------------------------------------------------------------------------ the card

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().safariHud || !active || mc.player == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (card == null || now - cardAt > 500) {
			cardAt = now;
			card = build(now).layout(mc.font);
		}
		card.show(g, mc.font, 6, Math.round(g.guiHeight() * 0.28f));
	}

	private static Widget build(long now) {
		int minutes = (int) Math.ceil(Math.max(0, HOUR - (now - since)) / 60_000.0);
		Widget w = Widget.of("safari", Signs.PAW, Ui.MINT, "Critter Safari", 176).trailing("~" + minutes + " min", minutes <= 10 ? 0xFF000000 | Ui.ORANGE : Ui.SECONDARY);
		w.hero(capsules < 0 ? "-" : String.valueOf(capsules), capsules == 1 ? "capsule" : "capsules").heroColor(0xFF000000 | Ui.MINT);
		int n = captured >= 0 ? captured : CAUGHT.size();
		w.row("Caught", String.valueOf(n)).sign(Signs.CHECK, Hues.GOOD);
		w.band(Signs.PAW, "Kinds", Ui.MINT, CAUGHT.size() + "/" + SafariData.ALL.size());
		int[] color = {0xD98A5C, Hues.FORAGING, Hues.PERKS, 0x8CD0F8}, sign = {Signs.GEM, Signs.TREE, Signs.GHOST, Signs.SNOW}; // Cavern, Forest, Haunted, Icy
		for (SafariData.Biome b : SafariData.Biome.values()) {
			int have = caughtIn(b), of = SafariData.count(b), i = b.ordinal();
			w.row(null, b.title, Ui.LABEL, have + "/" + of, have == of ? "all" : "").sign(sign[i], Bands.readable(color[i])).fill(have / (double) of, color[i]);
		}
		w.band(Signs.STAR, "The big ones", Hues.MONEY); // what they still need
		if (!CAUGHT.contains("Wumpa")) {
			int left = icyLeft();
			w.row("Wumpa", left == 0 ? "comes now" : left + " Icy kinds left").sign(Signs.SNOW, 0x8CD0F8);
		}
		if (!CAUGHT.contains("Doomspiral")) w.row("Doomspiral", "Incense " + Math.min(4, item("Soothing Incense")) + "/4").sign(Signs.GHOST, Hues.PERKS);
		if (!CAUGHT.contains("Gemzie")) {
			int gems = Math.min(1, item("Orange Gem")) + Math.min(1, item("Purple Gem")) + Math.min(1, item("Lime Gem"));
			w.row("Gemzie", "Gems " + gems + "/3").sign(Signs.GEM, 0xD98A5C);
		}
		if (!CAUGHT.contains("Gimmiegold") && item("Shining Coin") > 0) w.row("Gimmiegold", "Coin in basement water").sign(Signs.COIN, Hues.MONEY);
		if (!CAUGHT.contains("Scrappy")) {
			int food = item("Wholesale Wheat") + item("Flavor-packed Fish") + item("Lush Lily Pad");
			if (food > 0) w.row("Scrappy", "Food " + Math.min(3, food) + "/3").sign(Signs.COOKIE, Hues.FORGE);
		}
		boolean birds = !CAUGHT.contains("Bluebird") || !CAUGHT.contains("Parakeet") || !CAUGHT.contains("Macaw");
		int berry = item("Yogi Berry"), worm = item("Wriggleworm"), seeds = item("Bag of Seeds");
		if (birds && berry + worm + seeds > 0) w.row("Birds", "Berry " + berry + " · Worm " + worm + " · Seeds " + seeds).sign(Signs.TREE, Hues.FORAGING);
		String next = SafariGuide.next();
		if (!next.isEmpty()) w.foot("Next: " + next);
		return w;
	}
}
