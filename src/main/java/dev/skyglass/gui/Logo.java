package dev.skyglass.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The SkyGlass logo (a transparent picture, assets/skyglass/textures/gui/logo.png), drawn at any size. */
public final class Logo {
	private Logo() {
	}

	public static final Identifier TEX = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/logo.png");
	private static final int SIZE = 256;

	public static void draw(GuiGraphicsExtractor g, int x, int y, int size) {
		draw(g, x, y, size, 0xFFFFFFFF);
	}

	private static final Identifier TEX_16 = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/logo_16.png");
	private static final Identifier TEX_20 = Identifier.fromNamespaceAndPath("skyglass", "textures/gui/logo_20.png");

	/** Small sizes use pictures scaled down beforehand (the GUI samples without smoothing, so a big picture drawn tiny would flicker). */
	public static void draw(GuiGraphicsExtractor g, int x, int y, int size, int argb) {
		if (size == 16) g.blit(RenderPipelines.GUI_TEXTURED, TEX_16, x, y, 0f, 0f, 16, 16, 16, 16, 16, 16, argb);
		else if (size == 20) g.blit(RenderPipelines.GUI_TEXTURED, TEX_20, x, y, 0f, 0f, 20, 20, 20, 20, 20, 20, argb);
		else g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, 0f, 0f, size, size, SIZE, SIZE, SIZE, SIZE, argb);
	}
}
