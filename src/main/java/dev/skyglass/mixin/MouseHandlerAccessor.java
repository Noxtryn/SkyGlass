package dev.skyglass.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the game thinks the mouse is: inventory/CursorKeep puts it back after a menu closed and the next one opened (1.58). */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	double skyglass$x();

	@Accessor("ypos")
	double skyglass$y();

	@Accessor("xpos")
	void skyglass$setX(double x);

	@Accessor("ypos")
	void skyglass$setY(double y);
}
