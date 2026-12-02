package dev.skyglass.ai;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Symbols;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/**
 * The SkyGlass AI window (AI 3, 30.11.2026): ask anything about SkyBlock; Claude answers through the SkyGlass service, looks things
 * up (wiki, prices, the profile, SkyForge, SkyAttribute, the web) and names its sources. Left: new chat, search, projects (folders
 * that hold chats of all three mods) and the chats - SkyGlass's own and, read only, those of SkyAttribute and SkyForge. Right: the
 * talk as bubbles, a screenshot can go with a question, the sources under an answer open in the browser. Since AI 14 an answer is
 * drawn as it was written ({@link Markdown}, {@link MdLayout}): headings, lists, tables, bold, code - a code block can be copied, a
 * route block loaded as waypoints ({@code nav.Route}), and what SkyForge or SkyAttribute proposed is applied with a button. One
 * question at a time; the first time the window asks whether questions may go out. Drawn like the settings: shapes in one batch per
 * area, text after it, pictures from one texture each; an answer is laid out once and only drawn afterwards.
 */
public final class AiScreen extends Screen {
	private static final int H_NEW = 1, H_SEARCH = 2, H_NEW_PROJECT = 3, H_PROJECT = 4, H_CHAT = 5, H_PROJECT_BTN = 6, H_RENAME = 7, H_DELETE = 8,
			H_MENU = 9, H_INPUT = 10, H_SEND = 11, H_ATTACH = 12, H_DROP_PIC = 13, H_SOURCE = 14, H_SUGGEST = 15, H_ALLOW = 16, H_TOOL = 17, H_EDIT = 18,
			H_PROJECT_DEL = 19, H_TODOS = 20, H_COPY = 21, H_ROUTE = 22, H_LINK = 23, H_APPLY = 24, H_ROUTE_SAVE = 25;
	private static final int SIDE = 136, ROW = 18, HEAD = 28, BAR = 22, PAD = 10, WIN_W = 720, WIN_H = 480;
	private static final String[] SUGGEST = {"What should I do next on my profile?", "Give me a ruby route for the Crystal Hollows",
			"Plan a Divan's Drill with SkyForge", "Find a texture pack for SkyBlock"};
	private static final String CONSENT = "Your questions go to the SkyGlass service and to Claude (Anthropic) with the chat so far, an attached "
			+ "screenshot, and what SkyGlass sees of your game: island, Ironman, game language, your scoreboard and your own tab-list widgets (purse, skills, "
			+ "stats, pet, commissions ...), your armour and held item, your todos, your SkyAttribute and SkyForge goals, and your Minecraft name and profile "
			+ "name so your profile can be read (switch that off in Settings > AI Tools). To answer, the service looks things up: the SkyBlock wiki, Coflnet "
			+ "(prices), Modrinth, Hypixel's API and the web - and Claude may ask SkyForge, SkyAttribute and your item counts in this mod. Nothing is stored there. "
			+ "Voice for the Agent Pet is a separate switch: only while you hold its key, the recording goes to the SkyGlass service and comes back as text.";

	private enum Focus {
		INPUT, SEARCH, EDIT
	}

	/** What the small field in the header is for. */
	private enum Edit {
		NONE, RENAME, NEW_PROJECT, RENAME_PROJECT
	}

	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	private String input = "", search = "", edit = "";
	private Focus focus = Focus.INPUT;
	private Edit editing = Edit.NONE;
	private String project = "";
	/** The open chat: a SkyGlass chat (maybe new, not saved yet) or one of the other mods (read only). */
	private ChatLog chat;
	private AiChats.Item item;
	private AiImages.Attached picture;
	private String flash = "";
	private long flashAt;
	private boolean menu, deleteAsked, projectDeleteAsked;
	private float sideScroll, msgScroll, msgMax;
	// the laid-out talk (built again when the chat, its size or the width changes)
	private final List<Block> blocks = new ArrayList<>();
	/** "" = lay out again; with it what the layout was made for (compared without building a text every frame). */
	private String laidFor = "";
	private ChatLog laidChat;
	private int laidCount, laidW, laidAccent;
	private boolean laidWaiting;
	private int contentH, viewH;
	/** A new answer arrived: scroll to where it begins. */
	private boolean jump;

	/**
	 * One bubble: where it sits (from the top of the talk), its words laid out ({@code laid}) and ready to draw ({@code rows}, one per
	 * line), the head of each code block, picture, sources, todos, what a planner proposed, what was looked up, and the text "Copy" takes.
	 */
	private record Block(int x, int y, int w, int h, boolean user, boolean error, MdLayout.Laid laid, List<FormattedCharSequence> rows, List<String> codeLabels,
			Path image, AiImages.Thumb thumb, List<ChatLog.Source> sources, List<String> sourceLabels, boolean waiting, List<AiTodos.Proposed> todos, String todoKey,
			List<ClientTools.Proposal> proposals, String used, String copy) {
	}

	public AiScreen(Screen parent) {
		super(Component.literal("SkyGlass AI"));
		this.parent = parent;
		AiChats.reload();
		AiCloud.refreshLeft();
		ChatLog waiting = AiChats.waitingFor();
		if (waiting != null) open(new AiChats.Item(waiting, AiChats.MOD, true));
		else newChat();
	}

	// ================================================================================================ state

	private void newChat() {
		chat = AiChats.start();
		item = new AiChats.Item(chat, AiChats.MOD, true);
		picture = null;
		menu = deleteAsked = false;
		editing = Edit.NONE;
		focus = Focus.INPUT;
		msgScroll = 0;
		laidFor = "";
	}

	private void open(AiChats.Item i) {
		item = i;
		chat = i.log();
		picture = null;
		menu = deleteAsked = false;
		editing = Edit.NONE;
		focus = i.own() ? Focus.INPUT : focus;
		msgScroll = 0;
		laidFor = "";
	}

	private boolean saved() {
		return chat != null && !chat.isEmpty();
	}

	private void say(String s) {
		flash = s;
		flashAt = System.currentTimeMillis();
	}

	// ================================================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (GlassConfig.get().blur) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		hits.clear();
		if (AiChats.poll()) {
			laidFor = "";
			msgScroll = 0;
			jump = true;
		}
		int ww = Math.min(WIN_W, width - 24), wh = Math.min(WIN_H, height - 24), wx = (width - ww) / 2, wy = (height - wh) / 2;
		Glass.panel(g, wx, wy, ww, wh, Ui.R_WINDOW);
		sidebar(g, mx, my, wx, wy, wh);
		main(g, mx, my, wx + SIDE, wy, ww - SIDE, wh);
		if (menu) projectMenu(g, mx, my, wx + ww - PAD - 160, wy + HEAD - 2);
	}

	// ------------------------------------------------------------------------------------------------ sidebar

	private void sidebar(GuiGraphicsExtractor g, int mx, int my, int x, int y, int h) {
		boolean caret = (System.currentTimeMillis() / 530) % 2 == 0;
		Glass.begin();
		try {
			Glass.rect(g, x + SIDE - 1, y + 8, x + SIDE, y + h - 8, Ui.SEPARATOR);
			texts.add("SkyGlass AI", x + PAD, y + 11, Ui.LABEL);
			int nx = x + SIDE - PAD - 16;
			Glass.round(g, nx, y + 7, 16, 16, 5, Glass.lerp(Ui.CONTROL, Ui.CONTROL_HOT, motion.fade("new", in(mx, my, nx, y + 7, 16, 16), 10f)));
			Symbols.draw(g, Symbols.PLUS, nx + 5, y + 12, Ui.LABEL);
			hits.add(nx, y + 7, 16, 16, H_NEW, 0, null);
			int clear = Controls.search(g, font, texts, x + PAD - 2, y + 30, SIDE - 2 * PAD + 4, 16, search, "Search chats", focus == Focus.SEARCH, caret,
					motion.fade("search", in(mx, my, x + PAD - 2, y + 30, SIDE - 2 * PAD + 4, 16), 10f));
			hits.add(x + PAD - 2, y + 30, SIDE - 2 * PAD + 4, 16, H_SEARCH, clear, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);

		// the list: projects, then chats
		int top = y + 52, bottom = y + h - (AiTools.all().isEmpty() ? 8 : 30);
		List<String> names = AiChats.projects().names();
		List<AiChats.Item> shown = AiChats.shown(project, search);
		int rows = 2 + names.size() + 1 + Math.max(1, shown.size());
		float max = Math.max(0, rows * ROW + 8 - (bottom - top));
		sideScroll = Math.max(0, Math.min(sideScroll, max));
		g.enableScissor(x, top, x + SIDE - 1, bottom);
		try {
			Glass.begin();
			int ry = top - Math.round(sideScroll);
			try {
				ry = header(g, mx, my, x, ry, "PROJECTS", H_NEW_PROJECT, top, bottom);
				ry = row(g, mx, my, x, ry, "All chats", project.isEmpty(), H_PROJECT, -1, top, bottom, 0);
				for (int i = 0; i < names.size(); i++) ry = row(g, mx, my, x, ry, names.get(i), names.get(i).equals(project), H_PROJECT, i, top, bottom, 0);
				ry = header(g, mx, my, x, ry, project.isEmpty() ? "CHATS" : project.toUpperCase(java.util.Locale.ROOT), 0, top, bottom);
				if (shown.isEmpty()) texts.add(search.isEmpty() ? "No chats yet" : "Nothing found", x + PAD, ry + 5, Ui.TERTIARY);
				for (int i = 0; i < shown.size(); i++) {
					AiChats.Item it = shown.get(i);
					boolean sel = chat != null && it.mod().equals(item.mod()) && it.log().id().equals(chat.id());
					int tag = it.own() ? 0 : it.mod().equals("skyforge") ? Ui.ORANGE : Ui.PURPLE;
					String title = it.log().title().isEmpty() ? "Untitled" : it.log().title();
					ry = row(g, mx, my, x, ry, title, sel, H_CHAT, i, top, bottom, tag);
				}
			} finally {
				Glass.end(g);
			}
			texts.flush(g, font);
		} finally {
			g.disableScissor();
		}

		// the other tools: open their dashboards
		List<AiTools.Tool> tools = AiTools.all();
		if (!tools.isEmpty()) {
			int bw = (SIDE - 2 * PAD - 4 * (tools.size() - 1)) / tools.size(), bx = x + PAD, by = y + h - 24;
			Glass.begin();
			try {
				for (int i = 0; i < tools.size(); i++) {
					String n = tools.get(i).name();
					Controls.button(g, font, texts, bx, by, bw, 16, Texts.fit(font, n, bw - 6), Controls.Style.TINTED, motion.fade("tool" + i, in(mx, my, bx, by, bw, 16), 10f), 1f);
					hits.add(bx, by, bw, 16, H_TOOL, i, null);
					bx += bw + 4;
				}
			} finally {
				Glass.end(g);
			}
			texts.flush(g, font);
		}
	}

	private int header(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, int plusKind, int top, int bottom) {
		texts.add(Texts.fit(font, label, SIDE - 2 * PAD - 14), x + PAD, y + 7, Ui.TERTIARY);
		if (plusKind != 0) {
			int px = x + SIDE - PAD - 9;
			Symbols.draw(g, Symbols.PLUS, px, y + 7, in(mx, my, px - 3, y + 3, 11, 13) ? Ui.LABEL : Ui.SECONDARY);
			if (y + 3 >= top && y + 16 <= bottom) hits.add(px - 3, y + 3, 11, 13, plusKind, 0, null);
		}
		return y + ROW;
	}

	private int row(GuiGraphicsExtractor g, int mx, int my, int x, int y, String label, boolean selected, int kind, int index, int top, int bottom, int tag) {
		int rx = x + 4, rw = SIDE - 9;
		boolean hover = in(mx, my, rx, y, rw, ROW - 1) && my >= top && my < bottom;
		if (selected) Glass.round(g, rx, y, rw, ROW - 1, Ui.R_HOVER, Ui.argb(0x48, Ui.accent()));
		else if (hover) Glass.round(g, rx, y, rw, ROW - 1, Ui.R_HOVER, Ui.HOVER);
		int tx = x + PAD;
		if (tag != 0) {
			Glass.round(g, tx, y + 7, 4, 4, 2, Ui.argb(0xFF, tag));
			tx += 8;
		}
		texts.add(Texts.fit(font, label, x + SIDE - PAD - tx), tx, y + 5, selected ? Ui.LABEL : Ui.SECONDARY);
		if (y + ROW > top && y < bottom) hits.add(rx, Math.max(y, top), rw, Math.min(y + ROW - 1, bottom) - Math.max(y, top), kind, index, null);
		return y + ROW;
	}

	// ------------------------------------------------------------------------------------------------ the chat

	private void main(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		boolean caret = (System.currentTimeMillis() / 530) % 2 == 0;
		boolean own = item.own();
		boolean consent = own && !GlassConfig.get().aiConsent && AiCloud.available();
		// header: the title (or a field), the buttons
		Glass.begin();
		try {
			int bx = x + w - PAD;
			if (editing != Edit.NONE) {
				int fw = w - 2 * PAD;
				String ph = editing == Edit.RENAME ? "Name of this chat" : editing == Edit.NEW_PROJECT ? "Name of the new project" : "New name of the project";
				field(g, x + PAD, y + 6, fw, 16, edit, ph, focus == Focus.EDIT && caret, H_EDIT);
			} else {
				if (saved()) {
					if (own) {
						bx = button(g, mx, my, bx, y + 6, deleteAsked ? "Delete?" : "Delete", deleteAsked ? Controls.Style.DESTRUCTIVE : Controls.Style.GRAY, H_DELETE, "del");
						bx = button(g, mx, my, bx, y + 6, "Rename", Controls.Style.GRAY, H_RENAME, "ren");
					}
					String p = AiChats.projects().of(chat);
					bx = button(g, mx, my, bx, y + 6, p.isEmpty() ? "Project" : p, Controls.Style.GRAY, H_PROJECT_BTN, "proj");
				}
				if (!project.isEmpty() && !saved()) {
					bx = button(g, mx, my, bx, y + 6, projectDeleteAsked ? "Remove project?" : "Remove project", projectDeleteAsked ? Controls.Style.DESTRUCTIVE : Controls.Style.GRAY, H_PROJECT_DEL, "pdel");
					bx = button(g, mx, my, bx, y + 6, "Rename project", Controls.Style.GRAY, H_RENAME, "pren");
				}
				String title = saved() ? (chat.title().isEmpty() ? "Untitled" : chat.title()) : project.isEmpty() ? "New chat" : "New chat in " + project;
				String from = own ? "" : "  ·  " + item.modName() + ", read only";
				int tw = bx - x - PAD - 6;
				String t = Texts.fit(font, title, Math.max(20, tw - font.width(from)));
				texts.add(t, x + PAD, y + 10, Ui.LABEL);
				if (!from.isEmpty()) texts.add(Texts.fit(font, from, Math.max(0, tw - font.width(t))), x + PAD + font.width(t), y + 10, Ui.TERTIARY);
			}
			Controls.separator(g, x + PAD, x + w - PAD, y + HEAD, 1f);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);

		// bottom: consent card, or the input bar, or the note of a read-only chat
		int barY = y + h - PAD - BAR;
		int talkBottom;
		if (!own) talkBottom = readOnlyBar(g, mx, my, x, barY, w);
		else if (!AiCloud.available()) {
			texts.add(Texts.fit(font, "This build of SkyGlass has no online service.", w - 2 * PAD), x + PAD, barY + 7, Ui.SECONDARY);
			texts.flush(g, font);
			talkBottom = barY - 4;
		} else if (consent) talkBottom = consentCard(g, mx, my, x, y + h - PAD, w);
		else talkBottom = inputBar(g, mx, my, x, barY, w, caret);

		talk(g, mx, my, x, y + HEAD + 1, w, talkBottom - (y + HEAD + 1));
	}

	/** A small button that grows to the left from {@code right}; returns where the next one ends. */
	private int button(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, Controls.Style style, int kind, String key) {
		int bw = font.width(label) + 14, bx = right - bw;
		Controls.button(g, font, texts, bx, y, bw, 16, label, style, motion.fade(key, in(mx, my, bx, y, bw, 16), 10f), 1f);
		hits.add(bx, y, bw, 16, kind, 0, null);
		return bx - 4;
	}

	private void field(GuiGraphicsExtractor g, int x, int y, int w, int h, String text, String placeholder, boolean caret, int kind) {
		Glass.round(g, x, y, w, h, Ui.R_CONTROL, Ui.CONTROL_HOT);
		Glass.outline(g, x - 1, y - 1, w + 2, h + 2, Ui.R_CONTROL + 1, Ui.argb(0x90, Ui.accent()));
		int ty = y + (h - 8) / 2;
		String shown = tail(text, w - 14);
		if (text.isEmpty()) texts.add(placeholder, x + 6, ty, Ui.TERTIARY);
		else texts.add(shown, x + 6, ty, Ui.LABEL);
		if (caret) {
			int cx = x + 6 + (text.isEmpty() ? 0 : font.width(shown) + 1);
			Glass.rect(g, cx, y + 4, cx + 1, y + h - 4, Ui.argb(0xD0, Ui.accent()));
		}
		hits.add(x, y, w, h, kind, 0, null);
	}

	/** The end of a long text that fits (the caret is at the end). */
	private String tail(String s, int max) {
		if (font.width(s) <= max) return s;
		String dots = "…";
		int i = s.length();
		while (i > 0 && font.width(dots + s.substring(i - 1)) <= max) i--;
		return dots + s.substring(i);
	}

	private int inputBar(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, boolean caret) {
		boolean busy = AiChats.busy();
		int left = AiCloud.left();
		Glass.begin();
		try {
			int ax = x + PAD;
			Glass.round(g, ax, y + 2, 18, 18, 6, Glass.lerp(Ui.CONTROL, Ui.CONTROL_HOT, motion.fade("attach", in(mx, my, ax, y + 2, 18, 18), 10f)));
			Symbols.draw(g, Symbols.PLUS, ax + 7, y + 9, picture != null ? Ui.argb(0xFF, Ui.accent()) : Ui.LABEL);
			hits.add(ax, y + 2, 18, 18, H_ATTACH, 0, null);
			int sw = 40, sx = x + w - PAD - sw, fx = ax + 22, fw = sx - 4 - fx;
			boolean focused = focus == Focus.INPUT && editing == Edit.NONE;
			Glass.round(g, fx, y, fw, BAR, Ui.R_CONTROL, Glass.lerp(Ui.CONTROL, Ui.CONTROL_HOT, focused ? 1f : motion.fade("input", in(mx, my, fx, y, fw, BAR), 10f)));
			if (focused) Glass.outline(g, fx - 1, y - 1, fw + 2, BAR + 2, Ui.R_CONTROL + 1, Ui.argb(0x90, Ui.accent()));
			String shown = tail(input, fw - 14);
			if (input.isEmpty()) texts.add(busy ? "Claude is answering…" : "Ask anything about SkyBlock", fx + 7, y + 7, Ui.TERTIARY);
			else texts.add(shown, fx + 7, y + 7, Ui.LABEL);
			if (focused && caret) {
				int cx = fx + 7 + (input.isEmpty() ? 0 : font.width(shown) + 1);
				Glass.rect(g, cx, y + 5, cx + 1, y + BAR - 5, Ui.argb(0xD0, Ui.accent()));
			}
			hits.add(fx, y, fw, BAR, H_INPUT, 0, null);
			boolean can = !busy && !input.isBlank() && left != 0;
			Controls.button(g, font, texts, sx, y + 2, sw, 18, "Ask", Controls.Style.FILLED, motion.fade("send", in(mx, my, sx, y + 2, sw, 18), 10f), can ? 1f : 0.4f);
			hits.add(sx, y + 2, sw, 18, H_SEND, 0, null);
			// above the bar: the attached picture, a short note, questions left today
			int ly = y - 13;
			if (picture != null) {
				String p = "Screenshot attached  ✕";
				int pw = font.width(p) + 12;
				Glass.round(g, fx, ly - 2, pw, 12, 6, Ui.argb(0x40, Ui.accent()));
				texts.add(p, fx + 6, ly, Ui.LABEL);
				hits.add(fx, ly - 2, pw, 12, H_DROP_PIC, 0, null);
			} else if (!flash.isEmpty() && System.currentTimeMillis() - flashAt < 5000) texts.add(Texts.fit(font, flash, fw), fx, ly, Ui.argb(0xFF, Ui.ORANGE));
			if (left >= 0) {
				String l = left == 0 ? "No questions left today" : left + (left == 1 ? " question" : " questions") + " left today";
				texts.add(l, x + w - PAD - font.width(l), ly, left == 0 ? Ui.argb(0xFF, Ui.ORANGE) : Ui.TERTIARY);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		return y - 18;
	}

	private int consentCard(GuiGraphicsExtractor g, int mx, int my, int x, int bottom, int w) {
		int cw = w - 2 * PAD;
		List<String> lines = Texts.wrap(font, CONSENT, cw - 16);
		int ch = 12 + lines.size() * 10 + 6 + 18 + 10, cy = bottom - ch;
		Glass.begin();
		try {
			Glass.round(g, x + PAD, cy, cw, ch, Ui.R_GROUP, Ui.GROUP);
			int ty = cy + 10;
			for (String l : lines) {
				texts.add(l, x + PAD + 8, ty, Ui.SECONDARY);
				ty += 10;
			}
			int bx = x + PAD + cw - 8 - 70;
			Controls.button(g, font, texts, bx, ty + 4, 70, 18, "Allow", Controls.Style.FILLED, motion.fade("allow", in(mx, my, bx, ty + 4, 70, 18), 10f), 1f);
			hits.add(bx, ty + 4, 70, 18, H_ALLOW, 0, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		return cy - 4;
	}

	private int readOnlyBar(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
		AiTools.Tool t = AiTools.of(item.mod());
		Glass.begin();
		try {
			String note = "A " + item.modName() + " chat - ask " + item.modName() + " in its own window.";
			int bw = 0;
			if (t != null) {
				String label = "Open " + item.modName();
				bw = font.width(label) + 16;
				int bx = x + w - PAD - bw;
				Controls.button(g, font, texts, bx, y + 2, bw, 18, label, Controls.Style.TINTED, motion.fade("openTool", in(mx, my, bx, y + 2, bw, 18), 10f), 1f);
				hits.add(bx, y + 2, bw, 18, H_TOOL, AiTools.all().indexOf(t), null);
			}
			texts.add(Texts.fit(font, note, w - 2 * PAD - bw - 6), x + PAD, y + 7, Ui.TERTIARY);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		return y - 4;
	}

	/** The talk: bubbles from the bottom up (the newest at the bottom), scrolled with the wheel. */
	private void talk(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		if (h <= 20) return;
		layout(w);
		if (blocks.isEmpty()) {
			empty(g, mx, my, x, y, w, h);
			return;
		}
		viewH = h;
		msgMax = Math.max(0, contentH - h);
		if (jump) { // a new answer: show where it begins (a long one would otherwise open at its end)
			jump = false;
			msgScroll = contentH - blocks.getLast().y() + 4 - h;
		}
		msgScroll = Math.max(0, Math.min(msgScroll, msgMax));
		int base = y + h - contentH + Math.round(msgScroll); // msgScroll counts from the bottom
		g.enableScissor(x, y, x + w, y + h);
		try {
			Glass.begin();
			try {
				for (Block b : blocks) {
					int by = base + b.y();
					if (by > y + h || by + b.h() < y) continue;
					bubble(g, mx, my, b, x + b.x(), by, y, y + h);
				}
				if (msgMax > 0 && msgScroll < msgMax) Glass.grad(g, x, y, x + w, y + 10, 0x18000000, 0x00000000);
				if (msgMax > 0) { // where you are in a long talk
					int track = h - 8, bar = Math.max(18, Math.round(track * (h / (float) contentH)));
					Glass.round(g, x + w - 4, y + 4 + Math.round((track - bar) * (1f - msgScroll / msgMax)), 2, bar, 1, 0x38FFFFFF);
				}
			} finally {
				Glass.end(g);
			}
			for (Block b : blocks) {
				if (b.thumb() == null) continue;
				int by = base + b.y();
				if (by > y + h || by + b.h() < y) continue;
				int tw = thumbW(b), th = thumbH(b);
				g.blit(RenderPipelines.GUI_TEXTURED, b.thumb().id(), x + b.x() + 6, by + 6, 0f, 0f, tw, th, b.thumb().w(), b.thumb().h(), b.thumb().w(), b.thumb().h(), 0xFFFFFFFF);
			}
			texts.flush(g, font);
			// the words of the bubbles: styled lines (bold, code, links), one text each, only those in view
			for (Block b : blocks) {
				int by = base + b.y();
				if (by > y + h || by + b.h() < y || b.rows().isEmpty()) continue;
				int tx = x + b.x() + 8, ty = by + 7 + (b.thumb() != null ? thumbH(b) + 5 : 0);
				List<MdLayout.Line> lines = b.laid().lines();
				for (int i = 0; i < lines.size(); i++) {
					MdLayout.Line l = lines.get(i);
					int ly = ty + l.y();
					if (ly > y + h || ly + MdLayout.LINE < y) continue;
					g.text(font, b.rows().get(i), tx + l.x(), ly, colour(l.role(), b), false);
				}
			}
		} finally {
			g.disableScissor();
		}
	}

	private static int colour(MdLayout.Role role, Block b) {
		if (b.error()) return Ui.argb(0xFF, Ui.ORANGE);
		return switch (role) {
			case HEADING -> b.user() ? Ui.LABEL : Ui.argb(0xFF, Glass.lighten(Ui.accent(), 0.45f));
			case MUTED -> b.user() ? Ui.LABEL : Ui.SECONDARY;
			case CODE -> 0xFFD2DAE6;
			default -> Ui.LABEL;
		};
	}

	/** One bubble: its shapes (into the open batch), its small texts and buttons; {@code top} / {@code bottom}: the part of the talk in view. */
	private void bubble(GuiGraphicsExtractor g, int mx, int my, Block b, int bx, int by, int top, int bottom) {
		int fill = b.user() ? Ui.argb(0xB0, Ui.accent()) : b.error() ? Ui.argb(0x30, Ui.ORANGE) : 0x22FFFFFF;
		Glass.round(g, bx, by, b.w(), b.h(), 9, fill);
		int tx = bx + 8, ty = by + 7, inner = b.w() - 16;
		if (b.waiting()) {
			int dots = (int) ((System.currentTimeMillis() / 350) % 4);
			String stage = AiCloud.stage();
			texts.add((stage.isEmpty() ? "Searching and thinking" : stage) + ".".repeat(dots), tx, ty, Ui.SECONDARY);
			return;
		}
		if (b.thumb() != null) ty += thumbH(b) + 5;
		// behind the words: code boxes, the table's head and lines, list dots
		for (MdLayout.Box box : b.laid().boxes()) {
			int yy = ty + box.y();
			if (yy > bottom || yy + box.h() < top) continue;
			int bw = box.w() < 0 ? inner - box.x() : box.w();
			switch (box.kind()) {
				case CODE -> {
					Glass.round(g, tx - 3, yy, inner + 6, box.h(), 6, 0x42000000);
					Glass.outline(g, tx - 3, yy, inner + 6, box.h(), 6, 0x16FFFFFF);
				}
				case INLINE_CODE -> Glass.round(g, tx + box.x(), yy, bw, box.h(), 3, 0x26FFFFFF);
				case DOT -> Glass.round(g, tx + box.x(), yy, 3, 3, 1, 0xFFB4B4BE);
				case QUOTE -> Glass.round(g, tx + box.x(), yy, 2, box.h(), 1, Ui.argb(0xC0, Ui.accent()));
				case RULE -> Glass.rect(g, tx, yy, tx + inner, yy + 1, 0x24FFFFFF);
				case TABLE_HEAD -> Glass.round(g, tx + box.x(), yy, bw, box.h(), 4, 0x20FFFFFF);
				case TABLE_LINE -> Glass.rect(g, tx + box.x(), yy, tx + box.x() + bw, yy + 1, 0x16FFFFFF);
			}
		}
		// the head of each code block: what it is, Copy, and for a route "Load route"
		List<MdLayout.Code> codes = b.laid().codes();
		for (int k = 0; k < codes.size(); k++) {
			MdLayout.Code c = codes.get(k);
			int cy = ty + c.y();
			if (cy > bottom || cy + MdLayout.CODE_HEAD < top) continue;
			int right = small(g, mx, my, tx + inner, cy + 2, "Copy", Controls.Style.GRAY, H_COPY, c.code(), top, bottom);
			if (c.lang().equals("route")) {
				right = small(g, mx, my, right, cy + 2, "Load route", Controls.Style.FILLED, H_ROUTE, c, top, bottom);
				if (right - tx > 65) right = small(g, mx, my, right, cy + 2, "Save route", Controls.Style.GRAY, H_ROUTE_SAVE, c, top, bottom);
			}
			texts.add(Texts.fit(font, b.codeLabels().get(k), Math.max(10, right - tx - 4)), tx + 3, cy + 5, Ui.SECONDARY);
		}
		for (MdLayout.Link l : b.laid().links()) {
			int ly = ty + l.y();
			if (ly >= top && ly + l.h() <= bottom) hits.add(tx + l.x(), ly, l.w(), l.h(), H_LINK, 0, l.url());
		}
		ty += b.laid().height();
		if (!b.todos().isEmpty()) { // AI 6: the proposed todos, a button to take them (and Undo)
			ty += 3;
			for (AiTodos.Proposed t : b.todos()) {
				Glass.outline(g, tx, ty, 7, 7, 3, Ui.argb(0xB0, Ui.accent()));
				texts.add(Texts.fit(font, t.text() + (t.daily() ? "  · daily" : ""), b.w() - 30), tx + 11, ty, Ui.LABEL);
				ty += 10;
			}
			boolean done = AiTodos.added(b.todoKey());
			String label = done ? "Added to your todos  ·  Undo" : "Add " + b.todos().size() + (b.todos().size() == 1 ? " todo" : " todos") + " to SkyGlass";
			int tbw = font.width(label) + 16, tby = ty + 4;
			Controls.button(g, font, texts, tx, tby, tbw, 16, label, done ? Controls.Style.GRAY : Controls.Style.FILLED, in(mx, my, tx, tby, tbw, 16) ? 1f : 0f, 1f);
			if (tby >= top && tby + 16 <= bottom) hits.add(tx, tby, tbw, 16, H_TODOS, 0, b);
			ty += 24;
		}
		if (!b.proposals().isEmpty()) { // AI 16: what SkyForge / SkyAttribute would change - only the player's click does it
			ty += 2;
			for (ClientTools.Proposal p : b.proposals()) {
				int st = AiChats.state(p);
				texts.add(Texts.fit(font, p.text(), inner), tx, ty + 1, Ui.SECONDARY);
				String label = st == AiChats.WAITING ? "Apply in " + p.name() : st == AiChats.APPLIED ? "Applied in " + p.name() + "  ·  Undo" : "No longer waiting in " + p.name();
				int pw = font.width(label) + 16, py = ty + 12;
				Controls.button(g, font, texts, tx, py, pw, 16, label, st == AiChats.WAITING ? Controls.Style.FILLED : Controls.Style.GRAY,
						st != AiChats.GONE && in(mx, my, tx, py, pw, 16) ? 1f : 0f, st == AiChats.GONE ? 0.45f : 1f);
				if (st != AiChats.GONE && py >= top && py + 16 <= bottom) hits.add(tx, py, pw, 16, H_APPLY, 0, p);
				ty += 32;
			}
		}
		if (!b.sources().isEmpty()) {
			ty += 3;
			texts.add("Sources", tx, ty, Ui.TERTIARY);
			ty += 11;
			for (int i = 0; i < b.sources().size(); i++) {
				String label = b.sourceLabels().get(i);
				int lw = font.width(label);
				boolean hov = in(mx, my, tx, ty - 1, lw, 10) && my >= top && my < bottom;
				texts.add(label, tx, ty, hov ? Ui.LABEL : Ui.argb(0xFF, Glass.lighten(Ui.accent(), 0.3f)));
				if (ty >= top && ty + 10 <= bottom) hits.add(tx, ty - 1, lw, 10, H_SOURCE, 0, b.sources().get(i).url());
				ty += 10;
			}
		}
		if (!b.copy().isEmpty()) { // the foot of an answer: what was looked up for it, and a way to take it along
			ty += 4;
			String copy = "Copy";
			int cw = font.width(copy), cx = tx + inner - cw;
			boolean hov = in(mx, my, cx - 2, ty - 1, cw + 4, 10) && my >= top && my < bottom;
			texts.add(copy, cx, ty, hov ? Ui.LABEL : Ui.TERTIARY);
			if (ty >= top && ty + 10 <= bottom) hits.add(cx - 2, ty - 1, cw + 4, 10, H_COPY, 0, b.copy());
			if (!b.used().isEmpty()) texts.add(b.used(), tx, ty, Ui.TERTIARY);
		}
	}

	/** A small button inside a bubble that grows to the left from {@code right}; returns where the next one ends. */
	private int small(GuiGraphicsExtractor g, int mx, int my, int right, int y, String label, Controls.Style style, int kind, Object ref, int top, int bottom) {
		int bw = font.width(label) + 12, bx = right - bw;
		boolean seen = y >= top && y + 13 <= bottom;
		Controls.button(g, font, texts, bx, y, bw, 13, label, style, seen && in(mx, my, bx, y, bw, 13) ? 1f : 0f, 1f);
		if (seen) hits.add(bx, y, bw, 13, kind, 0, ref);
		return bx - 4;
	}

	private static int thumbW(Block b) {
		return Math.min(AiImages.THUMB, b.w() - 12);
	}

	private static int thumbH(Block b) {
		return Math.round(thumbW(b) * b.thumb().h() / (float) Math.max(1, b.thumb().w()));
	}

	private void empty(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h) {
		boolean own = item.own();
		Glass.begin();
		try {
			String t = own ? "Ask anything about SkyBlock" : "This chat is empty";
			int cy = y + h / 2 - (own ? 58 : 6);
			texts.add(t, x + (w - font.width(t) * 2) / 2, cy, Ui.LABEL, 2);
			if (own) {
				String sub = "Claude looks it up for you: wiki, prices, your profile, SkyForge, SkyAttribute and the web.";
				String fit = Texts.fit(font, sub, w - 20);
				texts.add(fit, x + Math.max(10, (w - font.width(fit)) / 2), cy + 22, Ui.SECONDARY);
				int by = cy + 40;
				for (int i = 0; i < SUGGEST.length; i++) {
					int bw = Math.min(w - 40, font.width(SUGGEST[i]) + 20), bx = x + (w - bw) / 2;
					Controls.button(g, font, texts, bx, by, bw, 16, Texts.fit(font, SUGGEST[i], bw - 10), Controls.Style.TINTED, motion.fade("sug" + i, in(mx, my, bx, by, bw, 16), 10f), 1f);
					hits.add(bx, by, bw, 16, H_SUGGEST, i, null);
					by += 20;
				}
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	/** Lays the talk out for {@code w} (again only when the chat, its length, the waiting state, the width or the accent changed). */
	private void layout(int w) {
		boolean waiting = AiChats.waitingFor() == chat && chat != null;
		int count = chat == null ? 0 : chat.messages().size();
		if (!laidFor.isEmpty() && chat == laidChat && count == laidCount && w == laidW && waiting == laidWaiting && Ui.accent() == laidAccent) return;
		// an answer came in (whoever took it from the service - this window or the pet): show where it begins
		if (chat != null && chat == laidChat && count > laidCount && !chat.messages().getLast().user()) jump = true;
		laidFor = "laid";
		laidChat = chat;
		laidCount = count;
		laidW = w;
		laidWaiting = waiting;
		laidAccent = Ui.accent();
		blocks.clear();
		int y = 8;
		Path imgDir = AiChats.images(item);
		Style boldStyle = Style.EMPTY.withBold(true);
		MdLayout.Measure measure = (text, bold) -> bold ? font.width(Component.literal(text).withStyle(boldStyle)) : font.width(text);
		if (chat != null) {
			for (ChatLog.Message m : chat.messages()) {
				boolean user = m.user(), error = "error".equals(m.via()), answer = !user && !error;
				int max = answer ? w - 2 * PAD : Math.round(w * 0.78f), inner = max - 16;
				AiImages.Thumb thumb = null;
				Path img = null;
				if (!m.images().isEmpty()) {
					img = imgDir.resolve(m.images().get(0));
					thumb = AiImages.thumb(img);
				}
				AiTodos.Split split = answer ? AiTodos.split(m.text()) : new AiTodos.Split(m.text(), List.of());
				// an answer is Markdown; what the player wrote (and an error) is shown as written
				MdLayout.Laid laid = MdLayout.layout(answer ? Markdown.parse(split.text()) : Markdown.literal(split.text()), inner, measure);
				List<FormattedCharSequence> rows = new ArrayList<>(laid.lines().size());
				for (MdLayout.Line l : laid.lines()) rows.add(sequence(l));
				List<String> codeLabels = new ArrayList<>();
				for (MdLayout.Code c : laid.codes()) codeLabels.add(codeLabel(c));
				int textW = laid.width();
				List<ChatLog.Source> src = user ? List.of() : m.sources();
				List<String> srcLabels = new ArrayList<>();
				for (int i = 0; i < src.size(); i++) {
					String label = Texts.fit(font, (i + 1) + "  " + host(src.get(i).url()) + "  " + src.get(i).title(), inner);
					srcLabels.add(label);
					textW = Math.max(textW, font.width(label));
				}
				List<AiTodos.Proposed> todos = split.todos();
				for (AiTodos.Proposed t : todos) textW = Math.max(textW, Math.min(inner, font.width(t.text()) + 30));
				if (!todos.isEmpty()) textW = Math.max(textW, font.width("Added to your todos  ·  Undo") + 16);
				List<ClientTools.Proposal> proposals = answer ? AiChats.proposals(chat, m) : List.of();
				for (ClientTools.Proposal p : proposals) textW = Math.max(textW, Math.min(inner, Math.max(font.width(p.text()), font.width("No longer waiting in " + p.name()) + 16)));
				String used = answer && m.used() != null ? Texts.fit(font, "Looked up: " + m.used(), inner - 40) : "";
				if (answer) textW = Math.max(textW, font.width(used) + 40);
				int bw = Math.min(max, Math.max(textW + 16, thumb != null ? AiImages.THUMB + 12 : 40));
				int bh = 12 + laid.height() + (todos.isEmpty() ? 0 : 3 + todos.size() * 10 + 24) + (proposals.isEmpty() ? 0 : 2 + proposals.size() * 32)
						+ (src.isEmpty() ? 0 : 14 + src.size() * 10) + (answer ? 13 : 0);
				String todoKey = item.mod() + "/" + chat.id() + "@" + m.at();
				Block b0 = new Block(0, 0, bw, 0, user, error, laid, rows, codeLabels, img, thumb, src, srcLabels, false, todos, todoKey, proposals, used, answer ? split.text() : "");
				if (thumb != null) bh += thumbH(b0) + 5;
				int bx = user ? w - PAD - bw : PAD;
				blocks.add(new Block(bx, y, bw, bh, user, error, laid, rows, codeLabels, img, thumb, src, srcLabels, false, todos, todoKey, proposals, used, answer ? split.text() : ""));
				y += bh + 6;
			}
		}
		if (waiting) {
			int bw = font.width("Working with SkyAttribute...") + 16;
			blocks.add(new Block(PAD, y, bw, 22, false, false, EMPTY, List.of(), List.of(), null, null, List.of(), List.of(), true, List.of(), "", List.of(), "", ""));
			y += 28;
		}
		contentH = y + 2;
	}

	private static final MdLayout.Laid EMPTY = new MdLayout.Laid(0, 0, List.of(), List.of(), List.of(), List.of());

	/** One laid-out line as text the game draws in one go: bold and italic as they are, code and links in their colours. */
	private static FormattedCharSequence sequence(MdLayout.Line l) {
		MutableComponent c = Component.empty();
		for (MdLayout.Seg s : l.segs()) {
			Style st = Style.EMPTY;
			if (s.bold()) st = st.withBold(true);
			if (s.italic()) st = st.withItalic(true);
			if (s.link() != null) st = st.withColor(Glass.lighten(Ui.accent(), 0.35f) & 0xFFFFFF).withUnderlined(true);
			else if (s.code() && l.role() != MdLayout.Role.CODE) st = st.withColor(Glass.lighten(Ui.accent(), 0.6f) & 0xFFFFFF);
			c.append(Component.literal(s.text()).withStyle(st));
		}
		return c.getVisualOrderText();
	}

	/** The words in the head of a code block: "Route · 37 waypoints · Crystal Hollows", or the language. */
	private static String codeLabel(MdLayout.Code c) {
		if (!c.lang().equals("route")) return c.lang().isEmpty() ? "Code" : c.lang();
		List<RouteText.Point> pts = RouteText.parse(c.code());
		dev.skyglass.board.Island isl = RouteText.island(c.info());
		return pts.isEmpty() ? "Route (not readable)" : "Route  ·  " + RouteText.count(pts) + (isl != null ? "  ·  " + isl.display : "");
	}

	private static String host(String url) {
		try {
			String h = java.net.URI.create(url).getHost();
			return h == null ? url : h.startsWith("www.") ? h.substring(4) : h;
		} catch (RuntimeException e) {
			return url;
		}
	}

	private void projectMenu(GuiGraphicsExtractor g, int mx, int my, int x, int y) {
		List<String> names = AiChats.projects().names();
		int n = names.size() + 2, mw = 160, mh = n * ROW + 8;
		x = Math.min(x, width - mw - 4);
		Glass.begin();
		try {
			Glass.shadow(g, x, y, mw, mh, 10, 6, 0x70);
			Glass.round(g, x, y, mw, mh, 10, 0xF62C2C30, 0xF8242428);
			Glass.outline(g, x, y, mw, mh, 10, 0x26FFFFFF);
			String current = AiChats.projects().of(chat);
			int ry = y + 4;
			for (int i = -1; i <= names.size(); i++) {
				String label = i < 0 ? "No project" : i == names.size() ? "New project…" : names.get(i);
				boolean on = i < 0 ? current.isEmpty() : i < names.size() && names.get(i).equals(current);
				if (in(mx, my, x + 4, ry, mw - 8, ROW)) Glass.round(g, x + 4, ry, mw - 8, ROW, Ui.R_HOVER, Ui.HOVER);
				if (on) Symbols.draw(g, Symbols.CHECK, x + 10, ry + 6, Ui.argb(0xFF, Ui.accent()));
				texts.add(Texts.fit(font, label, mw - 34), x + 24, ry + 5, i == names.size() ? Ui.argb(0xFF, Glass.lighten(Ui.accent(), 0.25f)) : Ui.LABEL);
				hits.add(x + 4, ry, mw - 8, ROW, H_MENU, i, null);
				ry += ROW;
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	// ================================================================================================ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		int kind = i < 0 ? 0 : hits.kind(i);
		if (menu && kind != H_MENU) {
			menu = false;
			return true;
		}
		if (kind != H_DELETE) deleteAsked = false;
		if (kind != H_PROJECT_DEL) projectDeleteAsked = false;
		if (editing != Edit.NONE && kind != H_EDIT) commitEdit();
		if (i < 0) return super.mouseClicked(e, doubleClick);
		switch (kind) {
			case H_NEW -> newChat();
			case H_SEARCH -> {
				int clear = hits.index(i);
				if (clear >= 0 && e.x() >= clear) search = "";
				focus = Focus.SEARCH;
			}
			case H_NEW_PROJECT -> startEdit(Edit.NEW_PROJECT, "");
			case H_PROJECT -> {
				List<String> names = AiChats.projects().names();
				int idx = hits.index(i);
				project = idx < 0 || idx >= names.size() ? "" : names.get(idx);
				sideScroll = 0;
				if (!saved()) laidFor = "";
			}
			case H_CHAT -> {
				List<AiChats.Item> shown = AiChats.shown(project, search);
				int idx = hits.index(i);
				if (idx < shown.size()) open(shown.get(idx));
			}
			case H_PROJECT_BTN -> menu = !menu;
			case H_MENU -> pickProject(hits.index(i));
			case H_RENAME -> {
				if (saved()) startEdit(Edit.RENAME, chat.title());
				else if (!project.isEmpty()) startEdit(Edit.RENAME_PROJECT, project);
			}
			case H_DELETE -> {
				if (!deleteAsked) deleteAsked = true;
				else {
					if (AiChats.waitingFor() != chat) AiChats.delete(item);
					deleteAsked = false;
					newChat();
				}
			}
			case H_PROJECT_DEL -> {
				if (!projectDeleteAsked) projectDeleteAsked = true;
				else {
					AiChats.projects().remove(project);
					AiChats.saveProjects();
					project = "";
					projectDeleteAsked = false;
				}
			}
			case H_INPUT -> focus = Focus.INPUT;
			case H_EDIT -> focus = Focus.EDIT;
			case H_SEND -> send();
			case H_ATTACH -> attach();
			case H_DROP_PIC -> picture = null;
			case H_SOURCE -> {
				if (hits.ref(i) instanceof String url && url.startsWith("https://")) Util.getPlatform().openUri(url);
			}
			case H_TODOS -> {
				if (hits.ref(i) instanceof Block b) {
					if (AiTodos.added(b.todoKey())) {
						AiTodos.undo(b.todoKey());
						say("Taken out of your todos again.");
					} else {
						int n = AiTodos.add(b.todoKey(), b.todos());
						say(n == 0 ? "They are all in your todos already." : n + (n == 1 ? " todo" : " todos") + " added - see the planner and the Today card.");
					}
				}
			}
			case H_COPY -> {
				if (hits.ref(i) instanceof String text) {
					minecraft.keyboardHandler.setClipboard(text);
					say("Copied.");
				}
			}
			case H_ROUTE -> { // a route block: its waypoints go into the world (nav.Route) - the player walks them
				if (hits.ref(i) instanceof MdLayout.Code c) say(dev.skyglass.nav.Route.load(RouteText.parse(c.code()), c.info()));
			}
			case H_ROUTE_SAVE -> {
				if (hits.ref(i) instanceof MdLayout.Code c) {
					try {
						var imported = dev.skyglass.nav.RouteImport.read(c.code(), c.info());
						dev.skyglass.nav.RouteLibrary.putAll(imported);
						minecraft.gui.setScreen(new dev.skyglass.nav.RouteScreen(this, imported.getFirst().id()));
					} catch (IllegalArgumentException | IllegalStateException invalid) {
						say(invalid.getMessage());
					}
				}
			}
			case H_LINK -> {
				if (hits.ref(i) instanceof String url && url.startsWith("https://")) Util.getPlatform().openUri(url);
			}
			case H_APPLY -> { // what SkyForge / SkyAttribute proposed: applied (or taken back) only by this click
				if (hits.ref(i) instanceof ClientTools.Proposal p) {
					boolean was = AiChats.state(p) == AiChats.APPLIED;
					String said = AiChats.click(p);
					say(said != null ? said : was ? "That could not be taken back." : "That change is no longer waiting - ask again.");
				}
			}
			case H_SUGGEST -> {
				input = SUGGEST[hits.index(i)];
				focus = Focus.INPUT;
			}
			case H_ALLOW -> {
				GlassConfig.get().aiConsent = true;
				GlassConfig.save();
			}
			case H_TOOL -> {
				List<AiTools.Tool> tools = AiTools.all();
				int idx = hits.index(i);
				if (idx >= 0 && idx < tools.size()) {
					Screen s = tools.get(idx).open(this);
					if (s != null) minecraft.gui.setScreen(s);
					else say(tools.get(idx).name() + " could not be opened.");
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	private void pickProject(int idx) {
		menu = false;
		List<String> names = AiChats.projects().names();
		if (idx == names.size()) {
			startEdit(Edit.NEW_PROJECT, "");
			return;
		}
		AiChats.projects().put(chat, idx < 0 ? "" : names.get(idx));
		AiChats.saveProjects();
	}

	private void startEdit(Edit what, String text) {
		editing = what;
		edit = text;
		focus = Focus.EDIT;
		menu = false;
	}

	/** Enter (or a click elsewhere): the field in the header is used. */
	private void commitEdit() {
		Edit what = editing;
		editing = Edit.NONE;
		focus = Focus.INPUT;
		String t = edit.strip();
		if (t.isEmpty()) return;
		switch (what) {
			case RENAME -> {
				if (saved() && item.own()) {
					chat.title(t);
					AiChats.save(chat);
				}
			}
			case NEW_PROJECT -> {
				String n = AiChats.projects().add(t);
				if (n != null) {
					if (saved()) AiChats.projects().put(chat, n);
					else project = n;
					AiChats.saveProjects();
				}
			}
			case RENAME_PROJECT -> {
				AiChats.projects().rename(project, t);
				if (AiChats.projects().names().contains(t)) project = t;
				AiChats.saveProjects();
			}
			default -> {
			}
		}
	}

	private void attach() {
		if (picture != null) {
			picture = null;
			return;
		}
		Path shot = AiImages.newestScreenshot();
		if (shot == null) {
			say("No screenshot yet - press F2 in the game first.");
			return;
		}
		picture = AiImages.attach(shot, AiChats.store().images(), chat.id());
		if (picture == null) say("That screenshot could not be read.");
		else if (System.currentTimeMillis() - shot.toFile().lastModified() > 10 * 60_000L) say("Attached your last screenshot (older than 10 minutes).");
	}

	private void send() {
		if (!item.own() || AiChats.busy() || input.isBlank() || !GlassConfig.get().aiConsent) return;
		if (AiCloud.left() == 0) {
			say("No questions left today.");
			return;
		}
		String q = input.strip();
		if (q.length() > ChatRequest.MAX_USER) q = q.substring(0, ChatRequest.MAX_USER);
		boolean fresh = !saved();
		if (AiChats.ask(chat, q, picture)) {
			if (fresh && !project.isEmpty()) {
				AiChats.projects().put(chat, project);
				AiChats.saveProjects();
			}
			input = "";
			picture = null;
			msgScroll = 0;
			laidFor = "";
		}
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int ww = Math.min(WIN_W, width - 24), wx = (width - ww) / 2;
		if (mx < wx + SIDE) sideScroll -= (float) sy * 24f;
		else msgScroll += (float) sy * 30f;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE) {
			if (menu) menu = false;
			else if (editing != Edit.NONE) {
				editing = Edit.NONE;
				focus = Focus.INPUT;
			} else if (focus == Focus.SEARCH) focus = Focus.INPUT;
			else onClose();
			return true;
		}
		if (k == InputConstants.KEY_PAGEUP || k == InputConstants.KEY_PAGEDOWN || k == InputConstants.KEY_HOME || k == InputConstants.KEY_END) { // a long answer
			if (k == InputConstants.KEY_PAGEUP) msgScroll += Math.max(40, viewH - 40);
			else if (k == InputConstants.KEY_PAGEDOWN) msgScroll -= Math.max(40, viewH - 40);
			else msgScroll = k == InputConstants.KEY_HOME ? msgMax : 0;
			return true;
		}
		if (e.isConfirmation()) {
			if (editing != Edit.NONE) commitEdit();
			else if (focus == Focus.INPUT) send();
			else if (focus == Focus.SEARCH) focus = Focus.INPUT;
			return true;
		}
		if (k == InputConstants.KEY_BACKSPACE) {
			String t = text();
			set(e.hasControlDown() ? "" : t.isEmpty() ? t : t.substring(0, t.offsetByCodePoints(t.length(), -1)));
			return true;
		}
		if (e.isPaste()) {
			String clip = minecraft.keyboardHandler.getClipboard();
			if (clip != null) for (int cp : clip.replace('\n', ' ').replace('\r', ' ').codePoints().toArray()) type(cp);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter()) return false;
		for (int cp : e.codepointAsString().codePoints().toArray()) type(cp);
		return true;
	}

	private String text() {
		return switch (focus) {
			case INPUT -> input;
			case SEARCH -> search;
			case EDIT -> edit;
		};
	}

	private void set(String s) {
		switch (focus) {
			case INPUT -> input = s;
			case SEARCH -> {
				search = s;
				sideScroll = 0;
			}
			case EDIT -> edit = s;
		}
	}

	private void type(int cp) {
		if (!net.minecraft.util.StringUtil.isAllowedChatCharacter(cp)) return;
		if (focus == Focus.INPUT && !item.own()) return;
		int max = switch (focus) {
			case INPUT -> ChatRequest.MAX_USER;
			case SEARCH -> 32;
			case EDIT -> editing == Edit.RENAME ? ChatLog.MAX_TITLE : Projects.MAX_NAME;
		};
		String t = text();
		if (t.length() < max) set(t + new String(Character.toChars(cp)));
	}

	@Override
	public void onClose() {
		AiImages.release();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private static boolean in(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
