package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skyglass.client.Menus;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** SkyGlass's title and pause menu in place of the game's (client/Menus): where every screen is opened, and where the game makes a title screen itself. */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen skyglass$menu(Screen s) {
		Screen to = Menus.own(s);
		dev.skyglass.sound.Tones.screen(((Gui) (Object) this).screen(), to);
		return to;
	}

	@ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "()Lnet/minecraft/client/gui/screens/TitleScreen;"))
	private TitleScreen skyglass$title(TitleScreen s) {
		return Menus.own(s) instanceof TitleScreen t ? t : s;
	}
}
