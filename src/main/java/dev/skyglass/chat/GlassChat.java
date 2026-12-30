package dev.skyglass.chat;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The glass chat: vanilla keeps doing the layout, scrolling, hover and click handling of the chat; this class only changes how
 * it looks (rounded glass panel, channel tabs, message animations) and which messages the open chat shows (the active tab).
 */
public final class GlassChat {
	private GlassChat() {
	}

	/** Shift of the chat while it is open, in chat units: a little air on the left; the panel stays clear of the strip right above the input bar, where other mods draw their labels. */
	static final int PAD_X = 3;
	private static float lastScale = 1f;

	/** The lift in chat-local units (the chat pose is scaled by the chat scale option). */
	static float padY() {
		return -GlassConfig.get().chatLift / Math.max(0.3f, lastScale); // screen units above the vanilla spot, so the chat keeps clear of what other mods draw above the input bar
	}

	private static final ChatChannel[] TABS = ChatChannel.values();
	private static final Predicate<GuiMessage> ALL_MESSAGES = m -> true;

	private static ChatChannel active = ChatChannel.ALL;
	private static final Predicate<GuiMessage> BY_CHANNEL = m -> active == ChatChannel.ALL || channelOf(m.content()) == active;
	/** Screen-space rectangles (x, y, w, h) of the tabs in the last drawn frame, for clicks. */
	private static final double[][] tabRect = new double[TABS.length][4];
	private static boolean tabsValid;
	private static boolean filterApplied;
	private static long openAt;
	private static long switchAt;
	private static long lastCommand;
	/** How far the older lines still have to glide up after a new message pushed them. */
	private static float shift;
	/** Left / right edge of the open chat panel in screen coordinates (0 until it has been drawn once). */
	private static int panelL;
	private static int panelR;
	/** Where the chat's glass ends at the foot and the input bar begins, on the screen (for the suggestion list, 19.12.2026). */
	private static int panelB = -1, barTop = -1;
	private static float pillX = -1f;
	/** The scroll position of the last frame of the open chat (-1: closed), for the gliding scroll. */
	private static int lastScroll = -1;
	private static float pillW;
	private static int pillColor = 0xFF62C4FF;

	private static final Anim anim = new Anim();
	/** When a line was first drawn as a fresh message (0 = not animated). */
	private static final IdentityHashMap<GuiMessage.Line, Long> born = new IdentityHashMap<>();
	private static final IdentityHashMap<Component, ChatChannel> channels = new IdentityHashMap<>();

	// ------------------------------------------------------------------------------------------ channels ----------

	public static boolean enabled() {
		return GlassConfig.get().chatOverlay;
	}

	static ChatChannel channelOf(Component c) {
		if (channels.containsKey(c)) return channels.get(c);
		if (channels.size() > 600) channels.clear();
		ChatChannel ch = ChatClassifier.classify(ChatPipeline.plain(c), () -> firstColor(c));
		channels.put(c, ch);
		return ch;
	}

	private static int firstColor(Component c) {
		Optional<Integer> color = c.visit((style, text) -> text.isBlank() || text.charAt(0) == LinePictures.SIGN ? Optional.empty()
				: Optional.of(style.getColor() == null ? -1 : style.getColor().getValue()), net.minecraft.network.chat.Style.EMPTY);
		return color.orElse(-1);
	}

	private static ChatComponent chat() {
		return Minecraft.getInstance().gui.hud.getChat();
	}

	/** Keeps the channel filter in step with the settings: it stays on for as long as the glass chat is on, open chat or not. */
	public static void sync() {
		boolean want = enabled();
		if (want != filterApplied) applyFilter(want);
	}

	public static void reset() {
		born.clear();
		channels.clear();
		shift = 0f;
	}

	// ------------------------------------------------------------------------------------------ screen ------------

	/** The chat screen opened: show the active tab. (The overlay on the HUD always shows everything.) */
	public static void screenOpened() {
		if (!enabled()) return;
		openAt = System.currentTimeMillis();
		pillX = -1f;
		tabsValid = false;
		barTop = -1;
		sync();
	}

	public static void screenClosed() {
		tabsValid = false; // the chosen channel stays active on the closed chat
	}

	private static void applyFilter(boolean on) {
		filterApplied = on;
		chat().setVisibleMessageFilter(on ? BY_CHANNEL : ALL_MESSAGES);
	}

	static void select(ChatChannel ch, boolean fromUser) {
		boolean changed = ch != active;
		active = ch;
		if (changed) {
			switchAt = System.currentTimeMillis();
			applyFilter(true);
			chat().resetChatScroll();
		}
		if (fromUser && GlassConfig.get().chatSwitchChannel) sendChannelCommand(ch);
	}

	/** On Hypixel the tab also moves what you type into that channel, exactly like typing /chat party yourself. */
	private static void sendChannelCommand(ChatChannel ch) {
		if (ch.command == null || ch == ChatChannel.COOP) return; // co-op: every message goes out with /cc instead
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		if (now - lastCommand < 350) return;
		lastCommand = now;
		if (!onHypixel(mc)) {
			SkyGlass.LOGGER.info("[chat] would send /{} (not connected to Hypixel)", ch.command);
			return;
		}
		mc.player.connection.sendCommand(ch.command);
	}

	private static boolean onHypixel(Minecraft mc) {
		ServerData sd = mc.getCurrentServer();
		return sd != null && sd.ip != null && sd.ip.toLowerCase(Locale.ROOT).contains("hypixel");
	}

	/** The Co-op tab is chosen and tabs decide where you write: a typed message goes to the co-op (chat/CoopChat). */
	static boolean writesToCoop() {
		return enabled() && active == ChatChannel.COOP && GlassConfig.get().chatSwitchChannel && onHypixel(Minecraft.getInstance());
	}

	/** The chat line under the mouse in the last frame of the open chat, or null (Ctrl+click copies its message). */
	private static GuiMessage.Line hoveredLine;
	private static long hoveredAt;

	/** Whether this line was under the mouse a moment ago (2.3: its highlight). */
	static boolean isHovered(GuiMessage.Line l) {
		return l != null && l == hoveredLine && System.currentTimeMillis() - hoveredAt < 120;
	}

	static void hovered(GuiMessage.Line l) {
		hoveredLine = l;
		hoveredAt = System.currentTimeMillis();
	}

	/** Ctrl+click on a chat line (1.55.3): the whole message goes to the clipboard, without colours; true when it did. */
	public static boolean copy(int button, boolean ctrl) {
		GuiMessage.Line l = hoveredLine;
		if (!GlassConfig.get().chatCopy || button != 0 || !ctrl || l == null || System.currentTimeMillis() - hoveredAt > 500) return false;
		String text = ChatPipeline.plain(l.parent().content());
		if (text.isEmpty()) return false;
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
		dev.skyglass.gui.LuckShow.say("Copied", 0x8FE3D6);
		return true;
	}

	/** A click on the chat screen; true when it hit a tab and must not reach the vanilla screen. */
	public static boolean click(double x, double y, int button) {
		if (!enabled() || !tabsValid || !(Minecraft.getInstance().gui.screen() instanceof ChatScreen)) return false;
		for (ChatChannel ch : TABS) {
			double[] r = tabRect[ch.ordinal()];
			if (x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3]) {
				if (button == 0) select(ch, true);
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------------------------------ drawing -----------

	/** Wraps the drawing access of one chat frame: glass look, tabs and animations on top of the vanilla layout. */
	public static ChatComponent.ChatGraphicsAccess wrapDraw(ChatComponent.ChatGraphicsAccess out, ChatComponent.DisplayMode mode,
			GuiGraphicsExtractor g, Font font, int mouseX, int mouseY, int guiHeight, int guiTicks, double scale, int widthPx,
			int lineH, int linesPerPage, int scroll, List<GuiMessage.Line> trimmed) {
		GlassConfig cfg = GlassConfig.get();
		anim.frame();
		float dt = anim.dt();
		long now = System.currentTimeMillis();
		float s = (float) scale;
		lastScale = s;
		int localW = Mth.ceil(widthPx / s);
		int bottom = Mth.floor((guiHeight - 40) / s);
		int n = Math.max(0, Math.min(linesPerPage, trimmed.size() - scroll));
		boolean anims = cfg.chatAnimations;

		// lines seen for the first time while they are brand new slide in; everything above them glides up
		int fresh = 0;
		for (int i = 0; i < n; i++) {
			GuiMessage.Line l = trimmed.get(scroll + i);
			if (!born.containsKey(l)) {
				boolean isNew = anims && guiTicks - l.addedTime() <= 10;
				born.put(l, isNew ? now : 0L);
				if (isNew) fresh++;
			}
		}
		if (born.size() > 400) {
			Set<GuiMessage.Line> live = Collections.newSetFromMap(new IdentityHashMap<>());
			live.addAll(trimmed);
			born.keySet().retainAll(live);
		}
		shift = Math.min(shift + fresh * lineH, 3f * lineH);
		// 2.3: scrolling glides too - the lines start where they were and move to their new place
		if (mode.foreground && lastScroll >= 0 && scroll != lastScroll && anims) shift = Mth.clamp(shift - (scroll - lastScroll) * lineH, -4f * lineH, 4f * lineH);
		lastScroll = mode.foreground ? scroll : -1;
		shift *= (float) Math.exp(-dt * 14f);
		if (Math.abs(shift) < 0.25f || !anims) shift = 0f;

		float open = mode.foreground ? Anim.easeOut((now - openAt) / 220f) : 1f;
		float tabFade = Anim.easeOut((now - switchAt) / 200f);
		float[] dx = new float[n];
		float[] dy = new float[n];
		float[] am = new float[n];
		for (int i = 0; i < n; i++) {
			GuiMessage.Line l = trimmed.get(scroll + i);
			Long b = born.get(l);
			float a = mode.foreground ? open * tabFade : 1f;
			boolean sliding = false;
			if (anims && b != null && b > 0) {
				float t = (now - b) / 260f;
				if (t < 1f) {
					float e = Anim.easeOut(t);
					dx[i] = -(1f - e) * 12f; // 2.3: a shorter, calmer slide
					dy[i] = (1f - e) * 3f;
					a *= e;
					sliding = true;
				} else {
					born.put(l, 0L);
				}
			}
			if (!sliding) dy[i] = shift;
			am[i] = a;
		}

		boolean hudOverlay = !mode.foreground && cfg.chatHudOverlay;
		Chrome chrome = null;
		if (mode.foreground) {
			// open chat: panel hugging the lines that are shown (never more than the chat height from the settings) and the tabs
			chrome = new Chrome(true, n, open, mouseX, mouseY, localW, dt, s, bottom, lineH);
		} else if (hudOverlay && n > 0) {
			// closed chat: the panel around whatever lines are still on screen, fading out together with the newest one
			int age = guiTicks - trimmed.get(scroll).addedTime();
			float fade = Mth.clamp((1f - age / 200f) * 10f, 0f, 1f);
			fade *= fade;
			chrome = new Chrome(false, n, 0.9f * fade, -9999, -9999, localW, dt, s, bottom, lineH);
		}
		return new GlassChatAccess(out, g, font, mode, bottom, lineH, scroll, trimmed, n, dx, dy, am, open, hudOverlay, chrome);
	}

	public static ChatComponent.ChatGraphicsAccess wrapClick(ChatComponent.ChatGraphicsAccess out, ChatComponent.DisplayMode mode) {
		return mode.foreground && enabled() ? new GlassChatAccess.ClickAlign(out) : out;
	}

	/** The accent colour of a tab: its channel colour, the theme accent for All. */
	private static int tabColor(ChatChannel ch) {
		return ch == ChatChannel.ALL ? GlassConfig.get().accent : ch.color;
	}

	private static int tabWidth(Font font, ChatChannel ch) {
		return font.width(ch.label) + 14 + (ch == ChatChannel.ALL ? 0 : 7);
	}

	/** What to draw around the lines of one chat frame: the panel for {@code count} lines, plus the tabs while the chat is open. */
	record Chrome(boolean tabs, int count, float open, int mouseX, int mouseY, int localW, float dt, float s, int bottom, int lineH) {
	}

	/**
	 * Called by the lines' own drawing, the first time a line background is drawn: now the real position of the lines is known
	 * (including anything other mods did to the chat), so the panel is placed exactly around them.
	 */
	static void drawChromeAt(GuiGraphicsExtractor g, Font font, Chrome c, int top, int ph) {
		GlassConfig cfg = GlassConfig.get();
		Matrix3x2fStack pose = g.pose();
		float open = c.open();
		Vector2f v = new Vector2f();
		Vector2f v2 = new Vector2f();
		float lx = -9999f;
		float ly = -9999f;
		if (c.tabs()) {
			new Matrix3x2f(pose).invert().transformPosition(c.mouseX(), c.mouseY(), v);
			lx = v.x;
			ly = v.y;
		}

		int x0 = -4;
		int pw = c.localW() + 9;
		int r = cfg.cornerRadius + 2;
		if (c.tabs()) {
			pose.transformPosition(x0, 0f, v);
			pose.transformPosition(x0 + pw, 0f, v2);
			panelL = Math.round(v.x);
			panelR = Math.round(v2.x);
			pose.transformPosition(x0, top + Math.max(0, ph), v);
			panelB = ph > 0 ? Math.round(v.y) : -1;
		}
		if (ph > 0) {
			if (dev.skyglass.gui.Theme.classic()) Glass.rect(g, x0, top, x0 + pw, top + ph, Glass.mulAlpha(0x66000000, open)); // as Minecraft's own chat
			else { // 2.3: the website's glass; 25.12.2026: with the light every card has, quieter
				Glass.surface(g, x0, top, pw, ph, r, open, 0);
				dev.skyglass.ui.Lux.air(g, x0, top, pw, ph, Math.min(r, Math.min(pw, ph) / 2f), cfg.accent, 0.7f, open);
			}
		}
		if (!c.tabs()) return;

		// ---- tabs, with a pill that glides to the active one
		int th = 14;
		int ty = top - th - 3;
		int tx = x0;
		int[] xs = new int[TABS.length];
		int[] ws = new int[TABS.length];
		for (ChatChannel ch : TABS) {
			xs[ch.ordinal()] = tx;
			ws[ch.ordinal()] = tabWidth(font, ch);
			tx += ws[ch.ordinal()] + 3;
		}
		int ai = active.ordinal();
		if (pillX < 0f) {
			pillX = xs[ai];
			pillW = ws[ai];
			pillColor = 0xFF000000 | tabColor(active);
		} else {
			float k = 1f - (float) Math.exp(-c.dt() * 20f);
			pillX += (xs[ai] - pillX) * k;
			pillW += (ws[ai] - pillW) * k;
			pillColor = Glass.lerp(pillColor, 0xFF000000 | tabColor(active), k) | 0xFF000000;
		}
		// 2.3: one glass track for all tabs (a segmented control), the chosen one a pill that glides inside it
		Glass.surface(g, xs[0] - 2, ty - 2, tx - 3 - xs[0] + 4, th + 4, (th + 4) / 2, open, 0);
		for (ChatChannel ch : TABS) {
			int i = ch.ordinal();
			boolean hov = Glass.inside((int) lx, (int) ly, xs[i], ty, ws[i], th);
			float hv = anim.toward("tab" + i, hov);
			if (hv > 0.01f && ch != active) Glass.round(g, xs[i], ty, ws[i], th, th / 2, Glass.mulAlpha(Glass.argb(Math.round(0x1C * hv), 0xFFFFFF), open));
		}
		int pc = pillColor & 0xFFFFFF;
		Glass.shape(g, pillX, ty, pillW, th, th / 2f, (px, py) -> Glass.mulAlpha(Glass.lerp(Glass.argb(0x70, pc), Glass.argb(0x40, pc), (py - ty) / th), open));
		Glass.stroke(g, pillX, ty, pillW, th, th / 2f, (px, py) -> Glass.mulAlpha(Glass.argb(0xD0, Glass.lighten(pc, 0.2f)), open));
		for (ChatChannel ch : TABS) {
			int i = ch.ordinal();
			boolean on = ch == active;
			float hv = anim.toward("tab" + i, Glass.inside((int) lx, (int) ly, xs[i], ty, ws[i], th));
			int textX = xs[i] + 7;
			if (ch != ChatChannel.ALL) {
				Glass.round(g, xs[i] + 6, ty + 5, 4, 4, 2, Glass.mulAlpha(Glass.argb(on ? 0xFF : 0xC0, ch.color), open));
				textX += 7;
			}
			int tc = on ? 0xFFFFFFFF : Glass.lerp(0xFFC9D4E4, 0xFFFFFFFF, hv);
			Glass.text(g, font, ch.label, textX, ty + 3, Glass.mulAlpha(tc, open));
			pose.transformPosition(xs[i], ty, v);
			pose.transformPosition(xs[i] + ws[i], ty + th, v2);
			tabRect[i][0] = v.x;
			tabRect[i][1] = v.y;
			tabRect[i][2] = v2.x - v.x;
			tabRect[i][3] = v2.y - v.y;
		}
		tabsValid = true;

		ChatChannel hoveredTab = null;
		for (ChatChannel ch : TABS) {
			double[] rect = tabRect[ch.ordinal()];
			if (c.mouseX() >= rect[0] && c.mouseY() >= rect[1] && c.mouseX() < rect[0] + rect[2] && c.mouseY() < rect[1] + rect[3]) {
				hoveredTab = ch;
				break;
			}
		}
		if (hoveredTab != null) {
			g.requestCursor(com.mojang.blaze3d.platform.cursor.CursorTypes.POINTING_HAND);
			List<Component> tip = new java.util.ArrayList<>();
			tip.add(Component.literal(hoveredTab.label + " chat").withStyle(net.minecraft.ChatFormatting.WHITE));
			tip.add(Component.literal(hoveredTab.description).withStyle(net.minecraft.ChatFormatting.GRAY));
			if (hoveredTab.command != null && cfg.chatSwitchChannel) {
				tip.add(Component.literal((hoveredTab == ChatChannel.COOP ? "You write with /" : "Click: /") + hoveredTab.command).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
			}
			g.setComponentTooltipForNextFrame(font, tip, c.mouseX(), c.mouseY());
		}
	}

	/** After the chat was drawn: when there were no lines (an empty tab) the tabs still have to show, so they are drawn here. */
	public static void finish(GuiGraphicsExtractor g, Font font, ChatComponent.ChatGraphicsAccess access) {
		if (!(access instanceof GlassChatAccess glass)) return;
		glass.abandon();
		Chrome c = glass.pendingChrome();
		if (c == null || !c.tabs()) return;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.scale(c.s(), c.s());
		pose.translate(4f + PAD_X, padY());
		drawChromeAt(g, font, c, c.bottom() - 5, 0);
		pose.popMatrix();
	}

	/**
	 * The glass bar behind the vanilla input box (called instead of the vanilla dark rectangle). It is exactly as wide as the chat
	 * panel, so it follows the chat width from the Minecraft settings. Returns {left, right, width reserved for the channel label}.
	 */
	/**
	 * Where a panel above the input bar goes so that it keeps the chat's own margins: its left edge where the chat's glass starts, its foot
	 * as far above the bar as the chat's glass is. {left, foot}; null while the chat has not been drawn on this screen.
	 */
	public static int[] aboveBar() {
		if (!tabsValid || panelR <= panelL || barTop < 0) return null;
		int gap = panelB > 0 && panelB < barTop ? barTop - panelB : 4;
		return new int[] {panelL, barTop - gap};
	}

	public static int[] drawInputBar(GuiGraphicsExtractor g, Font font, int x0, int y0, int x1, int y1) {
		GlassConfig cfg = GlassConfig.get();
		if (panelR > panelL) { // the chat has been drawn: match it
			x0 = panelL;
			x1 = panelR;
		}
		float open = Anim.easeOut((System.currentTimeMillis() - openAt) / 220f);
		int w = x1 - x0;
		int h = y1 - y0;
		barTop = y0;
		boolean routed = cfg.chatSwitchChannel && active.command != null;
		// 2.3: the website's glass, its edge in the accent colour (or the channel's) while you type
		int edge = routed ? Glass.argb(0xB4, tabColor(active)) : Glass.argb(0x90, cfg.accent);
		Glass.surface(g, x0, y0, w, h, Math.min(h / 2, 7), open, edge);
		int reserve = 0;
		if (routed) {
			String t = active.label;
			int tx = x1 - font.width(t) - 7;
			Glass.round(g, tx - 7, y0 + 4, 4, 4, 2, Glass.mulAlpha(Glass.argb(0xFF, active.color), open));
			Glass.text(g, font, t, tx, y0 + 2, Glass.mulAlpha(Glass.argb(0xFF, active.color), open));
			reserve = font.width(t) + 14;
		}
		return new int[] {x0, x1, reserve};
	}
}
