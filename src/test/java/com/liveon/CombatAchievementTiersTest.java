package com.liveon;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class CombatAchievementTiersTest
{
	private static Map<Integer, Integer> game(int... points)
	{
		int[] ids = {VarbitID.CA_THRESHOLD_EASY, VarbitID.CA_THRESHOLD_MEDIUM, VarbitID.CA_THRESHOLD_HARD,
			VarbitID.CA_THRESHOLD_ELITE, VarbitID.CA_THRESHOLD_MASTER, VarbitID.CA_THRESHOLD_GRANDMASTER};
		Map<Integer, Integer> values = new HashMap<>();
		for (int index = 0; index < points.length; index++) values.put(ids[index], points[index]);
		return values;
	}

	private static void assertTiers(CombatAchievementTiers tiers, int... expected)
	{
		assertEquals(expected[0], tiers.easy);
		assertEquals(expected[1], tiers.medium);
		assertEquals(expected[2], tiers.hard);
		assertEquals(expected[3], tiers.elite);
		assertEquals(expected[4], tiers.master);
		assertEquals(expected[5], tiers.grandmaster);
	}

	@Test
	public void followsTheThresholdsTheGameReports()
	{
		assertTiers(CombatAchievementTiers.read(game(45, 180, 450, 1200, 2000, 2800)::get),
			45, 180, 450, 1200, 2000, 2800);
	}

	@Test
	public void incompleteGameDataNeverLowersARequirement()
	{
		int[] current = {41, 169, 436, 1100, 1965, 2697};
		assertTiers(CombatAchievementTiers.read(id -> 0), current);
		assertTiers(CombatAchievementTiers.read(game(41, 169, 436, 1100, 0, 0)::get), current);
		assertTiers(CombatAchievementTiers.read(game(41, 169, 160, 1100, 1965, 2697)::get), current);
	}
}
