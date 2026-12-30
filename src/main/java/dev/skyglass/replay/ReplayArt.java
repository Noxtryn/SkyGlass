package dev.skyglass.replay;

import dev.skyglass.data.Icons;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Bands;
import dev.skyglass.ui.Dial;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** Draws a session: the map with your way and where the most came in, the timeline, the numbers. What takes long is worked out once per change. */
final class ReplayArt {
	static final int BARS = 120, GOLD = 0xFFD45C, WAY = 0x7FC4FF;

	private final Session s;
	private int version = -1;
	private double[] bars;
	private double most;
	private boolean[] idle;
	private double lazy;
	private List<Session.Item> items = List.of();
	private final List<ItemStack> icons = new ArrayList<>();
	/** The map of one place: the steps from {@code first} to {@code last} there, and its fields. */
	private String place = "";
	private int mapVersion = -1;
	private List<Session.Spot> spots = List.of();
	private float x0, z0, x1, z1;

	ReplayArt(Session s) {
		this.s = s;
	}

	private void work() {
		if (version == s.version) return;
		version = s.version;
		bars = s.bars(BARS);
		double[] some = java.util.Arrays.stream(bars).filter(v -> v > 0).sorted().toArray();
		most = some.length == 0 ? 1 : Math.max(1, some[(int) ((some.length - 1) * 0.9)] * 1.5); // one large drop does not press all the others flat
		idle = s.idle(BARS);
		int n = 0;
		for (boolean b : idle) if (b) n++;
		lazy = n / (double) BARS;
		items = s.best(5);
		icons.clear();
		for (Session.Item i : items) icons.add(Icons.of(i.id()));
	}

	private void map(String at) {
		if (at.equals(place) && mapVersion == s.version) return;
		place = at;
		mapVersion = s.version;
		spots = s.spots(at);
		x0 = z0 = Float.MAX_VALUE;
		x1 = z1 = -Float.MAX_VALUE;
		for (Session.Step p : s.steps) if (p.place().equals(at)) {
			x0 = Math.min(x0, p.x());
			x1 = Math.max(x1, p.x());
			z0 = Math.min(z0, p.z());
			z1 = Math.max(z1, p.z());
		}
	}

	/** "1:42:10", "42:10" */
	static String clock(int ms) {
		int t = ms / 1000;
		return (t >= 3600 ? t / 3600 + ":" + String.format("%02d", t / 60 % 60) : "" + t / 60) + ":" + String.format("%02d", t % 60);
	}

	void drawMap(GuiGraphicsExtractor g, Font font, Texts texts, int x, int y, int w, int h, int t) {
		work();
		if (s.steps.isEmpty()) return;
		int now = s.index(t);
		Session.Step me = s.steps.get(now);
		map(me.place());
		float span = Math.max(24, Math.max((x1 - x0) / (w - 44f), (z1 - z0) / (h - 58f)) * 100) / 100, k = 1 / Math.max(0.12f, span);
		float cx = x + w / 2f - (x0 + x1) / 2 * k, cz = y + 8 + h / 2f - (z0 + z1) / 2 * k;
		int r = Theme.classic() ? 0 : 8;
		Glass.shape(g, x, y, w, h, r, (px, py) -> 0x66080B12);
		double top = spots.isEmpty() ? 1 : spots.getFirst().value();
		float c = Math.max(2.5f, Session.CELL * k);
		for (int i = Math.min(spots.size(), 160) - 1; i >= 0; i--) { // where something came in: the more, the brighter
			Session.Spot p = spots.get(i);
			float f = (float) Math.sqrt(p.value() / top), px = cx + p.x() * k, pz = cz + p.z() * k;
			int col = Glass.argb(Math.round(40 + 170 * f), Glass.lerp(0xFFC46A2E, 0xFF000000 | GOLD, f));
			Glass.shape(g, px - c / 2, pz - c / 2, c, c, Math.min(c / 2, 2f), (ax, ay) -> col);
		}
		// the way: what lies behind the moment bright, the rest of it faint; no more points than one can tell apart
		int step = Math.max(1, s.steps.size() / 900);
		Session.Step a = null;
		for (int i = 0; i < s.steps.size(); i += step) {
			Session.Step b = s.steps.get(i);
			if (a != null && a.place().equals(place) && b.place().equals(place) && Math.hypot(b.x() - a.x(), b.z() - a.z()) < 60 * step) {
				float ax = cx + a.x() * k, ay = cz + a.z() * k, bx = cx + b.x() * k, by = cz + b.z() * k;
				if (Math.abs(ax - bx) + Math.abs(ay - by) > 0.4f) Glass.line(g, ax, ay, bx, by, 1f, i <= now ? 0xB0000000 | WAY : 0x30FFFFFF);
				else continue;
			}
			a = b;
		}
		int marks = 0;
		for (int i = s.drops.size() - 1; i >= 0 && marks < 60; i--) {
			Session.Drop d = s.drops.get(i);
			if (d.value() < Session.BIG || !d.place().equals(place)) continue;
			Dial.disc(g, cx + d.x() * k, cz + d.z() * k, 2.6f, d.t() <= t ? 0xFFFF7AD9 : 0x50FF7AD9);
			marks++;
		}
		float mx = cx + me.x() * k, mz = cz + me.z() * k;
		if (now + 1 < s.steps.size() && s.steps.get(now + 1).place().equals(place)) { // between two steps in proportion: it glides
			Session.Step b = s.steps.get(now + 1);
			float f = Ui.clamp01((t - me.t()) / (float) Math.max(1, b.t() - me.t()));
			if (Math.hypot(b.x() - me.x(), b.z() - me.z()) < 60) {
				mx += (b.x() - me.x()) * f * k;
				mz += (b.z() - me.z()) * f * k;
			}
		}
		Dial.disc(g, mx, mz, 5f, 0x50FFFFFF);
		Dial.disc(g, mx, mz, 2.6f, 0xFFFFFFFF);
		texts.add(Texts.fit(font, place, w / 2), x + 8, y + 7, Ui.LABEL);
		if (!spots.isEmpty()) {
			Session.Spot b = spots.getFirst();
			String say = "Best spot " + Math.round(b.x()) + ", " + Math.round(b.z()) + "  " + Prices.fmt(b.value());
			say = Texts.fit(font, say, w - 16);
			texts.add(say, x + w - 8 - font.width(say), y + h - 14, 0xFF000000 | GOLD);
		}
	}

	/** The time from left to right: how much came in, grey where you stood about, a dot for each large drop, and the moment shown. */
	void drawLine(GuiGraphicsExtractor g, int x, int y, int w, int h, int t) {
		work();
		int r = Theme.classic() ? 0 : 6;
		Glass.shape(g, x, y, w, h, r, (px, py) -> 0x66080B12);
		float each = (w - 12f) / BARS, base = y + h - 5, room = h - 14f, at = t / (float) Math.max(1, s.length());
		for (int i = 0; i < BARS; i++) {
			float bx = x + 6 + i * each, f = (float) Math.min(1, Math.sqrt(bars[i] / most));
			boolean past = (i + 0.5f) / BARS <= at;
			if (idle[i]) Bands.box(g, bx, y + 4, each, h - 8, 0x18FF7A6B, 0x18FF7A6B);
			int c = idle[i] ? 0x50FF7A6B : bars[i] <= 0 ? 0x24FFFFFF : Glass.argb(past ? 0xFF : 0x70, Glass.lerp(0xFFC46A2E, 0xFF000000 | GOLD, f));
			float bh = Math.max(1.2f, room * f);
			Bands.box(g, bx + 0.3f, base - bh, Math.max(0.8f, each - 0.7f), bh, c, c);
		}
		float last = -9;
		for (Session.Drop d : s.drops) {
			if (d.value() < Session.BIG) continue;
			float px = x + 6 + (w - 12f) * d.t() / Math.max(1, s.length());
			if (px - last < 4) continue;
			Dial.disc(g, px, y + 5, 1.8f, 0xFFFF7AD9);
			last = px;
		}
		float px = x + 6 + (w - 12f) * Math.min(1f, at);
		Bands.box(g, px - 0.5f, y + 2, 1, h - 4, 0xFFFFFFFF, 0xFFFFFFFF);
		Dial.disc(g, px, y + h - 2, 2.6f, 0xFFFFFFFF);
	}

	/** The column at the side. Its pictures are drawn by {@link #drawIcons} after the shapes. */
	void drawSide(GuiGraphicsExtractor g, Font font, Texts texts, int x, int y, int w, int t) {
		work();
		int len = s.length();
		double so = s.until(t);
		texts.add("By " + clock(t), x, y, Ui.SECONDARY);
		texts.add(Prices.fmt(so), x, y + 12, 0xFF000000 | GOLD);
		String all = "of " + Prices.fmt(s.total);
		texts.add(all, x + w - font.width(all), y + 12, Ui.SECONDARY);
		Bands.meter(g, x, y + 25, w, (float) (s.total <= 0 ? 0 : Math.min(1, so / s.total)), GOLD, 1f);
		line(texts, font, x, y + 34, w, "Per hour", len < 60_000 ? "-" : Prices.fmt(s.total * 3_600_000 / len), GOLD);
		line(texts, font, x, y + 46, w, "Stood about", Math.round(lazy * 100) + "%", lazy > 0.25 ? Hues.BAD : Hues.GOOD);
		if (items.isEmpty()) return;
		texts.add("MOST VALUE", x, y + 64, Ui.SECONDARY);
		for (int i = 0; i < items.size(); i++) {
			Session.Item it = items.get(i);
			String v = Prices.fmt(it.value());
			int iy = y + 77 + i * 14, room = w - 15 - font.width(v) - 6;
			texts.add(Texts.fit(font, it.name() + " ×" + it.n(), room), x + 15, iy, Ui.LABEL);
			texts.add(v, x + w - font.width(v), iy, 0xFF000000 | GOLD);
		}
	}

	private static void line(Texts texts, Font font, int x, int y, int w, String name, String value, int rgb) {
		texts.add(name, x, y, Ui.LABEL);
		texts.add(value, x + w - font.width(value), y, 0xFF000000 | rgb);
	}

	void drawIcons(GuiGraphicsExtractor g, int x, int y) {
		for (int i = 0; i < icons.size(); i++) {
			ItemStack it = icons.get(i);
			if (it == null) continue;
			g.pose().pushMatrix();
			g.pose().translate(x, y + 75 + i * 14);
			g.pose().scale(0.75f, 0.75f);
			g.item(it, 0, 0);
			g.pose().popMatrix();
		}
	}
}
