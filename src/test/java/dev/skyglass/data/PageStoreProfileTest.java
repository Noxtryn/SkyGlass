package dev.skyglass.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 5.2: one page cache per SkyBlock profile - Hypixel's "Profile ID:" line names the profile. */
class PageStoreProfileTest {
	@Test void theProfileLine() {
		assertEquals("1b2c3d4e5f60718293a4b5c6d7e8f901", PageStore.profileId("Profile ID: 1b2c3d4e-5f60-7182-93a4-b5c6d7e8f901"));
		assertEquals("1b2c3d4e5f60718293a4b5c6d7e8f901", PageStore.profileId("Profile ID: 1B2C3D4E5F60718293A4B5C6D7E8F901"));
		assertNull(PageStore.profileId("Welcome to Hypixel SkyBlock!"));
		assertNull(PageStore.profileId("[MVP+] Someone: Profile ID: abc"));
	}

	@Test void oneKeyPerAccountAndProfile() {
		UUID acc = UUID.fromString("77d30e0b-6d26-4198-9a23-dd6a9980002b");
		assertEquals("77d30e0b6d2641989a23dd6a9980002b/1b2c", PageStore.key(acc, "1b2c"));
	}
}
