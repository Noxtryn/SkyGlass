package dev.skyglass.inventory;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.Sparkles;
import dev.skyglass.util.Rx;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Blacksmith's "Reforge Item" menu, made easy. Beside it a card lists every reforge the item in the menu can get, with what each one
 * gives at the item's rarity; the reforge it has now is marked. Click one to make it your target: once the item has it, the reforge button
 * stops (so you do not roll past it by accident) - Shift-click still rolls. An item with a reforge from a reforge stone (one the Blacksmith
 * cannot give, like Withered or Fabled) is protected the same way. Each roll is counted with what it cost.
 *
 * <p>The reforges and their stats come from the NotEnoughUpdates repository (MIT, licence bundled as reforges.LICENSE.txt).
 */
public final class ReforgeHelper {
	private ReforgeHelper() {
	}

	private record Reforge(String name, String modifier, String types, Map<String, Map<String, Double>> stats) {
	}

	private static final List<Reforge> ALL = new ArrayList<>();
	private static final Pattern COINS = Pattern.compile("([\\d,]+) Coins");
	private static final Pattern RARITY_LINE = Pattern.compile("\\b(COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL)\\b");
	private static final int W = 180, ROW = 19;

	private static AbstractContainerScreen<?> screen;
	// what the menu holds, read again only when the server changes it
	private static AbstractContainerMenu readMenu;
	private static int readState = Integer.MIN_VALUE;
	private static int itemSlot = -1, buttonSlot = -1;
	private static String category, modifier = "", itemKey;
	private static Rarity rarity;
	private static long cost;
	// rolls of the item in the menu
	private static String rolledKey, lastModifier;
	private static int rolls;
	private static long spent;
	private static long blockedAt, hitAt;
	private static boolean blockedStone;
	// the card as drawn: where, how big, and its rows
	private static float cardX, cardY, cardScale = 1f;
	private static final List<int[]> HITS = new ArrayList<>(); // x, y, w, h (card units), index into shown
	private static List<Reforge> shown = List.of();

	public static void init() {
		load();
		ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
			if (!(s instanceof AbstractContainerScreen<?> acs) || !isReforgeMenu(s)) return;
			if (screen != acs) {
				rolls = 0;
				spent = 0;
				rolledKey = null;
				lastModifier = null;
			}
			screen = acs;
			readState = Integer.MIN_VALUE;
			ScreenMouseEvents.allowMouseClick(s).register((sc, e) -> !GlassConfig.get().reforgeHelper || !cardClick(e.x(), e.y()));
			ScreenEvents.remove(s).register(sc -> {
				if (screen == acs) screen = null;
			});
		});
	}

	private static void load() {
		try (var in = ReforgeHelper.class.getResourceAsStream("/assets/skyglass/data/reforges.json")) {
			if (in == null) return;
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Map.Entry<String, JsonElement> e : o.entrySet()) {
				JsonObject r = e.getValue().getAsJsonObject();
				Map<String, Map<String, Double>> stats = new LinkedHashMap<>();
				for (Map.Entry<String, JsonElement> rs : r.getAsJsonObject("stats").entrySet()) {
					Map<String, Double> m = new LinkedHashMap<>();
					for (Map.Entry<String, JsonElement> st : rs.getValue().getAsJsonObject().entrySet()) m.put(st.getKey(), st.getValue().getAsDouble());
					stats.put(rs.getKey(), m);
				}
				ALL.add(new Reforge(e.getKey(), r.get("modifier").getAsString(), r.get("types").getAsString(), stats));
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Reforge data could not be read: {}", e.toString());
		}
	}

	static boolean isReforgeMenu(Screen s) {
		return s.getTitle().getString().startsWith("Reforge Item");
	}

	/** The kind of reforge an item takes, from its id and its rarity line ("LEGENDARY DUNGEON SWORD" -> SWORD/ROD), or null. */
	static String categoryOf(ItemStack st) {
		String id = SbKey.idOf(st);
		if (id.contains("HOE") || id.contains("DICER") || id.contains("CHOPPER") || id.contains("FUNGI_CUTTER") || id.contains("CACTUS_KNIFE")) return "FARMING_TOOL";
		List<String> lore = ItemUtil.lore(st);
		for (int i = lore.size() - 1; i >= 0; i--) {
			String t = lore.get(i).toUpperCase(Locale.ROOT);
			if (!RARITY_LINE.matcher(t).find()) continue;
			if (t.contains("SWORD") || t.contains("FISHING ROD") || t.contains("FISHING WEAPON")) return "SWORD/ROD";
			if (t.contains("BOW")) return "BOW";
			if (t.contains("HELMET") || t.contains("CHESTPLATE") || t.contains("LEGGINGS") || t.contains("BOOTS")) return "ARMOR";
			if (t.contains("NECKLACE") || t.contains("CLOAK") || t.contains("BELT") || t.contains("GLOVES") || t.contains("BRACELET")) return "EQUIPMENT";
			if (t.contains("PICKAXE") || t.contains("DRILL") || t.contains("GAUNTLET")) return "PICKAXE";
			if (t.contains("AXE")) return "AXE";
			if (t.contains("HOE")) return "FARMING_TOOL";
			return null;
		}
		return null;
	}

	private static Reforge byModifier(String mod) {
		for (Reforge r : ALL) if (r.modifier().equals(mod)) return r;
		return null;
	}

	/** Drawn by the container screen after its items and before its tooltip, so a tooltip is never under the card. */
	public static void panel(Screen s, GuiGraphicsExtractor g, int mx, int my) {
		if (s == screen && GlassConfig.get().reforgeHelper) render(screen, g, mx, my);
	}

	/** Reads the menu again when the server changed it: where the item and the button are, what the item is and has, what a roll costs. */
	private static void read(AbstractContainerMenu menu) {
		if (menu == readMenu && menu.getStateId() == readState) return;
		readMenu = menu;
		readState = menu.getStateId();
		itemSlot = -1;
		buttonSlot = -1;
		int top = Math.max(0, menu.slots.size() - 36);
		for (int i = 0; i < top; i++) {
			ItemStack st = menu.getSlot(i).getItem();
			if (st.isEmpty()) continue;
			if (st.is(Items.ANVIL) && Rx.noCodes(st.getHoverName().getString()).contains("Reforge")) {
				buttonSlot = i;
				continue;
			}
			if (itemSlot < 0 && !SbKey.idOf(st).isEmpty()) itemSlot = i;
		}
		ItemStack item = itemSlot >= 0 ? menu.getSlot(itemSlot).getItem() : ItemStack.EMPTY;
		category = item.isEmpty() ? null : categoryOf(item);
		rarity = item.isEmpty() ? null : Rarity.of(item);
		CompoundTag t = item.isEmpty() ? null : SbKey.data(item);
		modifier = t == null ? "" : t.getStringOr("modifier", "");
		itemKey = t == null ? null : t.getStringOr("uuid", SbKey.idOf(item));
		cost = 0;
		if (buttonSlot >= 0) {
			for (String l : ItemUtil.lore(menu.getSlot(buttonSlot).getItem())) {
				Matcher m = COINS.matcher(l);
				if (!m.find()) continue;
				try {
					cost = Long.parseLong(m.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
				}
				break;
			}
		}
		// a roll: the same item, another reforge
		if (itemKey != null && itemKey.equals(rolledKey) && lastModifier != null && !modifier.equals(lastModifier)) {
			rolls++;
			spent += cost;
			if (reached()) {
				hitAt = System.currentTimeMillis();
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.PLAYER_LEVELUP, 0.5f, 1.4f);
			}
		} else if (itemKey == null || !itemKey.equals(rolledKey)) {
			rolls = 0; // another item: its own count
			spent = 0;
		}
		rolledKey = itemKey;
		lastModifier = itemKey == null ? null : modifier;
	}

	private static String target() {
		return category == null ? null : GlassConfig.get().reforgeTargets.get(category);
	}

	/** The item in the menu has the reforge chosen as its kind's target. */
	private static boolean reached() {
		Reforge cur = byModifier(modifier);
		return cur != null && cur.name().equals(target());
	}

	/** Its reforge came from a reforge stone (the Blacksmith cannot give it back). */
	private static boolean stoneReforge() {
		return !modifier.isEmpty() && byModifier(modifier) == null;
	}

	/**
	 * Called for every click on a slot of a menu: true when it must not go through - a roll on an item that already has its target, or one
	 * that would overwrite a reforge from a reforge stone. Shift-click always rolls.
	 */
	public static boolean blockClick(int slotId, ContainerInput type) {
		GlassConfig cfg = GlassConfig.get();
		AbstractContainerScreen<?> s = screen;
		Minecraft mc = Minecraft.getInstance();
		if (!cfg.reforgeHelper || s == null || mc.gui.screen() != s || type == ContainerInput.QUICK_MOVE) return false;
		read(s.getMenu());
		if (slotId != buttonSlot || buttonSlot < 0 || itemSlot < 0) return false;
		boolean stone = cfg.reforgeProtect && stoneReforge();
		if (!reached() && !stone) return false;
		blockedAt = System.currentTimeMillis();
		blockedStone = stone && !reached();
		if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.7f);
		return true;
	}

	// ----------------------------------------------------------------------------------------------- the card --

	private static void render(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
		AbstractContainerMenu menu = s.getMenu();
		read(menu);
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		GlassConfig cfg = GlassConfig.get();
		long now = System.currentTimeMillis();
		int[] box = s instanceof GlassContainers.Access a ? a.skyglass$box() : new int[] {(s.width - 176) / 2, (s.height - 166) / 2, 176, 166};
		boolean haveItem = itemSlot >= 0;
		List<Reforge> list = new ArrayList<>();
		if (category != null) for (Reforge r : ALL) if (r.types().equals(category)) list.add(r);
		shown = list;
		int h = 44 + (list.isEmpty() ? 16 : list.size() * ROW) + 20;
		// beside the menu: right, else left; scaled down when neither side has room
		int right = s.width - (box[0] + box[2] + 6) - 4, left = box[0] - 6 - 4;
		float k = 1f;
		boolean onRight = right >= W || right >= left;
		int room = onRight ? right : left;
		if (room < W) k = Math.max(0.55f, room / (float) W);
		k = Math.min(k, Math.max(0.55f, (s.height - 8) / (float) h));
		cardScale = k;
		cardX = onRight ? box[0] + box[2] + 6 : box[0] - 6 - W * k;
		cardY = Math.max(4, Math.min(box[1], s.height - h * k - 4));
		float lmx = (mx - cardX) / k, lmy = (my - cardY) / k;
		HITS.clear();
		g.pose().pushMatrix();
		g.pose().translate(cardX, cardY);
		g.pose().scale(k, k);
		Glass.panel(g, 0, 0, W, h, cfg.cornerRadius + 2);
		g.item(new ItemStack(Items.ANVIL), 6, 5);
		Component head = Component.literal("Reforges").withStyle(net.minecraft.ChatFormatting.BOLD);
		g.text(font, head, 26, 9, 0xFFFFFFFF, true);
		// the item's rarity on the right of the head, its kind on the right of the line under it
		int headRoom = W - 7 - (26 + font.width(head) + 8);
		if (rarity != null) {
			String rn = Glass.ellipsize(font, pretty(rarity.name()), headRoom);
			g.text(font, rn, W - 7 - font.width(rn), 9, 0xFF000000 | rarity.rgb, true);
		}
		g.fill(7, 24, W - 7, 25, 0x22FFFFFF);
		Reforge cur = byModifier(modifier);
		String tgt = target();
		boolean stone = stoneReforge();
		String status;
		int sc;
		if (!haveItem) {
			status = "";
			sc = 0;
		} else if (modifier.isEmpty()) {
			status = "No reforge yet";
			sc = 0xFFE4EAF4;
		} else if (stone) {
			status = "⚠ " + pretty(modifier) + " · stone";
			sc = 0xFFFFB454;
		} else if (reached()) {
			status = "✔ " + cur.name();
			sc = 0xFF6BE68A;
		} else {
			status = "Now: " + cur.name();
			sc = 0xFFE4EAF4;
		}
		String kindName = category == null ? "" : switch (category) {
			case "SWORD/ROD" -> "Sword/Rod";
			case "FARMING_TOOL" -> "Farming";
			default -> pretty(category);
		};
		int kw = kindName.isEmpty() ? 0 : font.width(kindName);
		if (!status.isEmpty()) g.text(font, Glass.ellipsize(font, status, W - 14 - (kw > 0 ? kw + 6 : 0)), 7, 30, sc, true);
		if (kw > 0) g.text(font, kindName, W - 7 - kw, 30, 0x90C9D3E3, true);
		int ry = 42;
		if (list.isEmpty()) {
			String none = !haveItem ? "Put the item in the menu" : "No Blacksmith reforges for this item";
			g.text(font, none, 7, ry + 3, 0x90C9D3E3, false);
			ry += 16;
		}
		String rk = rarity == null ? null : rarity.name();
		boolean hitGlow = now - hitAt < 1500;
		for (int i = 0; i < list.size(); i++) {
			Reforge r = list.get(i);
			boolean isCur = cur != null && cur.name().equals(r.name());
			boolean isTarget = r.name().equals(tgt);
			boolean hov = Glass.inside(Math.round(lmx), Math.round(lmy), 4, ry, W - 8, ROW - 2);
			int bg = isCur && isTarget ? 0x406BE68A : isCur ? Glass.argb(0x40, cfg.accent & 0xFFFFFF) : hov ? 0x1EFFFFFF : 0x0AFFFFFF;
			Glass.round(g, 4, ry, W - 8, ROW - 2, 4, bg);
			if (isTarget) Glass.outline(g, 4, ry, W - 8, ROW - 2, 4, isCur && hitGlow && Fx.full() ? 0xFFFFE27A : 0xE0FFC93A);
			String label = (isTarget ? "◎ " : "") + r.name() + (isCur ? "  ✔" : "");
			g.text(font, label, 9, ry + 2, isCur ? 0xFFFFFFFF : isTarget ? 0xFFFFC93A : 0xFFD8E0EA, true);
			Map<String, Double> st = rk == null ? null : r.stats().get(rk);
			if (st != null && !st.isEmpty()) {
				g.pose().pushMatrix();
				g.pose().translate(9, ry + 11);
				g.pose().scale(0.62f, 0.62f);
				g.text(font, statsLine(st), 0, 0, 0xFFFFFFFF, false);
				g.pose().popMatrix();
			}
			HITS.add(new int[] {4, ry, W - 8, ROW - 2, i});
			ry += ROW;
		}
		g.fill(7, ry + 2, W - 7, ry + 3, 0x22FFFFFF);
		String foot = rolls > 0 ? rolls + (rolls == 1 ? " roll · " : " rolls · ") + Prices.fmt(spent) : list.isEmpty() ? "" : tgt == null ? "click one = target" : "target: " + tgt;
		if (cost > 0) foot = "Roll " + Prices.fmt(cost) + (foot.isEmpty() ? "" : "  ·  " + foot);
		g.text(font, Glass.ellipsize(font, foot, W - 14), 7, ry + 7, 0xB0C9D3E3, true);
		g.pose().popMatrix();
		// the reforge button when it is held back: a coloured frame on its slot
		boolean held = haveItem && (reached() || cfg.reforgeProtect && stone);
		if (held && buttonSlot >= 0) {
			var sl = menu.getSlot(buttonSlot);
			int bx = box[0] + sl.x - 1, by = box[1] + sl.y - 1;
			Glass.outline(g, bx, by, 18, 18, 3, reached() ? 0xFF6BE68A : 0xFFFFB454);
		}
		// why a click did nothing, or the target just came: a short line over the menu
		long el = now - Math.max(blockedAt, hitAt);
		if (el < 1600) {
			boolean hit = hitAt > blockedAt;
			float a = Math.min(1f, (1600 - el) / 300f);
			String why = hit ? (tgt == null ? "Reforged" : tgt + " - target reached!") : blockedStone ? "Stone reforge protected" : "Target reached";
			String hint = hit ? "" : "Shift-click rolls anyway";
			int col = hit || !blockedStone ? 0xFF6BE68A : 0xFFFFB454;
			int bw = font.width(why) + 14;
			int bx = box[0] + (box[2] - bw) / 2, by = Math.max(2, box[1] - 26);
			Glass.round(g, bx, by, bw, 14, 6, Glass.mulAlpha(0xE01A1F29, a), Glass.mulAlpha(0xE00C0F15, a));
			Glass.outline(g, bx, by, bw, 14, 6, Glass.mulAlpha(col, a));
			g.text(font, why, bx + 7, by + 3, Glass.mulAlpha(col, a), true);
			if (!hint.isEmpty()) {
				g.pose().pushMatrix();
				g.pose().translate(bx + bw / 2f, by + 17);
				g.pose().scale(0.7f, 0.7f);
				g.text(font, hint, -font.width(hint) / 2, 0, Glass.mulAlpha(0xFFC9D3E3, a), true);
				g.pose().popMatrix();
			}
			if (hit && el < 40 && itemSlot >= 0) { // full effects: a few sparkles on the item
				var sl = menu.getSlot(itemSlot);
				Sparkles.burst(box[0] + sl.x + 8, box[1] + sl.y + 8, 0xFFC93A, 14);
			}
		}
		Sparkles.render(g);
	}

	/** A click on the card: a reforge becomes the target of its kind (clicked again: no target). Any click on the card stays with it. */
	private static boolean cardClick(double mx, double my) {
		if (screen == null) return false;
		float lmx = (float) ((mx - cardX) / cardScale), lmy = (float) ((my - cardY) / cardScale);
		for (int[] h : HITS) {
			if (!Glass.inside(Math.round(lmx), Math.round(lmy), h[0], h[1], h[2], h[3])) continue;
			if (category == null || h[4] >= shown.size()) return true;
			GlassConfig cfg = GlassConfig.get();
			String name = shown.get(h[4]).name();
			if (name.equals(cfg.reforgeTargets.get(category))) cfg.reforgeTargets.remove(category);
			else cfg.reforgeTargets.put(category, name);
			GlassConfig.save();
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) dev.skyglass.sound.Tones.play(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 1.2f);
			return true;
		}
		return false;
	}

	private static String pretty(String s) {
		String t = s.replace('_', ' ').replace("/", " / ").toLowerCase(Locale.ROOT);
		StringBuilder b = new StringBuilder();
		for (String w : t.split(" ")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}

	/** What a reforge gives, as SkyBlock colours its stats: "+25 ☣ +30 ☠ -50 ✎". */
	private static Component statsLine(Map<String, Double> st) {
		MutableComponent c = Component.empty();
		boolean first = true;
		for (Map.Entry<String, Double> e : st.entrySet()) {
			double v = e.getValue();
			String num = (v > 0 ? "+" : "") + (v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v));
			String[] look = stat(e.getKey());
			c.append(Component.literal((first ? "" : "   ") + num + look[0] + " " + look[1]).withColor(Integer.parseInt(look[2], 16)));
			first = false;
		}
		return c;
	}

	/** Symbol, short name and colour of a stat. */
	private static String[] stat(String k) {
		return switch (k) {
			case "strength" -> new String[] {"❁", "Str", "FF5555"};
			case "crit_chance" -> new String[] {"☣", "CC", "5555FF"};
			case "crit_damage" -> new String[] {"☠", "CD", "5555FF"};
			case "intelligence" -> new String[] {"✎", "Int", "55FFFF"};
			case "health" -> new String[] {"❤", "HP", "FF5555"};
			case "defense" -> new String[] {"❈", "Def", "55FF55"};
			case "speed" -> new String[] {"✦", "Spd", "FFFFFF"};
			case "attack_speed" -> new String[] {"⚔", "AS", "FFFF55"};
			case "mining_speed" -> new String[] {"⸕", "Speed", "FFAA00"};
			case "mining_fortune" -> new String[] {"☘", "Fortune", "FFAA00"};
			case "farming_fortune" -> new String[] {"☘", "Fortune", "FFAA00"};
			case "foraging_fortune" -> new String[] {"☘", "Fortune", "FFAA00"};
			default -> new String[] {"", k.replace('_', ' '), "C9D3E3"};
		};
	}
}
