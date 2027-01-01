package com.liveon;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

final class ClanTagsPanel extends JPanel
{
	private final JTextField code = new JTextField();
	private final JComboBox<String> color = new JComboBox<>(new String[]{"Dourado", "Vermelho", "Azul", "Verde", "Roxo", "Branco"});
	private final JComboBox<ClanTag> tag = new JComboBox<>();
	private final JTextField rsn = new JTextField();
	private final JButton create = new JButton("Criar etiqueta");
	private final JButton addMember = new JButton("Adicionar membro");
	private final JButton deleteTag = new JButton("Excluir etiqueta");
	private final JButton removeMember = new JButton("Remover membro");
	private final JLabel status = new JLabel(" ");
	private final DefaultTableModel model = new DefaultTableModel(new String[]{"Etiqueta", "Membro"}, 0)
	{
		@Override public boolean isCellEditable(int row, int column) { return false; }
	};
	private final JTable table = new JTable(model);
	private List<Row> rows = new ArrayList<>();

	ClanTagsPanel(Runnable refreshAction, BiConsumer<String, String> createAction,
		BiConsumer<ClanTag, String> addMemberAction, Consumer<ClanTag> deleteTagAction,
		BiConsumer<ClanTag, ClanTagMember> removeMemberAction)
	{
		setLayout(new BorderLayout(5, 5));
		setMinimumSize(new java.awt.Dimension(0, 0));
		setBorder(BorderFactory.createEmptyBorder(7, 5, 7, 5));

		JPanel forms = new JPanel(new GridLayout(0, 1, 3, 3));
		forms.setMinimumSize(new java.awt.Dimension(0, 0));
		JPanel createForm = new JPanel(new GridLayout(0, 1, 3, 3));
		createForm.setMinimumSize(new java.awt.Dimension(0, 0));
		createForm.setBorder(BorderFactory.createTitledBorder("Criar etiqueta"));
		createForm.add(new JLabel("Sigla (máximo 5 caracteres)"));
		createForm.add(code);
		createForm.add(new JLabel("Cor"));
		createForm.add(color);
		create.setBackground(LiveOnTheme.ACTION);
		create.setForeground(Color.WHITE);
		create.addActionListener(event -> createAction.accept(code.getText().trim(), selectedColor()));
		createForm.add(create);

		JPanel memberForm = new JPanel(new GridLayout(0, 1, 3, 3));
		memberForm.setMinimumSize(new java.awt.Dimension(0, 0));
		memberForm.setBorder(BorderFactory.createTitledBorder("Adicionar membro"));
		memberForm.add(new JLabel("Etiqueta"));
		memberForm.add(tag);
		memberForm.add(new JLabel("Nome do membro"));
		memberForm.add(rsn);
		addMember.setBackground(LiveOnTheme.ACTION);
		addMember.setForeground(Color.WHITE);
		addMember.addActionListener(event ->
		{
			ClanTag selected = (ClanTag) tag.getSelectedItem();
			if (selected == null) setStatus("Crie ou selecione uma etiqueta");
			else addMemberAction.accept(selected, rsn.getText().trim());
		});
		memberForm.add(addMember);
		forms.add(createForm);
		forms.add(memberForm);
		add(forms, BorderLayout.NORTH);

		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		LiveOnTheme.plainCells(table);
		LiveOnTheme.plainItems(tag);
		table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
		JScrollPane tableScroll = new JScrollPane(table);
		table.setPreferredScrollableViewportSize(new java.awt.Dimension(200, 120));
		tableScroll.setMinimumSize(new java.awt.Dimension(0, 0));
		tableScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		add(tableScroll, BorderLayout.CENTER);

		JButton refresh = new JButton("Atualizar");
		refresh.addActionListener(event -> refreshAction.run());
		deleteTag.addActionListener(event ->
		{
			ClanTag selected = (ClanTag) tag.getSelectedItem();
			if (selected == null) setStatus("Selecione uma etiqueta");
			else deleteTagAction.accept(selected);
		});
		deleteTag.setToolTipText("Excluir a etiqueta selecionada e suas associações");
		removeMember.addActionListener(event ->
		{
			int selectedRow = table.getSelectedRow();
			if (selectedRow < 0 || selectedRow >= rows.size()) setStatus("Selecione um membro");
			else if (rows.get(selectedRow).member == null) setStatus("Etiqueta sem membros");
			else removeMemberAction.accept(rows.get(selectedRow).tag, rows.get(selectedRow).member);
		});
		removeMember.setToolTipText("Remover o membro selecionado da etiqueta");
		for (JButton button : new JButton[]{refresh, removeMember, deleteTag}) button.setMargin(new java.awt.Insets(2, 0, 2, 0));
		JPanel actions = new JPanel(new GridLayout(2, 2, 0, 3));
		actions.add(refresh);
		actions.add(removeMember);
		actions.add(deleteTag);
		JPanel actionFiller = new JPanel();
		actionFiller.setOpaque(false);
		actions.add(actionFiller);
		JPanel footer = new JPanel(new BorderLayout(3, 3));
		footer.add(actions, BorderLayout.NORTH);
		footer.add(status, BorderLayout.SOUTH);
		add(footer, BorderLayout.SOUTH);
	}

	void update(ClanTagsResponse response)
	{
		SwingUtilities.invokeLater(() ->
		{
			List<ClanTag> tags = response == null || response.tags == null ? new ArrayList<>() : response.tags;
			ClanTag chosen = (ClanTag) tag.getSelectedItem();
			tag.removeAllItems();
			List<Row> updated = new ArrayList<>();
			for (ClanTag clanTag : tags)
			{
				tag.addItem(clanTag);
				// Keep the tag the staff chose: "Excluir" and "Adicionar" act on it.
				if (chosen != null && chosen.id == clanTag.id) tag.setSelectedItem(clanTag);
				// A tag without members also has a table row, so it needs its place in the list.
				if (clanTag.members == null || clanTag.members.isEmpty()) updated.add(new Row(clanTag, null));
				else for (ClanTagMember member : clanTag.members) updated.add(new Row(clanTag, member));
			}
			TableSelection.refill(table, rows, updated, Row::id, () ->
			{
				model.setRowCount(0);
				for (Row row : updated)
					model.addRow(new Object[]{row.tag.code, row.member == null ? "—" : row.member.playerName});
			});
			rows = updated;
			boolean canManage = response != null && response.canManage;
			create.setEnabled(canManage);
			addMember.setEnabled(canManage);
			deleteTag.setEnabled(canManage);
			removeMember.setEnabled(canManage);
			status.setText(canManage ? tags.size() + " etiqueta(s)" : "Somente Owner e Deputy Owner podem alterar");
		});
	}

	void setStatus(String text) { SwingUtilities.invokeLater(() -> status.setText(text)); }
	void clearCode() { SwingUtilities.invokeLater(() -> code.setText("")); }
	void clearMember() { SwingUtilities.invokeLater(() -> rsn.setText("")); }

	private String selectedColor()
	{
		String[] values = {"gold", "red", "blue", "green", "purple", "white"};
		int selected = color.getSelectedIndex();
		return selected < 0 || selected >= values.length ? "gold" : values[selected];
	}

	private static final class Row
	{
		private final ClanTag tag;
		private final ClanTagMember member;
		private Row(ClanTag tag, ClanTagMember member) { this.tag = tag; this.member = member; }
		private Object id() { return tag.id + "/" + (member == null ? "" : member.id); }
	}
}
