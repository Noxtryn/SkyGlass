package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SkyBlock item rarity: read from the rarity line at the end of an item's lore (e.g. "LEGENDARY HELMET", "EPIC",
 * "a RARE" for recombobulated items) and shown as a coloured glass tile behind the item. Used by every overlay.
 */
public enum Rarity {
	COMMON(0xFFFFFF),
	UNCOMMON(0x55FF55),
	RARE(0x5555FF),
	EPIC(0xAA00AA),
	LEGENDARY(0xFFAA00),
	MYTHIC(0xFF55FF),
	DIVINE(0x55FFFF),
	SPECIAL(0xFF5555),
	VERY_SPECIAL(0xFF5555),
	ULTIMATE(0xAA0000),
	SUPREME(0xAA0000),
	ADMIN(0xAA0000);

	public final int rgb;

	Rarity(int rgb) {
		this.rgb = rgb;
	}

	private static final Pattern LINE = Pattern.compile("^(?:a\\s+)?(VERY SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|SUPREME|ADMIN)\\b");
	private static final Map<ItemStack, Object> CACHE = new WeakHashMap<>();
	private static final Object NONE = new Object();

	/** Rarity of an item, or null when its lore has no rarity line. Remembered per stack instance. */
	public static Rarity of(ItemStack s) {
		if (s.isEmpty()) return null;
		Object c = CACHE.get(s);
		if (c == null) {
			Rarity r = parse(ItemUtil.lore(s));
			c = r == null ? NONE : r;
			CACHE.put(s, c);
		}
		return c == NONE ? null : (Rarity) c;
	}

	static Rarity parse(List<String> lore) {
		for (int i = lore.size() - 1; i >= 0; i--) {
			String line = lore.get(i).strip();
			// drop leading symbols / obfuscated characters, keep the words
			int k = 0;
			while (k < line.length() && !Character.isLetter(line.charAt(k))) k++;
			Matcher m = LINE.matcher(line.substring(k));
			if (m.find()) return valueOf(m.group(1).replace(' ', '_'));
		}
		return null;
	}

	/** The colour of a rarity by its name ("LEGENDARY"), or {@code fallback} for an unknown or empty one. */
	public static int rgbOf(String tier, int fallback) {
		if (tier == null || tier.isEmpty()) return fallback;
		try {
			return valueOf(tier).rgb;
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}

	/** Colour (0xRRGGBB) of the item's rarity if it should be shown, else -1. */
	public static int colorOf(ItemStack s) {
		GlassConfig c = GlassConfig.get();
		if (!c.rarityBackground) return -1;
		Rarity r = of(s);
		if (r == null || (r == COMMON && !c.rarityShowCommon)) return -1;
		return r.rgb;
	}

	/** Paints the rarity tile behind an item occupying the given box. */
	public static void paint(GuiGraphicsExtractor g, ItemStack s, int x, int y, int w, int h) {
		int rgb = colorOf(s);
		if (rgb < 0) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.Rarity.paint");
		float o = GlassConfig.get().rarityOpacity;
		Glass.round(g, x, y, w, h, 2, Glass.argb(Math.round(0xB0 * o), rgb), Glass.argb(Math.round(0x50 * o), rgb));
		Glass.outline(g, x, y, w, h, 2, Glass.argb(Math.round(0xC8 * o), rgb));
	}
}
