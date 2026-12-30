package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Rarity;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.MenuSlots;
import dev.skyglass.overlay.OverlayManager;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

/**
 * Lets a glass overlay take over the rendering of a container screen, and leads the keys, clicks and slots of every menu to {@link MenuSlots}. 26.4 has a file of
 * its own (src/mc26.4): there every slot is a widget.
 */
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
	protected Slot hoveredSlot;

	@Shadow
	protected abstract void slotClicked(Slot slot, int slotId, int button, ContainerInput type);

	@Override
	public int[] skyglass$box() {
		return new int[] {leftPos, topPos, imageWidth, imageHeight};
	}

	@Override
	public List<Slot> skyglass$slots() {
		return menu.slots;
	}

	@Override
	public void skyglass$hover(Slot slot) {
		hoveredSlot = slot;
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void skyglass$key(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (MenuSlots.key((Screen) (Object) this, event, hoveredSlot)) cir.setReturnValue(true);
	}

	@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
	private void skyglass$click(Slot slot, int slotId, int button, ContainerInput type, CallbackInfo ci) {
		if (MenuSlots.blocks((Screen) (Object) this, menu, slot, slotId, button, type)) ci.cancel();
	}

	@Inject(method = "onClose", at = @At("HEAD"))
	private void skyglass$putBack(CallbackInfo ci) {
		Slot free = MenuSlots.putBack(menu);
		if (free != null) slotClicked(free, free.index, 0, ContainerInput.PICKUP);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void skyglass$takeOver(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (OverlayManager.render((Screen) (Object) this, graphics, mouseX, mouseY)) ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyglass$badge(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		OverlayManager.renderBadge((Screen) (Object) this, graphics, mouseX, mouseY);
	}

	/** 5.2: in a trade, what each side is worth beside its name in the title (overlay/MarketHelpers). */
	@Inject(method = "extractLabels", at = @At("TAIL"))
	private void skyglass$tradeValue(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		dev.skyglass.overlay.MarketHelpers.tradeLabels((Screen) (Object) this, graphics, titleLabelX, titleLabelY, imageWidth);
	}

	/** The title and "Inventory" labels are dark grey on vanilla's light panel; on glass they are light. (8.12.2026: in a way that another mod may change them, too.) */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "extractLabels", at = @At(value = "CONSTANT", args = "intValue=-12566464"))
	private int skyglass$label(int original) {
		return GlassContainers.label((Screen) (Object) this, original);
	}

	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void skyglass$under(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		MenuSlots.under(graphics, slot);
	}

	@Inject(method = "extractSlot", at = @At("TAIL"))
	private void skyglass$over(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		MenuSlots.over((Screen) (Object) this, graphics, slot);
	}

	/** The hovered slot on glass: one light over the item (the one behind it is dropped). */
	@Inject(method = "extractSlotHighlightBack", at = @At("HEAD"), cancellable = true)
	private void skyglass$hoverBack(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (GlassContainers.enabled((Screen) (Object) this)) ci.cancel();
	}

	@Inject(method = "extractSlotHighlightFront", at = @At("HEAD"), cancellable = true)
	private void skyglass$hoverFront(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!GlassContainers.enabled((Screen) (Object) this)) return;
		if (hoveredSlot != null && hoveredSlot.isHighlightable()) MenuSlots.light(graphics, hoveredSlot.x - 1, hoveredSlot.y - 1);
		ci.cancel();
	}

	@Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
	private void skyglass$tipStart(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		MenuSlots.cards((Screen) (Object) this, graphics, mouseX, mouseY);
		if (!MenuSlots.tip(hoveredSlot)) ci.cancel();
	}

	@Inject(method = "extractTooltip", at = @At("TAIL"))
	private void skyglass$tipEnd(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		MenuSlots.tipDone();
	}

	/** The item on the cursor (also while it flies back to its slot). */
	@Inject(method = "extractFloatingItem", at = @At("HEAD"))
	private void skyglass$floating(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, String text, CallbackInfo ci) {
		if (GlassConfig.get().rarityMenus) Rarity.paint(graphics, stack, x - 1, y - 1, 18, 18);
	}
}
