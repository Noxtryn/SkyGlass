package dev.skyglass.mmm;

import dev.skyglass.ui.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * One money making method as the HUD sees it (4.16). A method keeps its own numbers (mostly in a {@link MoneySession}: money, goals,
 * records, the counting number) and answers four questions; {@link MoneyHud} shows the card of the one method that is running - never
 * two over each other. A new method is one of these and a line in {@link MoneyHud}.
 */
public interface Method {
	/** A short name ("ghosts"). */
	String key();

	/** Whether its card is wanted right now: its switch, its place, what you are doing. Asked every frame - it must be cheap. Menus are {@link MoneyHud}'s business. */
	boolean active(long now);

	/** Whether it has something to show in the inventory although you are not at it right now. */
	default boolean any() {
		return activityAt() > 0;
	}

	/**
	 * (21.12.2026) Whether it wins over every other active method, however recent their activity: the Diana card while a spade and a
	 * Daedalus weapon are carried, so the ritual's mob kills (combat XP) never swap it for the combat card.
	 */
	default boolean dominant(long now) {
		return false;
	}

	/** When it last had something to count (ms; 0 never): of two that are active the later one is the one you are doing. */
	long activityAt();

	/** Its card, built as often as the method likes (not every frame). */
	Widget card(long now, Font font);

	/** Where the card stands until the player moves it in the HUD editor. */
	int[] spot(GuiGraphicsExtractor g);
}
