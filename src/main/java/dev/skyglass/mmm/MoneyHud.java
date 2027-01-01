package dev.skyglass.mmm;

import dev.skyglass.config.GlassConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * The card of the money making method you are doing right now (4.16) - one, never several. 7.12.2026 (asked for: two different cards of the
 * same thing, one outside and an older one in the inventory): it is the only profit card there is, and it stays up in your inventory. There
 * it also shows when you are not at it: the last one, or with all-time numbers the one of this place.
 */
public final class MoneyHud {
	private MoneyHud() {
	}

	private static final class Methods {
		static final List<Method> ALL = new java.util.ArrayList<>(List.of(dev.skyglass.combat.Ghosts.METHOD, dev.skyglass.events.DianaCard.METHOD, dev.skyglass.mining.PowderLoot.METHOD));

		static {
			ALL.addAll(Grinds.ALL);
		}
	}

	private static Method last;

	/** Of the methods that are active the one with the latest activity, or null. */
	static Method pick(List<Method> methods, long now) {
		Method best = null;
		for (Method m : methods) { // 21.12.2026: a dominant one first (the ritual while its tools are carried)
			if (m.active(now) && m.dominant(now) && (best == null || m.activityAt() > best.activityAt())) best = m;
		}
		if (best != null) return best;
		for (Method m : methods) {
			if (m.active(now) && (best == null || m.activityAt() > best.activityAt())) best = m;
		}
		return best;
	}

	/** Whether the running method is the one of this name: an older card that says the same steps back then. */
	public static boolean running(String key) {
		if (Minecraft.getInstance().player == null) return false;
		Method m = pick(Methods.ALL, System.currentTimeMillis());
		return m != null && m.key().equals(key);
	}

	/** What is shown: the method you are doing; in the inventory, when there is none, {@code before} - or with all-time numbers the one of this place. */
	static Method shown(Method running, boolean inventory, Method before, Method here, boolean allTime) {
		if (running != null || !inventory) return running;
		if (before != null && before.any()) return before;
		return allTime && here != null && here.any() ? here : null;
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Screen screen = mc.gui.screen();
		boolean inventory = screen instanceof InventoryScreen;
		if (screen != null && !inventory) return;
		if (!inventory) {
			dev.skyglass.mining.GemFocus.render(g);
			dev.skyglass.mining.GemRush.render(g, mc.font);
		}
		long now = System.currentTimeMillis();
		Method running = pick(Methods.ALL, now);
		if (running != null) last = running;
		Method m = shown(running, inventory, last, inventory && running == null ? Grinds.here() : null, GlassConfig.get().trackerAllTime);
		if (m == null) return;
		dev.skyglass.ui.Widget card = m.card(now, mc.font);
		int[] at = m.spot(g); // after the card: a place may depend on its height
		card.show(g, mc.font, at[0], at[1]);
	}
}
