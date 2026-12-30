package dev.skyglass.overlay;
import dev.skyglass.DemoScreens;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Rarity;
import dev.skyglass.finder.ItemFinder;
import dev.skyglass.gui.Fx;
import dev.skyglass.gui.Letters;
import dev.skyglass.gui.QuadBatch;
import dev.skyglass.gui.Theme;
import dev.skyglass.util.Mc;
import net.minecraft.world.inventory.Slot;

import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Anim;
import dev.skyglass.gui.Glass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class of all glass overlays. An overlay replaces the rendering of one vanilla {@link ContainerScreen} while
 * the real menu keeps running underneath, so every click is still a normal server-backed container click.
 */
public abstract class Overlay {
	protected final Minecraft mc = Minecraft.getInstance();
	protected final Font font = mc.font;
	public final ContainerScreen screen;
	public final ChestMenu menu;
	public final ScreenKind.Match match;
	protected final Anim anim = new Anim();
	protected final List<Hit> hits = new ArrayList<>();
	protected int mouseX, mouseY;
	/** User pressed "Vanilla": draw the original screen instead. */
	public boolean vanilla;
	/** An exception was thrown while rendering: stay out of the way. */
	public boolean broken;
	/** When any overlay was drawn last: one that follows right after another - the menu's next page - stands there at once, only the first one comes in. */
	private static long drawnAt;
	private final long openedAt = System.currentTimeMillis() - (System.currentTimeMillis() - drawnAt < 600 ? 60_000 : 0);

	/** When the overlay opened (for the cards coming in one after the other). */
	protected long openedAt() {
		return openedAt;
	}

	/** A card coming in: from 0.9 to full size with a little overshoot, {@code index} by {@code index} a moment later. */
	protected float appear(int index) {
		float t = Math.min(1f, Math.max(0f, (System.currentTimeMillis() - openedAt - index * 22L) / 220f));
		if (t >= 1f || !GlassConfig.get().menuMoments || !dev.skyglass.gui.Fx.light()) return 1f;
		float c1 = 1.70158f, c3 = c1 + 1;
		return 0.9f + 0.1f * (1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2));
	}

	/** The finer look of storage, wardrobe and equipment ({@link OverlayStyle}, 4.29). */
	protected boolean premium() {
		return false;
	}

	/** Height of the head of an overlay ({@link #drawHead}). */
	protected static final int HEAD_H = 26;

	/**
	 * The head of an overlay in the SkyGlass style: a picture, the title big, a quiet line on the right (what is equipped, how many pages)
	 * and the cards' scale line under it (Classic: a fine line).
	 */
	protected void drawHead(GuiGraphicsExtractor g, int x, int y, int w, ItemStack icon, String title, String right) {
		if (premium()) {
			OverlayStyle.header(g, font, x, y, w, icon, title, right, false);
			return;
		}
		GlassConfig cfg = GlassConfig.get();
		int accent = cfg.accent & 0xFFFFFF;
		boolean shadow = !dev.skyglass.gui.Theme.classic();
		float big = 1.3f;
		if (icon != null) dev.skyglass.gui.ItemPictures.item(g, icon, x + 8, y + 5);
		g.pose().pushMatrix();
		g.pose().translate(x + 29, y + 9);
		g.pose().scale(big, big);
		g.text(font, title, 0, 0, 0xFFFFFFFF, shadow);
		g.pose().popMatrix();
		if (right != null && !right.isEmpty()) {
			String r = Glass.ellipsize(font, right, Math.max(40, w - 60 - Math.round(font.width(title) * big)));
			g.text(font, r, x + w - 10 - font.width(r), y + 10, Glass.argb(0xB0, 0xC9D3E3), shadow);
		}
		Glass.scale(g, x + 8, y + HEAD_H - 3, w - 16, accent, 1f);
	}

	/** Scales what is drawn next around a card's middle (pair with {@code g.pose().popMatrix()}). */
	protected static void scaleAround(GuiGraphicsExtractor g, float cx, float cy, float s) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(s, s);
		g.pose().translate(-cx, -cy);
	}
	private long lastCommand;

	protected Overlay(ContainerScreen screen, ScreenKind.Match match) {
		this.screen = screen;
		this.menu = screen.getMenu();
		this.match = match;
	}

	// ------------------------------------------------------------------------------------------ lifecycle -------

	public abstract void extract(GuiGraphicsExtractor g, int mx, int my);

	public void tick() {
	}

	/** Where its panel stands when it leaves the rest of the screen to the game: {left, top, width, height}. Null: it takes the whole screen. */
	public int[] box() {
		return null;
	}

	public void removed() {
		Scroll bar = scroll();
		if (bar != null) bar.release();
	}

	/** Where its list stands, when it has one that can be longer than the window: the wheel and the bar at its side move it. */
	protected Scroll scroll() {
		return null;
	}

	// ------------------------------------------------------------------------------------------ hit testing -----

	@FunctionalInterface
	public interface ClickAction {
		void click(int button, boolean shift, boolean ctrl);
	}

	/** An interactive rectangle registered while rendering; topmost (last added) wins. */
	public static final class Hit {
		public final int x, y, w, h;
		public ClickAction action;
		public int slot = -1;
		public ItemStack tip = ItemStack.EMPTY;
		public List<Component> tipLines;

		public Hit(int x, int y, int w, int h) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}

		public Hit onClick(ClickAction a) {
			this.action = a;
			return this;
		}

		public Hit slot(int slot) {
			this.slot = slot;
			return this;
		}

		public Hit tip(ItemStack s) {
			this.tip = s;
			return this;
		}

		public Hit tip(List<Component> lines) {
			this.tipLines = lines;
			return this;
		}
	}

	protected Hit addHit(int x, int y, int w, int h) {
		Hit hit = new Hit(x, y, w, h);
		hits.add(hit);
		return hit;
	}

	protected Hit hitAt(int px, int py) {
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (Glass.inside(px, py, h.x, h.y, h.w, h.h)) return h;
		}
		return null;
	}

	protected boolean hovered(int x, int y, int w, int h) {
		return Glass.inside(mouseX, mouseY, x, y, w, h);
	}

	// ------------------------------------------------------------------------------------------ frame helpers ----

	private boolean risen;

	/** Common start of a frame: backdrop, blur and bookkeeping. */
	protected void beginFrame(GuiGraphicsExtractor g, int mx, int my) {
		anim.frame();
		drawnAt = System.currentTimeMillis();
		hits.clear();
		mouseX = mx;
		mouseY = my;
		GlassConfig c = GlassConfig.get();
		if (styled.changed(Glass.hp(), Theme.classic(), Letters.on(), c.rarityBackground, c.rarityShowCommon, c.rarityOpacity, ItemFinder.active())) style++;
		dev.skyglass.gui.Theme.soften(g);
		float fade = Anim.easeOut((System.currentTimeMillis() - openedAt) / 140f);
		OverlayStyle.open = c.menuMoments && Fx.light() ? System.currentTimeMillis() - openedAt : Long.MAX_VALUE;
		if (premium()) OverlayStyle.backdrop(g, fade);
		else g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), Glass.argb(Math.round(110 * fade), 0x03060C), Glass.argb(Math.round(150 * fade), 0x01030A));
		risen = dev.skyglass.ui.Flow.begin(g, System.currentTimeMillis() - openedAt);
	}

	/** Common end of a frame: tooltip of the hovered hit and the item on the cursor. */
	protected void endFrame(GuiGraphicsExtractor g, int mx, int my) {
		dev.skyglass.ui.Flow.end(g, risen);
		risen = false;
		Hit h = hitAt(mx, my);
		ItemStack carried = menu.getCarried();
		if (carried.isEmpty() && h != null) {
			if (!h.tip.isEmpty()) {
				g.setTooltipForNextFrame(font, h.tip, mx, my);
			} else if (h.tipLines != null && !h.tipLines.isEmpty()) {
				g.setComponentTooltipForNextFrame(font, h.tipLines, mx, my);
			}
		}
		if (!carried.isEmpty()) {
			Matrix3x2fStack pose = g.pose();
			pose.pushMatrix();
			pose.translate(mx - 8, my - 8);
			dev.skyglass.gui.ItemPictures.item(g, font, carried, 0, 0);
			pose.popMatrix();
		}
	}

	/** Draws an item scaled to {@code size} pixels, on its rarity tile. */
	protected void drawStack(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float size) {
		drawStack(g, stack, x, y, size, true);
	}

	/** The rarity tile under an item (alone, so a whole grid of tiles can go to the game as one element before the items). */
	protected static void stackTile(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float size) {
		if (stack.isEmpty()) return;
		int box = Math.round(size);
		if (dev.skyglass.finder.ItemFinder.tile(g, stack, x - 1, y - 1, box + 2, box + 2)) return; // the item finder's rainbow (6.12.2026)
		dev.skyglass.data.Rarity.paint(g, stack, x - 1, y - 1, box + 2, box + 2);
	}

	protected void drawStack(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size, boolean tile) {
		if (stack.isEmpty()) return;
		if (tile) stackTile(g, stack, Math.round(x), Math.round(y), size);
		float to = sharp(size), px = Glass.hp(), s = to / 16f;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(Math.round((x + (size - to) / 2) / px) * px, Math.round((y + (size - to) / 2) / px) * px);
		pose.scale(s, s);
		dev.skyglass.gui.ItemPictures.item(g, font, stack, 0, 0);
		pose.popMatrix();
	}

	/** The nearest size at which each of an item's sixteen pixels is a whole number of screen pixels, so it stays as sharp as in the game's own menus. */
	protected static float sharp(float size) {
		float one = 16 * Glass.hp(), to = (float) Math.floor((size + 0.6f) / one) * one;
		return to >= size * 0.8f ? to : size;
	}

	/** Horizontal slot size for a slot height {@code cell}: slots get a bit wider than tall with the width setting. */
	public static int stride(int cell) {
		return Math.round(cell * (1f + (GlassConfig.get().widthScale - 1f) * 0.5f));
	}

	/** A small glass tile with an item symbol in it; {@code dim} greys the symbol out (unknown / not set). */
	protected void drawSymbolCell(GuiGraphicsExtractor g, int x, int y, int size, ItemStack stack, boolean dim, boolean hover) {
		drawSymbolCell(g, x, y, size, size, stack, dim, hover);
	}

	/** Same, as a (wide) rectangle; the item sits in the middle. */
	protected void drawSymbolCell(GuiGraphicsExtractor g, int x, int y, int w, int h, ItemStack stack, boolean dim, boolean hover) {
		if (premium()) {
			drawPiece(g, x, y, w, h, stack, dim, hover ? 1f : 0f);
			return;
		}
		Glass.cell(g, x, y, w, h, hover ? 1f : 0f);
		if (stack.isEmpty()) return;
		if (!dim && GlassConfig.get().softGlow && dev.skyglass.gui.Fx.full()) { // a soft glow of the item's rarity behind it, brighter under the mouse
			int rc = dev.skyglass.data.Rarity.colorOf(stack);
			if (rc >= 0) dev.skyglass.gui.Fx.sprite(g, dev.skyglass.gui.Fx.GLOW, x + w / 2f, y + h / 2f, Math.min(w, h) * 1.6f, rc & 0xFFFFFF, hover ? 0.42f : 0.2f);
		}
		int item = Math.min(w, h) - 2; // the symbol nearly fills its tile
		drawStack(g, stack, x + (w - item) / 2f, y + (h - item) / 2f, item, true);
		if (dim) Glass.round(g, x, y, w, h, 2, 0xA00A0F18);
	}

	/** One piece in the light of its rarity: storage, wardrobe and equipment ({@link OverlayStyle}). */
	private void drawPiece(GuiGraphicsExtractor g, int x, int y, int w, int h, ItemStack stack, boolean dim, float hover) {
		Glass.begin();
		try {
			OverlayStyle.slot(g, x, y, w, h, hover);
			if (!stack.isEmpty() && !dim && !dev.skyglass.finder.ItemFinder.tile(g, stack, x, y, w, h)) OverlayStyle.prize(g, stack, x, y, w, h);
		} finally {
			Glass.end(g);
		}
		int item = Math.min(w, h) - 2;
		drawStack(g, stack, x + (w - item) / 2f, y + (h - item) / 2f, item, false);
		if (dim && !stack.isEmpty()) Glass.round(g, x, y, w, h, 2, 0xA00A0F18);
	}

	/** Nine columns of slots: where they stand, how big they are, and the pixels between the last row and those above it (the hotbar). */
	public record Grid(int x, int y, int rows, int cellW, int cell, int split) {
		public int left(int i) {
			return x + i % 9 * cellW;
		}

		public int top(int i) {
			return y + i / 9 * cell + (i / 9 == rows - 1 ? split : 0);
		}
	}

	/** Whether something worked out before still holds: it was for these very values (26.12.2026: an overlay does not think its layout over in every frame). */
	protected static final class Since {
		private Object[] of;

		public Since() {
		}

		/** True when one of them is another now - or nothing was worked out yet; then it is for these from here on. */
		public boolean changed(Object... now) {
			if (java.util.Arrays.deepEquals(of, now)) return false;
			of = now;
			return true;
		}
	}

	private final Since styled = new Since();
	/** Another number whenever a setting changed that the colours of the items, the look of their light or the width of the words depend on. */
	protected int style;

	/** What a grid remembers from one frame to the next: how lit each slot is, and the light of the rarities in each row as one piece of geometry. */
	private static final class Field {
		private float[] lit;
		private ItemStack[] stacks;
		private int[] colors;
		private QuadBatch.Mesh[] rows;
		private int w, h, step, style;
		private long until;
	}

	private final java.util.Map<String, Field> fields = new java.util.HashMap<>();
	/** So long the colour of an item in a slot counts, in milliseconds; another item is seen at once. */
	private static final int LOOK_AGAIN = 250;

	/**
	 * A grid with what lies in it (premium overlays): the hollows and the light of the rarities as one element, the items, and - while somebody searches
	 * ({@code found} is not null) - light around what was found and a veil over the rest as another one. Only the slots between {@code from} and {@code to}
	 * (from the top of the screen) are drawn, {@code mouse}: one of them can be under it.
	 */
	protected void drawGrid(GuiGraphicsExtractor g, String name, Grid s, int from, int to, boolean mouse, java.util.function.IntFunction<ItemStack> at, java.util.function.IntPredicate found) {
		int n = s.rows * 9, w = s.cellW - 1, h = s.cell - 1;
		Field f = fields.computeIfAbsent(name, k -> new Field());
		if (f.lit == null || f.lit.length != n) {
			f.lit = new float[n];
			f.stacks = new ItemStack[n];
			f.colors = new int[n];
			f.rows = new QuadBatch.Mesh[s.rows];
			f.w = 0;
		}
		read(g, f, s, w, h, from, to, at);
		boolean finding = dev.skyglass.finder.ItemFinder.active();
		float step = anim.dt() * 9f, item = sharp(Math.min(w, h) - 1);
		Glass.begin();
		try {
			OverlayStyle.wells(g, s.x, s.y, s.rows, s.cellW, s.cell, s.split);
			for (int i = 0; i < n; i++) {
				int x = s.left(i), y = s.top(i);
				f.lit[i] = mouse && hovered(x, y, s.cellW, s.cell) ? Math.min(1f, f.lit[i] + step) : Math.max(0f, f.lit[i] - step);
				if (f.lit[i] > 0 && y + s.cell >= from && y <= to) OverlayStyle.lit(g, x, y, w, h, f.lit[i]);
			}
			for (int r = 0; r < s.rows; r++) {
				int y = s.top(r * 9);
				if (y + s.cell >= from && y <= to) Glass.stamp(g, f.rows[r], s.x, y);
			}
			if (finding) for (int i = 0; i < n; i++) {
				int y = s.top(i);
				if (y + s.cell >= from && y <= to && !f.stacks[i].isEmpty()) dev.skyglass.finder.ItemFinder.tile(g, f.stacks[i], s.left(i), y, w, h);
			}
		} finally {
			Glass.end(g);
		}
		for (int i = 0; i < n; i++) {
			int y = s.top(i);
			if (y + s.cell >= from && y <= to) drawStack(g, f.stacks[i], s.left(i) + (w - item) / 2, y + (h - item) / 2, item, false);
		}
		if (found == null) return;
		Glass.begin();
		try {
			for (int i = 0; i < n; i++) {
				int y = s.top(i);
				if (y + s.cell < from || y > to || f.stacks[i].isEmpty()) continue;
				if (found.test(i)) OverlayStyle.found(g, s.left(i), y, w, h);
				else OverlayStyle.veil(g, s.left(i), y, w, h, 3);
			}
		} finally {
			Glass.end(g);
		}
	}

	/** What lies in the rows of a grid that can be seen, and their light: put together again only for a row in which something is another colour now. */
	private void read(GuiGraphicsExtractor g, Field f, Grid s, int w, int h, int from, int to, java.util.function.IntFunction<ItemStack> at) {
		boolean anew = f.w != w || f.h != h || f.step != s.cellW || f.style != style;
		f.w = w;
		f.h = h;
		f.step = s.cellW;
		f.style = style;
		long now = System.currentTimeMillis();
		boolean again = anew || now >= f.until || now < f.until - LOOK_AGAIN;
		if (again) f.until = now + LOOK_AGAIN;
		for (int r = 0; r < s.rows; r++) {
			int y = s.top(r * 9);
			boolean seen = y + s.cell >= from && y <= to, other = anew;
			for (int i = r * 9; i < r * 9 + 9; i++) {
				ItemStack stack = seen ? at.apply(i) : f.stacks[i];
				if (!again && stack == f.stacks[i]) continue;
				f.stacks[i] = stack;
				int rgb = stack == null || stack.isEmpty() || dev.skyglass.finder.ItemFinder.wanted(stack) ? -1 : Rarity.colorOf(stack);
				other |= rgb != f.colors[i];
				f.colors[i] = rgb;
			}
			if (!other) continue;
			int first = r * 9;
			f.rows[r] = Glass.mesh(() -> {
				for (int i = 0; i < 9; i++) if (f.colors[first + i] >= 0) OverlayStyle.prize(g, f.stacks[first + i], i * s.cellW, 0, w, h);
			});
		}
	}

	/** Height of the inventory card for a given slot size (3 rows + hotbar, no caption). */
	public static int inventoryHeight(int cell) {
		return 4 * cell + 4 * 2 + 5;
	}

	/**
	 * Draws the player's inventory (3 rows + hotbar) as a glass card with live slot hits. Returns the card height.
	 * Items that do not match {@code terms} are dimmed.
	 */
	protected int drawInventoryCard(GuiGraphicsExtractor g, int x, int y, int cell, String[] terms) {
		return drawInventoryCard(g, x, y, cell, stride(cell), terms);
	}

	/** Width of the inventory card for the given slot width. */
	public static int inventoryWidth(int cellW) {
		return 9 * cellW + 8;
	}

	protected int drawInventoryCard(GuiGraphicsExtractor g, int x, int y, int cell, int cellW, String[] terms) {
		GlassConfig cfg = GlassConfig.get();
		int pad = 4;
		int w = inventoryWidth(cellW);
		int h = inventoryHeight(cell);
		int rows = menu.getRowCount();
		int gx = x + pad;
		int gy = y + pad;
		if (premium()) {
			OverlayStyle.card(g, x, y, w, h, 0, false, 0);
			Grid s = new Grid(gx, gy, 4, cellW, cell, 5);
			int first = rows * 9;
			java.util.function.IntFunction<ItemStack> at = i -> first + i < menu.slots.size() ? menu.getSlot(first + i).getItem() : ItemStack.EMPTY;
			drawGrid(g, "inventory", s, y, y + h, true, at, terms == null || terms.length == 0 ? null
					: i -> dev.skyglass.data.ItemUtil.matchesAll(dev.skyglass.data.ItemUtil.searchText(at.apply(i)), terms));
			for (int i = 0; i < 36 && first + i < menu.slots.size(); i++) addHit(s.left(i), s.top(i), cellW - 1, cell - 1).slot(first + i).tip(at.apply(i));
			return h;
		}
		Glass.card(g, x, y, w, h, Math.max(3, cfg.cornerRadius - 2), 0, false, 0);
		float item = cell - 2.5f;
		// the wells and rarity tiles of all 36 slots as one element, then the items
		Glass.begin();
		try {
			for (int r = 0; r < 4; r++) {
				for (int c = 0; c < 9; c++) {
					int slotId = r < 3 ? rows * 9 + r * 9 + c : rows * 9 + 27 + c;
					if (slotId >= menu.slots.size()) continue;
					int cx = gx + c * cellW;
					int cy = gy + r * cell + (r == 3 ? 5 : 0);
					float lit = anim.toward("inv" + slotId, hovered(cx, cy, cellW, cell));
					Glass.cell(g, cx, cy, cellW - 1, cell - 1, lit);
					stackTile(g, menu.getSlot(slotId).getItem(), cx + (int) ((cellW - 1 - item) / 2), cy + 1, item);
				}
			}
		} finally {
			Glass.end(g);
		}
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 9; c++) {
				int slotId = r < 3 ? rows * 9 + r * 9 + c : rows * 9 + 27 + c;
				if (slotId >= menu.slots.size()) continue;
				int cx = gx + c * cellW;
				int cy = gy + r * cell + (r == 3 ? 5 : 0);
				ItemStack stack = menu.getSlot(slotId).getItem();
				drawStack(g, stack, cx + (int) ((cellW - 1 - item) / 2), cy + 1, item, false);
				if (terms != null && terms.length > 0 && !stack.isEmpty()) {
					if (dev.skyglass.data.ItemUtil.matchesAll(dev.skyglass.data.ItemUtil.searchText(stack), terms)) {
						Glass.outline(g, cx - 1, cy - 1, cellW + 1, cell + 1, 3, Glass.argb(0xFF, cfg.accent));
					} else {
						Glass.round(g, cx, cy, cellW - 1, cell - 1, 2, 0x9C06090F);
					}
				}
				addHit(cx, cy, cellW - 1, cell - 1).slot(slotId).tip(stack);
			}
		}
		return h;
	}

	// ------------------------------------------------------------------------------------------ input -----------

	public boolean mouseClicked(MouseButtonEvent e) {
		Scroll bar = scroll();
		if (bar != null && dev.skyglass.util.Mc.button(e) == 0 && bar.press(e.x(), e.y())) return true;
		Hit h = hitAt((int) e.x(), (int) e.y());
		if (h == null) return true; // swallow: never let a click reach the hidden vanilla slots
		boolean shift = e.hasShiftDown();
		boolean ctrl = e.hasControlDown();
		int button = dev.skyglass.util.Mc.button(e);
		if (h.action != null) {
			h.action.click(button, shift, ctrl);
		} else if (h.slot >= 0) {
			clickLiveSlot(h.slot, button, shift);
		}
		return true;
	}

	public boolean mouseReleased(MouseButtonEvent e) {
		Scroll bar = scroll();
		if (bar != null) bar.release();
		return true;
	}

	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		Scroll bar = scroll();
		if (bar != null) bar.pull(e.y());
		return true;
	}

	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		Scroll bar = scroll();
		if (bar != null) bar.wheel(sy);
		return true;
	}

	public boolean keyPressed(KeyEvent e) {
		Hit h = hitAt(mouseX, mouseY);
		if (h != null && h.slot >= 0 && h.action == null) {
			Slot hovered = h.slot < menu.slots.size() ? menu.getSlot(h.slot) : null;
			if (BazaarOrders.copy(screen, hovered, e)) return true;
			int digit = dev.skyglass.util.Mc.digit(e);
			if (digit >= 1 && digit <= 9) {
				sendClick(h.slot, digit - 1, ContainerInput.SWAP);
				return true;
			}
		}
		/* #mc26.4
		// the menu's own slots lie hidden under the overlay, and from 26.4 on the keyboard reaches them: no going there, and no click on what you do not see
		if (e.isSelection() || e.isCycleFocus() || e.isLeft() || e.isRight() || e.isUp() || e.isDown()) return true;
		#end */
		return false;
	}

	public boolean charTyped(CharacterEvent e) {
		return false;
	}

	/** Whether a text field of this overlay has the focus (util/Typing). */
	public boolean typing() {
		return false;
	}

	// ------------------------------------------------------------------------------------------ server actions --

	/** A normal container click on a real menu slot. */
	protected void clickLiveSlot(int slot, int button, boolean shift) {
		if (button != 0 && button != 1) return;
		sendClick(slot, button, shift ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
	}

	protected void sendClick(int slot, int button, ContainerInput type) {
		if (this.mc.gameMode != null && this.mc.player != null) {
			if (slot >= 0 && slot < this.menu.slots.size()) {
				if (button == 0 && type == ContainerInput.PICKUP) {
					BazaarOrders.quantityClick(this.screen, this.menu.getSlot(slot));
				}

				if (DemoScreens.isDemo(this.menu)) {
					DemoScreens.onClick(this.menu, slot, button, this.screen.getTitle().getString());
				} else {
					this.mc.gameMode.handleContainerInput(this.menu.containerId, slot, button, type, this.mc.player);
				}
			}
		}
	}

	/** Sends a chat command a player could type (without the slash), throttled by the configured cooldown. */
	protected boolean sendCommand(String command) {
		long now = System.currentTimeMillis();
		if (now - lastCommand < GlassConfig.get().commandCooldownMs || mc.player == null) return false;
		lastCommand = now;
		if (dev.skyglass.DemoScreens.isDemo(menu)) {
			dev.skyglass.DemoScreens.onCommand(command);
			return true;
		}
		mc.player.connection.sendCommand(command);
		return true;
	}

	protected void fail(Throwable t) {
		SkyGlass.LOGGER.error("Overlay {} crashed, falling back to the vanilla screen", getClass().getSimpleName(), t);
		broken = true;
	}
}
