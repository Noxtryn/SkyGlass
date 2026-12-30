package dev.skyglass.sound;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** SkyGlass's own sounds, made by tools/dev/tones.py. The order is how much each has to say: of two at once the later one here is heard. */
public enum Tone {
	TICK, ON, OFF, OPEN, CLOSE, PICK, GLINT, NO, NEWS, READY, DONE, RARE, ALERT;

	private final SoundEvent[] events = new SoundEvent[SoundPack.values().length];

	Tone() {
		for (SoundPack p : SoundPack.values())
			events[p.ordinal()] = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("skyglass", "tone_" + p.id + '_' + name().toLowerCase(java.util.Locale.ROOT)));
	}

	SoundEvent event(SoundPack p) {
		return events[p.ordinal()];
	}

	/** A touch of a window or a switch: with its own setting, and quieter. */
	public boolean touch() {
		return ordinal() <= CLOSE.ordinal();
	}
}
