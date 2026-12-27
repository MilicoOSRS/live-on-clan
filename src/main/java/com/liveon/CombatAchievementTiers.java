package com.liveon;

import java.util.function.IntUnaryOperator;
import net.runelite.api.gameval.VarbitID;

/** Points needed for each Combat Achievement tier. Jagex raises them whenever new tasks are added. */
final class CombatAchievementTiers
{
	/** Game values of December 2026, only used until the game has loaded its own. */
	private static final int[] FALLBACK = {41, 169, 436, 1100, 1965, 2697};
	private static final int[] VARBITS = {
		VarbitID.CA_THRESHOLD_EASY, VarbitID.CA_THRESHOLD_MEDIUM, VarbitID.CA_THRESHOLD_HARD,
		VarbitID.CA_THRESHOLD_ELITE, VarbitID.CA_THRESHOLD_MASTER, VarbitID.CA_THRESHOLD_GRANDMASTER
	};

	final int easy;
	final int medium;
	final int hard;
	final int elite;
	final int master;
	final int grandmaster;

	private CombatAchievementTiers(int[] points)
	{
		easy = points[0];
		medium = points[1];
		hard = points[2];
		elite = points[3];
		master = points[4];
		grandmaster = points[5];
	}

	/** Reads the thresholds from the game; an incomplete or inconsistent set is ignored as a whole. */
	static CombatAchievementTiers read(IntUnaryOperator varbitValue)
	{
		int[] points = new int[VARBITS.length];
		int previous = 0;
		for (int index = 0; index < VARBITS.length; index++)
		{
			points[index] = varbitValue.applyAsInt(VARBITS[index]);
			if (points[index] <= previous) return new CombatAchievementTiers(FALLBACK);
			previous = points[index];
		}
		return new CombatAchievementTiers(points);
	}
}
