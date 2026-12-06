package dev.skyglass.garden;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import dev.skyglass.util.Num;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Elite's farming leaderboards (6.12.2026, asked for; {@code /sg farm ranks} and Settings > Farming): the farming weight, every crop and
 * the pests - the first fifty, your own place and who is next, of all time or of this month, among everybody or among Ironman players.
 * What it shows is Elite's ({@link EliteRanks}), so their link stands at the foot.
 */
public final class RanksScreen extends Screen {
	private static final int DONE = 1, BOARD = 2, TIME = 3, AMONG = 4, SITE = 5;
	private static final String[] TIMES = {"All time", "This month"}, AMONGS = {"Everyone", "Ironman"};
	private static final int LIST_W = 126, ROW = 16;

	/** A leaderboard: its crop (null: the weight or the pests) and Elite's name for it. */
	private record Board(Crop crop, String id, String label, int cell) {
	}

	private static final List<Board> BOARDS = boards();
	private static int chosen;
	private static boolean month;

	private final Screen parent;
	private final Hits hits = new Hits();
	private final Texts texts = new Texts();
	private final Motion motion = new Motion();
	private int scroll, maxScroll, listScroll, maxList;

	private static List<Board> boards() {
		List<Board> out = new ArrayList<>();
		out.add(new Board(null, EliteRanks.WEIGHT, "Farming weight", FarmIcons.WEIGHT));
		for (Crop c : Crop.values()) out.add(new Board(c, EliteRanks.board(c), c.label(), c.ordinal()));
		out.add(new Board(null, EliteRanks.PESTS, "Pests", FarmIcons.PEST));
		return List.copyOf(out);
	}

	public RanksScreen(Screen parent) {
		super(Component.literal("Leaderboards"));
		this.parent = parent;
	}

	/** Opens it where Elite may be asked; null elsewhere (the public editions until Elite has said yes). */
	public static Screen of(Screen parent) {
		return EliteRanks.available() ? new RanksScreen(parent) : null;
	}

	private static String amount(String id, double v) {
		return id.startsWith(EliteRanks.WEIGHT) ? String.format(Locale.ROOT, "%,.1f", v) : Num.grouped(Math.round(v));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		GlassConfig cfg = GlassConfig.get();
		int w = Math.min(480, width - 16), h = Math.min(330, height - 16), x = (width - w) / 2, y = (height - h) / 2;
		Board b = BOARDS.get(Math.min(chosen, BOARDS.size() - 1));
		String id = b.id() + (month ? EliteRanks.MONTHLY : "");
		EliteRanks.askPlace(id, b.crop(), 120_000);
		List<EliteRanks.Entry> top = EliteRanks.top(id, true);
		EliteRanks.Place place = EliteRanks.place(id);
		int left = x + 12, right = left + LIST_W + 12, rw = x + w - 12 - right, listTop = y + 58, bottom = y + h - 34;
		List<float[]> icons = new ArrayList<>();
		Glass.begin();
		try {
			Glass.window(g, x, y, w, h);
			texts.add("Leaderboards", left, y + 14, Ui.LABEL, 2);
			button(g, x + w - 56, y + 12, 44, "Done", DONE, mx, my);
			int tw = Controls.segmentedWidth(font, TIMES), aw = Controls.segmentedWidth(font, AMONGS);
			segments(g, right, y + 36, tw, TIMES, TIME, month ? 1 : 0, mx, my);
			if (cfg.ironman()) segments(g, right + tw + 8, y + 36, aw, AMONGS, AMONG, cfg.ranksOwnMode ? 1 : 0, mx, my);

			// the leaderboards
			int fit = Math.max(1, (bottom - listTop) / ROW);
			maxList = Math.max(0, BOARDS.size() - fit);
			listScroll = Math.clamp(listScroll, 0, maxList);
			for (int i = listScroll; i < BOARDS.size() && i - listScroll < fit; i++) {
				int ry = listTop + (i - listScroll) * ROW;
				boolean on = i == chosen, over = mx >= left && mx < left + LIST_W && my >= ry && my < ry + ROW;
				if (on) Glass.round(g, left, ry, LIST_W, ROW, Ui.R_HOVER, Ui.argb(0x48, Ui.accent()));
				else if (over) Glass.round(g, left, ry, LIST_W, ROW, Ui.R_HOVER, Ui.HOVER);
				icons.add(new float[] {BOARDS.get(i).cell(), left + 4, ry + 2});
				texts.add(Texts.fit(font, BOARDS.get(i).label(), LIST_W - 24), left + 21, ry + 4, on ? Ui.LABEL : Ui.SECONDARY);
				hits.add(left, ry, LIST_W, ROW, BOARD, i, null);
			}

			// the first fifty, and you
			int youTop = bottom - 24;
			Controls.group(g, right, listTop, rw, youTop - 6 - listTop, 1f);
			if (top == null || top.isEmpty()) {
				int ty = listTop + 10;
				for (String l : Texts.wrap(font, top == null ? EliteRanks.state() : "Nobody here yet", rw - 20)) {
					texts.add(l, right + 10, ty, Ui.SECONDARY);
					ty += 11;
				}
				maxScroll = 0;
			} else {
				int rows = Math.max(1, (youTop - 6 - listTop - 4) / 13);
				maxScroll = Math.max(0, top.size() - rows);
				scroll = Math.clamp(scroll, 0, maxScroll);
				String me = minecraft.getUser().getName();
				for (int i = scroll; i < top.size() && i - scroll < rows; i++) {
					EliteRanks.Entry e = top.get(i);
					int ry = listTop + 3 + (i - scroll) * 13;
					boolean mine = e.name().equalsIgnoreCase(me);
					if (mine) Glass.round(g, right + 3, ry - 1, rw - 6, 13, 4, Ui.argb(0x40, Ui.accent()));
					String rank = "#" + e.rank(), v = amount(id, e.amount());
					int color = e.rank() == 1 ? 0xFFFFD76B : e.rank() == 2 ? 0xFFD5DCE6 : e.rank() == 3 ? 0xFFE0A070 : Ui.SECONDARY;
					texts.add(rank, right + 8, ry + 2, color);
					texts.add(Texts.fit(font, e.name(), rw - 60 - font.width(v)), right + 40, ry + 2, Ui.LABEL);
					texts.add(v, right + rw - 8 - font.width(v), ry + 2, Ui.LABEL);
				}
			}
			you(g, b, id, place, right, youTop, rw);

			// whose numbers these are
			String link = "Data: eliteskyblock.com ↗";
			int lw = font.width(link) + 12, ly = y + h - 26;
			boolean over = mx >= left && mx < left + lw && my >= ly && my < ly + 16;
			if (over) Glass.round(g, left, ly, lw, 16, Ui.R_CONTROL, Ui.HOVER);
			texts.add(link, left + 6, ly + 4, Ui.argb(255, Glass.lighten(Ui.accent(), 0.25f)));
			hits.add(left, ly, lw, 16, SITE, 0, null);
		} finally {
			Glass.end(g);
		}
		for (float[] i : icons) FarmIcons.draw(g, (int) i[0], i[1], i[2], 12, -1);
		texts.flush(g, font);
	}

	/** Your own line: rank, amount, and how far the next one is. */
	private void you(GuiGraphicsExtractor g, Board b, String id, EliteRanks.Place p, int x, int y, int w) {
		Glass.round(g, x, y, w, 22, Ui.R_CONTROL, Ui.argb(0x30, Ui.accent()));
		if (p == null) {
			texts.add("You: " + EliteRanks.state(), x + 8, y + 7, Ui.SECONDARY);
			return;
		}
		double now = EliteRanks.now(p, id, b.crop());
		int rank = EliteRanks.rank(p, now);
		EliteRanks.Entry next = rank < 1 ? null : EliteRanks.next(p, now);
		String mine = rank > 0 ? "#" + Num.grouped(rank) + "  You" : "You are not on it yet", v = amount(id, now);
		String ahead = next != null ? amount(id, next.amount() - now) + " behind " + next.name() : rank < 1 && p.minimum() > 0 ? "from " + amount(id, p.minimum()) + " on" : "";
		texts.add(mine, x + 8, y + 7, Ui.LABEL);
		texts.add(v, x + w - 8 - font.width(v), y + 7, Ui.LABEL);
		int room = w - 32 - font.width(mine) - font.width(v);
		if (!ahead.isEmpty() && room > 40) texts.add(Texts.fit(font, ahead, room), x + 16 + font.width(mine), y + 7, Ui.SECONDARY);
	}

	private void segments(GuiGraphicsExtractor g, int x, int y, int w, String[] items, int kind, int sel, int mx, int my) {
		int hover = my >= y && my < y + Controls.CONTROL_H && mx >= x && mx < x + w ? Math.min(items.length - 1, (mx - x) * items.length / w) : -1;
		Controls.segmented(g, font, texts, x, y, w, items, motion.spring(items, sel), sel, hover, 1f);
		for (int i = 0; i < items.length; i++) hits.add(x + i * w / items.length, y, w / items.length, Controls.CONTROL_H, kind, i, null);
	}

	private void button(GuiGraphicsExtractor g, int x, int y, int w, String label, int kind, int mx, int my) {
		Controls.button(g, font, texts, x, y, w, Controls.CONTROL_H, label, Controls.Style.TINTED, mx >= x && mx < x + w && my >= y && my < y + Controls.CONTROL_H ? 1f : 0f, 1f);
		hits.add(x, y, w, Controls.CONTROL_H, kind, 0, null);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int hit = hits.find(event.x(), event.y());
		if (dev.skyglass.util.Mc.button(event) != 0 || hit < 0) return super.mouseClicked(event, doubleClick);
		switch (hits.kind(hit)) {
			case DONE -> onClose();
			case BOARD -> {
				chosen = hits.index(hit);
				scroll = 0;
			}
			case TIME -> {
				month = hits.index(hit) == 1;
				scroll = 0;
			}
			case AMONG -> {
				GlassConfig.get().ranksOwnMode = hits.index(hit) == 1;
				GlassConfig.save();
				scroll = 0;
			}
			case SITE -> EliteRanks.openSite();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (sy == 0) return false;
		int by = sy > 0 ? -2 : 2;
		if (mx < (width - Math.min(480, width - 16)) / 2 + 12 + LIST_W) listScroll = Math.clamp(listScroll + by, 0, maxList);
		else scroll = Math.clamp(scroll + by, 0, maxScroll);
		return true;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
