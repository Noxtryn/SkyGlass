package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.skyglass.util.WheelClicks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.util.Util;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The hotbar (and a bundle) goes on by one slot with every click of the wheel, also with a wheel that reports a click in many parts ({@link WheelClicks}). */
@Mixin(ScrollWheelHandler.class)
public abstract class ScrollWheelHandlerMixin {
	@Unique private final WheelClicks skyglass$across = new WheelClicks(), skyglass$along = new WheelClicks();

	@WrapMethod(method = "onMouseScroll")
	private Vector2i skyglass$wholeClicks(double x, double y, Operation<Vector2i> original) {
		// what one click is worth here: Scroll Sensitivity is already in the numbers, and a click has to be a click with any of them
		double click = Minecraft.getInstance().options.mouseWheelSensitivity().get();
		if (!(click > 0)) return original.call(x, y);
		long now = Util.getMillis();
		int across = skyglass$across.add(x / click, now), along = skyglass$along.add(y / click, now);
		// nothing whole yet: the game must not hear of it, a 0 would make it forget what it has counted
		return across == 0 && along == 0 ? new Vector2i() : original.call(across * click, along * click);
	}
}
