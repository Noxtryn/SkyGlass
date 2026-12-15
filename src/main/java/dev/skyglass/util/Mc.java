package dev.skyglass.util;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Where Minecraft 26.2 and 26.3 differ and SkyGlass must not care (5.0, docs/WORKFLOW.md "Zwei Minecraft-Versionen"): opening a link,
 * keys and mouse buttons, a few renamed calls. Everything else asks here, so the two versions differ in this file (and in {@link Pk})
 * instead of all over the code.
 * <p>
 * <b>Keys.</b> 26.3 left GLFW: its key numbers are others (A is 4, not 65) and so are its mouse buttons (left 1, right 3; before 0 and
 * 1). The config keeps the numbers of 26.2 for every saved key, so one config works in both versions: {@link #key} turns a saved number
 * into the game's own, {@link #saved} the other way round. Compare a pressed key with a saved one through {@link #is}, ask whether a
 * saved key is held through {@link #keyDown}, and read a click's button through {@link #button}.
 */
public final class Mc {
	private Mc() {
	}

	/** Opens a web address in the system's browser. */
	public static void openUri(String url) {
		net.minecraft.util.Util.getPlatform().openUri(url); // #mc26.2
		/* #mc26.3
		try {
			com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(url));
		} catch (RuntimeException e) {
			// not an address the system can open
		}
		#end */
	}

	/** Opens a folder in the system's file manager. */
	public static void openPath(Path path) {
		net.minecraft.util.Util.getPlatform().openPath(path); // #mc26.2
		//#mc26.3 com.mojang.blaze3d.Blaze3D.openPath(path);
	}

	// ------------------------------------------------------------------------------------------------ keys

	/* #mc26.3
	// saved number (26.2), the game's number (26.3) - made from the two versions' InputConstants, matched by name
	private static final int[] PAIRS = {48,39, 49,30, 50,31, 51,32, 52,33, 53,34, 54,35, 55,36, 56,37, 57,38, 65,4, 334,87, 39,52, 66,5, 92,49, 259,42, 67,6, 280,57, 44,54, 68,7, 261,76, 264,81, 69,8, 269,77, 61,46, 256,41, 70,9, 290,58, 299,67, 300,68, 301,69, 302,104, 303,105, 304,106, 305,107, 306,108, 307,109, 308,110, 291,59, 309,111, 310,112, 311,113, 312,114, 313,115, 292,60, 293,61, 294,62, 295,63, 296,64, 297,65, 298,66, 71,10, 96,53, 72,11, 268,74, 73,12, 260,73, 74,13, 75,14, 76,15, 342,226, 91,47, 341,224, 263,80, 340,225, 77,16, 45,45, 332,85, 78,17, 282,83, 320,98, 321,89, 322,90, 323,91, 324,92, 325,93, 326,94, 327,95, 328,96, 329,97, 330,220, 335,88, 336,103, 79,18, 80,19, 267,78, 266,75, 284,72, 46,55, 283,70, 81,20, 82,21, 346,230, 93,48, 345,228, 257,40, 262,79, 344,229, 83,22, 281,71, 59,51, 47,56, 32,44, 84,23, 258,43, 85,24, 265,82, 86,25, 87,26, 88,27, 89,28, 90,29, 343,227, 347,231};
	private static final java.util.Map<Integer, Integer> TO_GAME = new java.util.HashMap<>(), TO_SAVED = new java.util.HashMap<>();
	static {
		for (int i = 0; i + 1 < PAIRS.length; i += 2) {
			TO_GAME.put(PAIRS[i], PAIRS[i + 1]);
			TO_SAVED.put(PAIRS[i + 1], PAIRS[i]);
		}
	}
	#end */

	/** A saved key number as the running game counts it (-1 stays -1; an unknown one has no key). */
	public static int key(int saved) {
		//#mc26.3 if (saved >= 0) return TO_GAME.getOrDefault(saved, -1);
		return saved;
	}

	/** The running game's key number as the config keeps it. */
	public static int saved(int game) {
		//#mc26.3 if (game >= 0) return TO_SAVED.getOrDefault(game, -1);
		return game;
	}

	/**
	 * A mouse button among the saved keys (6.12.2026, the farming keys): this plus the button as {@link #button} counts it - 1000 left,
	 * 1001 right, 1002 middle, 1003 and 1004 the side buttons.
	 */
	public static final int MOUSE = 1000;

	/** The game's own key or mouse button as the config keeps it; -1 for one it cannot keep. */
	public static int saved(InputConstants.Key k) {
		if (k.getType() == InputConstants.Type.SCANCODE) return -1; // #mc26.2
		return k.getType() == InputConstants.Type.MOUSE ? MOUSE + button(k.getValue()) : saved(k.getValue());
	}

	/** Whether the pressed key is the saved one (a saved key below 0 is no key). */
	public static boolean is(KeyEvent e, int saved) {
		return saved >= 0 && saved(e.key()) == saved;
	}

	/** Whether the saved key is held right now. */
	public static boolean keyDown(int saved) {
		if (saved >= MOUSE) {
			net.minecraft.client.MouseHandler m = Minecraft.getInstance().mouseHandler;
			return switch (saved - MOUSE) {
				case 0 -> m.isLeftPressed();
				case 1 -> m.isRightPressed();
				case 2 -> m.isMiddlePressed();
				default -> false; // the game does not keep the side buttons
			};
		}
		int k = key(saved);
		if (k < 0) return false;
		return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), k); // #mc26.2
		//#mc26.3 return InputConstants.isKeyDown(k);
	}

	/** The hardware state of a game's binding, even while its KeyMapping is being driven by a tool. */
	public static boolean physicalKeyDown(Minecraft mc, InputConstants.Key key) {
		int value = key.getValue();
		if (value < 0) return false;
		if (key.getType() == InputConstants.Type.MOUSE) {
			return org.lwjgl.glfw.GLFW.glfwGetMouseButton(mc.getWindow().handle(), value) == org.lwjgl.glfw.GLFW.GLFW_PRESS; // #mc26.2
			//#mc26.3 return value > 0 && value <= 8 && (org.lwjgl.sdl.SDLMouse.SDL_GetMouseState(null, null) & (1 << (value - 1))) != 0;
		}
		return InputConstants.isKeyDown(mc.getWindow(), value); // #mc26.2
		//#mc26.3 return InputConstants.isKeyDown(value);
	}

	/** The saved key's name as the player's keyboard shows it. */
	public static String keyName(int saved) {
		if (saved >= MOUSE) return saved == MOUSE ? "Left Mouse" : saved == MOUSE + 1 ? "Right Mouse" : saved == MOUSE + 2 ? "Middle Mouse" : "Mouse " + (saved - MOUSE + 1);
		return InputConstants.Type.KEYSYM.getOrCreate(key(saved)).getDisplayName().getString(); // #mc26.2
		//#mc26.3 return InputConstants.Type.KEYBOARD.getOrCreate(key(saved)).getDisplayName().getString();
	}

	/** The digit of a number key (0 to 9), or -1. */
	public static int digit(KeyEvent e) {
		return e.getDigit(); // #mc26.2
		//#mc26.3 return InputConstants.getKey(e).getNumericKeyValue().orElse(-1);
	}

	/**
	 * The pressed mouse button as SkyGlass counts it everywhere: 0 left, 1 right, 2 middle, 3 and 4 the side buttons - the numbers of
	 * 26.2, which are also the ones a container click sends to the server. Read a click's button only through this.
	 */
	public static int button(net.minecraft.client.input.MouseButtonEvent e) {
		return button(e.button());
	}

	private static int button(int b) {
		/* #mc26.3
		if (b == InputConstants.MOUSE_BUTTON_LEFT) return 0;
		if (b == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
		if (b == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
		if (b >= 4) return b - 1;
		#end */
		return b;
	}

	/** Gives the mouse back to the player at x, y (a menu opened). */
	public static void releaseMouse(double x, double y) {
		InputConstants.grabOrReleaseMouse(Minecraft.getInstance().getWindow(), InputConstants.CURSOR_NORMAL, x, y); // #mc26.2
		//#mc26.3 InputConstants.releaseMouse(Minecraft.getInstance().getWindow(), x, y);
	}

	// ------------------------------------------------------------------------------------------------ the world

	/** The standard main-hand swing and its matching game packet. */
	public static void swingMainHand(LocalPlayer player) {
		player.swing(InteractionHand.MAIN_HAND); // #mc26.2
		/* #mc26.3
		player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
		player.connection.send(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
		#end */
	}

	/** Where the server last said this entity is going (its interpolation target), or null. */
	public static Vec3 target(Entity e) {
		var ih = e.getInterpolation();
		if (ih == null) return null;
		return ih.position(); // #mc26.2
		//#mc26.3 var t = ih.target(); return t == null ? null : t.position();
	}
}
