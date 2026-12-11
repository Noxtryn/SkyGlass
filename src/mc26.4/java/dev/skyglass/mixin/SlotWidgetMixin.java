package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.skyglass.gui.GlassContainers;
import dev.skyglass.gui.MenuSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A slot of a menu (from 26.4 on): the tile behind its item, the marks over it, its light on glass and its tooltip - all of it in {@link MenuSlots}. */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {
	@Shadow
	@Final
	private Slot slot;
	@Shadow
	@Final
	protected static Identifier SLOT_HIGHLIGHT_FRONT_SPRITE;

	/**
	 * Every slot asks for its light twice, whether the mouse is on it or not: behind the item and over it. So this is right before the item and right after it
	 * (and its number) - where the menu of the older versions has "extractSlot".
	 */
	@WrapMethod(method = "extractSlotHighlight")
	private void skyglass$slot(GuiGraphicsExtractor g, Identifier sprite, Operation<Void> original) {
		Screen s = Minecraft.getInstance().gui.screen();
		AbstractWidget me = (AbstractWidget) (Object) this;
		boolean front = sprite == SLOT_HIGHLIGHT_FRONT_SPRITE;
		if (front) skyglass$paint(s, g, me, true);
		boolean light = me.isHovered() && slot.isHighlightable() || skyglass$byKeys(me);
		if (!light || !GlassContainers.enabled(s)) original.call(g, sprite);
		else if (front) MenuSlots.light(g, me.getX(), me.getY());
		if (!front) skyglass$paint(s, g, me, false);
	}

	/** You went to this slot with the keyboard. (One you clicked stays the focused one, too, while the mouse is long somewhere else - that does not count.) */
	@org.spongepowered.asm.mixin.Unique
	private static boolean skyglass$byKeys(AbstractWidget me) {
		return me.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
	}

	/** SkyGlass draws from the menu's corner, a widget from the screen's. */
	@org.spongepowered.asm.mixin.Unique
	private void skyglass$paint(Screen s, GuiGraphicsExtractor g, AbstractWidget me, boolean over) {
		g.pose().pushMatrix();
		try {
			g.pose().translate(me.getX() + 1 - slot.x, me.getY() + 1 - slot.y);
			if (over) MenuSlots.over(s, g, slot);
			else MenuSlots.under(g, slot);
		} finally {
			g.pose().popMatrix();
		}
	}

	@Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
	private void skyglass$tipStart(GuiGraphicsExtractor g, CallbackInfo ci) {
		AbstractWidget me = (AbstractWidget) (Object) this;
		if ((me.isHovered() || skyglass$byKeys(me)) && !MenuSlots.tip(slot)) ci.cancel();
	}

	@Inject(method = "extractTooltipForNextRenderPass", at = @At("RETURN"))
	private void skyglass$tipEnd(GuiGraphicsExtractor g, CallbackInfo ci) {
		MenuSlots.tipDone();
	}
}
