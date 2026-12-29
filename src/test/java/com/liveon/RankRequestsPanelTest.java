package com.liveon;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.util.Arrays;
import java.util.Collections;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class RankRequestsPanelTest
{
	@Test
	public void acceptingARequestDoesNotMoveOrResizeAnything() throws Exception
	{
		RankRequestsPanel panel = new RankRequestsPanel(() -> { }, id -> { }, request -> { }, request -> { });
		RankRequestsPanel.RankRequest request = new RankRequestsPanel.RankRequest(1, "Player", "Tenente", "2026-12-28");
		request.details = Collections.nCopies(12, "✓ Quest cape detectado");
		panel.update(Arrays.asList(request, new RankRequestsPanel.RankRequest(2, "Other", "Cabo", "2026-12-28")));
		String before = layout(panel);

		SwingUtilities.invokeAndWait(() -> find(panel, JTable.class, null).setRowSelectionInterval(0, 0));
		assertEquals(before, layout(panel));

		panel.setStatus("Solicitação aceita");
		assertEquals(before, layout(panel));

		panel.update(Collections.emptyList());
		assertEquals(before, layout(panel));
	}

	private static String layout(RankRequestsPanel panel) throws Exception
	{
		StringBuilder result = new StringBuilder();
		SwingUtilities.invokeAndWait(() ->
		{
			Dimension preferred = panel.getPreferredSize();
			panel.setSize(215, preferred.height);
			layoutTree(panel);
			result.append(preferred.height).append(' ').append(panel.getMinimumSize().height).append(' ')
				.append(SwingUtilities.convertPoint(find(panel, JButton.class, "Aceitar"), 0, 0, panel));
		});
		return result.toString();
	}

	private static void layoutTree(Container container)
	{
		container.invalidate();
		container.doLayout();
		for (Component child : container.getComponents()) if (child instanceof Container) layoutTree((Container) child);
	}

	private static <T extends Component> T find(Container container, Class<T> type, String text)
	{
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child) && (text == null || text.equals(((JButton) child).getText()))) return type.cast(child);
			T found = child instanceof Container ? find((Container) child, type, text) : null;
			if (found != null) return found;
		}
		return null;
	}
}
