package com.liveon;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PetMilestoneTest
{
	@Test
	public void keepsMilestoneThatAlreadyHasNumber()
	{
		assertEquals("6,637 kills from Shellbane Gryphon",
			ClanMessagesPlugin.petMilestoneWithCount("6,637 kills from Shellbane Gryphon.", 6637));
	}

	@Test
	public void addsRecentBossCountWhenBroadcastLostIt()
	{
		assertEquals("6,637 kills from Shellbane Gryphon",
			ClanMessagesPlugin.petMilestoneWithCount("kills from Shellbane Gryphon.", 6637));
		assertEquals("1,204 completions from the Great Olm",
			ClanMessagesPlugin.petMilestoneWithCount("completions from the Great Olm", 1204));
	}

	@Test
	public void leavesMilestoneAloneWithoutRecentCount()
	{
		assertEquals("kills from Mad Angel", ClanMessagesPlugin.petMilestoneWithCount("kills from Mad Angel", null));
		assertNull(ClanMessagesPlugin.petMilestoneWithCount(null, 10));
	}

	@Test
	public void keepsNumberHiddenInsideTag()
	{
		String raw = "C ass has a funny feeling like they're being followed: Gull at <num=6,637> kills from Shellbane Gryphon.";
		assertEquals("C ass has a funny feeling like they're being followed: Gull at 6,637 kills from Shellbane Gryphon.",
			ClanMessagesPlugin.petBroadcastText(raw, null));
	}

	@Test
	public void keepsNumberInsideIndexedParameterTag()
	{
		String raw = "Your Duke Sucellus kill count is: <int_0=401>.";
		assertEquals("Your Duke Sucellus kill count is: 401.", ClanMessagesPlugin.petBroadcastText(raw, null));
		assertEquals(Integer.valueOf(401),
			ClanMessagesPlugin.parseLootCountMessage(ClanMessagesPlugin.petBroadcastText(raw, null)).getValue());
	}

	@Test
	public void parsesTheCurrentClanPetBroadcast()
	{
		// Raw text as the game delivers it today: a name parameter tag, a pronoun switch tag and "killcount".
		String raw = "<int_p1=0>Teixo has a funny feeling like <switch,int_p1,he,she,they> would have been followed: "
			+ "Pet Smoke Devil at 3,254 killcount from Thermonuclear smoke devil.";
		String text = ClanMessagesPlugin.petBroadcastText(raw, null);
		java.util.regex.Matcher matcher = ClanMessagesPlugin.PET_CLAN_PATTERN.matcher(text);
		org.junit.Assert.assertTrue(text, matcher.find());
		assertEquals("Teixo", matcher.group("user").trim());
		assertEquals("Pet Smoke Devil", matcher.group("pet"));
		assertEquals("3,254 killcount from Thermonuclear smoke devil.", matcher.group("milestone"));
		assertEquals("3,254 killcount from Thermonuclear smoke devil",
			ClanMessagesPlugin.petMilestoneWithCount(matcher.group("milestone"), 99));
	}

	@Test
	public void resolvesKillCountDefinedInParameterTag()
	{
		String raw = "<int_p1=0>Policial Gay has a funny feeling like <switch,int_p1,he's,she's,they're> being followed: "
			+ "<int_0=85>Baby Mole at <int_0:spacer> killcount from Giant Mole.";
		String text = ClanMessagesPlugin.petBroadcastText(raw, null);
		java.util.regex.Matcher matcher = ClanMessagesPlugin.PET_CLAN_PATTERN.matcher(text);
		org.junit.Assert.assertTrue(text, matcher.find());
		assertEquals("Baby Mole", matcher.group("pet"));
		assertEquals("85 killcount from Giant Mole.", matcher.group("milestone"));
	}

	@Test
	public void colourTagsStillRemoved()
	{
		String raw = "X has a funny feeling like he's being followed: Baron at <col=ff0000>9,543</col> kills from Duke Sucellus.";
		assertEquals("X has a funny feeling like he's being followed: Baron at 9,543 kills from Duke Sucellus.",
			ClanMessagesPlugin.petBroadcastText(raw, null));
	}
}
