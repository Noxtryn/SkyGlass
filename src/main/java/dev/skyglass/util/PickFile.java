package dev.skyglass.util;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** The system's own window to choose a file (from hud/GifEditor, 6.4: for every window that takes a picture). */
public final class PickFile {
	private PickFile() {
	}

	private static volatile boolean open;

	/**
	 * Asks for a file; {@code then} gets its path on the game's thread, or null when none was chosen (or the system has no such window).
	 *
	 * @param endings "png", "jpg" ... what is offered first
	 */
	public static void ask(String title, String kind, List<String> endings, Consumer<String> then) {
		if (open) return;
		open = true;
		Thread t = new Thread(() -> {
			String chosen = null;
			try {
				chosen = dialog(title, kind, endings);
			} catch (Throwable ignored) {
				// no such window here: a file can still be dropped or its path pasted
			}
			String path = chosen == null || chosen.isBlank() ? null : clean(chosen);
			Minecraft.getInstance().execute(() -> {
				open = false;
				then.accept(path);
			});
		}, "SkyGlass file picker");
		t.setDaemon(true);
		t.start();
	}

	private static String dialog(String title, String kind, List<String> endings) throws Exception {
		String home = System.getProperty("user.home") + "/";
		try {
			Class<?> c = Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
			java.lang.reflect.Method m = c.getMethod("tinyfd_openFileDialog", CharSequence.class, CharSequence.class, org.lwjgl.PointerBuffer.class, CharSequence.class, boolean.class);
			return (String) m.invoke(null, title, home, null, null, false);
		} catch (ClassNotFoundException | NoSuchMethodException | NoClassDefFoundError e) {
			List<String> masks = new ArrayList<>();
			for (String s : endings) {
				masks.add("*." + s);
				masks.add("*." + s.toUpperCase(java.util.Locale.ROOT));
			}
			String all = String.join(" ", masks);
			for (String[] cmd : new String[][] {
					{"zenity", "--file-selection", "--title=" + title, "--file-filter=" + kind + " | " + all, "--filename=" + home},
					{"kdialog", "--getopenfilename", home, all}}) {
				try {
					Process p = new ProcessBuilder(cmd).redirectErrorStream(false).start();
					String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
					return p.waitFor() == 0 && !out.isEmpty() ? out : null;
				} catch (IOException missing) {
					// the next one
				}
			}
			return null;
		}
	}

	/** A path as people copy it: the first line, without quotes, "file://" or "~". */
	public static String clean(String raw) {
		String s = raw == null ? "" : raw.strip();
		int nl = s.indexOf('\n');
		if (nl >= 0) s = s.substring(0, nl).strip();
		if (s.length() > 1 && (s.startsWith("\"") && s.endsWith("\"") || s.startsWith("'") && s.endsWith("'"))) s = s.substring(1, s.length() - 1);
		if (s.startsWith("file://")) {
			try {
				s = Path.of(URI.create(s)).toString();
			} catch (Exception e) {
				s = URLDecoder.decode(s.substring(7), StandardCharsets.UTF_8);
			}
		}
		if (s.startsWith("~/")) s = System.getProperty("user.home") + s.substring(1);
		return s;
	}
}
