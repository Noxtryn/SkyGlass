package dev.skyglass.mining;

import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * The mobs your open commissions ask for glow (1.57.1) - in the Dwarven Mines and the Crystal Hollows only, while the commission is not
 * done: "Goblin Slayer" and "Goblin Raid" the Goblins, "Glacite Walker Slayer" the Glacite (Ice) Walkers, the Treasure Hoarders, Star
 * Sentries, Automatons, Yogs, Sludges, Thysts, Team Treasurite and Corleone, the Powder Ghast. A mob is found by its name tag with health
 * ("[Lv25] Goblin 500/500❤" - an NPC's tag has none), the body under the tag glows in the commission colour, within the ESP range like
 * every outline. Golden and Diamond Goblins keep their own glow (MiningFx comes first). It only shows: it never aims or hits for you.
 */
public final class CommissionMobs {
	private CommissionMobs() {
	}

	/** The commission colour (the mining page's mint). */
	private static final int MINT = 0x63E6E2;

	/** What a commission's name says (lower case) and the names of the mobs it counts. */
	private record Wanted(String commission, String[] mobs) {
	}

	private static final Wanted[] WANTED = {
			new Wanted("goblin", CommissionGuide.GOBLINS), // Goblin Slayer, Goblin Raid (Slayer): every kind of goblin (2.6)
			new Wanted("glacite walker", new String[] {"Glacite Walker", "Ice Walker"}),
			new Wanted("ice walker", new String[] {"Ice Walker", "Glacite Walker"}),
			new Wanted("treasure hoarder", new String[] {"Treasure Hoarder", "Treasuer Hoarder"}), // also misspelt, in case the tag is
			new Wanted("star sentry", new String[] {"Star Sentry"}),
			new Wanted("automaton", new String[] {"Automaton"}),
			new Wanted("yog", new String[] {"Yog"}),
			new Wanted("sludge", new String[] {"Sludge"}),
			new Wanted("thyst", new String[] {"Thyst"}),
			new Wanted("team treasurite", new String[] {"Team Treasurite"}),
			new Wanted("corleone", new String[] {"Corleone"}),
			new Wanted("powder ghast", new String[] {"Powder Ghast"})};

	private static Int2IntOpenHashMap glow = new Int2IntOpenHashMap();
	/** (2.6) The tags of the glowing mobs, and the ones whose death was counted already (CommissionPace). */
	private static it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<String> tags = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
	private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet COUNTED = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
	private static int ticks;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(CommissionMobs::tick);
	}

	/** The mob names the open commissions ask for (empty: none), from the commissions as the tab list shows them. */
	private static List<String> wanted() {
		List<String> out = new ArrayList<>();
		for (CommissionHud.Entry e : CommissionHud.current()) {
			if (e.done()) continue;
			String low = e.name().toLowerCase(Locale.ROOT);
			for (Wanted w : WANTED) {
				if (!low.contains(w.commission())) continue;
				for (String m : w.mobs()) if (!out.contains(m)) out.add(m);
			}
		}
		return out;
	}

	private static void tick(Minecraft mc) {
		if (mc.player != null && mc.level != null && !tags.isEmpty()) deaths(mc); // every tick: the card moves on the moment a mob falls
		if (++ticks % 10 != 0) return; // twice a second; a mob that dies loses its outline at once anyway (EspLive)
		Island is = BoardReader.island();
		if (mc.player == null || mc.level == null || !GlassConfig.get().commMobGlow || (is != Island.DWARVEN && is != Island.HOLLOWS)) {
			if (!glow.isEmpty()) glow = new Int2IntOpenHashMap();
			return;
		}
		List<String> names = wanted();
		if (names.isEmpty()) {
			if (!glow.isEmpty()) glow = new Int2IntOpenHashMap();
			return;
		}
		Int2IntOpenHashMap next = new Int2IntOpenHashMap();
		it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<String> nextTags = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
		double r = Math.min(64, GlassConfig.get().espRange); // nothing beyond the outline's reach is looked for
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(r), x -> x instanceof ArmorStand && x.hasCustomName())) {
			String tag = dev.skyglass.world.NameCache.plain(e);
			if (tag.indexOf('❤') < 0) continue; // no health on the tag: an NPC or a hologram, not a mob
			boolean hit = false;
			for (String n : names) {
				if (tag.contains(n)) {
					hit = true;
					break;
				}
			}
			if (!hit) continue;
			Entity body = dev.skyglass.combat.MobEsp.under(mc, e);
			if (body != null) {
				next.put(body.getId(), MINT);
				nextTags.put(body.getId(), tag);
			}
		}
		glow = next;
		tags = nextTags;
		COUNTED.retainAll(nextTags.keySet());
	}

	/** (2.6) A glowing mob died next to you: one more for the commissions that count it (CommissionPace). */
	private static void deaths(Minecraft mc) {
		for (it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry<String> en : tags.int2ObjectEntrySet()) {
			Entity body = mc.level.getEntity(en.getIntKey());
			if (body == null || body.isAlive() || body.distanceToSqr(mc.player) > 12 * 12 || !COUNTED.add(en.getIntKey())) continue;
			String tag = en.getValue();
			for (CommissionHud.Entry e : CommissionHud.current()) {
				if (e.done()) continue;
				String low = e.name().toLowerCase(Locale.ROOT);
				if (low.contains("golden goblin") && !tag.contains("Golden")) continue; // only golden ones count there
				for (Wanted w : WANTED) {
					if (!low.contains(w.commission())) continue;
					boolean hit = false;
					for (String m : w.mobs()) hit |= tag.contains(m);
					if (hit) {
						CommissionPace.count(e.name());
						break;
					}
				}
			}
		}
	}

	/** The outline colour of a mob an open commission asks for, or -1. */
	public static int glowColor(Entity e) {
		return glow.isEmpty() ? -1 : glow.getOrDefault(e.getId(), -1);
	}
}
