package dev.skyglass.mmm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.skyglass.ui.Widget;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.junit.jupiter.api.Test;

/** 4.16: one money card at a time. */
class MoneyHudTest {
	private static Method method(String key, boolean active, long at) {
		return new Method() {
			@Override public String key() { return key; }
			@Override public boolean active(long now) { return active; }
			@Override public long activityAt() { return at; }
			@Override public Widget card(long now, Font font) { return null; }
			@Override public int[] spot(GuiGraphicsExtractor g) { return new int[] {0, 0}; }
		};
	}

	@Test void showsTheMethodYouAreDoing() {
		var old = method("ghosts", true, 1_000);
		var now = method("diana", true, 5_000);
		var off = method("zealots", false, 9_000);
		assertSame(now, MoneyHud.pick(List.of(old, now, off), 10_000));
		assertSame(old, MoneyHud.pick(List.of(old, off), 10_000));
		assertNull(MoneyHud.pick(List.of(off), 10_000));
		assertNull(MoneyHud.pick(List.of(), 10_000));
	}

	private static Method dominant(String key, boolean active, long at) {
		return new Method() {
			@Override public String key() { return key; }
			@Override public boolean active(long now) { return active; }
			@Override public boolean dominant(long now) { return active; }
			@Override public long activityAt() { return at; }
			@Override public Widget card(long now, Font font) { return null; }
			@Override public int[] spot(GuiGraphicsExtractor g) { return new int[] {0, 0}; }
		};
	}

	/** 21.12.2026: at the ritual with its tools only the Diana card - a mythological mob's combat XP does not swap it, nor does a pause. */
	@Test void theRitualWinsWhileItsToolsAreCarried() {
		var diana = dominant("diana", true, 1_000);
		var combat = method("hub combat", true, 9_000);
		assertSame(diana, MoneyHud.pick(List.of(combat, diana), 10_000));
		assertSame(diana, MoneyHud.pick(List.of(diana, combat), 10_000));
		var away = dominant("diana", false, 1_000);
		assertSame(combat, MoneyHud.pick(List.of(away, combat), 10_000), "off (not in the Hub, switch off): as before");
	}

	/** 7.12.2026: the same card in the inventory, and never another one of the same thing. */
	@Test void whatShowsInTheInventory() {
		var running = method("mining", true, 5_000);
		var before = method("farming", false, 2_000);
		var never = method("fishing", false, 0);
		assertSame(running, MoneyHud.shown(running, true, before, null, false), "the one you are doing, as outside");
		assertSame(running, MoneyHud.shown(running, false, before, null, false));
		assertNull(MoneyHud.shown(null, false, before, before, true), "outside nothing when you do nothing");
		assertSame(before, MoneyHud.shown(null, true, before, null, false), "in the inventory the last one");
		var here = method("mining", false, 1);
		assertSame(here, MoneyHud.shown(null, true, null, here, true), "right after a restart: all time of this place");
		assertNull(MoneyHud.shown(null, true, null, here, false), "a session has nothing to show yet");
		assertNull(MoneyHud.shown(null, true, never, never, true));
	}

	/** The line under the money: what it makes, and the note before it. */
	private static String pace(double perHour, double best, double gain) {
		dev.skyglass.ui.Widget w = dev.skyglass.ui.Widget.of("money", 0, 0, "", 180);
		MoneyCards.pace(w, perHour, best, gain);
		return dev.skyglass.ui.WidgetLook.line(w, 0);
	}

	@Test void saysThePaceUnderTheMoney() {
		assertEquals(" after the first minute", pace(0, 1e6, 500));
		assertEquals("2M +500", pace(2e6, 1e6, 500));
		assertEquals("2M ", pace(2e6, 1e6, 0)); // the best hour is only the gold of the number
		assertEquals("2M ", pace(2e6, 0, 0));
	}
}
