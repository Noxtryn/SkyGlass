package dev.skyglass.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.config.GlassConfig;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/**
 * Your own crosshair in third person, too (25.12.2026, asked for): a bridge between two mods that do not know each other. ScaleMe shows the crosshair behind and in
 * front of you, FancyCrosshair puts the design you drew in its place - but only in first person: in third person it takes the game's crosshair away and draws none.
 * So while the crosshair of a view is drawn that ScaleMe shows one in, whoever asks for the view hears "first person" (mixin/HudMixin, mixin/OptionsMixin). The
 * design comes as always then: its colours, its outline, its icons and whatever else is set there.
 * <p>
 * Neither mod is touched, and nothing of their insides is used: ScaleMe says in its settings file which views it is, and that file is only read.
 */
public final class CrosshairBridge {
	private CrosshairBridge() {
	}

	/** On only while the game draws the crosshair of a third person view. */
	public static boolean asFirstPerson;

	private static final long LOOK_NS = 1_000_000_000L;
	private static Boolean both;
	private static String views = "OFF";
	private static long lookedAt, writtenAt = -1;
	private static boolean looked;

	/** Whether there is anything to bridge: both mods are here (they cannot change while the game runs). */
	public static boolean possible() {
		if (both == null) both = FabricLoader.getInstance().isModLoaded("scaleme") && FabricLoader.getInstance().isModLoaded("fancycrosshair");
		return both;
	}

	/** Right before the crosshair is drawn. True: this view gets yours, and {@link #end} has to follow. */
	public static boolean begin() {
		if (!possible() || asFirstPerson || !GlassConfig.get().crosshairThirdPerson) return false;
		CameraType view = Minecraft.getInstance().options.getCameraType();
		if (view.isFirstPerson() || !shows(views(), view)) return false;
		asFirstPerson = true;
		return true;
	}

	public static void end() {
		asFirstPerson = false;
	}

	/** Whether ScaleMe's choice ("Off", "Back View", "Front View", "Both Views") has a crosshair in this view. */
	static boolean shows(String choice, CameraType view) {
		return switch (choice) {
			case "BOTH" -> !view.isFirstPerson();
			case "BACK" -> view == CameraType.THIRD_PERSON_BACK;
			case "FRONT" -> view == CameraType.THIRD_PERSON_FRONT;
			default -> false;
		};
	}

	/** The choice in ScaleMe's settings; "OFF" when the mod is switched off there or the file has none. */
	static String choice(JsonElement settings) {
		if (settings == null || !settings.isJsonObject()) return "OFF";
		JsonObject o = settings.getAsJsonObject();
		JsonElement on = o.get("modEnabled"), views = o.get("thirdPersonCrosshair");
		if (on != null && on.isJsonPrimitive() && !on.getAsBoolean() || views == null || !views.isJsonPrimitive()) return "OFF";
		return views.getAsString();
	}

	/** What ScaleMe is set to: in third person its file is looked at once a second, and read again when it was written. */
	private static String views() {
		long now = System.nanoTime();
		if (looked && now - lookedAt < LOOK_NS) return views;
		looked = true;
		lookedAt = now;
		Path file = FabricLoader.getInstance().getConfigDir().resolve("scaleme/settings.json");
		long written = file.toFile().lastModified(); // 0: there is none
		if (written == writtenAt) return views;
		writtenAt = written;
		if (written == 0) return views = "OFF";
		try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			views = choice(JsonParser.parseReader(in));
		} catch (Exception e) {
			writtenAt = -1; // it was just being written: again in a second
			SkyGlass.LOGGER.warn("SkyGlass: ScaleMe's settings could not be read", e);
		}
		return views;
	}
}
