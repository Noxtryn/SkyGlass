package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyglass.board.Island;
import dev.skyglass.config.GlassConfig;
import dev.skyglass.look.Easel;
import dev.skyglass.nav.Navigator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the big map used as by a hand - clicked, dragged, zoomed, searched, filtered -, without the game. */
class MapScreenTest {
	private static final int W = 640, H = 360;
	private Easel e;
	private MapScreen s;
	private Integer key;
	private int effects;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@BeforeEach
	void open() throws Exception {
		key = GlassConfig.get().keybinds.remove(MapScreen.KEY);
		effects = GlassConfig.get().effects;
		GlassConfig.get().effects = 0; // everything is where it goes to at once
		e = Easel.of(W, H);
		e.mouse(1, 1);
		e.blind = true;
		Easel.SENT.clear();
		MapStage.blank = true;
		on(Island.HUB, -20, 70, -60);
	}

	@AfterEach
	void leave() throws Exception {
		MapStage.blank = false;
		MapStage.leave();
		Easel.leave();
		GlassConfig.get().effects = effects;
		if (key != null) GlassConfig.get().keybinds.put(MapScreen.KEY, key);
	}

	private void on(Island is, double x, double y, double z) throws Exception {
		s = MapStage.big(is, x, y, z, 120, W, H, true);
		Minecraft.getInstance().gui.setScreen(s);
		MapStage.frame(s, e);
	}

	private boolean open(MapScreen m) {
		return Minecraft.getInstance().gui.screen() == m;
	}

	/** The middle of a button, a filter or a row, as it was drawn last. */
	private int[] at(int kind, int index) {
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
			int hit = s.hits.find(x, y);
			if (hit >= 0 && s.hits.kind(hit) == kind && s.hits.index(hit) == index) return new int[] {s.hits.x(hit) + s.hits.w(hit) / 2, s.hits.y(hit) + s.hits.h(hit) / 2};
		}
		throw new AssertionError("no such place: " + kind + " " + index);
	}

	private void click(int[] at, int button) {
		MapStage.drag(s, at[0], at[1], at[0], at[1], button);
		MapStage.frame(s, e);
	}

	private void press(int kind, int index) {
		click(at(kind, index), 0);
	}

	/** Brings a spot of the island into the middle of the map, close enough to click on one thing alone; where that thing is now. */
	private int[] close(Island is, String name) throws Exception {
		MapData.Mark m = MapStage.mark(MapHere.map(is, Minecraft.getInstance().player.position()), name);
		s.view.to(m.x(), m.z(), 4);
		MapStage.frame(s, e);
		return MapStage.spot(s, is, name);
	}

	@Test
	void aClickOnSomethingIsTheWayThere() throws Exception {
		int[] on = close(Island.HUB, "Banker");
		MapData.Mark banker = MapStage.mark(MapHere.map(Island.HUB, Vec3.ZERO), "Banker");
		click(on, 0);
		assertFalse(open(s), "the way is in the world: the map closes");
		assertNotNull(Navigator.target(), "and somebody leads you");
		assertEquals("Banker", Navigator.target().name());
		assertEquals(0, Navigator.goal().distanceTo(new Vec3(banker.x(), banker.y(), banker.z())), 4, "to the Banker");

		// opened once more: where you are going is on it, and Stop ends it
		on(Island.HUB, -20, 70, -60);
		assertNull(Navigator.target(), "the stage begins anew");
		MapHere.go(banker);
		MapStage.frame(s = again(), e);
		assertNotNull(Navigator.target());
		press(MapScreen.H_STOP, 0);
		assertNull(Navigator.target());
		assertTrue(open(s), "the map stays");
	}

	private MapScreen again() {
		MapScreen m = MapStage.again(s);
		Minecraft.getInstance().gui.setScreen(m);
		return m;
	}

	@Test
	void draggingMovesTheMapAndStartsNothing() throws Exception {
		int[] on = close(Island.HUB, "Banker");
		double x = s.view.x, z = s.view.z, per = s.view.per;
		MapStage.drag(s, on[0], on[1], on[0] - 50, on[1] + 20, 0);
		assertEquals(x + 50 * per, s.view.x, 1e-6, "what was under the hand is still under it");
		assertEquals(z - 20 * per, s.view.z, 1e-6);
		assertNull(Navigator.target(), "that was no click on the Banker");
		assertTrue(open(s));
		MapStage.drag(s, on[0], on[1] + 2, on[0], on[1] + 2, 1);
		assertTrue(open(s) && Easel.SENT.isEmpty(), "a right-click on an NPC does nothing");
	}

	@Test
	void aRightClickOnAWarpSendsItsCommandOnce() throws Exception {
		click(close(Island.HUB, "Castle"), 1);
		assertEquals(List.of("warp castle"), Easel.SENT);
		assertFalse(open(s));
		assertNull(Navigator.target());
	}

	@Test
	void theWheelBringsItCloserWhereTheMouseIs() {
		double was = s.view.per, pixel = dev.skyglass.gui.Glass.hp();
		s.view.to(-20, -60, 2);
		MapStage.frame(s, e);
		double wx = s.view.wx(200 - s.w / 2.0), wz = s.view.wz(90 - s.h / 2.0);
		for (int i = 0, n = 4; i < 3; i++) {
			s.mouseScrolled(s.x + 200, s.y + 90, 0, 1);
			MapStage.frame(s, e);
			n = (int) Math.ceil(n * 1.3);
			assertEquals(n, 1 / (s.view.per * pixel), 1e-6, "so many of the screen's pixels are a block");
			assertEquals(200 - s.w / 2.0, s.view.px(wx), 2 * pixel, "what the mouse is on stays there");
			assertEquals(90 - s.h / 2.0, s.view.py(wz), 2 * pixel);
		}
		double per = s.view.per;
		press(MapScreen.H_CLOSER, 0);
		assertTrue(s.view.per < per);
		for (int i = 0; i < 12; i++) press(MapScreen.H_FARTHER, 0);
		assertTrue(s.view.per >= was, "and back to all of it");
		press(MapScreen.H_ME, 0);
		assertEquals(0.5, s.view.per, 1e-6, "a block is two GUI pixels");
		assertEquals(-20, s.view.x, s.view.per * pixel);
		assertEquals(-60, s.view.z, s.view.per * pixel);
	}

	@Test
	void theSearchFindsMarksAndGoes() {
		MapStage.type(s, "ba");
		MapStage.frame(s, e);
		assertEquals("ba", s.query);
		assertTrue(s.found.size() > 5 && s.found.getFirst().name().startsWith("Ba"), s.found.toString());
		assertTrue(s.elsewhere > 0, "and there are bankers on other islands");
		MapStage.key(s, InputConstants.KEY_DOWN);
		MapStage.key(s, InputConstants.KEY_DOWN);
		assertEquals(2, s.marked);
		MapStage.key(s, InputConstants.KEY_UP);
		assertEquals(1, s.marked);
		MapData.Mark to = s.found.get(1);
		MapStage.key(s, InputConstants.KEY_BACKSPACE);
		assertEquals("b", s.query);
		assertEquals(0, s.marked, "another word, another list");
		MapStage.type(s, "a");
		MapStage.key(s, InputConstants.KEY_DOWN);
		MapStage.key(s, InputConstants.KEY_RETURN);
		assertFalse(open(s));
		assertEquals(to.name(), Navigator.target().name());
	}

	@Test
	void aClickInTheListGoesThereToo() {
		MapStage.type(s, "wizard");
		MapStage.frame(s, e);
		MapData.Mark first = s.found.getFirst();
		press(MapScreen.H_FOUND, 0);
		assertFalse(open(s));
		assertEquals(first.name(), Navigator.target().name());
	}

	@Test
	void otherIslandsAreInTheListOfAllNpcs() {
		MapStage.type(s, "rhys");
		MapStage.frame(s, e);
		assertEquals(0, s.found.size(), "not on this one");
		assertTrue(s.elsewhere > 0);
		press(MapScreen.H_ELSEWHERE, 0);
		assertInstanceOf(dev.skyglass.nav.NpcScreen.class, Minecraft.getInstance().gui.screen());
	}

	@Test
	void escapeLeavesTheSearchThenTheMap() {
		MapStage.type(s, "ba");
		MapStage.key(s, InputConstants.KEY_ESCAPE);
		assertTrue(open(s) && s.query.isEmpty());
		MapStage.key(s, InputConstants.KEY_ESCAPE);
		assertFalse(open(s));
	}

	/** The key that opens it closes it - but not while it is still held from opening, and while one types it is a letter. */
	@Test
	void itsKeyClosesItAgain() {
		var keys = GlassConfig.get().keybinds;
		keys.put(MapScreen.KEY, 77); // M, as the settings number it in every version of the game
		try {
			MapStage.key(s, InputConstants.KEY_M);
			assertTrue(open(s), "still held");
			s.charTyped(new net.minecraft.client.input.CharacterEvent('m'));
			assertEquals("", s.query, "and that is no letter for the search");
			MapStage.type(s, "le"); // it was let go
			MapStage.key(s, InputConstants.KEY_M);
			assertTrue(open(s), "a letter");
			MapStage.type(s, "m");
			assertEquals("lem", s.query);
			MapStage.key(s, InputConstants.KEY_ESCAPE);
			MapStage.key(s, InputConstants.KEY_M);
			assertFalse(open(s));
		} finally {
			keys.remove(MapScreen.KEY);
		}
	}

	@Test
	void whatIsSwitchedOffIsNotThere() throws Exception {
		int[] on = close(Island.HUB, "Banker");
		press(MapScreen.H_KIND, 0);
		press(MapScreen.H_KIND, 2); // the bank he stands in is a place
		try {
			click(on, 0);
			assertTrue(open(s), "nobody there to click on");
			assertNull(Navigator.target());
			MapStage.type(s, "banker");
			MapStage.key(s, InputConstants.KEY_RETURN);
			assertEquals("Banker", Navigator.target().name(), "the search finds everything");
		} finally {
			s = again();
			MapStage.frame(s, e);
			press(MapScreen.H_KIND, 0);
			press(MapScreen.H_KIND, 2);
		}
	}

	@Test
	void theFloors() throws Exception {
		assertNull(s.eye, "in the Village: from above");
		int[] slider = at(MapScreen.H_FLOOR, 0);
		int top = -1, low = -1;
		for (int y = 0; y < H; y++) {
			int hit = s.hits.find(slider[0], y);
			if (hit < 0 || s.hits.kind(hit) != MapScreen.H_FLOOR) continue;
			if (top < 0) top = y;
			low = y;
		}
		MapData hub = MapHere.map(Island.HUB, Vec3.ZERO);
		MapStage.drag(s, slider[0], slider[1], slider[0], low, 0);
		assertEquals(hub.low, s.eye.y(), 0.51, "all the way down");
		assertFalse(s.eye.cave(), "everything at that height");
		MapStage.drag(s, slider[0], low, slider[0], top - 40, 0);
		assertNull(s.eye, "and at its upper end from above again");
		boolean mine = false;
		for (int y = top; y <= low; y++) {
			MapStage.drag(s, slider[0], y, slider[0], y, 0);
			assertTrue(s.eye == null || s.eye.y() > hub.low - 1 && s.eye.y() < hub.high + 1);
			if (s.eye != null && s.eye.y() == 70) mine = true;
		}
		assertTrue(mine, "it stays at your own height");
		press(MapScreen.H_ME, 0);
		assertNull(s.eye, "back to you, and to what is over you: the sky");
		assertNull(Navigator.target());
	}

	/** Where somebody stands who is in the middle of a cave. */
	private static double[] cave() {
		var land = BlockLand.of(Island.DEEP_CAVERNS);
		float[] w = MapData.of(Island.DEEP_CAVERNS, false).ways;
		for (int i = 0; i < w.length; i += 6) if (BlockGround.eye(land::get, w[i], w[i + 1], w[i + 2], null) != null) return new double[] {w[i], w[i + 1], w[i + 2]};
		throw new AssertionError("no cave");
	}

	/** In a cave the map begins with that cave - also when the blocks around you come only after it was opened. */
	@Test
	void itBeginsWithYourCave() throws Exception {
		double[] in = cave();
		on(Island.DEEP_CAVERNS, in[0], in[1], in[2]);
		assertTrue(s.eye.cave() && Math.abs(s.eye.y() - in[1]) < 1e-3, "yours: " + s.eye);
		int[] slider = at(MapScreen.H_FLOOR, 0);
		MapStage.drag(s, slider[0], slider[1], slider[0], 0, 0);
		assertNull(s.eye, "but one may look from above");
		press(MapScreen.H_ME, 0);
		assertTrue(s.eye.cave());

		s = MapStage.big(Island.DEEP_CAVERNS, in[0], in[1], in[2], 0, W, H, false);
		BlockWorld.show(Island.DEEP_CAVERNS, java.util.Map.of());
		MapStage.frame(s, e);
		assertNull(s.eye, "nobody knows yet");
		BlockWorld.show(Island.DEEP_CAVERNS, BlockLand.of(Island.DEEP_CAVERNS));
		Thread.sleep(260);
		MapStage.frame(s, e);
		assertTrue(s.eye.cave(), "now it is known");
	}

	/** The ground is one picture of the whole island: painted for another height and when more was seen, never while one only moves. */
	@Test
	void theGroundIsPaintedOnlyWhenItHasToBe() throws Exception {
		s = MapStage.big(Island.HUB, -20, 70, -60, 120, W, H, true);
		List<MapGround.Piece> painted = new java.util.ArrayList<>();
		MapPicture.Brush all = MapPicture.brush;
		MapPicture.brush = (to, d, p, l) -> {
			if (to == MapScreen.GROUND) painted.add(p);
			all.paint(to, d, p, l);
		};
		for (int i = 0; i < 5; i++) MapStage.frame(s, e);
		assertEquals(1, painted.size());
		MapGround.Piece p = painted.getFirst();
		MapData hub = MapHere.map(Island.HUB, Vec3.ZERO);
		assertTrue(p.x() < hub.west && p.z() < hub.north && p.u(hub.east) < 1 && p.v(hub.south) < 1, "all of the island is on it");
		for (int i = 0; i < 4; i++) press(MapScreen.H_CLOSER, 0);
		MapStage.drag(s, 300, 200, 200, 100, 0);
		MapStage.frame(s, e);
		assertEquals(1, painted.size(), "closer and elsewhere: the same picture");

		int[] slider = at(MapScreen.H_FLOOR, 0);
		var left = new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
		s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(slider[0], slider[1], left), false);
		MapStage.frame(s, e);
		s.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(slider[0], slider[1] + 9, left), 0, 9);
		for (int i = 0; i < 3; i++) MapStage.frame(s, e);
		assertEquals(3, painted.size(), "one for each height");
		assertTrue(painted.get(1).eye().y() > painted.get(2).eye().y() && painted.get(2).eye().equals(s.eye));

		BlockWorld.show(Island.HUB, BlockLand.of(Island.HUB));
		MapStage.frame(s, e);
		assertEquals(3, painted.size(), "something new was seen: that has a moment's time");
		Thread.sleep(720);
		for (int i = 0; i < 3; i++) MapStage.frame(s, e);
		assertEquals(4, painted.size(), "and then it is there");
	}

	/** Your own island: nobody knows what stands on it, but its blocks are there. */
	@Test
	void yourOwnIsland() throws Exception {
		on(Island.PRIVATE, 7, 100, 7);
		assertEquals(7, s.view.x, 60, "around you");
		MapStage.type(s, "ba");
		MapStage.frame(s, e);
		assertTrue(s.found.isEmpty() && s.elsewhere > 0);
		int[] me = {s.x + s.w / 2, s.y + s.h / 2};
		MapStage.drag(s, me[0], me[1], me[0] - 40, me[1], 0);
		assertNull(Navigator.target());
		assertTrue(open(s));
	}

	/** Without a map (a dungeon) the window says so, and nothing one does there goes wrong. */
	@Test
	void whereThereIsNoMap() throws Exception {
		on(Island.CATACOMBS, 0, 100, 0);
		MapStage.type(s, "ba");
		MapStage.key(s, InputConstants.KEY_RETURN);
		MapStage.drag(s, 300, 200, 200, 100, 0);
		MapStage.drag(s, 300, 200, 300, 200, 1);
		s.mouseScrolled(300, 200, 0, 1);
		MapStage.frame(s, e);
		assertNull(Navigator.target());
		assertTrue(open(s));
		MapStage.key(s, InputConstants.KEY_ESCAPE);
		if (open(s)) MapStage.key(s, InputConstants.KEY_ESCAPE);
		assertFalse(open(s));
	}

	/** You warp while it is open: it shows the new island, all of it. */
	@Test
	void anotherIsland() throws Exception {
		close(Island.HUB, "Banker");
		MapStage.type(s, "ba");
		MapStage.game(Island.CRIMSON, -360, 80, -430, 0);
		Thread.sleep(260);
		MapStage.frame(s, e);
		MapStage.frame(s, e);
		assertEquals(2, s.view.per, 1e-9, "a block is a pixel");
		assertEquals(-360, s.view.x, 60);
		assertNull(s.eye);
		MapData crimson = MapHere.map(Island.CRIMSON, Vec3.ZERO);
		for (MapData.Mark m : s.found) assertTrue(crimson.marks.contains(m) || crimson.places.contains(m) || m.kind() == MapData.OWN, m + " is here");
		assertSame(s, Minecraft.getInstance().gui.screen());
	}
}
