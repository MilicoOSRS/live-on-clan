package com.liveon;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** A server answer must never become an HTML element in the panel, such as an image loaded from any address. */
public class ServerHtmlTest
{
	private static final String IMAGE = "<html><img src='http://127.0.0.1:9/x.png'>";
	private static final Gson GSON = new Gson();

	@Test
	public void theLinkCodeIsShownAsText() throws Exception
	{
		ClanMessagesPanel[] panel = new ClanMessagesPanel[1];
		java.lang.reflect.Constructor<?> constructor = ClanMessagesPanel.class.getDeclaredConstructors()[0];
		SwingUtilities.invokeAndWait(() ->
		{
			try
			{
				panel[0] = (ClanMessagesPanel) constructor.newInstance(new Object[constructor.getParameterCount()]);
			}
			catch (ReflectiveOperationException exception)
			{
				throw new AssertionError(exception);
			}
		});
		panel[0].setAccountLink(AccountLink.State.WAITING, "<img src='http://127.0.0.1:9/x.png'>");
		panel[0].setAuthenticatedPlayer(IMAGE);
		assertNoImages(panel[0]);
		panel[0].setAccountLink(AccountLink.State.WAITING, "AB12-CD34");
		SwingUtilities.invokeAndWait(() -> assertTrue(texts(panel[0]).stream().anyMatch(text -> text.contains("<b>AB12-CD34</b>"))));
	}

	@Test
	public void theHomeTabShowsServerTextAsText() throws Exception
	{
		LiveOnPanel[] panel = new LiveOnPanel[1];
		SwingUtilities.invokeAndWait(() -> panel[0] = new LiveOnPanel(() -> { }, (name, channel) -> { }, id -> { }));
		LiveChannel channel = new LiveChannel();
		channel.playerName = channel.twitchLogin = channel.url = IMAGE;
		channel.online = true;
		panel[0].updateOnline(Collections.singletonList(channel));
		panel[0].updateManaged(Collections.singletonList(channel));
		panel[0].updatePinnedNotice(IMAGE);
		List<RecentActivity> activities = new ArrayList<>();
		for (String type : new String[]{"CLAN_RECORD", "MVP_LEADER", "DROP", "PET"})
		{
			RecentActivity activity = new RecentActivity();
			activity.type = type;
			activity.player_name = activity.title = IMAGE;
			activities.add(activity);
		}
		panel[0].updateRecent(activities);
		assertNoImages(panel[0]);

		RecentActivity.Card card = new RecentActivity.Card();
		card.caption = card.tag = card.title = card.value = card.byline = card.tooltip = IMAGE;
		assertNoImages(LiveOnPanel.createCardText("CLAN_RECORD", card));
		assertNoImages(LiveOnPanel.createCardText("MVP_LEADER", card));
		assertNoImages(LiveOnPanel.createDropOfDayText(IMAGE, IMAGE));
	}

	@Test
	public void theRankingsShowServerTextAsText() throws Exception
	{
		JsonObject drop = new JsonObject();
		drop.addProperty("item", IMAGE);
		drop.addProperty("source", IMAGE);
		drop.addProperty("value", 5_000_000);
		JsonArray drops = new JsonArray();
		drops.add(drop);
		JsonObject dropEntry = new JsonObject();
		dropEntry.addProperty("player_name", IMAGE);
		dropEntry.addProperty("total_value", 5_000_000);
		dropEntry.add("top_drops", drops);
		JsonObject gain = new JsonObject();
		gain.addProperty("metric", "<html><img_src='http://127.0.0.1:9/x.png'>");
		gain.addProperty("gained", 5);
		JsonArray gains = new JsonArray();
		gains.add(gain);
		JsonObject hours = new JsonObject();
		hours.addProperty("player_name", IMAGE);
		hours.addProperty("gained", 5);
		hours.add("breakdown", gains);
		MvpDropEntry leader = GSON.fromJson(dropEntry, MvpDropEntry.class);
		MvpEfficiencyEntry efficient = GSON.fromJson(hours, MvpEfficiencyEntry.class);
		PbRankingResponse.Entry record = new PbRankingResponse.Entry();
		record.player_name = IMAGE;
		record.position = 1;
		PbRankingResponse records = new PbRankingResponse();
		records.ranking = Collections.singletonList(record);

		MvpPanel[] mvp = new MvpPanel[1];
		PbPanel[] pbs = new PbPanel[1];
		SwingUtilities.invokeAndWait(() ->
		{
			mvp[0] = new MvpPanel();
			mvp[0].updateDropRanking(Arrays.asList(leader, leader), null);
			mvp[0].toggleDropExpansion(IMAGE);
			mvp[0].updateEfficiencyRankings(Arrays.asList(efficient, efficient), null, Collections.emptyList(), null);
			mvp[0].toggleEfficiencyExpansion(IMAGE, MvpCategory.EHB);
			pbs[0] = new PbPanel(() -> { }, category -> { });
			pbs[0].beginRankingRequest(1);
			pbs[0].updateRanking(records, 1);
		});
		assertNoImages(mvp[0]);
		assertNoImages(pbs[0]);
	}

	@Test
	public void tablesListsAndStatusLinesShowServerTextAsText() throws Exception
	{
		MvpMember member = new MvpMember();
		member.playerName = IMAGE;
		MvpManagementPanel[] members = new MvpManagementPanel[1];
		RankRequestsPanel[] requests = new RankRequestsPanel[1];
		BingoPanel[] bingo = new BingoPanel[1];
		JComboBox<?>[] combo = new JComboBox<?>[1];
		SwingUtilities.invokeAndWait(() ->
		{
			members[0] = new MvpManagementPanel(() -> { }, name -> { }, removed -> { });
			requests[0] = new RankRequestsPanel(() -> { }, id -> { }, request -> { }, request -> { });
			bingo[0] = new BingoPanel();
			combo[0] = new JComboBox<>(new String[]{IMAGE});
			LiveOnTheme.plainItems(combo[0]);
		});
		members[0].update(Collections.singletonList(member));
		requests[0].update(Collections.singletonList(new RankRequestsPanel.RankRequest(1, IMAGE, IMAGE, IMAGE)));
		bingo[0].status(IMAGE);
		assertNoImages(members[0]);
		assertNoImages(requests[0]);
		assertNoImages(bingo[0].administration());
		assertNoImages(combo[0]);
	}

	@Test
	public void onlyASecureAddressCanBeOpened() throws Exception
	{
		for (String url : new String[]{"https://www.twitch.tv/milico", "http://example.invalid", "file:///C:/Windows", null})
		{
			LiveOnPanel[] panel = new LiveOnPanel[1];
			LiveChannel channel = new LiveChannel();
			channel.playerName = "Milico";
			channel.url = url;
			channel.online = true;
			SwingUtilities.invokeAndWait(() -> panel[0] = new LiveOnPanel(() -> { }, (name, login) -> { }, id -> { }));
			panel[0].updateOnline(Collections.singletonList(channel));
			SwingUtilities.invokeAndWait(() -> { });
			SwingUtilities.invokeAndWait(() -> assertEquals(url, url != null && url.startsWith("https://"), openButton(panel[0]).isEnabled()));
		}
	}

	private static javax.swing.JButton openButton(Container container)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof javax.swing.JButton && "Abrir".equals(((javax.swing.JButton) child).getText())) return (javax.swing.JButton) child;
			javax.swing.JButton found = child instanceof Container ? openButton((Container) child) : null;
			if (found != null) return found;
		}
		return null;
	}

	@Test
	public void plainTextKeepsLookingTheSame()
	{
		assertEquals(IMAGE, LiveOnTheme.plain(IMAGE).getText());
		assertEquals("Nex & friends", LiveOnTheme.plainTooltip("Nex & friends"));
		assertEquals(null, LiveOnTheme.plainTooltip(null));
		assertEquals("&lt;b&gt; &amp;amp;", LiveOnTheme.escapeHtml("<b> &amp;"));
	}

	private static void assertNoImages(JComponent root) throws Exception
	{
		// The panels fill themselves later on the Swing thread.
		for (int turn = 0; turn < 3; turn++) SwingUtilities.invokeAndWait(() -> { });
		SwingUtilities.invokeAndWait(() -> check(root));
	}

	private static void check(Component component)
	{
		if (component instanceof JComponent)
		{
			JComponent shown = (JComponent) component;
			assertNoImage(shown);
			if (shown.getToolTipText() != null) assertNoImage(new JLabel(shown.getToolTipText()));
		}
		if (component instanceof JTable)
		{
			JTable table = (JTable) component;
			assertTrue(table.getRowCount() > 0);
			for (int column = 0; column < table.getColumnCount(); column++)
				assertNoImage((JComponent) table.prepareRenderer(table.getCellRenderer(0, column), 0, column));
		}
		if (component instanceof JComboBox) checkItems((JComboBox<?>) component);
		if (component instanceof Container) for (Component child : ((Container) component).getComponents()) check(child);
	}

	private static <T> void checkItems(JComboBox<T> combo)
	{
		for (int index = 0; index < combo.getItemCount(); index++)
			assertNoImage((JComponent) combo.getRenderer().getListCellRendererComponent(
				new javax.swing.JList<>(), combo.getItemAt(index), index, false, false));
	}

	private static void assertNoImage(JComponent component)
	{
		View view = (View) component.getClientProperty(BasicHTML.propertyKey);
		if (view == null) return;
		HTMLDocument document = (HTMLDocument) view.getDocument();
		assertFalse("HTML from the server in " + component, document.getIterator(HTML.Tag.IMG).isValid());
	}

	private static List<String> texts(Container container)
	{
		List<String> result = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (child instanceof JLabel && ((JLabel) child).getText() != null) result.add(((JLabel) child).getText());
			if (child instanceof Container) result.addAll(texts((Container) child));
		}
		return result;
	}
}
