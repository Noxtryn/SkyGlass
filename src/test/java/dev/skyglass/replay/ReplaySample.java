package dev.skyglass.replay;

import dev.skyglass.look.Easel;
import net.minecraft.client.gui.Font;

/** The replay's window with a session put in, for the pictures of the themes. */
public final class ReplaySample {
	private ReplaySample() {
	}

	public static void draw(Easel e, Font f) throws Exception {
		ReplayScreen s = new ReplayScreen(SessionTest.sample());
		Easel.set(net.minecraft.client.gui.screens.Screen.class, s, "font", f);
		Easel.set(ReplayScreen.class, s, "at", 0.42f);
		s.width = 640;
		s.height = 360;
		int letters = dev.skyglass.gui.Letters.begin();
		s.extractRenderState(e, -1, -1, 0); // #mc<26.4
		//#mc26.4 s.extractRenderState(e);
		dev.skyglass.gui.Letters.end(letters);
	}
}
