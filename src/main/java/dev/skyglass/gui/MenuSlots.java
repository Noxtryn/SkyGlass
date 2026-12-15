package dev.skyglass.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.ItemLock;
import dev.skyglass.data.Rarity;
import dev.skyglass.debug.DebugLog;
import dev.skyglass.debug.DebugProbe;
import dev.skyglass.inventory.ClickGuards;
import dev.skyglass.inventory.Experiments;
import dev.skyglass.inventory.ReforgeHelper;
import dev.skyglass.inventory.SlotMarks;
import dev.skyglass.mining.CommissionHud;
import dev.skyglass.util.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

/**
 * What SkyGlass does with the slots of every menu: the keys over an item, the clicks it does not send, the tile behind an item and the marks over it, the
 * tooltip's colour. The mixins of all Minecraft versions only lead here (8.12.2026: until 26.3 the menu draws its slots itself, from 26.4 on each is a widget).
 * Everything is drawn from the menu's top left corner, where a slot lies at its own x and y.
 */
public final class MenuSlots {
	private MenuSlots() {
	}

	/** A key over a slot (null: over none). True: it was one of ours and goes no further. */
	public static boolean key(Screen s, KeyEvent event, Slot hovered) {
		if (s.getFocused() instanceof EditBox) return false; // you are typing
		//#mc26.4 if (s.isInputCaptured()) return false; // ... also in a box that lies in a part of the menu
		if (dev.skyglass.events.ChocolateFactory.key(s, event)) return true; // 15.12.2026: 1 to 7 in the Chocolate Factory
		if (hovered != null && GlassConfig.get().itemLock && event.key() == InputConstants.KEY_L) {
			// Ctrl + L over a hotbar slot locks the slot itself (5.2), also while it is empty; L an item
			if (event.hasControlDown() && hovered.container instanceof Inventory && hovered.getContainerSlot() < 9) {
				ItemLock.toggleSlot(hovered.getContainerSlot());
				return true;
			}
			if (hovered.hasItem()) {
				ItemLock.toggle(hovered.getItem());
				return true;
			}
		}
		// the wiki key opens the item's page, R its recipe, U what it is used in (beside the menu); the sack key (1.57.1, none unless chosen) gets a missing
		// ingredient from the sacks with one /gfs; 5.2: Bazaar / AH search
		int saved = Mc.saved(event.key());
		return dev.skyglass.inventory.WikiLookup.key(saved, hovered) || dev.skyglass.inventory.RecipePanel.key(s, saved, hovered)
				|| dev.skyglass.inventory.SackFetch.key(s, saved, hovered) || dev.skyglass.overlay.MarketHelpers.key(s, saved, hovered);
	}

	/** Your click on a slot (null: beside all slots). True: it is not sent. */
	public static boolean blocks(Screen s, AbstractContainerMenu menu, Slot slot, int slotId, int button, ContainerInput type) {
		boolean rec = DebugLog.on;
		if (rec) DebugProbe.click(s, slot, slotId, button, type);
		String by = blockedBy(s, menu, slot, slotId, type);
		if (by == null) return false;
		if (rec) DebugProbe.blocked(by);
		return true;
	}

	private static String blockedBy(Screen s, AbstractContainerMenu menu, Slot slot, int slotId, ContainerInput type) {
		if (dev.skyglass.inventory.FactoryButton.clicked(s, slot)) return "inventory.FactoryButton"; // 15.12.2026: our own button, the server has none there
		if (ReforgeHelper.blockClick(slotId, type)) return "inventory.ReforgeHelper"; // the reforge target is there (or a stone reforge would go)
		if (dev.skyglass.foraging.HuntrapGuard.blocks(s, slot)) return "foraging.HuntrapGuard"; // an empty Huntrap in the Hunting Toolkit
		if (dev.skyglass.garden.Visitors.blocks(s, slot)) return "garden.Visitors (rare reward guard)"; // "Refuse Offer" of a visitor with a rare reward
		// 5.2: in the experiments the wrong click is not sent (Ctrl + click sends it anyway, should the solver ever be wrong)
		if (GlassConfig.get().experimentGuard && Experiments.wrong(slot) && !Minecraft.getInstance().hasControlDown()) return "inventory.Experiments (wrong click)";
		if (ClickGuards.blocks(s, slot)) return "inventory.ClickGuards"; // 5.2: worth far more than the shop pays, or it cannot go into this trade or auction
		if (slot != null) Experiments.clicked(slot);
		// a locked item is not sold to an NPC, salvaged or put into a trade (1.56.4), not thrown with the drop key over its slot and not by clicking it out of the window
		boolean sold = slot != null && slot.container instanceof Inventory && ItemLock.locked(slot.getItem()) && ItemLock.sellingMenu(s);
		boolean out = slotId == -999 && type != ContainerInput.QUICK_CRAFT && ItemLock.locked(menu.getCarried());
		boolean thrown = type == ContainerInput.THROW && slot != null && ItemLock.locked(slot.getItem());
		if (!sold && !out && !thrown) return null;
		ItemLock.refused();
		return "data.ItemLock";
	}

	/** Closing with a locked item on the cursor: the free slot of your inventory it goes back into first; null: nothing to do. */
	public static Slot putBack(AbstractContainerMenu menu) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !ItemLock.locked(menu.getCarried())) return null;
		for (Slot slot : menu.slots) {
			if (slot.container == mc.player.getInventory() && !slot.hasItem() && slot.mayPlace(menu.getCarried())) return slot;
		}
		return null;
	}

	/** Before the item of a slot: the tile in the colour of its rarity. */
	public static void under(GuiGraphicsExtractor g, Slot slot) {
		if (CommissionHud.doneInMenu(slot.getItem())) {
			CommissionHud.paintDone(g, slot.x - 1, slot.y - 1, 18, 18); // a finished commission: green
			return;
		}
		// 6.12.2026: the item looked for in the item finder wears the rainbow until it is in your inventory
		if (dev.skyglass.finder.ItemFinder.tile(g, slot.getItem(), slot.x - 1, slot.y - 1, 18, 18)) return;
		if (GlassConfig.get().rarityMenus) Rarity.paint(g, slot.getItem(), slot.x - 1, slot.y - 1, 18, 18);
	}

	/** After the item of a slot. */
	public static void over(Screen s, GuiGraphicsExtractor g, Slot slot) {
		if (slot.hasItem() && ItemLock.locked(slot.getItem())) ItemLock.mark(g, slot.x, slot.y);
		if (slot.container instanceof Inventory && ItemLock.slotLocked(slot.getContainerSlot()) && GlassConfig.get().itemLock) ItemLock.markSlot(g, slot.x, slot.y);
		ClickGuards.paint(g, s, slot); // 5.2: dimmed where it does not belong, framed where it is guarded
		Experiments.paint(g, slot);
		dev.skyglass.mining.FossilSolver.paint(g, slot);
		dev.skyglass.dungeon.Terminals.paint(g, s, slot);
		dev.skyglass.dungeon.LeapOverlay.paint(g, s, slot);
		if (slot.hasItem()) dev.skyglass.combat.Cooldowns.paint(g, slot.getItem(), slot.x, slot.y);
		SlotMarks.paint(g, s, slot); // menu search, anvil pairs, fuel bar
		dev.skyglass.inventory.ShopCosts.paint(g, s, slot); // 6.12.2026: a shop offer you can pay for
		dev.skyglass.events.ChocolateFactory.paint(g, s, slot); // 15.12.2026: Hoppity's Collection and the milestones
		dev.skyglass.mining.TreePipes.paint(g, s, slot); // HotM / HotF: the pipe tile over the item
		dev.skyglass.inventory.ProgressPipes.paint(g, s, slot); // 5.2: progress menus (milestones, levels) as a pipe
		SlotText.draw(g, slot.getItem(), s, slot.x - 1, slot.y - 1); // a level number on pets, books, minions and skill / collection items
	}

	/** The slot under the mouse on glass: a rounded light over its item in place of vanilla's square one. */
	public static void light(GuiGraphicsExtractor g, int x, int y) {
		Glass.round(g, x, y, 18, 18, 3, Glass.argb(0x44, 0xFFFFFF));
		Glass.outline(g, x, y, 18, 18, 3, Glass.argb(0xC0, GlassConfig.get().accent));
	}

	/** Side cards beside a menu: after its items, before its tooltip (the tooltip stays on top). */
	public static void cards(Screen s, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		ReforgeHelper.panel(s, g, mouseX, mouseY);
		dev.skyglass.events.ChocolateFactory.panel(s, g);
	}

	/**
	 * Right before the tooltip of the slot under the mouse (null: none). False: it shows none - a menu's filler panes have no name and no text, theirs would be
	 * an empty box (1.56.13). Afterwards {@link #tipDone}.
	 */
	public static boolean tip(Slot hovered) {
		boolean item = hovered != null && hovered.hasItem();
		if (item && SlotMarks.blank(hovered.getItem())) return false;
		TipScroll.hover(hovered == null ? -1 : hovered.index); // another slot: its tooltip starts at the top
		GlassTip.hint = item && GlassConfig.get().rarityTooltips ? Rarity.colorOf(hovered.getItem()) : -1; // the border of the glass tooltip
		return true;
	}

	public static void tipDone() {
		GlassTip.hint = -1;
	}
}
