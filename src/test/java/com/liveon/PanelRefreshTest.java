package com.liveon;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** New data arrives while the player is using the panel: what was chosen must stay chosen. */
public class PanelRefreshTest
{
	private static final Gson GSON = new Gson();
	private static final String TAGS = "{'canManage':true,'tags':[{'id':1,'code':'VAZIA','members':[]},"
		+ "{'id':2,'code':'PVM','members':[{'id':7,'player_name':'Alvo'},{'id':8,'player_name':'Outro'}]}]}";

	@Test
	public void removesTheMemberOfTheSelectedRow() throws Exception
	{
		List<String> removed = new ArrayList<>();
		ClanTagsPanel panel = tagsPanel(removed, new ArrayList<>());
		panel.update(GSON.fromJson(TAGS, ClanTagsResponse.class));
		JTable table = components(panel, JTable.class).get(0);
		SwingUtilities.invokeAndWait(() ->
		{
			table.setRowSelectionInterval(1, 1);
			button(panel, "Remover membro").doClick(0);
			table.setRowSelectionInterval(0, 0);
			button(panel, "Remover membro").doClick(0);
		});
		assertEquals(Arrays.asList("Alvo"), removed);
	}

	@Test
	public void refreshKeepsTheChosenTagAndMember() throws Exception
	{
		List<String> removed = new ArrayList<>();
		ClanTagsPanel panel = tagsPanel(removed, new ArrayList<>());
		panel.update(GSON.fromJson(TAGS, ClanTagsResponse.class));
		JTable table = components(panel, JTable.class).get(0);
		JComboBox<?> tag = components(panel, JComboBox.class).stream()
			.filter(combo -> combo.getItemAt(0) instanceof ClanTag).findFirst().get();
		SwingUtilities.invokeAndWait(() ->
		{
			tag.setSelectedIndex(1);
			table.setRowSelectionInterval(2, 2);
		});
		// The first tag was deleted meanwhile, so every row moved up.
		panel.update(GSON.fromJson(TAGS.replace("{'id':1,'code':'VAZIA','members':[]},", ""), ClanTagsResponse.class));
		SwingUtilities.invokeAndWait(() -> button(panel, "Remover membro").doClick(0));
		assertEquals("PVM", tag.getSelectedItem().toString());
		assertEquals(Arrays.asList("Outro"), removed);
	}

	@Test
	public void refreshKeepsThePbFiltersAndTheRankingOnScreen() throws Exception
	{
		PbPanel panel = new PbPanel(() -> { }, category -> { });
		List<PbCategory> categories = Arrays.asList(category("Normal Mode", 2), category("Hard Mode", 2),
			category("Hard Mode", 3));
		panel.updateCategories(categories);
		SwingUtilities.invokeAndWait(() ->
		{
			select(panel, "Theatre of Blood");
			select(panel, "Hard Mode");
			select(panel, "3 jogadores");
		});
		panel.beginRankingRequest(1);
		panel.updateRanking(GSON.fromJson("{'ranking':[{'position':1,'player_name':'Alvo','seconds':900}]}",
			PbRankingResponse.class), 1);
		SwingUtilities.invokeAndWait(() -> { });

		panel.updateCategories(categories);
		panel.beginRankingRequest(2);
		SwingUtilities.invokeAndWait(() ->
		{
			assertEquals("Hard Mode", panel.selectedCategory().mode);
			assertEquals(3, panel.selectedCategory().team_size);
			assertTrue(components(panel, JLabel.class).stream().anyMatch(label -> "Alvo".equals(label.getText())));
			select(panel, "2 jogadores");
		});

		// Another category: the old times must not be shown under the new filters.
		panel.beginRankingRequest(3);
		SwingUtilities.invokeAndWait(() -> assertTrue(components(panel, JLabel.class).stream()
			.noneMatch(label -> "Alvo".equals(label.getText()))));
	}

	@Test
	public void newBoardKeepsTheTileChosenByTheStaff() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			BingoPanel panel = new BingoPanel();
			panel.update(board(1, 1, 2, 3));
			JComboBox<?> tiles = components(panel.administration(), JComboBox.class).get(0);
			tiles.setSelectedIndex(1);
			panel.update(board(2, 2, 3));
			assertEquals("#2 · Tile 2", tiles.getSelectedItem());
		});
	}

	private static JsonObject board(int revision, int... ids)
	{
		StringBuilder tiles = new StringBuilder();
		for (int id : ids)
			tiles.append(tiles.length() == 0 ? "" : ",").append("{'id':").append(id).append(",'title':'Tile ")
				.append(id).append("','obtained':0,'total':1,'points':1}");
		return GSON.fromJson("{'revision':" + revision + ",'tiles':[" + tiles + "]}", JsonObject.class);
	}

	private static ClanTagsPanel tagsPanel(List<String> removed, List<String> added)
	{
		return new ClanTagsPanel(() -> { }, (code, color) -> { }, (tag, name) -> added.add(name), tag -> { },
			(tag, member) -> removed.add(member.playerName));
	}

	private static PbCategory category(String mode, int teamSize)
	{
		PbCategory category = new PbCategory();
		category.boss = "Theatre of Blood";
		category.mode = mode;
		category.team_size = teamSize;
		category.time_type = "ROOM";
		return category;
	}

	private static void select(PbPanel panel, String value)
	{
		for (JComboBox<?> combo : components(panel, JComboBox.class))
			for (int index = 0; index < combo.getItemCount(); index++)
				if (value.equals(combo.getItemAt(index))) { combo.setSelectedIndex(index); return; }
		throw new AssertionError(value);
	}

	private static JButton button(Container container, String text)
	{
		return components(container, JButton.class).stream().filter(button -> text.equals(button.getText())).findFirst().get();
	}

	private static <T extends Component> List<T> components(Container container, Class<T> type)
	{
		List<T> found = new ArrayList<>();
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child)) found.add(type.cast(child));
			if (child instanceof Container) found.addAll(components((Container) child, type));
		}
		return found;
	}
}
