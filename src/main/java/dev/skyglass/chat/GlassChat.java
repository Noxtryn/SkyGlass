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
	private static float pillX = -1f;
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
		ChatChannel ch = ChatClassifier.classify(c.getString(), () -> firstColor(c));
		channels.put(c, ch);
		return ch;
	}

	private static int firstColor(Component c) {
		Optional<Integer> color = c.visit((style, text) -> text.isBlank() ? Optional.empty()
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
		if (ch.command == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		if (now - lastCommand < 350) return;
		lastCommand = now;
		ServerData sd = mc.getCurrentServer();
		boolean hypixel = sd != null && sd.ip != null && sd.ip.toLowerCase(Locale.ROOT).contains("hypixel");
		if (!hypixel) {
			SkyGlass.LOGGER.info("[chat] would send /{} (not connected to Hypixel)", ch.command);
			return;
		}
		mc.player.connection.sendCommand(ch.command);
	}

	/** The chat line under the mouse in the last frame of the open chat, or null (Ctrl+click copies its message). */
	private static GuiMessage.Line hoveredLine;
	private static long hoveredAt;

	static void hovered(GuiMessage.Line l) {
		hoveredLine = l;
		hoveredAt = System.currentTimeMillis();
	}

	/** Ctrl+click on a chat line (1.55.3): the whole message goes to the clipboard, without colours; true when it did. */
	public static boolean copy(int button, boolean ctrl) {
		GuiMessage.Line l = hoveredLine;
		if (!GlassConfig.get().chatCopy || button != 0 || !ctrl || l == null || System.currentTimeMillis() - hoveredAt > 500) return false;
		String text = l.parent().content().getString().strip();
		if (text.isEmpty()) return false;
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
		dev.skyglass.gui.LuckShow.pop("Copied", 0x8FE3D6, null);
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
		shift *= (float) Math.exp(-dt * 13f);
		if (shift < 0.25f || !anims) shift = 0f;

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
				float t = (now - b) / 300f;
				if (t < 1f) {
					float e = Anim.easeOut(t);
					dx[i] = -(1f - e) * 22f;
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
		}
		if (ph > 0) {
			int a = Math.round(255 * Math.min(0.92f, 0.28f + dev.skyglass.gui.Theme.opacity() * 0.85f) * open);
			Glass.round(g, x0, top, pw, ph, r, Glass.argb(a, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.10f)), Glass.argb(a, dev.skyglass.gui.Theme.tint()));
			Glass.round(g, x0 + 1, top + 1, pw - 2, Math.min(ph / 4, 34), r - 1, Glass.mulAlpha(0x26FFFFFF, open), Glass.mulAlpha(0x04FFFFFF, open));
			Glass.outline(g, x0, top, pw, ph, r, Glass.mulAlpha(0x46FFFFFF, open));
			g.fill(x0 + r + 1, top + 1, x0 + pw - r - 1, top + 2, Glass.mulAlpha(Glass.argb(0x66, tabColor(active)), open));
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
		for (ChatChannel ch : TABS) {
			int i = ch.ordinal();
			boolean hov = Glass.inside((int) lx, (int) ly, xs[i], ty, ws[i], th);
			float hv = anim.toward("tab" + i, hov);
			int base = Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.12f);
			Glass.round(g, xs[i], ty, ws[i], th, 7, Glass.mulAlpha(Glass.lerp(Glass.argb(0x9A, base), Glass.argb(0xB8, Glass.lighten(base, 0.18f)), hv), open),
					Glass.mulAlpha(Glass.lerp(Glass.argb(0x86, dev.skyglass.gui.Theme.tint()), Glass.argb(0xA0, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.12f)), hv), open));
			Glass.outline(g, xs[i], ty, ws[i], th, 7, Glass.mulAlpha(Glass.lerp(0x3CFFFFFF, Glass.argb(0xB0, tabColor(ch)), hv), open));
		}
		int pc = pillColor & 0xFFFFFF;
		Glass.round(g, Math.round(pillX), ty, Math.round(pillW), th, 7, Glass.mulAlpha(Glass.argb(0xC8, Glass.lerp(0xFF000000 | pc, 0xFF0C1424, 0.30f)), open),
				Glass.mulAlpha(Glass.argb(0xA0, Glass.lerp(0xFF000000 | pc, 0xFF0C1424, 0.55f)), open));
		Glass.outline(g, Math.round(pillX), ty, Math.round(pillW), th, 7, Glass.mulAlpha(Glass.argb(0xFF, pc), open));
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
				tip.add(Component.literal("Click: /" + hoveredTab.command).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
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
	public static int[] drawInputBar(GuiGraphicsExtractor g, Font font, int x0, int y0, int x1, int y1) {
		GlassConfig cfg = GlassConfig.get();
		if (panelR > panelL) { // the chat has been drawn: match it
			x0 = panelL;
			x1 = panelR;
		}
		float open = Anim.easeOut((System.currentTimeMillis() - openAt) / 220f);
		int a = Math.round(255 * Math.min(0.92f, 0.28f + dev.skyglass.gui.Theme.opacity() * 0.85f) * open);
		int w = x1 - x0;
		int h = y1 - y0;
		Glass.round(g, x0, y0, w, h, 5, Glass.argb(a, Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.10f)), Glass.argb(a, dev.skyglass.gui.Theme.tint()));
		boolean routed = cfg.chatSwitchChannel && active.command != null;
		int edge = routed ? Glass.argb(0xB4, tabColor(active)) : 0x4DFFFFFF;
		Glass.outline(g, x0, y0, w, h, 5, Glass.mulAlpha(edge, open));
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
