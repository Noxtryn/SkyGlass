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
 * range, the strongest one is shown - that is the one whose buff you get. 6.12.2026 (docs/PHASES-53.md phase 3): when your own orb or
 * lantern runs out ("Your Overflux Power Orb despawned.", "Your Glacite Lantern despawned." - from the owner's game logs), a title says
 * so: place the next one.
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
	private static final Pattern GONE = Pattern.compile("^Your (.+ (?:Power Orb|Lantern)) despawned\\.$");

	/** What ran out: "Overflux Power Orb", "Glacite Lantern"; null for any other line. */
	static String gone(String plain) {
		Matcher m = GONE.matcher(plain.strip());
		return m.matches() ? m.group(1) : null;
	}

	/** A chat line: your orb or lantern ran out - a title (place the next one). */
	public static void onChat(String plain) {
		if (!GlassConfig.get().deployableGone || !plain.endsWith(" despawned.")) return;
		String what = gone(plain);
		if (what == null) return;
		int k = -1;
		for (int i = 0; i < ORDER.length; i++) if (what.startsWith(ORDER[i] + " ")) k = i;
		dev.skyglass.gui.LuckShow.alert(what, "ran out - place the next one", k >= 0 ? COLOR[k] : 0x8FD3FF);
	}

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
		// a small capsule, like a live activity: the orb in its colour, its name, the seconds left (red in the last ten)
		Font font = mc.font;
		String name = ORDER[kind], time = secs + "s";
		int w = 8 + 9 + 5 + font.width(name) + 10 + font.width(time) + 8, h = 17;
		int x = g.guiWidth() / 2 + 100, y = g.guiHeight() - 40;
		HudLayout.begin(g, "deploy", x, y, w, h);
		try {
			int c = 0xFF000000 | COLOR[kind];
			Glass.begin();
			try {
				GlassKit.pane(g, x, y, w, h, h / 2);
				dev.skyglass.ui.Bands.field(g, x, y, w, h, h / 2f, COLOR[kind], 1f);
			} finally {
				Glass.end(g);
			}
			boolean classic = dev.skyglass.gui.Theme.classic();
			if (!classic) {
				dev.skyglass.ui.Signs.begin();
				dev.skyglass.ui.Signs.draw(dev.skyglass.ui.Signs.SUN, x + 7, y + 4, 9, 0xFFFFFFFF);
				dev.skyglass.ui.Signs.end(g);
			}
			g.text(font, name, x + 22, y + 5, classic ? c : 0xFFFFFFFF, false);
			g.text(font, time, x + w - 8 - font.width(time), y + 5, 0xFF000000 | (secs <= 10 ? dev.skyglass.ui.Ui.RED : 0xFFFFFF), false);
		} finally {
			HudLayout.end(g);
		}
	}
}
