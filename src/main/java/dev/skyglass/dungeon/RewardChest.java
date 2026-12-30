package dev.skyglass.dungeon;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemValue;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Dungeon and Kuudra reward chests: next to the chest a glass card with what is inside (most valuable first, with its price), what it costs
 * to open (coins and a Dungeon Chest Key or Kuudra Key) and what you make - green and glowing when it pays, red when it does not. The
 * profit counts up when the chest opens.
 * <p>
 * Cheap since 1.56.29: only menus with "Chest" in their title are looked at, and the chest is read (its button, every line with its
 * price, the cost) once per state of the menu - when the server changes a slot - and every few seconds for new prices, not every frame.
 */
public final class RewardChest {
	private RewardChest() {
	}

	private static final Pattern COINS = Pattern.compile("^([\\d,]+) Coins$");
	private static final Pattern ESSENCE = Pattern.compile("^(\\w+) Essence x(\\d+)$");
	private static final Pattern SHARD = Pattern.compile("^(.+ Shard) x(\\d+)$");
	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
	private static final long REREAD_MS = 5000;

	/** One thing in the chest: its picture, name cut to the card, price and the price as text. */
	private record Line(ItemStack stack, String name, double value, String shown, String price) {
	}

	/** What one open chest menu holds, read once per state of the menu. */
	private static final class Chest {
		int state = Integer.MIN_VALUE;
		long readAt;
		Slot button;
		List<Line> lines = List.of();
		double total, cost, profit;
		String key, totalText = "", costText = "";
		float lastShown = Float.NaN;
		String shownText = "";
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			// the reward chests are "Wood Chest" ... "Bedrock Chest", "Free Chest", "Paid Chest": no other menu is looked at
			if (!(screen instanceof AbstractContainerScreen<?> cs) || !screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("chest")) return;
			long[] opened = {System.currentTimeMillis()};
			Fx.Smooth shown = new Fx.Smooth();
			Chest chest = new Chest();
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().rewardChestProfit || mc.player == null) return;
				int state = cs.getMenu().getStateId();
				long now = System.currentTimeMillis();
				if (state != chest.state || now - chest.readAt > REREAD_MS) read(mc, cs, chest, state, now);
				if (chest.button == null) return;
				draw(g, mc, cs, chest, opened[0], shown);
			});
		});
	}

	private static String name(ItemStack st) {
		return Rx.noCodes(st.getHoverName().getString()).strip();
	}

	/** The price of one thing in the chest, from its id where it has one, else from its name. */
	private static double value(ItemStack st, String name) {
		if (!SbKey.idOf(st).isEmpty()) {
			double v = ItemValue.stack(st);
			if (v > 0) return v;
		}
		Matcher e = ESSENCE.matcher(name);
		if (e.matches()) return unit("ESSENCE_" + e.group(1).toUpperCase(Locale.ROOT)) * Integer.parseInt(e.group(2));
		Matcher sh = SHARD.matcher(name);
		if (sh.matches()) {
			String id = dev.skyglass.garden.Visitors.idOf(sh.group(1));
			return id == null ? 0 : unit(id) * Integer.parseInt(sh.group(2));
		}
		if (name.equals("Enchanted Book")) {
			ItemLore lore = st.get(DataComponents.LORE);
			if (lore != null && !lore.lines().isEmpty()) {
				String book = Rx.noCodes(lore.lines().get(0).getString()).strip();
				int sp = book.lastIndexOf(' ');
				if (sp > 0) {
					String lvl = book.substring(sp + 1);
					int n = -1;
					for (int i = 0; i < ROMAN.length; i++) if (ROMAN[i].equals(lvl)) n = i + 1;
					if (n > 0) return unit("ENCHANTMENT_" + book.substring(0, sp).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_") + "_" + n);
				}
			}
		}
		String id = dev.skyglass.garden.Visitors.idOf(name);
		return id == null ? 0 : unit(id) * Math.max(1, st.getCount());
	}

	/** What one of an item is worth: Bazaar sell, else lowest BIN, else NPC - the same rule as the drop alerts (one place, 1.56.29). */
	private static double unit(String id) {
		return dev.skyglass.combat.Alerts.worthOf(id);
	}

	/** The button, every line with its price and the cost: once per state of the menu (and every few seconds, for new prices). */
	private static void read(Minecraft mc, AbstractContainerScreen<?> cs, Chest c, int state, long now) {
		c.state = state;
		c.readAt = now;
		c.button = null;
		for (Slot sl : cs.getMenu().slots) {
			if (sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
			if (name(sl.getItem()).equals("Open Reward Chest")) {
				c.button = sl;
				break;
			}
		}
		if (c.button == null) return;
		Font font = mc.font;
		int w = 176;
		List<Line> lines = new ArrayList<>();
		for (Slot sl : cs.getMenu().slots) {
			if (sl == c.button || sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
			ItemStack st = sl.getItem();
			String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
			if (id.endsWith("stained_glass_pane") || id.equals("arrow") || id.equals("barrier")) continue;
			String name = name(st);
			if (name.isEmpty() || name.equals("Close") || name.equals("Go Back")) continue;
			double v = value(st, name);
			String price = v > 0 ? Prices.fmt(v) : "-";
			lines.add(new Line(st, name, v, Glass.ellipsize(font, name, w - 30 - font.width(price) - 6), price));
		}
		// the cost: coins (or FREE) and a key, from the button's lore
		double cost = 0;
		String key = null;
		ItemLore lore = c.button.getItem().get(DataComponents.LORE);
		if (lore != null) {
			for (Component line : lore.lines()) {
				String l = Rx.noCodes(line.getString()).strip();
				Matcher m = COINS.matcher(l);
				if (m.matches()) cost += Double.parseDouble(m.group(1).replace(",", ""));
				if (l.equals("Dungeon Chest Key")) {
					key = l;
					cost += unit("DUNGEON_CHEST_KEY");
				} else if (l.endsWith("Kuudra Key")) {
					key = l;
					String kid = dev.skyglass.garden.Visitors.idOf(l);
					cost += kid == null ? 0 : unit(kid);
				}
			}
		}
		lines.sort((a, b) -> Double.compare(b.value(), a.value()));
		double total = 0;
		for (Line l : lines) total += l.value();
		c.lines = lines;
		c.total = total;
		c.cost = cost;
		c.key = key;
		c.profit = total - cost;
		c.totalText = Prices.fmt(total);
		c.costText = cost > 0 ? "-" + Prices.fmt(cost) : "FREE";
	}

	private static void draw(GuiGraphicsExtractor g, Minecraft mc, AbstractContainerScreen<?> cs, Chest c, long openedAt, Fx.Smooth shown) {
		List<Line> lines = c.lines;
		double profit = c.profit, cost = c.cost;
		String key = c.key;
		Font font = mc.font;
		GlassConfig cfg = GlassConfig.get();
		int w = Math.clamp((cs.width - 176) / 2 - 12, 120, 176), rows = Math.min(10, lines.size());
		int h = 20 + rows * 12 + 6 + 12 + (key != null ? 12 : 0) + 22;
		int left = (cs.width - 176) / 2;
		int x = Math.max(4, left - w - 8), y = Math.max(4, (cs.height - h) / 2);
		long el = System.currentTimeMillis() - openedAt;
		float in = Math.min(1f, el / 350f);
		x -= Math.round((1 - in) * 20);
		boolean good = profit >= 0;
		int pc = good ? 0x6BE68A : 0xFFAB9F;
		if (good && profit > 1_000_000) Fx.sprite(g, Fx.GLOW, x + w / 2f, y + h - 12, w * 1.3f, 0xFFD24A, 0.25f + 0.1f * (float) Math.sin(System.currentTimeMillis() / 300.0));
		GlassKit.sheet(g, x, y, w, h, Math.max(5, cfg.cornerRadius + 2));
		Glass.text(g, font, "Chest value", x + 8, y + 6, 0xFFE4EAF4);
		String tv = c.totalText;
		g.text(font, tv, x + w - 8 - font.width(tv), y + 6, 0xFFFFC94A, true);
		g.fill(x + 6, y + 17, x + w - 6, y + 18, 0x30FFFFFF);
		for (int i = 0; i < rows; i++) {
			Line l = lines.get(i);
			int ry = y + 21 + i * 12;
			g.pose().pushMatrix();
			g.pose().translate(x + 7, ry);
			g.pose().scale(0.6f, 0.6f);
			g.item(l.stack(), 0, 0);
			g.pose().popMatrix();
			String v = l.price();
			g.text(font, w == 176 ? l.shown() : Glass.ellipsize(font, l.name(), w - 36 - font.width(v)), x + 19, ry + 1, 0xFFE4EAF4, true);
			g.text(font, v, x + w - 8 - font.width(v), ry + 1, l.value() > 0 ? 0xFFFFE08A : 0xFFD5DBE5, true);
		}
		int cy = y + 21 + rows * 12 + 4;
		g.fill(x + 6, cy - 2, x + w - 6, cy - 1, 0x30FFFFFF);
		String cs1 = c.costText;
		g.text(font, "Cost", x + 8, cy + 1, 0xFFC9D3E3, true);
		g.text(font, cs1, x + w - 8 - font.width(cs1), cy + 1, cost > 0 ? 0xFFFFAB9F : 0xFF6BE68A, true);
		cy += 12;
		if (key != null) {
			Glass.textScaled(g, font, "incl. " + key, x + 8, cy + 1, 0.75f, 0xFFD5DBE5);
			cy += 12;
		}
		// the profit, big, counting up (its text is made again only while the number moves)
		float p = shown.to((float) profit, 5f);
		if (p != c.lastShown) {
			c.lastShown = p;
			c.shownText = (p >= 0 ? "+" : "-") + Prices.fmt(Math.abs(p));
		}
		Glass.round(g, x + 4, cy, w - 8, 18, 6, Glass.argb(0x40, pc), Glass.argb(0x18, pc));
		g.text(font, "Profit", x + 10, cy + 5, 0xFFFFFFFF, true);
		String ps = c.shownText;
		g.pose().pushMatrix();
		g.pose().translate(x + w - 10 - font.width(ps) * 1.25f, cy + 4);
		g.pose().scale(1.25f, 1.25f);
		g.text(font, ps, 0, 0, 0xFF000000 | pc, true);
		g.pose().popMatrix();
	}
}
