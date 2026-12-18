package dev.skyglass.overlay;
import dev.skyglass.DemoScreens;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Rarity;
import dev.skyglass.finder.ItemFinder;
import dev.skyglass.gui.Fx;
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
	private final long openedAt = System.currentTimeMillis();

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
			OverlayStyle.header(g, font, x, y, w, icon, title, right);
			return;
		}
		GlassConfig cfg = GlassConfig.get();
		int accent = cfg.accent & 0xFFFFFF;
		boolean shadow = !dev.skyglass.gui.Theme.classic();
		float big = 1.3f;
		if (icon != null && !icon.isEmpty()) g.item(icon, x + 8, y + 5);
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

	public void removed() {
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

	/** Common start of a frame: backdrop, blur and bookkeeping. */
	protected void beginFrame(GuiGraphicsExtractor g, int mx, int my) {
		anim.frame();
		hits.clear();
		mouseX = mx;
		mouseY = my;
		GlassConfig c = GlassConfig.get();
		if (c.blur) g.blurBeforeThisStratum();
		float fade = Anim.easeOut((System.currentTimeMillis() - openedAt) / 140f);
		if (premium()) OverlayStyle.backdrop(g, fade);
		else g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), Glass.argb(Math.round(110 * fade), 0x03060C), Glass.argb(Math.round(150 * fade), 0x01030A));
	}

	/** Common end of a frame: tooltip of the hovered hit and the item on the cursor. */
	protected void endFrame(GuiGraphicsExtractor g, int mx, int my) {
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
			g.item(carried, 0, 0);
			g.itemDecorations(font, carried, 0, 0);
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

	protected void drawStack(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float size, boolean tile) {
		if (stack.isEmpty()) return;
		if (tile) stackTile(g, stack, x, y, size);
		float s = size / 16f;
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(s, s);
		g.item(stack, 0, 0);
		g.itemDecorations(font, stack, 0, 0);
		pose.popMatrix();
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
		if (premium()) OverlayStyle.slot(g, x, y, w, h, hover ? 1f : 0f);
		else Glass.cell(g, x, y, w, h, hover ? 1f : 0f);
		if (stack.isEmpty()) return;
		if (!dim && GlassConfig.get().softGlow && dev.skyglass.gui.Fx.full()) { // a soft glow of the item's rarity behind it, brighter under the mouse
			int rc = dev.skyglass.data.Rarity.colorOf(stack);
			if (rc >= 0) dev.skyglass.gui.Fx.sprite(g, dev.skyglass.gui.Fx.GLOW, x + w / 2f, y + h / 2f, Math.min(w, h) * 1.6f, rc & 0xFFFFFF, hover ? 0.42f : 0.2f);
		}
		int item = Math.min(w, h) - 2; // the symbol nearly fills its tile
		drawStack(g, stack, x + (w - item) / 2, y + (h - item) / 2, item);
		if (dim) Glass.round(g, x, y, w, h, 2, 0xA00A0F18);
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
		if (premium()) OverlayStyle.card(g, x, y, w, h, 0, false, 0);
		else Glass.card(g, x, y, w, h, Math.max(3, cfg.cornerRadius - 2), 0, false, 0);
		int rows = menu.getRowCount();
		int gx = x + pad;
		int gy = y + pad;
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
					if (premium()) OverlayStyle.slot(g, cx, cy, cellW - 1, cell - 1, lit);
					else Glass.cell(g, cx, cy, cellW - 1, cell - 1, lit);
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
		return true;
	}

	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		return true;
	}

	public boolean mouseScrolled(double x, double y, double sx, double sy) {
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
