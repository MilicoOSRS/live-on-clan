package com.liveon;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AccountTypeTest
{
	@Test
	public void mapsTheIronmanVarbitToTheNamesTheServerExpects()
	{
		assertEquals("NORMAL", ClanMessagesPlugin.accountTypeName(0));
		assertEquals("IRONMAN", ClanMessagesPlugin.accountTypeName(1));
		assertEquals("ULTIMATE_IRONMAN", ClanMessagesPlugin.accountTypeName(2));
		assertEquals("HARDCORE_IRONMAN", ClanMessagesPlugin.accountTypeName(3));
		assertEquals("GROUP_IRONMAN", ClanMessagesPlugin.accountTypeName(4));
		assertEquals("HARDCORE_GROUP_IRONMAN", ClanMessagesPlugin.accountTypeName(5));
		assertEquals("UNRANKED_GROUP_IRONMAN", ClanMessagesPlugin.accountTypeName(6));
	}

	@Test
	public void unknownVarbitValuesFallBackToNormal()
	{
		assertEquals("NORMAL", ClanMessagesPlugin.accountTypeName(-1));
		assertEquals("NORMAL", ClanMessagesPlugin.accountTypeName(7));
		assertEquals("NORMAL", ClanMessagesPlugin.accountTypeName(99));
	}
}
