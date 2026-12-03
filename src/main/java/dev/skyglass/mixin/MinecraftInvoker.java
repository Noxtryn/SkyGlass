package dev.skyglass.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's own right click, exactly as a press of the use key (1.56.33). */
@Mixin(Minecraft.class)
public interface MinecraftInvoker {
	@Invoker("startUseItem")
	void skyglass$startUseItem();

	@Invoker("startAttack")
	boolean skyglass$startAttack();
}
