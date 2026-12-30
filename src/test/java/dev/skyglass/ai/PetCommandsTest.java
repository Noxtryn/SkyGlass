package dev.skyglass.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AI 8: the Agent Pet runs only commands from its list, one per sentence; questions stay questions. */
class PetCommandsTest {
	private static String cmd(String s) {
		PetCommands.Command c = PetCommands.parse(s);
		return c == null ? null : c.command() != null ? "/" + c.command() : "window:" + c.local();
	}

	@Test
	void storageAndBackpacks() {
		assertEquals("/ec 2", cmd("öffne storage page 2"));
		assertEquals("/ec 2", cmd("Öffne die Storage Seite 2!"));
		assertEquals("/ec 5", cmd("open ender chest 5"));
		assertEquals("/ec 3", cmd("ec 3"));
		assertEquals("/bp 4", cmd("öffne meinen rucksack 4"));
		assertEquals("/bp 12", cmd("open backpack #12"));
		assertNull(cmd("öffne storage page 12"), "only pages 1-9");
		assertEquals("/storage", cmd("öffne storage"));
	}

	@Test
	void menusAndWarps() {
		assertEquals("/pets", cmd("zeig mir meine pets"));
		assertEquals("/wardrobe", cmd("open wardrobe please"));
		assertEquals("/hotm", cmd("öffne heart of the mountain"));
		assertEquals("/warp hub", cmd("bring mich zum hub"));
		assertEquals("/warp dungeon_hub", cmd("warp dungeons"));
		assertEquals("/warp home", cmd("teleportiere mich nach hause".replace("hause", "zuhause")));
		assertEquals("/warp garden", cmd("go to the garden"));
		assertEquals("/warp mines", cmd("geh zu den dwarven mines".replace("den ", "")));
	}

	@Test
	void skyGlassWindows() {
		assertEquals("window:settings", cmd("öffne die einstellungen"));
		assertEquals("window:planner", cmd("open my todos"));
		assertEquals("window:coach", cmd("öffne den coach"));
		assertEquals("window:coach", cmd("open the guides"));
		assertEquals("window:skyforge", cmd("öffne skyforge"));
	}

	@Test
	void onlyLinesForThePet() {
		assertEquals("öffne storage page 2", AgentPet.forPet("hey Glassy öffne storage page 2", "Glassy"));
		assertEquals("open ec 2", AgentPet.forPet("Hey glassy, open ec 2", "Glassy"));
		assertEquals("was ist das?", AgentPet.forPet("glassy: was ist das?", "Glassy"));
		assertEquals("", AgentPet.forPet("hey glassy!", "Glassy"));
		assertNull(AgentPet.forPet("hey glassyboy what", "Glassy"), "the whole name only");
		assertNull(AgentPet.forPet("hey guys glassy is cool", "Glassy"));
		assertNull(AgentPet.forPet("I like glassy", "Glassy"));
		assertNull(AgentPet.forPet("hey glassy", ""));
	}

	@Test
	void questionsStayQuestions() {
		assertNull(cmd("wie bekomme ich ein luminous fever"));
		assertNull(cmd("what should I do in the garden"));
		assertNull(cmd("garden"), "a place alone is no warp");
		assertNull(cmd("open the door to the dungeon and fight"));
		assertNull(cmd("warp somewhere nice"));
		assertNull(cmd(""));
		assertNull(cmd("open ec 2 and ec 3"), "one command per sentence");
	}
}
