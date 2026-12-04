package dev.skyglass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.skyglass.combat.Ghosts;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Other pictures for some items - the Ghost Vacuum look and SkyGlass's menu icons (4.20) - on render copies only, so Hypixel's actual stack data is never changed. */
@Mixin(ItemModelResolver.class)
public abstract class GhostVacuumItemModelMixin {
	private static final Identifier VACUUM_MODEL = Identifier.fromNamespaceAndPath("skyglass", "ghost_vacuum_gauntlet");
	private static final Identifier VACUUM_HUD_MODEL = Identifier.fromNamespaceAndPath("skyglass", "ghost_vacuum_gauntlet_hud");

	@WrapMethod(method = "appendItemLayers")
	private void skyglass$ghostVacuum(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, Level level,
			ItemOwner owner, int seed, Operation<Void> original) {
		if (!Ghosts.vacuumGauntlet(stack) || VACUUM_HUD_MODEL.equals(stack.get(DataComponents.ITEM_MODEL))) {
			boolean swap = context == ItemDisplayContext.GUI || dev.skyglass.packs.SkinSwap.menuStar(stack); // the diamond in the hand too
			original.call(state, swap ? dev.skyglass.packs.SkinSwap.shown(stack) : stack, context, level, owner, seed);
			return;
		}

		ItemStack rendered = stack.copy();
		rendered.set(DataComponents.ITEM_MODEL, VACUUM_MODEL);
		original.call(state, rendered, context, level, owner, seed);
	}
}
