package dev.skyglass.world;

import dev.skyglass.util.Glyphs;
import dev.skyglass.util.Rx;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * The text of entity names, worked out once per name. Hypixel puts hundreds of name tags into a lobby, and several features look at them
 * every tick or every frame: flattening a name to text and taking its colour codes off is done again only when the name itself changes
 * (the server sends a new one), otherwise the text from before is handed out.
 */
public final class NameCache {
	private NameCache() {
	}

	private static final class E {
		Component ref;
		String plain;
		/** What a feature worked out from this name (0: not yet), see {@link #flag}. */
		byte flag;
	}

	private static final Int2ObjectOpenHashMap<E> MAP = new Int2ObjectOpenHashMap<>();
	private static Level level;

	private static E entry(Entity e) {
		Component c = e.getCustomName();
		if (c == null) return null;
		if (e.level() != level) {
			MAP.clear();
			level = e.level();
		}
		E x = MAP.get(e.getId());
		if (x == null) {
			if (MAP.size() > 8192) MAP.clear();
			x = new E();
			MAP.put(e.getId(), x);
		}
		if (x.ref != c) {
			x.ref = c;
			x.plain = Glyphs.old(Rx.noCodes(c.getString())).strip();
			x.flag = 0;
		}
		return x;
	}

	/** The entity's name as plain text, colour codes off, Hypixel's signs as the old ones ({@link Glyphs}), trimmed ("" when it has none). */
	public static String plain(Entity e) {
		E x = entry(e);
		return x == null ? "" : x.plain;
	}

	/** A small answer a feature stored for this name (0 until it stores one; reset when the name changes). */
	public static byte flag(Entity e) {
		E x = entry(e);
		return x == null ? 0 : x.flag;
	}

	public static void flag(Entity e, byte v) {
		E x = entry(e);
		if (x != null) x.flag = v;
	}
}
