package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skyglass.gui.CrosshairBridge;
import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The crosshair of a third person view is drawn like the one of the first person (see {@link CrosshairBridge}); everybody else hears the view it is. */
@Mixin(Options.class)
public abstract class OptionsMixin {
	@ModifyReturnValue(method = "getCameraType", at = @At("RETURN"))
	private CameraType skyglass$crosshairView(CameraType view) {
		return CrosshairBridge.asFirstPerson ? CameraType.FIRST_PERSON : view;
	}
}
