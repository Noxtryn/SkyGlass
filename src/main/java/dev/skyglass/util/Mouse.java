package dev.skyglass.util;

/** Whether a mouse button is held right now (8.12.2026: from 26.4 on the game's MouseHandler no longer says it). */
public final class Mouse {
	private Mouse() {
	}

	/** {@code button} as {@link Mc#button} counts it: 0 left, 1 right, 2 middle. */
	public static boolean held(int button) {
		// #mc<26.4
		net.minecraft.client.MouseHandler m = net.minecraft.client.Minecraft.getInstance().mouseHandler;
		return button == 0 ? m.isLeftPressed() : button == 1 ? m.isRightPressed() : button == 2 && m.isMiddlePressed();
		// #end
		/* #mc26.4
		int sdl = button == 0 ? 1 : button == 1 ? 3 : button == 2 ? 2 : 0; // SDL counts left, middle, right
		return sdl > 0 && (org.lwjgl.sdl.SDLMouse.SDL_GetMouseState(null, null) & (1 << (sdl - 1))) != 0;
		#end */
	}
}
