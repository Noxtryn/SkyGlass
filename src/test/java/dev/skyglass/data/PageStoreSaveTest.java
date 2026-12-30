package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 26.12.2026: the pages are read and written beside the game. Two stores one after the other are the game and its next start. */
class PageStoreSaveTest {
	private static final UUID WHO = UUID.fromString("00000000-0000-4000-8000-00000000c0de");
	private static boolean persist;
	private final Queue<Runnable> game = new ArrayDeque<>();
	@TempDir
	Path dir;

	@BeforeAll
	static void game() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
		persist = GlassConfig.get().persistCache;
		GlassConfig.get().persistCache = true;
	}

	@AfterAll
	static void back() {
		GlassConfig.get().persistCache = persist;
		Easel.leave();
	}

	@BeforeEach
	void somebody() throws Exception {
		Easel e = Easel.of(320, 240);
		var world = Easel.class.getDeclaredMethod("world");
		world.setAccessible(true);
		world.invoke(e);
		Easel.player(0, 70, 0, 0);
		var level = Easel.bare(net.minecraft.client.multiplayer.ClientLevel.class);
		Easel.set(net.minecraft.world.level.Level.class, level, "registryAccess", RegistryAccess.EMPTY);
		Easel.set(net.minecraft.world.entity.Entity.class, Minecraft.getInstance().player, "level", level);
		Easel.set(net.minecraft.world.entity.Entity.class, Minecraft.getInstance().player, "uuid", WHO);
	}

	@AfterEach
	void done() {
		assertTrue(PageStore.settle(5000)); // the folder goes away
	}

	private PageStore start() {
		return new PageStore(game::add, () -> dir);
	}

	/** What the writing thread still has to do, and then what it left for the game. */
	private void settle() {
		assertTrue(PageStore.settle(5000));
		for (Runnable r; (r = game.poll()) != null; ) r.run();
	}

	private static void put(PageStore s, String key, ItemStack... items) {
		ItemStack[] all = new ItemStack[54];
		java.util.Arrays.fill(all, ItemStack.EMPTY);
		System.arraycopy(items, 0, all, 0, items.length);
		if (s.getOrCreate(key, 6).update(all, key, 1, 1, 6)) s.markDirty();
	}

	@Test
	void whatYouSawIsThereAfterARestart() {
		PageStore a = start();
		put(a, "ec:1", new ItemStack(Items.DIAMOND, 7)); // before Hypixel has named the profile
		a.saveNow();
		a.useProfile("aaaa");
		settle();
		put(a, "bp:3", new ItemStack(Items.BOW), ItemStack.EMPTY, new ItemStack(Items.COAL, 64));
		a.saveNow();
		PageStore b = start();
		b.useProfile("aaaa");
		assertNull(b.page("ec:1"), "it is read beside the game");
		settle();
		assertEquals(7, b.page("ec:1").get(0).getCount());
		assertTrue(b.page("bp:3").get(2).is(Items.COAL));
		assertEquals("bp:3", b.page("bp:3").title);
		assertEquals("[cache-0000000000004000800000000000c0de-aaaa.json.gz]", java.util.Arrays.stream(dir.toFile().list()).sorted().toList().toString());
	}

	/** Opened while the file is still being read: the page you see wins, and the save does not lose the ones you have not seen yet. */
	@Test
	void aSaveBeforeTheFileWasReadLosesNothing() {
		PageStore a = start();
		a.useProfile("aaaa");
		put(a, "ec:1", new ItemStack(Items.DIAMOND));
		put(a, "ec:2", new ItemStack(Items.EMERALD));
		a.saveNow();
		settle();
		PageStore b = start();
		b.useProfile("aaaa");
		put(b, "ec:1", new ItemStack(Items.STICK));
		b.saveNow();
		settle();
		assertTrue(b.page("ec:1").get(0).is(Items.STICK));
		assertTrue(b.page("ec:2").get(0).is(Items.EMERALD));
		PageStore c = start();
		c.useProfile("aaaa");
		settle();
		assertTrue(c.page("ec:1").get(0).is(Items.STICK));
		assertTrue(c.page("ec:2").get(0).is(Items.EMERALD));
	}

	@Test
	void everyProfileHasItsOwn() {
		PageStore a = start();
		a.useProfile("aaaa");
		put(a, "ec:1", new ItemStack(Items.DIAMOND));
		a.useProfile("bbbb"); // the one you leave is written
		assertNull(a.page("ec:1"));
		put(a, "ec:1", new ItemStack(Items.STICK));
		a.onDisconnect();
		settle();
		PageData known = null;
		a.useProfile("aaaa");
		known = a.page("ec:1");
		assertNotNull(known, "still in memory");
		settle();
		assertSame(known, a.page("ec:1"));
		PageStore b = start();
		b.useProfile("bbbb");
		settle();
		assertTrue(b.page("ec:1").get(0).is(Items.STICK));
	}

	@Test
	void aRemovedPageIsGoneAndClearClearsAll() {
		PageStore a = start();
		a.useProfile("aaaa");
		put(a, "chest:1", new ItemStack(Items.DIAMOND));
		put(a, "chest:2", new ItemStack(Items.COAL));
		a.saveNow();
		a.all().remove("chest:1");
		a.markDirty();
		a.saveNow();
		settle();
		PageStore b = start();
		b.useProfile("aaaa");
		settle();
		assertEquals("[chest:2]", b.all().keySet().toString());
		PageStore c = start();
		c.useProfile("aaaa");
		c.clear(); // while its file is still being read
		settle();
		assertEquals(0, c.all().size());
		PageStore d = start();
		d.useProfile("aaaa");
		settle();
		assertEquals(0, d.all().size());
	}
}
