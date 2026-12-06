package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.overlay.OverlayManager;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.GlassTip;
import java.util.List;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a glass overlay take over the rendering of a container screen. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin implements GlassContainers.Access {
	@Shadow
	protected int leftPos;
	@Shadow
	protected int topPos;
	@Shadow
	@Final
	protected int imageWidth;
	@Shadow
	@Final
	protected int imageHeight;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;
	@Shadow
	protected Slot hoveredSlot;

	@Shadow
	protected abstract void slotClicked(Slot slot, int slotId, int button, net.minecraft.world.inventory.ContainerInput type);

	/** L over an item locks or unlocks it. */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyglass$lockKey(net.minecraft.client.input.KeyEvent event, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (!GlassConfig.get().itemLock || event.key() != com.mojang.blaze3d.platform.InputConstants.KEY_L) return;
		// Ctrl + L over a hotbar slot locks the slot itself (5.2), also while it is empty
		if (event.hasControlDown() && hoveredSlot != null && hoveredSlot.container instanceof net.minecraft.world.entity.player.Inventory
				&& hoveredSlot.getContainerSlot() < 9 && !(((Screen) (Object) this).getFocused() instanceof net.minecraft.client.gui.components.EditBox)) {
			dev.skyglass.data.ItemLock.toggleSlot(hoveredSlot.getContainerSlot());
			cir.setReturnValue(true);
			return;
		}
		if (hoveredSlot == null || !hoveredSlot.hasItem() || ((Screen) (Object) this).getFocused() instanceof net.minecraft.client.gui.components.EditBox) return;
		dev.skyglass.data.ItemLock.toggle(hoveredSlot.getItem());
		cir.setReturnValue(true);
	}

	/**
	 * Keys over an item: the wiki key opens its wiki page, R its recipe, U what it is used in (beside the menu); the sack key (1.57.1, none
	 * unless chosen) gets a missing ingredient from the sacks with one /gfs.
	 */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyglass$itemKeys(net.minecraft.client.input.KeyEvent event, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (((Screen) (Object) this).getFocused() instanceof net.minecraft.client.gui.components.EditBox) return;
		int saved = dev.skyglass.util.Mc.saved(event.key());
		if (dev.skyglass.inventory.WikiLookup.key(saved, hoveredSlot) || dev.skyglass.inventory.RecipePanel.key((Screen) (Object) this, saved, hoveredSlot)
				|| dev.skyglass.inventory.SackFetch.key((Screen) (Object) this, saved, hoveredSlot)
				|| dev.skyglass.overlay.MarketHelpers.key((Screen) (Object) this, saved, hoveredSlot)) cir.setReturnValue(true); // 5.2: Bazaar / AH search
	}

	/** A locked item is not thrown: not with the drop key over its slot, not by clicking it out of the window. */
	@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
	private void skyglass$noThrow(Slot slot, int slotId, int button, net.minecraft.world.inventory.ContainerInput type, CallbackInfo ci) {
		boolean rec = dev.skyglass.debug.DebugLog.on;
		if (rec) dev.skyglass.debug.DebugProbe.click((Screen) (Object) this, slot, slotId, button, type);
		if (dev.skyglass.inventory.ReforgeHelper.blockClick(slotId, type)) { // the reforge target is there (or a stone reforge would go)
			if (rec) dev.skyglass.debug.DebugProbe.blocked("inventory.ReforgeHelper");
			ci.cancel();
			return;
		}
		if (dev.skyglass.foraging.HuntrapGuard.blocks((Screen) (Object) this, slot)) { // an empty Huntrap in the Hunting Toolkit: your click is not sent
			if (rec) dev.skyglass.debug.DebugProbe.blocked("foraging.HuntrapGuard");
			ci.cancel();
			return;
		}
		if (dev.skyglass.garden.Visitors.blocks((Screen) (Object) this, slot)) { // "Refuse Offer" of a visitor with a rare reward: your click is not sent
			if (rec) dev.skyglass.debug.DebugProbe.blocked("garden.Visitors (rare reward guard)");
			ci.cancel();
			return;
		}
		// 5.2: in the experiments the wrong click is not sent (Ctrl + click sends it anyway, should the solver ever be wrong)
		if (GlassConfig.get().experimentGuard && dev.skyglass.inventory.Experiments.wrong(slot) && !net.minecraft.client.Minecraft.getInstance().hasControlDown()) {
			if (rec) dev.skyglass.debug.DebugProbe.blocked("inventory.Experiments (wrong click)");
			ci.cancel();
			return;
		}
		// 5.2: an item that is worth far more than the shop pays, or that cannot go into this trade or auction
		if (dev.skyglass.inventory.ClickGuards.blocks((Screen) (Object) this, slot)) {
			if (rec) dev.skyglass.debug.DebugProbe.blocked("inventory.ClickGuards");
			ci.cancel();
			return;
		}
		if (slot != null) dev.skyglass.inventory.Experiments.clicked(slot);
		// a locked item is not sold to an NPC, salvaged or put into a trade by a click either (1.56.4)
		if (slot != null && slot.container instanceof net.minecraft.world.entity.player.Inventory && dev.skyglass.data.ItemLock.locked(slot.getItem())
				&& dev.skyglass.data.ItemLock.sellingMenu((Screen) (Object) this)) {
			if (rec) dev.skyglass.debug.DebugProbe.blocked("data.ItemLock");
			dev.skyglass.data.ItemLock.refused();
			ci.cancel();
			return;
		}
		boolean out = slotId == -999 && type != net.minecraft.world.inventory.ContainerInput.QUICK_CRAFT && dev.skyglass.data.ItemLock.locked(menu.getCarried());
		boolean thrown = type == net.minecraft.world.inventory.ContainerInput.THROW && slot != null && dev.skyglass.data.ItemLock.locked(slot.getItem());
		if (out || thrown) {
			if (rec) dev.skyglass.debug.DebugProbe.blocked("data.ItemLock");
			dev.skyglass.data.ItemLock.refused();
			ci.cancel();
		}
	}

	/** Closing with a locked item on the cursor: it goes back into a free slot of your inventory first. */
	@Inject(method = "onClose", at = @At("HEAD"))
	private void skyglass$putBack(CallbackInfo ci) {
		if (!dev.skyglass.data.ItemLock.locked(menu.getCarried())) return;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.player == null) return;
		for (Slot s : menu.slots) {
			if (s.container == mc.player.getInventory() && !s.hasItem() && s.mayPlace(menu.getCarried())) {
				slotClicked(s, s.index, 0, net.minecraft.world.inventory.ContainerInput.PICKUP);
				return;
			}
		}
	}

	@Inject(method = "extractSlot", at = @At("TAIL"))
	private void skyglass$lockMark(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (slot.hasItem() && dev.skyglass.data.ItemLock.locked(slot.getItem())) dev.skyglass.data.ItemLock.mark(graphics, slot.x, slot.y);
		if (slot.container instanceof net.minecraft.world.entity.player.Inventory && dev.skyglass.data.ItemLock.slotLocked(slot.getContainerSlot())
				&& GlassConfig.get().itemLock) dev.skyglass.data.ItemLock.markSlot(graphics, slot.x, slot.y);
		dev.skyglass.inventory.ClickGuards.paint(graphics, (Screen) (Object) this, slot); // 5.2: dimmed where it does not belong, framed where it is guarded
		dev.skyglass.inventory.Experiments.paint(graphics, slot);
		dev.skyglass.mining.FossilSolver.paint(graphics, slot);
		dev.skyglass.dungeon.Terminals.paint(graphics, (Screen) (Object) this, slot);
		dev.skyglass.dungeon.LeapOverlay.paint(graphics, (Screen) (Object) this, slot);
		if (slot.hasItem()) dev.skyglass.combat.Cooldowns.paint(graphics, slot.getItem(), slot.x, slot.y);
		dev.skyglass.inventory.SlotMarks.paint(graphics, (Screen) (Object) this, slot); // menu search, anvil pairs, fuel bar
		dev.skyglass.inventory.ShopCosts.paint(graphics, (Screen) (Object) this, slot); // 6.12.2026: a shop offer you can pay for
	}

	@Override
	public int[] skyglass$box() {
		return new int[] {leftPos, topPos, imageWidth, imageHeight};
	}

	@Override
	public List<Slot> skyglass$slots() {
		return menu.slots;
	}

	@Shadow
	protected int titleLabelX;
	@Shadow
	protected int titleLabelY;

	/** 5.2: in a trade, what each side is worth beside its name in the title (overlay/MarketHelpers). */
	@Inject(method = "extractLabels", at = @At("TAIL"))
	private void skyglass$tradeValue(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		dev.skyglass.overlay.MarketHelpers.tradeLabels((Screen) (Object) this, graphics, titleLabelX, titleLabelY, imageWidth);
	}

	/** The title and "Inventory" labels are dark grey on vanilla's light panel; on glass they are light. */
	@ModifyConstant(method = "extractLabels", constant = @Constant(intValue = -12566464))
	private int skyglass$label(int original) {
		return GlassContainers.label((Screen) (Object) this, original);
	}

	/** The hovered slot: a rounded light highlight over the item instead of vanilla's square one (the back one is dropped). */
	@Inject(method = "extractSlotHighlightBack", at = @At("HEAD"), cancellable = true)
	private void skyglass$hoverBack(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (GlassContainers.enabled((Screen) (Object) this)) ci.cancel();
	}

	@Inject(method = "extractSlotHighlightFront", at = @At("HEAD"), cancellable = true)
	private void skyglass$hoverFront(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!GlassContainers.enabled((Screen) (Object) this)) return;
		if (hoveredSlot != null && hoveredSlot.isHighlightable()) {
			int x = hoveredSlot.x - 1;
			int y = hoveredSlot.y - 1;
			Glass.round(graphics, x, y, 18, 18, 3, Glass.argb(0x44, 0xFFFFFF));
			Glass.outline(graphics, x, y, 18, 18, 3, Glass.argb(0xC0, GlassConfig.get().accent));
		}
		ci.cancel();
	}

	/** The tooltip of the hovered slot: tell the glass tooltip which rarity colour its border has. */
	@Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
	private void skyglass$tipStart(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		// side cards beside a menu: after its items, before its tooltip (the tooltip stays on top)
		dev.skyglass.inventory.ReforgeHelper.panel((Screen) (Object) this, graphics, mouseX, mouseY);
		dev.skyglass.events.ChocolateFactory.panel((Screen) (Object) this, graphics);
		// a menu's filler panes (no name, no text) show no empty tooltip box (1.56.13)
		if (hoveredSlot != null && hoveredSlot.hasItem() && dev.skyglass.inventory.SlotMarks.blank(hoveredSlot.getItem())) {
			ci.cancel();
			return;
		}
		dev.skyglass.gui.TipScroll.hover(hoveredSlot == null ? -1 : hoveredSlot.index); // another slot: its tooltip starts at the top
		GlassTip.hint = GlassConfig.get().rarityTooltips && hoveredSlot != null && hoveredSlot.hasItem() ? Rarity.colorOf(hoveredSlot.getItem()) : -1;
	}

	@Inject(method = "extractTooltip", at = @At("TAIL"))
	private void skyglass$tipEnd(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		GlassTip.hint = -1;
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyglass$takeOver(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (OverlayManager.render((Screen) (Object) this, graphics, mouseX, mouseY)) {
			ci.cancel();
		}
	}

	/** The rarity tile behind the item of every slot of every item grid that is not a glass overlay (drawn before the item). */
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void skyglass$rarity(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (dev.skyglass.mining.CommissionHud.doneInMenu(slot.getItem())) {
			dev.skyglass.mining.CommissionHud.paintDone(graphics, slot.x - 1, slot.y - 1, 18, 18); // a finished commission: green
			return;
		}
		// 6.12.2026: the item looked for in the item finder wears the rainbow until it is in your inventory
		if (dev.skyglass.finder.ItemFinder.tile(graphics, slot.getItem(), slot.x - 1, slot.y - 1, 18, 18)) return;
		if (GlassConfig.get().rarityMenus) Rarity.paint(graphics, slot.getItem(), slot.x - 1, slot.y - 1, 18, 18);
	}

	/** A level number on pets, books, minions and skill / collection items (see SlotText), after the item itself. */
	@Inject(method = "extractSlot", at = @At("TAIL"))
	private void skyglass$slotText(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		dev.skyglass.mining.TreePipes.paint(graphics, (Screen) (Object) this, slot); // HotM / HotF: the pipe tile over the item
		dev.skyglass.inventory.ProgressPipes.paint(graphics, (Screen) (Object) this, slot); // 5.2: progress menus (milestones, levels) as a pipe
		dev.skyglass.gui.SlotText.draw(graphics, slot.getItem(), (Screen) (Object) this, slot.x - 1, slot.y - 1);
	}

	/** The item on the cursor (also while it flies back to its slot). */
	@Inject(method = "extractFloatingItem", at = @At("HEAD"))
	private void skyglass$floating(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, String text, CallbackInfo ci) {
		if (GlassConfig.get().rarityMenus) Rarity.paint(graphics, stack, x - 1, y - 1, 18, 18);
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyglass$badge(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		OverlayManager.renderBadge((Screen) (Object) this, graphics, mouseX, mouseY);
	}
}
