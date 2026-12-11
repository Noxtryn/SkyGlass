package dev.skyglass.world;

import dev.skyglass.config.GlassConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;

/**
 * Lava in the accent colour: its own looping wave pictures (grey, so the colour is free) tinted with the accent. The pictures are set when
 * the game starts, so the switch needs a restart; a new accent colour is taken over at once (the world is drawn anew).
 */
public final class LavaTint {
	private LavaTint() {
	}

	private static int shown = -1;

	public static void init() {
		if (!GlassConfig.get().lavaAccent) return;
		FluidModel.Unbaked model = new FluidModel.Unbaked(new Material(Identifier.fromNamespaceAndPath("skyglass", "block/lava_still")),
				new Material(Identifier.fromNamespaceAndPath("skyglass", "block/lava_flow")), null, state -> 0xFF000000 | GlassConfig.get().accent);
		FluidRenderingRegistry.register(Fluids.LAVA, Fluids.FLOWING_LAVA, model); // #mc<26.4
		//#mc26.4 FluidRenderingRegistry.register(Fluids.LAVA, model);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			int a = GlassConfig.get().accent;
			if (a == shown) return;
			if (shown != -1 && mc.level != null) mc.levelRenderer.invalidateCompiledGeometry(mc.level, mc.options, mc.gameRenderer.mainCamera(), mc.getBlockColors());
			shown = a;
		});
	}
}
