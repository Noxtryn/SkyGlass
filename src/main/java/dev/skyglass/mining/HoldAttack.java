package dev.skyglass.mining;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.util.Mc;
import net.minecraft.client.Minecraft;

/** A second source for vanilla's held attack state. No clicks or changes to the physical binding. */
public final class HoldAttack {
	public static final String KEY = "@holdAttack";
	private static final HoldAttack INSTANCE = new HoldAttack();
	private static java.lang.ref.WeakReference<net.minecraft.client.multiplayer.ClientLevel> world = new java.lang.ref.WeakReference<>(null);
	private int binding = -1;
	private boolean down;
	private boolean held;

	HoldAttack() {}

	public static void tick(Minecraft mc) {
		var keys = GlassConfig.get().keybinds;
		Integer key = keys == null ? null : keys.get(KEY);
		int code = key == null ? -1 : key;
		if (code < 0 && INSTANCE.binding < 0) return;
		boolean changed = world.get() != mc.level;
		if (changed) world = new java.lang.ref.WeakReference<>(mc.level);
		boolean ready = !changed && mc.player != null && mc.player.isAlive() && mc.level != null
				&& mc.gui.screen() == null && mc.isWindowActive() && mc.mouseHandler.isMouseGrabbed();
		INSTANCE.update(code, code >= 0 && Mc.keyDown(code), ready);
	}

	public static boolean active() {
		return INSTANCE.held;
	}

	boolean update(int code, boolean pressed, boolean ready) {
		// A key still down after binding, leaving a menu or returning to the game is not a new press.
		if (!ready || code < 0 || code != binding) held = false;
		else if (pressed && !down) held = !held;
		binding = code;
		down = pressed;
		return held;
	}
}
