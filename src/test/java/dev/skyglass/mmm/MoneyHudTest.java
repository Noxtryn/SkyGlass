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

	@Test void saysThePaceUnderTheMoney() {
		assertEquals("per hour after the first minute", MoneyCards.caption("", 500, "best 1M/h"));
		assertEquals("2M/h  ·  +500", MoneyCards.caption("2M/h", 500, "best 1M/h"));
		assertEquals("2M/h  ·  best 1M/h", MoneyCards.caption("2M/h", 0, "best 1M/h"));
		assertEquals("2M/h", MoneyCards.caption("2M/h", 0, ""));
	}
}
