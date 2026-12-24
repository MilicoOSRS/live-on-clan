package com.liveon;

import org.junit.Test;
import static org.junit.Assert.*;

public class StaffFormsTest
{
	@Test
	public void pollingKeepsWhatTheStaffIsTyping()
	{
		assertTrue(ClanMessagesPanel.isUnsavedDraft("Bingo no sáb", "", ""));
		assertTrue(ClanMessagesPanel.isUnsavedDraft("Aviso antigo, editado", "Aviso antigo", "Aviso antigo"));
		assertTrue("Clearing the text is also an edit", ClanMessagesPanel.isUnsavedDraft("", "Aviso", "Aviso"));
	}

	@Test
	public void untouchedOrPublishedTextFollowsTheServer()
	{
		assertFalse(ClanMessagesPanel.isUnsavedDraft("Aviso antigo", "Aviso antigo", "Aviso novo"));
		assertFalse("Just published", ClanMessagesPanel.isUnsavedDraft("Aviso novo ", "Aviso antigo", "Aviso novo"));
		assertFalse(ClanMessagesPanel.isUnsavedDraft("", "", "Aviso"));
	}

	@Test
	public void emptyPanelNoticeDoesNotHideThePinnedBroadcast()
	{
		assertEquals("Fixado", LiveOnPanel.visibleNotice("", "Fixado"));
		assertEquals("Fixado", LiveOnPanel.visibleNotice(null, "Fixado"));
		assertEquals("Aviso", LiveOnPanel.visibleNotice("Aviso", "Fixado"));
		assertNull(LiveOnPanel.visibleNotice("", null));
	}
}
