package dev.skyglass.nav;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * The NPC list (15.12.2026, asked for): every NPC with its island and its coordinates in white, the islands on the left, the search on
 * top. A click, or Enter for the marked one, leads you there ({@link Npcs#go}) - from another island with the warp first. Opened with its
 * key (H unless changed) or {@code /sg npc [name]}.
 */
public final class NpcScreen extends Screen {
	private static final int HEAD = 28, ROW = 20, PITCH = 22, SIDE_W = 108;
	private static final int BLUE = 0x62C4FF, HERE = 0xFF5FD97A, WHITE = 0xFFFFFFFF;
	private static String lastQuery = "";

	/** One place on the left: its name and how many NPCs it has ("All" has no name). */
	private record Side(String place, String label, int count) {
	}

	private final Screen parent;
	private final Texts texts = new Texts();
	private final List<Side> sides = new ArrayList<>();
	private String query;
	private String side;
	private List<Npcs.Npc> shown = List.of();
	private String[] coords = {}, names = {}, places = {}, acts = {};
	private boolean[] near = {};
	private String shownFor = "";
	private String herePlace = "";
	private long sortedAt;
	private int marked;
	private float scroll, sideScroll;
	// the last layout
	private int px, py, pw, ph, searchX, searchW, sideY, pitch, gx, gy, gw, gh;

	public NpcScreen(Screen parent, String query) {
		super(Component.literal("NPCs"));
		this.parent = parent;
		this.query = query == null || query.isBlank() ? lastQuery : query.strip();
		List<Npcs.Npc> all = Npcs.all();
		sides.add(new Side(null, "All", all.size()));
		for (Npcs.Npc n : all) {
			Side last = sides.get(sides.size() - 1);
			if (n.place().equals(last.place())) sides.set(sides.size() - 1, new Side(last.place(), last.label(), last.count() + 1));
			else sides.add(new Side(n.place(), n.place(), 1));
		}
	}

	@Override
	protected void init() {
		pw = Math.max(320, Math.min(640, width - 20));
		ph = Math.max(230, Math.min(430, height - 20));
		px = (width - pw) / 2;
		py = (height - ph) / 2;
		searchW = Math.max(120, Math.min(240, pw - 150));
		searchX = px + pw - 8 - searchW;
		sideY = py + HEAD + 7;
		pitch = Math.max(12, Math.min(22, (py + ph - 7 - sideY) / Math.max(1, sides.size())));
		gx = px + 5 + SIDE_W + 8;
		gy = sideY;
		gw = px + pw - 13 - gx;
		gh = py + ph - 7 - gy;
		sideScroll = Math.min(sideScroll, sideMax());
		shownFor = "";
	}

	/** How far the islands scroll: in a low window they do not all fit. */
	private float sideMax() {
		return Math.max(0, sides.size() * pitch - gh);
	}

	private int sideAt(int i) {
		return sideY + i * pitch - Math.round(sideScroll);
	}

	// ------------------------------------------------------------------------------------------------ the list

	/** The NPCs that fit, the ones where you are first and the nearest of them on top; worked out when something changed, or each second. */
	private void refresh() {
		long now = System.currentTimeMillis();
		Island is = BoardReader.island();
		boolean tunnels = is == Island.DWARVEN && minecraft.player != null && IslandGraph.inTunnels(minecraft.player.position());
		String key = query + '\u0000' + side + '\u0000' + is + tunnels;
		boolean same = key.equals(shownFor);
		if (same && now - sortedAt < 1000) return;
		shownFor = key;
		sortedAt = now;
		herePlace = tunnels ? "Glacite Tunnels" : is.display;
		Npcs.Npc was = same && marked < shown.size() ? shown.get(marked) : null;
		String q = query.toLowerCase(Locale.ROOT).strip();
		String[] words = q.split("\\s+");
		List<Npcs.Npc> out = new ArrayList<>();
		next:
		for (Npcs.Npc n : Npcs.all()) {
			if (side != null && !side.equals(n.place())) continue;
			for (String w : words) if (!n.words().contains(w)) continue next;
			out.add(n);
		}
		Vec3 me = minecraft.player == null ? Vec3.ZERO : minecraft.player.position();
		out.sort(Comparator.<Npcs.Npc>comparingInt(n -> q.isEmpty() || n.words().startsWith(q) ? 0 : 1)
				.thenComparingInt(n -> n.place().equals(herePlace) ? 0 : 1)
				.thenComparingDouble(n -> n.place().equals(herePlace) ? n.pos().distanceTo(me) : 0));
		shown = out;
		int size = out.size();
		coords = new String[size];
		names = new String[size];
		places = new String[size];
		acts = new String[size];
		near = new boolean[size];
		int nameW = gw * 42 / 100;
		for (int i = 0; i < size; i++) {
			Npcs.Npc n = out.get(i);
			near[i] = n.place().equals(herePlace);
			coords[i] = n.x() + " " + n.y() + " " + n.z();
			names[i] = Texts.fit(font, n.name(), nameW - 12);
			places[i] = Texts.fit(font, near[i] ? Math.round(n.pos().distanceTo(me)) + " m" : n.place(), gw * 24 / 100 - 4);
			acts[i] = near[i] ? "Go" : Npcs.warp(n) == null ? "Mark" : "Warp";
		}
		int at = was == null ? -1 : out.indexOf(was);
		marked = at >= 0 ? at : same ? Math.min(marked, Math.max(0, size - 1)) : 0;
	}

	private void changed() {
		lastQuery = query;
		scroll = 0;
		marked = 0;
		shownFor = "";
	}

	private float max() {
		return Math.max(0, shown.size() * PITCH - gh);
	}

	private static boolean hit(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private int rowAt(double mx, double my) {
		if (!hit(mx, my, gx, gy, gw, gh)) return -1;
		double at = my - gy + scroll;
		int i = (int) (at / PITCH);
		return i >= 0 && i < shown.size() && at - i * PITCH < ROW ? i : -1;
	}

	// ------------------------------------------------------------------------------------------------ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x40000000, 0x70000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		refresh();
		float max = max();
		scroll = Math.max(0, Math.min(max, scroll));
		int hot = rowAt(mx, my);
		int btn = pitch - 2;
		Glass.begin();
		try {
			Glass.window(g, px, py, pw, ph);
			Controls.search(g, font, texts, searchX, py + 4, searchW, 20, query, "Search NPC or island…", true, (System.currentTimeMillis() / 530) % 2 == 0,
					hit(mx, my, searchX, py + 4, searchW, 20) ? 1f : 0f);
			Controls.separator(g, px + 8, px + pw - 8, py + HEAD, 1f);
			if (max > 0) {
				int tx = px + pw - 10, thumb = Math.max(18, Math.round(gh * (gh / (float) (shown.size() * PITCH))));
				Glass.round(g, tx, gy, 3, gh, 1, 0x18FFFFFF);
				Glass.round(g, tx, gy + Math.round((gh - thumb) * (scroll / max)), 3, thumb, 1, 0x90FFFFFF);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		g.text(font, "NPCs", px + 10, py + 10, Ui.LABEL, false);
		if (!herePlace.isEmpty()) g.text(font, Texts.fit(font, "You: " + herePlace, searchX - px - 52), px + 42, py + 10, Ui.SECONDARY, false);
		sides(g, mx, my, btn);
		rows(g, hot);
	}

	private void sides(GuiGraphicsExtractor g, int mx, int my, int btn) {
		boolean over = hit(mx, my, px + 5, gy, SIDE_W, gh);
		g.enableScissor(px + 5, gy, px + 5 + SIDE_W, gy + gh);
		try {
			Glass.begin();
			try {
				for (int i = 0; i < sides.size(); i++) {
					int by = sideAt(i);
					Controls.tab(g, px + 5, by, SIDE_W, btn, same(sides.get(i).place(), side), over && hit(mx, my, px + 5, by, SIDE_W, btn) ? 1f : 0f, Ui.accent());
				}
			} finally {
				Glass.end(g);
			}
			for (int i = 0; i < sides.size(); i++) {
				Side s = sides.get(i);
				int ty = sideAt(i) + (btn - 8) / 2;
				String n = String.valueOf(s.count());
				int nx = px + 5 + SIDE_W - 5 - font.width(n);
				boolean on = same(s.place(), side);
				g.text(font, Texts.fit(font, s.label(), nx - px - 14), px + 11, ty, herePlace.equals(s.place()) ? HERE : Controls.tabText(on, 0f), false);
				g.text(font, n, nx, ty, Ui.SECONDARY, false);
			}
		} finally {
			g.disableScissor();
		}
	}

	private static boolean same(String a, String b) {
		return a == null ? b == null : a.equals(b);
	}

	private void rows(GuiGraphicsExtractor g, int hot) {
		if (shown.isEmpty()) {
			String t = Texts.fit(font, "No NPC matches '" + query.strip() + "'", gw - 8);
			g.text(font, t, gx + (gw - font.width(t)) / 2, gy + gh / 2 - 4, Ui.SECONDARY, false);
			return;
		}
		int first = Math.max(0, (int) (scroll / PITCH)), last = Math.min(shown.size(), first + gh / PITCH + 2);
		int base = gy - Math.round(scroll);
		int placeX = gx + gw * 42 / 100, coordX = gx + gw * 66 / 100;
		g.enableScissor(gx, gy, gx + gw, gy + gh);
		try {
			Glass.begin();
			try {
				for (int i = first; i < last; i++) Controls.tab(g, gx, base + i * PITCH, gw, ROW, i == marked, i == hot ? 1f : 0f, Ui.accent());
			} finally {
				Glass.end(g);
			}
			int go = 0xFF000000 | Glass.lighten(Ui.accent(), 0.35f);
			for (int i = first; i < last; i++) {
				int ty = base + i * PITCH + 6;
				g.text(font, names[i], gx + 7, ty, Ui.LABEL, false);
				g.text(font, places[i], placeX, ty, near[i] ? HERE : Ui.SECONDARY, false);
				g.text(font, coords[i], coordX, ty, WHITE, false);
				g.text(font, acts[i], gx + gw - 7 - font.width(acts[i]), ty, go, false);
			}
		} finally {
			g.disableScissor();
		}
	}

	// ------------------------------------------------------------------------------------------------ input

	private void go(int i) {
		if (i < 0 || i >= shown.size()) return;
		Npcs.Npc n = shown.get(i);
		minecraft.gui.setScreen(null); // the way is in the world
		String said = Npcs.go(n);
		if (said != null) LuckShow.say(said, BLUE);
	}

	private void mark(int i) {
		marked = Math.max(0, Math.min(shown.size() - 1, i));
		if (marked * PITCH < scroll) scroll = marked * PITCH;
		else if (marked * PITCH + ROW > scroll + gh) scroll = marked * PITCH + ROW - gh;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		for (int i = 0; i < sides.size(); i++) {
			if (hit(e.x(), e.y(), px + 5, gy, SIDE_W, gh) && hit(e.x(), e.y(), px + 5, sideAt(i), SIDE_W, pitch - 2)) {
				side = sides.get(i).place();
				changed();
				return true;
			}
		}
		int row = rowAt(e.x(), e.y());
		if (row >= 0) {
			go(row);
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (hit(mx, my, px + 5, gy, SIDE_W, gh)) sideScroll = Math.max(0, Math.min(sideMax(), sideScroll - (float) sy * pitch * 2));
		else scroll -= (float) sy * PITCH * 2;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) {
			onClose();
			return true;
		}
		if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
			refresh(); // typed and Enter in the same frame
			go(marked);
			return true;
		}
		if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
			mark(marked + (k == InputConstants.KEY_DOWN ? 1 : -1));
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE) {
			if (!query.isEmpty()) {
				query = e.hasControlDown() ? "" : query.substring(0, query.length() - 1);
				changed();
			}
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter()) return false;
		if (query.length() < 40) {
			query += e.codepointAsString();
			changed();
		}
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
