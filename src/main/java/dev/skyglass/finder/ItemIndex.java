package dev.skyglass.finder;

import dev.skyglass.data.ItemUtil;
import dev.skyglass.data.ItemValue;
import dev.skyglass.data.PageData;
import dev.skyglass.data.PageStore;
import dev.skyglass.data.Rarity;
import dev.skyglass.data.SbKey;
import dev.skyglass.util.Rx;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * What you own on the profile you are on (6.12.2026, the item list as a dashboard - the owner: "was ich besitze in storage pets menu und
 * allen chests auf der island sowie museum"; StorageLens's item search as the model, SkyGlass's own code): the backpacks and Ender Chest
 * pages, the wardrobe, the Pets menu, the chests on your island and the museum as the storage cache keeps them ({@link IslandChests} writes
 * the last three), your inventory and your sacks as they are now. Alike items (materials) stand once, with every place they lie in.
 */
public final class ItemIndex {
	private ItemIndex() {
	}

	/** Where items lie - the categories on the left of the dashboard, in this order after "All". */
	public enum Source {
		STORAGE("Storage"), INVENTORY("Inventory"), WARDROBE("Wardrobe"), PETS("Pets"), SACKS("Sacks"), ISLAND("Island Chests"), MUSEUM("Museum");

		public final String title;

		Source(String title) {
			this.title = title;
		}

		/** The source of a page of the storage cache by its key, or null for one the dashboard does not read (equipment sets, loadouts). */
		static Source of(String key) {
			if (key.startsWith("ec:") || key.startsWith("bp:")) return STORAGE;
			if (key.startsWith("wardrobe:")) return WARDROBE;
			if (key.startsWith("pets:")) return PETS;
			if (key.startsWith(IslandChests.PREFIX)) return ISLAND;
			if (key.startsWith(IslandChests.MUSEUM)) return MUSEUM;
			return null;
		}
	}

	/** One place an item lies in: its page of the cache ("bp:3"; "" for the inventory and the sacks), the slot, how many, when seen (0: now). */
	public record Place(Source source, String key, String label, int slot, long count, long seen) {
	}

	/** One item of the dashboard: alike items once, with all their places. */
	public static final class Entry {
		public final String group;
		public final ItemStack stack;
		public final String name, id, uuid;
		/** Name, SkyBlock id and lore in small letters: what the search looks in. */
		public final String search;
		public final FinderCategory category;
		public final int rarity;
		/** What one of it is worth (0: not known). */
		final double unit;
		public final List<Place> places = new ArrayList<>();
		public long total;

		Entry(String group, ItemStack stack, String name, String id, String uuid, String search, FinderCategory category, int rarity, double unit) {
			this.group = group;
			this.stack = stack;
			this.name = name;
			this.id = id;
			this.uuid = uuid;
			this.search = search;
			this.category = category;
			this.rarity = rarity;
			this.unit = unit;
		}

		/** What all of it is worth, or -1 when that is not known. */
		public double value() {
			return unit > 0 ? unit * total : -1;
		}

		/** Whether this item lies in a place of that source. */
		public boolean in(Source s) {
			for (Place p : places) if (p.source() == s) return true;
			return false;
		}

		/** Whether every word of the search is in its name, id or lore. */
		public boolean matches(String[] words) {
			for (String w : words) if (!w.isEmpty() && !search.contains(w)) return false;
			return true;
		}
	}

	/** Per stack: {category, rarity, unique id, search text, value of one} - lore is read once per stack. */
	private static final Map<ItemStack, Object[]> READ = new WeakHashMap<>();
	private static final Pattern PET_UUID = Pattern.compile("\"uuid\":\"([0-9a-fA-F-]{32,36})\"");
	private static final String[] ARMOR = {"Helmet", "Chestplate", "Leggings", "Boots"};

	/** The unique id of an item ("uuid" in its data; a pet's in its pet info), or "" for one that has none (materials). */
	public static String uuid(ItemStack s) {
		CompoundTag t = SbKey.data(s);
		if (t == null) return "";
		String u = t.getStringOr("uuid", "");
		if (!u.isEmpty()) return u;
		String pet = t.getStringOr("petInfo", "");
		if (pet.isEmpty()) return "";
		Matcher m = PET_UUID.matcher(pet);
		return m.find() ? m.group(1) : "";
	}

	/** Alike items share this: the unique id, or the SkyBlock id with the name. */
	static String group(String uuid, String id, String name) {
		return uuid.isEmpty() ? "i:" + id + "|" + name : "u:" + uuid;
	}

	/** Everything you own that SkyGlass has seen, in the order of the cache (the dashboard sorts). */
	public static List<Entry> build() {
		PageStore store = PageStore.get();
		store.ensureLoaded();
		Map<String, Entry> out = new LinkedHashMap<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			var inv = mc.player.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) {
				ItemStack s = inv.getItem(i);
				add(out, s, new Place(Source.INVENTORY, "", inventoryLabel(i), i, Math.max(1, s.getCount()), 0));
			}
		}
		for (PageData d : new ArrayList<>(store.all().values())) {
			Source src = Source.of(d.key);
			if (src == null) continue;
			for (int i = 0; i < d.stacks.length; i++) {
				if (src == Source.STORAGE && i < 9) continue; // the top row of a backpack / Ender Chest page holds the menu's own buttons
				if (src == Source.WARDROBE && i >= 36) continue; // the four rows of armour; below them the sets' buttons
				ItemStack s = d.stacks[i];
				if (s == null || s.isEmpty()) continue;
				add(out, s, new Place(src, d.key, label(src, d.key, i), i, Math.max(1, s.getCount()), d.time));
			}
		}
		sacks(out);
		// a museum item you took out again is where it is now, not in the museum (it only stays in the museum's menus as a picture)
		for (Entry e : out.values()) {
			if (!e.uuid.isEmpty() && e.in(Source.MUSEUM) && e.places.stream().anyMatch(p -> p.source() != Source.MUSEUM)) {
				e.places.removeIf(p -> p.source() == Source.MUSEUM);
				e.total = e.places.stream().mapToLong(Place::count).sum();
			}
		}
		return new ArrayList<>(out.values());
	}

	/** The sacks as SkyGlass knows them now: a picture from the item data, one place "Sacks". */
	private static void sacks(Map<String, Entry> out) {
		for (Map.Entry<String, Long> e : dev.skyglass.data.Sacks.stored().entrySet()) {
			if (e.getValue() == null || e.getValue() <= 0) continue;
			String id = dev.skyglass.planner.Stock.idOfName(e.getKey());
			if (id == null) continue;
			String name = e.getKey();
			String g = group("", id, name);
			Entry en = out.get(g);
			if (en == null) {
				ItemStack icon = dev.skyglass.data.Icons.of(id);
				if (icon == null || icon.isEmpty()) continue;
				FinderCategory c = FinderCategory.of(id, name, List.of());
				en = new Entry(g, icon, name, id, "", (name + " " + id).toLowerCase(Locale.ROOT), c, -1, ItemValue.unit(id));
				out.put(g, en);
			}
			en.places.add(new Place(Source.SACKS, "", "Sacks", -1, e.getValue(), 0));
			en.total += e.getValue();
		}
	}

	private static void add(Map<String, Entry> out, ItemStack s, Place p) {
		if (s == null || s.isEmpty()) return;
		String id = SbKey.idOf(s);
		String name = Rx.noCodes(s.getHoverName().getString()).strip();
		boolean pet = name.startsWith("[Lvl ");
		if (id.isEmpty() && !pet || name.isEmpty() || id.equals("SKYBLOCK_MENU")) return; // menu buttons and panes have no SkyBlock id
		if (p.source() == Source.PETS && !pet) return; // the Pets menu's own buttons
		Object[] r = READ.computeIfAbsent(s, k -> { // the stacks of the cache stay the same objects: read once
			Rarity rr = Rarity.of(k);
			List<String> lore = ItemUtil.lore(k);
			StringBuilder search = new StringBuilder(name).append(' ').append(id);
			for (String l : lore) search.append(' ').append(Rx.noCodes(l));
			double unit = 0;
			try {
				unit = ItemValue.stack(k) / Math.max(1, k.getCount());
			} catch (RuntimeException ignored) {
				// no price for it
			}
			return new Object[] {FinderCategory.of(id, name, lore), rr == null ? -1 : rr.ordinal(), uuid(k), search.toString().toLowerCase(Locale.ROOT), unit};
		});
		String uuid = (String) r[2];
		String g = group(uuid, id, name);
		Entry e = out.get(g);
		if (e == null) {
			e = new Entry(g, s, name, id, uuid, (String) r[3], (FinderCategory) r[0], (int) r[1], (double) r[4]);
			out.put(g, e);
		}
		// stacks of it on the same page are one place ("Island chest at ... ×320")
		Place last = e.places.isEmpty() ? null : e.places.get(e.places.size() - 1);
		if (last != null && !last.key().isEmpty() && last.key().equals(p.key()) && p.source() != Source.WARDROBE) {
			e.places.set(e.places.size() - 1, new Place(last.source(), last.key(), last.label(), last.slot(), last.count() + p.count(), last.seen()));
		} else {
			e.places.add(p);
		}
		e.total += p.count();
	}

	/** "Hotbar slot 3", "Inventory slot 12", "Equipped helmet", "Off hand". */
	static String inventoryLabel(int i) {
		if (i < 9) return "Hotbar slot " + (i + 1);
		if (i < 36) return "Inventory slot " + (i - 8);
		if (i < 40) return "Equipped " + ARMOR[3 - (i - 36)].toLowerCase(Locale.ROOT);
		return "Off hand";
	}

	/** "Ender Chest 3, slot 12", "Backpack 5, slot 3", "Wardrobe #7 — Boots", "Pets page 2", "Island chest at 12, 70, -5", "Museum Combat". */
	static String label(Source src, String key, int slot) {
		int colon = key.indexOf(':');
		String rest = colon < 0 ? "" : key.substring(colon + 1);
		return switch (src) {
			case STORAGE -> (key.startsWith("ec:") ? "Ender Chest " : "Backpack ") + rest + ", slot " + (slot - 8);
			case WARDROBE -> "Wardrobe #" + wardrobeSet(key, slot) + " — " + ARMOR[Math.min(3, Math.max(0, slot / 9))];
			case PETS -> "Pets page " + rest;
			case ISLAND -> {
				List<net.minecraft.core.BlockPos> b = IslandChests.blocks(key);
				if (b.isEmpty()) yield "Island chest";
				String at = b.get(0).getX() + ", " + b.get(0).getY() + ", " + b.get(0).getZ();
				yield (b.size() > 1 ? "Island double chest at " : "Island chest at ") + at;
			}
			case MUSEUM -> "Museum " + IslandChests.museumSection(key);
			case INVENTORY -> inventoryLabel(slot);
			case SACKS -> "Sacks";
		};
	}

	/** The number of a wardrobe set: nine per page, one per column. */
	static int wardrobeSet(String key, int slot) {
		return (page(key) - 1) * 9 + slot % 9 + 1;
	}

	/** The page number of a cache key ("bp:3" -> 3, "museum:combat:2" -> 2), or 1. */
	static int page(String key) {
		try {
			return Integer.parseInt(key.substring(key.lastIndexOf(':') + 1));
		} catch (RuntimeException e) {
			return 1;
		}
	}
}
