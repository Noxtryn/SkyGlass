package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.BossEvent;

/**
 * Boss bars as glass capsules: SkyBlock uses them for its event and objective banners ("PASSIVE EVENT 2X POWDER RUNNING FOR 06:21"),
 * the real fights use them for the boss's health. Text on top, a slim glass bar below it in the bar's colour, and a rim in that colour
 * around the capsule. They stack at the top centre; the tab list moves down below them.
 */
public final class BossBars {
	private BossBars() {
	}

	/** What the vanilla overlay offers (its map is private); implemented by the mixin. */
	public interface Access {
		Collection<LerpingBossEvent> skyglass$events();
	}

	private static final int TOP = 5;
	private static final int GAP = 4;
	private static final int H = 22;

	public static boolean active() {
		return GlassConfig.get().bossGlass;
	}

	private static int rgb(BossEvent.BossBarColor c) {
		return switch (c) {
			case PINK -> 0xFF7AD9;
			case BLUE -> 0x6CB8FF;
			case RED -> 0xFF6464;
			case GREEN -> 0x6CFF8A;
			case YELLOW -> 0xFFE066;
			case PURPLE -> 0xB98CFF;
			case WHITE -> 0xE8ECF4;
		};
	}

	/** The room the capsules take at the top of the screen (0 without any), in GUI pixels. */
	public static int height() {
		if (!active()) return 0;
		Access acc = (Access) Minecraft.getInstance().gui.hud.getBossOverlay();
		int n = acc.skyglass$events().size();
		return n == 0 ? 0 : TOP + n * (H + GAP) - GAP;
	}

	public static void render(GuiGraphicsExtractor g, Collection<LerpingBossEvent> events) {
		if (events.isEmpty()) return;
		GlassConfig cfg = GlassConfig.get();
		Minecraft mc = Minecraft.getInstance();
		Font font = mc.font;
		int sw = g.guiWidth();
		// the rectangle all capsules take together, for the HUD editor
		int maxW = 0, count = 0;
		for (LerpingBossEvent e : events) {
			if (TOP + count * (H + GAP) > g.guiHeight() / 3) break;
			maxW = Math.max(maxW, Math.min(Math.max(120, sw - 40), Math.max(150, font.width(e.getName().getVisualOrderText()) + 28)));
			count++;
		}
		dev.skyglass.hud.HudLayout.begin(g, "boss", (sw - maxW) / 2f, TOP, maxW, count * (H + GAP) - GAP);
		try {
			capsules(g, events, cfg, font, sw);
		} finally {
			dev.skyglass.hud.HudLayout.end(g);
		}
	}

	private static void capsules(GuiGraphicsExtractor g, Collection<LerpingBossEvent> events, GlassConfig cfg, Font font, int sw) {
		int y = TOP;
		for (LerpingBossEvent e : events) {
			if (y > g.guiHeight() / 3) break;
			int rgb = rgb(e.getColor());
			FormattedCharSequence text = e.getName().getVisualOrderText();
			int tw = font.width(text);
			int maxW = Math.max(120, sw - 40);
			int w = Math.min(maxW, Math.max(150, tw + 28));
			float f = tw + 20 > w ? (w - 20) / (float) tw : 1f;
			int x = (sw - w) / 2;
			int r = Math.max(5, Math.min(cfg.cornerRadius + 2, H / 2));
			int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.9f, 0.26f + dev.skyglass.gui.Theme.opacity() * 0.72f)));

			Glass.shadow(g, x, y, w, H, r, 4, 44);
			Glass.round(g, x, y, w, H, r, Glass.argb(a, Glass.lerp(0x4A4E57, rgb, 0.10f)), Glass.argb(a, Glass.lerp(0x24262B, rgb, 0.10f)));
			Glass.round(g, x + 1, y + 1, w - 2, H / 2 - 1, Math.max(1, r - 1), 0x30FFFFFF, 0x04FFFFFF);
			Glass.outline(g, x, y, w, H, r, Glass.argb(0xE0, rgb)); // the coloured rim
			Glass.outline(g, x + 1, y + 1, w - 2, H - 2, Math.max(1, r - 1), Glass.argb(0x34, Glass.lighten(rgb, 0.4f)));
			if (w > r * 2 + 4) g.fill(x + r, y + 1, x + w - r, y + 2, 0x70FFFFFF);

			// the text, centred (squeezed a little when the capsule is not wide enough)
			g.pose().pushMatrix();
			g.pose().translate(sw / 2f, y + 4.5f);
			g.pose().scale(f, f);
			g.text(font, text, -tw / 2, 0, 0xFFFFFFFF, true);
			g.pose().popMatrix();

			// the bar: a glass track with a glossy fill, notches where the overlay has them
			int bx = x + 8;
			int bw = w - 16;
			int by = y + H - 8;
			GlassKit.bar(g, bx, by, bw, 4, Math.max(0f, Math.min(1f, e.getProgress())), rgb);
			int notches = switch (e.getOverlay()) {
				case NOTCHED_6 -> 6;
				case NOTCHED_10 -> 10;
				case NOTCHED_12 -> 12;
				case NOTCHED_20 -> 20;
				default -> 0;
			};
			for (int i = 1; i < notches; i++) {
				int nx = bx + Math.round(bw * i / (float) notches);
				g.fill(nx, by + 1, nx + 1, by + 3, 0x80000000);
			}
			y += H + GAP;
		}
	}
}
