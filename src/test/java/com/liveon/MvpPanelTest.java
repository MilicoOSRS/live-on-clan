package com.liveon;

import javax.swing.SwingUtilities;
import org.junit.Assert;
import org.junit.Test;

public class MvpPanelTest
{
	@Test
	public void rankingEntriesCompareDisplayedDataAndIgnorePositionChange()
	{
		com.google.gson.Gson gson = new com.google.gson.Gson();
		MvpDropEntry first = gson.fromJson("{\"player_name\":\"Leader\",\"total_value\":12000000,"
			+ "\"position\":1,\"top_drops\":[{\"item\":\"1x Fang\",\"value\":12000000,\"source\":\"Nex\"}]}",
			MvpDropEntry.class);
		MvpDropEntry same = gson.fromJson("{\"player_name\":\"Leader\",\"total_value\":12000000,"
			+ "\"position\":1,\"top_drops\":[{\"item\":\"1x Fang\",\"value\":12000000,\"source\":\"Nex\"}]}",
			MvpDropEntry.class);
		MvpDropEntry changed = gson.fromJson("{\"player_name\":\"Leader\",\"total_value\":13000000,"
			+ "\"position\":1,\"top_drops\":[{\"item\":\"1x Fang\",\"value\":13000000,\"source\":\"Nex\"}]}",
			MvpDropEntry.class);
		first.setPositionChange(2);
		Assert.assertEquals(first, same);
		Assert.assertNotEquals(first, changed);
	}

	@Test
	public void populatedDropsKeepSourceTooltipsAndLimitToFive() throws Exception
	{
		StringBuilder json = new StringBuilder("{\"player_name\":\"Leader\",\"total_value\":12000000,\"top_drops\":[");
		for (int index = 1; index <= 6; index++)
		{
			if (index > 1) json.append(',');
			json.append("{\"item\":\"Long example drop ").append(index)
				.append("\",\"source\":\"Example boss\",\"value\":2000000}");
		}
		MvpDropEntry entry = new com.google.gson.Gson().fromJson(json.append("]}").toString(), MvpDropEntry.class);
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new MvpPanel();
			panel[0].updateDropRanking(java.util.Collections.singletonList(entry), null);
			panel[0].toggleDropExpansion("Leader");
		});
		SwingUtilities.invokeAndWait(() -> {
			java.util.List<String> tips = new java.util.ArrayList<>();
			collectTips(panel[0], tips);
			for (int index = 1; index <= 5; index++)
			{
				Assert.assertTrue(tips.contains("Long example drop " + index + " • Example boss"));
			}
			Assert.assertFalse(tips.contains("Long example drop 6 • Example boss"));
		});
	}

	@Test
	public void populatedEfficiencyDetailsKeepTooltipsAndLimitToFive() throws Exception
	{
		com.google.gson.Gson gson = new com.google.gson.Gson();
		MvpEfficiencyEntry entry = gson.fromJson("{\"player_name\":\"Leader\",\"gained\":21,\"breakdown\":["
			+ "{\"metric\":\"chambers_of_xeric_challenge_mode\",\"gained\":6},"
			+ "{\"metric\":\"nex\",\"gained\":5},{\"metric\":\"zulrah\",\"gained\":4},"
			+ "{\"metric\":\"vorkath\",\"gained\":3},{\"metric\":\"the_mimic\",\"gained\":2},"
			+ "{\"metric\":\"excluded_sixth\",\"gained\":1}]}", MvpEfficiencyEntry.class);
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new MvpPanel();
			panel[0].updateEfficiencyRankings(java.util.Collections.singletonList(entry), null,
				java.util.Collections.emptyList(), null);
			panel[0].toggleEfficiencyExpansion("Leader", MvpCategory.EHB);
		});
		SwingUtilities.invokeAndWait(() -> {
			java.util.List<String> tips = new java.util.ArrayList<>();
			collectTips(panel[0], tips);
			for (String metric : new String[]{"chambers_of_xeric_challenge_mode", "nex", "zulrah", "vorkath", "the_mimic"})
			{
				Assert.assertTrue(metric, tips.contains(metric));
			}
			Assert.assertFalse(tips.contains("excluded_sixth"));
		});
	}

	private static void collectTips(java.awt.Component component, java.util.List<String> tips)
	{
		if (component instanceof javax.swing.JComponent)
		{
			tips.add(((javax.swing.JComponent) component).getToolTipText());
		}
		if (component instanceof java.awt.Container)
		{
			for (java.awt.Component child : ((java.awt.Container) component).getComponents()) collectTips(child, tips);
		}
	}

	@Test
	public void dropExpansionStartsClosedAndKeepsOnlyOnePlayerOpen() throws Exception
	{
		MvpPanel panel = new MvpPanel();
		Assert.assertFalse(panel.isDropExpanded("Leader"));

		panel.toggleDropExpansion("Leader");
		Assert.assertTrue(panel.isDropExpanded("leader"));

		panel.toggleDropExpansion("Second");
		Assert.assertFalse(panel.isDropExpanded("Leader"));
		Assert.assertTrue(panel.isDropExpanded("Second"));

		panel.toggleDropExpansion("Second");
		Assert.assertFalse(panel.isDropExpanded("Second"));
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Test
	public void efficiencyExpansionIsIndependentForEhbAndEhp() throws Exception
	{
		MvpPanel panel = new MvpPanel();
		panel.toggleEfficiencyExpansion("Boss Player", MvpCategory.EHB);
		panel.toggleEfficiencyExpansion("Skill Player", MvpCategory.EHP);

		Assert.assertTrue(panel.isEfficiencyExpanded("Boss Player", MvpCategory.EHB));
		Assert.assertTrue(panel.isEfficiencyExpanded("Skill Player", MvpCategory.EHP));
		Assert.assertFalse(panel.isEfficiencyExpanded("Boss Player", MvpCategory.EHP));

		panel.toggleEfficiencyExpansion("Other Boss Player", MvpCategory.EHB);
		Assert.assertFalse(panel.isEfficiencyExpanded("Boss Player", MvpCategory.EHB));
		Assert.assertTrue(panel.isEfficiencyExpanded("Other Boss Player", MvpCategory.EHB));
		Assert.assertTrue(panel.isEfficiencyExpanded("Skill Player", MvpCategory.EHP));
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Test
	public void monthTotalLineIsHiddenUntilServerSendsTotal()
	{
		org.junit.Assert.assertNull(MvpPanel.monthTotalText(0));
		org.junit.Assert.assertEquals(
			"<html>Total do mês: <font color='#e8e8e8'>12.40B</font></html>",
			MvpPanel.monthTotalText(12_400_000_000L));
	}

	@Test
	public void eachMvpRankingHasItsOwnTagColor()
	{
		Assert.assertEquals(" <col=ff6b5e>MVP</col>", MvpCategory.badges(java.util.Collections.singletonList("ehb")));
		Assert.assertEquals(" <col=ffc628>MVP</col> <col=4fe0cf>MVP</col>",
			MvpCategory.badges(java.util.Arrays.asList("ehp", "drops")));
		// Staff picks and older servers do not say a ranking: golden, as before. Unknown ones too.
		Assert.assertEquals(" <col=ffc628>MVP</col>", MvpCategory.badges(null));
		Assert.assertEquals(" <col=ffc628>MVP</col>", MvpCategory.badges(java.util.Collections.singletonList("new")));
	}

	@Test
	public void leadersShowTheTagTheyWearInTheGame() throws Exception
	{
		MvpEfficiencyRanking logs = ranking("{\"ranking\":[{\"player_name\":\"Logger\",\"gained\":79,\"position\":1},"
			+ "{\"player_name\":\"Second\",\"gained\":71,\"position\":2}],"
			+ "\"own\":{\"player_name\":\"Me\",\"gained\":21,\"position\":12}}");
		MvpEfficiencyRanking pets = ranking("{\"ranking\":[{\"player_name\":\"Hunter\",\"gained\":2,\"position\":1},"
			+ "{\"player_name\":\"Other\",\"gained\":1,\"position\":2}]}");
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new MvpPanel();
			panel[0].setOwnPlayerName("Me");
			panel[0].updateCollections(logs, pets);
		});
		SwingUtilities.invokeAndWait(() -> { });
		String logTab = String.join("|", texts(panel[0], 3));
		Assert.assertTrue(logTab, logTab.contains("|Logger|79|LOG|do mês|+8 à frente|Ranking|2|•|Second|71|"));
		Assert.assertTrue(logTab, logTab.endsWith("Sua posição|12|•|Me|21"));
		// Ties at one pet are the rule, so nobody gets a place number there.
		String petTab = String.join("|", texts(panel[0], 4));
		Assert.assertTrue(petTab, petTab.contains("|Hunter|2|PET|do mês|+1 à frente|Ranking|2|•|Other|1|"));
		Assert.assertTrue(petTab, petTab.endsWith("Sua posição|–|•|Me|0"));
		Assert.assertFalse(petTab, petTab.contains("♛"));

		// A server without these rankings says so instead of showing an empty month.
		SwingUtilities.invokeAndWait(() -> panel[0].updateCollections(null, null));
		SwingUtilities.invokeAndWait(() -> { });
		Assert.assertTrue(texts(panel[0], 3).contains("Ranking ainda não disponível."));
	}

	@Test
	public void onlyTheOpenRankingShowsItsName() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JTabbedPane tabs = (javax.swing.JTabbedPane) new MvpPanel().getComponent(0);
			for (int open = 0; open < 5; open++)
			{
				tabs.setSelectedIndex(open);
				for (int index = 0; index < 5; index++)
				{
					javax.swing.JButton button = (javax.swing.JButton) tabs.getTabComponentAt(index);
					Assert.assertEquals(index == open ? MvpCategory.values()[index].title : "", button.getText());
					Assert.assertEquals(MvpCategory.values()[index].title, button.getToolTipText());
				}
			}
		});
	}

	@Test
	public void theFiveTabsFitTheSidebarWhicheverIsOpen() throws Exception
	{
		java.awt.image.BufferedImage item = new java.awt.image.BufferedImage(36, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		item.setRGB(0, 0, -1);
		item.setRGB(35, 31, -1);
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new MvpPanel();
			for (MvpCategory category : MvpCategory.values()) panel[0].setIcon(category, item);
		});
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JTabbedPane tabs = (javax.swing.JTabbedPane) panel[0].getComponent(0);
			// The sidebar minus the plugin panel's own margins; one pixel more and Swing adds scroll arrows.
			int available = net.runelite.client.ui.PluginPanel.PANEL_WIDTH - 10;
			for (int open = 0; open < 5; open++)
			{
				tabs.setSelectedIndex(open);
				tabs.setSize(available, 300);
				tabs.doLayout();
				java.awt.Rectangle last = tabs.getBoundsAt(4);
				Assert.assertNotNull(((javax.swing.JButton) tabs.getTabComponentAt(open)).getIcon());
				Assert.assertTrue(open + ": " + last, last.width > 0 && last.x + last.width <= available);
				// The strip fills the panel instead of ending at a different place in each tab.
				Assert.assertTrue(open + ": " + last, last.x + last.width >= available - 4);
			}
		});
	}

	@Test
	public void longNamesContinueOnTheNextLineInsteadOfBeingCut()
	{
		Assert.assertEquals("Nex", MvpPanel.wrapped("Nex", 120));
		String longName = MvpPanel.wrapped("1x Tumeken's shadow (uncharged)", 120);
		Assert.assertTrue(longName, longName.contains("<br>"));
		Assert.assertEquals("1x Tumeken's shadow (uncharged)",
			longName.replace("<br>", " ").replaceAll("</?html>", ""));
	}

	@Test
	public void longNamesAreNeverCutByWideValues() throws Exception
	{
		String entry = "{\"player_name\":\"AmigoDoJacob\",\"account_type\":\"ironman\",\"total\":12345.6,\"gained\":";
		MvpEfficiencyRanking data = ranking("{\"ranking\":[" + entry + "1834.5,\"position\":1}," + entry
			+ "1217.3,\"position\":2}],\"own\":" + entry + "1234.5,\"position\":137}}");
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new MvpPanel();
			panel[0].updateEfficiencyRankings(java.util.Arrays.asList(data.ranking), data.own,
				java.util.Collections.emptyList(), null);
			panel[0].toggleEfficiencyExpansion("AmigoDoJacob", MvpCategory.EHB);
		});
		SwingUtilities.invokeAndWait(() -> { });
		SwingUtilities.invokeAndWait(() -> {
			((javax.swing.JTabbedPane) panel[0].getComponent(0)).setSelectedIndex(1);
			panel[0].setSize(net.runelite.client.ui.PluginPanel.PANEL_WIDTH - 10, 700);
			// The names pick their font once they know their width, so the second pass is the one on screen.
			layOut(panel[0]);
			layOut(panel[0]);
			java.util.List<String> cut = new java.util.ArrayList<>();
			collectCut(((javax.swing.JTabbedPane) panel[0].getComponent(0)).getComponentAt(1), cut);
			Assert.assertEquals(java.util.Collections.emptyList(), cut);
		});
	}

	@Test
	public void theFirstDayOfTheMonthIsNotCut() throws Exception
	{
		MvpEfficiencyRanking nobody = ranking("{\"ranking\":[]}");
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new MvpPanel();
			panel[0].updateDropRanking(java.util.Collections.emptyList(), null);
			panel[0].updateEfficiencyRankings(java.util.Collections.emptyList(), null, java.util.Collections.emptyList(), null);
			panel[0].updateCollections(nobody, nobody);
		});
		SwingUtilities.invokeAndWait(() -> { });
		SwingUtilities.invokeAndWait(() -> {
			javax.swing.JTabbedPane tabs = (javax.swing.JTabbedPane) panel[0].getComponent(0);
			panel[0].setSize(net.runelite.client.ui.PluginPanel.PANEL_WIDTH - 10, 700);
			java.util.List<String> cut = new java.util.ArrayList<>();
			for (int index = 0; index < 5; index++)
			{
				tabs.setSelectedIndex(index);
				layOut(panel[0]);
				collectCut(tabs.getComponentAt(index), cut);
			}
			Assert.assertEquals(java.util.Collections.emptyList(), cut);
		});
	}

	@Test
	public void theMonthOnTopFollowsTheCalendar() throws Exception
	{
		MvpPanel[] panel = new MvpPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new MvpPanel());
		for (String[] month : new String[][]{{"2027-01-01T02:59:00Z", "Dezembro"}, {"2027-01-01T03:00:00Z", "Janeiro"}})
		{
			panel[0].setClock(java.time.Clock.fixed(java.time.Instant.parse(month[0]),
				java.time.ZoneId.of("America/Sao_Paulo")));
			panel[0].updateDropRanking(java.util.Collections.emptyList(), null);
			SwingUtilities.invokeAndWait(() -> { });
			Assert.assertTrue(texts(panel[0], 0).contains(month[1] + " · 1m+"));
			Assert.assertTrue(texts(panel[0], 4).contains(month[1] + " · pets novos"));
		}
	}

	private static void layOut(java.awt.Component component)
	{
		if (!(component instanceof java.awt.Container)) return;
		component.doLayout();
		for (java.awt.Component child : ((java.awt.Container) component).getComponents()) layOut(child);
	}

	private static void collectCut(java.awt.Component component, java.util.List<String> cut)
	{
		if (!component.isVisible()) return;
		if (component instanceof javax.swing.JLabel && component.getPreferredSize().width > component.getWidth())
		{
			cut.add(((javax.swing.JLabel) component).getText());
		}
		if (component instanceof java.awt.Container)
		{
			for (java.awt.Component child : ((java.awt.Container) component).getComponents()) collectCut(child, cut);
		}
	}

	private static MvpEfficiencyRanking ranking(String json)
	{
		return new com.google.gson.Gson().fromJson(json, MvpEfficiencyRanking.class);
	}

	private static java.util.List<String> texts(MvpPanel panel, int tab)
	{
		java.util.List<String> found = new java.util.ArrayList<>();
		collectTexts(((javax.swing.JTabbedPane) panel.getComponent(0)).getComponentAt(tab), found);
		return found;
	}

	private static void collectTexts(java.awt.Component component, java.util.List<String> found)
	{
		if (component instanceof javax.swing.JLabel) found.add(((javax.swing.JLabel) component).getText());
		if (component instanceof java.awt.Container)
		{
			for (java.awt.Component child : ((java.awt.Container) component).getComponents()) collectTexts(child, found);
		}
	}
}
