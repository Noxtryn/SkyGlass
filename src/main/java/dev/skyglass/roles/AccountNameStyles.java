package dev.skyglass.roles;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import dev.skyglass.SkyGlass;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Chroma styles belong to the Minecraft account, independently of the active SkyGlass profile. Access on the client thread. */
final class AccountNameStyles {
	record Saved(NameStyle style, boolean pending) {
	}

	private static final Gson GSON = new Gson();
	private final Path directory;
	private final Map<UUID, Optional<Saved>> accounts = new HashMap<>();

	AccountNameStyles(Path directory) {
		this.directory = directory;
	}

	Saved saved(UUID account) {
		if (account == null) return null;
		return accounts.computeIfAbsent(account, this::read).orElse(null);
	}

	NameStyle style(UUID account) {
		Saved value = saved(account);
		return value == null ? new NameStyle() : value.style();
	}

	void edit(UUID account, NameStyle style) {
		if (account != null) save(account, new Saved(style, true));
	}

	void restore(UUID account, NameStyle fromServer) {
		if (account != null && fromServer != null && saved(account) == null)
			save(account, new Saved(fromServer.cleaned(), false));
	}

	void acknowledge(UUID account, Saved sent) {
		if (sent != null && saved(account) == sent) save(account, new Saved(sent.style(), false));
	}

	private Path file(UUID account) {
		return directory.resolve(account + ".json");
	}

	private Optional<Saved> read(UUID account) {
		Path file = file(account);
		if (!Files.isRegularFile(file)) return Optional.empty();
		try {
			Saved value = GSON.fromJson(Files.readString(file), Saved.class);
			if (value != null && value.style() != null) return Optional.of(new Saved(value.style().cleaned(), value.pending()));
		} catch (IOException | JsonParseException e) {
			SkyGlass.LOGGER.warn("Could not read the account's Chroma style", e);
		}
		return Optional.empty();
	}

	private void save(UUID account, Saved value) {
		accounts.put(account, Optional.of(value));
		Path temp = null;
		try {
			Files.createDirectories(directory);
			temp = Files.createTempFile(directory, "chroma-", ".tmp");
			Files.writeString(temp, GSON.toJson(new Saved(value.style().cleaned(), value.pending())));
			try {
				Files.move(temp, file(account), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, file(account), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			SkyGlass.LOGGER.warn("Could not save the account's Chroma style", e);
		} finally {
			if (temp != null) {
				try {
					Files.deleteIfExists(temp);
				} catch (IOException e) {
					SkyGlass.LOGGER.warn("Could not remove a temporary Chroma file", e);
				}
			}
		}
	}
}
