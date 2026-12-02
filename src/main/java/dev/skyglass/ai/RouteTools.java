package dev.skyglass.ai;

import dev.skyglass.nav.Route;
import dev.skyglass.nav.RouteImport;
import dev.skyglass.nav.RouteLibrary;
import dev.skyglass.nav.RouteLibrary.Saved;
import dev.skyglass.nav.Waypoints;
import java.util.ArrayList;
import java.util.List;

final class RouteTools {
	static final String NAME = "waypoint_routes";
	private record Edit(Saved before, Saved after, String summary) { }
	private static Edit pending, applied;
	private RouteTools() { }

	static void begin() { pending = null; }
	static String ask(ChatRequest.Call call) {
		try {
			String operation = call.arg("operation"), id = call.arg("id"), name = call.arg("name"), island = call.arg("island");
			Saved route = RouteLibrary.lookup(id);
			return switch (operation) {
				case "list" -> RouteLibrary.all().stream().limit(65)
						.map(r -> r.id() + " | " + r.name() + " | " + r.island() + " | " + r.points().size() + " points")
						.reduce("Saved waypoint library", (a, b) -> a + "\n" + b);
				case "read" -> route == null ? "Route ID not found." : preview(route, call.arg("offset"));
				case "status" -> Route.status();
				case "create", "replace", "append", "delete" -> propose(operation, route, name, island, call.arg("data"));
				default -> "Use list, read, status, create, replace, append or delete.";
			};
		} catch (IllegalArgumentException | IllegalStateException e) {
			return e.getMessage();
		}
	}

	private static String preview(Saved route, String offset) {
		int start = offset.matches("\\d{1,4}") ? Math.min(Integer.parseInt(offset), route.points().size()) : 0;
		int end = Math.min(start + 35, route.points().size());
		return "Points " + start + "–" + end + " of " + route.points().size() + " (offset is zero-based)\n"
				+ RouteLibrary.export(route.withPoints(route.points().subList(start, end)));
	}

	private static String propose(String operation, Saved before, String name, String island, String data) {
		if (!operation.equals("create") && before == null) return "Route ID not found. List the library first.";
		if (operation.equals("delete")) {
			pending = new Edit(before, null, "Delete “" + before.name() + "”.");
		} else {
			String zone = island.isBlank() ? before == null ? Waypoints.island() : before.island() : island;
			List<Saved> imported = RouteImport.read(data, zone);
			if (imported.size() != 1) return "This action needs one route. Pick a single route group.";
			Saved incoming = imported.getFirst();
			String title = name.isBlank() ? before == null ? incoming.name() : before.name() : name;
			List<RouteText.Point> points = incoming.points();
			if (operation.equals("append")) {
				points = new ArrayList<>(before.points());
				points.addAll(incoming.points());
			}
			if (points.size() > RouteText.MAX_POINTS) return "The route exceeds " + RouteText.MAX_POINTS + " points.";
			Saved after = before == null
					? new Saved(incoming.id(), title, incoming.island(), incoming.loop(), incoming.radius(), incoming.color(), points)
					: new Saved(before.id(), title, zone, before.loop(), before.radius(), before.color(), points);
			pending = new Edit(before, after, (before == null ? "Create" : "Update") + " “" + after.name() + "” (" + points.size() + " points).");
		}
		return "Proposal ready for the player's Apply button. " + pending.summary();
	}

	static String summary() { return pending == null ? "" : pending.summary(); }
	static boolean waiting(ClientTools.Proposal p) { return pending != null && pending.summary().equals(p.text()); }
	static String apply(ClientTools.Proposal proposal) {
		if (!waiting(proposal)) return null;
		Edit edit = pending;
		if (!matches(edit.before(), edit.after())) return null;
		try {
			if (edit.after() == null) RouteLibrary.remove(edit.before().id());
			else RouteLibrary.put(edit.after());
			applied = edit;
			pending = null;
			return "Waypoint library updated.";
		} catch (IllegalStateException e) { return null; }
	}

	static String undo(ClientTools.Proposal proposal) {
		Edit edit = applied;
		if (edit == null || !edit.summary().equals(proposal.text()) || !matches(edit.after(), edit.before())) return null;
		try {
			if (edit.before() == null) RouteLibrary.remove(edit.after().id());
			else RouteLibrary.put(edit.before());
			applied = null;
			return "Waypoint library change undone.";
		} catch (IllegalStateException e) { return null; }
	}

	private static boolean matches(Saved expected, Saved alternative) {
		String id = expected == null ? alternative.id() : expected.id();
		return java.util.Objects.equals(RouteLibrary.lookup(id), expected);
	}
}
