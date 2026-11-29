package dev.skyglass.chat;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Sits between vanilla's chat layout and the real drawing: swaps the dark per-line rectangles for glass, and moves / fades
 * single lines for the message animations. The layout itself stays vanilla's, so hover, clicks and scrolling keep working.
 */
final class GlassChatAccess implements ChatComponent.ChatGraphicsAccess {
	private final ChatComponent.ChatGraphicsAccess out;
	private final GuiGraphicsExtractor g;
	private final Font font;
	private final ChatComponent.DisplayMode mode;
	private final int bottom;
	private final int lineH;
	private final int scroll;
	private final List<GuiMessage.Line> trimmed;
	private final int n;
	private final float[] dx;
	private final float[] dy;
	private final float[] am;
	private final float open;
	private final boolean hudOverlay;
	private final GlassChat.Chrome chrome;
	private boolean flushed;
	private boolean chromeDrawn;
	private boolean any;
	private int minY0 = Integer.MAX_VALUE;
	private int maxY1 = Integer.MIN_VALUE;
	/** Per-line extras (chips, edge bars) are only recorded in the background pass and drawn once the panel is down. */
	private final List<Runnable> pending = new ArrayList<>();
	private final Map<FormattedCharSequence, Integer> byText = new IdentityHashMap<>();

	GlassChatAccess(ChatComponent.ChatGraphicsAccess out, GuiGraphicsExtractor g, Font font, ChatComponent.DisplayMode mode, int bottom,
			int lineH, int scroll, List<GuiMessage.Line> trimmed, int n, float[] dx, float[] dy, float[] am, float open, boolean hudOverlay, GlassChat.Chrome chrome) {
		this.out = out;
		this.g = g;
		this.font = font;
		this.mode = mode;
		this.bottom = bottom;
		this.lineH = Math.max(1, lineH);
		this.scroll = scroll;
		this.trimmed = trimmed;
		this.n = n;
		this.dx = dx;
		this.dy = dy;
		this.am = am;
		this.open = open;
		this.hudOverlay = hudOverlay;
		this.chrome = chrome;
		for (int i = 0; i < n; i++) byText.put(trimmed.get(scroll + i).content(), i);
	}

	/** The panel/tabs that have not been drawn (no line was drawn), or null. */
	GlassChat.Chrome pendingChrome() {
		return chromeDrawn ? null : chrome;
	}

	/**
	 * Called when the text pass starts: every line background has been seen by now, so the panel is put exactly around what vanilla
	 * is really drawing (however many lines that are, and wherever other mods moved them), and then the recorded extras go on top.
	 */
	private void flush() {
		if (flushed) return;
		flushed = true;
		if (chrome != null && any) {
			chromeDrawn = true;
			GlassChat.drawChromeAt(g, font, chrome, minY0 - 5, maxY1 - minY0 + 10);
		}
		for (Runnable r : pending) r.run();
		pending.clear();
	}

	/** Nothing of the text pass ever came (no lines at all): drop what was recorded. */
	void abandon() {
		flushed = true;
		pending.clear();
	}

	@Override
	public void updatePose(Consumer<Matrix3x2f> pose) {
		out.updatePose(pose);
		float oy = GlassChat.padY();
		out.updatePose(m -> m.translate(GlassChat.PAD_X, oy));
	}

	@Override
	public void fill(int x0, int y0, int x1, int y1, int color) {
		if (chrome != null && x0 >= chrome.localW() + 4) { // vanilla's scroll bar sits on the panel's border: a slim glass thumb inside instead
			if (x1 - x0 == 2) drawScrollThumb(y0, y1, color);
			return;
		}
		if (x0 != -4) { // the rest (e.g. the "messages queued" strip) stays vanilla
			out.fill(x0, y0, x1, y1, color);
			return;
		}
		any = true;
		minY0 = Math.min(minY0, y0);
		maxY1 = Math.max(maxY1, y1);
		int i = Math.round((float) (bottom - y1) / lineH);
		if (i < 0 || i >= n) return;
		GuiMessage.Line l = trimmed.get(scroll + i);
		float a = am[i];
		int ox = Math.round(dx[i]);
		int oy = Math.round(dy[i]);
		int h = y1 - y0;
		boolean chip = !mode.foreground && !hudOverlay; // closed chat without the panel: a small glass chip that hugs each line
		ChatChannel ch = GlassChat.channelOf(l.parent().content());
		boolean edge = ch == ChatChannel.PARTY || ch == ChatChannel.GUILD; // a thin channel-coloured edge
		// 2.3: the line under the mouse (last frame) gets a soft glass highlight
		boolean hover = mode.foreground && GlassChat.isHovered(l);
		if (!chip && !edge && !hover) return;
		pending.add(() -> {
			if (hover) Glass.round(g, -3 + ox, y0 + oy, chrome != null ? chrome.localW() + 6 : font.width(l.content()) + 8, h, 3, Glass.argb(Math.round(0x16 * a), 0xFFFFFF));
			if (chip) {
				GlassConfig c = GlassConfig.get();
				int bg = Math.min(255, Math.round((color >>> 24) * 1.35f));
				int tw = font.width(l.content());
				int cw = ((tw + 14) / 6 + 1) * 6; // widths in steps of 6 so the cached corner masks get reused
				Glass.round(g, -4 + ox, y0 + oy, cw, h, 3, Glass.argb(Math.round(bg * a * 0.95f), Glass.lighten(dev.skyglass.gui.Theme.tint(), 0.10f)),
						Glass.argb(Math.round(bg * a), dev.skyglass.gui.Theme.tint()));
			}
			if (edge) Glass.round(g, -3 + ox, y0 + oy + 1, 2, Math.max(2, h - 2), 1, Glass.argb(Math.round(0xE0 * a), ch.color));
		});
	}

	/** The scroll thumb, drawn in the gutter right of the text and inside the panel; warm while new messages arrived below. */
	private void drawScrollThumb(int ya, int yb, int vanillaColor) {
		GlassConfig c = GlassConfig.get();
		int top = Math.min(ya, yb);
		int bot = Math.max(ya, yb);
		int x = chrome.localW() + 1;
		float o = Math.max(0.35f, chrome.open());
		boolean fresh = (vanillaColor & 0xFFFFFF) == 0xCC3333; // vanilla marks "new messages below" in red
		int rgb = fresh ? 0xFFB347 : c.accent;
		if (minY0 != Integer.MAX_VALUE) Glass.round(g, x, minY0, 2, maxY1 - minY0, 1, Glass.mulAlpha(0x16FFFFFF, o));
		int a = Math.round(((vanillaColor >>> 24) > 128 ? 0xD8 : 0x90) * o);
		Glass.round(g, x, top, 2, Math.max(4, bot - top), 1, Glass.argb(a, rgb));
	}

	@Override
	public boolean handleMessage(int y, float alpha, FormattedCharSequence text) {
		flush();
		Integer idx = byText.get(text);
		if (idx == null) return out.handleMessage(y, alpha, text);
		int i = idx;
		float ox = dx[i];
		float oy = dy[i];
		boolean moved = ox != 0f || oy != 0f;
		if (moved) out.updatePose(m -> m.translate(ox, oy));
		boolean hovered = out.handleMessage(y, alpha * am[i], text);
		if (moved) out.updatePose(m -> m.translate(-ox, -oy));
		if (hovered && mode.foreground) GlassChat.hovered(trimmed.get(scroll + i)); // for Ctrl+click: copy
		return hovered;
	}

	@Override
	public void handleTag(int x0, int y0, int x1, int y1, float alpha, GuiMessageTag tag) {
		out.handleTag(x0, y0, x1, y1, alpha, tag);
	}

	@Override
	public void handleTagIcon(int x, int y, boolean hovered, GuiMessageTag tag, GuiMessageTag.Icon icon) {
		out.handleTagIcon(x, y, hovered, tag, icon);
	}

	/** Same shift as the drawing gets while the chat is open, so clicks and hover land where the text is drawn. */
	static final class ClickAlign implements ChatComponent.ChatGraphicsAccess {
		private final ChatComponent.ChatGraphicsAccess out;

		ClickAlign(ChatComponent.ChatGraphicsAccess out) {
			this.out = out;
		}

		@Override
		public void updatePose(Consumer<Matrix3x2f> pose) {
			out.updatePose(pose);
			out.updatePose(m -> m.translate(GlassChat.PAD_X, GlassChat.padY()));
		}

		@Override
		public void fill(int x0, int y0, int x1, int y1, int color) {
			out.fill(x0, y0, x1, y1, color);
		}

		@Override
		public boolean handleMessage(int y, float alpha, FormattedCharSequence text) {
			return out.handleMessage(y, alpha, text);
		}

		@Override
		public void handleTag(int x0, int y0, int x1, int y1, float alpha, GuiMessageTag tag) {
			out.handleTag(x0, y0, x1, y1, alpha, tag);
		}

		@Override
		public void handleTagIcon(int x, int y, boolean hovered, GuiMessageTag tag, GuiMessageTag.Icon icon) {
			out.handleTagIcon(x, y, hovered, tag, icon);
		}
	}
}
