package dev.skyglass.data;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.gui.Glass;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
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

	private static final Pattern PET = Pattern.compile("^\\W*\\[Lvl \\d+] ?"), SAID = Pattern.compile("^Rarity: ([A-Z ]+?)\\W*$"),
			SHARDS = Pattern.compile("^Owned: [\\d,.]+ Shards?\\b"), COUPON = Pattern.compile("^(?:Agatha|Miria)'s Coupons? x[\\d,]+");
	private static final Map<ItemStack, Object> SHOWN = new WeakHashMap<>();

	/**
	 * The rarity an item is shown in (28.12.2026, asked for: pets, shards, attributes and the contests' things, too). Many of them have no rarity line: a pet and a shard
	 * in a shop have it only in the colour of their name, the attribute menu writes "Rarity: EPIC", and a coupon says nothing - that one the item list knows. For the look
	 * only; what counts with rarities goes by {@link #of}.
	 */
	public static Rarity shown(ItemStack s) {
		if (s.isEmpty()) return null;
		Object c = SHOWN.get(s);
		if (c == null) {
			Rarity r = of(s);
			if (r == null) r = other(s.getHoverName(), ItemUtil.lore(s), Icons.tier(SbKey.idOf(s)));
			c = r == null ? NONE : r;
			SHOWN.put(s, c);
		}
		return c == NONE ? null : (Rarity) c;
	}

	/** The rarity of something without a rarity line: by what its lore says, by the item list ({@code tier}), or by its name's colour where that is one. */
	static Rarity other(Component name, List<String> lore, String tier) {
		boolean coloured = PET.matcher(name.getString()).find();
		for (String l : lore) {
			String line = l.strip();
			Matcher m = SAID.matcher(line);
			if (m.find()) {
				Rarity r = named(m.group(1));
				if (r != null) return r;
			}
			coloured |= SHARDS.matcher(line).find() || COUPON.matcher(line).find();
		}
		Rarity known = named(tier);
		return known != null ? known : coloured ? ofColour(name) : null;
	}

	private static Rarity named(String tier) {
		if (tier == null) return null;
		String t = tier.strip().replace(' ', '_');
		for (Rarity r : values()) if (r.name().equals(t)) return r;
		return null;
	}

	/** The colour of the name's last word (before it a pet has its level in grey, and signs may follow in colours of their own). */
	private static Rarity ofColour(Component name) {
		int[] rgb = {-1};
		name.visit((style, text) -> {
			String t = PET.matcher(text).replaceFirst("");
			if (style.getColor() != null && t.chars().filter(Character::isLetter).count() > 1 && !t.contains("Lvl")) rgb[0] = style.getColor().getValue();
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		for (Rarity r : values()) if (r.rgb == rgb[0]) return r;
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
		Rarity r = shown(s);
		if (r == null || (r == COMMON && !c.rarityShowCommon)) return -1;
		return r.rgb;
	}

	private record Tile(int w, int h, int rgb, int strength, boolean plain, float pixel) {
	}

	/**
	 * Paints the rarity tile behind an item occupying the given box. Glassy (28.12.2026, asked for: more in SkyGlass's style): a small pane of coloured glass - clear at the
	 * top, the colour gathering at its foot, a bright rim that fades downwards. Classic: the flat colour it always had.
	 */
	public static void paint(GuiGraphicsExtractor g, ItemStack s, int x, int y, int w, int h) {
		int rgb = colorOf(s);
		if (rgb < 0) return;
		if (dev.skyglass.debug.DebugLog.on) dev.skyglass.debug.DebugLog.hit("slot.Rarity.paint");
		float o = GlassConfig.get().rarityOpacity;
		if (dev.skyglass.gui.Theme.classic()) {
			Glass.round(g, x, y, w, h, 2, Glass.argb(Math.round(0xB0 * o), rgb), Glass.argb(Math.round(0x50 * o), rgb));
			Glass.outline(g, x, y, w, h, 2, Glass.argb(Math.round(0xC8 * o), rgb));
			return;
		}
		float k = 0.4f + 0.6f * o; // the weakest setting still tells the rarities apart
		int c = Glass.lighten(rgb, 0.16f);
		Glass.begin();
		try {
			Glass.kept(g, new Tile(w, h, rgb, Math.round(k * 100), dev.skyglass.gui.Theme.plain(), Glass.hp()), x, y, () -> {
				float r = Math.min(4.5f, Math.min(w, h) / 4f);
				Glass.shape(g, 0, 0, w, h, r, (px, py) -> {
					float f = Math.max(0, Math.min(1, py / h));
					return Glass.argb(Math.round((0x24 + 0x8C * f * f) * k), c);
				}, w * 0.5f);
				Glass.stroke(g, 0, 0, w, h, r, 1f, (px, py) -> Glass.argb(Math.round((0xE0 - 0x70 * Math.max(0, Math.min(1, py / h))) * k), Glass.lighten(rgb, 0.3f)));
			});
		} finally {
			Glass.end(g);
		}
	}
}
