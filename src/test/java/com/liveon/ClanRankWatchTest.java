package com.liveon;

import org.junit.Test;
import static org.junit.Assert.*;

public class ClanRankWatchTest
{
	@Test
	public void noticesTheClanInTheTickItLoads()
	{
		ClanRankWatch watch = new ClanRankWatch();
		watch.shown(ClanRankWatch.LOADING);
		for (int tick = 0; tick < 25; tick++) assertFalse(watch.changed(() -> ClanRankWatch.LOADING));
		assertTrue(watch.changed(() -> 20));
		watch.shown(20);
		assertFalse(watch.changed(() -> 20));
	}

	@Test
	public void noticesAPromotionAndTheClanGoingAway()
	{
		for (int next : new int[]{30, ClanRankWatch.LOADING, ClanRankWatch.NOT_A_MEMBER})
		{
			ClanRankWatch watch = new ClanRankWatch();
			watch.shown(20);
			int ticks = 1;
			while (!watch.changed(() -> next)) assertTrue(++ticks <= 10);
			assertEquals(10, ticks);
		}
	}

	@Test
	public void sameRankNeverAsksAgain()
	{
		ClanRankWatch watch = new ClanRankWatch();
		watch.shown(20);
		for (int tick = 0; tick < 100; tick++) assertFalse(watch.changed(() -> 20));
	}
}
