package dev.skyglass.sets;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.gui.Glass;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.ScreenKind;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Glass version of the "Your Equipment and Stats" menu: the same compact card the equipment sets use (necklace, cloak,
 * belt, gloves as four small symbols), your inventory next to it to pick equipment from, the remaining menu entries
 * (back, close, stats ...) as small icons and an Edit button below that opens the normal menu - no captions.
 */
public final class EquipmentOverlay extends Overlay {
	private static final String[] EQUIP_NAMES = {"Necklace", "Cloak", "Belt", "Gloves"};
	private static final int PAD = 6;

	public EquipmentOverlay(ContainerScreen screen, ScreenKind.Match match) {
		super(screen, match);
	}

	@Override
	protected boolean premium() {
		return true;
	}

	@Override
	public void extract(GuiGraphicsExtractor g, int mx, int my) {
		beginFrame(g, mx, my);
		GlassConfig cfg = GlassConfig.get();
		int W = g.guiWidth(), H = g.guiHeight();
		int[] equipSlots = cfg.equipmentSlots;
		int cell = Math.max(13, Math.round(18 * cfg.itemScale));
		int symbol = 28;
		int top = 5;
		float ws = cfg.widthScale;
		int tileW = SetsOverlay.tileW(SetsOverlay.Look.COLUMN, symbol, ws);
		int cardW = tileW + 2 * SetsOverlay.CARD_PAD_X;
		int cellW = stride(cell);
		int cardH = top + 4 * symbol + 3 * SetsOverlay.CARD_GAP + SetsOverlay.CARD_PAD_BOTTOM;
		int invW = inventoryWidth(cellW);
		int barH = 16;
		int panelW = PAD + cardW + 10 + invW + PAD;
		int panelH = dev.skyglass.overlay.OverlayStyle.HEAD + PAD + cardH + 6 + barH + PAD;
		panelW = Math.max(panelW, 200);
		int panelX = (W - panelW) / 2;
		int panelY = (H - panelH) / 2;
		float in = appear(0);
		boolean scaled = in != 1f;
		if (scaled) scaleAround(g, panelX + panelW / 2f, panelY + panelH / 2f, in);
		dev.skyglass.overlay.OverlayStyle.window(g, panelX, panelY, panelW, panelH);

		int worn = 0;
		for (int i = 0; i < 4; i++) {
			int sl = cfg.equipmentSlots[i];
			ItemStack st = sl >= 0 && sl < menu.slots.size() ? menu.getSlot(sl).getItem() : ItemStack.EMPTY;
			if (!st.isEmpty() && !ItemUtil.isFiller(st)) worn++;
		}
		drawHead(g, panelX, panelY, panelW, new ItemStack(net.minecraft.world.item.Items.GOLDEN_CHESTPLATE), "Equipment", worn + " of 4 worn");
		int bx = panelX + PAD;
		int by = panelY + PAD + dev.skyglass.overlay.OverlayStyle.HEAD;

		// the card: necklace, cloak, belt, gloves as four small symbols
		boolean cardHover = hovered(bx, by, cardW, cardH);
		dev.skyglass.overlay.OverlayStyle.card(g, bx, by, cardW, cardH, anim.toward("card", cardHover), false, 0);
		int sx = bx + (cardW - tileW) / 2;
		int sy = by + top;
		for (int i = 0; i < 4; i++) {
			int cy = sy + i * (symbol + SetsOverlay.CARD_GAP);
			int slot = equipSlots[i];
			ItemStack stack = slot >= 0 && slot < menu.slots.size() ? menu.getSlot(slot).getItem() : ItemStack.EMPTY;
			if (ItemUtil.isFiller(stack)) stack = ItemStack.EMPTY;
			String now = stack.isEmpty() ? "" : stack.getHoverName().getString();
			if (seen[i] != null && !seen[i].equals(now) && !now.isEmpty() && cfg.menuMoments) { // a piece put on: it sparkles in its rarity
				int rc = dev.skyglass.data.Rarity.colorOf(stack);
				dev.skyglass.gui.Sparkles.burst(sx + tileW / 2f, cy + symbol / 2f, rc >= 0 ? rc : cfg.accent, 12);
				if (mc.player != null) mc.player.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1.4f);
			}
			seen[i] = now;
			boolean over = hovered(sx, cy, tileW, symbol);
			drawSymbolCell(g, sx, cy, tileW, symbol, stack, false, over);
			Hit hit = addHit(sx, cy, tileW, symbol).slot(slot);
			if (over) {
				if (!stack.isEmpty()) hit.tip(stack);
				else hit.tip(List.of(Component.literal(EQUIP_NAMES[i])));
			}
		}

		// inventory to pick equipment from
		int ix = bx + cardW + 10;
		int invH = drawInventoryCard(g, ix, by, cell, cellW, null);

		// every other entry of the menu (go back, close, stats ...) as a small icon below the inventory
		int px = ix + 1;
		int py = by + invH + 8;
		int rows = menu.getRowCount();
		for (int i = 0; i < rows * 9; i++) {
			boolean isEquip = false;
			for (int e : equipSlots) isEquip |= e == i;
			if (isEquip) continue;
			ItemStack s = menu.getSlot(i).getItem();
			if (ItemUtil.isFiller(s)) continue;
			int iconW = 18 + Math.round((ws - 1f) * 10);
			if (px + iconW > ix + invW) break;
			boolean over = hovered(px, py, iconW, 18);
			drawSymbolCell(g, px, py, iconW, 18, s, false, over);
			addHit(px, py, iconW, 18).slot(i).tip(s);
			px += iconW + 2;
		}

		// bottom: back to the normal menu
		int editW = font.width("Edit") + 20 + Math.round((ws - 1f) * 24);
		int ex = panelX + (panelW - editW) / 2;
		int ey = by + cardH + 6;
		dev.skyglass.overlay.OverlayStyle.button(g, font, ex, ey, editW, barH, "Edit", false, anim.toward("edit", hovered(ex, ey, editW, barH)));
		addHit(ex, ey, editW, barH).onClick((b, s, c) -> vanilla = true);

		if (scaled) g.pose().popMatrix();
		endFrame(g, mx, my);
	}

	/** The piece in each of the four slots last frame (null: not seen yet), to notice one put on. */
	private final String[] seen = new String[4];
}
