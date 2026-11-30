package dev.skyglass.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The projects of SkyGlass AI (folders for chats, 30.11.2026): names and which chat is in which, in {@code config/skyglass/ai/projects.json}.
 * A project can hold chats of all three mods, so the assignment lives here ({@code "skyforge/<id>" -> "Bingo"}), never in the other
 * mods' files. Pure Java (no Minecraft); the tests use a temporary file.
 */
public final class Projects {
	public static final int MAX_NAME = 32, MAX_PROJECTS = 40;
	private final Path file;
	private final List<String> names = new ArrayList<>();
	private final Map<String, String> of = new LinkedHashMap<>();

	public Projects(Path file) {
		this.file = file;
		try {
			if (Files.isRegularFile(file)) {
				JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
				if (o.get("projects") instanceof JsonArray a) for (JsonElement e : a) if (e.isJsonPrimitive()) add(e.getAsString());
				if (o.get("chats") instanceof JsonObject c) for (var e : c.entrySet()) if (e.getValue().isJsonPrimitive() && names.contains(e.getValue().getAsString())) of.put(e.getKey(), e.getValue().getAsString());
			}
		} catch (Exception ignored) {
			// unreadable: start empty (the file is written anew on the next change)
		}
	}

	/** The key of a chat: its mod and id. */
	public static String key(ChatLog c) {
		return c.mod() + "/" + c.id();
	}

	public List<String> names() {
		return List.copyOf(names);
	}

	/** The project of a chat, or "" for none. */
	public String of(ChatLog c) {
		return of.getOrDefault(key(c), "");
	}

	/** A new project (trimmed, unique, not empty); returns its name or null. */
	public String add(String name) {
		String n = name == null ? "" : name.replaceAll("\\s+", " ").strip();
		if (n.length() > MAX_NAME) n = n.substring(0, MAX_NAME).strip();
		if (n.isEmpty() || names.size() >= MAX_PROJECTS) return null;
		for (String x : names) if (x.equalsIgnoreCase(n)) return x;
		names.add(n);
		return n;
	}

	/** Puts a chat in a project ("" = out of every project). */
	public void put(ChatLog c, String project) {
		if (project == null || project.isEmpty() || !names.contains(project)) of.remove(key(c));
		else of.put(key(c), project);
	}

	/** Removes a project; its chats stay, outside any project. */
	public void remove(String project) {
		names.remove(project);
		of.values().removeIf(project::equals);
	}

	public void rename(String from, String to) {
		int i = names.indexOf(from);
		String n = to == null ? "" : to.replaceAll("\\s+", " ").strip();
		if (i < 0 || n.isEmpty() || n.length() > MAX_NAME || names.stream().anyMatch(x -> x.equalsIgnoreCase(n) && !x.equals(from))) return;
		names.set(i, n);
		of.replaceAll((k, v) -> v.equals(from) ? n : v);
	}

	/** A deleted chat leaves its project. */
	public void forget(ChatLog c) {
		of.remove(key(c));
	}

	public void save() throws java.io.IOException {
		JsonObject o = new JsonObject();
		JsonArray a = new JsonArray();
		names.forEach(a::add);
		o.add("projects", a);
		JsonObject c = new JsonObject();
		of.forEach(c::addProperty);
		o.add("chats", c);
		Files.createDirectories(file.getParent());
		Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.writeString(tmp, o.toString(), StandardCharsets.UTF_8);
		Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
	}
}
