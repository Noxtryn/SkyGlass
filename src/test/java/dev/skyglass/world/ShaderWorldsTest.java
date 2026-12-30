package dev.skyglass.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** When the shader of which world is built ahead (world/ShaderWorlds): never while you look at the game. */
class ShaderWorldsTest {
	private static final String ISLAND = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";

	/** An Iris that only answers. */
	private static final class Fake implements ShaderWorlds.Shaders {
		Object pack = new Object();
		String here = ISLAND;
		Set<String> alike = Set.of();

		@Override
		public Object pack() {
			return pack;
		}

		@Override
		public String here() {
			return here;
		}

		@Override
		public boolean same(String a, String b) {
			return alike.contains(a) && alike.contains(b);
		}

		@Override
		public void build(String kind) {
			throw new AssertionError("only asked which one");
		}
	}

	private final Fake iris = new Fake();

	@BeforeEach
	void nothingFromTheTestBefore() throws ReflectiveOperationException {
		Fake none = new Fake();
		none.pack = null;
		for (int i = 0; i < ShaderWorlds.REST + 1; i++) assertNull(ShaderWorlds.next(none, false, false));
	}

	/** So many ticks in a row, and what is built in them. */
	private List<String> ticks(int count, boolean loading, boolean lookAway) throws ReflectiveOperationException {
		List<String> built = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			String kind = ShaderWorlds.next(iris, loading, lookAway);
			if (kind != null) built.add(kind);
		}
		return built;
	}

	@Test
	void whileTheGameLoadsTheOtherWorldsComeAtOnce() throws ReflectiveOperationException {
		assertEquals(List.of(NETHER, END), ticks(2, true, false));
		assertEquals(List.of(), ticks(500, true, true), "each one once");
	}

	@Test
	void neverWhileYouPlay() throws ReflectiveOperationException {
		assertEquals(List.of(), ticks(5000, false, false));
	}

	@Test
	void afterFiveSecondsOfLookingAway() throws ReflectiveOperationException {
		assertEquals(List.of(), ticks(ShaderWorlds.AWAY - 1, false, true));
		assertEquals(List.of(), ticks(1, false, false), "a look at the game starts it anew");
		assertEquals(List.of(), ticks(ShaderWorlds.AWAY - 1, false, true));
		assertEquals(List.of(NETHER), ticks(1, false, true));
		assertEquals(List.of(), ticks(ShaderWorlds.REST - 1, false, true), "the server gets its turn in between");
		assertEquals(List.of(END), ticks(1, false, true));
		assertEquals(List.of(), ticks(500, false, true));
	}

	@Test
	void whatIrisBuiltItselfIsNotBuiltAgain() throws ReflectiveOperationException {
		ticks(1, false, false);
		iris.here = NETHER; // a warp to the Crimson Isle
		ticks(1, false, false);
		assertEquals(List.of(END), ticks(500, false, true));
	}

	@Test
	void aChangedPackCountsAnew() throws ReflectiveOperationException {
		assertEquals(List.of(NETHER, END), ticks(2, true, false));
		iris.pack = new Object();
		assertEquals(List.of(), ticks(500, false, false), "while you try options nothing is built");
		assertEquals(List.of(NETHER, END), ticks(500, false, true));
		iris.pack = null; // shaders off
		assertEquals(List.of(), ticks(500, true, true));
	}

	@Test
	void theSameFilesNeedNoSecondTime() throws ReflectiveOperationException {
		iris.alike = Set.of(ISLAND, END);
		assertEquals(List.of(NETHER), ticks(500, false, true));
		iris.pack = new Object();
		iris.alike = Set.of(ISLAND, NETHER, END);
		assertEquals(List.of(), ticks(500, true, true));
	}
}
