package dev.skyglass.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The keys a SkyBlock item is priced under, as Skyblocker's price service (hysky.de) names them. Most items: their SkyBlock id everywhere.
 * Enchanted books with one enchantment: "ENCHANTMENT_SHARPNESS_5" (Bazaar). Pets: "LVL_1_LEGENDARY_GOLDEN_DRAGON" / "LVL_100_..." /
 * "LVL_200_..." (auction prices for level 1, 100 and 200; a pet below 100 gets both its level-1 and level-100 price). Runes:
 * "DRAGON_RUNE_1". Potions: "SPEED_POTION_8_ENHANCED_EXTENDED_SPLASH". {@code id} is the plain SkyBlock id; {@code note} says which pet
 * level {@code auction} is the price of; {@code auctionMax} is the level-100 key for pets below 100.
 */
public record SbKey(String id, String bazaar, String auction, String note, String auctionMax) {
	private static final Pattern PET_LEVEL = Pattern.compile("\\[Lvl (\\d+)]");

	public static CompoundTag data(ItemStack s) {
		if (s == null || s.isEmpty()) return null;
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		return d == null ? null : d.copyTag();
	}

	/** Ids by the item data they were read from: the data of a stack does not change, so it is read (and copied) once, not every frame. */
	private static final java.util.IdentityHashMap<CustomData, String> IDS = new java.util.IdentityHashMap<>();

	public static String idOf(ItemStack s) {
		if (s == null || s.isEmpty()) return "";
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		if (d == null) return "";
		synchronized (IDS) {
			String id = IDS.get(d);
			if (id != null) return id;
		}
		String id = d.copyTag().getStringOr("id", "");
		synchronized (IDS) {
			if (IDS.size() > 8192) IDS.clear();
			IDS.put(d, id);
		}
		return id;
	}

	/** Item uuids by the item data they were read from, like {@link #IDS} ("" for an item without one). */
	private static final java.util.IdentityHashMap<CustomData, String> UUIDS = new java.util.IdentityHashMap<>();

	/**
	 * The item's own uuid ("" when it has none), read once per item data instead of copying the whole data every time (1.56.29: item
	 * lock, tracker and others did that for every slot, every frame or tick).
	 */
	public static String uuidOf(ItemStack s) {
		if (s == null || s.isEmpty()) return "";
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		if (d == null) return "";
		synchronized (UUIDS) {
			String u = UUIDS.get(d);
			if (u != null) return u;
		}
		String u = d.copyTag().getStringOr("uuid", "");
		synchronized (UUIDS) {
			if (UUIDS.size() > 8192) UUIDS.clear();
			UUIDS.put(d, u);
		}
		return u;
	}

	/** Keys by stack, kept while the stack's data and name stay the same object. */
	private static final java.util.Map<ItemStack, Object[]> KEYS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	private static SbKey plain(String id) {
		return new SbKey(id, id, id, "", null);
	}

	private static SbKey none(String id) {
		return new SbKey(id, null, null, "", null);
	}

	/** null when the item is not a SkyBlock item. Worked out once per stack (and again only when its data or name changes). */
	public static SbKey of(ItemStack s) {
		if (s == null || s.isEmpty()) return null;
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		Object nameRef = s.get(DataComponents.CUSTOM_NAME);
		Object[] c = KEYS.get(s);
		if (c != null && c[0] == d && c[1] == nameRef) return (SbKey) c[2];
		SbKey k = ofNow(s);
		KEYS.put(s, new Object[] {d, nameRef, k});
		return k;
	}

	private static SbKey ofNow(ItemStack s) {
		CompoundTag t = data(s);
		if (t == null) return null;
		String id = t.getStringOr("id", "");
		if (id.isEmpty()) return null;
		switch (id) {
			case "ENCHANTED_BOOK" -> {
				CompoundTag ench = t.getCompoundOrEmpty("enchantments");
				if (ench.keySet().size() != 1) return none(id);
				String name = ench.keySet().iterator().next();
				String key = "ENCHANTMENT_" + name.toUpperCase(Locale.ROOT) + "_" + ench.getIntOr(name, 0);
				return new SbKey(id, key, key, "", null);
			}
			case "PET" -> {
				String info = t.getStringOr("petInfo", "");
				if (info.isEmpty()) return none(id);
				try {
					JsonObject o = JsonParser.parseString(info).getAsJsonObject();
					String type = o.get("type").getAsString();
					String tier = o.get("tier").getAsString();
					Matcher m = PET_LEVEL.matcher(s.getHoverName().getString());
					int lvl = m.find() ? Integer.parseInt(m.group(1)) : 1;
					String tail = "_" + tier + "_" + type;
					if (lvl >= 200) return new SbKey(id, null, "LVL_200" + tail, "Lvl 200", null);
					if (lvl >= 100) return new SbKey(id, null, "LVL_100" + tail, "Lvl 100", null);
					return new SbKey(id, null, "LVL_1" + tail, "Lvl 1", "LVL_100" + tail);
				} catch (RuntimeException ignored) {
					return none(id); // an odd pet text
				}
			}
			case "RUNE", "UNIQUE_RUNE" -> {
				CompoundTag runes = t.getCompoundOrEmpty("runes");
				if (runes.keySet().size() != 1) return none(id);
				String name = runes.keySet().iterator().next();
				String key = name.toUpperCase(Locale.ROOT) + "_RUNE_" + runes.getIntOr(name, 0);
				return new SbKey(id, null, key, "", null);
			}
			case "POTION" -> {
				String name = t.getStringOr("potion", "");
				int lvl = t.getIntOr("potion_level", 0);
				if (name.isEmpty() || lvl <= 0) return none(id);
				StringBuilder key = new StringBuilder(name.toUpperCase(Locale.ROOT)).append("_POTION_").append(lvl);
				if (t.getIntOr("enhanced", 0) != 0) key.append("_ENHANCED");
				if (t.getIntOr("extended", 0) != 0) key.append("_EXTENDED");
				if (t.getIntOr("splash", 0) != 0) key.append("_SPLASH");
				return new SbKey(id, key.toString(), key.toString(), "", null);
			}
			default -> {
				return plain(id);
			}
		}
	}
}
