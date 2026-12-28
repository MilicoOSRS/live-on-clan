package com.liveon;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.function.LongConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import net.runelite.client.util.LinkBrowser;

/** "Próximos eventos" on the home tab. Takes no room while nothing is registered. */
final class AgendaSection extends JPanel
{
	private static final int SHOWN = 3;
	/** What is left of the sidebar with the margins and the scroll bar. */
	static final int TEXT_WIDTH = 166;

	private final Timer clock = new Timer(5000, event -> render());
	private ClanAgenda agenda;
	private LongConsumer toggleReminder = id -> { };
	private String drawn = "";

	AgendaSection()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setAlignmentX(LEFT_ALIGNMENT);
		setOpaque(false);
		setVisible(false);
	}

	/** Swing thread, like everything here. */
	void connect(ClanAgenda source, LongConsumer toggleReminderAction)
	{
		agenda = source;
		toggleReminder = toggleReminderAction;
		render();
	}

	@Override public void addNotify()
	{
		super.addNotify();
		clock.start();
	}

	@Override public void removeNotify()
	{
		clock.stop();
		super.removeNotify();
	}

	/** Redraws only when some text changed, so a button is never replaced under the mouse for nothing. */
	void render()
	{
		if (agenda == null) return;
		long now = Instant.now().getEpochSecond();
		ZoneId zone = ZoneId.systemDefault();
		List<ClanAgenda.Event> events = agenda.visible(now);
		if (events.size() > SHOWN) events = events.subList(0, SHOWN);
		StringBuilder state = new StringBuilder();
		for (ClanAgenda.Event event : events)
			state.append(event.id).append(event.name).append(event.details).append(event.url).append(event.running(now))
				.append(ClanAgenda.when(event, now, zone)).append(ClanAgenda.countdown(event, now, zone))
				.append(agenda.hasReminder(event.id)).append('\n');
		if (state.toString().equals(drawn)) return;
		drawn = state.toString();
		removeAll();
		setVisible(!events.isEmpty());
		if (!events.isEmpty()) add(LiveOnTheme.sectionTitle("Próximos eventos"));
		for (ClanAgenda.Event event : events)
		{
			add(card(event, now, zone));
			add(Box.createVerticalStrut(4));
		}
		revalidate();
		repaint();
	}

	private JPanel card(ClanAgenda.Event event, long now, ZoneId zone)
	{
		boolean running = event.running(now);
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setAlignmentX(LEFT_ALIGNMENT);
		card.setBackground(LiveOnTheme.CARD);
		line(card, event.name, true, LiveOnTheme.TEXT);
		if (running) line(card, "Acontecendo agora" + (event.world > 0 ? " · Mundo " + event.world : ""), false, LiveOnTheme.GREEN);
		else line(card, ClanAgenda.when(event, now, zone), false, LiveOnTheme.TEXT_MUTED);
		line(card, ClanAgenda.countdown(event, now, zone), false, running ? LiveOnTheme.TEXT_MUTED : LiveOnTheme.ORANGE);
		if (event.details != null && !event.details.isEmpty()) line(card, event.details, false, LiveOnTheme.TEXT_MUTED);

		boolean hasLink = event.url != null && event.url.startsWith("https://");
		if (!running || hasLink)
		{
			JPanel actions = new JPanel(new GridLayout(1, 0, 4, 0));
			actions.setOpaque(false);
			actions.setAlignmentX(LEFT_ALIGNMENT);
			actions.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0));
			if (!running)
			{
				boolean on = agenda.hasReminder(event.id);
				JButton remind = button(on ? "Aviso ligado" : "Me avisar", on);
				remind.setToolTipText(on ? "Clique para desligar o aviso"
					: "Aviso do RuneLite 15 minutos antes" + (event.weekly ? ", toda semana" : ""));
				remind.addActionListener(click -> { toggleReminder.accept(event.id); render(); });
				actions.add(remind);
			}
			if (hasLink)
			{
				JButton open = button("Ver mais", false);
				open.setToolTipText("Abrir " + event.url);
				open.addActionListener(click -> LinkBrowser.browse(event.url));
				actions.add(open);
			}
			actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, actions.getPreferredSize().height));
			card.add(actions);
		}
		LiveOnTheme.roundCard(card, running ? LiveOnTheme.GREEN : LiveOnTheme.ORANGE, new Insets(6, 8, 6, 6));
		card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height));
		return card;
	}

	static JButton button(String text, boolean on)
	{
		JButton button = new JButton(text);
		button.setMargin(new Insets(1, 4, 1, 4));
		button.setFocusable(false);
		if (on)
		{
			button.setBackground(LiveOnTheme.GREEN_SOFT);
			button.setForeground(LiveOnTheme.GREEN);
		}
		return button;
	}

	/** One label per line: long names wrap and are never cut. */
	static void line(JPanel card, String text, boolean bold, Color color)
	{
		line(card, text, bold, color, TEXT_WIDTH);
	}

	static void line(JPanel card, String text, boolean bold, Color color, int width)
	{
		// The number stays next to "Mundo" when the line wraps.
		String remaining = text.trim().replaceFirst("Mundo (?=\\d+$)", "Mundo\u00A0");
		while (!remaining.isEmpty())
		{
			int cut = remaining.length();
			while (cut > 1 && label(remaining.substring(0, cut), bold).getPreferredSize().width > width)
			{
				int space = remaining.lastIndexOf(' ', cut - 1);
				cut = space > 0 ? space : cut - 1;
			}
			JLabel label = label(remaining.substring(0, cut).trim().replaceFirst(" ·$", ""), bold);
			label.setForeground(color);
			label.setAlignmentX(Component.LEFT_ALIGNMENT);
			card.add(label);
			remaining = remaining.substring(cut).trim();
		}
	}

	static JLabel label(String text, boolean bold)
	{
		JLabel label = new JLabel(text);
		// Names come from the website: never let Swing read them as HTML.
		label.putClientProperty("html.disable", Boolean.TRUE);
		label.setText(text);
		if (bold) label.setFont(LiveOnTheme.bold());
		return label;
	}
}
