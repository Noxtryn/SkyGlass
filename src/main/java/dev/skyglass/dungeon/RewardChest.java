package dev.skyglass.dungeon;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemValue;
import dev.skyglass.data.Prices;
import dev.skyglass.data.SbKey;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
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
 */
public final class RewardChest {
	private RewardChest() {
	}

	private static final Pattern COINS = Pattern.compile("^([\\d,]+) Coins$");
	private static final Pattern ESSENCE = Pattern.compile("^(\\w+) Essence x(\\d+)$");
	private static final Pattern SHARD = Pattern.compile("^(.+ Shard) x(\\d+)$");
	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	private record Line(ItemStack stack, String name, double value) {
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			long[] opened = {System.currentTimeMillis()};
			Fx.Smooth shown = new Fx.Smooth();
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().rewardChestProfit || mc.player == null) return;
				Slot button = null;
				for (Slot sl : cs.getMenu().slots) {
					if (sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
					if (sl.getItem().getHoverName().getString().replaceAll("§.", "").strip().equals("Open Reward Chest")) {
						button = sl;
						break;
					}
				}
				if (button == null) return;
				draw(g, mc, cs, button, opened[0], shown);
			});
		});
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
				String book = lore.lines().get(0).getString().replaceAll("§.", "").strip();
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

	private static double unit(String id) {
		double[] bz = Prices.bazaar(id);
		if (bz != null && bz[1] > 0) return bz[1];
		Double bin = Prices.bin(id);
		if (bin != null && bin > 0) return bin;
		Double npc = Prices.npc(id);
		return npc == null ? 0 : npc;
	}

	private static void draw(GuiGraphicsExtractor g, Minecraft mc, AbstractContainerScreen<?> cs, Slot button, long openedAt, Fx.Smooth shown) {
		List<Line> lines = new ArrayList<>();
		for (Slot sl : cs.getMenu().slots) {
			if (sl == button || sl.container == mc.player.getInventory() || !sl.hasItem()) continue;
			ItemStack st = sl.getItem();
			String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
			if (id.endsWith("stained_glass_pane") || id.equals("arrow") || id.equals("barrier")) continue;
			String name = st.getHoverName().getString().replaceAll("§.", "").strip();
			if (name.isEmpty() || name.equals("Close") || name.equals("Go Back")) continue;
			lines.add(new Line(st, name, value(st, name)));
		}
		// the cost: coins (or FREE) and a key, from the button's lore
		double cost = 0;
		String key = null;
		ItemLore lore = button.getItem().get(DataComponents.LORE);
		if (lore != null) {
			for (Component c : lore.lines()) {
				String l = c.getString().replaceAll("§.", "").strip();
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
		double profit = total - cost;
		Font font = mc.font;
		GlassConfig cfg = GlassConfig.get();
		int w = 176, rows = Math.min(10, lines.size());
		int h = 20 + rows * 12 + 6 + 12 + (key != null ? 12 : 0) + 22;
		int left = (cs.width - 176) / 2;
		int x = Math.max(4, left - w - 8), y = Math.max(4, (cs.height - h) / 2);
		long el = System.currentTimeMillis() - openedAt;
		float in = Math.min(1f, el / 350f);
		x -= Math.round((1 - in) * 20);
		boolean good = profit >= 0;
		int pc = good ? 0x6BE68A : 0xFF6A5C;
		if (good && profit > 1_000_000) Fx.sprite(g, Fx.GLOW, x + w / 2f, y + h - 12, w * 1.3f, 0xFFD24A, 0.25f + 0.1f * (float) Math.sin(System.currentTimeMillis() / 300.0));
		GlassKit.pane(g, x, y, w, h, Math.max(5, cfg.cornerRadius + 2));
		Glass.text(g, font, "Chest value", x + 8, y + 6, 0xFFE4EAF4);
		String tv = Prices.fmt(total);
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
			String v = l.value() > 0 ? Prices.fmt(l.value()) : "-";
			String nm = Glass.ellipsize(font, l.name(), w - 30 - font.width(v) - 6);
			g.text(font, nm, x + 19, ry + 1, 0xFFE4EAF4, true);
			g.text(font, v, x + w - 8 - font.width(v), ry + 1, l.value() > 0 ? 0xFFFFE08A : 0xFF6A7486, true);
		}
		int cy = y + 21 + rows * 12 + 4;
		g.fill(x + 6, cy - 2, x + w - 6, cy - 1, 0x30FFFFFF);
		String cs1 = cost > 0 ? "-" + Prices.fmt(cost) : "FREE";
		g.text(font, "Cost", x + 8, cy + 1, 0xFFC9D3E3, true);
		g.text(font, cs1, x + w - 8 - font.width(cs1), cy + 1, cost > 0 ? 0xFFFF8A7A : 0xFF6BE68A, true);
		cy += 12;
		if (key != null) {
			Glass.textScaled(g, font, "incl. " + key, x + 8, cy + 1, 0.75f, 0xFF8A94A6);
			cy += 12;
		}
		// the profit, big, counting up
		float p = shown.to((float) profit, 5f);
		Glass.round(g, x + 4, cy, w - 8, 18, 6, Glass.argb(0x40, pc), Glass.argb(0x18, pc));
		g.text(font, "Profit", x + 10, cy + 5, 0xFFFFFFFF, true);
		String ps = (p >= 0 ? "+" : "-") + Prices.fmt(Math.abs(p));
		g.pose().pushMatrix();
		g.pose().translate(x + w - 10 - font.width(ps) * 1.25f, cy + 4);
		g.pose().scale(1.25f, 1.25f);
		g.text(font, ps, 0, 0, 0xFF000000 | pc, true);
		g.pose().popMatrix();
	}
}
