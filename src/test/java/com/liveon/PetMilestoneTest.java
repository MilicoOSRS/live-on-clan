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
	public void colourTagsStillRemoved()
	{
		String raw = "X has a funny feeling like he's being followed: Baron at <col=ff0000>9,543</col> kills from Duke Sucellus.";
		assertEquals("X has a funny feeling like he's being followed: Baron at 9,543 kills from Duke Sucellus.",
			ClanMessagesPlugin.petBroadcastText(raw, null));
	}
}
