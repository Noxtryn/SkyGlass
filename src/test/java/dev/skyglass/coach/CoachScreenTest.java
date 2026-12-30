package dev.skyglass.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.look.Easel;
import dev.skyglass.map.MapStage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the coach's window is used as a player uses it - clicks, the search, the way back, numbers typed in. Nothing of it reaches the game or a file. */
class CoachScreenTest {
	private static final int W = 640, H = 360;
	private final Easel e = Easel.of(W, H);
	private CoachScreen s;

	@BeforeAll
	static void boot() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		// the items' own data, which the game binds when it joins a world: without it no item can be made
		var all = net.minecraft.data.registries.VanillaRegistries.createLookup(); // #mc26.2
		//#mc26.3 var all = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
		for (var p : net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(all)) p.apply();
	}

	private void open(String page, int who) {
		s = (CoachScreen) CoachStage.screen(page, who, W, H);
		s.tick();
		frame();
	}

	private void frame() {
		e.blind = true;
		s.extractRenderState(e, e.mouseX(), e.mouseY(), 0); // #mc<26.4
		//#mc26.4 s.extractRenderState(e);
	}

	private void click(int hit) {
		var left = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
		s.mouseClicked(new MouseButtonEvent(s.pen.hits.x(hit) + s.pen.hits.w(hit) / 2.0, s.pen.hits.y(hit) + s.pen.hits.h(hit) / 2.0, left), false);
		frame();
	}

	/** The first place of this kind (see CoachScreen#mouseClicked), -1: none. */
	private int hit(int kind) {
		for (int i = 0; i < hits(); i++) if (s.pen.hits.kind(i) == kind) return i;
		return -1;
	}

	private int hits() {
		int n = 0;
		while (n < 4000 && s.pen.hits.w(n) > 0) n++; // the arrays are longer than what is in them, and what was never used is 0 wide
		return n;
	}

	private void esc() {
		MapStage.key(s, InputConstants.KEY_ESCAPE);
		frame();
	}

	@Test
	void typingSearchesAndEscLeadsBack() {
		open("goals", 0);
		MapStage.type(s, "scatha");
		frame();
		assertEquals("find", s.page);
		assertEquals("scatha", s.query());
		CoachPages.Page found = CoachPages.make(s, "find");
		assertTrue(found.left().size() + found.right().size() > 4, "something about the Scatha");
		for (int i = 0; i < 6; i++) MapStage.key(s, InputConstants.KEY_BACKSPACE);
		frame();
		assertEquals("goals", s.page, "the last letter gone: where you were");
		MapStage.key(s, InputConstants.KEY_BACKSPACE);
		assertEquals("goals", s.page, "one more changes nothing");
		MapStage.type(s, "drill");
		esc();
		assertEquals("goals", s.page);
		assertEquals("", s.query());
	}

	@Test
	void theWayBackIsTheWayYouCame() {
		open("home", 0);
		for (String p : List.of("area:mining", "goal:hotm-7", "guide:hotm")) s.open(p);
		frame();
		List<String> back = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			esc();
			back.add(s.page);
		}
		assertEquals(List.of("goal:hotm-7", "area:mining", "home"), back);
		s.open("guides");
		s.open("guide:pets");
		s.open("gear"); // a main page: nothing lies before it
		assertEquals("gear", s.page);
	}

	@Test
	void aNumberCanBeTypedIn() {
		open("area:pets", 0);
		assertFalse(s.facts.knows("petscore")); // nothing has shown it yet
		s.edit("petscore");
		MapStage.type(s, "3x1");
		assertEquals("31", s.edited());
		MapStage.key(s, InputConstants.KEY_RETURN);
		frame();
		assertEquals(31, s.facts.num("petscore"));
		assertTrue(s.facts.typed.contains("petscore"));
		assertEquals("area:pets", s.page);
		s.edit("petscore");
		MapStage.type(s, "7");
		esc();
		assertEquals(31, CoachStore.profile(s.facts.profile).nums.get("petscore").n, "Esc leaves it as it was");
		s.edit("petscore");
		MapStage.key(s, InputConstants.KEY_RETURN);
		assertFalse(CoachStore.profile(s.facts.profile).nums.containsKey("petscore"), "Enter in the empty field takes your own number away");
	}

	@Test
	void notNowPutsAStepOutOfSightAndUndoBringsItBack() {
		open("home", 0);
		CoachPlan.Advice first = s.plan.get(0);
		s.later(first);
		frame();
		assertTrue(s.plan.stream().noneMatch(a -> a.id().equals(first.id())));
		click(hit(6));
		assertTrue(s.plan.stream().anyMatch(a -> a.id().equals(first.id())));
		// done, and taken back
		CoachPlan.Advice own = s.plan.stream().filter(a -> a.tick() != null && !a.id().startsWith("goal:")).findFirst().orElseThrow();
		s.tick(own.tick(), true, "Done");
		frame();
		assertTrue(s.plan.stream().noneMatch(a -> a.id().equals(own.id())));
		click(hit(6));
		assertTrue(s.plan.stream().anyMatch(a -> a.id().equals(own.id())));
	}

	@Test
	void aGoalYouFollowComesToTheFront() {
		open("goals", 0);
		s.follow("juju");
		frame();
		assertTrue(s.plan.get(0).id().startsWith("goal:juju:"), s.plan.get(0).toString());
		s.follow("juju");
		frame();
		assertTrue(s.plan.stream().noneMatch(a -> a.id().startsWith("goal:juju:")));
	}

	/** A page that stays the same is laid out once, not with every frame. */
	@Test
	void nothingIsWorkedOutTwice() {
		open("home", 1);
		int before = s.stamp;
		for (int i = 0; i < 50; i++) frame();
		assertEquals(before, s.stamp);
		s.fold(s.plan.get(5).id());
		assertNotEquals(before, s.stamp);
	}

	/** Every place that can be clicked is clicked once, on every kind of page: nothing breaks, and a page is open afterwards. */
	@Test
	void everythingCanBeClicked() {
		int all = 0;
		for (String page : List.of("home", "home@300", "steps", "level", "goals", "goal:aotv", "goal:terminator", "gear", "guides", "guide:pets", "area:slayer", "area:economy@200", "find:drill")) {
			for (int who : new int[] {0, 3}) {
				open(page, who);
				int n = hits();
				assertTrue(n > 6, page + " has " + n + " places");
				for (int i = 0; i < n; i++) {
					if (i > 0) open(page, who);
					if (s.pen.hits.kind(i) == 3) continue; // SkyGlass AI is a window of its own
					click(i);
					assertTrue(CoachPages.exists(s.data, s.page), page + ": " + s.page);
					all++;
				}
			}
		}
		assertTrue(all > 400, all + " clicks");
	}

	/** What goes to the AI's field: the page, numbers and no name. */
	@Test
	void theQuestionForTheAiNamesNobody() {
		open("goal:aotv", 0);
		for (String p : List.of("home", "goal:aotv", "guide:pets", "area:mining", "level", "gear", "goals", "find")) {
			String q = CoachQuestion.about(p, s.facts, s.data);
			assertFalse(q.contains("Kiwi"), q);
			assertTrue(q.length() > 20 && q.length() <= dev.skyglass.ai.ChatRequest.MAX_USER, q);
		}
		assertTrue(CoachQuestion.about("goal:aotv", s.facts, s.data).contains("Etherwarp Conduit"));
	}
}
