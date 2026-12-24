package dev.skyglass.gui;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Pictures SkyGlass paints or reads itself, handed to the game as textures - the one place that knows how each Minecraft version wants them
 * (8.12.2026: 26.4 has no DynamicTexture any more). On the render thread only.
 */
public final class Pictures {
	private Pictures() {
	}

	/** How a picture is drawn in another size or turned: as the game does it (hard pixels, and beyond its edge it begins anew), or so that its edge goes on, with hard or soft pixels. */
	private enum Way {
		GAME, HARD, SOFT
	}

	/** A picture that is painted again and again: paint into {@link #image}, then {@link #update}. */
	public static final class Canvas {
		// #mc<26.4
		private final net.minecraft.client.renderer.texture.DynamicTexture texture;

		private Canvas(Identifier id, String name, NativeImage image, Way way) {
			texture = way == Way.GAME ? new net.minecraft.client.renderer.texture.DynamicTexture(() -> name, image) : new Held(name, image, way == Way.SOFT);
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}

		public NativeImage image() {
			return texture.getPixels();
		}

		public void update() {
			texture.upload();
		}

		private void free(Identifier id) {
			Minecraft.getInstance().getTextureManager().release(id); // closes the texture and its image
		}
		// #end
		/* #mc26.4
		private final net.minecraft.client.renderer.texture.TextureResources texture;
		private NativeImage image;

		private Canvas(Identifier id, String name, NativeImage image, Way way) {
			this.image = image;
			texture = way == Way.GAME ? net.minecraft.client.renderer.texture.TextureResources.from2dImage(() -> name, image)
					: net.minecraft.client.renderer.texture.TextureResources.from2dImage(() -> name, image, com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
							.getClampToEdge(way == Way.SOFT ? com.mojang.renderpearl.api.textures.FilterMode.LINEAR : com.mojang.renderpearl.api.textures.FilterMode.NEAREST));
			Minecraft.getInstance().getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(texture));
		}

		public NativeImage image() {
			return image;
		}

		public void update() {
			image.writeToGpuTexture(com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder(), texture.texture());
		}

		private void free(Identifier id) {
			Minecraft.getInstance().getTextureManager().release(id); // it only forgets it: what it was given belongs to us
			texture.close();
			done();
		}

		// it lies on the graphics card, its image is no longer needed
		private void done() {
			if (image != null) image.close();
			image = null;
		}
		#end */
	}

	// #mc<26.4
	/** A texture whose edge goes on beyond it; soft: its pixels run into each other when it is drawn bigger or smaller (6.4: photos, not pixel art). */
	private static final class Held extends net.minecraft.client.renderer.texture.DynamicTexture {
		private Held(String name, NativeImage image, boolean soft) {
			super(() -> name, image);
			var filter = soft ? com.mojang.blaze3d.textures.FilterMode.LINEAR : com.mojang.blaze3d.textures.FilterMode.NEAREST; // #mc26.2
			//#mc26.3 var filter = soft ? com.mojang.renderpearl.api.textures.FilterMode.LINEAR : com.mojang.renderpearl.api.textures.FilterMode.NEAREST;
			sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(filter);
		}
	}
	// #end

	private static final Map<Identifier, Canvas> ALL = new HashMap<>();

	/** A picture that does not change; {@code image} belongs to it from now on. An earlier one of this id is freed. */
	public static void put(Identifier id, String name, NativeImage image) {
		Canvas c = canvas(id, name, image);
		//#mc26.4 c.done();
	}

	/** Like {@link #put}, for a photo or a drawn map: soft instead of hard pixels when it is drawn in another size. */
	public static void smooth(Identifier id, String name, NativeImage image) {
		Canvas c = canvas(id, name, image, Way.SOFT);
		//#mc26.4 c.done();
	}

	/** A picture that is painted again and again (see {@link Canvas}); {@code image} belongs to it from now on. */
	public static Canvas canvas(Identifier id, String name, NativeImage image) {
		return canvas(id, name, image, Way.GAME);
	}

	/** The same for one of which a turned piece is drawn: beyond the picture its edge goes on. {@code soft}: no hard pixels. */
	public static Canvas held(Identifier id, String name, NativeImage image, boolean soft) {
		return canvas(id, name, image, soft ? Way.SOFT : Way.HARD);
	}

	private static Canvas canvas(Identifier id, String name, NativeImage image, Way way) {
		drop(id);
		Canvas c = new Canvas(id, name, image, way);
		ALL.put(id, c);
		return c;
	}

	/** Frees the picture of this id, if there is one. */
	public static void drop(Identifier id) {
		Canvas c = ALL.remove(id);
		if (c != null) c.free(id);
	}
}
