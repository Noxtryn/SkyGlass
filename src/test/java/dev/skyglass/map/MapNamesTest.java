package dev.skyglass.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyglass.board.Island;
import dev.skyglass.map.MapData.Mark;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 24.12.2026: the names on the big map - none over another, the important ones first, and none jumps about while the map is moved. */
class MapNamesTest {
	private static final MapNames.Size SIZE = new MapNames.Size() {
		@Override
		public double half(Mark m) {
			return m.name().length() * (m.kind() == MapData.AREA ? 2.8 : 2.2);
		}

		@Override
		public double tall(Mark m) {
			return m.kind() == MapData.AREA ? 3.8 : 3;
		}

		@Override
		public double off(Mark m, int side) {
			return m.kind() == MapData.AREA ? 0 : side * 7;
		}
	};

	private static List<Mark> all(MapData d) {
		List<Mark> out = new ArrayList<>(d.marks);
		out.addAll(d.places);
		return out;
	}

	private static void apart(Map<Mark, Integer> names, MapView v, String what) {
		List<Mark> l = List.copyOf(names.keySet());
		for (int i = 0; i < l.size(); i++) for (int k = 0; k < i; k++) {
			Mark a = l.get(i), b = l.get(k);
			double dx = Math.abs(v.px(a.x()) - v.px(b.x())), dy = Math.abs(v.py(a.z()) + SIZE.off(a, names.get(a)) - v.py(b.z()) - SIZE.off(b, names.get(b)));
			assertTrue(dx >= SIZE.half(a) + SIZE.half(b) || dy >= SIZE.tall(a) + SIZE.tall(b), what + ": " + a.name() + " over " + b.name());
		}
	}

	@Test
	void noNameLiesOverAnother() {
		for (Island is : MapDataTest.ISLANDS) for (double[] room : new double[][] {{884, 468}, {395, 176}}) {
			MapData d = MapData.of(is, false);
			Mark in = all(d).stream().min(java.util.Comparator.comparingDouble(m -> Math.hypot(m.x() - (d.west + d.east) / 2, m.z() - (d.north + d.south) / 2))).orElseThrow();
			MapView v = new MapView(d, in.x(), in.z());
			v.room(room[0], room[1], 2);
			Map<Mark, Integer> names = Map.of();
			for (int i = 0; i < 12; i++) {
				names = MapNames.pick(all(d), names, v, room[0], room[1], SIZE);
				assertTrue(!names.isEmpty() && names.size() <= 90, is + ": " + names.size());
				apart(names, v, is + " " + i);
				v.zoom(1.3, 0, 0);
				v.step(1);
			}
		}
	}

	/** From afar the areas and the warps, closer the places, closest the NPCs. */
	@Test
	void theCloserTheMore() {
		MapData d = MapData.of(Island.HUB, false);
		MapView v = new MapView(d, 0, 0);
		v.room(884, 468, 2);
		Map<Mark, Integer> far = MapNames.pick(all(d), Map.of(), v, 884, 468, SIZE);
		assertTrue(far.keySet().stream().allMatch(m -> m.kind() == MapData.AREA || m.kind() == MapData.WARP), far.toString());
		assertTrue(far.keySet().stream().filter(m -> m.kind() == MapData.AREA).count() > 5);
		v.to(-20, -60, 3);
		v.step(1);
		Map<Mark, Integer> near = MapNames.pick(all(d), Map.of(), v, 884, 468, SIZE);
		for (int kind : new int[] {MapData.NPC, MapData.PLACE}) assertTrue(near.keySet().stream().anyMatch(m -> m.kind() == kind), "kind " + kind);
	}

	@Test
	void whereYouAreGoingAlwaysHasItsName() {
		MapData d = MapData.of(Island.HUB, false);
		MapView v = new MapView(d, 0, 0);
		v.room(395, 176, 2);
		for (Mark at : d.marks) {
			List<Mark> from = all(d);
			Mark goal = new Mark(MapData.GOAL, "Where you are going", at.x(), at.y(), at.z()), own = new Mark(MapData.OWN, "My spot", at.x() + 1, at.y(), at.z());
			from.add(own);
			from.add(goal);
			Map<Mark, Integer> names = MapNames.pick(from, Map.of(), v, 395, 176, SIZE);
			assertTrue(names.containsKey(goal) && names.containsKey(own), at.name() + ": the one above, the other one below");
			assertEquals(-names.get(goal), names.get(own));
		}
	}

	@Test
	void noNameJumpsWhileTheMapIsMoved() {
		MapData d = MapData.of(Island.HUB, false);
		MapView v = new MapView(d, 0, 0);
		v.room(884, 468, 2);
		v.to(-20, -60, 3);
		v.step(1);
		Map<Mark, Integer> names = MapNames.pick(all(d), Map.of(), v, 884, 468, SIZE);
		int gone = 0, turned = 0, steps = 0;
		for (int i = 0; i < 120; i++) {
			v.drag(2, 1);
			Map<Mark, Integer> now = MapNames.pick(all(d), names, v, 884, 468, SIZE);
			for (Map.Entry<Mark, Integer> e : names.entrySet()) {
				double x = Math.abs(v.px(e.getKey().x())), y = Math.abs(v.py(e.getKey().z()));
				if (x > 442 || y > 234) continue; // out of the window
				steps++;
				if (!now.containsKey(e.getKey())) gone++;
				else if (!now.get(e.getKey()).equals(e.getValue())) turned++;
			}
			names = now;
		}
		assertTrue(gone + turned < steps / 200, gone + " gone, " + turned + " turned of " + steps);
	}
}
