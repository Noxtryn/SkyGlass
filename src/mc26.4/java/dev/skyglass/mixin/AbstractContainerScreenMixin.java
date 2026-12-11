package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.MenuSlots;
import dev.skyglass.overlay.OverlayManager;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The menus of 26.4: what is left to the screen now that every slot is a widget (see {@link SlotWidgetMixin}); the older versions' is in src/main. */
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
	protected int titleLabelX;
	@Shadow
	protected int titleLabelY;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	@Shadow
	protected abstract SlotWidget getHoveredSlot();

	@Shadow
	protected abstract void slotClicked(SlotWidget slot, int slotId, int button, ContainerInput type);

	@Override
	public int[] skyglass$box() {
		return new int[] {leftPos, topPos, imageWidth, imageHeight};
	}

	@Override
	public List<Slot> skyglass$slots() {
		return menu.slots;
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyglass$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		SlotWidget hovered = getHoveredSlot();
		if (MenuSlots.key((Screen) (Object) this, event, hovered == null ? null : hovered.slot())) cir.setReturnValue(true);
	}

	@Inject(method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
	private void skyglass$click(SlotWidget widget, int slotId, int button, ContainerInput type, CallbackInfo ci) {
		// without a widget the number counts (a click beside the menu is -999)
		Slot slot = widget != null ? widget.slot() : slotId >= 0 && slotId < menu.slots.size() ? menu.slots.get(slotId) : null;
		if (MenuSlots.blocks((Screen) (Object) this, menu, slot, slot == null ? slotId : slot.index, button, type)) ci.cancel();
	}

	@Inject(method = "onClose", at = @At("HEAD"))
	private void skyglass$putBack(CallbackInfo ci) {
		Slot free = MenuSlots.putBack(menu);
		if (free != null) slotClicked(null, free.index, 0, ContainerInput.PICKUP);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyglass$takeOver(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (OverlayManager.render((Screen) (Object) this, graphics, graphics.mouseX(), graphics.mouseY())) ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyglass$badge(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		OverlayManager.renderBadge((Screen) (Object) this, graphics, graphics.mouseX(), graphics.mouseY());
	}

	/** The menu with its slots is drawn; the item on the cursor and the tooltip come later. */
	@Inject(method = "extractContents", at = @At("TAIL"))
	private void skyglass$cards(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		MenuSlots.cards((Screen) (Object) this, graphics, graphics.mouseX(), graphics.mouseY());
	}

	/** 5.2: in a trade, what each side is worth beside its name in the title (overlay/MarketHelpers). */
	@Inject(method = "extractLabels", at = @At("TAIL"))
	private void skyglass$tradeValue(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		dev.skyglass.overlay.MarketHelpers.tradeLabels((Screen) (Object) this, graphics, titleLabelX, titleLabelY, imageWidth);
	}

	/** The title and "Inventory" labels are dark grey on vanilla's light panel; on glass they are light. */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractLabels", at = @At(value = "CONSTANT", args = "intValue=-12566464"))
	private int skyglass$label(int original) {
		return GlassContainers.label((Screen) (Object) this, original);
	}

	/** The item on the cursor. */
	@Inject(method = "extractFloatingItem", at = @At("HEAD"))
	private void skyglass$floating(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, CallbackInfo ci) {
		if (GlassConfig.get().rarityMenus) Rarity.paint(graphics, stack, x - 1, y - 1, 18, 18);
	}
}
