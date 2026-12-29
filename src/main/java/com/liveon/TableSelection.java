package com.liveon;

import java.util.List;
import java.util.function.Function;
import javax.swing.JTable;

final class TableSelection
{
	private TableSelection()
	{
	}

	/**
	 * Swing thread. The staff tables are filled again after every refresh: selects the same item, not the same row.
	 * Each list has one item per table row, in the same order.
	 */
	static <T> void refill(JTable table, List<T> before, List<T> after, Function<T, Object> id, Runnable fill)
	{
		int row = table.getSelectedRow();
		Object selected = row >= 0 && row < before.size() ? id.apply(before.get(row)) : null;
		fill.run();
		if (selected == null) return;
		for (int index = 0; index < after.size(); index++)
		{
			if (!selected.equals(id.apply(after.get(index)))) continue;
			table.setRowSelectionInterval(index, index);
			return;
		}
	}
}
