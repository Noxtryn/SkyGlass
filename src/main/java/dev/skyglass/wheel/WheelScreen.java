package dev.skyglass.wheel;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Keybinds;
import dev.skyglass.sound.Tone;
import dev.skyglass.sound.Tones;
import dev.skyglass.ui.Motion;
import dev.skyglass.util.Mc;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The Glass Wheel (SkyGlass 7, phase 4): hold its key, point, let go. One hold sends one command, the one you would have typed; let go in the middle,
 * or press Esc, and nothing happens.
 */
public final class WheelScreen extends Screen {
	/** The key that shows it, while it is held. */
	public static final String KEY = "@wheel";

	private final int key;
	private final Island island;
	private final List<Slot> slots;
	private final boolean[] off = new boolean[WheelBook.PLACES];
	private final float[] light = new float[WheelBook.PLACES];
	private final Motion motion = new Motion();
	/** Where the mouse was at first: one points from there, wherever the system has put it. */
	private float fromX = Float.NaN, fromY;
	private int chosen = -1;
	private boolean done;
	private static long sentAt;

	private WheelScreen(int key) {
		super(Component.literal("Glass Wheel"));
		this.key = key;
		GlassConfig cfg = GlassConfig.get();
		island = BoardReader.island();
		slots = WheelBook.on(island, cfg.wheel, cfg.aliases);
		for (int i = 0; i < off.length; i++) off[i] = island.run() && slots.get(i).leaves();
	}

	/** Its key was pressed. */
	public static void open(Minecraft mc) {
		GlassConfig cfg = GlassConfig.get();
		Integer key = cfg.keybinds.get(KEY);
		if (!cfg.glassWheel || key == null || mc.player == null) return;
		var st = BoardReader.state();
		if ((st == null || !st.skyblock) && !BoardReader.isDemo()) return; // its commands are SkyBlock's
		mc.gui.setScreen(new WheelScreen(key));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, 0x38000000); // the world stays in sight
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		point(mx, my);
		for (int i = 0; i < light.length; i++) light[i] = motion.fade(i, i == chosen && !off[i], 14f);
		WheelArt.draw(g, font, width / 2f, height / 2f, slots, light, off, chosen, island == Island.UNKNOWN ? "SkyBlock" : island.display, "Let go: nothing");
	}

	private void point(double mx, double my) {
		if (Float.isNaN(fromX)) {
			fromX = (float) mx;
			fromY = (float) my;
			if (Math.hypot(mx - width / 2f, my - height / 2f) < 4) { // it is in the middle, as it should be
				fromX = width / 2f;
				fromY = height / 2f;
			}
		}
		int at = WheelBook.at((float) mx - fromX, (float) my - fromY, WheelArt.STILL);
		if (at == chosen) return;
		chosen = at;
		if (at >= 0 && !off[at]) Tones.touch(Tone.TICK);
	}

	@Override
	public boolean keyReleased(KeyEvent e) {
		if (!Mc.is(e, key)) return super.keyReleased(e);
		letGo();
		return true;
	}

	/** A mouse button as its key, and a key that was let go while the window was not looked at. */
	@Override
	public void tick() {
		if (Mc.keyDown(key)) return;
		if (!minecraft.isWindowActive()) chosen = -1;
		letGo();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (Mc.MOUSE + Mc.button(e) == key) return true;
		point(e.x(), e.y());
		letGo();
		return true;
	}

	private void letGo() {
		if (done) return;
		done = true;
		Slot s = chosen < 0 || off[chosen] ? null : slots.get(chosen);
		Minecraft mc = minecraft;
		onClose();
		if (s == null || mc.player == null) return;
		if (s.act().startsWith("@")) {
			Keybinds.action(mc, s.act());
			return;
		}
		long now = System.currentTimeMillis();
		if (now - sentAt < GlassConfig.get().commandCooldownMs) return;
		sentAt = now;
		mc.player.connection.sendCommand(s.act());
	}
}
