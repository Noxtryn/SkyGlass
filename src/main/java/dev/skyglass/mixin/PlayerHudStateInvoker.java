package dev.skyglass.mixin;

import net.minecraft.client.gui.screens.inventory.InventoryScreen; // #mc<26.4
//#mc26.4 import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.LivingEntity; // #mc<26.4
//#mc26.4 import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Your figure as the inventory shows it, for the live player card (hud/PlayerHud). */
@Mixin(InventoryScreen.class) // #mc<26.4
//#mc26.4 @Mixin(EntityPortraitWidget.class)
public interface PlayerHudStateInvoker {
	@Invoker("extractRenderState")
	static EntityRenderState skyglass$extract(LivingEntity entity) { // #mc<26.4
	//#mc26.4 static EntityRenderState skyglass$extract(Entity entity) {
		throw new AssertionError();
	}
}
