package dev.skyglass.look;

import dev.skyglass.combat.SlayerHelper;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.fishing.SeaCreatures;
import dev.skyglass.fishing.TrophyCard;
import dev.skyglass.fishing.Trophies;
import dev.skyglass.hud.PetHud;
import dev.skyglass.mining.HollowsMap;
import dev.skyglass.ui.Widget;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The cards that live from the state of the game, with a state put under them for the pictures of the themes: fishing, the trophies, the pet,
 * the map of the Crystal Hollows and a slayer's boss. Their own drawing code paints them; what it reads is set from outside.
 */
final class Stage {
	private Stage() {
	}

	static Field field(Class<?> c, String name) throws ReflectiveOperationException {
		Field f = c.getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	static void set(Class<?> c, String name, Object v) throws ReflectiveOperationException {
		field(c, name).set(null, v);
	}

	static Object make(String type, Object... args) throws ReflectiveOperationException {
		for (Constructor<?> k : Class.forName(type).getDeclaredConstructors()) {
			if (k.getParameterCount() != args.length) continue;
			k.setAccessible(true);
			return k.newInstance(args);
		}
		throw new NoSuchMethodException(type);
	}

	static Object call(Class<?> c, String name, Object... args) throws ReflectiveOperationException {
		return on(c, null, name, args);
	}

	/** The same of an object. */
	static Object on(Class<?> c, Object of, String name, Object... args) throws ReflectiveOperationException {
		for (Method m : c.getDeclaredMethods()) {
			if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
			m.setAccessible(true);
			return m.invoke(of, args);
		}
		throw new NoSuchMethodException(c + "#" + name);
	}

	@SuppressWarnings("unchecked")
	static void set() throws ReflectiveOperationException {
		long now = System.currentTimeMillis();
		Object stats = make("dev.skyglass.fishing.SeaCreatures$Stats");
		Map<String, Integer> counts = (Map<String, Integer>) field(stats.getClass(), "counts").get(stats);
		counts.putAll(Map.of("Squid", 412, "Sea Walker", 301, "Night Squid", 188, "Great White Shark", 41, "Thunder", 9));
		field(stats.getClass(), "total").setInt(stats, 1204);
		field(stats.getClass(), "doubleHooks").setInt(stats, 131);
		field(stats.getClass(), "activeMs").setLong(stats, 3 * 3_600_000L);
		set(SeaCreatures.class, "session", stats);
		((Map<String, Integer>) field(SeaCreatures.class, "COLORS").get(null)).putAll(Map.of("Squid", 0xFFFFFF, "Sea Walker", 0xFFFFFF, "Night Squid", 0x55FF55, "Great White Shark", 0xFFAA00, "Thunder", 0xFF55FF));
		ArrayDeque<Long> history = (ArrayDeque<Long>) field(SeaCreatures.class, "HISTORY").get(null);
		history.clear();
		int[] per = {2, 3, 3, 5, 4, 6, 6, 7, 5, 4, 0, 0, 2, 4, 6, 7, 8, 6, 7, 5};
		for (int i = 0; i < per.length; i++) for (int k = 0; k < per[i]; k++) history.add(now - (per.length - 1 - i) * 60_000L - 5000);
		set(SeaCreatures.class, "lastCatch", now - 5000);
		set(SeaCreatures.class, "streak", 27);
		set(SeaCreatures.class, "sinceRare", 112);
		set(SeaCreatures.class, "nearbyCount", 3);
		set(SeaCreatures.class, "nearbySince", now - 84_000);
		set(SeaCreatures.class, "totem", "1m 12s");
		set(SeaCreatures.class, "NEARBY", List.of(make("dev.skyglass.fishing.SeaCreatures$Near", "Thunder", "21M/35M❤", 0.6f)));

		Map<String, Set<String>> known = (Map<String, Set<String>>) field(Trophies.class, "known").get(null);
		String[][] fish = (String[][]) field(TrophyCard.class, "FISH").get(null);
		for (int i = 0; i < fish.length; i++) {
			Set<String> have = new java.util.HashSet<>();
			if (i % 5 != 4) have.add("BRONZE");
			if (i % 3 != 2) have.add("SILVER");
			if (i % 4 == 0) have.add("GOLD");
			if (i % 9 == 0) have.add("DIAMOND");
			known.put((String) call(Trophies.class, "key", fish[i][0]), have);
		}

		PetHud.debug = new String[] {"Griffin", "87", "45.2", "0xFFAA00", "Dwarf Turtle Shelmet"};
		call(PetHud.class, "read", (Object) null);
		set(PetHud.class, "shown", 0.452f);
		((Map<String, ItemStack>) field(PetHud.class, "PICTURES").get(null)).put("Griffin", new ItemStack(Items.FEATHER));

		set(SlayerHelper.class, "kind", SlayerHelper.Kind.VOID);
		set(SlayerHelper.class, "name", "Voidgloom Seraph IV");
		set(SlayerHelper.class, "hp", 131_000_000d);
		set(SlayerHelper.class, "maxHp", 210_000_000d);
		set(SlayerHelper.class, "fightFrom", now - 41_000);
		set(SlayerHelper.class, "secsLeft", 188);
		set(SlayerHelper.class, "laserFrom", now - 3000);
		set(SlayerHelper.class, "heads", 2);

		LocalPlayer p = Easel.bare(LocalPlayer.class);
		field(Entity.class, "position").set(p, new Vec3(610, 92, 388));
		field(Entity.class, "yRot").setFloat(p, 130f);
		dev.skyglass.mining.HollowsSample.fill();
		Easel.set(Minecraft.class, Minecraft.getInstance(), "player", p);
	}

	/** Nothing of it stays for another test. */
	static void clear() throws ReflectiveOperationException {
		dev.skyglass.mining.HollowsSample.clear();
		PetHud.debug = null;
		set(PetHud.class, "name", "");
		set(SlayerHelper.class, "kind", SlayerHelper.Kind.OTHER);
		set(SlayerHelper.class, "name", "");
		set(SlayerHelper.class, "hp", -1d);
		set(SlayerHelper.class, "maxHp", -1d);
		set(SlayerHelper.class, "laserFrom", 0L);
		set(SlayerHelper.class, "heads", 0);
		set(SeaCreatures.class, "session", make("dev.skyglass.fishing.SeaCreatures$Stats"));
		set(SeaCreatures.class, "NEARBY", List.of());
		set(SeaCreatures.class, "nearbyCount", 0);
		set(SeaCreatures.class, "totem", null);
		set(SeaCreatures.class, "lastCatch", 0L);
		set(SeaCreatures.class, "streak", 0);
		set(SeaCreatures.class, "sinceRare", 0);
		((ArrayDeque<?>) field(SeaCreatures.class, "HISTORY").get(null)).clear();
		((Map<?, ?>) field(SeaCreatures.class, "COLORS").get(null)).clear();
		((Map<?, ?>) field(Trophies.class, "known").get(null)).clear();
	}

	static void paint(GuiGraphicsExtractor g, Font f, GlassConfig cfg) throws ReflectiveOperationException {
		Minecraft mc = Minecraft.getInstance();
		Widget fishing = (Widget) call(SeaCreatures.class, "build", field(SeaCreatures.class, "session").get(null), cfg, System.currentTimeMillis(), field(SeaCreatures.class, "NEARBY").get(null));
		fishing.layout(f).show(g, f, 6, 180);
		call(TrophyCard.class, "draw", g, f, true, true);
		call(PetHud.class, "draw", g, f, cfg);
		call(SlayerHelper.class, "bossCard", g, mc, cfg);
		Entity body = Easel.bare(net.minecraft.world.entity.item.ItemEntity.class);
		body.setId(4711);
		((it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap) field(SlayerHelper.class, "MINI_MAX").get(null)).put(body.getId(), 12_000_000d);
		set(SlayerHelper.class, "MINI_BARS", List.of(make("dev.skyglass.combat.SlayerHelper$Mini", body, "Voidling Radical", 9_400_000d), make("dev.skyglass.combat.SlayerHelper$Mini", body, "Voidcrazed Maniac", 2_100_000d)));
		call(SlayerHelper.class, "miniBars", g, mc, cfg, 383, 118);
		set(SlayerHelper.class, "MINI_BARS", List.of());
		call(HollowsMap.class, "drawMap", g, mc, cfg, f, 6, 26, 128, 128, false);
		// once more in the Magma Fields, with powder chests opened
		Vec3 up = mc.player.position();
		field(Entity.class, "position").set(mc.player, new Vec3(470, 41, 700));
		dev.skyglass.mining.HollowsSample.chests(12, 84_300, 21_750);
		call(HollowsMap.class, "drawMap", g, mc, cfg, f, 640, 330, 128, 149, true);
		field(Entity.class, "position").set(mc.player, up);
		dev.skyglass.gui.GlassKit.bar(g, 456, 308, 48, 7, 0.62f, cfg.accent & 0xFFFFFF);
		dev.skyglass.gui.Fx.arc(g, 480, 300, 34f, 2f, 0, 360, 0x30FFFFFF);
		dev.skyglass.gui.Fx.arc(g, 480, 300, 34f, 2.5f, 0, 230, 0xFFFFE14A);
	}
}
