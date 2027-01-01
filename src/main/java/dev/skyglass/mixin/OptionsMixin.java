package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skyglass.gui.CrosshairBridge;
import dev.skyglass.world.ClearSky;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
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

	/** SkyGlass's own sky has no clouds (world/ClearSky); the setting itself stays as it is. */
	@ModifyReturnValue(method = "getCloudStatus", at = @At("RETURN"), require = 0)
	private CloudStatus skyglass$noClouds(CloudStatus clouds) {
		return ClearSky.on() ? CloudStatus.OFF : clouds;
	}
}
