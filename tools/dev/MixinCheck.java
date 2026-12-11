import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.impl.launch.knot.Knot;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;

/**
 * Do all mixins of the mods in a folder apply - beside each other, without starting the game? (8.12.2026, tools/dev/mixin_check.py runs it.)
 * Fabric's loader reads the mods as in a real start and then every class of the game that one of them changes is loaded, not initialised: the changes are made, or
 * it says which one does not fit and whose it is. Minecraft's own main method is never called: no window, no sign-in, no network.
 * Arguments: the folder for what the mods write (an empty one).
 */
public final class MixinCheck {
	private MixinCheck() {
	}

	private static Object field(Object o, String name) throws ReflectiveOperationException {
		var f = o.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(o);
	}

	public static void main(String[] args) throws Exception {
		ClassLoader cl = new Knot(EnvType.CLIENT).init(new String[] {"--gameDir", args[0], "--accessToken", "0", "--version", "check"});
		Thread.currentThread().setContextClassLoader(cl);
		try {
			Class.forName("net.minecraft.SharedConstants", false, cl); // the first class of the game: now the mixin lists are read
		} catch (Throwable ignored) { // changed by a mixin that does not fit: it comes again below
		}
		Map<String, List<String>> targets = new LinkedHashMap<>();
		Object processor = field(MixinEnvironment.getCurrentEnvironment().getActiveTransformer(), "processor");
		int configs = 0;
		for (Object c : (List<?>) field(processor, "configs")) {
			configs++;
			for (String t : ((IMixinConfig) c).getTargets()) targets.computeIfAbsent(t.replace('/', '.'), k -> new ArrayList<>()).add(((IMixinConfig) c).getName());
		}
		int ok = 0;
		List<String> failed = new ArrayList<>(), absent = new ArrayList<>();
		for (String t : new TreeSet<>(targets.keySet())) {
			try {
				Class.forName(t, false, cl);
				ok++;
			} catch (ClassNotFoundException e) {
				absent.add(t + "  (" + String.join(", ", targets.get(t)) + ")"); // a class of a mod that is not there: its mixin rests
			} catch (Throwable e) {
				StringBuilder why = new StringBuilder();
				for (Throwable x = e; x != null && x != x.getCause(); x = x.getCause()) why.append("\n      ").append(x.getClass().getSimpleName()).append(": ").append(String.valueOf(x.getMessage()).lines().findFirst().orElse(""));
				failed.add(t + "  (" + String.join(", ", targets.get(t)) + ")" + why);
			}
		}
		System.out.println("\n=== MIXIN CHECK: " + FabricLoader.getInstance().getAllMods().size() + " mods, " + configs + " mixin lists, " + ok + " of " + targets.size() + " classes changed, " + absent.size() + " not there, "
				+ failed.size() + " FAILED");
		for (String s : failed) System.out.println("  FAILED " + s);
		for (String s : absent) System.out.println("  absent " + s);
		System.out.flush();
		Runtime.getRuntime().halt(failed.isEmpty() ? 0 : 1); // whatever a mod has started meanwhile
	}
}
