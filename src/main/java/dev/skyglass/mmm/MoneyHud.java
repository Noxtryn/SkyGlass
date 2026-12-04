package dev.skyglass.mmm;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The card of the money making method you are doing right now (4.16) - one, never several. */
public final class MoneyHud {
	private MoneyHud() {
	}

	private static final class Methods {
		static final List<Method> ALL = List.of(dev.skyglass.combat.Ghosts.METHOD, dev.skyglass.events.DianaCard.METHOD,
				dev.skyglass.mining.PowderLoot.METHOD, Grinds.ZEALOTS, Grinds.SLAYER, Grinds.MINING, Grinds.FARMING, Grinds.FISHING);
	}

	/** Of the methods that are active the one with the latest activity, or null. */
	static Method pick(List<Method> methods, long now) {
		Method best = null;
		for (Method m : methods) {
			if (m.active(now) && (best == null || m.activityAt() > best.activityAt())) best = m;
		}
		return best;
	}

	/** Whether a method's card is up: other money cards (the profit tracker) step back then. */
	public static boolean running() {
		return Minecraft.getInstance().player != null && pick(Methods.ALL, System.currentTimeMillis()) != null;
	}

	/** Whether the running method is the one of this name: the older card of the same thing steps back then. */
	public static boolean running(String key) {
		if (Minecraft.getInstance().player == null) return false;
		Method m = pick(Methods.ALL, System.currentTimeMillis());
		return m != null && m.key().equals(key);
	}

	/** Each method says itself whether it shows over a menu: {@link Method#active}. */
	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		Method m = pick(Methods.ALL, now);
		if (m == null) return;
		dev.skyglass.ui.Widget card = m.card(now, mc.font);
		int[] at = m.spot(g); // after the card: a place may depend on its height
		card.show(g, mc.font, at[0], at[1]);
	}
}
