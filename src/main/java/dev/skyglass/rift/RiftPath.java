package dev.skyglass.rift;

import dev.skyglass.nav.Navigator;
import dev.skyglass.world.Soft;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Manual, single-destination routing. Never replace another guide and never stop somebody else's route. */
public final class RiftPath {
	private RiftPath() {}
	private static Navigator.Target owned;
	private static String mode = "";
	private static boolean allowed() { return Soft.on() && !Soft.sightOnly() && RiftRun.here(); }

	static boolean active(String id) { return owned != null && Navigator.target() == owned && mode.equals(id) && allowed(); }
	public static void stop() {
		if (owned != null && Navigator.target() == owned) Navigator.stop();
		owned = null;
		mode = "";
	}
	public static String start(String key) {
		if (key.equals("stop")) { stop(); return "Rift route stopped."; }
		if (!allowed()) return "Rift routes require Rift ESP outside streamer mode.";
		if (Navigator.target() != null && Navigator.target() != owned) return "Finish or stop the active guide first.";
		Vec3 pos = RiftMarks.destination(key);
		if (pos == null) return "No active " + key + " target nearby. Check its helper and held tool.";
		stop();
		mode = key;
		owned = new Navigator.Target("Rift · " + key, pos, 0x65F4D5, 2.0, false);
		Navigator.go(owned);
		Navigator.plain(owned);
		Navigator.walk(owned);
		return "Walking route to " + key + " · /sg rift path stop";
	}

	static void update() {
		if (owned == null) return;
		var mc = Minecraft.getInstance();
		if (!allowed() || mc.player == null || Navigator.target() != owned
				|| !RiftMarks.available(mode, owned.pos())) { stop(); return; }
		if (!dev.skyglass.config.GlassConfig.get().riftParticles) return;
		var me = mc.player.position();
		long now = System.currentTimeMillis();
		double offset = RiftLight.phase(now) * 4;
		var a = Navigator.preview(owned, me, offset);
		var b = Navigator.preview(owned, me, offset + .65);
		if (a != null && b != null && a.distanceToSqr(b) > .01)
			RiftLight.trail(a.add(0, .08, 0), b.add(0, .08, 0), 0x72FFE1, false, now);
	}
	public static String status() {
		if (owned == null || Navigator.target() != owned || !allowed()) return "";
		var mc = Minecraft.getInstance();
		if (mc.player == null) return "";
		return mode + " · " + Math.round(mc.player.position().distanceTo(owned.pos())) + "m"
				+ (Navigator.failed(owned) ? " · blocked" : "");
	}
}
