package dev.skyglass.nav;

import dev.skyglass.ai.RouteText;
import dev.skyglass.ai.RouteText.Point;
import dev.skyglass.board.Island;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RouteImportTest {
	@Test void importsSkyblockerCoordinatesComponentsAndZone() {
		var added = RouteImport.read("""
				{"name":"Quartz","island":"foraging_1","ordered":true,"waypoints":[
				  {"pos":[4,71,-8],"name":{"text":"First"},"colorComponents":[0,1,0]},
				  {"pos":[9,72,-6],"name":"Second"}]}
				""", "Hub").getFirst();
		assertEquals(Island.PARK, RouteText.island(added.island()));
		assertEquals(List.of(new Point(4, 71, -8, "First", 0x00FF00), new Point(9, 72, -6, "Second", -1)), added.points());
	}

	@Test void decodesSkytilsCategoriesAndKeepsTheirIslands() throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var gzip = new GZIPOutputStream(bytes)) {
			gzip.write("""
					{"categories":[{"name":"A","island":"hub","waypoints":[{"name":"Well","x":1,"y":70,"z":2}]},
					  {"name":"B","island":"mining_3","waypoints":[{"name":"Gate","x":3,"y":70,"z":4}]}]}
					""".getBytes(StandardCharsets.UTF_8));
		}
		var groups = RouteImport.read("<Skytils-Waypoint-Data>(V1):" + Base64.getEncoder().encodeToString(bytes.toByteArray()), "");
		assertEquals(List.of("A", "B"), groups.stream().map(RouteLibrary.Saved::name).toList());
		assertEquals(Island.DWARVEN, RouteText.island(groups.getLast().island()));
	}

	@Test void skyglassExportCanBeReadAgainWithoutChangingOrderOrDefaultColors() {
		var original = new RouteLibrary.Saved("test", "Loop", "Hub", false, 5, -1,
				List.of(new Point(1, 70, 2, "2", -1), new Point(8, 70, 8, "1", 0x413812)));
		var copy = RouteImport.read(RouteLibrary.export(original), "").getFirst();
		assertEquals(original.points(), copy.points());
		assertEquals(original.color(), copy.color());
		assertEquals(original.radius(), copy.radius());
		assertFalse(copy.loop());
	}

	@Test void autoSkipContinuesAtThirteenAfterVisitingTwelve() {
		var points = java.util.stream.IntStream.rangeClosed(1, 13).mapToObj(i -> new Point(i * 12, 70, 0, "" + i, -1)).toList();
		var atTwelve = new Vec3(144.5, 70, 0.5);
		assertEquals(-1, RouteBrain.reached(points, 10, 9, 1, atTwelve, 3.2, false, false, i -> true));
		assertEquals(11, RouteBrain.reached(points, 10, 9, 1, atTwelve, 3.2, true, false, i -> true));
		assertEquals(-1, RouteBrain.reached(points, 12, 11, 1, atTwelve, 3.2, true, false, i -> true));
	}

	@Test void rejectsUnknownOrNonFiniteData() {
		assertThrows(IllegalArgumentException.class, () -> RouteImport.read("WP:unrecognized", ""));
		assertThrows(IllegalArgumentException.class, () -> RouteImport.read("{\"x\":\"NaN\",\"y\":71,\"z\":1}", ""));
		assertEquals("abc_42", RouteCatalog.shareId("https://waypointermod.com/r/abc_42?view=1"));
		assertNull(RouteCatalog.shareId("https://waypointermod.com.fake/r/abc_42"));
	}
}
