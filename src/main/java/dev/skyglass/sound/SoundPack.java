package dev.skyglass.sound;

import dev.skyglass.config.GlassConfig;
import java.util.Locale;

/** The four sets of SkyGlass's own sounds to choose from (27.12.2026, asked for); each has all of {@link Tone}. */
public enum SoundPack {
	NEON("Neon"), CLICK("Click"), RAVE("Rave"), CHOIR("Choir");

	public final String label;
	final String id = name().toLowerCase(Locale.ROOT);

	SoundPack(String label) {
		this.label = label;
	}

	/** The chosen one; the first when the settings name none that is there. */
	public static SoundPack chosen() {
		String s = GlassConfig.get().soundPack;
		for (SoundPack p : values()) if (p.id.equals(s)) return p;
		return NEON;
	}

	/** Chosen in the settings: heard at once. */
	public static void choose(GlassConfig c, int i) {
		c.soundPack = values()[Math.floorMod(i, values().length)].id;
		Tones.sample(Tone.READY);
	}

	public static String[] labels() {
		String[] out = new String[values().length];
		for (int i = 0; i < out.length; i++) out[i] = values()[i].label;
		return out;
	}
}
