package dev.skyglass.inventory;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.planner.ForgeData;
import dev.skyglass.planner.Stock;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

/**
 * Beside a minion's menu (1.53): its next tier and what the upgrade needs - with how many you have in your sacks, storage and
 * inventory (green when it is enough), "You can upgrade it now" when everything is there. Ironman-friendly: nothing is bought.
 */
public final class MinionCard {
	private MinionCard() {
	}

	private static final Pattern TITLE = Pattern.compile("^(.+ Minion) ([IVX]+)$");
	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};

	public static void init() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof ContainerScreen)) return;
			Matcher m = TITLE.matcher(dev.skyglass.util.Rx.noCodes(screen.getTitle().getString()).strip());
			if (!m.matches()) return;
			String base = m.group(1);
			int tier = tier(m.group(2));
			Widget[] card = {null};
			long[] at = {0};
			dev.skyglass.gui.UnderTooltip.register(screen, (s, g, mx, my, pt) -> {
				if (!GlassConfig.get().minionCard) return;
				long now = System.currentTimeMillis();
				if (card[0] == null || now - at[0] > 2000) { // the stock changes slowly
					at[0] = now;
					card[0] = build(base, tier).layout(mc.font);
				}
				int[] box = ((GlassContainers.Access) s).skyglass$box();
				int x = box[0] - 8 - card[0].width;
				if (x >= 4) card[0].draw(g, mc.font, x, box[1]);
			});
		});
	}

	private static int tier(String roman) {
		for (int i = 1; i < ROMAN.length; i++) if (ROMAN[i].equals(roman)) return i;
		return 0;
	}

	private static Widget build(String base, int tier) {
		Widget w = Widget.of("minion", Signs.GEAR, Hues.SKILL, base, 176).trailing(tier > 0 ? "Tier " + ROMAN[tier] : "");
		if (tier <= 0 || tier + 1 >= ROMAN.length) return w.foot("No tier above this one is known.");
		String next = base + " " + ROMAN[tier + 1];
		ForgeData.Recipe r = ForgeData.recipe(ForgeData.idOf(next));
		if (r == null) return w.foot(next + ": not known - this may be the top tier.");
		long times = Long.MAX_VALUE;
		w.band(Signs.ANVIL, "For " + next, Hues.SKILL);
		for (ForgeData.Ing i : r.inputs()) {
			if (ForgeData.COINS.equals(i.id())) {
				w.row(RecipeView.icon(i.id()), "Coins", Ui.LABEL, dev.skyglass.data.Prices.fmt(i.amount()), "");
				continue;
			}
			long have = Stock.seen(i.id());
			times = Math.min(times, have / i.amount());
			boolean ok = have >= i.amount();
			w.row(RecipeView.icon(i.id()), ForgeData.name(i.id()), Ui.LABEL, String.format(Locale.ROOT, "%,d/%,d", have, i.amount()), "", ok ? 0xFF000000 | Hues.GOOD : Ui.LABEL).fill(Math.min(1, have / (double) i.amount()), ok ? Hues.GOOD : Hues.SKILL);
		}
		w.hero(ROMAN[tier + 1], "next tier").heroColor(0xFF000000 | Hues.SKILL);
		if (times != Long.MAX_VALUE && times > 0) w.foot("You can upgrade it now.");
		return w;
	}
}
