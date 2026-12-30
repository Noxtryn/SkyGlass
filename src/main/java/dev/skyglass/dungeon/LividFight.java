package dev.skyglass.dungeon;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.DyeColor;

/**
 * Which of the nine Livids is the real one (26.12.2026).
 * <ul>
 * <li><b>The ceiling:</b> high over the middle of his arena hangs a red pattern; when the shadows have come, it takes the colour of the real one - and in Master
 * Mode another one when he changes. Where it hangs is seen, not looked up: the dyed blocks over the middle are remembered when he begins to talk, and those that
 * change their colour together are the pattern.
 * <li><b>Before the ceiling:</b> his eight shadows stand there about a second earlier, each a copy of another one of the nine. The one nobody copies is he.
 * <li><b>A change:</b> with his shadows he blinds everyone. When the very same blindness comes again, he changes - Crossed Livid's own is another one.
 * </ul>
 */
final class LividFight {
	static final String BOSS = "[BOSS] Livid: ";
	/** So many blocks have to change before it is the pattern and not some block of a player's ability. */
	static final int ENOUGH = 8;
	/** So long he is given to change after he blinded everyone, in ticks. */
	static final int CHANGE = 40;

	/** The nine, each with the colour of its name and what the ceiling shows for it. */
	enum Trait {
		VENDETTA("Vendetta", "WHITE", 0xFFFFFF, TextColor.WHITE, DyeColor.WHITE),
		CROSSED("Crossed", "MAGENTA", 0xFF6BF0, TextColor.LIGHT_PURPLE, DyeColor.MAGENTA, DyeColor.PINK),
		HOCKEY("Hockey", "RED", 0xFF5C5C, TextColor.RED, DyeColor.RED),
		DOCTOR("Doctor", "GRAY", 0xB4B9C4, TextColor.GRAY, DyeColor.GRAY, DyeColor.LIGHT_GRAY),
		FROG("Frog", "GREEN", 0x3FBF4A, TextColor.DARK_GREEN, DyeColor.GREEN),
		SMILE("Smile", "LIME", 0x8CFF6B, TextColor.GREEN, DyeColor.LIME),
		SCREAM("Scream", "BLUE", 0x6C8CFF, TextColor.BLUE, DyeColor.BLUE, DyeColor.LIGHT_BLUE, DyeColor.CYAN),
		PURPLE("Purple", "PURPLE", 0xB45CFF, TextColor.DARK_PURPLE, DyeColor.PURPLE),
		ARCADE("Arcade", "YELLOW", 0xFFE45C, TextColor.YELLOW, DyeColor.YELLOW);

		final String name, colour;
		final int rgb;
		private final TextColor text;
		private final DyeColor[] dyes;

		Trait(String name, String colour, int rgb, TextColor text, DyeColor... dyes) {
			this.name = name;
			this.colour = colour;
			this.rgb = rgb;
			this.text = text;
			this.dyes = dyes;
		}

		static Trait of(DyeColor c) {
			for (Trait t : values()) for (DyeColor d : t.dyes) if (d == c) return t;
			return null;
		}

		/** The one a name speaks of ("Crossed Livid"), or null. */
		static Trait in(String name) {
			if (!name.contains("Livid")) return null;
			for (Trait t : values()) if (name.contains(t.name + " Livid")) return t;
			return null;
		}

		/** The one a tag speaks of by the colour of the word "Livid" in it (the tags over them do not say more), or null. */
		static Trait coloured(Component tag) {
			return tag.visit((style, text) -> {
				int at = text.indexOf("Livid");
				if (at < 0) return Optional.empty();
				TextColor c = style.getColor();
				for (int i = 0; i + 1 < at; i++) { // written with codes: the last one before the word that is a colour
					ChatFormatting f = text.charAt(i) == '\u00a7' ? ChatFormatting.getByCode(text.charAt(i + 1)) : null;
					TextColor coded = f == null ? null : TextColor.fromLegacyFormat(f);
					if (coded != null) c = coded;
				}
				for (Trait t : values()) if (c != null && t.text.getValue() == c.getValue()) return Optional.of(t);
				return Optional.empty();
			}, Style.EMPTY).orElse(null);
		}
	}

	private final Map<BlockPos, DyeColor> before = new HashMap<>();
	private final List<BlockPos> pattern = new ArrayList<>();
	private double shadowsAt = Double.NaN;
	private Trait real, called;
	private Set<Trait> copies = Set.of();
	private int same;
	private int blindBy = -1, blindFor, blindLeft;
	private double blindAt = Double.NaN;
	private boolean announced;

	/** The dyed blocks over the middle, while he still talks. */
	void begin(Map<BlockPos, DyeColor> seen) {
		before.clear();
		before.putAll(seen);
		pattern.clear();
		real = called = null;
		copies = Set.of();
		same = 0;
		blindBy = -1;
		shadowsAt = blindAt = Double.NaN;
	}

	boolean begun() {
		return !before.isEmpty();
	}

	/** The real one, once the ceiling shows him. */
	Trait real() {
		return real;
	}

	/** The one nobody copies, once it was seen; the ceiling has the last word. */
	Trait called() {
		return called;
	}

	/**
	 * His shadows, asked every tick: eight of them, each another one, and the same eight three times in a row - they do not all arrive in one packet.
	 *
	 * @return true in the moment it is clear who is missing
	 */
	boolean call(Set<Trait> shadows) {
		if (real != null || called != null) return false;
		same = shadows.equals(copies) ? same + 1 : 1;
		copies = Set.copyOf(shadows);
		if (same < 3 || shadows.size() != Trait.values().length - 1) return false;
		called = EnumSet.complementOf(EnumSet.copyOf(shadows)).iterator().next();
		return true;
	}

	/** How far his talk is with this line, in ticks after his first one: who comes late hears him in the middle of it. */
	static double spoken(String line) {
		return line.contains("I can now turn those Spirits") ? 190 : line.contains("I respect you for making it") ? 260 : 0;
	}

	/** Your blindness, asked every tick (0: none): whether it is a new one - an old one only runs down. */
	boolean freshlyBlind(int left) {
		boolean fresh = left > 0 && Math.abs(left - blindLeft + 1) > 2;
		blindLeft = left;
		return fresh;
	}

	/**
	 * You were blinded.
	 *
	 * @param strength the effect's level
	 * @param ticks how long it lasts
	 * @return true when it is the one that came with his shadows: he changes
	 */
	boolean blinded(int strength, int ticks, double now) {
		if (real == null) { // the last one before he is known is the one of his shadows
			blindBy = strength;
			blindFor = ticks;
			return false;
		}
		if (strength != blindBy || Math.abs(ticks - blindFor) > 3) return false;
		blindAt = now;
		return true;
	}

	/** Whether he is about to change: from the blindness until the ceiling has his new colour. */
	boolean changing(double now) {
		return now - blindAt < CHANGE;
	}

	/** Whether the blindness had come before his last change. */
	boolean announced() {
		return announced;
	}

	/** Whether he blinded everyone and then did not change after all; true once. */
	boolean stayed(double now) {
		if (!(now - blindAt >= CHANGE)) return false;
		blindAt = Double.NaN;
		return true;
	}

	/**
	 * Looks at the ceiling again.
	 *
	 * @param colour the colour of a block now, null for one without a dye
	 * @param shadows whether his shadows are there
	 * @return true when the real one is another one than before
	 */
	boolean look(Function<BlockPos, DyeColor> colour, boolean shadows, double now) {
		if (!begun()) return false;
		if (pattern.isEmpty()) {
			for (Map.Entry<BlockPos, DyeColor> e : before.entrySet()) {
				DyeColor c = colour.apply(e.getKey());
				if (c != null && c != e.getValue()) pattern.add(e.getKey());
			}
			DyeColor most = pattern.size() < ENOUGH ? null : most(pattern, colour);
			if (most == null) {
				pattern.clear();
				if (!shadows) shadowsAt = Double.NaN;
				else if (shadowsAt != shadowsAt) shadowsAt = now;
				else if (real == null && now - shadowsAt > 40) { // the shadows are there and the pattern is as red as before
					real = Trait.HOCKEY;
					return true;
				}
				return false;
			}
		}
		DyeColor c = most(pattern, colour);
		Trait t = c == null ? null : Trait.of(c);
		if (t == null || t == real) return false;
		real = t;
		announced = changing(now);
		blindAt = Double.NaN;
		return true;
	}

	/** The colour that at least six of ten of these blocks have, or null (they are just changing). */
	private static DyeColor most(List<BlockPos> blocks, Function<BlockPos, DyeColor> colour) {
		Map<DyeColor, Integer> n = new EnumMap<>(DyeColor.class);
		for (BlockPos p : blocks) {
			DyeColor c = colour.apply(p);
			if (c != null) n.merge(c, 1, Integer::sum);
		}
		for (Map.Entry<DyeColor, Integer> e : n.entrySet()) if (e.getValue() * 10 >= blocks.size() * 6) return e.getKey();
		return null;
	}

	/** The dye of a block from its name ("magenta_terracotta"), or null. */
	static DyeColor dye(String path) {
		for (DyeColor d : DyeColor.values()) {
			String n = d.getName();
			if (!path.startsWith(n + "_")) continue;
			return switch (path.substring(n.length() + 1)) {
				case "terracotta", "glazed_terracotta", "wool", "carpet", "concrete", "concrete_powder", "stained_glass", "stained_glass_pane" -> d;
				default -> null;
			};
		}
		return null;
	}
}
