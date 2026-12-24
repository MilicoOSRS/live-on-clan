package com.liveon;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WomMembershipTest
{
	@Test
	public void administratorKeepsStaffAccessWithoutBroadcastAccess()
	{
		assertTrue(WomMembership.isStaffRole("administrator"));
		assertFalse(WomMembership.canPublishBroadcast("administrator"));
	}

	@Test
	public void higherStaffRolesCanPublishBroadcasts()
	{
		assertTrue(WomMembership.canPublishBroadcast("moderator"));
		assertTrue(WomMembership.canPublishBroadcast("deputy_owner"));
		assertTrue(WomMembership.canPublishBroadcast("owner"));
		assertFalse(WomMembership.canPublishBroadcast("member"));
	}

	@Test
	public void clanServerConfirmsTheMemberWithTheGroupRole()
	{
		WomMembership.Result result = WomMembership.parseServer(new com.google.gson.Gson(),
			"{\"role\": \"STAFF\", \"womRole\": \"deputy_owner\"}");
		org.junit.Assert.assertTrue(result.member);
		org.junit.Assert.assertEquals("deputy_owner", result.role);
	}

	@Test
	public void clanServerWithoutTheRoleLeavesTheDecisionToWiseOldMan()
	{
		for (String body : new String[]{"{\"role\": \"MEMBER\"}", "{\"role\": \"MEMBER\", \"womRole\": null}", "{}"})
		{
			try
			{
				WomMembership.parseServer(new com.google.gson.Gson(), body);
			}
			catch (IllegalStateException expected)
			{
				continue;
			}
			org.junit.Assert.fail(body);
		}
	}
}
