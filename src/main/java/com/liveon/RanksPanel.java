package com.liveon;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** The player's rank, what can be asked for now and what is missing for the next one. */
final class RanksPanel extends JPanel
{
	private static final int TEXT_WIDTH = 185;
	private static final int ICON_SIZE = 15;

	private final Runnable refreshAction;
	private final Runnable requestAction;
	private final JPanel content = new JPanel();
	private final JPanel status = column();
	private final Map<String, JLabel> rowNames = new HashMap<>();
	private RankView view;
	private String shown = "";
	private String candidate = "";
	private boolean requestPending;
	private int cooldownSeconds;
	private boolean allRanksOpen;
	private String openRank = "";

	RanksPanel(Runnable refreshAction, Runnable requestAction)
	{
		this.refreshAction = refreshAction;
		this.requestAction = requestAction;
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		add(content, BorderLayout.NORTH);
		render();
	}

	void update(RankView next)
	{
		SwingUtilities.invokeLater(() ->
		{
			view = next;
			render();
		});
	}

	void setRankRequestState(boolean pending, int seconds)
	{
		SwingUtilities.invokeLater(() ->
		{
			requestPending = pending;
			cooldownSeconds = Math.max(0, seconds);
			render();
		});
	}

	void setStatus(String text)
	{
		SwingUtilities.invokeLater(() -> showStatus(text, LiveOnTheme.TEXT_MUTED));
	}

	void setStatusSuccess(String text)
	{
		SwingUtilities.invokeLater(() -> showStatus(text, LiveOnTheme.GREEN));
	}

	private void showStatus(String text, Color color)
	{
		status.removeAll();
		if (text != null && !text.trim().isEmpty()) AgendaSection.line(status, text, false, color, TEXT_WIDTH);
		status.revalidate();
		status.repaint();
	}

	/** The rank that the button asks for, or empty. */
	String getCurrentRank()
	{
		return candidate;
	}

	private void render()
	{
		String signature = signature();
		if (signature.equals(shown)) return;
		shown = signature;
		candidate = "";
		content.removeAll();
		rowNames.clear();
		if (view == null)
		{
			JPanel card = column();
			AgendaSection.line(card, "Entre em um mundo normal para ver seu rank.", false, LiveOnTheme.TEXT_MUTED, TEXT_WIDTH);
			finish(card);
		}
		else
		{
			identity();
			numbers();
			body();
		}
		status.setAlignmentX(LEFT_ALIGNMENT);
		content.add(status);
		content.revalidate();
		content.repaint();
	}

	/** Items and levels change all the time while playing: only a real difference draws again. */
	private String signature()
	{
		if (view == null) return "none";
		StringBuilder text = new StringBuilder().append(view.account).append('|').append(view.clanRank).append('|')
			.append(view.clanIcon != null).append(view.bestIcon != null).append(view.nextIcon != null).append('|')
			.append(requestPending).append(cooldownSeconds).append('|').append(allRanksOpen).append(openRank).append('|')
			.append(view.best).append('|').append(view.rules.bankKnown).append('|')
			.append(view.rules.ehb).append('|').append(view.rules.combatPoints).append('|').append(view.rules.totalLevel)
			.append('|').append(view.rules.logged).append('/').append(view.rules.logSlots);
		for (String rank : RankRules.RANKS)
			for (RankRules.Requirement requirement : view.rules.requirements(rank))
				text.append('|').append(requirement.state).append(requirement.value);
		return text.toString();
	}

	private void body()
	{
		int current = RankRules.index(view.clanRank);
		String name = view.clanRank.toLowerCase(Locale.ROOT);
		if (name.contains("não identificado"))
		{
			notice("Rank não encontrado", "Confira no jogo se este personagem está no clã.");
			return;
		}
		if (name.isEmpty() || name.contains("carregando"))
		{
			notice("Esperando o Clan Chat", "Seu rank aparece assim que o jogo carregar o clã.");
			return;
		}
		if (current == RankRules.GENERAL)
		{
			notice("Rank máximo", "Parabéns! Você chegou ao topo do clã.");
			return;
		}
		if (current < 0)
		{
			notice("Cargo especial", "Para mudar de rank, fale com a staff pelo Discord.");
			if (view.rules.bankKnown) allRanks(current);
			return;
		}
		boolean available = RankRules.index(view.best) > current;
		if (!view.rules.bankKnown) bankCard();
		if (available) availableCard();
		if (view.rules.bankKnown && !view.next.isEmpty()) nextCard(available, current);
		allRanks(current);
	}

	private void identity()
	{
		JPanel names = column();
		AgendaSection.line(names, view.account.isEmpty() ? "Jogador" : view.account, true, LiveOnTheme.TEXT, TEXT_WIDTH - 45);
		AgendaSection.line(names, displayedRank(view.clanRank), false, LiveOnTheme.TEXT_MUTED, TEXT_WIDTH - 45);
		JButton refresh = new JButton(new RefreshIcon());
		refresh.setToolTipText("Atualizar agora");
		refresh.setMargin(new Insets(2, 4, 2, 4));
		refresh.setFocusable(false);
		refresh.addActionListener(event ->
		{
			showStatus("Atualizado.", LiveOnTheme.TEXT_MUTED);
			Component shownNow = status.getComponent(0);
			Timer clear = new Timer(3000, done ->
			{
				// Another message may have taken its place.
				if (status.getComponentCount() > 0 && status.getComponent(0) == shownNow) showStatus("", LiveOnTheme.TEXT_MUTED);
			});
			clear.setRepeats(false);
			clear.start();
			refreshAction.run();
		});
		JPanel corner = new JPanel(new BorderLayout());
		corner.setOpaque(false);
		corner.add(refresh, BorderLayout.NORTH);
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setOpaque(false);
		row.setBorder(BorderFactory.createEmptyBorder(3, 4, 7, 0));
		row.add(new JLabel(icon(view.clanIcon, view.clanRank)), BorderLayout.WEST);
		row.add(names, BorderLayout.CENTER);
		row.add(corner, BorderLayout.EAST);
		content.add(fixed(row));
	}

	/** The numbers that the ranks are made of, also when the next rank does not ask for them. */
	private void numbers()
	{
		RankRules rules = view.rules;
		JPanel grid = new JPanel(new GridLayout(2, 2, 8, 5));
		grid.add(number("EHB", rules.ehb, "", "buscando"));
		grid.add(number("Pontos de CA", rules.combatPoints, "", "carregando"));
		grid.add(number("Total level", rules.totalLevel > 0 ? rules.totalLevel : -1, "", "carregando"));
		grid.add(number("Collection Log", rules.logSlots > 0 ? rules.logged : -1, "/" + rules.logSlots, "abra o log"));
		finish(grid);
	}

	private static JPanel number(String name, int value, String suffix, String unknown)
	{
		JPanel cell = column();
		cell.add(text(name, LiveOnTheme.TEXT_MUTED));
		cell.add(value < 0 ? text(unknown, LiveOnTheme.TEXT_FAINT) : text(value + suffix, LiveOnTheme.TEXT));
		return cell;
	}

	private void notice(String title, String text)
	{
		JPanel card = column();
		AgendaSection.line(card, title, true, LiveOnTheme.TEXT, TEXT_WIDTH);
		AgendaSection.line(card, text, false, LiveOnTheme.TEXT_MUTED, TEXT_WIDTH);
		finish(card);
	}

	private void bankCard()
	{
		JPanel card = column();
		AgendaSection.line(card, "Abra seu banco uma vez", true, LiveOnTheme.GOLD, TEXT_WIDTH);
		AgendaSection.line(card, "É só isso. O plugin confere seus itens sozinho.", false, LiveOnTheme.TEXT_MUTED, TEXT_WIDTH);
		finish(card);
	}

	private void availableCard()
	{
		candidate = view.best;
		JPanel card = column();
		AgendaSection.line(card, requestPending ? "Pedido enviado para a staff" : "Você já pode pedir", false, LiveOnTheme.GREEN, TEXT_WIDTH);
		card.add(fixed(rankTitle(view.best, view.bestIcon, null)));
		JButton request = new JButton(requestPending ? "Aguardando aprovação"
			: cooldownSeconds > 0 ? "Aguarde " + Math.max(1, (cooldownSeconds + 59) / 60) + " min" : "Solicitar " + view.best);
		request.setEnabled(!requestPending && cooldownSeconds == 0);
		request.setToolTipText(requestPending ? "A staff ainda vai analisar"
			: cooldownSeconds > 0 ? "Um pedido seu foi resolvido há pouco" : "Enviar o pedido para a staff");
		if (request.isEnabled())
		{
			request.setBackground(LiveOnTheme.ACTION);
			request.setForeground(Color.WHITE);
		}
		request.setFocusable(false);
		request.addActionListener(event -> requestAction.run());
		JPanel holder = new JPanel(new BorderLayout());
		holder.setOpaque(false);
		holder.setBorder(BorderFactory.createEmptyBorder(4, 0, 2, 0));
		holder.add(request, BorderLayout.CENTER);
		card.add(fixed(holder));
		finish(card);
	}

	private void nextCard(boolean available, int current)
	{
		List<RankRules.Requirement> requirements = view.rules.requirements(view.next);
		int[] progress = RankRules.progress(requirements);
		JPanel card = column();
		AgendaSection.line(card, "Próximo rank", false, LiveOnTheme.TEXT_MUTED, TEXT_WIDTH);
		card.add(fixed(rankTitle(view.next, view.nextIcon, progress[0] + " de " + progress[1])));
		card.add(new Bar(progress[0], progress[1], LiveOnTheme.GREEN));
		requirements(card, requirements, TEXT_WIDTH);
		if (current == 0 && !available)
			AgendaSection.line(card, "O rank Soldado vem sozinho após 30 dias no clã.", false, LiveOnTheme.TEXT_FAINT, TEXT_WIDTH);
		finish(card);
	}

	private void allRanks(int current)
	{
		JPanel card = column();
		card.add(fixed(clickable("", "Todos os ranks", allRanksOpen ? "-" : "+", LiveOnTheme.TEXT, LiveOnTheme.TEXT_MUTED, false,
			() -> allRanksOpen = !allRanksOpen)));
		if (allRanksOpen)
		{
			for (int index = RankRules.FIRST_REQUESTED; index < RankRules.RANKS.size(); index++)
			{
				String rank = RankRules.RANKS.get(index);
				List<RankRules.Requirement> requirements = view.rules.requirements(rank);
				if (rank.equals(openRank))
				{
					card.add(openedRank(rank, requirements));
					continue;
				}
				int[] progress = RankRules.progress(requirements);
				boolean done = progress[0] == progress[1];
				card.add(fixed(clickable(rank, rank + (index == current ? " (seu rank)" : ""), done ? "✓" : progress[0] + " de " + progress[1],
					openRank.isEmpty() ? LiveOnTheme.TEXT : LiveOnTheme.TEXT_MUTED,
					done ? LiveOnTheme.GREEN : LiveOnTheme.TEXT_MUTED, true, () -> openRank = rank)));
			}
		}
		finish(card);
	}

	/** Stands out from the list, so that its requirements are not mistaken for other ranks. */
	private JPanel openedRank(String rank, List<RankRules.Requirement> requirements)
	{
		int[] progress = RankRules.progress(requirements);
		JPanel block = new Highlight();
		JPanel title = new JPanel(new BorderLayout(6, 0));
		title.setOpaque(false);
		JLabel name = AgendaSection.label(rank, true);
		name.setForeground(LiveOnTheme.TEXT);
		title.add(name, BorderLayout.CENTER);
		title.add(text(progress[0] + " de " + progress[1], LiveOnTheme.TEXT_MUTED), BorderLayout.EAST);
		onClick(title, rank, name, () -> openRank = "");
		block.add(fixed(title));
		block.add(new Bar(progress[0], progress[1], LiveOnTheme.GREEN));
		requirements(block, requirements, TEXT_WIDTH - 20);
		JPanel holder = new JPanel(new BorderLayout());
		holder.setOpaque(false);
		holder.setBorder(BorderFactory.createEmptyBorder(3, 0, 5, 0));
		holder.add(block, BorderLayout.CENTER);
		return fixed(holder);
	}

	/** What is missing comes first. In a group of alternatives, one that is met hides the others. */
	private static void requirements(JPanel card, List<RankRules.Requirement> requirements, int width)
	{
		List<RankRules.Requirement> missing = new ArrayList<>();
		List<RankRules.Requirement> done = new ArrayList<>();
		List<RankRules.Requirement> alternatives = new ArrayList<>();
		for (RankRules.Requirement requirement : requirements)
		{
			if (requirement.state == RankRules.State.DONE) done.add(requirement);
			else if (requirement.alternative) alternatives.add(requirement);
			else missing.add(requirement);
		}
		if (done.stream().anyMatch(requirement -> requirement.alternative)) alternatives.clear();
		for (RankRules.Requirement requirement : missing)
		{
			card.add(requirement(requirement, width));
			if (requirement.needed == 0) continue;
			card.add(new Bar(requirement.reached, requirement.needed, LiveOnTheme.GOLD));
			int left = requirement.needed - requirement.reached;
			AgendaSection.line(card, left == 1 ? "Falta 1 ponto" : "Faltam " + left + " pontos", false, LiveOnTheme.TEXT_MUTED, width);
			card.add(Box.createVerticalStrut(4));
		}
		if (!alternatives.isEmpty())
		{
			// Set apart by a step to the right, so that the title is not read as one more item.
			JPanel group = column();
			group.setBorder(BorderFactory.createEmptyBorder(0, 10, 3, 0));
			for (RankRules.Requirement requirement : alternatives) group.add(requirement(requirement, width - 10));
			JPanel title = new JPanel(new BorderLayout());
			title.setOpaque(false);
			title.setBorder(BorderFactory.createEmptyBorder(3, 0, 1, 0));
			title.add(text(missing.isEmpty() ? "Falta só um destes:" : "E mais um destes:", LiveOnTheme.TEXT_MUTED), BorderLayout.CENTER);
			card.add(fixed(title));
			card.add(fixed(group));
		}
		for (RankRules.Requirement requirement : done) card.add(requirement(requirement, width));
	}

	/** Red cross: missing. Yellow number: on the way. Green check: done, with the number reached. */
	private static JPanel requirement(RankRules.Requirement requirement, int width)
	{
		boolean done = requirement.state == RankRules.State.DONE;
		boolean absent = !done && "falta".equals(requirement.value);
		boolean below = requirement.state == RankRules.State.UNKNOWN;
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
		JPanel names = column();
		row.add(names, BorderLayout.CENTER);
		JPanel marks = new JPanel(new BorderLayout(6, 0));
		marks.setOpaque(false);
		if (!below)
		{
			if (done) marks.add(text("✓", LiveOnTheme.GREEN), BorderLayout.EAST);
			if (absent) marks.add(text("✕", LiveOnTheme.RED), BorderLayout.EAST);
			else if (!requirement.value.isEmpty())
			{
				JLabel number = text(requirement.value, done ? LiveOnTheme.TEXT_MUTED : LiveOnTheme.GOLD);
				marks.add(number, BorderLayout.CENTER);
				// What was needed no longer matters when there is no room for it.
				if (done && text(requirement.label, LiveOnTheme.TEXT).getPreferredSize().width + 6 + marks.getPreferredSize().width > width)
					number.setText(requirement.value.split("/")[0]);
			}
			row.add(marks, BorderLayout.EAST);
		}
		AgendaSection.line(names, requirement.label, false, LiveOnTheme.TEXT, below ? width : width - 6 - marks.getPreferredSize().width);
		// An instruction does not fit beside the name.
		if (below) AgendaSection.line(names, requirement.value, false, LiveOnTheme.GOLD, width - 10);
		return fixed(row);
	}

	private static JPanel rankTitle(String rank, Icon icon, String progress)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		row.add(new JLabel(icon(icon, rank)), BorderLayout.WEST);
		JLabel name = AgendaSection.label(rank, true);
		name.setForeground(LiveOnTheme.TEXT);
		row.add(name, BorderLayout.CENTER);
		if (progress != null) row.add(text(progress, LiveOnTheme.TEXT_MUTED), BorderLayout.EAST);
		return row;
	}

	private JPanel clickable(String key, String name, String value, Color nameColor, Color valueColor, boolean line, Runnable action)
	{
		JPanel row = line ? line() : new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		JLabel label = text(name, nameColor);
		row.add(label, BorderLayout.CENTER);
		row.add(text(value, valueColor), BorderLayout.EAST);
		onClick(row, key, label, action);
		return row;
	}

	private void onClick(JPanel row, String key, JLabel name, Runnable action)
	{
		rowNames.put(key, name);
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		row.addMouseListener(new MouseAdapter()
		{
			@Override public void mousePressed(MouseEvent event)
			{
				if (!SwingUtilities.isLeftMouseButton(event)) return;
				int before = heightInView(key);
				action.run();
				render();
				keepInPlace(key, before);
			}
		});
	}

	private int heightInView(String key)
	{
		JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
		JLabel name = rowNames.get(key);
		return viewport == null || name == null ? 0 : SwingUtilities.convertPoint(name, 0, 0, viewport).y;
	}

	/** Another rank that closes above would pull the clicked one away from the mouse. */
	private void keepInPlace(String key, int before)
	{
		JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
		if (viewport == null || viewport.getParent() == null) return;
		viewport.getParent().validate();
		int y = viewport.getViewPosition().y + heightInView(key) - before;
		int last = Math.max(0, viewport.getView().getHeight() - viewport.getHeight());
		viewport.setViewPosition(new Point(0, Math.max(0, Math.min(last, y))));
	}

	/** A thin line separates it from the one above. */
	private static JPanel line()
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1, 0, 0, 0, LiveOnTheme.DIVIDER),
			BorderFactory.createEmptyBorder(4, 0, 4, 0)));
		return row;
	}

	private static JPanel column()
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setOpaque(false);
		return panel;
	}

	private static JLabel text(String value, Color color)
	{
		JLabel label = AgendaSection.label(value, false);
		label.setForeground(color);
		return label;
	}

	private void finish(JPanel card)
	{
		card.setOpaque(true);
		// Darker than the page, or the blocks would run into each other.
		card.setBackground(LiveOnTheme.BACKGROUND);
		LiveOnTheme.roundCard(card, null, new Insets(7, 8, 6, 8));
		content.add(fixed(card));
		content.add(Box.createVerticalStrut(6));
	}

	/** As wide as the panel, only as tall as it needs. */
	private static JPanel fixed(JPanel panel)
	{
		panel.setAlignmentX(LEFT_ALIGNMENT);
		panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
		return panel;
	}

	/** The special titles have another name in the clan. */
	static String displayedRank(String rank)
	{
		int index = RankRules.index(rank);
		if (index >= 0) return RankRules.RANKS.get(index);
		switch (rank == null ? "" : rank.trim().toLowerCase(Locale.ROOT))
		{
			case "": return "Rank não identificado";
			case "completionist": return "Diary 50%+";
			case "quester": return "Diary 100%";
			case "beast": return "Colaborador";
			case "berserker": return "MVP EHB";
			case "skiller": return "MVP EHP";
			case "gold": return "MVP Drops";
			default: return rank;
		}
	}

	private static Icon icon(Icon supplied, String rank)
	{
		Icon icon = supplied != null ? supplied : RankVisuals.rankIconFor(rank);
		return icon == null ? new Dot(RankVisuals.rankColor(rank)) : new ScaledIcon(icon);
	}

	/** Paints itself because a card clears the background of what is inside it. */
	private static final class Highlight extends JPanel
	{
		private Highlight()
		{
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 7));
		}

		@Override protected void paintComponent(Graphics graphics)
		{
			graphics.setColor(LiveOnTheme.DIVIDER);
			graphics.fillRect(0, 0, getWidth(), getHeight());
			graphics.setColor(LiveOnTheme.GOLD);
			graphics.fillRect(0, 0, 3, getHeight());
		}
	}

	private static final class Bar extends JPanel
	{
		private final int done;
		private final int total;
		private final Color color;

		private Bar(int done, int total, Color color)
		{
			this.color = color;
			this.done = done;
			this.total = Math.max(1, total);
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
			setPreferredSize(new Dimension(10, 13));
			setMaximumSize(new Dimension(Integer.MAX_VALUE, 13));
		}

		@Override protected void paintComponent(Graphics graphics)
		{
			Graphics2D g = (Graphics2D) graphics.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setColor(LiveOnTheme.CARD_EDGE);
			g.fillRoundRect(0, 3, getWidth(), 5, 5, 5);
			g.setColor(color);
			if (done > 0) g.fillRoundRect(0, 3, getWidth() * done / total, 5, 5, 5);
			g.dispose();
		}
	}

	private static final class RefreshIcon implements Icon
	{
		@Override public void paintIcon(Component component, Graphics graphics, int x, int y)
		{
			Graphics2D g = (Graphics2D) graphics.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setColor(LiveOnTheme.TEXT_MUTED);
			g.setStroke(new BasicStroke(1.6f));
			g.drawArc(x + 2, y + 2, 9, 9, 60, 290);
			g.fillPolygon(new int[]{x + 8, x + 13, x + 12}, new int[]{y + 4, y + 5, y}, 3);
			g.dispose();
		}

		@Override public int getIconWidth() { return 14; }
		@Override public int getIconHeight() { return 14; }
	}

	private static final class ScaledIcon implements Icon
	{
		private final Icon source;
		private final double scale;

		private ScaledIcon(Icon source)
		{
			this.source = source;
			scale = Math.min(1, Math.min((double) ICON_SIZE / Math.max(1, source.getIconWidth()),
				(double) ICON_SIZE / Math.max(1, source.getIconHeight())));
		}

		@Override public void paintIcon(Component component, Graphics graphics, int x, int y)
		{
			Graphics2D scaled = (Graphics2D) graphics.create();
			scaled.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			scaled.translate(x, y);
			scaled.scale(scale, scale);
			source.paintIcon(component, scaled, 0, 0);
			scaled.dispose();
		}

		@Override public int getIconWidth() { return (int) Math.ceil(source.getIconWidth() * scale); }
		@Override public int getIconHeight() { return (int) Math.ceil(source.getIconHeight() * scale); }
	}

	private static final class Dot implements Icon
	{
		private final Color color;

		private Dot(Color color) { this.color = color; }

		@Override public void paintIcon(Component component, Graphics graphics, int x, int y)
		{
			graphics.setColor(color);
			graphics.fillOval(x + 3, y + 3, 9, 9);
		}

		@Override public int getIconWidth() { return ICON_SIZE; }
		@Override public int getIconHeight() { return ICON_SIZE; }
	}
}
