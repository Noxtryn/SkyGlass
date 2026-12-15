package dev.skyglass.mining;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyglass.SkyGlass;
import dev.skyglass.board.BoardReader;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.PageStore;
import dev.skyglass.ui.Hues;
import dev.skyglass.ui.Signs;
import dev.skyglass.ui.Ui;
import dev.skyglass.ui.Widget;
import dev.skyglass.util.Rx;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * King Talisman helper (asked for, 11.12.2026): a card on the Dwarven Mines with the Kings of the Royal Palace you have spoken to (kept per
 * SkyBlock profile in {@code kings.json}), the King of today and when the next King comes that you have not spoken to yet. Gone once the
 * King Talisman is yours. It only reads: chat lines, name tags at the King's spot, your inventory and the Accessory Bag pages SkyGlass saw.
 * <p>
 * The rotation ({@link KingRotation}) comes from data/kings.json once the owner's recordings filled the order in, otherwise from the Kings
 * this game has seen on whole SkyBlock days. Until one is certain the card says so instead of a countdown.
 * <p>
 * FPS: one look every second, and only on the Dwarven Mines (name tags only near the palace); the card is laid out once a second for the
 * countdown and only drawn otherwise.
 */
public final class KingTalisman {
	private KingTalisman() {
	}

	private static final int GOLD = 0xFFC93A, WIDTH = 164;
	private static final String TALISMAN_ID = "KING_TALISMAN";

	/** From data/kings.json. */
	private static Set<String> names = Set.of();
	private static Vec3 spot = Vec3.ZERO;
	private static KingRotation fromData;

	/** Per "account/profile": the Kings spoken to, and whether the talisman is had. */
	static final class Profile {
		Set<String> spoken = new LinkedHashSet<>();
		boolean talisman;
	}

	private static final class Saved {
		Map<String, Profile> profiles = new HashMap<>();
		/** SkyBlock day -> the King seen on it (the rotation is the same for everyone, so this is not per profile). */
		Map<Long, String> seen = new TreeMap<>();
	}

	private static Saved saved = new Saved();
	/** Seen before Hypixel named the profile: given to it once it is known. */
	private static final Profile pending = new Profile();
	private static KingRotation learned;
	private static boolean loaded, dirty, learnedStale = true;
	private static int ticks, bagVersion = -1;
	private static Widget card;
	private static long cardAt;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(KingTalisman::tick);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			save();
			dev.skyglass.util.Saver.flush();
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) onChat(Rx.noCodes(message.getString()).strip());
		});
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	static void onChat(String plain) {
		if (!GlassConfig.get().kingTalisman) return;
		if (KingTalk.talisman(plain)) {
			ensureLoaded();
			profile().talisman = true;
			changed();
			return;
		}
		if (BoardReader.island() != Island.DWARVEN) return;
		ensureLoaded();
		String king = KingTalk.speaker(plain, names);
		if (king == null) return;
		if (profile().spoken.add(king)) changed();
		see(king, System.currentTimeMillis());
	}

	private static void tick(Minecraft mc) {
		if (++ticks % 20 != 0 || !GlassConfig.get().kingTalisman || mc.player == null || mc.level == null) return;
		if (BoardReader.island() != Island.DWARVEN) {
			if (dirty) save();
			return;
		}
		ensureLoaded();
		mergePending();
		Profile p = profile();
		if (!p.talisman && dev.skyglass.planner.Stock.inInventory(TALISMAN_ID) > 0) {
			p.talisman = true;
			changed();
		}
		int v = dev.skyglass.inventory.Accessories.version(); // a bag page was read just now: it is this profile's bag
		if (v != bagVersion) {
			if (bagVersion != -1 && !p.talisman && inBag()) {
				p.talisman = true;
				changed();
			}
			bagVersion = v;
		}
		if (spot != Vec3.ZERO && mc.player.position().distanceToSqr(spot) < 48 * 48) {
			AABB box = new AABB(spot, spot).inflate(5, 4, 5);
			for (Entity e : mc.level.getEntities(mc.player, box, x -> x.hasCustomName())) {
				String king = KingTalk.onTag(Rx.noCodes(e.getCustomName().getString()), names);
				if (king != null) {
					see(king, System.currentTimeMillis());
					break;
				}
			}
		}
		if (dirty && ticks % 600 == 0) save();
	}

	private static boolean inBag() {
		for (Map<String, String> page : GlassConfig.get().accessoryBag.values()) {
			if (page != null && page.containsKey(TALISMAN_ID)) return true;
		}
		return false;
	}

	private static void see(String king, long now) {
		long day = KingRotation.day(now);
		if (king.equals(saved.seen.put(day, king))) return;
		learnedStale = true;
		changed();
	}

	private static void changed() {
		dirty = true;
		card = null;
	}

	private static Profile profile() {
		String key = PageStore.get().profileId();
		return key == null ? pending : saved.profiles.computeIfAbsent(key, k -> new Profile());
	}

	private static void mergePending() {
		if (pending.spoken.isEmpty() && !pending.talisman) return;
		String key = PageStore.get().profileId();
		if (key == null) return;
		Profile p = saved.profiles.computeIfAbsent(key, k -> new Profile());
		p.spoken.addAll(pending.spoken);
		p.talisman |= pending.talisman;
		pending.spoken.clear();
		pending.talisman = false;
		changed();
	}

	/** The rotation to count with: the recorded one, else the one this game learned, else null. */
	static KingRotation rotation() {
		if (fromData != null) return fromData;
		if (learnedStale) {
			learned = KingRotation.infer(saved.seen);
			learnedStale = false;
		}
		return learned;
	}

	// ------------------------------------------------------------------------------------------------ the card

	public static void render(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (!GlassConfig.get().kingTalisman || mc.player == null || mc.gui.screen() != null || BoardReader.island() != Island.DWARVEN) return;
		ensureLoaded();
		Profile p = profile();
		if (p.talisman) return;
		long now = System.currentTimeMillis();
		if (card == null || now - cardAt >= 1000) {
			card = build(p, now).layout(mc.font);
			cardAt = now;
		}
		card.show(g, mc.font, g.guiWidth() - 4 - WIDTH, g.guiHeight() / 3);
	}

	private static Widget build(Profile p, long now) {
		KingRotation r = rotation();
		Set<String> all = new LinkedHashSet<>(r != null ? r.order() : List.of());
		all.addAll(names);
		all.addAll(saved.seen.values());
		all.addAll(p.spoken);
		int total = r != null ? r.order().size() : all.size();
		int spoken = 0;
		for (String k : all) if (p.spoken.contains(k) && (r == null || r.order().contains(k))) spoken++;
		Widget w = Widget.of("kings", Signs.CROWN, GOLD, "King Talisman", WIDTH);
		boolean done = r != null && r.allSpoken(p.spoken);
		w.hero(spoken + "/" + total, "Kings").heroColor(0xFF000000 | (done ? Hues.GOOD : GOLD));
		if (done) {
			w.row(null, "All Kings", 0xFF000000 | Hues.GOOD, "spoken to", "").sign(Signs.CHECK, Hues.GOOD);
			w.foot("The talisman comes with the last one");
			return w;
		}
		String today = r != null ? r.current(now) : saved.seen.get(KingRotation.day(now));
		long dayEnd = KingRotation.dayStart(KingRotation.day(now) + 1);
		if (today != null) {
			boolean had = p.spoken.contains(today);
			w.row(null, "Now", Ui.FIELD, "King " + today, had ? "done" : KingRotation.countdown(dayEnd - now) + " left",
					0xFF000000 | (had ? Hues.GOOD : GOLD)).sign(had ? Signs.CHECK : Signs.CROWN, had ? Hues.GOOD : GOLD);
		} else w.row(null, "Now", Ui.FIELD, "not seen yet", "", Ui.SECONDARY).sign(Signs.CROWN);
		if (r != null) {
			KingRotation.Next n = r.nextUnspoken(now, p.spoken);
			if (n != null) w.row(null, "Next new", Ui.FIELD, "King " + n.king(), "in " + KingRotation.countdown(n.in(now)), Ui.LABEL).sign(Signs.CLOCK, GOLD);
		} else w.row(null, "Next new", Ui.FIELD, "order unknown", "", Ui.SECONDARY).sign(Signs.CLOCK);
		w.band(Signs.CROWN, "Kings", GOLD);
		for (String k : all) {
			boolean had = p.spoken.contains(k);
			w.row(null, k, had ? 0xFF000000 | Hues.GOOD : Ui.LABEL, had ? "spoken" : "", "", had ? 0xFF000000 | Hues.GOOD : Ui.SECONDARY)
					.sign(had ? Signs.CHECK : Signs.DOT, had ? Hues.GOOD : GOLD);
		}
		if (r == null) w.foot("Learns the order on palace visits");
		return w;
	}

	// ------------------------------------------------------------------------------------------------ files

	private static Path file() {
		return GlassConfig.dir().resolve("kings.json");
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		readData();
		try {
			if (Files.exists(file())) {
				Saved s = new Gson().fromJson(Files.readString(file()), Saved.class);
				if (s != null) {
					if (s.profiles == null) s.profiles = new HashMap<>();
					if (s.seen == null) s.seen = new TreeMap<>();
					s.profiles.values().removeIf(java.util.Objects::isNull);
					for (Profile p : s.profiles.values()) if (p.spoken == null) p.spoken = new LinkedHashSet<>();
					saved = s;
				}
			}
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("kings.json could not be read: {}", e.toString());
		}
		learnedStale = true;
	}

	private static void readData() {
		try (InputStream in = KingTalisman.class.getResourceAsStream("/assets/skyglass/data/kings.json")) {
			if (in == null) return;
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			Data d = parse(o);
			names = d.names;
			spot = d.spot;
			fromData = d.rotation;
		} catch (Exception e) {
			SkyGlass.LOGGER.warn("data/kings.json could not be read: {}", e.toString());
		}
	}

	record Data(Set<String> names, Vec3 spot, KingRotation rotation) {
	}

	/** data/kings.json: the names, the King's spot and - once recorded - the order with the day its first King reigns. */
	static Data parse(JsonObject o) {
		Set<String> n = new LinkedHashSet<>();
		if (o.has("names")) for (JsonElement e : o.getAsJsonArray("names")) n.add(e.getAsString());
		Vec3 at = Vec3.ZERO;
		if (o.has("spot")) {
			JsonArray a = o.getAsJsonArray("spot");
			at = new Vec3(a.get(0).getAsDouble() + .5, a.get(1).getAsDouble(), a.get(2).getAsDouble() + .5);
		}
		List<String> order = new ArrayList<>();
		if (o.has("order")) for (JsonElement e : o.getAsJsonArray("order")) order.add(e.getAsString());
		long anchor = o.has("anchorDay") ? o.get("anchorDay").getAsLong() : -1;
		KingRotation r = !order.isEmpty() && anchor >= 0 ? new KingRotation(order, anchor) : null;
		if (r != null) n.addAll(order);
		return new Data(java.util.Collections.unmodifiableSet(n), at, r);
	}

	/** Writes kings.json when something changed (leaving the mines, every half minute there, and when the game closes). */
	public static void save() {
		if (!dirty || !loaded) return;
		dirty = false;
		dev.skyglass.util.Saver.write(file(), new Gson().toJson(saved));
	}
}
