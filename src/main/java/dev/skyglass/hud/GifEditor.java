package dev.skyglass.hud;

import dev.skyglass.gui.Glass;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;


public final class GifEditor extends Screen {
	private final Screen parent;
	private GifHud active;
	private boolean dragging;
	private boolean hidden;
	private double offsetX;
	private double offsetY;
	private static final int MINT = -9377071;

	public GifEditor(Screen parent) {
		super(Component.literal("GIF HUD"));
		this.parent = parent;
		GifHud.init();
		if (!GifHud.items.isEmpty()) {
			this.active = GifHud.items.getLast();
		}
	}

	public boolean isPauseScreen() {
		return false;
	}

	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		g.fill(0, 0, this.width, this.height, 1141379358);
	}

	private String[] labels() {
		return new String[]{
			"+ Path",
			"+ Paste URL",
			"Next",
			"Hide [H]",
			"Done",
			"Rotate 90°",
			"Flip X",
			"Flip Y",
			"Alpha " + (this.active == null ? "" : this.active.opacity + "%"),
			"Delete",
			"W −",
			"W +",
			"H −",
			"H +",
			"Reset ratio"
		};
	}

	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		super.extractRenderState(g, mx, my, partial);
		if (!GifHud.items.contains(this.active)) {
			this.active = GifHud.items.isEmpty() ? null : GifHud.items.getLast();
		}

		for (GifHud item : GifHud.items) {
			item.draw(g);
		}

		if (this.active != null) {
			int x = this.active.left(this.width);
			int y = this.active.top(this.height);
			g.outline(x, y, this.active.bw(), this.active.bh(), -9377071);
			if (this.active.failed) {
				g.text(this.font, "Missing GIF", x, y, -1, true);
			}
		}

		if (!this.hidden && !this.dragging) {
			String[] labels = this.labels();
			int size = Math.min(86, this.width / 5);
			int count = this.active == null ? 5 : labels.length;
			int bottom = count / 5 * 18;
			int panel = (this.width - size * 5) / 2;
			Glass.window(g, panel - 3, 1, size * 5 + 6, bottom + 19);

			for (int i = 0; i < count; i++) {
				int x = (this.width - size * 5) / 2 + i % 5 * size;
				int y = 4 + i / 5 * 18;
				boolean hover = mx >= x && mx < x + size && my >= y && my < y + 18;
				String label = this.font.plainSubstrByWidth(labels[i], size - 6);
				boolean selected = i == 4 || this.active != null && (i == 6 && this.active.flipX || i == 7 && this.active.flipY);
				Glass.button(g, this.font, x + 1, y + 1, size - 2, 16, label, selected, hover ? 1.0F : 0.0F);
			}

			String hint = this.active == null
				? "Drop a GIF here or paste a direct GIF link"
				: GifHud.items.indexOf(this.active) + 1 + "/" + GifHud.items.size() + "   Drag to move   •   Scroll to resize   •   H toggles tools";
			String message = this.font.plainSubstrByWidth(GifHud.status.isEmpty() ? hint : GifHud.status, size * 5 - 4);
			g.text(this.font, message, (this.width - this.font.width(message)) / 2, bottom + 7, -9377071, false);
		}
	}

	private void add(String source) {
		if (source != null) {
			if (GifHud.items.size() >= 12) {
				GifHud.status = "Maximum 12 GIFs";
			} else {
				this.active = new GifHud();
				GifHud.items.add(this.active);
				this.active.load(source);
			}
		}
	}

	public void onFilesDrop(List<Path> paths) {
		for (Path path : paths) {
			this.add(path.toString());
		}
	}

	private static volatile boolean picking;

	private void pickFile() {
		if (picking) return;
		picking = true;
		String clip = this.minecraft.keyboardHandler.getClipboard();
		GifHud.status = "Choose a GIF...";
		Thread t = new Thread(() -> {
			String chosen = null;
			try {
				chosen = dialog();
			} catch (Throwable ignored) {
			}
			String result = chosen;
			this.minecraft.execute(() -> {
				picking = false;
				String path = result != null ? result : cleanPath(clip);
				if (path.isEmpty()) GifHud.status = "Drop a GIF here or copy its file path";
				else this.add(path);
			});
		}, "SkyGlass GIF picker");
		t.setDaemon(true);
		t.start();
	}

	private static String dialog() throws Exception {
		String home = System.getProperty("user.home") + "/";
		try {
			Class<?> c = Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
			java.lang.reflect.Method m = c.getMethod("tinyfd_openFileDialog", CharSequence.class, CharSequence.class, org.lwjgl.PointerBuffer.class, CharSequence.class, boolean.class);
			return (String)m.invoke(null, "SkyGlass: choose a GIF", home, null, null, false);
		} catch (ClassNotFoundException | NoSuchMethodException | NoClassDefFoundError e) {
			for (String[] cmd : new String[][]{
				{"zenity", "--file-selection", "--title=SkyGlass: choose a GIF", "--file-filter=GIF | *.gif *.GIF", "--filename=" + home},
				{"kdialog", "--getopenfilename", home, "*.gif"}}) {
				try {
					Process p = new ProcessBuilder(cmd).redirectErrorStream(false).start();
					String out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).strip();
					if (p.waitFor() == 0 && !out.isEmpty()) return out;
					return null;
				} catch (java.io.IOException missing) {
				}
			}
			return null;
		}
	}

	static String cleanPath(String raw) {
		String s = raw == null ? "" : raw.strip();
		int nl = s.indexOf('\n');
		if (nl >= 0) s = s.substring(0, nl).strip();
		if (s.length() > 1 && (s.startsWith("\"") && s.endsWith("\"") || s.startsWith("'") && s.endsWith("'"))) s = s.substring(1, s.length() - 1);
		if (s.startsWith("file://")) {
			try { s = Path.of(java.net.URI.create(s)).toString(); } catch (Exception e) { s = java.net.URLDecoder.decode(s.substring(7), java.nio.charset.StandardCharsets.UTF_8); }
		}
		if (s.startsWith("~/")) s = System.getProperty("user.home") + s.substring(1);
		return s;
	}

	private void action(int i) {
		switch (i) {
			case 0:
				this.pickFile();
				break;
			case 1:
				String url = this.minecraft.keyboardHandler.getClipboard().strip();
				if (!url.startsWith("https://") && !url.startsWith("http://")) {
					GifHud.status = "Copy a direct GIF URL first";
				} else {
					this.add(url);
				}
				break;
			case 2:
				if (!GifHud.items.isEmpty()) {
					this.active = GifHud.items.get((GifHud.items.indexOf(this.active) + 1) % GifHud.items.size());
				}
				break;
			case 3:
				this.hidden = true;
				break;
			case 4:
				this.onClose();
				break;
			case 5:
				this.active.rotation = (this.active.rotation + 1) % 4;
				break;
			case 6:
				this.active.flipX = !this.active.flipX;
				break;
			case 7:
				this.active.flipY = !this.active.flipY;
				break;
			case 8:
				this.active.opacity = this.active.opacity <= 10 ? 100 : this.active.opacity - 10;
				break;
			case 9:
				this.active.remove();
				this.active = GifHud.items.isEmpty() ? null : GifHud.items.getLast();
				break;
			case 10:
			case 11:
				this.active.w = Math.clamp((long)(this.active.w + (i == 10 ? -4 : 4)), 4, this.width);
				break;
			case 12:
			case 13:
				this.active.h = Math.clamp((long)(this.active.h + (i == 12 ? -4 : 4)), 4, this.height);
				break;
			case 14:
				GifFrames a = this.active.animation;
				if (a != null) {
					double scale = Math.min((double)this.active.w / a.width, (double)this.height / a.height);
					this.active.w = Math.max(4, (int)Math.round(a.width * scale));
					this.active.h = Math.max(4, (int)Math.round(a.height * scale));
				}
		}
	}

	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		int size = Math.min(86, this.width / 5);
		double column = e.x() - (this.width - size * 5) / 2;
		if (!this.hidden && column >= 0.0 && column < size * 5 && e.y() >= 4.0 && e.y() - 4.0 < (this.active == null ? 18 : 54)) {
			this.action((int)column / size + 5 * ((int)(e.y() - 4.0) / 18));
			return true;
		} else {
			for (GifHud item : GifHud.items.reversed()) {
				double dx = e.x() - item.left(this.width);
				double dy = e.y() - item.top(this.height);
				if (!(dx < 0.0) && !(dy < 0.0) && !(dx >= item.bw()) && !(dy >= item.bh())) {
					this.active = item;
					this.offsetX = dx;
					this.offsetY = dy;
					this.dragging = true;
					return true;
				}
			}

			return false;
		}
	}

	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (this.dragging && this.active != null) {
			if (this.width != this.active.bw()) {
				this.active.x = Math.clamp((e.x() - this.offsetX) / (this.width - this.active.bw()), 0.0, 1.0);
			}

			if (this.height != this.active.bh()) {
				this.active.y = Math.clamp((e.y() - this.offsetY) / (this.height - this.active.bh()), 0.0, 1.0);
			}

			return true;
		} else {
			return false;
		}
	}

	public boolean mouseReleased(MouseButtonEvent event) {
		this.dragging = false;
		return true;
	}

	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (this.active != null && sy != 0.0) {
			double scale = Math.pow(1.12, sy);
			if (sy > 0.0) {
				scale = Math.max(scale, 1.0 + 1.0 / Math.max(this.active.w, this.active.h));
			}

			scale = Math.min(scale, Math.min((double)this.width / this.active.bw(), (double)this.height / this.active.bh()));
			this.active.w = Math.max(4, (int)Math.round(this.active.w * scale));
			this.active.h = Math.max(4, (int)Math.round(this.active.h * scale));
			return true;
		} else {
			return false;
		}
	}

	public boolean keyPressed(KeyEvent event) {
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_H) {
			this.hidden = !this.hidden;
			return true;
		} else {
			return super.keyPressed(event);
		}
	}

	public void removed() {
		GifHud.save();
	}

	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
