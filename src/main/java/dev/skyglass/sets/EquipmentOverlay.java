package dev.skyglass.sets;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.Theme;
import dev.skyglass.overlay.Overlay;
import dev.skyglass.overlay.OverlayStyle;
import dev.skyglass.overlay.ScreenKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Glass version of the "Your Equipment and Stats" menu (new on 25.12.2026, asked for: glassy, simpler, thrilling): at the left what you wear, each piece in a
 * row of its own with its name, in the light of its rarity; at the right your inventory to pick equipment from, under it the menu's other entries (stats, back
 * ...). "Edit" in the header opens the normal menu.
 */
public final class EquipmentOverlay extends Overlay {
	private static final String[] EQUIP_NAMES = {"Necklace", "Cloak", "Belt", "Gloves"};
	private static final int PAD = 8, GAP = 10, ROW_GAP = 4;

	public EquipmentOverlay(ContainerScreen screen, ScreenKind.Match match) {
		super(screen, match);
	}

	@Override
	protected boolean premium() {
		return true;
	}

	/** The menu's entries besides the four pieces and its filler. */
	private List<Integer> others() {
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < menu.getRowCount() * 9; i++) {
			boolean piece = false;
			for (int e : GlassConfig.get().equipmentSlots) piece |= e == i;
			if (!piece && !ItemUtil.isFiller(menu.getSlot(i).getItem())) out.add(i);
		}
		return out;
	}

	private ItemStack piece(int i) {
		int slot = GlassConfig.get().equipmentSlots[i];
		ItemStack s = slot >= 0 && slot < menu.slots.size() ? menu.getSlot(slot).getItem() : ItemStack.EMPTY;
		return ItemUtil.isFiller(s) ? ItemStack.EMPTY : s;
	}

	@Override
	public void extract(GuiGraphicsExtractor g, int mx, int my) {
		beginFrame(g, mx, my);
		GlassConfig cfg = GlassConfig.get();
		int W = g.guiWidth(), H = g.guiHeight(), least = 104;
		List<Integer> others = others();
		int lines = Math.min(2, (others.size() + 8) / 9);

		// ---- the slots a little roomier than in the storage overlay, if they fit: there are only a few here
		int cell = Math.max(13, Math.round(34 * cfg.itemScale)), bodyH;
		while (true) {
			bodyH = inventoryHeight(cell) + (lines > 0 ? 6 + lines * cell + 8 : 0);
			if (cell <= 13 || OverlayStyle.HEAD + 2 * PAD + bodyH <= H - 16 && 2 * PAD + least + GAP + inventoryWidth(stride(cell)) <= W - 16) break;
			cell--;
		}
		int cellW = stride(cell), invW = inventoryWidth(cellW);
		int listW = Math.max(least, Math.min(184, W - 16 - 2 * PAD - GAP - invW));
		int rowH = Math.max(22, (bodyH - 3 * ROW_GAP + 3) / 4); // four rows of one height, as high as the inventory beside them
		bodyH = 4 * rowH + 3 * ROW_GAP;
		int panelW = 2 * PAD + listW + GAP + invW, panelH = OverlayStyle.HEAD + PAD + bodyH + PAD;
		int panelX = (W - panelW) / 2, panelY = (H - panelH) / 2;
		float in = appear(0);
		boolean scaled = in != 1f;
		if (scaled) scaleAround(g, panelX + panelW / 2f, panelY + panelH / 2f, in);
		OverlayStyle.window(g, panelX, panelY, panelW, panelH);

		int worn = 0;
		for (int i = 0; i < 4; i++) if (!piece(i).isEmpty()) worn++;
		int ew = font.width("Edit") + 16, ex = panelX + panelW - PAD - 2 - ew, ey = OverlayStyle.controlY(panelY);
		if (icon == null) icon = new ItemStack(Items.GOLDEN_CHESTPLATE);
		drawHead(g, panelX, panelY, panelW - ew - 14, icon, "Equipment", worn + " of 4 worn");
		OverlayStyle.button(g, font, ex, ey, ew, OverlayStyle.CONTROL, "Edit", false, anim.toward("edit", hovered(ex, ey, ew, OverlayStyle.CONTROL)));
		addHit(ex, ey, ew, OverlayStyle.CONTROL).onClick((b, s, c) -> vanilla = true);

		// ---- what you wear
		int x = panelX + PAD, y = panelY + OverlayStyle.HEAD + PAD;
		for (int i = 0; i < 4; i++) drawRow(g, i, x, y + i * (rowH + ROW_GAP), listW, rowH);

		// ---- your inventory, and the menu's other entries in the same columns
		int ix = x + listW + GAP;
		drawInventoryCard(g, ix, y, cell, cellW, null);
		if (lines > 0) {
			int oy = y + bodyH - lines * cell - 8; // it ends where the last row does
			OverlayStyle.card(g, ix, oy, invW, lines * cell + 8, 0, false, 0);
			Grid s = new Grid(ix + 4, oy + 4, lines, cellW, cell, 0);
			drawGrid(g, "others", s, oy, oy + lines * cell + 8, true, i -> i < others.size() ? menu.getSlot(others.get(i)).getItem() : ItemStack.EMPTY, null);
			for (int i = 0; i < Math.min(others.size(), lines * 9); i++) addHit(s.left(i), s.top(i), cellW - 1, cell - 1).slot(others.get(i)).tip(menu.getSlot(others.get(i)).getItem());
		}

		if (scaled) g.pose().popMatrix();
		endFrame(g, mx, my);
	}

	/** One piece: its picture in the light of its rarity, its name, and what it is. */
	private void drawRow(GuiGraphicsExtractor g, int i, int x, int y, int w, int h) {
		GlassConfig cfg = GlassConfig.get();
		ItemStack stack = piece(i);
		boolean none = stack.isEmpty(), over = hovered(x, y, w, h);
		int rgb = none ? -1 : Rarity.colorOf(stack), side = h;
		float hv = anim.toward("piece" + i, over);
		String now = none ? "" : stack.getHoverName().getString();
		if (seen[i] != null && !seen[i].equals(now) && !now.isEmpty() && cfg.menuMoments) { // a piece put on: it sparkles in its rarity
			dev.skyglass.gui.Sparkles.burst(x + side / 2f, y + h / 2f, rgb >= 0 ? rgb : cfg.accent, 12);
			if (mc.player != null) dev.skyglass.sound.Tones.play(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1.4f);
		}
		seen[i] = now;
		if (none) OverlayStyle.blank(g, x, y, w, h, hv);
		else {
			Glass.begin();
			try {
				OverlayStyle.card(g, x, y, w, h, hv, false, Math.max(0, rgb));
				if (rgb >= 0) OverlayStyle.beam(g, x, y, w, h, side, rgb);
			} finally {
				Glass.end(g);
			}
			float item = h >= 27 ? 24 : 16;
			drawStack(g, stack, x + (side - item) / 2, y + (h - item) / 2, item, false);
		}
		int tx = x + side + 5, max = w - side - 11, ty = y + (h - 19) / 2 + 1;
		if (none) {
			Glass.text(g, font, EQUIP_NAMES[i], x + 9, y + (h - 8) / 2, Glass.lerp(OverlayStyle.quiet(0x90C2CCDA), 0xFFFFFFFF, hv));
			String t = "Empty";
			Glass.text(g, font, t, x + w - 9 - font.width(t), y + (h - 8) / 2, OverlayStyle.quiet(0x60B8C4D6));
		} else {
			String name = Glass.ellipsize(font, now, max);
			if (Theme.classic() || rgb < 0) Glass.text(g, font, name, tx, ty, 0xFF000000 | (rgb < 0 ? 0xFFFFFF : dev.skyglass.ui.Bands.readable(rgb)));
			else g.text(font, name, tx, ty, 0xFF000000 | dev.skyglass.ui.Texts.bright(rgb & 0xFFFFFF), false);
			Glass.textScaled(g, font, EQUIP_NAMES[i], tx, ty + 11, Theme.classic() ? 1 : 0.85f, OverlayStyle.quiet(0xA0C9D3E3));
		}
		Hit hit = addHit(x, y, w, h).slot(cfg.equipmentSlots[i]);
		if (over) {
			if (none) hit.tip(List.of(Component.literal(EQUIP_NAMES[i])));
			else hit.tip(stack);
		}
	}

	private ItemStack icon;
	/** The piece in each of the four slots last frame (null: not seen yet), to notice one put on. */
	private final String[] seen = new String[4];
}
