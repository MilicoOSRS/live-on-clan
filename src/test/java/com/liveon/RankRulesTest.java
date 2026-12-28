package com.liveon;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class RankRulesTest
{
	/** Everything a Coronel needs. */
	static RankRules colonel()
	{
		RankRules rules = new RankRules();
		rules.tiers = CombatAchievementTiers.read(varbit -> 0);
		rules.bankKnown = true;
		rules.ehb = 700;
		rules.totalLevel = 2376;
		rules.questPoints = 357;
		rules.questCape = rules.fireCape = rules.infernalCape = rules.quiver = rules.diaryCape = rules.maxCape = true;
		rules.combatPoints = 2800;
		rules.easy = rules.medium = rules.hard = rules.elite = rules.master = rules.grandmaster = true;
		rules.clanDiary = 82;
		rules.logged = 1175;
		rules.logSlots = 1738;
		rules.pets = 16;
		rules.petSlots = 72;
		return rules;
	}

	@Test
	public void generalNeedsColonelAndOneOfTheThree()
	{
		assertEquals("Coronel", colonel().best());
		RankRules diary = colonel();
		diary.clanDiary = 100;
		assertEquals("General", diary.best());
		RankRules log = colonel();
		log.logged = 1549;
		assertEquals("Coronel", log.best());
		log.logged = 1550;
		assertEquals("General", log.best());
		RankRules pets = colonel();
		pets.pets = 72;
		assertEquals("General", pets.best());
		pets.grandmaster = false;
		pets.combatPoints = 2000;
		assertEquals("Major", pets.best());
	}

	@Test
	public void unknownNeverCountsAsReached()
	{
		RankRules rules = colonel();
		rules.clanDiary = rules.logged = rules.pets = -1;
		rules.logSlots = rules.petSlots = 0;
		assertEquals("Coronel", rules.best());
		rules.logged = rules.pets = 0;
		assertEquals("Coronel", rules.best());
		assertArrayEquals(new int[]{3, 4}, RankRules.progress(rules.requirements("General")));
	}

	@Test
	public void gildedFollowsTheSizeOfTheLog()
	{
		assertEquals(1550, RankRules.gildedSlots(1738));
		assertEquals(1525, RankRules.gildedSlots(1700));
		assertEquals(0, RankRules.gildedSlots(-1));
	}

	@Test
	public void onlyWorldsOfTheSameAccountCount()
	{
		for (net.runelite.api.WorldType type : new net.runelite.api.WorldType[]{net.runelite.api.WorldType.SEASONAL,
			net.runelite.api.WorldType.DEADMAN, net.runelite.api.WorldType.BETA_WORLD, net.runelite.api.WorldType.TOURNAMENT_WORLD})
			assertTrue(type.name(), ClanMessagesPlugin.hasOwnProgress(java.util.EnumSet.of(net.runelite.api.WorldType.MEMBERS, type)));
		assertFalse(ClanMessagesPlugin.hasOwnProgress(java.util.EnumSet.of(net.runelite.api.WorldType.MEMBERS,
			net.runelite.api.WorldType.PVP, net.runelite.api.WorldType.HIGH_RISK, net.runelite.api.WorldType.SKILL_TOTAL)));
	}

	@Test
	public void lowerRanks()
	{
		RankRules rules = new RankRules();
		rules.tiers = CombatAchievementTiers.read(varbit -> 0);
		rules.questPoints = 302;
		rules.combatPoints = 180;
		rules.easy = rules.medium = true;
		assertEquals("without the bank the cape is unknown", "", rules.best());
		rules.fireCape = true;
		assertEquals("Sargento", rules.best());
		rules.questPoints = 260;
		assertEquals("Aluno", rules.best());
		rules.questPoints = 200;
		assertEquals("Cabo", rules.best());
		rules.questPoints = 199;
		assertEquals("", rules.best());
	}

	@Test
	public void everyRankHasItsPlace()
	{
		assertEquals(0, RankRules.index("Helper"));
		assertEquals(8, RankRules.index("Major"));
		assertEquals(10, RankRules.index("General"));
		assertEquals(-1, RankRules.index("MVP Drops"));
		assertEquals(-1, RankRules.index(null));
		assertEquals("Cabo", RankView.nextRank("Recruta", ""));
		assertEquals("Cadete", RankView.nextRank("Soldado", "Sargento"));
		assertEquals("Sargento", RankView.nextRank("Aluno", "Cabo"));
		assertEquals("General", RankView.nextRank("Coronel", "Major"));
		assertEquals("", RankView.nextRank("Coronel", "General"));
		assertEquals("", RankView.nextRank("MVP Drops", "Major"));
	}

	@Test
	public void staffDetailsFitTheServerLimit()
	{
		List<String> details = colonel().details();
		assertTrue(details.contains("✕ Diary Live On: 82%"));
		assertTrue(details.contains("✕ Gilded log: 1175/1550"));
		assertTrue(details.contains("✕ All pets: 16/72"));
		assertTrue(details.size() + 2 <= 15);
	}
}
