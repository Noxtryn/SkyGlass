package dev.skyglass.party;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.skyglass.party.PartyList.Defs;
import dev.skyglass.party.PartyList.Need;
import dev.skyglass.party.PartyList.Party;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PartyListTest {
	private static final Defs DEFS = PartyList.defs(PartyList.data(PartySample.DEFS));
	private static final List<Party> PARTIES = PartyList.parties(PartyList.data(PartySample.PARTIES));

	private static Party of(String leader) {
		return PARTIES.stream().filter(p -> p.leader().equals(leader)).findFirst().orElseThrow();
	}

	private static List<String> said(List<Need> needs) {
		return needs.stream().map(n -> (n.have() > 0 ? "+" : n.have() < 0 ? "-" : "?") + n.text() + (n.yours().isEmpty() ? "" : " / " + n.yours())).toList();
	}

	private static List<String> strangers(String leader) {
		return said(PartyList.needs(DEFS, of(leader), null));
	}

	private static List<String> mine(String leader) {
		Party p = of(leader);
		return said(PartyList.needs(DEFS, p, PartyList.mine(PartyList.data(PartySample.ME), p)));
	}

	@Test
	void onlyPartiesOneCanJoinTheNewestFirst() {
		assertEquals(List.of("Fisher_One", "Example_Lead", "KuudraSample", "IronSample", "SafariSample", "SlayerSample"), PARTIES.stream().map(Party::leader).toList());
	}

	@Test
	void theLeaderStandsFirstAndTheNoteIsClean() {
		assertEquals(List.of("Example_Lead", "Second_Player"), of("Example_Lead").members().stream().map(PartyList.Member::name).toList());
		assertEquals("lava until 2am red next line", of("Fisher_One").note());
	}

	@Test
	void aPartKnowsTheRulesOfItsKind() {
		assertEquals("Fishing: Lava", DEFS.label(of("Fisher_One")));
		assertEquals("Diana", DEFS.label(of("Example_Lead")));
		assertEquals(List.of("sbLevel", "lavaCreatures", "trophy"), DEFS.of(of("Fisher_One")).rules().stream().map(PartyList.Rule::stat).toList());
		assertFalse(DEFS.kinds().get("fishing").part("spooky").open());
	}

	@Test
	void whatIsAskedForInAFewWords() {
		assertEquals(List.of("?Level 300", "?Kills 30k", "?Legendary Griffin", "?Looting 7 Blade"), strangers("Example_Lead"));
		assertEquals(List.of("?Ironman only", "?Level 150", "?Deific Spade + Fire Freeze Staff"), strangers("IronSample"));
		assertEquals(List.of("?Place: Crimson Isle", "?Level 200", "?Lava Sea Creatures 5,000", "?Trophy Hunter Silver"), strangers("Fisher_One"));
		assertEquals(List.of("?Power 1,500", "?Fiery Terror or Infernal Aurora"), strangers("KuudraSample"));
		assertEquals(List.of("?Tier 4", "?Boss Kills 100"), strangers("SlayerSample"));
	}

	@Test
	void whatYouHaveAndWhatYouLack() {
		// a rarity is meant exactly: SBO's own check says no to a Mythic Griffin where a Legendary one is asked for
		assertEquals(List.of("+Level 300", "+Kills 30k", "-Legendary Griffin / Mythic", "+Looting 7 Blade"), mine("Example_Lead"));
		assertEquals(List.of("-Ironman only", "+Level 150", "-Deific Spade + Fire Freeze Staff"), mine("IronSample"));
		assertEquals(List.of("?Place: Crimson Isle", "+Level 200", "-Lava Sea Creatures 5,000 / 800", "+Trophy Hunter Silver"), mine("Fisher_One"));
		assertEquals(List.of("+Power 1,500", "+Fiery Terror or Infernal Aurora"), mine("KuudraSample"));
		assertEquals(List.of("?Tier 4", "+Boss Kills 100"), mine("SlayerSample")); // the kills of the tier the party plays
	}

	@Test
	void theRolesStillOpen() {
		assertEquals(List.of("stunner", "dps"), of("KuudraSample").openRoles());
		assertEquals(List.of("icy"), of("SafariSample").openRoles());
		assertFalse(of("Example_Lead").wantsRoles());
	}

	@Test
	void anAnswerThatIsNoneIsNone() {
		assertNull(PartyList.data("<html>down</html>"));
		assertNull(PartyList.data("{\"success\":false,\"error\":{\"code\":\"NOPE\"}}"));
		assertNull(PartyList.data(""));
		assertTrue(PartyList.parties(JsonParser.parseString("{}").getAsJsonObject()).isEmpty());
		assertTrue(PartyList.defs(JsonParser.parseString("{\"categories\":7}").getAsJsonObject()).kinds().isEmpty());
	}

	@Test
	void aMemberInOneLine() {
		Party p = of("Example_Lead");
		assertEquals("Level 402  ·  Kills 61.2k  ·  Legendary Griffin", PartyList.about(DEFS, p, p.members().getFirst()));
	}

	@Test
	void theWhisperIsTheOneSbosLeadersRead() {
		UUID id = new UUID(1, 2);
		assertEquals("msg Example_Lead [SkyGlass] join party request - id:" + id, PartyBoard.words("Example_Lead", "", id));
		assertEquals("msg Example_Lead [SkyGlass] join party request - id:" + id + " role:crowd_control", PartyBoard.words("Example_Lead", "crowd_control", id));
		assertEquals("msg Example_Lead [SkyGlass] join party request - id:" + id, PartyBoard.words("Example_Lead", "no role; /p leave", id));
		assertTrue(PartyBoard.words("Sixteen_Letters_", "crowd_control", id).length() < 256);
	}

	@Test
	void onlyHypixelsOwnInviteCounts() {
		String line = "-----------------------------------------------------";
		assertEquals("Example_Lead", PartyBoard.inviter(line + "\n[MVP++] Example_Lead has invited you to join their party!\nYou have 60 seconds to accept. Click here to join!\n" + line));
		assertEquals("Example_Lead", PartyBoard.inviter("Example_Lead has invited you to join their party!"));
		assertNull(PartyBoard.inviter("[VIP] Joker: Example_Lead has invited you to join their party!"));
		assertNull(PartyBoard.inviter("Party > [VIP] Joker: [MVP] Example_Lead has invited you to join their party!"));
	}

	@Test
	void yourOwnWhisperWithoutItsNumber() {
		assertEquals("Asked Example_Lead for a place in the party", PartyBoard.rewrite("To [MVP+] Example_Lead: [SkyGlass] join party request - id:" + new UUID(1, 2)).getString());
		assertNull(PartyBoard.rewrite("To [MVP+] Example_Lead: hello"));
		assertNull(PartyBoard.rewrite("From [MVP+] Example_Lead: [SkyGlass] join party request - id:1"));
	}
}
