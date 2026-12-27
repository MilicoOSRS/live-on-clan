package com.liveon;

import org.junit.Test;
import static org.junit.Assert.*;

public class RankEhbTest
{
	/** Everything a Major needs in the game, so only the EHB decides. */
	private static String best(int ehb)
	{
		return ClanMessagesPlugin.highestPossibleRank(ehb, 2300, 300, true, true, true, true, true, false,
			true, true, true, true, true, false);
	}

	@Test
	public void ehbDecidesBetweenCadeteAndMajor()
	{
		assertEquals("Cadete", best(399));
		assertEquals("Tenente", best(400));
		assertEquals("Tenente", best(499));
		assertEquals("Capitão", best(500));
		assertEquals("Capitão", best(599));
		assertEquals("Major", best(600));
	}

	@Test
	public void unknownEhbDoesNotTakeTheRankAway()
	{
		assertEquals("Major", best(-1));
	}

	@Test
	public void coronelAndLowerRanksDoNotAskForEhb()
	{
		assertEquals("Coronel", ClanMessagesPlugin.highestPossibleRank(0, 2376, 300, true, true, true, true, true,
			true, true, true, true, true, true, true));
		assertEquals(0, RankEhb.required("Coronel"));
		assertEquals(0, RankEhb.required("Cadete"));
		assertEquals(0, RankEhb.required(null));
	}

	@Test
	public void hoursBelongToOneAccountAndAreNeverRoundedUp()
	{
		RankEhb value = new RankEhb("milico", 399.98);
		assertEquals(399, RankEhb.hoursOf(value, "milico"));
		assertEquals(-1, RankEhb.hoursOf(value, "riven"));
		assertEquals(-1, RankEhb.hoursOf(null, "milico"));
	}

	@Test
	public void showsTheTierThatIsDoneAndTheNextOne()
	{
		CombatAchievementTiers tiers = CombatAchievementTiers.read(varbit -> 0);
		assertEquals(java.util.Arrays.asList("✓ CA Master concluído", "! CA Grandmaster: faltam 252 pts"),
			ClanMessagesPlugin.combatChecks(2445, tiers, 5));
		assertEquals(java.util.Arrays.asList("! CA Easy: falta 1 pt"), ClanMessagesPlugin.combatChecks(40, tiers, 0));
		assertEquals(java.util.Arrays.asList("✓ CA Grandmaster concluído"), ClanMessagesPlugin.combatChecks(2697, tiers, 6));
		assertEquals(java.util.Arrays.asList("! Combat Achievements ainda não carregado"),
			ClanMessagesPlugin.combatChecks(-1, tiers, 0));
	}

	@Test
	public void showsTheNextStep()
	{
		assertEquals("✕ EHB no Wise Old Man: 355/400", RankEhb.overview(355));
		assertEquals("✕ EHB no Wise Old Man: 450/500", RankEhb.overview(450));
		assertEquals("✓ EHB no Wise Old Man: 800/600", RankEhb.overview(800));
		assertTrue(RankEhb.overview(-1).startsWith("! EHB: não verificado"));
	}

	@Test
	public void readsTheTotalOfThePlayerAnswer()
	{
		com.google.gson.Gson gson = new com.google.gson.Gson();
		RankEhb value = RankEhb.parsePlayer(gson,
			"{\"ehb\": 635.93, \"latestSnapshot\": {\"data\": {\"computed\": {\"ehb\": {\"value\": 1}}}}}", "limao");
		assertEquals(635, RankEhb.hoursOf(value, "limao"));
		for (String bad : new String[]{"{}", "{\"ehb\": null}", ""})
			assertThrowsState(() -> RankEhb.parsePlayer(gson, bad, "limao"));
	}

	private static void assertThrowsState(Runnable action)
	{
		try { action.run(); }
		catch (IllegalStateException expected) { return; }
		fail("An answer without EHB must be an error");
	}
}
