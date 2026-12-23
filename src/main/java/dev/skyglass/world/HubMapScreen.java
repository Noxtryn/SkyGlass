package dev.skyglass.world;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.client.GlassButton;
import dev.skyglass.client.GlassButton.Look;
import dev.skyglass.client.Icon;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import dev.skyglass.gui.MenuBackdrop;
import dev.skyglass.gui.Theme;
import dev.skyglass.ui.Controls;
import dev.skyglass.ui.Motion;
import dev.skyglass.ui.Texts;
import dev.skyglass.ui.Ui;
import dev.skyglass.util.PickFile;
import dev.skyglass.util.PictureFile;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** The window for {@link HubMap} ({@code /sg hubmap}): the picture as it will hang at the left, where it comes from, how it fits and which wall at the right. */
public final class HubMapScreen extends Screen {
	private static final int W = 404, HEAD = 46, PW = 208, PH = 132;
	private static final String[] FITS = {"Fill", "Whole", "Stretch"};
	private int H = 236;
	private final Screen parent;
	private final Motion motion = new Motion();
	private final Texts texts = new Texts();
	private EditBox source;
	private int x, y;
	private String before = "", note = "";
	private boolean filling;

	public HubMapScreen(Screen parent) {
		super(Component.literal("Hub map"));
		this.parent = parent;
	}

	private static GlassConfig cfg() {
		return GlassConfig.get();
	}

	private int fx() {
		return x + PW + 28;
	}

	private int fw() {
		return W - PW - 42;
	}

	@Override
	protected void init() {
		String kept = source == null ? cfg().hubMapImage : source.getValue();
		H = Math.min(236, height - 6);
		x = (width - W) / 2;
		y = Math.max(2, (height - H) / 2);
		int fx = fx(), fw = fw(), half = (fw - 6) / 2;
		source = new EditBox(font, fx + 7, y + HEAD + 26, fw - 14, 10, Component.literal("Link or file"));
		source.setBordered(false);
		source.setMaxLength(2000);
		source.setTextColor(Ui.LABEL);
		source.setTextShadow(false);
		source.setHint(Component.literal("https://... or a path").withStyle(s -> s.withColor(Ui.TERTIARY & 0xFFFFFF)));
		source.setResponder(this::typed);
		put(kept);
		addRenderableWidget(source);
		addRenderableWidget(GlassButton.of(Look.GLASS, null, "Choose file", this::pick).at(fx, y + HEAD + 44, half, 18));
		addRenderableWidget(GlassButton.of(Look.GLASS, null, "Paste", this::paste).at(fx + half + 6, y + HEAD + 44, fw - half - 6, 18));
		boolean own = !cfg().hubMapBoard.isEmpty();
		addRenderableWidget(GlassButton.of(Look.GLASS, null, "The one I look at", () -> {
			note = HubMap.take(minecraft);
			again();
		}).at(fx, y + HEAD + 128, own ? fw - 58 : fw, 18));
		if (own) addRenderableWidget(GlassButton.of(Look.GLASS, null, "Biggest", () -> {
			HubMap.auto(minecraft);
			note = "";
			again();
		}).at(fx + fw - 52, y + HEAD + 128, 52, 18));
		addRenderableWidget(GlassButton.of(Look.DANGER, null, "Remove", this::remove).at(fx, y + H - 30, half, 18)).active = !cfg().hubMapImage.isEmpty();
		addRenderableWidget(GlassButton.of(Look.MAIN, null, "Done", this::onClose).at(fx + half + 6, y + H - 30, fw - half - 6, 18));
	}

	private void again() {
		if (minecraft.gui.screen() == this) rebuildWidgets();
	}

	private void put(String s) {
		filling = true;
		source.setValue(s);
		source.moveCursorToStart(false);
		filling = false;
		before = s;
	}

	/** A link or a path that arrives in one piece (Ctrl+V) is taken at once. */
	private void typed(String s) {
		boolean pasted = s.length() - before.length() >= 8;
		before = s;
		if (!filling && pasted && usable(s)) choose(s);
	}

	private static boolean usable(String s) {
		String c = PickFile.clean(s);
		if (PictureFile.link(c)) return true;
		try {
			return Files.isRegularFile(Path.of(c));
		} catch (InvalidPathException e) {
			return false;
		}
	}

	private void choose(String s) {
		note = "";
		HubMap.choose(s, () -> {
			if (!HubMap.wrong() && minecraft.gui.screen() == this) put(cfg().hubMapImage);
			again();
		});
	}

	private void pick() {
		PickFile.ask("SkyGlass: a picture for the Hub's map", "Pictures", List.of("png", "jpg", "jpeg", "gif"), path -> {
			if (path == null || minecraft.gui.screen() != this) return;
			put(path);
			choose(path);
		});
	}

	private void paste() {
		String s = PickFile.clean(minecraft.keyboardHandler.getClipboard());
		if (!usable(s)) {
			note = "Copy a link or a file's path first.";
			return;
		}
		put(s);
		choose(s);
	}

	private void remove() {
		HubMap.remove();
		note = "";
		put("");
		again();
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		if (files.isEmpty()) return;
		put(files.getFirst().toString());
		choose(files.getFirst().toString());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (minecraft.level == null) {
			if (MenuBackdrop.on()) MenuBackdrop.draw(g, width, height);
			else extractPanorama(g, partial);
			return;
		}
		if (cfg().blur && !Theme.classic()) g.blurBeforeThisStratum();
		g.fillGradient(0, 0, width, height, 0x5A000000, 0x8A000000);
	}

	private int sx() {
		return x + W - 14 - Controls.SWITCH_W;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		motion.frame();
		GlassConfig c = cfg();
		int fx = fx(), fw = fw(), px = x + 14, py = y + HEAD + 10, fit = Math.clamp(c.hubMapFit, 0, 2);
		int[] size = HubMap.preview(PW - 8, PH - 8);
		Glass.begin();
		try {
			Glass.window(g, x, y, W, H);
			Icon.LAYERS.draw(g, x + 13, y + 12, 22, 0xFF000000 | Ui.accent());
			Controls.separator(g, x + 12, x + W - 12, y + HEAD, 1f);
			Controls.toggle(g, sx(), y + 16, motion.fade("on", c.hubMap, 8f), 1f);
			Controls.group(g, px, py, PW, PH, 1f);
			Controls.input(g, fx, source.getY() - 5, fw, 18, source.isFocused(), 0f, 1f);
			int over = my >= y + HEAD + 86 && my < y + HEAD + 86 + Controls.CONTROL_H && mx >= fx && mx < fx + fw ? Math.clamp((mx - fx) * 3 / fw, 0, 2) : -1;
			Controls.segmented(g, font, texts, fx, y + HEAD + 86, fw, FITS, motion.spring("fit", fit), fit, over, 1f);
		} finally {
			Glass.end(g);
		}
		if (size == null) hint(px, py);
		else picture(g, px, py, size);
		String state = c.hubMap ? "On" : "Off";
		texts.add(state, sx() - 8 - font.width(state), y + 20, c.hubMap ? 0xFF000000 | Ui.GREEN : Ui.SECONDARY);
		texts.add("Your own picture on the map in the Hub", x + 42, y + 26, Ui.SECONDARY);
		texts.add("Link or file", fx + 1, y + HEAD + 9, Ui.SECONDARY);
		texts.add("How it fits", fx + 1, y + HEAD + 74, Ui.SECONDARY);
		MapBoards.Board b = HubMap.board();
		String wall = (c.hubMapBoard.isEmpty() ? "The biggest wall" : "Your wall") + (b == null ? "" : ": " + b.cols() + " x " + b.rows());
		texts.add(Texts.fit(font, wall, fw), fx + 1, y + HEAD + 115, Ui.SECONDARY);
		boolean bad = note.isEmpty() && HubMap.wrong();
		int ty = py + PH + 7;
		for (String l : Texts.wrap(font, note.isEmpty() ? HubMap.status(minecraft) : note, PW)) {
			if (ty > y + H - 14) break;
			texts.add(l, px + 1, ty, bad ? 0xFF000000 | Ui.ORANGE : Ui.SECONDARY);
			ty += 10;
		}
		texts.flush(g, font);
		Glass.textScaled(g, font, "Hub map", x + 42, y + 11, 1.3f, Ui.LABEL);
		for (var w : children()) {
			if (!(w instanceof AbstractWidget a)) continue;
			a.extractRenderState(g, mx, my, partial); // #mc<26.4
			//#mc26.4 a.extractRenderState(g);
		}
	}

	private void hint(int px, int py) {
		String s = cfg().hubMapImage.isEmpty() ? "Drop a picture here" : "...";
		texts.add(s, px + (PW - font.width(s)) / 2, py + PH / 2 - 4, Ui.TERTIARY);
	}

	/** The picture in the board's shape, with the frames' edges fine over it. */
	private void picture(GuiGraphicsExtractor g, int px, int py, int[] size) {
		float s = Math.min((PW - 8) / (float) size[0], (PH - 8) / (float) size[1]);
		int w = Math.max(1, Math.round(size[0] * s)), h = Math.max(1, Math.round(size[1] * s)), left = px + (PW - w) / 2, top = py + (PH - h) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, HubMap.previewId(), left, top, 0, 0, w, h, size[0], size[1], size[0], size[1], cfg().hubMap ? 0xFFFFFFFF : 0x60FFFFFF);
		MapBoards.Board b = HubMap.board();
		if (b == null) return;
		for (int i = 1; i < b.cols(); i++) g.fill(left + w * i / b.cols(), top, left + w * i / b.cols() + 1, top + h, 0x24000000);
		for (int i = 1; i < b.rows(); i++) g.fill(left, top + h * i / b.rows(), left + w, top + h * i / b.rows() + 1, 0x24000000);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		if (e.x() >= sx() - 30 && e.x() < x + W - 8 && e.y() >= y + 10 && e.y() < y + 36) {
			cfg().hubMap = !cfg().hubMap;
			GlassConfig.save();
			return true;
		}
		if (e.y() >= y + HEAD + 86 && e.y() < y + HEAD + 86 + Controls.CONTROL_H && e.x() >= fx() && e.x() < fx() + fw()) {
			HubMap.fit(Math.clamp((int) (e.x() - fx()) * 3 / fw(), 0, 2));
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (getFocused() == source && (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER)) {
			if (source.getValue().isBlank()) remove();
			else choose(source.getValue());
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void removed() {
		HubMap.closePreview();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
