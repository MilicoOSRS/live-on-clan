package com.liveon;

import com.google.gson.annotations.SerializedName;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

final class RankRequestsPanel extends JPanel
{
	private static final String NO_SELECTION = "Selecione um pedido para ver os dados.";
	private final JTable requestsTable;
	private final DefaultTableModel tableModel;
	private final JLabel statusLabel;
	private final JTextArea activityLog = new JTextArea(7, 20);
	private final JTextArea details = new JTextArea();
	private java.util.List<RankRequest> currentRequests = new java.util.ArrayList<>();

	RankRequestsPanel(Runnable refreshAction, java.util.function.Consumer<Integer> deleteAction, java.util.function.Consumer<RankRequest> confirmAction, java.util.function.Consumer<RankRequest> declineAction)
	{
		setLayout(new BorderLayout(5, 5));
		setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

		JPanel header = new JPanel(new BorderLayout(5, 5));
		// Its own line, always there: a message neither gets cut by the button nor moves the list.
		statusLabel = new JLabel(" ");
		header.add(statusLabel, BorderLayout.SOUTH);
		JButton refresh = new JButton("Atualizar");
		refresh.addActionListener(event -> refreshAction.run());
		header.add(refresh, BorderLayout.EAST);
		add(header, BorderLayout.NORTH);

		tableModel = new DefaultTableModel(new String[]{"Jogador", "Rank", "Data"}, 0)
		{
			@Override
			public boolean isCellEditable(int row, int column)
			{
				return false;
			}
		};
		requestsTable = new JTable(tableModel);
		LiveOnTheme.plainCells(requestsTable);
		requestsTable.getColumnModel().getColumn(1).setCellRenderer(LiveOnTheme.plain(new DefaultTableCellRenderer()
		{
			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column)
			{
				JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
				String rankName = value == null ? "" : value.toString();
				label.setText(rankName);
				label.setIcon(RankVisuals.rankIconFor(rankName));
				return label;
			}
		}));
		// Names have up to 12 characters and must fit whole.
		int[] widths = {88, 81, 45};
		for (int column = 0; column < widths.length; column++)
			requestsTable.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
		requestsTable.setPreferredScrollableViewportSize(new Dimension(220, 100));
		JScrollPane scrollPane = new JScrollPane(requestsTable);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		add(scrollPane, BorderLayout.CENTER);
		requestsTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
		requestsTable.getSelectionModel().addListSelectionListener(event -> showDetails());
		details.setEditable(false);
		details.setLineWrap(true);
		details.setWrapStyleWord(true);
		details.setText(NO_SELECTION);
		// Always the same height: the page must not move when a request is selected, accepted or reloaded.
		JScrollPane detailsScrollPane = new JScrollPane(details);
		detailsScrollPane.setBorder(BorderFactory.createTitledBorder("Dados do pedido"));
		detailsScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		detailsScrollPane.setPreferredSize(new Dimension(220, 165));

		JPanel actions = new JPanel(new GridLayout(1, 3, 3, 0));
		JButton confirm = new JButton("Aceitar");
		confirm.setMargin(new java.awt.Insets(3, 2, 3, 2));
		confirm.setBackground(LiveOnTheme.ACTION);
		confirm.setForeground(Color.WHITE);
		confirm.setToolTipText("Aceitar solicitação selecionada");
		confirm.addActionListener(event ->
		{
			int selectedRow = requestsTable.getSelectedRow();
			if (selectedRow >= 0 && selectedRow < currentRequests.size())
			{
				confirmAction.accept(currentRequests.get(selectedRow));
			}
			else
			{
				setStatus("Selecione uma solicitação");
			}
		});
		JButton delete = new JButton("Excluir");
		delete.setMargin(new java.awt.Insets(3, 2, 3, 2));
		delete.setToolTipText("Excluir solicitação selecionada");
		delete.addActionListener(event ->
		{
			int selectedRow = requestsTable.getSelectedRow();
			if (selectedRow >= 0 && selectedRow < currentRequests.size())
			{
				deleteAction.accept(currentRequests.get(selectedRow).id);
			}
			else
			{
				setStatus("Selecione uma solicitação");
			}
		});
		JButton decline = new JButton("Recusar");
		decline.setMargin(new java.awt.Insets(3, 2, 3, 2));
		decline.setToolTipText("Recusar solicitação selecionada");
		decline.addActionListener(event ->
		{
			int selectedRow = requestsTable.getSelectedRow();
			if (selectedRow >= 0 && selectedRow < currentRequests.size())
			{
				declineAction.accept(currentRequests.get(selectedRow));
			}
			else
			{
				setStatus("Selecione uma solicitação");
			}
		});
		actions.add(confirm);
		actions.add(decline);
		actions.add(delete);

		activityLog.setEditable(false);
		activityLog.setLineWrap(true);
		activityLog.setWrapStyleWord(true);
		JScrollPane activityScrollPane = new JScrollPane(activityLog);
		activityScrollPane.setBorder(BorderFactory.createTitledBorder("Atualizações recentes"));
		activityScrollPane.setPreferredSize(new Dimension(220, 105));

		JPanel footer = new JPanel(new BorderLayout(5, 5));
		JPanel selected = new JPanel(new BorderLayout(5, 5));
		selected.add(detailsScrollPane, BorderLayout.CENTER);
		selected.add(actions, BorderLayout.NORTH);
		footer.add(selected, BorderLayout.NORTH);
		footer.add(activityScrollPane, BorderLayout.CENTER);
		add(footer, BorderLayout.SOUTH);
	}

	void update(List<RankRequest> requests)
	{
		SwingUtilities.invokeLater(() ->
		{
			// The list is reloaded every few seconds: keep the request the staff is looking at selected.
			int selectedRow = requestsTable.getSelectedRow();
			int selectedId = selectedRow >= 0 && selectedRow < currentRequests.size() ? currentRequests.get(selectedRow).id : -1;
			tableModel.setRowCount(0);
			currentRequests = new java.util.ArrayList<>(requests);
			for (RankRequest req : requests)
			{
				tableModel.addRow(new Object[]{req.playerName, req.rankName, formatDate(req.createdAt)});
			}
			for (int row = 0; row < currentRequests.size(); row++)
				if (currentRequests.get(row).id == selectedId) requestsTable.setRowSelectionInterval(row, row);
			showDetails();
			// Do not display total count next to refresh button; keep statusLabel for transient messages
			setStatusText("");
		});
	}

	private void showDetails()
	{
		int row = requestsTable.getSelectedRow();
		String text = row >= 0 && row < currentRequests.size() ? detailsText(currentRequests.get(row)) : "";
		String shown = row < 0 ? NO_SELECTION : text.isEmpty() ? "Pedido sem dados." : text;
		// The list is reloaded every few seconds: keep the scroll position of unchanged data.
		if (shown.equals(details.getText())) return;
		details.setText(shown);
		details.setCaretPosition(0);
	}

	static String detailsText(RankRequest request)
	{
		StringBuilder text = new StringBuilder();
		if (request.ehbRequired > 0)
			text.append(RankEhb.requirement(request.ehb == null ? -1 : request.ehb, request.ehbRequired)
				.replaceFirst(" — .*", ""));
		if (request.details != null)
		{
			for (String line : request.details)
			{
				// The EHB above comes from the clan server; the one in the list was sent by the player.
				if (line == null || line.matches("^. EHB.*")) continue;
				if (text.length() > 0) text.append('\n');
				text.append(line);
			}
		}
		return text.toString();
	}

	void setStatus(String text)
	{
		SwingUtilities.invokeLater(() -> setStatusText(text));
	}

	private void setStatusText(String text)
	{
		statusLabel.setText(text == null || text.isEmpty() ? " " : text);
	}

	void updateActivity(List<RankRequestActivity> activities)
	{
		SwingUtilities.invokeLater(() ->
		{
			StringBuilder text = new StringBuilder();
			for (RankRequestActivity activity : activities)
			{
				String decision = "ACCEPTED".equalsIgnoreCase(activity.decision) ? "ACEITO" : "RECUSADO";
				text.append(activity.playerName)
					.append(" / ").append(activity.rankName)
					.append(" — ").append(decision)
					.append(" por ").append(activity.staffName)
					.append('\n');
			}
			activityLog.setText(text.toString());
			activityLog.setCaretPosition(0);
		});
	}

	private static String formatDate(String isoDate)
	{
		try
		{
			if (isoDate == null || isoDate.isEmpty()) return "";
			return isoDate.substring(5, 10); // MM-DD
		}
		catch (Exception e)
		{
			return isoDate;
		}
	}

	static final class RankRequest
	{
		int id;
		@SerializedName("player_name")
		String playerName;
		@SerializedName("rank_name")
		String rankName;
		@SerializedName("created_at")
		String createdAt;
		List<String> details;
		Integer ehb;
		@SerializedName("ehb_required")
		int ehbRequired;

		RankRequest() { }

		RankRequest(int id, String playerName, String rankName, String createdAt)
		{
			this.id = id;
			this.playerName = playerName;
			this.rankName = rankName;
			this.createdAt = createdAt;
		}
	}

	static final class RankRequestActivity
	{
		@SerializedName("player_name")
		String playerName;
		@SerializedName("rank_name")
		String rankName;
		String decision;
		@SerializedName("staff_name")
		String staffName;
	}
}
