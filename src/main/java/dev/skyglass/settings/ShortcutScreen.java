package dev.skyglass.settings;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.chat.Aliases;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The small sheet behind "Add a key" and the shortcuts of Settings > Keys (1.59.39, asked for: your own keys and short commands in the
 * app - until then only {@code /sg bind} and {@code /sg alias}).
 * <ul>
 * <li><b>A key:</b> type the command it sends, Enter, then press the key (Esc: set it later - the row is there).</li>
 * <li><b>A shortcut:</b> the short word and what it sends ("/h" sends "/hub"); an existing one can be changed or removed.</li>
 * </ul>
 * Tab changes the field, Enter goes on, Esc closes. Closing opens the settings again on the same page, with the list as it is now.
 */
final class ShortcutScreen extends Screen {
	enum Mode {
		KEY, SHORTCUT
	}

	private static final int H_FIELD = 1, H_CANCEL = 2, H_OK = 3, H_REMOVE = 4;
	private static final int W = 250, FIELD_H = 18, MAX = 96;

	private final Screen parent;
	private final Mode mode;
	/** The shortcut that is being changed (its short word), or null for a new one. */
	private final String editing;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	/** A shortcut: the short word and the command. A key: only the command (the second). */
	private final String[] text = {"", ""};
	private int focus;
	/** A key's second step: the command is typed, the next key pressed is its key. */
	private boolean waitingKey;
	private String error = "";

	ShortcutScreen(Screen parent, Mode mode, String editing) {
		super(Component.literal(mode == Mode.KEY ? "New key" : "Shortcut"));
		this.parent = parent;
		this.mode = mode;
		this.editing = editing;
		if (mode == Mode.KEY) focus = 1;
		else if (editing != null) {
			text[0] = editing;
			String c = GlassConfig.get().aliases.get(editing);
			text[1] = c == null ? "" : c;
			focus = 1;
		}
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
		boolean two = mode == Mode.SHORTCUT;
		int n = two ? 2 : 1;
		int h = 42 + n * FIELD_H + (n - 1) * 18 + 6 + 12 + 6 + 28; // title, fields with their labels, the line under them, buttons
		int x = (width - W) / 2, y = (height - h) / 2 - 10;
		boolean caret = (System.currentTimeMillis() / 530) % 2 == 0;
		int bw = editing != null ? (W - 36) / 3 : (W - 30) / 2, by = y + h - 28;
		String title = mode == Mode.KEY ? "New key" : editing == null ? "New shortcut" : "Shortcut";
		String ok = mode == Mode.KEY ? "Next" : editing == null ? "Add" : "Save";
		Glass.begin();
		try {
			Glass.shadow(g, x, y, W, h, 12, 8, 0x90);
			Glass.round(g, x, y, W, h, 12, 0xFA2C2C30, 0xFC242428);
			Glass.outline(g, x, y, W, h, 12, 0x26FFFFFF);
			texts.add(title, x + (W - font.width(title)) / 2, y + 14, Ui.LABEL);
			int fy = y + 42;
			if (two) {
				field(g, mx, my, x + 14, fy, 0, "Short word", "h", caret);
				fy += FIELD_H + 18;
			}
			field(g, mx, my, x + 14, fy, 1, two ? "Sends" : "Command", two ? "hub" : "warp hub", caret);
			fy += FIELD_H + 6;
			if (waitingKey) {
				String s = "Press the key for /" + command() + "  ·  Esc: later";
				texts.add(Texts.fit(font, s, W - 28), x + 14, fy, Ui.argb(0xFF, Ui.accent()));
			} else if (!error.isEmpty()) texts.add(Texts.fit(font, error, W - 28), x + 14, fy, Ui.argb(0xFF, Ui.RED));
			int bx = x + 12;
			Controls.button(g, font, texts, bx, by, bw, 18, "Cancel", Controls.Style.GRAY, motion.fade("cancel", inside(mx, my, bx, by, bw, 18), 10f), 1f);
			hits.add(bx, by, bw, 18, H_CANCEL, 0, null);
			if (editing != null) {
				bx += bw + 6;
				Controls.button(g, font, texts, bx, by, bw, 18, "Remove", Controls.Style.DESTRUCTIVE, motion.fade("remove", inside(mx, my, bx, by, bw, 18), 10f), 1f);
				hits.add(bx, by, bw, 18, H_REMOVE, 0, null);
			}
			bx = x + W - 12 - bw;
			Controls.button(g, font, texts, bx, by, bw, 18, ok, Controls.Style.FILLED, motion.fade("ok", inside(mx, my, bx, by, bw, 18), 10f), waitingKey ? 0.5f : 1f);
			hits.add(bx, by, bw, 18, H_OK, 0, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	/** One field with its small label over it: a "/" in grey, the text (or a grey example), the caret while it has the focus. */
	private void field(GuiGraphicsExtractor g, int mx, int my, int x, int y, int index, String label, String example, boolean caret) {
		int w = W - 28;
		texts.add(label, x, y - 11, Ui.SECONDARY);
		boolean focused = focus == index && !waitingKey;
		Glass.round(g, x, y, w, FIELD_H, Ui.R_CONTROL, Glass.lerp(Ui.CONTROL, Ui.CONTROL_HOT, motion.fade("field" + index, focused || inside(mx, my, x, y, w, FIELD_H), 10f)));
		if (focused) Glass.outline(g, x - 1, y - 1, w + 2, FIELD_H + 2, Ui.R_CONTROL + 1, Ui.argb(0x90, Ui.accent()));
		int ty = y + (FIELD_H - 8) / 2, tx = x + 7;
		texts.add("/", tx, ty, Ui.TERTIARY);
		tx += font.width("/") + 1;
		String t = text[index];
		if (t.isEmpty()) texts.add(example, tx, ty, Ui.TERTIARY);
		else {
			t = Texts.fit(font, t, w - 24);
			texts.add(t, tx, ty, Ui.LABEL);
		}
		if (focused && caret) {
			int cx = tx + (text[index].isEmpty() ? 0 : font.width(t) + 1);
			Glass.rect(g, cx, y + 4, cx + 1, y + FIELD_H - 4, Ui.argb(0xD0, Ui.accent()));
		}
		hits.add(x, y, w, FIELD_H, H_FIELD, index, null);
	}

	// ================================================================================================ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		int i = hits.find(e.x(), e.y());
		if (i < 0) return super.mouseClicked(e, doubleClick);
		switch (hits.kind(i)) {
			case H_FIELD -> {
				if (!waitingKey) focus = hits.index(i);
			}
			case H_CANCEL -> close();
			case H_OK -> submit();
			case H_REMOVE -> {
				Aliases.remove(editing);
				close();
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int k = e.key();
		if (waitingKey) { // the key for the command (Esc: the row is there without one, to be set later)
			GlassConfig.get().keybinds.put(command(), k == InputConstants.KEY_ESCAPE ? -1 : dev.skyglass.util.Mc.saved(k));
			GlassConfig.save();
			close();
			return true;
		}
		if (k == InputConstants.KEY_ESCAPE) {
			close();
			return true;
		}
		if (k == InputConstants.KEY_TAB && mode == Mode.SHORTCUT) focus = 1 - focus;
		else if (e.isConfirmation()) {
			if (mode == Mode.SHORTCUT && focus == 0 && text[1].isEmpty()) focus = 1;
			else submit();
		} else if (k == InputConstants.KEY_BACKSPACE) {
			String t = text[focus];
			if (e.hasControlDown()) text[focus] = "";
			else if (!t.isEmpty()) text[focus] = t.substring(0, t.offsetByCodePoints(t.length(), -1));
			error = "";
		} else if (e.isPaste()) {
			String clip = minecraft.keyboardHandler.getClipboard();
			if (clip != null) for (int cp : clip.replace('\n', ' ').strip().codePoints().toArray()) type(cp);
		}
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (waitingKey || !e.isAllowedChatCharacter()) return true;
		for (int cp : e.codepointAsString().codePoints().toArray()) type(cp);
		return true;
	}

	/** One typed character: no slash in front (it is drawn), no spaces in the short word, at most {@link #MAX} characters. */
	private void type(int cp) {
		if (!net.minecraft.util.StringUtil.isAllowedChatCharacter(cp)) return;
		String t = text[focus];
		if (cp == '/' && t.isEmpty()) return;
		if (focus == 0 && (cp == ' ' || cp == '/')) return;
		if (t.length() >= (focus == 0 ? 24 : MAX)) return;
		text[focus] = t + new String(Character.toChars(cp));
		error = "";
	}

	private String command() {
		String c = text[1].strip();
		return c.startsWith("/") ? c.substring(1) : c;
	}

	/** Enter or the right button: a key goes on to "press the key", a shortcut is stored. */
	private void submit() {
		if (waitingKey) return;
		if (command().isEmpty()) {
			error = "Which command should it send?";
			focus = 1;
			return;
		}
		if (mode == Mode.KEY) {
			waitingKey = true;
			return;
		}
		String word = text[0].strip().toLowerCase(Locale.ROOT);
		if (word.isEmpty()) {
			error = "Which short word?";
			focus = 0;
			return;
		}
		String why = Aliases.set(word, command());
		if (why != null) {
			error = why;
			focus = 0;
			return;
		}
		if (editing != null && !editing.equals(word)) Aliases.remove(editing); // its short word was changed: the old one goes
		close();
	}

	@Override
	public void onClose() {
		close();
	}

	/** Back to the settings - opened anew, so the page shows the keys and shortcuts as they are now. */
	private void close() {
		minecraft.gui.setScreen(parent instanceof SettingsScreen s ? s.reopened() : parent);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}
}
