package dev.skyglass.skyfix;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.SkyRenderState;

/**
 * Skyboxify reads its own data from the sky render state while the sky is drawn. It writes that data
 * when Minecraft extracts the sky state - but Minecraft only extracts it while its sky renderer exists.
 * After a world or server change the sky renderer is built anew inside the sky pass, so in that one
 * frame the data is missing and Skyboxify crashes (NullPointerException in renderSkyboxes).
 * Here the missing data is filled in, the same way Skyboxify would, right before the sky pass.
 * Everything goes through reflection: without Skyboxify this does nothing.
 */
public final class SkyFix {
	private static boolean ready, off, told;
	private static Object key;
	private static Constructor<?> ctor;
	private static Method extract, getData, setData;

	private SkyFix() {}

	public static void ensure(SkyRenderState state) {
		if (off || state == null) return;
		try {
			if (!ready && !init(state)) return;
			if (getData.invoke(state, key) != null) return;
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) return;
			Object data = ctor.newInstance();
			extract.invoke(data, mc.level, mc.gameRenderer.mainCamera(), mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
			setData.invoke(state, key, data);
			if (!told) {
				told = true;
				System.out.println("[SkyGlass Sky Fix] filled in missing Skyboxify sky data (crash prevented)");
			}
		} catch (Throwable t) {
			off = true;
			System.err.println("[SkyGlass Sky Fix] disabled: " + t);
		}
	}

	private static boolean init(SkyRenderState state) throws Exception {
		Class<?> type;
		try {
			type = Class.forName("btw.lowercase.skyboxify.skybox.state.SkyboxRenderState", true, SkyFix.class.getClassLoader());
		} catch (ClassNotFoundException e) {
			off = true; // no Skyboxify: nothing to fix
			return false;
		}
		Field f = type.getField("STATE");
		key = f.get(null);
		ctor = type.getDeclaredConstructor();
		ctor.setAccessible(true);
		for (Method m : type.getMethods())
			if (m.getName().equals("extract") && m.getParameterCount() == 3) extract = m;
		for (Method m : state.getClass().getMethods()) {
			if (m.getName().equals("getData") && m.getParameterCount() == 1) getData = m;
			if (m.getName().equals("setData") && m.getParameterCount() == 2) setData = m;
		}
		if (extract == null || getData == null || setData == null) throw new NoSuchMethodException("Skyboxify/Fabric API changed");
		ready = true;
		return true;
	}
}
