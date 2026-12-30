package dev.skyglass.photo;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.LuckShow;
import dev.skyglass.gui.Pictures;
import dev.skyglass.gui.Theme;
import dev.skyglass.sound.Tone;
import dev.skyglass.sound.Tones;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Hits;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** After a photo was taken: the picture as it will be at the left, its light, frame and card at the right. What was chosen last stays for the next one. */
public final class PhotoScreen extends Screen {
	private static final Identifier SMALL = Identifier.fromNamespaceAndPath("skyglass", "photo/small"), LARGE = Identifier.fromNamespaceAndPath("skyglass", "photo/large");
	private static final int SIDE = 158, PAD = 12, MOST = 1280;
	private static final int H_LOOK = 1, H_LIGHT = 2, H_FRAME = 3, H_SHAPE = 4, H_CARD = 5, H_PLACE = 6, H_DROP = 7, H_SAVE = 8;
	private static final PhotoArt.Look LOOK = new PhotoArt.Look();

	private final Photo.Shot shot;
	private final int[] small;
	private final int sw, sh;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private final Hits hits = new Hits();
	/** What the small picture was made with. */
	private int madeLook = -1;
	private float madeLight;
	private boolean sliding;
	private int lightX, lightW;
	/** 0: choosing, 1: the next frame is the photo, 2: it is being written. */
	private int saving;

	PhotoScreen(Photo.Shot shot) {
		super(Component.literal("Photo"));
		this.shot = shot;
		float k = Math.min(1f, MOST / (float) shot.w());
		sw = Math.max(1, Math.round(shot.w() * k));
		sh = Math.max(1, Math.round(shot.h() * k));
		small = Grade.small(shot.pixels(), shot.w(), shot.h(), sw, sh);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, width, height, saving > 0 ? 0xFF000000 : 0xE60B0C10);
	}

	private static NativeImage image(int[] p, int w, int h) {
		NativeImage n = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) n.setPixel(x, y, p[y * w + x]);
		return n;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		int w = PhotoArt.width(LOOK.shape, width, height);
		if (saving == 1) { // this one frame: nothing but the photo, in the screen's own pixels
			PhotoArt.draw(g, font, LARGE, shot.w(), shot.h(), w, height, LOOK, shot.item(), shot.place(), shot.date());
			double s = minecraft.getWindow().getGuiScale();
			saving = 2;
			Photo.keep((int) Math.floor(w * s), (int) Math.floor(height * s), file -> {
				if (minecraft.gui.screen() == this) onClose();
				LuckShow.say(file == null ? "The photo could not be saved" : "Photo saved", file == null ? Hues.BAD : Hues.GOOD);
				if (file != null) Tones.touch(Tone.DONE);
			});
			return;
		}
		if (saving == 2) {
			PhotoArt.draw(g, font, LARGE, shot.w(), shot.h(), w, height, LOOK, shot.item(), shot.place(), shot.date());
			return;
		}
		motion.frame();
		hits.clear();
		if (madeLook != LOOK.look || madeLight != LOOK.light) {
			madeLook = LOOK.look;
			madeLight = LOOK.light;
			Pictures.smooth(SMALL, "SkyGlass photo", image(Grade.apply(small, sw, sh, madeLook, madeLight), sw, sh));
		}
		int px = width - SIDE - PAD, room = px - 2 * PAD;
		float k = Math.min(room / (float) w, (height - 2 * PAD) / (float) height);
		float x = PAD + (room - w * k) / 2, y = (height - height * k) / 2;
		if (!Theme.classic()) Glass.shadow(g, Math.round(x), Math.round(y), Math.round(w * k), Math.round(height * k), 2, 10, 110);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(k, k);
		try {
			PhotoArt.draw(g, font, SMALL, sw, sh, w, height, LOOK, shot.item(), shot.place(), shot.date());
		} finally {
			g.pose().popMatrix();
		}
		g.nextStratum();
		side(g, mx, my, px);
	}

	private void side(GuiGraphicsExtractor g, int mx, int my, int x) {
		boolean item = !shot.item().isEmpty(), place = !shot.place().isEmpty();
		int h = Math.min(height - 8, 208), y = (height - h) / 2, in = x + 11, w = SIDE - 22;
		Glass.begin();
		try {
			Glass.window(g, x, y, SIDE, h);
			texts.add("Photo", in, y + 10, Ui.LABEL);
			int at = y + 26, bw = (w - 6) / 3;
			for (int i = 0; i < Grade.LOOKS.length; i++) {
				int bx = in + i % 3 * (bw + 3), by = at + i / 3 * 19;
				Controls.button(g, font, texts, bx, by, bw, 16, Grade.LOOKS[i], i == LOOK.look ? Controls.Style.FILLED : Controls.Style.GRAY, motion.fade("l" + i, inside(mx, my, bx, by, bw, 16), 10f), 1f);
				hits.add(bx, by, bw, 16, H_LOOK, i, null);
			}
			at += 43;
			texts.add("Light", in, at + 4, Ui.SECONDARY);
			lightX = in + 34;
			lightW = w - 38;
			Controls.slider(g, lightX, at, lightW, (LOOK.light + 1) / 2, motion.fade("light", sliding || inside(mx, my, lightX, at, lightW, 16), 10f), 1f);
			hits.add(lightX - 6, at, lightW + 12, 16, H_LIGHT, 0, null);
			at += 24;
			at = segments(g, mx, my, in, at, w, "Frame", PhotoArt.FRAMES, LOOK.frame, H_FRAME);
			at = segments(g, mx, my, in, at, w, "Shape", PhotoArt.SHAPES, LOOK.shape, H_SHAPE);
			toggle(g, in, at, w, item ? "Item card" : "Item card (hold one)", item && LOOK.card, item, H_CARD);
			toggle(g, in, at + 19, w, "Place and date", place && LOOK.place, place, H_PLACE);
			int half = (w - 6) / 2, by = y + h - 28;
			Controls.button(g, font, texts, in, by, half, 18, "Discard", Controls.Style.GRAY, motion.fade("drop", inside(mx, my, in, by, half, 18), 10f), 1f);
			hits.add(in, by, half, 18, H_DROP, 0, null);
			Controls.button(g, font, texts, in + half + 6, by, w - half - 6, 18, "Save", Controls.Style.FILLED, motion.fade("save", inside(mx, my, in + half + 6, by, w - half - 6, 18), 10f), 1f);
			hits.add(in + half + 6, by, w - half - 6, 18, H_SAVE, 0, null);
		} finally {
			Glass.end(g);
		}
		texts.flush(g, font);
	}

	private int segments(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String name, String[] items, int chosen, int kind) {
		int from = x + 34, sw = w - 34, each = (sw - 4) / items.length;
		texts.add(name, x, y + 4, Ui.SECONDARY);
		int hover = inside(mx, my, from + 2, y, each * items.length, 16) ? (mx - from - 2) / each : -1;
		Controls.segmented(g, font, texts, from, y, sw, items, motion.spring(name, chosen), chosen, hover, 1f);
		for (int i = 0; i < items.length; i++) hits.add(from + 2 + i * each, y, each, 16, kind, i, null);
		return y + 21;
	}

	private void toggle(GuiGraphicsExtractor g, int x, int y, int w, String name, boolean on, boolean can, int kind) {
		texts.add(name, x, y + 4, can ? Ui.LABEL : Ui.TERTIARY);
		Controls.toggle(g, x + w - Controls.SWITCH_W, y, motion.spring("t" + kind, on ? 1 : 0), can ? 1f : 0.4f);
		if (can) hits.add(x, y, w, 16, kind, 0, null);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return Glass.inside(mx, my, x, y, w, h);
	}

	// ------------------------------------------------------------------------------------------------ input

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		int i = saving > 0 ? -1 : hits.find(e.x(), e.y());
		if (i < 0) return super.mouseClicked(e, twice);
		switch (hits.kind(i)) {
			case H_LOOK -> LOOK.look = hits.index(i);
			case H_FRAME -> LOOK.frame = hits.index(i);
			case H_SHAPE -> LOOK.shape = hits.index(i);
			case H_LIGHT -> {
				sliding = true;
				slide(e.x());
				return true;
			}
			case H_CARD -> {
				LOOK.card = !LOOK.card;
				Tones.touch(LOOK.card ? Tone.ON : Tone.OFF);
				return true;
			}
			case H_PLACE -> {
				LOOK.place = !LOOK.place;
				Tones.touch(LOOK.place ? Tone.ON : Tone.OFF);
				return true;
			}
			case H_DROP -> {
				onClose();
				return true;
			}
			default -> {
				Pictures.smooth(LARGE, "SkyGlass photo, whole", image(Grade.apply(shot.pixels(), shot.w(), shot.h(), LOOK.look, LOOK.light), shot.w(), shot.h()));
				saving = 1;
				return true;
			}
		}
		Tones.touch(Tone.TICK);
		return true;
	}

	private void slide(double mx) {
		float v = Ui.clamp01((float) (mx - lightX) / Math.max(1, lightW)) * 2 - 1;
		LOOK.light = Math.abs(v) < 0.05f ? 0 : Math.round(v * 40) / 40f; // the middle is easy to find again
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (!sliding) return super.mouseDragged(e, dx, dy);
		slide(e.x());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		sliding = false;
		return super.mouseReleased(e);
	}

	@Override
	public void removed() {
		Pictures.drop(SMALL);
		Pictures.drop(LARGE);
	}
}
