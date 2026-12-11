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

	/** A picture that is painted again and again: paint into {@link #image}, then {@link #update}. */
	public static final class Canvas {
		// #mc<26.4
		private final net.minecraft.client.renderer.texture.DynamicTexture texture;

		private Canvas(Identifier id, String name, NativeImage image) {
			texture = new net.minecraft.client.renderer.texture.DynamicTexture(() -> name, image);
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

		private Canvas(Identifier id, String name, NativeImage image) {
			this.image = image;
			texture = net.minecraft.client.renderer.texture.TextureResources.from2dImage(() -> name, image);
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

	private static final Map<Identifier, Canvas> ALL = new HashMap<>();

	/** A picture that does not change; {@code image} belongs to it from now on. An earlier one of this id is freed. */
	public static void put(Identifier id, String name, NativeImage image) {
		Canvas c = canvas(id, name, image);
		//#mc26.4 c.done();
	}

	/** A picture that is painted again and again (see {@link Canvas}); {@code image} belongs to it from now on. */
	public static Canvas canvas(Identifier id, String name, NativeImage image) {
		drop(id);
		Canvas c = new Canvas(id, name, image);
		ALL.put(id, c);
		return c;
	}

	/** Frees the picture of this id, if there is one. */
	public static void drop(Identifier id) {
		Canvas c = ALL.remove(id);
		if (c != null) c.free(id);
	}
}
