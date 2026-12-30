package dev.skyglass.mixin;

import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The text of a line of a tooltip (see tooltip/TipCards). */
@Mixin(ClientTextTooltip.class)
public interface ClientTextTooltipAccessor {
	@Accessor("text")
	FormattedCharSequence skyglass$text();
}
