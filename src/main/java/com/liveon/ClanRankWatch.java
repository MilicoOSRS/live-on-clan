package com.liveon;

import java.util.function.IntSupplier;

/**
 * The game loads the clan some seconds after the login, when nothing else asks for the ranks again.
 * Tells when what the ranks tab shows is no longer the rank of the player in the clan.
 */
final class ClanRankWatch
{
	static final int LOADING = Integer.MIN_VALUE;
	static final int NOT_A_MEMBER = Integer.MIN_VALUE + 1;
	/** A promotion does not have to be noticed in the same tick. */
	private static final int CHECK_TICKS = 10;

	private int shown = LOADING;
	private int ticks;

	/** The ranks were calculated with this one. */
	void shown(int rank)
	{
		shown = rank;
		ticks = 0;
	}

	/** Once per tick. */
	boolean changed(IntSupplier current)
	{
		if (shown != LOADING && ++ticks < CHECK_TICKS) return false;
		ticks = 0;
		return current.getAsInt() != shown;
	}
}
