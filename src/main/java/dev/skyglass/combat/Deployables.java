package dev.skyglass.combat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.hud.HudLayout;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * The power orb you stand in: its kind and the seconds it has left, from the tag Hypixel puts over it ("Overflux 42s"). Of several in
 * range, the strongest one is shown - that is the one whose buff you get.
 */
public final class Deployables {
	private Deployables() {
	}

	private static final Pattern ORB = Pattern.compile("^(Radiant|Mana Flux|Overflux|Plasmaflux) (\\d+)s$");
	private static final String[] ORDER = {"Radiant", "Mana Flux", "Overflux", "Plasmaflux"};
	private static final int[] RANGE = {18, 18, 18, 20};
	private static final int[] COLOR = {0x55FF55, 0x5555FF, 0xFF5555, 0xFF55FF};
	private static int kind = -1, secs;
	private static long scanAt;

	private static void scan(Minecraft mc) {
		kind = -1;
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(21), x -> x instanceof ArmorStand && x.hasCustomName())) {
			Matcher m = ORB.matcher(dev.skyglass.world.NameCache.plain(e).strip());
			if (!m.matches()) continue;
			int k = java.util.Arrays.asList(ORDER).indexOf(m.group(1));
			if (e.distanceTo(mc.player) > RANGE[k] || k < kind) continue;
			int s = Integer.parseInt(m.group(2));
			if (k > kind || s > secs) {
				kind = k;
				secs = s;
			}
		}
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		GlassConfig cfg = GlassConfig.get();
		if (!cfg.deployableHud || mc.player == null || mc.level == null || mc.gui.screen() != null) return;
		long now = System.currentTimeMillis();
		if (now - scanAt > 500) {
			scanAt = now;
			scan(mc);
		}
		if (kind < 0) return;
		Font font = mc.font;
		String name = ORDER[kind], time = secs + "s";
		int w = 14 + font.width(name) + 8 + font.width(time) + 6, h = 16;
		int x = g.guiWidth() / 2 + 100, y = g.guiHeight() - 40;
		HudLayout.begin(g, "deploy", x, y, w, h);
		try {
			GlassKit.pane(g, x, y, w, h, Math.max(4, Math.min(8, cfg.cornerRadius)));
			int c = 0xFF000000 | COLOR[kind];
			g.fill(x + 5, y + 5, x + 11, y + 11, c);
			Glass.text(g, font, name, x + 14, y + 4, c);
			g.text(font, time, x + w - 6 - font.width(time), y + 4, secs <= 10 ? 0xFFFF6A5C : 0xFFFFFFFF, true);
		} finally {
			HudLayout.end(g);
		}
	}
}
