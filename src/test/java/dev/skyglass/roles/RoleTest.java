package dev.skyglass.roles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RoleTest {
	@Test
	void bothDaysAndHoursAreNeeded() {
		assertEquals(Role.NEW, Role.earned(0, 0, 0));
		assertEquals(Role.NEW, Role.earned(100, 4, 0));
		assertEquals(Role.NEW, Role.earned(2, 900, 0));
		assertEquals(Role.MEMBER, Role.earned(3, 5, 0));
		assertEquals(Role.ELITE, Role.earned(60, 200, 0));
		assertEquals(Role.MYTHIC, Role.earned(500, 5000, 0));
		assertEquals(Role.MEMBER, Role.earned(2, 3, 1), "an achievement point is a day and two hours");
	}

	@Test
	void progressIsTheSmallerShare() {
		assertEquals(0.5f, Role.progress(Role.NEW, 3, 2.5, 0), 0.001f);
		assertEquals(0f, Role.progress(Role.NEW, 0, 100, 0), 0.001f);
		assertEquals(1f, Role.progress(Role.MYTHIC, 1, 1, 0), 0.001f);
		assertEquals(1f, Role.progress(Role.FRIEND, 1, 1, 0), 0.001f);
		assertNull(Role.OWNER.next());
		assertEquals(Role.MEMBER, Role.NEW.next());
	}

	@Test
	void onlyFriendAndOwnerAreBoldAndGradientsBeginAtLegend() {
		for (Role r : Role.values()) {
			assertEquals(r == Role.FRIEND || r == Role.OWNER, r.bold, r.title);
			assertEquals(r.ordinal() >= Role.LEGEND.ordinal(), r.gradient(), r.title);
		}
		assertEquals(0xFF8A3D, Role.LEGEND.colorAt(0f, 0));
		assertEquals(0xFF4FA3, Role.LEGEND.colorAt(1f, 123456));
		assertEquals(0x9AA5B1, Role.NEW.colorAt(0.7f, 999));
	}

	@Test
	void rightsGrowWithTheRole() {
		assertFalse(Role.NEW.may(Role.Right.COLOR));
		assertTrue(Role.MEMBER.may(Role.Right.COLOR));
		assertFalse(Role.REGULAR.may(Role.Right.GRADIENT));
		assertTrue(Role.VETERAN.may(Role.Right.GRADIENT));
		assertFalse(Role.ELITE.may(Role.Right.SYMBOLS));
		assertTrue(Role.MYTHIC.may(Role.Right.TEXT));
		for (Role.Right r : Role.Right.values()) assertTrue(Role.FRIEND.may(r) && Role.OWNER.may(r));
		assertEquals(Role.FRIEND, Role.of("friend"));
		assertNull(Role.of("admin"));
	}

	@Test
	void theNameIsFoundBehindColourCodes() {
		assertEquals(6, Badges.find("[312] Steve: hi", "Steve")[1]);
		int[] f = Badges.find("§8[§b312§8] §b[MVP§c+§b] §bSteve§f: hi", "Steve");
		assertEquals("§bSteve§f: hi", "§8[§b312§8] §b[MVP§c+§b] §bSteve§f: hi".substring(f[0]));
		assertEquals(f[0] + 2, f[1]);
		f = Badges.find("§7§lSteve", "Steve"); // two codes in a row: both belong to the name
		assertEquals(0, f[0]);
		assertEquals(4, f[1]);
		assertNull(Badges.find("[312] Steve_2: hi", "Steve"), "a longer name is another player");
		assertNull(Badges.find("[312] xSteve: hi", "Steve"));
		assertEquals(11, Badges.find("Steven and Steve", "Steve")[1]);
		assertEquals("[312] Name", Badges.strip("§8[§b312§8] §bName"));
	}

	@Test
	void typingAndPastingIntoTheNameField() {
		NameStyle.Edit e = NameStyle.insert("Nissan", 6, " ● 200SX", 20, false);
		assertEquals("Nissan ● 200SX", e.text());
		assertEquals(14, e.caret());
		e = NameStyle.insert("ac", 1, "b", 20, false);
		assertEquals("abc", e.text());
		assertEquals(2, e.caret());
		assertEquals("★ New ★", NameStyle.insert("old text", 3, "§c★ [New]\n ★", 20, true).text(), "pasted over everything, cleaned");
		assertEquals("12345678901234567890", NameStyle.insert("1234567890", 10, "12345678901234567890", 20, false).text(), "only what still fits");
		assertEquals("full", NameStyle.insert("full", 2, "x", 4, false).text());
		assertEquals(" a ", NameStyle.filter(" a "), "spaces stay while typing");
		assertEquals("a", NameStyle.clean(" a ", 20), "and go when the look is used");
		assertEquals("ab", NameStyle.filter("a\u200B\u0007b"));
	}

	@Test
	void aStyleIsCleanedAndCutToTheRole() {
		NameStyle s = new NameStyle();
		s.text = "§c[MVP+] ​Cool\nName that is far too long to be shown";
		s.prefix = "★★★★★";
		s.colors = new java.util.ArrayList<>(List.of(0xFF0000, 0x00FF00, 0x0000FF, 0xFFFFFF, 0x123456));
		s.motion = 9;
		s.speed = Float.NaN;
		s.bold = true;
		NameStyle c = s.cleaned();
		assertFalse(c.text.contains("§") || c.text.contains("[") || c.text.contains("\n") || c.text.contains("​"));
		assertTrue(c.text.codePointCount(0, c.text.length()) <= NameStyle.MAX_TEXT);
		assertEquals("★★★", c.prefix);
		assertEquals(4, c.colors.size());
		assertEquals(NameStyle.STILL, c.motion);
		assertEquals(1f, c.speed);
		NameStyle member = s.allowed(Role.MEMBER);
		assertEquals(List.of(0xFF0000), member.colors);
		assertEquals("", member.prefix);
		assertEquals("", member.text);
		assertFalse(member.bold);
		assertTrue(s.allowed(Role.NEW).colors.isEmpty());
		assertEquals(2, s.allowed(Role.REGULAR).colors.size());
		assertTrue(s.allowed(Role.FRIEND).bold);
		assertEquals(0x9AA5B1, s.allowed(Role.NEW).colorAt(Role.NEW, 0.3f, 5));
		assertEquals(0xFF0000, member.colorAt(Role.MEMBER, 0.9f, 77));
	}

	@Test
	void chromaPreservesCustomTextWithoutAddingABadge() {
		var style = new NameStyle();
		style.prefix = "★";
		style.suffix = "!";
		style.text = "Sorrow";
		var entry = new RolesCloud.Entry(java.util.UUID.randomUUID(), "Steve", Role.OWNER, style);
		var cfg = dev.skyglass.config.GlassConfig.get();
		boolean previous = cfg.roleNames;
		try {
			cfg.roleNames = true;
			assertEquals("★ Sorrow !", Badges.styled(entry, "Steve", 0).getString());
			assertEquals("[287] ★ Sorrow !: hi", Badges.apply(net.minecraft.network.chat.Component.literal("[287] Steve: hi"), entry, 0).getString());
			assertNull(Badges.apply(net.minecraft.network.chat.Component.literal("[287] \uE000"), entry, 0));
			cfg.roleNames = false;
			assertEquals("Steve", Badges.styled(entry, "Steve", 0).getString());
		} finally {
			cfg.roleNames = previous;
		}
	}
}
