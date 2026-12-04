package dev.skyglass.util;

import dev.skyglass.SkyGlass;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Writes SkyGlass's number files away from the game's thread (4.15: some were written while a frame was drawn). The text is made by the
 * caller - from its own objects, on its own thread - and only the writing happens here, one file after the other, each beside the old
 * one and then moved over it.
 */
public final class Saver {
	private Saver() {
	}

	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SkyGlass saver");
		t.setDaemon(true);
		return t;
	});

	public static void write(Path file, String text) {
		WORKER.execute(() -> now(file, text));
	}

	/** Waits until everything handed over so far is on disk (the game is closing). */
	public static void flush() {
		try {
			WORKER.submit(() -> {
			}).get(3, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("Not everything was saved in time: {}", e.toString());
		}
	}

	private static void now(Path file, String text) {
		Path part = file.resolveSibling(file.getFileName() + ".part");
		try {
			Files.writeString(part, text, StandardCharsets.UTF_8);
			try {
				Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException e) {
				Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Could not save {}: {}", file.getFileName(), e.toString());
		}
	}
}
