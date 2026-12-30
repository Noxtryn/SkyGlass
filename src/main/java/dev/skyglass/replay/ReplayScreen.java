package dev.skyglass.replay;

import dev.skyglass.gui.Glass;
import dev.skyglass.sound.Tone;
import dev.skyglass.sound.Tones;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** This session once more (/sg replay): the map, the timeline to pull along, and what came in. A whole session plays in half a minute. */
public final class ReplayScreen extends Screen {
	private static final int H_PLAY = 1, H_LINE = 2, SIDE = 150;
	private static final float PLAY_MS = 30_000;

	private final Session session;
	private final ReplayArt art;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	/** The moment shown, 0..1 of the session. */
	private float at = 1f;
	private boolean playing, pulling;
	private long frameAt;
	private int lineX, lineW;

	public ReplayScreen() {
		this(Replay.SESSION);
	}

	ReplayScreen(Session s) {
		super(Component.literal("Replay"));
		session = s;
		art = new ReplayArt(s);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		long now = System.currentTimeMillis();
		if (playing && frameAt != 0) {
			at = Math.min(1f, at + Math.min(100, now - frameAt) / PLAY_MS);
			if (at >= 1f) playing = false;
		}
		frameAt = now;
		motion.frame();
		hits.clear();
		int w = Math.min(width - 16, 560), h = Math.min(height - 16, 330), x = (width - w) / 2, y = (height - h) / 2, in = 12;
		boolean any = session.length() >= 60_000;
		int side = Math.min(SIDE, w / 3), t = Math.round(session.length() * at), mw = w - side - in * 3, mh = h - 30 - 46 - in;
		Glass.begin();
		try {
			Glass.window(g, x, y, w, h);
			texts.add("Replay", x + in, y + 11, Ui.LABEL);
			if (any) {
				String len = ReplayArt.clock(session.length());
				texts.add(len, x + w - in - font.width(len), y + 11, Ui.SECONDARY);
				art.drawMap(g, font, texts, x + in, y + 28, mw, mh, t);
				art.drawSide(g, font, texts, x + in * 2 + mw, y + 32, side, t);
				int ly = y + h - in - 34;
				Controls.button(g, font, texts, x + in, ly + 8, 44, 18, playing ? "Pause" : "Play", Controls.Style.FILLED, motion.fade("play", Glass.inside(mx, my, x + in, ly + 8, 44, 18), 10f), 1f);
				hits.add(x + in, ly + 8, 44, 18, H_PLAY, 0, null);
				lineX = x + in + 52;
				lineW = w - in * 2 - 52;
				art.drawLine(g, lineX, ly, lineW, 34, t);
				hits.add(lineX, ly, lineW, 34, H_LINE, 0, null);
			} else {
				String say = "Nothing to show yet: play for a minute, then look again";
				texts.add(say, x + (w - font.width(say)) / 2, y + h / 2 - 4, Ui.SECONDARY);
			}
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
		if (any) art.drawIcons(g, x + in * 2 + mw, y + 32);
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		int i = hits.find(e.x(), e.y());
		if (i < 0) return super.mouseClicked(e, twice);
		if (hits.kind(i) == H_PLAY) {
			if (!playing && at >= 1f) at = 0f;
			playing = !playing;
			Tones.touch(Tone.TICK);
		} else {
			pulling = true;
			playing = false;
			pull(e.x());
		}
		return true;
	}

	private void pull(double mx) {
		at = Ui.clamp01((float) (mx - lineX - 6) / Math.max(1, lineW - 12));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (!pulling) return super.mouseDragged(e, dx, dy);
		pull(e.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		pulling = false;
		return super.mouseReleased(e);
	}
}
