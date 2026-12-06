package dev.skyglass.mixin;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.gui.GlassTip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every tooltip box as rounded glass, with the item's rarity colour as its border - also the ones with their own tooltip style (SkyBlock's
 * resource pack gives items a style per rarity; its name tells the colour when the lore does not).
 */
@Mixin(TooltipRenderUtil.class)
public abstract class TooltipRenderUtilMixin {
	@Inject(method = "extractTooltipBackground", at = @At("HEAD"), cancellable = true)
	private static void skyglass$glass(GuiGraphicsExtractor graphics, int x, int y, int width, int height, Identifier style, CallbackInfo ci) {
		if (!GlassConfig.get().glassTooltips || dev.skyglass.gui.Theme.classic()) return;
		int rgb = GlassTip.rgb;
		if (rgb < 0 && style != null) rgb = fromStyle(style.getPath());
		GlassKit.tooltip(graphics, x - 4, y - 4, width + 8, height + 8, rgb);
		ci.cancel();
	}

	/** The rarity a tooltip style is named after ("tooltip/legendary", "rare_frame", ...), as a colour; -1 when the name says none. */
	@org.spongepowered.asm.mixin.Unique
	private static int fromStyle(String path) {
		String p = path.toLowerCase(java.util.Locale.ROOT);
		String[][] names = {{"very_special", "SPECIAL"}, {"veryspecial", "SPECIAL"}, {"uncommon", "UNCOMMON"}, {"common", "COMMON"}, {"rare", "RARE"}, {"epic", "EPIC"},
				{"legendary", "LEGENDARY"}, {"mythic", "MYTHIC"}, {"divine", "DIVINE"}, {"special", "SPECIAL"}, {"ultimate", "ULTIMATE"}, {"supreme", "SUPREME"}, {"admin", "ADMIN"}};
		for (String[] n : names) {
			if (p.contains(n[0])) {
				try {
					return dev.skyglass.data.Rarity.valueOf(n[1]).rgb;
				} catch (IllegalArgumentException ignored) {
					return -1;
				}
			}
		}
		return -1;
	}
}
