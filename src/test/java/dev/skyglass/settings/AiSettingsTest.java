package dev.skyglass.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.config.GlassConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 4.25: what SkyGlass AI may do with the settings, against the real catalog. */
class AiSettingsTest {
	@org.junit.jupiter.api.BeforeAll static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	private static String id(String page, String title) {
		String want = page + " / " + title;
		assertTrue(AiSettings.ids().containsKey(want), "the catalog has no \"" + want + "\"");
		return want;
	}

	private static AiSettings.Done set(String id, String value) {
		return AiSettings.set(List.of(new AiSettings.Wish(id, value)));
	}

	@Test void findsAndChangesASwitchWithAWayBack() {
		String id = id("Trackers & Planner", "Profit tracker");
		assertTrue(AiSettings.find("profit tracker").contains(id + " | now "));
		boolean was = GlassConfig.get().profitTracker;
		AiSettings.Done done = set(id, was ? "off" : "on");
		assertEquals(!was, GlassConfig.get().profitTracker, done.report());
		assertEquals("Profit tracker: " + (was ? "off" : "on"), done.summary());
		done.undo().run();
		assertEquals(was, GlassConfig.get().profitTracker);
		assertEquals("", set(id, was ? "on" : "off").summary(), "already so: nothing to undo");
		assertTrue(set(id, "maybe").report().contains("fits nothing"));
	}

	@Test void numbersChoicesAndTheUndoLeavesWhatThePlayerChangedSince() {
		GlassConfig.get().profitTracker = true;
		String items = id("Trackers & Planner", "Items listed");
		int was = GlassConfig.get().profitItems;
		int want = was == 9 ? 10 : 9;
		AiSettings.Done done = set(items, String.valueOf(want));
		assertEquals(want, GlassConfig.get().profitItems, done.report());
		GlassConfig.get().profitItems = 5; // the player's own hand
		done.undo().run();
		assertEquals(5, GlassConfig.get().profitItems);
		assertTrue(set(items, "99").report().contains("fits nothing"));
		String shows = id("Trackers & Planner", "Shows");
		set(shows, "all time");
		assertTrue(GlassConfig.get().trackerAllTime);
		set(shows, "Session");
		assertFalse(GlassConfig.get().trackerAllTime);
	}

	@Test void softCheatsPrivacyAccountsAndLinesToOthersAreNeverTheAis() {
		Map<String, Opt> all = AiSettings.ids();
		List<String> wrong = new ArrayList<>();
		for (Map.Entry<String, Opt> e : all.entrySet()) {
			Opt o = e.getValue();
			if (AiSettings.refusal(o) != null) continue;
			String page = o.owner().title;
			if (o.soft || page.equals("SkyGlass AI") || page.equals("Roles") || page.equals("Debug") || page.equals("About") || o.title.toLowerCase().contains("esp ")
					|| o.title.startsWith("Tell the party") || o.title.startsWith("Party mob") || o.title.startsWith("Rare catch: tell")) wrong.add(e.getKey());
		}
		assertEquals(List.of(), wrong);
		for (String[] never : new String[][]{{"SkyGlass AI", "Questions may go out"}, {"SkyGlass AI", "Send what SkyGlass knows"}, {"SkyGlass AI", "SkyGlass AI may work the mod"},
				{"General", "Streamer mode"}, {"About", "Update by itself"}, {"Roles", "Show me to other SkyGlass users"}}) {
			if (never[0].equals("About") && dev.skyglass.Edition.NAME.equals("Store")) continue; // the store edition has no updater
			String id = id(never[0], never[1]);
			AiSettings.Done done = set(id, "off");
			assertNull(done.undo(), id);
			assertTrue(done.report().contains("not changed") || done.report().contains("no such setting"), done.report());
		}
		for (Map.Entry<String, Opt> e : all.entrySet()) if (e.getValue().soft) {
			assertFalse(AiSettings.find(e.getValue().title).contains("\n" + e.getKey() + " |"), "a soft cheat is not even named: " + e.getKey());
			assertNull(AiSettings.target(e.getKey()));
		}
	}

	@Test void aPagesMainSwitchNeverBringsBackWhatTheAiMayNotTouch() {
		Opt master = null, soft = null, guarded = null;
		for (Opt o : AiSettings.ids().values()) {
			Page p = o.owner();
			if (p.master() != o) continue;
			for (Opt f : p.features()) {
				if (f.soft) soft = f;
				if (f.playersOwn) guarded = f;
			}
			if (soft != null || guarded != null) {
				master = o;
				break;
			}
		}
		assertNotNull(master, "a page with a main switch and a feature the AI may not touch");
		Opt hidden = soft != null ? soft : guarded;
		GlassConfig c = GlassConfig.get();
		// the player had it on when the page was switched off: the page remembers it
		Catalog.setArea(master.owner(), c, true);
		hidden.setOn.accept(c, true);
		Catalog.setArea(master.owner(), c, false);
		String id = null;
		for (Map.Entry<String, Opt> e : AiSettings.ids().entrySet()) if (e.getValue() == master) id = e.getKey();
		AiSettings.Done done = set(id, "on");
		assertTrue(master.on(), done.report());
		assertFalse(hidden.on(), "brought back by the main switch: " + hidden.title);
		done.undo().run();
		assertFalse(master.on());
		assertFalse(hidden.on());
	}

	@Test void atMostTwelveAtOnceAndNoMadeUpIds() {
		List<AiSettings.Wish> many = new ArrayList<>();
		for (int i = 0; i < 14; i++) many.add(new AiSettings.Wish("Nowhere / Nothing " + i, "on"));
		AiSettings.Done done = AiSettings.set(many);
		assertTrue(done.report().contains("Only 12 changes at once"));
		assertNull(done.undo());
		assertTrue(AiSettings.find("zzqqxx").startsWith("No setting fits"));
	}
}
