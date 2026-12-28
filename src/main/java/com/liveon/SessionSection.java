package com.liveon;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import net.runelite.client.util.AsyncBufferedImage;

/** "Sua sessão" on the home tab, while playing and after leaving the game: totals first, then the best moments, then the kills. */
final class SessionSection extends JPanel
{
	private static final int ICON_WIDTH = 36;
	private static final int CARD_WIDTH = AgendaSection.TEXT_WIDTH;

	private SessionSummary.Snapshot shown;
	private boolean minimized;

	SessionSection()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setAlignmentX(LEFT_ALIGNMENT);
		setOpaque(false);
		setVisible(false);
	}

	/** Null hides it. Swing thread. */
	void show(SessionSummary.Snapshot session)
	{
		if (session == null ? shown == null : shown != null && session.sameAs(shown)) return;
		shown = session;
		render();
	}

	private void render()
	{
		SessionSummary.Snapshot session = shown;
		removeAll();
		setVisible(session != null);
		if (session != null)
		{
			add(header(session.time));
			add(totals(session));
			add(Box.createVerticalStrut(4));
			if (!minimized) details(session);
			add(Box.createVerticalStrut(10));
		}
		revalidate();
		repaint();
	}

	private void details(SessionSummary.Snapshot session)
	{
		highlights(session);
		kills(session);
		collectionLog(session);
		skills(session);
	}

	private JPanel header(String time)
	{
		JLabel title = LiveOnTheme.sectionTitle("Sua sessão");
		title.setForeground(LiveOnTheme.GREEN);
		JLabel played = text(time, false, LiveOnTheme.TEXT_MUTED);
		played.setBorder(BorderFactory.createEmptyBorder(2, 6, 5, 0));
		JButton close = new JButton(minimized ? "+" : "-");
		close.setToolTipText(minimized ? "Mostrar os detalhes" : "Mostrar só os totais");
		close.setMargin(new Insets(0, 6, 0, 6));
		close.setFocusable(false);
		close.setBorderPainted(false);
		close.setContentAreaFilled(false);
		close.setForeground(LiveOnTheme.TEXT_MUTED);
		close.addActionListener(event ->
		{
			minimized = !minimized;
			render();
		});
		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		header.add(title, BorderLayout.WEST);
		header.add(played, BorderLayout.CENTER);
		header.add(close, BorderLayout.EAST);
		return fixed(header);
	}

	private static JPanel totals(SessionSummary.Snapshot session)
	{
		JPanel totals = new JPanel(new GridLayout(1, 3, 4, 0));
		totals.setOpaque(false);
		totals.add(total(session.xp, "XP", LiveOnTheme.TEXT));
		totals.add(total(session.dropValue, "Drops", LiveOnTheme.ORANGE));
		JPanel last = session.ehb == null ? total(session.kills, "Kills", LiveOnTheme.TEXT) : total(session.ehb, "EHB", LiveOnTheme.GREEN);
		if (session.ehb != null) last.setToolTipText("Horas eficientes de boss, pelas taxas do Wise Old Man");
		totals.add(last);
		return fixed(totals);
	}

	private static JPanel total(String value, String name, Color color)
	{
		JPanel tile = new JPanel();
		tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
		tile.setBackground(LiveOnTheme.BACKGROUND);
		// Zero is not news: it stays quiet.
		for (JLabel label : new JLabel[]{text(value, true, "0".equals(value) ? LiveOnTheme.TEXT_FAINT : color),
			text(name, false, LiveOnTheme.TEXT_MUTED)})
		{
			label.setAlignmentX(Component.CENTER_ALIGNMENT);
			tile.add(label);
		}
		LiveOnTheme.roundCard(tile, null, new Insets(6, 2, 6, 2));
		return tile;
	}

	private void highlights(SessionSummary.Snapshot session)
	{
		if (!session.pet && session.pbs.isEmpty() && session.drops.isEmpty()) return;
		JPanel card = card("Destaques");
		if (session.pet)
			highlight(card, session.petIcon == null ? new JLabel(star(LiveOnTheme.GOLD)) : itemIcon(session.petIcon),
				session.petName == null ? "Pet" : session.petName, "Veio pet!", LiveOnTheme.GOLD);
		for (SessionSummary.Drop drop : session.drops)
		{
			highlight(card, itemIcon(drop.icon), drop.name, SessionSummary.amount(drop.value), LiveOnTheme.ORANGE);
		}
		for (SessionSummary.Record pb : session.pbs)
			highlight(card, new JLabel(LiveOnTheme.trophyIcon(LiveOnTheme.GREEN, 18)), pb.boss, "Novo PB: " + pb.time, LiveOnTheme.GREEN);
		finish(card);
	}

	private static JLabel itemIcon(BufferedImage image)
	{
		JLabel icon = new JLabel();
		// The game loads the picture a moment later.
		if (image instanceof AsyncBufferedImage) ((AsyncBufferedImage) image).addTo(icon);
		else if (image != null) icon.setIcon(new ImageIcon(image));
		return icon;
	}

	private static void highlight(JPanel card, JLabel icon, String name, String detail, Color color)
	{
		icon.setHorizontalAlignment(JLabel.CENTER);
		icon.setPreferredSize(new Dimension(ICON_WIDTH, 32));
		JPanel lines = lines();
		AgendaSection.line(lines, name, false, LiveOnTheme.TEXT, CARD_WIDTH - ICON_WIDTH - 8);
		AgendaSection.line(lines, detail, true, color, CARD_WIDTH - ICON_WIDTH - 8);
		JPanel row = row(card);
		row.add(icon, BorderLayout.WEST);
		row.add(centered(lines), BorderLayout.CENTER);
		card.add(fixed(row));
	}

	private void kills(SessionSummary.Snapshot session)
	{
		List<SessionSummary.Kills> bosses = session.bosses;
		if (bosses.isEmpty()) return;
		JPanel card = card("Bosses e atividades");
		for (SessionSummary.Kills boss : bosses)
		{
			JLabel count = text(String.valueOf(boss.count), true, LiveOnTheme.TEXT);
			JPanel lines = lines();
			AgendaSection.line(lines, boss.boss, false, LiveOnTheme.TEXT_MUTED, CARD_WIDTH - count.getPreferredSize().width - 10);
			JPanel row = row(card);
			row.add(lines, BorderLayout.CENTER);
			row.add(count, BorderLayout.EAST);
			card.add(fixed(row));
		}
		if (session.otherBosses > 0)
		{
			JPanel row = row(card);
			row.add(text("e mais " + session.otherBosses, false, LiveOnTheme.TEXT_FAINT));
			card.add(fixed(row));
		}
		finish(card);
	}

	private void collectionLog(SessionSummary.Snapshot session)
	{
		if (session.logTotal == 0) return;
		JPanel card = card("Collection Log", text("+" + session.logTotal, true, LiveOnTheme.GREEN));
		for (String item : session.logItems)
		{
			JPanel lines = lines();
			AgendaSection.line(lines, item, false, LiveOnTheme.TEXT_MUTED);
			JPanel row = row(card);
			row.add(lines);
			card.add(fixed(row));
		}
		int others = session.logTotal - session.logItems.size();
		if (others > 0)
		{
			JPanel row = row(card);
			row.add(text("e mais " + others, false, LiveOnTheme.TEXT_FAINT));
			card.add(fixed(row));
		}
		finish(card);
	}

	private void skills(SessionSummary.Snapshot session)
	{
		if (session.skills.isEmpty()) return;
		JPanel card = card("XP por skill");
		for (SessionSummary.SkillGain gain : session.skills)
		{
			JLabel xp = text(SessionSummary.amount(gain.xp), true, LiveOnTheme.TEXT);
			JPanel lines = lines();
			AgendaSection.line(lines, gain.skill, false, LiveOnTheme.TEXT_MUTED, CARD_WIDTH - 60);
			int level = Math.min(gain.level, 99);
			if (gain.levelBefore < level)
				AgendaSection.line(lines, "Nível " + gain.levelBefore + " > " + level, false, LiveOnTheme.GREEN, CARD_WIDTH - 60);
			JPanel row = row(card);
			row.add(lines, BorderLayout.CENTER);
			row.add(xp, BorderLayout.EAST);
			card.add(fixed(row));
		}
		finish(card);
	}

	private static JPanel card(String title)
	{
		return card(title, null);
	}

	private static JPanel card(String title, JLabel total)
	{
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(LiveOnTheme.CARD);
		JLabel label = text(title, true, LiveOnTheme.TEXT);
		JPanel heading = new JPanel(new BorderLayout());
		heading.setOpaque(false);
		heading.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		heading.add(label, BorderLayout.WEST);
		if (total != null) heading.add(total, BorderLayout.EAST);
		card.add(fixed(heading));
		return card;
	}

	/** A thin line separates it from the one above. */
	private static JPanel row(JPanel card)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setOpaque(false);
		row.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1, 0, 0, 0, LiveOnTheme.DIVIDER),
			BorderFactory.createEmptyBorder(4, 0, 4, 0)));
		return row;
	}

	private static JPanel lines()
	{
		JPanel lines = new JPanel();
		lines.setLayout(new BoxLayout(lines, BoxLayout.Y_AXIS));
		lines.setOpaque(false);
		return lines;
	}

	/** In the middle of the height of the icon beside it. */
	private static JPanel centered(JPanel lines)
	{
		JPanel holder = new JPanel(new java.awt.GridBagLayout());
		holder.setOpaque(false);
		java.awt.GridBagConstraints place = new java.awt.GridBagConstraints();
		place.weightx = 1;
		place.anchor = java.awt.GridBagConstraints.WEST;
		holder.add(lines, place);
		return holder;
	}

	private void finish(JPanel card)
	{
		LiveOnTheme.roundCard(card, null, new Insets(6, 8, 3, 8));
		add(fixed(card));
		add(Box.createVerticalStrut(4));
	}

	/** As wide as the panel, only as tall as it needs. */
	private static JPanel fixed(JPanel panel)
	{
		panel.setAlignmentX(LEFT_ALIGNMENT);
		panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
		return panel;
	}

	private static JLabel text(String value, boolean bold, Color color)
	{
		JLabel label = AgendaSection.label(value, bold);
		label.setForeground(color);
		return label;
	}

	private static Icon star(Color color)
	{
		BufferedImage image = new BufferedImage(18, 18, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(color);
		Path2D shape = new Path2D.Double();
		for (int point = 0; point < 10; point++)
		{
			double angle = Math.PI * point / 5 - Math.PI / 2;
			double radius = point % 2 == 0 ? 8.5 : 3.6;
			double x = 9 + radius * Math.cos(angle);
			double y = 9.5 + radius * Math.sin(angle);
			if (point == 0) shape.moveTo(x, y);
			else shape.lineTo(x, y);
		}
		shape.closePath();
		g.fill(shape);
		g.dispose();
		return new ImageIcon(image);
	}
}
