package com.liveon;

import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LiveOnPanelTest
{
	@Test
	public void onlyExpandsClanRecordsWhenVisibleTextIsTruncated()
	{
		assertFalse(LiveOnPanel.activityNeedsExpansion(
			"TOSTAS", "Novo melhor tempo do clã em Corrupted Hunllef", "", false, true));
		assertTrue(LiveOnPanel.activityNeedsExpansion(
			"Very Long Player Name", "Novo melhor tempo do clã em Corrupted Hunllef", "", false, true));
		assertTrue(LiveOnPanel.activityNeedsExpansion(
			"TOSTAS", "Novo melhor tempo do clã em An Extremely Long Encounter Name", "", false, true));
	}

	private static void collectText(Component component, List<String> out)
	{
		if (component instanceof JLabel) out.add(((JLabel) component).getText());
		if (component instanceof Container)
		{
			for (Component child : ((Container) component).getComponents()) collectText(child, out);
		}
	}

	private static RecentActivity.Card card(String json)
	{
		return new Gson().fromJson(json, RecentActivity.Card.class);
	}

	@Test
	public void recordCardShowsTheServerTextsWithoutEllipsis()
	{
		RecentActivity.Card record = card("{\"caption\":\"Novo melhor tempo do clã\",\"tag\":\"SOLO\","
			+ "\"title\":\"TFA\",\"byline\":\"Gleuber · 31:34.20\"}");
		assertTrue(record.isUsable("CLAN_RECORD"));
		List<String> texts = new ArrayList<>();
		collectText(LiveOnPanel.createCardText("CLAN_RECORD", record), texts);
		String joined = String.join("|", texts);
		assertTrue(joined, joined.contains("Novo melhor tempo do clã"));
		assertTrue(joined, joined.contains("SOLO"));
		assertTrue(joined, joined.contains("TFA"));
		assertTrue(joined, joined.contains("Gleuber · 31:34.20"));
		assertFalse(joined, joined.contains("…"));
	}

	@Test
	public void leaderCardKeepsTheFullNameAndValue()
	{
		RecentActivity.Card leader = card("{\"title\":\"Novo líder MVP EHB\",\"value\":\"102.1 EHB\","
			+ "\"byline\":\"Traficantexx\"}");
		assertTrue(leader.isUsable("MVP_LEADER"));
		List<String> texts = new ArrayList<>();
		collectText(LiveOnPanel.createCardText("MVP_LEADER", leader), texts);
		String joined = String.join("|", texts);
		assertTrue(joined, joined.contains("Traficantexx"));
		assertTrue(joined, joined.contains("102.1 EHB"));
		assertFalse(joined, joined.contains("…"));
	}

	@Test
	public void incompleteOrUnknownCardsFallBackToTheOldLayout()
	{
		assertFalse(card("{\"title\":\"TFA\"}").isUsable("CLAN_RECORD"));
		assertFalse(card("{\"title\":\"x\",\"value\":\"1\",\"byline\":\"y\"}").isUsable("PROMOTION"));
		assertEquals(null, new Gson().fromJson("{\"type\":\"PROMOTION\"}", RecentActivity.class).card);
	}

	@Test
	public void dropOfDayKeepsTheValueBesideTheHeadingAndTheItemOnOneLine()
	{
		java.util.List<String> texts = new ArrayList<>();
		collectText(LiveOnPanel.createDropOfDayText("Seykz", "Drop do dia: 2x Obligator (uncharged) (4.6B)"), texts);
		String joined = String.join("|", texts);
		assertTrue(joined, joined.contains("4.6B"));
		assertTrue(joined, joined.contains("2x Obligator (uncharged)"));
		assertFalse(joined, joined.contains("(4.6B)"));
		assertFalse(joined, joined.contains("…"));
	}

	@Test
	public void theFeedStaysWhenTheDropOfTheDayArrivesTogetherWithIt() throws Exception
	{
		LiveOnPanel[] panel = new LiveOnPanel[1];
		javax.swing.SwingUtilities.invokeAndWait(() ->
			panel[0] = new LiveOnPanel(() -> { }, (name, channel) -> { }, id -> { }));
		RecentActivity promotion = new RecentActivity();
		promotion.type = "PROMOTION";
		promotion.player_name = "Gleuber";
		promotion.title = "Promovido a Major";
		// Both answers of one poll reach the Swing thread before it draws either of them.
		javax.swing.SwingUtilities.invokeAndWait(() ->
		{
			panel[0].updateDropOfDay(RecentActivity.noDropToday());
			panel[0].updateRecent(java.util.Collections.singletonList(promotion));
		});
		for (int turn = 0; turn < 3; turn++) javax.swing.SwingUtilities.invokeAndWait(() -> { });
		List<String> texts = new ArrayList<>();
		collectText(panel[0], texts);
		String joined = String.join("|", texts);
		assertTrue(joined, joined.contains("Gleuber"));
		assertTrue(joined, joined.contains("Seja o primeiro"));
	}

	@Test
	public void namesUseTheSmallFontInsteadOfBeingCut()
	{
		LiveOnTheme.NameLabel name = new LiveOnTheme.NameLabel("AmigoDoJacob", LiveOnTheme.regular());
		int full = name.getPreferredSize().width;
		name.setBounds(0, 0, full - 1, 16);
		assertEquals(LiveOnTheme.small(), name.getFont());
		assertTrue(name.getPreferredSize().width < full);
		name.setBounds(0, 0, full, 16);
		assertEquals(LiveOnTheme.regular(), name.getFont());
	}
}
