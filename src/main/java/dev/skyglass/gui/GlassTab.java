package dev.skyglass.gui;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

/**
 * The tab list as frosted glass: one framed panel with a rounded card per column (all the same height, each as wide as its own
 * content), the column titles centred with a fine line under them, player heads only in the player list, a glass capsule as header
 * and footer; the whole thing fades in when the key is pressed. Vanilla's own renderer is skipped while this is on.
 */
public final class GlassTab {
	private GlassTab() {
	}

	/** What the vanilla overlay offers (its members are private); implemented by the mixin. */
	public interface Access {
		List<PlayerInfo> skyglass$infos();

		Component skyglass$name(PlayerInfo info);

		/** Vanilla's ping bars: drawn at {@code x + width - 11}. */
		void skyglass$ping(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info);
	}

	private static long openAt;

	public static void opened() {
		openAt = System.currentTimeMillis();
	}

	private static boolean heading(Component c) {
		boolean[] r = {false};
		boolean[] seen = {false};
		c.visit((style, text) -> {
			if (!seen[0] && !text.isBlank()) {
				seen[0] = true;
				r[0] = style.isBold();
			}
			return Optional.empty();
		}, Style.EMPTY);
		return r[0];
	}

	/** The line without its leading spaces (SkyBlock indents its widget lines and pads its titles; here every line starts flush at the card's edge). */
	private static FormattedCharSequence trimLead(FormattedCharSequence s) {
		return sink -> {
			boolean[] lead = {true};
			return s.accept((idx, style, cp) -> {
				if (lead[0] && (cp == ' ' || cp == 0xA0)) return true;
				lead[0] = false;
				return sink.accept(idx, style, cp);
			});
		};
	}

	private static boolean isMore(String plain) {
		String low = plain.strip().toLowerCase(Locale.ROOT);
		return low.matches("and \\d+ other players.*") || low.matches("\\+\\s*\\d+ players");
	}

	/**
	 * Whether these are SkyBlock's own 80 lines without a "Players" list (28.12.2026: in a dungeon the first column is the "Party"): four columns of twenty, the first
	 * and at least one more under a title. What the server lists after them are the bodies of its mobs and the players once more.
	 */
	static boolean widgets(List<Component> names) {
		if (names.size() < 80 || !columnTitle(names.get(0))) return false;
		return columnTitle(names.get(20)) || columnTitle(names.get(40)) || columnTitle(names.get(60));
	}

	private static boolean columnTitle(Component c) {
		String plain = c.getString();
		return !plain.isBlank() && !plain.contains(":") && heading(c);
	}

	/** A line of the party in a dungeon: "[212] Name (Mage XXX)". */
	static boolean member(String plain) {
		return LEVEL_PREFIX.matcher(plain.strip()).find();
	}

	private static int rowsFor(int n) {
		if (n > 80) return 20; // SkyBlock sends up to 100 lines: five columns of twenty
		int rows = n;
		int cols = 1;
		while (rows > 20) {
			cols++;
			rows = (n + cols - 1) / cols;
		}
		return Math.max(rows, 1);
	}

	/**
	 * The player list on SkyBlock: no player twice, and only one column of them. What does not fit (or what the server counts as "and 5 other
	 * players...") becomes a single "+N players" line at the bottom of that column; the lines it frees stay empty and are not drawn.
	 */
	private static void tidyPlayers(List<PlayerInfo> infos, List<Component> names) {
		int n = infos.size();
		int rows = rowsFor(n);
		int playersAt = -1;
		for (int i = 0; i < n && playersAt < 0; i++) {
			String plain = names.get(i).getString();
			if (!plain.isBlank() && heading(names.get(i)) && !plain.contains(":") && plain.strip().toLowerCase(Locale.ROOT).startsWith("players")) playersAt = i;
		}
		if (playersAt < 0) return;
		int last = Math.min(n - 1, (playersAt / rows) * rows + rows - 1); // the last row of the column that holds the title
		List<Integer> keep = new ArrayList<>();
		java.util.Set<String> seen = new java.util.HashSet<>();
		int extra = 0;
		int end = playersAt;
		for (int i = playersAt + 1; i < n; i++) {
			Component c = names.get(i);
			String plain = c.getString();
			if (plain.isBlank()) break;
			if (i % rows == 0 && heading(c) && !plain.contains(":")) {
				// the next column: when it is "Players" again the list simply goes on there - it is folded into the first one
				if (!plain.strip().toLowerCase(Locale.ROOT).startsWith("players")) break;
				end = i;
				continue;
			}
			end = i;
			if (isMore(plain)) {
				java.util.regex.Matcher m = dev.skyglass.util.Rx.p("\\d+").matcher(plain);
				if (m.find()) extra += Integer.parseInt(m.group());
				continue;
			}
			if (seen.add(plain.strip().toLowerCase(Locale.ROOT))) keep.add(i);
		}
		// the title says how many there are ("Players (23)"): what is not listed is "+N players"
		java.util.regex.Matcher tm = dev.skyglass.util.Rx.p("\\((\\d+)\\)").matcher(names.get(playersAt).getString());
		if (tm.find()) extra = Math.max(extra, Integer.parseInt(tm.group(1)) - keep.size());
		int cap = last - playersAt;
		int shown = keep.size();
		boolean plus = extra > 0;
		if (shown + (plus ? 1 : 0) > cap) {
			plus = true;
			int fit = Math.max(0, cap - 1);
			extra += shown - fit;
			shown = fit;
		}
		List<PlayerInfo> ni = new ArrayList<>();
		List<Component> nn = new ArrayList<>();
		for (int q = 0; q < shown; q++) {
			ni.add(infos.get(keep.get(q)));
			nn.add(names.get(keep.get(q)));
		}
		if (plus) {
			ni.add(null);
			nn.add(Component.literal("+" + extra + " players").withStyle(net.minecraft.ChatFormatting.GRAY));
		}
		int slot = playersAt + 1;
		for (int q = 0; q < ni.size() && slot <= end; q++, slot++) {
			infos.set(slot, ni.get(q));
			names.set(slot, nn.get(q));
		}
		for (; slot <= end; slot++) {
			infos.set(slot, null);
			names.set(slot, Component.literal(" "));
		}
		// a later column that is headed "Players" again (Hypixel starts one even when the list fits into the first): its title goes,
		// and so does whatever stands under it - those are the same players
		for (int col = (playersAt / rows + 1) * rows; col < Math.min(n, 80); col += rows) {
			String head = names.get(col).getString();
			if (!heading(names.get(col)) || head.contains(":") || !head.strip().toLowerCase(Locale.ROOT).startsWith("players")) continue;
			for (int i = col; i < Math.min(n, col + rows); i++) {
				infos.set(i, null);
				names.set(i, Component.literal(" "));
			}
		}
		dropRealPlayers(infos, names, Math.max(80, end + 1), nn);
	}

	private static final java.util.regex.Pattern LEVEL_PREFIX = java.util.regex.Pattern.compile("^\\[\\d{1,4}\\]\\s*\\S");

	/**
	 * SkyBlock sends the real players after its 80 widget lines (vanilla never shows them). They are the same people as the "Players" widget
	 * lists, so they are not drawn a second time: the lines of the list itself, anyone whose name is in them, and lines of the form "[level] name".
	 */
	private static void dropRealPlayers(List<PlayerInfo> infos, List<Component> names, int from, List<Component> listed) {
		java.util.Set<String> known = new java.util.HashSet<>();
		for (Component c : listed) known.add(c.getString().strip().toLowerCase(Locale.ROOT));
		for (int i = from; i < infos.size(); i++) {
			PlayerInfo pi = infos.get(i);
			if (pi == null) continue;
			Component c = names.get(i);
			String plain = c.getString();
			if (plain.isBlank() || heading(c)) continue;
			String low = plain.strip().toLowerCase(Locale.ROOT);
			String prof = pi.getProfile().name();
			boolean named = prof != null && prof.length() >= 3 && low.contains(prof.toLowerCase(Locale.ROOT)) && !low.contains(":");
			if (known.contains(low) || named || LEVEL_PREFIX.matcher(plain.strip()).find()) {
				infos.set(i, null);
				names.set(i, Component.literal(" "));
			}
		}
	}

	private record Cp(Style style, int cp) {
	}

	private static List<Cp> cps(FormattedCharSequence s) {
		List<Cp> l = new ArrayList<>();
		s.accept((i, st, cp) -> {
			if (!Theme.classic() && st.getColor() != null) {
				int rgb = st.getColor().getValue();
				int readable = dev.skyglass.ui.Bands.readable(rgb);
				if (readable != rgb) st = st.withColor(Glass.lighten(readable, 0.22f));
			}
			l.add(new Cp(st, cp));
			return true;
		});
		return l;
	}

	private static FormattedCharSequence of(List<Cp> l) {
		return sink -> {
			for (int i = 0; i < l.size(); i++) if (!sink.accept(i, l.get(i).style(), l.get(i).cp())) return false;
			return true;
		};
	}

	/** The tab list at its size setting: drawn in a scaled coordinate system so that everything (text, heads, lines) shrinks together. */
	public static void render(GuiGraphicsExtractor g, int width, Minecraft mc, Access acc, Component header, Component footer, Scoreboard sb, Objective obj) {
		float s = Math.max(0.5f, Math.min(1.2f, GlassConfig.get().tabScale));
		if (Math.abs(s - 1f) < 0.01f) {
			renderAt(g, width, 0, mc, acc, header, footer, sb, obj);
			return;
		}
		g.pose().pushMatrix();
		try {
			g.pose().scale(s, s);
			renderAt(g, Math.round(width / s), Math.round(dev.skyglass.gui.BossBars.height() / s), mc, acc, header, footer, sb, obj);
		} finally {
			g.pose().popMatrix();
		}
	}

	private static void renderAt(GuiGraphicsExtractor g, int width, int top, Minecraft mc, Access acc, Component header, Component footer, Scoreboard sb, Objective obj) {
		renderAt(g, width, top, mc.font, mc.level, mc.isLocalServer() || (mc.getConnection() != null && mc.getConnection().onlineMode()), acc, header, footer, sb, obj);
	}

	static void renderAt(GuiGraphicsExtractor g, int width, int top, Font font, ClientLevel level, boolean online, Access acc, Component header, Component footer, Scoreboard sb, Objective obj) {
		int before = Theme.classic() ? Letters.beginGame() : Letters.beginCard();
		try {
			columns(g, width, top, font, level, online, acc, header, footer, sb, obj);
		} finally {
			Letters.end(before);
		}
	}

	private static void columns(GuiGraphicsExtractor g, int width, int top, Font font, ClientLevel level, boolean online, Access acc, Component header, Component footer, Scoreboard sb, Objective obj) {
		GlassConfig cfg = GlassConfig.get();
		List<PlayerInfo> infos = new ArrayList<>(acc.skyglass$infos());
		List<Component> names = new ArrayList<>(infos.size());
		for (PlayerInfo pi : infos) names.add(acc.skyglass$name(pi));
		tidyPlayers(infos, names);
		boolean players = names.stream().anyMatch(c -> columnTitle(c) && c.getString().strip().toLowerCase(Locale.ROOT).startsWith("players"));
		boolean party = !players && widgets(names);
		if (party && infos.size() > 80) {
			infos.subList(80, infos.size()).clear();
			names.subList(80, names.size()).clear();
		}
		int n = infos.size();
		float open = Anim.easeOut((System.currentTimeMillis() - openAt) / 180f);

		boolean faces = cfg.tabFaces && online;
		FormattedCharSequence[] seq = new FormattedCharSequence[n];
		int[] tw = new int[n];
		List<Component> scores = new ArrayList<>(n);
		boolean[] title = new boolean[n];
		boolean[] blank = new boolean[n];
		boolean[] hasPing = new boolean[n];
		boolean[] more = new boolean[n]; // "and 5 other players...": no head
		String[] plains = new String[n];
		int playersAt = -1;
		int scoreW = 0;
		for (int i = 0; i < n; i++) {
			PlayerInfo info = infos.get(i); // null for the line this renderer wrote itself ("+3 players")
			Component name = names.get(i);
			String plain = name.getString();
			plains[i] = plain;
			blank[i] = plain.isBlank(); // SkyBlock pads its columns with empty lines: no head, no ping for them
			title[i] = !blank[i] && heading(name) && !plain.contains(":"); // "Players (23)", "Info", "Upgrades": the column titles
			if (title[i] && playersAt < 0 && plain.strip().toLowerCase(Locale.ROOT).startsWith("players")) playersAt = i;
			more[i] = isMore(plain);
			// a SkyGlass user: the diamond of the role before the name, the name in its look (roles/Badges; kept per row)
			Component badged = info == null || blank[i] || title[i] || more[i] ? null : dev.skyglass.roles.Badges.tabRow(info.getProfile().id(), info.getProfile().name(), name);
			seq[i] = title[i] && !Theme.classic() ? Component.literal(plain.strip()).getVisualOrderText() : trimLead((badged != null ? badged : name).getVisualOrderText());
			tw[i] = font.width(seq[i]);
			hasPing[i] = cfg.tabPing && info != null && info.getLatency() > 0 && !blank[i] && (!party || member(plain));
			Component sc = null;
			if (obj != null && sb != null && info != null) {
				ReadOnlyScoreInfo si = sb.getPlayerScoreInfo(ScoreHolder.fromGameProfile(info.getProfile()), obj);
				if (si != null) {
					sc = si.formatValue(obj.numberFormatOrDefault(StyledFormat.PLAYER_LIST_DEFAULT));
					scoreW = Math.max(scoreW, font.width(sc));
				}
			}
			scores.add(sc);
		}

		int rows = n;
		int cols = 1;
		if (n > 80) {
			rows = 20; // SkyBlock sends up to 100 lines: five columns of twenty
			cols = (n + 19) / 20;
		} else {
			while (rows > 20) {
				cols++;
				rows = (n + cols - 1) / cols;
			}
		}
		rows = Math.max(rows, 1);

		// heads only where there are players: on SkyBlock that is the "Players" list; widget lines have none. Anywhere else every line has one.
		boolean[] face = new boolean[n];
		if (faces) {
			if (party) {
				for (int i = 0; i < n; i++) face[i] = member(plains[i]);
			} else if (playersAt < 0) {
				for (int i = 0; i < n; i++) face[i] = !blank[i] && !more[i];
			} else {
				for (int i = playersAt + 1; i < n; i++) {
					if (blank[i] || (i % rows == 0 && title[i])) break;
					face[i] = !more[i];
				}
			}
		}

		// "Key: value" widget lines: the key on the left, the value flush right, so the numbers of a column line up (not for player rows)
		FormattedCharSequence[] keySeq = new FormattedCharSequence[n];
		FormattedCharSequence[] valSeq = new FormattedCharSequence[n];
		int[] kw = new int[n];
		int[] vw = new int[n];
		for (int i = 0; i < n; i++) {
			if (blank[i] || title[i] || face[i] || more[i] || hasPing[i] || scores.get(i) != null) continue;
			List<Cp> all = cps(seq[i]);
			int k = -1;
			for (int q = 1; q < all.size() - 1; q++) if (all.get(q).cp() == ':') {
				k = q;
				break;
			}
			if (k < 0) continue;
			List<Cp> val = new ArrayList<>(all.subList(k + 1, all.size()));
			while (!val.isEmpty() && (val.get(0).cp() == ' ' || val.get(0).cp() == 0xA0)) val.remove(0);
			if (val.isEmpty()) continue;
			keySeq[i] = of(new ArrayList<>(all.subList(0, k + 1)));
			valSeq[i] = of(val);
			kw[i] = font.width(keySeq[i]);
			vw[i] = font.width(valSeq[i]);
			tw[i] = kw[i] + 9 + vw[i];
		}

		// columns: {first index, rows used up to the last filled line}; SkyBlock pads its columns with empty lines, empty columns are skipped
		List<int[]> colSpans = new ArrayList<>();
		int usedRows = 0;
		for (int c = 0; c < cols; c++) {
			int i0 = c * rows;
			// SkyBlock's own tab list is 80 lines (four columns). What the server lists after them are players - real ones (dropped above)
			// and fake ones (NPCs and mobs with a player's body have an entry too, e.g. "Ent"): they made a stray extra column (1.56.7).
			// A fifth column only counts when it starts with a column title like SkyBlock's own.
			if (playersAt >= 0 && i0 >= 80 && !title[i0]) continue;
			int last = -1;
			for (int i = i0; i < Math.min(n, i0 + rows); i++) if (!blank[i]) last = i;
			if (last >= 0) {
				colSpans.add(new int[] {i0, last - i0 + 1});
				usedRows = Math.max(usedRows, last - i0 + 1);
			}
		}
		if (colSpans.isEmpty()) return;
		int vis = colSpans.size();

		final int rowH = Theme.classic() || usedRows > 14 ? 10 : 12;
		final int gap = Theme.classic() ? 4 : 6;
		final int pad = Theme.classic() ? 5 : 0;
		final int side = Theme.classic() ? 6 : 8;
		final int faceW = 11;
		final int pingW = 14;
		int scoreBlock = scoreW > 0 ? scoreW + 6 : 0;

		// every column is as wide as its own widest line (times the width setting), like the cards of SkyBlock's own tab list
		int[] colW = new int[vis];
		int sum = 0;
		for (int ci = 0; ci < vis; ci++) {
			int[] span = colSpans.get(ci);
			int cw = 0;
			for (int r = 0; r < span[1]; r++) {
				int i = span[0] + r;
				if (blank[i]) continue;
				int rw = tw[i] + (face[i] ? faceW : 0) + (hasPing[i] ? pingW : 0) + (scores.get(i) != null ? scoreBlock : 0);
				if (title[i]) rw += 16;
				cw = Math.max(cw, rw);
			}
			colW[ci] = Math.max(70, Math.round((cw + side * 2) * cfg.tabWidth));
			sum += colW[ci];
		}
		int avail = width - 16 - pad * 2 - (vis - 1) * gap;
		if (sum > avail) {
			float f = avail / (float) sum;
			sum = 0;
			for (int ci = 0; ci < vis; ci++) {
				colW[ci] = Math.max(40, Math.round(colW[ci] * f));
				sum += colW[ci];
			}
		}
		int[] colRgb = new int[vis];
		for (int ci = 0; ci < vis; ci++) {
			int i0 = colSpans.get(ci)[0];
			colRgb[ci] = title[i0] ? dev.skyglass.board.BoardTheme.color(plains[i0]) : cfg.accent;
		}
		dev.skyglass.board.BoardTheme.spread(colRgb);
		int bodyW = sum + (vis - 1) * gap;
		boolean headed = false; // a title keeps a little distance to its first line: the line under it touched the letters
		for (int[] span : colSpans) headed |= title[span[0]];
		final int under = headed ? (Theme.classic() ? 3 : 6) : 0;
		int colH = usedRows * rowH + 8 + under;
		int outerW = bodyW + pad * 2;
		int outerH = colH + pad * 2;

		int textMax = Math.max(outerW, 220);
		List<FormattedCharSequence> hl = header == null ? List.of() : font.split(header, textMax);
		List<FormattedCharSequence> fl = footer == null || !cfg.tabFooter ? List.of() : font.split(footer, textMax);

		int rr = cfg.cornerRadius + 4;
		int a = Math.round(255 * dev.skyglass.gui.Theme.dense(Math.min(0.9f, 0.20f + dev.skyglass.gui.Theme.opacity() * 0.75f)) * open);
		int white = Glass.mulAlpha(0xFFFFFFFF, open);
		int ox = (width - outerW) / 2;
		int y = 8 + top - Math.round((1f - open) * 8f);

		// header: a glass capsule
		if (!hl.isEmpty()) {
			int hw = 0;
			for (FormattedCharSequence s : hl) hw = Math.max(hw, font.width(s));
			int hh = hl.size() * rowH + 8;
			int hwid = hw + 30;
			capsule(g, cfg, (width - hwid) / 2, y, hwid, hh, Math.min(rr, hh / 2), a, open);
			int ty = y + 5;
			for (FormattedCharSequence s : hl) {
				g.text(font, s, width / 2 - font.width(s) / 2, ty, white, true);
				ty += rowH;
			}
			y += hh + gap + 1;
		}

		// A single glass layer per column. Only Classic has an outer frame.
		if (Theme.classic()) capsule(g, cfg, ox, y, outerW, outerH, Math.min(rr + 2, outerH / 2), a, open);
		int cx = ox + pad;
		int cy = y + pad;
		int cr = Math.max(3, cfg.cornerRadius - 1);
		for (int ci = 0; ci < vis; ci++) {
			int[] span = colSpans.get(ci);
			int w = colW[ci];
			int rgb = colRgb[ci];
			GlassKit.pane(g, cx, cy, w, colH, cr, open, rgb);
			for (int r = 0; r < span[1]; r++) {
				int i = span[0] + r;
				if (blank[i]) continue;
				int ey = cy + 4 + r * rowH + (r > 0 ? under : 0);
				PlayerInfo info = infos.get(i);
				int tx = cx + side;
				int right = cx + w - side;
				if (title[i] && !Theme.classic()) {
					int hue = dev.skyglass.ui.Bands.bandName(rgb);
					boolean clip = tw[i] > right - tx;
					if (clip) g.enableScissor(tx, ey - 1, right, ey + rowH);
					g.text(font, seq[i], tx, ey + (r == 0 ? 2 : 0), dev.skyglass.ui.Bands.col(hue, open), Theme.classic());
					if (clip) g.disableScissor();
					continue;
				}
				if (title[i] && r == 0) {
					// the column title, centred, with a fine accent line under it
					int x1 = cx + (w - tw[i]) / 2;
					g.fill(cx + 8, ey + 9, cx + w - 8, ey + 10, Glass.mulAlpha(Glass.argb(0x88, rgb), open));
					boolean clip = tw[i] > right - tx;
					if (clip) g.enableScissor(tx, ey - 1, right, ey + rowH);
					g.text(font, seq[i], clip ? tx : x1, ey, dev.skyglass.ui.Bands.col(dev.skyglass.ui.Bands.bandName(rgb), open), Theme.classic());
					if (clip) g.disableScissor();
					continue;
				}
				if (face[i]) {
					Player p = level == null ? null : level.getPlayerByUUID(info.getProfile().id());
					boolean flip = p != null && AvatarRenderer.isPlayerUpsideDown(p);
					Glass.round(g, tx - 1, ey - 1, 10, 10, 2, Glass.mulAlpha(0x40000000, open)); // a soft backing, so heads sit in the glass
					PlayerFaceExtractor.extractRenderState(g, info.getSkin().body().texturePath(), tx, ey, 8, info.showHat(), flip, white);
					tx += faceW;
				}
				if (hasPing[i]) {
					acc.skyglass$ping(g, w - side + 1, cx, ey, info);
					right -= pingW;
				}
				Component sc = scores.get(i);
				if (sc != null) {
					g.text(font, sc, right - font.width(sc), ey, white, Theme.classic());
					right -= scoreBlock;
				}
				if (keySeq[i] != null && kw[i] + 8 + vw[i] <= right - tx) {
					g.text(font, keySeq[i], tx, ey, Glass.mulAlpha(0xFFFFFFFF, open * (Theme.classic() ? 0.78f : 0.94f)), Theme.classic());
					g.text(font, valSeq[i], right - vw[i], ey, white, Theme.classic());
					continue;
				}
				boolean clip = tw[i] > right - tx;
				if (clip) g.enableScissor(tx, ey - 1, right, ey + rowH);
				g.text(font, seq[i], tx, ey, white, Theme.classic());
				if (clip) g.disableScissor();
				// a heading in the middle of a column: a fine line runs on to the card's edge, like the section lines of the scoreboard
				if (title[i] && tx + tw[i] + 10 < right) g.fill(tx + tw[i] + 5, ey + 4, right, ey + 5, Glass.mulAlpha(Glass.argb(0x66, rgb), open));
			}
			cx += w + gap;
		}
		y += outerH + gap + 1;

		// footer: a glass capsule too
		if (!fl.isEmpty()) {
			int fw0 = 0;
			for (FormattedCharSequence s : fl) fw0 = Math.max(fw0, font.width(s));
			int fh = fl.size() * rowH + 8;
			int fw = fw0 + 30;
			capsule(g, cfg, (width - fw) / 2, y, fw, fh, Math.min(rr, fh / 2), a, open);
			int ty = y + 5;
			for (FormattedCharSequence s : fl) {
				g.text(font, s, width / 2 - font.width(s) / 2, ty, white, true);
				ty += rowH;
			}
		}
	}

	/** One rounded frosted-glass card: soft shadow, light-to-tint body, sheen on top, a clear rim and a bright specular edge. */
	private static void capsule(GuiGraphicsExtractor g, GlassConfig cfg, int x, int y, int w, int h, int r, int a, float open) {
		GlassKit.pane(g, x, y, w, h, r, open);
	}

}
