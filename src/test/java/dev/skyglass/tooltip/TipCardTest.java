package dev.skyglass.tooltip;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.data.Prices;
import dev.skyglass.gui.GlassKit;
import dev.skyglass.look.Easel;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 25.12.2026: SkyGlass's own tooltip as pictures, in both themes ({@code build/look/tooltip-*.png}). */
class TipCardTest {
	private static GlassConfig cfg;
	private static String theme;
	private static int tint, accent;
	private static float density;

	@BeforeAll
	static void game() throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
		var m = Class.forName("dev.skyglass.data.Enchants").getDeclaredMethod("bundled");
		m.setAccessible(true);
		m.invoke(null);
		cfg = GlassConfig.get();
		theme = cfg.theme;
		tint = cfg.tint;
		accent = cfg.accent;
		density = cfg.glassOpacity;
		cfg.tint = 0x14101C;
		cfg.accent = 0x62C4FF;
		cfg.glassOpacity = 0.8f;
	}

	@AfterAll
	static void back() {
		cfg.theme = theme;
		cfg.tint = tint;
		cfg.accent = accent;
		cfg.glassOpacity = density;
		cfg.enchantNumbers = false;
		Easel.leave();
	}

	private static ItemStack item(Item look, String data) throws Exception {
		ItemStack s = new ItemStack(look);
		s.set(DataComponents.CUSTOM_DATA, CustomData.of(TagParser.parseCompoundFully(data)));
		return s;
	}

	private static Prices.GemSlot slot(String type, long coins) {
		return new Prices.GemSlot(type, coins, List.of());
	}

	/** One tooltip as the game would draw it; returns where the next one can stand. */
	private static int draw(Easel e, int x, int y, String lines, ItemStack stack, List<Prices.GemSlot> slots, int rim) {
		TipCard c = TipCards.make(e.font(), Samples.lines(lines), stack, slots, e.guiHeight());
		int w = c.getWidth(e.font()), h = c.getHeight(e.font()) - 2;
		if (dev.skyglass.gui.Theme.classic()) {
			e.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xF0100010);
			e.outline(x - 4, y - 4, w + 8, h + 8, 0x905000FF);
		} else GlassKit.tooltip(e, x - 4, y - 4, w + 8, h + 8, rim);
		c.extractText(e, e.font(), x, y);
		c.extractImage(e.font(), x, y, w, h, e);
		return x + w + 16;
	}

	/** With "Flowing light" on. */
	@Test
	void inFlowingLight() throws Exception {
		var clock = dev.skyglass.ui.Lux.clock;
		int effects = cfg.effects;
		try {
			cfg.theme = "glassy";
			cfg.effects = 1;
			cfg.flowingLight = true;
			cfg.enchantNumbers = true;
			dev.skyglass.ui.Lux.clock = () -> 44_000L;
			Easel e = Easel.of(960, 480);
			e.world();
			int x = draw(e, 12, 12, Samples.SWORD, item(Items.IRON_SWORD, Samples.SWORD_DATA), List.of(slot("SAPPHIRE", 0), slot("COMBAT", 250000)), 0xFF55FF);
			x = draw(e, x, 12, Samples.DRILL, item(Items.PRISMARINE_SHARD, Samples.DRILL_DATA), List.of(slot("JADE", 0), slot("JADE", 0), slot("AMBER", 0), slot("TOPAZ", 0), slot("MINING", 0)), 0xFFAA00);
			draw(e, x, 12, Samples.SHOP, item(Items.FLINT, "{id:\"PEBBLE_RELIC\"}"), null, 0x5555FF);
			draw(e, x, 200, Samples.STONE, item(Items.COBBLESTONE, "{id:\"ENCHANTED_PEBBLE\"}"), null, 0x55FF55);
			draw(e, x, 310, Samples.MENU, new ItemStack(Items.ENCHANTING_TABLE), null, -1);
			e.save("flow-tooltip");
		} finally {
			cfg.effects = effects;
			cfg.flowingLight = false;
			dev.skyglass.ui.Lux.clock = clock;
		}
	}

	@Test
	void pictures() throws Exception {
		for (String id : new String[] {"glassy", "classic"}) {
			cfg.theme = id;
			cfg.enchantNumbers = true;
			Easel e = Easel.of(960, 520);
			e.world();
			int x = draw(e, 12, 12, Samples.SWORD, item(Items.IRON_SWORD, Samples.SWORD_DATA), List.of(slot("SAPPHIRE", 0), slot("COMBAT", 250000)), 0xFF55FF);
			x = draw(e, x, 12, Samples.DRILL, item(Items.PRISMARINE_SHARD, Samples.DRILL_DATA), List.of(slot("JADE", 0), slot("JADE", 0), slot("AMBER", 0), slot("TOPAZ", 0), slot("MINING", 0)), 0xFFAA00);
			int x2 = draw(e, x, 12, Samples.BOOTS, item(Items.LEATHER_BOOTS, "{id:\"TEST_BOOTS\"}"), null, 0xFFAA00);
			draw(e, x2, 12, Samples.PET, item(Items.DRAGON_HEAD, "{id:\"PET\"}"), null, 0xFFAA00);
			draw(e, x, 340, Samples.MENU, new ItemStack(Items.ENCHANTING_TABLE), null, -1);
			e.save("tooltip-" + id);
			Easel f = Easel.of(960, 260);
			f.world();
			x = draw(f, 12, 12, Samples.BOOK, item(Items.ENCHANTED_BOOK, "{id:\"ENCHANTED_BOOK\"}"), null, 0xAA00AA);
			x = draw(f, x, 12, Samples.STONE, item(Items.COBBLESTONE, "{id:\"ENCHANTED_PEBBLE\"}"), null, 0x55FF55);
			x = draw(f, x, 12, Samples.SHOP, item(Items.FLINT, "{id:\"PEBBLE_RELIC\"}"), null, 0x5555FF);
			draw(f, x, 12, Samples.CLOSE, new ItemStack(Items.BARRIER), null, -1);
			draw(f, x, 60, Samples.BLOCK, new ItemStack(Items.POLISHED_GRANITE), null, -1);
			draw(f, x, 100, Samples.BUTTON, null, null, -1);
			f.save("tooltip-small-" + id);
			Easel k = Easel.of(760, 190); // every kind of gemstone; the second with an open and a shut slot
			k.world();
			List<Prices.GemSlot> twelve = java.util.stream.Stream.of("JADE", "AMBER", "TOPAZ", "SAPPHIRE", "AMETHYST", "JASPER", "RUBY", "OPAL", "ONYX", "PERIDOT", "CITRINE", "AQUAMARINE").map(t -> slot(t, 0)).toList();
			x = draw(k, 12, 12, Samples.RELIC, item(Items.LODESTONE, Samples.RELIC_DATA), twelve, 0xAA00AA);
			draw(k, x, 12, Samples.RELIC.replace("§6[§8☠§6]", "§8[§7☠§8]").replace("§6[§3☂§6]", "§8[§8☂§8]"), item(Items.LODESTONE, "{id:\"PAPER_RELIC\"}"), null, 0xAA00AA);
			k.save("tooltip-relic-" + id);
			// as Hypixel writes levels, without the parts of a stat, and closer because the screen is low
			cfg.enchantNumbers = false;
			cfg.tipStatParts = false;
			Easel r = Easel.of(960, 380);
			r.world();
			x = draw(r, 12, 12, Samples.SWORD, item(Items.IRON_SWORD, Samples.SWORD_DATA), List.of(slot("SAPPHIRE", 0), slot("COMBAT", 250000)), 0xFF55FF);
			draw(r, x, 12, Samples.BOOTS, item(Items.LEATHER_BOOTS, "{id:\"TEST_BOOTS\"}"), null, 0xFFAA00);
			r.save("tooltip-roman-" + id);
			cfg.tipStatParts = true;
		}
		assertTrue(true);
	}

	/** No text of a card lies on another one: in both themes, with room and without - and when two bonuses of a stat have one colour. */
	@Test
	void nothingLiesOnAnotherText() throws Exception {
		String twins = "§6Paper Rod\n§7Fishing Speed: §b+8.5 §9(+4) §9(+4.5)\n§7Strength: §c+20 §e(+10) §9(+10)\n§6[§c❤§6] §8[§8❈§8]\n\n§6§lLEGENDARY FISHING ROD";
		for (String id : new String[] {"glassy", "classic"}) for (int room : new int[] {2000, 200}) {
			cfg.theme = id;
			Easel e = Easel.of(320, 240);
			for (String s : List.of(twins, Samples.SWORD, Samples.DRILL, Samples.BOOTS, Samples.RELIC, Samples.PET, Samples.MENU, Samples.BOOK, Samples.STONE, Samples.SHOP))
				apart(e.font(), TipCards.make(e.font(), Samples.lines(s), new ItemStack(Items.IRON_SWORD), null, room), id + " " + room);
		}
	}

	private static void apart(net.minecraft.client.gui.Font font, TipCard c, String where) throws Exception {
		int was = dev.skyglass.gui.Theme.classic() ? dev.skyglass.gui.Letters.beginGame() : dev.skyglass.gui.Letters.begin();
		try {
			List<float[]> boxes = new java.util.ArrayList<>();
			List<String> texts = new java.util.ArrayList<>();
			for (Object l : (List<?>) of(c, "letters")) {
				var text = (net.minecraft.util.FormattedCharSequence) of(l, "text");
				StringBuilder b = new StringBuilder();
				text.accept((i, style, point) -> {
					b.appendCodePoint(point);
					return true;
				});
				if (b.toString().isBlank()) continue;
				float x = (float) of(l, "x"), y = (float) of(l, "y"), size = (float) of(l, "size");
				float[] r = {x, y, x + (font.width(text) - 1) * size, y + 7 * size};
				for (int i = 0; i < boxes.size(); i++) {
					float[] o = boxes.get(i);
					assertFalse(Math.min(o[2], r[2]) - Math.max(o[0], r[0]) > 1.2f && Math.min(o[3], r[3]) - Math.max(o[1], r[1]) > 1.2f, where + ": \"" + texts.get(i) + "\" and \"" + b + "\"");
				}
				boxes.add(r);
				texts.add(b.toString());
			}
			assertTrue(boxes.size() > 1);
		} finally {
			dev.skyglass.gui.Letters.end(was);
		}
	}

	private static Object of(Object from, String field) throws Exception {
		var f = from.getClass().getDeclaredField(field);
		f.setAccessible(true);
		return f.get(from);
	}

	/** Whatever goes wrong while a card draws costs the card, never the game. */
	@Test
	void failsQuietly() throws Exception {
		TipCard c = TipCards.make(Easel.of(320, 240).font(), Samples.lines(Samples.SWORD), item(Items.IRON_SWORD, Samples.SWORD_DATA), null, 240);
		assertTrue(TipCards.on());
		try {
			c.extractText(null, null, 0, 0);
			assertFalse(TipCards.on(), "Minecraft's own lines from here on");
		} finally {
			TipCards.broken = false;
		}
	}
}
