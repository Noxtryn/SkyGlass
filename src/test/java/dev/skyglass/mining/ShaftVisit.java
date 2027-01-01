package dev.skyglass.mining;

import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.nav.Navigator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** A mineshaft made up for the tests: who is in it, what the tab list and the scoreboard say. */
public final class ShaftVisit {
	public Vec3 me;
	private Vec3 door;
	private final Map<Integer, ShaftGuide.Corpse> corpses = new HashMap<>();
	private final Map<Integer, Vec3> mobs = new HashMap<>();

	public void enter(String code, int openable, Vec3 at, String... open) throws Exception {
		me = door = at;
		put(ShaftType.class, "current", code);
		put(ShaftType.class, "openable", openable);
		put(ShaftType.class, "titled", true);
		put(ShaftRun.class, "open", new HashSet<>(Set.of(open)));
	}

	public void corpse(int id, String kind, double x, double y, double z) {
		corpses.put(id, new ShaftGuide.Corpse(kind, new Vec3(x, y, z), 0x3F6BFF, ShaftPlan.key(kind)));
	}

	public void mob(int id, double x, double y, double z) {
		mobs.put(id, new Vec3(x, y, z));
	}

	/** One look around, as four times a second in the game; you have been here for a while. */
	public void look() throws Exception {
		ShaftGuide.tick(me, corpses, mobs, door);
		put(ShaftGuide.class, "since", 0L);
		ShaftGuide.tick(me, corpses, mobs, door);
	}

	/** You opened the corpse or killed the mobs you were led to. */
	public void finish(Navigator.Target at) throws Exception {
		if (at.name().startsWith("Mobs")) mobs.values().removeIf(v -> v.distanceTo(at.pos()) < 8);
		corpses.values().removeIf(c -> c.pos().equals(at.pos()));
		if (corpses.isEmpty()) put(ShaftRun.class, "open", new HashSet<String>());
	}

	public double far(Point p) {
		return me.distanceTo(new Vec3(p.x(), p.y(), p.z()));
	}

	public void cold(int cold) throws Exception {
		put(ColdMeter.class, "cold", cold);
	}

	public void leave() throws Exception {
		ShaftGuide.off();
		cold(0);
		put(ShaftType.class, "current", "");
		put(ShaftType.class, "titled", false);
		put(ShaftType.class, "openable", -1);
		put(ShaftRun.class, "open", null);
	}

	private static void put(Class<?> c, String field, Object v) throws Exception {
		var f = c.getDeclaredField(field);
		f.setAccessible(true);
		f.set(null, v);
	}
}
