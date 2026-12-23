package dev.skyglass.roles;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.Screen;

/** The roles window for the look test, with made-up people and nobody asked on the net. */
public final class RolesStage {
	private RolesStage() {
	}

	private static void set(Class<?> of, Object on, String name, Object value) throws ReflectiveOperationException {
		var f = of.getDeclaredField(name);
		f.setAccessible(true);
		f.set(on, value);
	}

	/** {@code what}: 0 the active ones, 1 one version chosen and the menu open, 2 giving a role, 3 your own role, 4 the same with the service's faster numbers. */
	public static Screen screen(int what, int w, int h) throws ReflectiveOperationException {
		long now = System.currentTimeMillis();
		set(Minecraft.class, Minecraft.getInstance(), "user", new User("Maple", new UUID(1, 2), "", java.util.Optional.empty(), java.util.Optional.empty()));
		set(dev.skyglass.ai.AiCloud.class, null, "url", "no-address"); // never asked: nobody is signed in while the window is made
		set(RolesCloud.class, null, "token", null);
		set(RolesCloud.class, null, "owner", true);
		RolesScreen s = new RolesScreen(null, what >= 3 ? RolesScreen.ROLE : RolesScreen.USERS);
		set(RolesCloud.class, null, "token", "made-up");
		if (what >= 3) {
			set(RolesCloud.class, null, "first", now - RolesSample.D);
			set(RolesCloud.class, null, "play", 1_500_000L);
			set(RolesCloud.class, null, "visits", what == 4 ? 2 : 0);
			if (what == 4) Role.tell(java.util.Map.of(Role.MEMBER, new Role.Needs(0, 1, 3)));
		} else {
			List<RolesCloud.Listed> all = RolesSample.all(now, true);
			set(RolesScreen.class, s, "pending", (CompletableFuture<?>) null);
			set(RolesScreen.class, s, "usersError", "");
			set(RolesScreen.class, s, "users", all);
			if (what == 1) set(RolesScreen.class, s, "version", "6.4");
			set(RolesScreen.class, s, "seen", Crowd.of(all, Crowd.Part.ACTIVE, what == 1 ? "6.4" : "", now));
			set(RolesScreen.class, s, "menu", what == 1 ? 2 : what == 2 ? 1 : 0);
			if (what == 2) set(RolesScreen.class, s, "menuFor", all.get(2));
			set(RolesScreen.class, s, "menuX", what == 1 ? w / 2 + 164 : w / 2 - 40);
			set(RolesScreen.class, s, "menuY", what == 1 ? h / 2 - 104 : h / 2);
		}
		s.width = w;
		s.height = h;
		return s;
	}

	public static void clear() throws ReflectiveOperationException {
		Role.tell(java.util.Map.of());
		set(RolesCloud.class, null, "token", null);
		set(RolesCloud.class, null, "owner", false);
		set(RolesCloud.class, null, "first", 0L);
		set(RolesCloud.class, null, "play", 0L);
		set(RolesCloud.class, null, "visits", 0);
		set(dev.skyglass.ai.AiCloud.class, null, "url", null);
	}
}
