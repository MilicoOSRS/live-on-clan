package com.liveon;

import java.awt.Component;
import java.awt.Container;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

public class RanksPanelTest
{
	private static RankRules sergeant()
	{
		RankRules rules = new RankRules();
		rules.tiers = CombatAchievementTiers.read(varbit -> 0);
		rules.bankKnown = true;
		rules.questPoints = 302;
		rules.fireCape = true;
		rules.combatPoints = 180;
		rules.easy = rules.medium = true;
		return rules;
	}

	private static RanksPanel panel(String clanRank, RankRules rules) throws Exception
	{
		RanksPanel panel = new RanksPanel(() -> { }, () -> { });
		panel.update(new RankView("Player", clanRank, null, rules, rank -> null));
		SwingUtilities.invokeAndWait(() -> { });
		return panel;
	}

	private static String text(Container container)
	{
		StringBuilder text = new StringBuilder();
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && ((JLabel) child).getText() != null) text.append(((JLabel) child).getText()).append('\n');
			else if (child instanceof JButton && ((JButton) child).getText() != null) text.append('[').append(((JButton) child).getText()).append("]\n");
			else if (child instanceof Container) text.append(text((Container) child));
		}
		return text.toString();
	}

	@Test
	public void showsWhatCanBeAskedForAndTheNextRank() throws Exception
	{
		RanksPanel panel = panel("Recruit", sergeant());
		assertEquals("Sargento", panel.getCurrentRank());
		String text = text(panel);
		assertTrue(text, text.contains("Soldado\n"));
		assertTrue(text, text.contains("[Solicitar Sargento]"));
		assertTrue(text, text.contains("Próximo rank\nCadete\n1 de 3\nQuest cape\n✕\nCA Hard\n180/436\nFaltam 256 pontos\nFire cape\n✓"));
		assertFalse("only the requirements of the next rank", text.contains("Infernal"));
	}

	@Test
	public void theNumbersOfTheAccountAreAlwaysThere() throws Exception
	{
		RankRules rules = sergeant();
		rules.totalLevel = 1980;
		String text = text(panel("Sargento", rules));
		assertTrue(text, text.contains("EHB\nbuscando\nPontos de CA\n180\nTotal level\n1980\nCollection Log\nabra o log\n"));
		String owner = text(panel("Owner", RankRulesTest.colonel()));
		assertTrue("also with a special rank: " + owner, owner.contains("EHB\n700\nPontos de CA\n2800\nTotal level\n2376\nCollection Log\n1175/1738\n"));
	}

	@Test
	public void withoutAnAccountOrAClanNothingCanBeAskedFor() throws Exception
	{
		RanksPanel panel = panel("Soldado", sergeant());
		assertEquals("Sargento", panel.getCurrentRank());
		panel.update((RankView) null);
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("a world with its own progress", "", panel.getCurrentRank());
		assertTrue(text(panel).contains("mundo normal"));
		RanksPanel outside = panel("Não identificado", sergeant());
		assertEquals("", outside.getCurrentRank());
		assertTrue(text(outside).contains("Rank não encontrado"));
	}

	@Test
	public void nothingToAskFor() throws Exception
	{
		RanksPanel panel = panel("Sargento", sergeant());
		assertEquals("", panel.getCurrentRank());
		assertTrue(text(panel).contains("Próximo rank\nCadete"));
		assertFalse(text(panel).contains("[Solicitar"));
	}

	@Test
	public void theBankIsTheOnlyInstructionAtFirst() throws Exception
	{
		String text = text(panel("Soldado", new RankRulesBuilder().rules));
		assertTrue(text, text.contains("Abra seu banco uma vez"));
		assertFalse(text, text.contains("Próximo rank"));
	}

	private static final class RankRulesBuilder
	{
		private final RankRules rules = new RankRules();
		{ rules.tiers = CombatAchievementTiers.read(varbit -> 0); }
	}

	@Test
	public void theOpenedRankShowsItsRequirements() throws Exception
	{
		RanksPanel panel = panel("Sargento", sergeant());
		assertFalse(text(panel).contains("seu rank"));
		click(panel, "Todos os ranks");
		String closed = text(panel);
		assertTrue(closed, closed.contains("Sargento (seu rank)\n✓\nCadete\n1 de 3\nTenente"));
		click(panel, "Major");
		String open = text(panel);
		assertTrue(open, open.contains("Major\n0 de 6\nEHB\n"));
		assertFalse("the requirements come before the next rank", open.contains("Major\n0 de 6\nCoronel"));
		click(panel, "Major");
		assertEquals("a second click closes it", closed, text(panel));
	}

	@Test
	public void theClickedRankStaysUnderTheMouse() throws Exception
	{
		RanksPanel panel = panel("Sargento", sergeant());
		javax.swing.JScrollPane[] scroll = new javax.swing.JScrollPane[1];
		SwingUtilities.invokeAndWait(() ->
		{
			scroll[0] = ClanMessagesPanel.pageScroll(panel);
			// Without a window nothing is laid out until it is told that it is on screen.
			scroll[0].addNotify();
			scroll[0].setSize(225, 260);
			scroll[0].validate();
		});
		int width = panel.getWidth();
		click(panel, "Todos os ranks");
		click(panel, "Capitão");
		SwingUtilities.invokeAndWait(() ->
		{
			scroll[0].validate();
			scroll[0].getViewport().setViewPosition(new java.awt.Point(0, 250));
		});
		int before = height(scroll[0], panel, "Major");
		click(panel, "Major");
		assertEquals(before, height(scroll[0], panel, "Major"));
		assertEquals("the bar does not take space from the page", width, panel.getWidth());
	}

	private static int height(javax.swing.JScrollPane scroll, RanksPanel panel, String name)
	{
		return SwingUtilities.convertPoint(find(panel, name), 0, 0, scroll.getViewport()).y;
	}

	private static void click(RanksPanel panel, String name) throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			Component row = find(panel, name).getParent();
			row.getMouseListeners()[0].mousePressed(new java.awt.event.MouseEvent(row,
				java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 0, 0, 1, false, java.awt.event.MouseEvent.BUTTON1));
		});
	}

	private static Component find(Container container, String name)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && name.equals(((JLabel) child).getText())) return child;
			Component found = child instanceof Container ? find((Container) child, name) : null;
			if (found != null) return found;
		}
		return null;
	}

	@Test
	public void aFinishedTierIsNotTakenForTheNextOne() throws Exception
	{
		RankRules rules = RankRulesTest.colonel();
		rules.combatPoints = 2445;
		rules.grandmaster = false;
		String text = text(panel("Major", rules));
		assertTrue(text, text.contains("Coronel\n2 de 3\nCA Grandmaster\n2445/2697\nFaltam 252 pontos\nDiary cape\n✓"));
		rules.combatPoints = 2696;
		assertTrue(text(panel("Major", rules)).contains("Falta 1 ponto\n"));
		rules.combatPoints = 2697;
		rules.grandmaster = true;
		assertFalse("no bar once it is done", text(panel("Major", rules)).contains(" ponto"));
	}

	@Test
	public void colonelAsksForGeneral() throws Exception
	{
		String text = text(panel("Coronel", RankRulesTest.colonel()));
		assertTrue(text, text.contains("General\n3 de 4\nFalta só um destes:\nDiary Live On\n82%\nGilded log\n1175/1550\nAll pets\n16/72\n"));
		RankRules ready = RankRulesTest.colonel();
		ready.pets = 72;
		RanksPanel panel = panel("Coronel", ready);
		assertEquals("General", panel.getCurrentRank());
		assertTrue(text(panel).contains("[Solicitar General]"));
	}

	@Test
	public void specialAndHighestRanksOnlyShowANotice() throws Exception
	{
		String[][] ranks = {{"Completionist", "Diary 50%+"}, {"Quester", "Diary 100%"}, {"Beast", "Colaborador"},
			{"Berserker", "MVP EHB"}, {"Skiller", "MVP EHP"}, {"Gold", "MVP Drops"}, {"Deputy Owner", "Deputy Owner"}};
		for (String[] rank : ranks)
		{
			RanksPanel panel = panel(rank[0], RankRulesTest.colonel());
			assertTrue(text(panel).contains(rank[1] + "\n"));
			assertTrue(text(panel).contains("Cargo especial"));
			assertEquals("", panel.getCurrentRank());
		}
		RanksPanel general = panel("General", RankRulesTest.colonel());
		assertTrue(text(general).contains("Rank máximo"));
		assertEquals("", general.getCurrentRank());
		assertEquals("", panel("Carregando…", sergeant()).getCurrentRank());
	}

	@Test
	public void pendingRequestAndWaitingTimeBlockTheButton() throws Exception
	{
		RanksPanel panel = panel("Soldado", sergeant());
		panel.setRankRequestState(true, 0);
		SwingUtilities.invokeAndWait(() -> { });
		assertTrue(text(panel).contains("[Aguardando aprovação]"));
		panel.setRankRequestState(false, 61);
		SwingUtilities.invokeAndWait(() -> { });
		assertTrue(text(panel).contains("[Aguarde 2 min]"));
		panel.setRankRequestState(false, 0);
		SwingUtilities.invokeAndWait(() -> { });
		assertTrue(text(panel).contains("[Solicitar Sargento]"));
	}
}
