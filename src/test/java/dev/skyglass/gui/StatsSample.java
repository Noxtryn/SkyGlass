package dev.skyglass.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The numbers at the top left with values put in, for the pictures of the themes. */
public final class StatsSample {
	private StatsSample() {
	}

	public static void draw(GuiGraphicsExtractor g, Font f, int x, int y) throws ReflectiveOperationException {
		if (Theme.classic()) {
			var shown = StatsHud.class.getDeclaredField("SHOWN");
			shown.setAccessible(true);
			System.arraycopy(new float[] {0.9f, 0.82f, 0.99f, 0.4f}, 0, (float[]) shown.get(null), 0, 4);
			var plain = StatsHud.class.getDeclaredMethod("plain", GuiGraphicsExtractor.class, Font.class, String[].class, int.class, int.class);
			plain.setAccessible(true);
			plain.invoke(null, g, f, new String[] {"241", "38ms", "19.9", "6"}, x, y);
			return;
		}
		float[][] past = {{.8f, .9f, .85f, .6f, .9f, .95f, .9f, .4f, .85f, .95f}, {.5f, .5f, .55f, .5f, .3f, .5f, .52f, .5f, .5f, .52f},
				{1, 1, .95f, 1, .9f, .7f, .4f, .2f, .1f, 0}, {0, .3f, .6f, .7f, .5f, .2f, 0, .2f, .4f, .5f}};
		StatsCard.Reading[] now = {new StatsCard.Reading("120", "FPS", "low 84", 0.95f, 0xFF7AD9, true, false), new StatsCard.Reading("144", "ms", "ping \u00b16", 0.52f, 0x6CB8FF, true, false),
				new StatsCard.Reading("~19.5", "TPS", "smooth", 0.97f, 0x6CFF8A, true, false), new StatsCard.Reading("6", "CPS", "best 11", 0.5f, 0xFFB454, false, false)};
		past[2] = new float[] {1, 1, .95f, 1, .9f, .95f, .97f, 1, .95f, .97f};
		StatsCard card = new StatsCard();
		card.update(f, now, 1000);
		card.settle(past);
		card.draw(g, f, now, x, y, 1250);
		now[2] = new StatsCard.Reading("~11.2", "TPS", "lag 3s", 0f, 0x6CFF8A, true, true); // the server stands still, and a digit rolls
		now[0] = new StatsCard.Reading("124", "FPS", "low 84", 0.97f, 0xFF7AD9, true, false);
		card.update(f, now, 1300);
		card.settle(past);
		card.draw(g, f, now, x, y - 32, 1360);
	}
}
