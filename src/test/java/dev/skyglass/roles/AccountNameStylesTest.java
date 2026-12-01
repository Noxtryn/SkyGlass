package dev.skyglass.roles;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AccountNameStylesTest {
	private static final UUID FIRST = UUID.fromString("11111111-1111-4111-8111-111111111111");
	private static final UUID SECOND = UUID.fromString("22222222-2222-4222-8222-222222222222");

	@TempDir Path directory;

	@Test void separateClientsInOneInstanceKeepBothAccountsAndPendingEdits() {
		AccountNameStyles firstClient = new AccountNameStyles(directory);
		AccountNameStyles secondClient = new AccountNameStyles(directory);
		firstClient.edit(FIRST, style("First"));
		assertTrue(secondClient.style(SECOND).isDefault());
		secondClient.edit(SECOND, style("Second"));
		firstClient.edit(FIRST, style("First edited"));

		AccountNameStyles reopened = new AccountNameStyles(directory);
		assertEquals("First edited", reopened.style(FIRST).text);
		assertEquals("Second", reopened.style(SECOND).text);
		assertTrue(reopened.saved(FIRST).pending());
		assertTrue(reopened.saved(SECOND).pending());
	}

	@Test void cloudRestoreAndAnOldAcknowledgementCannotReplaceAnEdit() {
		AccountNameStyles store = new AccountNameStyles(directory);
		store.restore(FIRST, style("From cloud"));
		assertEquals("From cloud", store.style(FIRST).text);
		assertFalse(store.saved(FIRST).pending());
		assertTrue(store.style(SECOND).isDefault());
		store.edit(FIRST, style("First edit"));
		AccountNameStyles.Saved sent = store.saved(FIRST);
		store.edit(FIRST, style("Second edit"));
		store.restore(FIRST, style("From cloud"));
		store.acknowledge(FIRST, sent);
		assertEquals("Second edit", store.style(FIRST).text);
		assertTrue(store.saved(FIRST).pending());
		store.acknowledge(FIRST, store.saved(FIRST));

		AccountNameStyles reopened = new AccountNameStyles(directory);
		assertEquals("Second edit", reopened.style(FIRST).text);
		assertFalse(reopened.saved(FIRST).pending());
	}

	private static NameStyle style(String text) {
		NameStyle style = new NameStyle();
		style.text = text;
		return style;
	}
}
