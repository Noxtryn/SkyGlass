package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.Titles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Garden visitors: a title when one arrives, and in a visitor's menu a card beside it with what the offer costs - every required item at
 * its Bazaar price - and what the copper is worth then (coins per copper), so a bad offer is seen at a glance.
 */
public final class Visitors {
	private Visitors() {
	}

	private static final Pattern ARRIVED = Pattern.compile("^(.{2,40}) has arrived on your Garden!$");
	private static final Pattern ITEM = Pattern.compile("^(.+?)(?: x([\\d,]+))?$");
	private static final Pattern COPPER = Pattern.compile("\\+([\\d,]+) Copper");

	private record Need(String name, long count, double price) {
	}

	private static Map<String, String> byName = new HashMap<>();
	private static int namesSize = -1;

	public static void init() {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay || !GlassConfig.get().visitorHelper) return;
			Matcher m = ARRIVED.matcher(message.getString().trim());
			if (m.matches()) Titles.show("VISITOR", m.group(1), 0x5BEA6A);
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().visitorHelper || mc.player == null) return;
				ItemStack offer = null;
				for (Slot slot : cs.getMenu().slots) {
					if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
					if (slot.getItem().getHoverName().getString().trim().equals("Accept Offer")) {
						offer = slot.getItem();
						break;
					}
				}
				if (offer == null) return;
				List<Need> needs = new ArrayList<>();
				long copper = 0;
				ItemLore lore = offer.get(DataComponents.LORE);
				if (lore == null) return;
				int part = 0; // 1 = required items, 2 = rewards
				for (Component line : lore.lines()) {
					String t = line.getString().trim();
					if (t.startsWith("Items Required")) part = 1;
					else if (t.startsWith("Rewards")) part = 2;
					else if (t.isEmpty()) part = part == 1 ? 0 : part;
					else if (part == 1) {
						Matcher m = ITEM.matcher(t);
						if (m.matches()) {
							long n = m.group(2) == null ? 1 : Long.parseLong(m.group(2).replace(",", ""));
							needs.add(new Need(m.group(1), n, price(m.group(1))));
						}
					} else if (part == 2) {
						Matcher m = COPPER.matcher(t);
						if (m.find()) copper = Long.parseLong(m.group(1).replace(",", ""));
					}
				}
				if (needs.isEmpty()) return;
				Font font = mc.font;
				List<String[]> rows = new ArrayList<>();
				double total = 0;
				boolean unknown = false;
				for (Need n : needs) {
					double cost = n.price() * n.count();
					if (n.price() <= 0) unknown = true;
					total += cost;
					rows.add(new String[] {String.format(Locale.ROOT, "%,d", n.count()) + "x " + n.name(), n.price() > 0 ? Prices.fmt(cost) : "?"});
				}
				rows.add(new String[] {"Cost", Prices.fmt(total) + (unknown ? " + ?" : "")});
				if (copper > 0) {
					rows.add(new String[] {"Copper", "+" + copper});
					rows.add(new String[] {"Coins per copper", Prices.fmt(total / copper)});
				}
				int wd = 60;
				for (String[] r : rows) wd = Math.max(wd, font.width(r[0]) + font.width(r[1]) + 26);
				int ht = 22 + rows.size() * 11;
				int x = Math.min(s.width - wd - 4, s.width / 2 + 96), y = Math.max(4, s.height / 2 - 84);
				GlassKit.pane(g, x, y, wd, ht, GlassConfig.get().cornerRadius);
				Glass.text(g, font, "Visitor offer", x + 8, y + 6, 0xFF000000 | Glass.lighten(GlassConfig.get().accent, 0.3f));
				int ry = y + 19;
				for (int i = 0; i < rows.size(); i++) {
					String[] r = rows.get(i);
					boolean sum = i >= needs.size();
					Glass.text(g, font, r[0], x + 8, ry, sum ? 0xFFFFFFFF : 0xFFC8D2E4);
					Glass.text(g, font, r[1], x + wd - 8 - font.width(r[1]), ry, r[0].startsWith("Coins") ? perCopperColor(total / Math.max(1, copper)) : 0xFFFFC94A);
					ry += 11;
				}
			});
		});
	}

	/** Cheap copper is green, dear copper red. */
	private static int perCopperColor(double v) {
		return v <= 3000 ? 0xFF5BEA6A : v <= 8000 ? 0xFFFFC94A : 0xFFFF6B6B;
	}

	/** The Bazaar price (instant buy) of an item by its name, 0 when it is not known. */
	public static String idOf(String name) {
		price(name);
		String id = byName.get(name.toLowerCase(Locale.ROOT));
		return id != null ? id : dev.skyglass.data.Icons.idOf(name);
	}

	public static double price(String name) {
		Map<String, String> names = Prices.names();
		if (names.size() != namesSize) {
			Map<String, String> rev = new HashMap<>();
			for (Map.Entry<String, String> e : names.entrySet()) rev.putIfAbsent(e.getValue().toLowerCase(Locale.ROOT), e.getKey());
			byName = rev;
			namesSize = names.size();
		}
		String id = byName.get(name.toLowerCase(Locale.ROOT));
		if (id == null) return 0;
		double[] bz = Prices.bazaar(id);
		if (bz != null && bz[0] > 0) return bz[0];
		Double bin = Prices.bin(id);
		return bin == null ? 0 : bin;
	}
}
