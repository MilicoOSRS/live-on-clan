package com.liveon;

import com.google.gson.Gson;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class EhbRatesTest
{
	static EhbRates rates()
	{
		return EhbRates.parse(new Gson(), "[{\"boss\":\"vorkath\",\"rate\":34},{\"boss\":\"zulrah\",\"rate\":46},"
			+ "{\"boss\":\"tombs_of_amascut\",\"rate\":3.7},{\"boss\":\"tombs_of_amascut_expert\",\"rate\":3},"
			+ "{\"boss\":\"theatre_of_blood\",\"rate\":3.2},{\"boss\":\"theatre_of_blood_hard_mode\",\"rate\":3},"
			+ "{\"boss\":\"the_corrupted_gauntlet\",\"rate\":7.2},{\"boss\":\"barrows_chests\",\"rate\":22},"
			+ "{\"boss\":\"lunar_chests\",\"rate\":18},{\"boss\":\"kril_tsutsaroth\",\"rate\":65},"
			+ "{\"boss\":\"tztok_jad\",\"rate\":2.5},{\"boss\":\"duke_sucellus\",\"rate\":39},{\"boss\":\"mimic\",\"rate\":0}]");
	}

	/** The name goes through the same reading of the chat as in the game. */
	private static double hours(String message)
	{
		return rates().ehb(Collections.singletonMap(ClanMessagesPlugin.parseLootCountMessage(message).getKey(), 1));
	}

	@Test
	public void recognizesTheNamesOfTheGameChat()
	{
		assertEquals(1 / 34.0, hours("Your Vorkath kill count is: 401."), 1e-9);
		assertEquals(1 / 3.7, hours("Your completed Tombs of Amascut count is: 5."), 1e-9);
		assertEquals(1 / 3.0, hours("Your completed Tombs of Amascut: Expert Mode count is: 5."), 1e-9);
		assertEquals(1 / 3.2, hours("Your completed Theatre of Blood count is: 5."), 1e-9);
		assertEquals(1 / 3.0, hours("Your completed Theatre of Blood: Hard Mode count is: 5."), 1e-9);
		assertEquals(1 / 7.2, hours("Your Corrupted Gauntlet completion count is: 5."), 1e-9);
		assertEquals(1 / 22.0, hours("Your Barrows chest count is: 5."), 1e-9);
		assertEquals(1 / 18.0, hours("Your Lunar Chest count is: 5."), 1e-9);
		assertEquals(1 / 65.0, hours("Your K'ril Tsutsaroth kill count is: 5."), 1e-9);
		assertEquals(1 / 2.5, hours("Your TzTok-Jad kill count is: 5."), 1e-9);
	}

	@Test
	public void whatHasNoRateIsWorthNothing()
	{
		assertEquals(0, hours("Your completed Theatre of Blood: Entry Mode count is: 69."), 0);
		assertEquals(0, hours("Your Mimic kill count is: 2."), 0);
		assertEquals(0, hours("Your subdued Wintertodt count is: 2."), 0);
		assertNull(EhbRates.parse(new Gson(), "[]"));
	}

	@Test
	public void eachAccountTypeHasItsRates()
	{
		assertEquals("main", EhbRates.accountType(0));
		assertEquals("ironman", EhbRates.accountType(1));
		assertEquals("ultimate", EhbRates.accountType(2));
		assertEquals("ironman", EhbRates.accountType(3));
		assertEquals("main", EhbRates.accountType(4));
	}
}
