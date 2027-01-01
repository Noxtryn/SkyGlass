package dev.skyglass.foraging;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Icons;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Beside the Hunting Box (1.55.1): what your shards on this page are worth at the Bazaar, the most valuable first, and how many each one
 * still needs to level its attribute up ("Syphon 4 shards to level up!") with what those would cost. On an Ironman profile (no Bazaar)
 * the counts only. The game's lines are the SkyHanni-REPO's (MIT): "Owned: 12 Shards", "Syphon 4 shards to level up!".
 */
public final class HuntingBox {
	private HuntingBox() {
	}

	private static final Pattern TITLE = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Hunting Box$");
	private static final Pattern OWNED = Pattern.compile("^Owned: ([\\d,]+) Shards?");
	/** 5.2: also "Syphon 1 more to level up!" - the game's words (seen in a menu). */
	private static final Pattern SYPHON = Pattern.compile("^Syphon (\\d+) (?:more|shards?) to (?:level up|unlock)!");

	private record Row(ItemStack icon, String name, int owned, int toNext, double each) {
	}

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen cs) || !TITLE.matcher(dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()).strip()).matches()) return;
			int[] state = {Integer.MIN_VALUE};
			Widget[] card = {null};
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				// 5.2: the list of the shards you still need (beside the Attribute Menu) takes this card's place - the box stays clear
				if (!GlassConfig.get().huntingBox || GlassConfig.get().shardNeeds || mc.player == null) return;
				int st = cs.getMenu().getStateId();
				if (st != state[0]) {
					state[0] = st;
					card[0] = build(mc, cs);
					if (card[0] != null) card[0].layout(mc.font);
				}
				if (card[0] == null) return;
				int[] box = ((GlassContainers.Access) s).skyglass$box();
				int x = box[0] - 8 - 170;
				if (x >= 4) card[0].draw(g, mc.font, x, box[1]);
			});
		});
	}

	private static boolean ironman() {
		GlassConfig c = GlassConfig.get();
		return !c.priceBazaar && !c.priceBin && !c.priceAvg;
	}

	private static Widget build(Minecraft mc, ContainerScreen cs) {
		List<Row> rows = new ArrayList<>();
		for (Slot slot : cs.getMenu().slots) {
			if (slot.container == mc.player.getInventory() || !slot.hasItem()) continue;
			ItemStack st = slot.getItem();
			String name = dev.skyglass.util.Rx.noCodes(ItemUtil.name(st)).strip();
			if (name.endsWith(" Shard")) name = name.substring(0, name.length() - " Shard".length()); // 5.2: in the box the name is the shard's alone ("Verdant")
			int owned = -1, next = -1;
			for (String l : ItemUtil.lore(st)) {
				Matcher o = OWNED.matcher(l.strip());
				if (o.find()) owned = Integer.parseInt(o.group(1).replace(",", ""));
				Matcher s = SYPHON.matcher(l.strip());
				if (s.find()) next = Integer.parseInt(s.group(1));
			}
			if (owned < 0 || name.isEmpty()) continue; // only a shard has the "Owned:" line
			rows.add(new Row(st.copyWithCount(1), name, owned, next, ironman() ? 0 : Shards.worth(name)));
		}
		if (rows.isEmpty()) return null;
		double total = 0;
		int count = 0;
		for (Row r : rows) {
			total += r.owned() * r.each();
			count += r.owned();
		}
		rows.sort(Comparator.comparingDouble((Row r) -> r.owned() * r.each()).reversed().thenComparing(Row::name));
		Widget w = Widget.of("huntingbox", Signs.HUNTING_BOX, 0x4FE0F0, "Hunting Box", 180);
		if (total >= 1) w.hero(Prices.fmt(total), "coins").heroSign(Signs.COIN).heroColor(0xFF000000 | dev.skyglass.mmm.MoneyCards.GOLD);
		else w.hero(String.format(Locale.ROOT, "%,d", count), "shards").heroColor(0xFF6FE8F5);
		w.band(Signs.SHARD, "On this page", 0x4FE0F0, String.format(Locale.ROOT, "%,d shards", count));
		for (int i = 0; i < Math.min(9, rows.size()); i++) {
			Row r = rows.get(i);
			String right = r.each() > 0 ? Prices.fmt(r.owned() * r.each()) : String.valueOf(r.owned());
			String extra = r.toNext() > 0 ? "+" + r.toNext() + (r.each() > 0 ? " · " + Prices.fmt(r.toNext() * r.each()) : "") : "";
			w.row(Icons.of(Shards.idOf(r.name())) != null ? Icons.of(Shards.idOf(r.name())) : r.icon(), r.name() + " ×" + r.owned(), Ui.LABEL, right, extra);
		}
		if (rows.size() > 9) w.foot((rows.size() - 9) + " more on this page");
		w.foot("+: what the next level needs");
		return w;
	}
}
