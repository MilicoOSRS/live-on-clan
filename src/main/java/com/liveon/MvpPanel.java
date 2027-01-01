package com.liveon;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import net.runelite.client.plugins.hiscore.HiscorePlugin;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;

final class MvpPanel extends JPanel
{
	private static final Color GOLD = LiveOnTheme.GOLD;
	private static final Color SILVER = LiveOnTheme.SILVER;
	private static final Color BRONZE = LiveOnTheme.BRONZE;
	private static final Color PANEL_BACKGROUND = new Color(36, 36, 36);
	private static final Color NOTICE_BLUE = LiveOnTheme.GREEN;
	private static final Color MOVE_UP = new Color(126, 217, 87);
	private static final Color MOVE_DOWN = new Color(224, 108, 117);
	/** Rows shown per MVP ranking; older servers send ten and the panel shows what it gets. */
	static final int TOP_SIZE = 25;
	/** Where the names start in the ranking rows. Only there the details need their own right margin; cards have one. */
	private static final int ROW_DETAILS_INDENT = 58;
	private static final int TAB_ICON = 16;
	private static final int TAB_WIDTH = 18;
	private static final int TAB_HEIGHT = 24;
	/** What the tab pane adds on both sides of each tab button. */
	private static final int TAB_PADDING = 17;
	private static final int LEADER_ICON = 22;
	private static final String POSITIONS_FILE = "mvp-positions.properties";
	/** Room for the place, movement, name and value of a row: the sidebar minus every margin around them. */
	private static final int ROW_WIDTH = net.runelite.client.ui.PluginPanel.PANEL_WIDTH - 48;
	private static final Font META_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
	private static final Icon IRONMAN_ICON = officialIronIcon("ironman.png");
	private static final Icon HARDCORE_IRONMAN_ICON = officialIronIcon("hardcore_ironman.png");
	private static final Icon ULTIMATE_IRONMAN_ICON = officialIronIcon("ultimate_ironman.png");
	private final java.util.Map<MvpCategory, BufferedImage> icons = new java.util.EnumMap<>(MvpCategory.class);
	private Runnable updateTabs;
	/** The line above each ranking and what follows the month in it. */
	private final java.util.Map<JLabel, String> monthLabels = new java.util.LinkedHashMap<>();
	private java.time.Clock clock = java.time.Clock.system(java.time.ZoneId.of("America/Sao_Paulo"));
	private final JPanel dropEntries = new WidthTrackingPanel();
	private final JLabel monthTotalLabel = new JLabel();
	/** EHB, EHP, Logs and Pets share one layout: a list, a pinned own row and the last data of each. */
	private final java.util.Map<MvpCategory, JPanel> gainEntries = new java.util.EnumMap<>(MvpCategory.class);
	private final java.util.Map<MvpCategory, JPanel> gainOwnPositions = new java.util.EnumMap<>(MvpCategory.class);
	private final java.util.Map<MvpCategory, MvpEfficiencyRanking> liveGains = new java.util.EnumMap<>(MvpCategory.class);
	private final java.util.Map<MvpCategory, String> expandedGains = new java.util.EnumMap<>(MvpCategory.class);
	private final JPanel dropOwnPosition = new JPanel();
	private final JPanel participationNotice = new JPanel(new BorderLayout());
	private List<MvpDropEntry> liveRanking = Collections.emptyList();
	private MvpDropEntry liveOwnDrop;
	private String dropDataMonth;
	private String ownPlayerName = "";
	private boolean dropsReceived;
	private String efficiencyDataMonth;
	private String expandedDropPlayer;
	private final Properties positionCache = new Properties();
	private boolean positionCacheLoaded;
	private boolean positionCacheDirty;
	private Filepath dataDirectory;
	private String positionCacheMonth;

	MvpPanel()
	{
		setLayout(new BorderLayout());
		icons.put(MvpCategory.EHB, ImageUtil.loadImageResource(HiscorePlugin.class, "/skill_icons/combat.png"));
		icons.put(MvpCategory.EHP, ImageUtil.loadImageResource(HiscorePlugin.class, "/skill_icons/overall.png"));
		JTabbedPane sections = new JTabbedPane();
		sections.addTab("Drops", createDropsSection());
		sections.addTab("EHB", createRankingSection(MvpCategory.EHB, "horas de boss"));
		sections.addTab("EHP", createRankingSection(MvpCategory.EHP, "horas de skill"));
		sections.addTab("Logs", createRankingSection(MvpCategory.LOGS, "itens novos no log"));
		sections.addTab("Pets", createRankingSection(MvpCategory.PETS, "pets novos"));
		configureSectionTabs(sections);
		add(sections, BorderLayout.CENTER);
		renderDropRanking(Collections.emptyList(), null);
	}

	/**
	 * Five names do not fit the sidebar: only the open tab shows its name, the others keep the icon and a tooltip.
	 * The icons have a fixed width and the open tab takes the rest, so the strip is always as wide as the panel.
	 */
	private void configureSectionTabs(JTabbedPane sections)
	{
		sections.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
		LiveOnTheme.styleTabs(sections, LiveOnTheme.ORANGE);
		MvpCategory[] categories = MvpCategory.values();
		for (int index = 0; index < categories.length; index++)
		{
			JButton label = new JButton();
			label.setToolTipText(categories[index].title);
			label.getAccessibleContext().setAccessibleName(categories[index].title);
			label.setIconTextGap(3);
			label.setContentAreaFilled(false);
			label.setFocusPainted(false);
			label.setMargin(new java.awt.Insets(0, 0, 0, 0));
			label.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
			final int tabIndex = index;
			label.addActionListener(event -> sections.setSelectedIndex(tabIndex));
			sections.setTabComponentAt(index, label);
		}
		updateTabs = () ->
		{
			for (int index = 0; index < sections.getTabCount(); index++)
			{
				JButton label = (JButton) sections.getTabComponentAt(index);
				boolean selected = index == sections.getSelectedIndex();
				// The tab pane paints the rounded highlight and underline; the button only text.
				LiveOnTheme.styleTabButton(label, selected, categories[index].color);
				label.setBorder(BorderFactory.createEmptyBorder());
				int available = sections.getWidth() > 0 ? sections.getWidth() : net.runelite.client.ui.PluginPanel.PANEL_WIDTH - 10;
				label.setPreferredSize(new Dimension(selected
					? available - (categories.length - 1) * (TAB_WIDTH + TAB_PADDING) - TAB_PADDING : TAB_WIDTH, TAB_HEIGHT));
				label.setText(selected ? categories[index].title : "");
				label.setIcon(gameIcon(icons.get(categories[index]), TAB_ICON, !selected));
			}
			sections.revalidate();
		};
		sections.addChangeListener(event -> updateTabs.run());
		sections.addComponentListener(new java.awt.event.ComponentAdapter()
		{
			@Override public void componentResized(java.awt.event.ComponentEvent event) { updateTabs.run(); }
		});
		updateTabs.run();
	}

	/** Shows the game's own picture of a ranking; item pictures only exist once the game cache is loaded. */
	void setIcon(MvpCategory category, BufferedImage image)
	{
		SwingUtilities.invokeLater(() ->
		{
			icons.put(category, image);
			updateTabs.run();
			for (MvpCategory gains : gainEntries.keySet()) renderGains(gains);
		});
	}

	/** The picture without its empty margins, centered in a square; tabs that are not open show it faded. */
	private static Icon gameIcon(BufferedImage image, int size, boolean faded)
	{
		if (image == null) return null;
		int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) >>> 24 == 0) continue;
				left = Math.min(left, x);
				right = Math.max(right, x);
				top = Math.min(top, y);
				bottom = Math.max(bottom, y);
			}
		}
		if (right < 0) return null;
		BufferedImage picture = image.getSubimage(left, top, right - left + 1, bottom - top + 1);
		double scale = Math.min(1d, size / (double) Math.max(picture.getWidth(), picture.getHeight()));
		int width = Math.max(1, (int) Math.round(picture.getWidth() * scale));
		int height = Math.max(1, (int) Math.round(picture.getHeight() * scale));
		BufferedImage square = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = square.createGraphics();
		if (faded) graphics.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.55f));
		graphics.drawImage(scale == 1d ? picture : ImageUtil.resizeImage(picture, width, height),
			(size - width) / 2, (size - height) / 2, null);
		graphics.dispose();
		return new ImageIcon(square);
	}

	private JPanel createDropsSection()
	{
		JPanel section = new JPanel(new BorderLayout());
		section.setBackground(PANEL_BACKGROUND);
		JPanel top = new JPanel();
		top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
		top.setBackground(PANEL_BACKGROUND);
		top.add(createDropsHeader());
		configureParticipationNotice();
		top.add(participationNotice);
		section.add(top, BorderLayout.NORTH);
		dropEntries.setLayout(new BoxLayout(dropEntries, BoxLayout.Y_AXIS));
		dropEntries.setBackground(PANEL_BACKGROUND);
		dropEntries.setBorder(BorderFactory.createEmptyBorder(8, 7, 10, 7));
		JScrollPane rankingScrollPane = ClanMessagesPanel.pageScroll(dropEntries);
		rankingScrollPane.getViewport().setBackground(PANEL_BACKGROUND);
		section.add(rankingScrollPane, BorderLayout.CENTER);
		configureOwnPositionFooter(dropOwnPosition, rankingScrollPane.getVerticalScrollBar().getPreferredSize().width);
		section.add(dropOwnPosition, BorderLayout.SOUTH);
		return section;
	}

	private void configureParticipationNotice()
	{
		participationNotice.setAlignmentX(Component.LEFT_ALIGNMENT);
		participationNotice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
		participationNotice.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(7, 7, 0, 7, PANEL_BACKGROUND),
			BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(NOTICE_BLUE),
				BorderFactory.createEmptyBorder(5, 7, 5, 7))));
		JLabel message = new JLabel("<html><b>Participação desativada</b><br>"
			+ "Ative nas configurações<br>para registrar seus drops.</html>");
		message.setForeground(NOTICE_BLUE);
		participationNotice.add(message, BorderLayout.CENTER);
	}

	void setParticipationEnabled(boolean enabled)
	{
		SwingUtilities.invokeLater(() ->
		{
			participationNotice.setVisible(!enabled);
			participationNotice.revalidate();
			participationNotice.repaint();
		});
	}

	private JPanel createDropsHeader()
	{
		JPanel header = new JPanel(new BorderLayout(6, 0));
		header.setBackground(PANEL_BACKGROUND);
		header.setBorder(BorderFactory.createEmptyBorder(10, 11, 4, 11));
		header.setAlignmentX(Component.LEFT_ALIGNMENT);
		JLabel meta = createMonthLabel("1m+");
		monthTotalLabel.setForeground(LiveOnTheme.TEXT_MUTED);
		monthTotalLabel.setFont(LiveOnTheme.small());
		monthTotalLabel.setVisible(false);
		header.add(meta, BorderLayout.CENTER);
		header.add(monthTotalLabel, BorderLayout.EAST);
		return header;
	}

	private JLabel createMonthLabel(String description)
	{
		JLabel label = new JLabel(monthName() + " · " + description);
		label.setForeground(LiveOnTheme.TEXT_MUTED);
		label.setFont(LiveOnTheme.small());
		monthLabels.put(label, description);
		return label;
	}

	/** RuneLite can stay open when the month turns. */
	private void refreshMonthLabels()
	{
		String month = monthName();
		SwingUtilities.invokeLater(() -> monthLabels.forEach((label, description) -> label.setText(month + " · " + description)));
	}

	void setClock(java.time.Clock clock)
	{
		this.clock = clock;
	}

	private String monthName()
	{
		String name = clanMonth().getMonth().getDisplayName(TextStyle.FULL, new Locale("pt", "BR"));
		return name.substring(0, 1).toUpperCase(new Locale("pt", "BR")) + name.substring(1);
	}

	private JPanel createRankingSection(MvpCategory category, String description)
	{
		JPanel entries = new WidthTrackingPanel();
		JPanel ownPosition = new JPanel();
		gainEntries.put(category, entries);
		gainOwnPositions.put(category, ownPosition);
		JPanel section = new JPanel(new BorderLayout());
		section.setBackground(PANEL_BACKGROUND);
		section.add(createRankingHeader(description), BorderLayout.NORTH);
		entries.setLayout(new BoxLayout(entries, BoxLayout.Y_AXIS));
		entries.setBackground(PANEL_BACKGROUND);
		entries.setBorder(BorderFactory.createEmptyBorder(8, 7, 10, 7));
		JScrollPane scrollPane = ClanMessagesPanel.pageScroll(entries);
		scrollPane.getViewport().setBackground(PANEL_BACKGROUND);
		section.add(scrollPane, BorderLayout.CENTER);
		configureOwnPositionFooter(ownPosition, scrollPane.getVerticalScrollBar().getPreferredSize().width);
		section.add(ownPosition, BorderLayout.SOUTH);
		return section;
	}

	/** The scroll bar always keeps its place in the list, so the footer leaves the same room and both end together. */
	private static void configureOwnPositionFooter(JPanel footer, int scrollBarWidth)
	{
		footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
		footer.setBackground(PANEL_BACKGROUND);
		footer.setBorder(BorderFactory.createEmptyBorder(0, 7, 8, 7 + scrollBarWidth));
		footer.setVisible(false);
	}

	private JPanel createRankingHeader(String description)
	{
		JPanel header = new JPanel(new BorderLayout(6, 0));
		header.setBackground(PANEL_BACKGROUND);
		header.setBorder(BorderFactory.createEmptyBorder(10, 11, 4, 11));
		JLabel meta = createMonthLabel(description);
		header.add(meta, BorderLayout.CENTER);
		return header;
	}

	void setMonthTotal(long total)
	{
		String text = monthTotalText(total);
		SwingUtilities.invokeLater(() ->
		{
			monthTotalLabel.setText(text == null ? "" : text);
			monthTotalLabel.setVisible(text != null);
		});
	}

	/** Older servers do not send the clan total; the line stays hidden instead of showing zero. */
	static String monthTotalText(long total)
	{
		if (total <= 0) return null;
		return "<html>Total do mês: <font color='" + LiveOnTheme.hex(LiveOnTheme.TEXT) + "'>" + formatValue(total)
			+ "</font></html>";
	}

	synchronized void updateDropRanking(List<MvpDropEntry> ranking, MvpDropEntry own)
	{
		List<MvpDropEntry> updatedRanking = ranking == null
			? Collections.emptyList() : new ArrayList<>(ranking);
		dropsReceived = true;
		String month = clanMonth().toString();
		if (month.equals(dropDataMonth) && updatedRanking.equals(liveRanking)
			&& Objects.equals(own, liveOwnDrop)) return;
		dropDataMonth = month;
		refreshMonthLabels();
		liveRanking = updatedRanking;
		liveOwnDrop = own;
		applyDropPositionChanges(liveRanking, own);
		renderDropRanking(liveRanking, own);
	}

	void setStaff(boolean staff)
	{
		// Kept for the shared panel contract; the ranking has no staff-only controls.
	}

	private void renderDropRanking(List<MvpDropEntry> ranking, MvpDropEntry own)
	{
		List<MvpDropEntry> topTen = ranking == null
			? Collections.emptyList()
			: ranking.subList(0, Math.min(TOP_SIZE, ranking.size()));
		SwingUtilities.invokeLater(() ->
		{
			dropEntries.removeAll();
			if (topTen.isEmpty())
			{
				JLabel empty = new JLabel("Nenhum drop de 1m+ no mês.", SwingConstants.CENTER);
				empty.setForeground(LiveOnTheme.TEXT_MUTED);
				empty.setFont(LiveOnTheme.regular());
				empty.setBorder(BorderFactory.createEmptyBorder(24, 4, 4, 4));
				dropEntries.add(empty);
			}
			else
			{
				long leaderValue = Math.max(1L, topTen.get(0).getTotalValue());
				dropEntries.add(createDropLeader(topTen.get(0), topTen.size() > 1 ? topTen.get(1) : null));
				if (topTen.size() > 1)
				{
					dropEntries.add(dropSectionLabel("Ranking"));
					JPanel list = new JPanel();
					list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
					list.setBackground(LiveOnTheme.CARD);
					list.setAlignmentX(Component.LEFT_ALIGNMENT);
					// Round the card before adding rows: roundCard clears child backgrounds, and the
					// rows paint their own hover/expanded highlight.
					LiveOnTheme.roundCard(list, new java.awt.Insets(3, 3, 3, 3));
					for (int index = 1; index < topTen.size(); index++)
					{
						list.add(createDropRow(index + 1, topTen.get(index), leaderValue));
					}
					dropEntries.add(list);
				}
			}
			renderOwnDropFooter(own);
			dropEntries.revalidate();
			dropEntries.repaint();
		});
	}

	synchronized void updateEfficiencyRankings(List<MvpEfficiencyEntry> ehb, MvpEfficiencyEntry ownEhb,
		List<MvpEfficiencyEntry> ehp, MvpEfficiencyEntry ownEhp)
	{
		String month = clanMonth().toString();
		boolean newMonth = !month.equals(efficiencyDataMonth);
		efficiencyDataMonth = month;
		if (newMonth) refreshMonthLabels();
		updateGains(MvpCategory.EHB, ranking(ehb, ownEhb), newMonth);
		updateGains(MvpCategory.EHP, ranking(ehp, ownEhp), newMonth);
	}

	/** New log slots and pets of the month. A null ranking is one the server does not know (yet, or because it is older). */
	synchronized void updateCollections(MvpEfficiencyRanking logs, MvpEfficiencyRanking pets)
	{
		updateGains(MvpCategory.LOGS, logs, false);
		updateGains(MvpCategory.PETS, pets, false);
	}

	private static MvpEfficiencyRanking ranking(List<MvpEfficiencyEntry> entries, MvpEfficiencyEntry own)
	{
		MvpEfficiencyRanking ranking = new MvpEfficiencyRanking();
		ranking.ranking = entries == null ? new MvpEfficiencyEntry[0] : entries.toArray(new MvpEfficiencyEntry[0]);
		ranking.own = own;
		return ranking;
	}

	private void updateGains(MvpCategory category, MvpEfficiencyRanking data, boolean force)
	{
		if (!force && liveGains.containsKey(category) && sameRanking(data, liveGains.get(category))) return;
		liveGains.put(category, data);
		if (data != null && data.ranking != null)
		{
			applyEfficiencyPositionChanges(category.name().toLowerCase(Locale.ROOT), java.util.Arrays.asList(data.ranking),
				data.own);
		}
		renderGains(category);
	}

	private static boolean sameRanking(MvpEfficiencyRanking first, MvpEfficiencyRanking second)
	{
		if (first == null || second == null) return first == second;
		return java.util.Arrays.equals(first.ranking, second.ranking) && Objects.equals(first.own, second.own);
	}

	/** Nothing to draw before the first answer. */
	private synchronized void renderGains(MvpCategory category)
	{
		if (!liveGains.containsKey(category)) return;
		MvpEfficiencyRanking data = liveGains.get(category);
		SwingUtilities.invokeLater(() -> drawGains(category, data));
	}

	private void drawGains(MvpCategory category, MvpEfficiencyRanking data)
	{
		JPanel target = gainEntries.get(category);
		boolean known = data != null && data.ranking != null;
		target.removeAll();
		if (!known || data.ranking.length == 0)
		{
			JLabel empty = new JLabel(known ? emptyText(category) : "Ranking ainda não disponível.", SwingConstants.CENTER);
			empty.setForeground(LiveOnTheme.TEXT_MUTED);
			empty.setFont(LiveOnTheme.regular());
			empty.setBorder(BorderFactory.createEmptyBorder(24, 4, 4, 4));
			target.add(empty);
		}
		else
		{
			MvpEfficiencyEntry[] top = data.ranking;
			double leaderValue = Math.max(0.0001d, top[0].getGained());
			target.add(createEfficiencyLeader(top[0], top.length > 1 ? top[1] : null, category));
			if (top.length > 1)
			{
				target.add(dropSectionLabel("Ranking"));
				JPanel list = new JPanel();
				list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
				list.setBackground(LiveOnTheme.CARD);
				list.setAlignmentX(Component.LEFT_ALIGNMENT);
				LiveOnTheme.roundCard(list, new java.awt.Insets(3, 3, 3, 3));
				for (int index = 1; index < Math.min(TOP_SIZE, top.length); index++)
				{
					list.add(createEfficiencyRow(index + 1, top[index], leaderValue, category));
				}
				target.add(list);
			}
		}
		renderOwnEfficiencyFooter(gainOwnPositions.get(category), known, known ? data.own : null, category);
		target.revalidate();
		target.repaint();
	}

	private static String emptyText(MvpCategory category)
	{
		switch (category)
		{
			case LOGS: return "Nenhum item novo no mês.";
			case PETS: return "Nenhum pet novo no mês.";
			default: return "Nenhum ganho no mês.";
		}
	}

	/** Hours for EHB and EHP, plain counts for logs and pets. */
	private static String formatGain(MvpCategory category, double value)
	{
		return category.isMvp() ? formatHours(value) : String.format(Locale.ROOT, "%,d", Math.round(value));
	}

	private JPanel createEfficiencyLeader(MvpEfficiencyEntry entry, MvpEfficiencyEntry second, MvpCategory category)
	{
		boolean expanded = isEfficiencyExpanded(entry, category);
		double lead = second == null ? 0 : entry.getGained() - second.getGained();
		JPanel card = createLeaderCard(category, entry.getPlayerName(), entry.getAccountType(),
			entry.getPositionChange(), formatGain(category, entry.getGained()), lead > 0 ? "+" + formatGain(category, lead) + " à frente" : null);
		if (expanded)
		{
			card.add(createEfficiencyDetails(entry, category, card.getBackground(), LEADER_ICON + 8), BorderLayout.CENTER);
		}
		makeClickable(card, () -> toggleEfficiencyExpansion(entry.getPlayerName(), category), efficiencyHint(category, expanded, false));
		LiveOnTheme.roundCard(card, category.isMvp() ? GOLD : category.color, new java.awt.Insets(9, 8, 9, 10));
		return card;
	}

	private JPanel createEfficiencyRow(int position, MvpEfficiencyEntry entry, double leaderValue, MvpCategory category)
	{
		boolean expanded = isEfficiencyExpanded(entry, category);
		DropRow row = new DropRow(Math.min(1d, entry.getGained() / leaderValue), expanded);
		row.add(createRankingSummary(position, entry.getPlayerName(), entry.getAccountType(),
			entry.getPositionChange(), formatGain(category, entry.getGained()), placeColor(position), LiveOnTheme.TEXT),
			BorderLayout.NORTH);
		if (expanded)
		{
			JPanel details = createEfficiencyDetails(entry, category, LiveOnTheme.CARD_HOVER, ROW_DETAILS_INDENT);
			details.setOpaque(false);
			row.add(details, BorderLayout.CENTER);
		}
		makeClickable(row, () -> toggleEfficiencyExpansion(entry.getPlayerName(), category), efficiencyHint(category, expanded, false));
		addHoverHighlight(row, row);
		return row;
	}

	private static final String NO_TOGGLE = "liveon.noToggle";

	/** Link to the member's site profile, shown inside an expanded ranking entry. */
	private static JPanel createProfileLink(String playerName)
	{
		String slug = ClanMessagesPlugin.playerProfileSlug(playerName);
		JPanel holder = new JPanel(new BorderLayout());
		holder.setOpaque(false);
		holder.setAlignmentX(Component.LEFT_ALIGNMENT);
		holder.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		if (slug.isEmpty()) return holder;
		JButton open = new JButton("Ver perfil Live ON ↗");
		open.putClientProperty(NO_TOGGLE, Boolean.TRUE);
		open.setFont(META_FONT);
		open.setFocusable(false);
		open.setMargin(new java.awt.Insets(2, 8, 2, 8));
		open.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		open.setToolTipText("Abrir " + LiveOnUrls.playerProfile(slug));
		open.addActionListener(event ->
			net.runelite.client.util.LinkBrowser.browse(LiveOnUrls.playerProfile(slug)));
		holder.add(open, BorderLayout.WEST);
		return holder;
	}

	private static JPanel createEfficiencyDetails(MvpEfficiencyEntry entry, MvpCategory category,
		Color background, int leftPadding)
	{
		JPanel details = new JPanel();
		details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
		details.setBackground(background);
		details.setBorder(BorderFactory.createEmptyBorder(6, leftPadding, 8, leftPadding == ROW_DETAILS_INDENT ? 7 : 0));
		if (!category.isMvp())
		{
			// Only the count is known for logs and pets; the profile lists which ones.
			details.add(createProfileLink(entry.getPlayerName()));
			return details;
		}
		// Gains under 0.05h would show as "+0.0h"; drop them so a tiny month reads the same as an empty one.
		List<MvpEfficiencyContribution> shown = new ArrayList<>();
		if (entry.getBreakdown() != null)
		{
			for (MvpEfficiencyContribution contribution : entry.getBreakdown())
			{
				if (contribution.getGained() >= 0.05d && shown.size() < 5) shown.add(contribution);
			}
		}
		if (shown.isEmpty())
		{
			JLabel unavailable = new JLabel(wrapped("Sem ganhos neste mês", detailsWidth(leftPadding)));
			unavailable.setFont(META_FONT);
			unavailable.setForeground(LiveOnTheme.TEXT_MUTED);
			details.add(unavailable);
			details.add(javax.swing.Box.createVerticalStrut(6));
			details.add(createProfileLink(entry.getPlayerName()));
			return details;
		}
		for (MvpEfficiencyContribution contribution : shown)
		{
			JPanel line = new JPanel(new BorderLayout(4, 0));
			line.setOpaque(false);
			String label = metricLabel(contribution.getMetric());
			JLabel hours = new JLabel(String.format(Locale.ROOT, "+%.1fh", contribution.getGained()));
			hours.setFont(META_FONT);
			hours.setForeground(LiveOnTheme.GREEN);
			JLabel activity = new JLabel(wrapped(label, detailsWidth(leftPadding) - hours.getPreferredSize().width - 4));
			activity.setToolTipText(LiveOnTheme.plainTooltip(contribution.getMetric()));
			activity.setFont(META_FONT);
			activity.setForeground(new Color(215, 215, 215));
			line.add(activity, BorderLayout.CENTER);
			line.add(hours, BorderLayout.EAST);
			line.setAlignmentX(Component.LEFT_ALIGNMENT);
			line.setMaximumSize(new Dimension(Integer.MAX_VALUE, line.getPreferredSize().height));
			details.add(line);
		}
		details.add(javax.swing.Box.createVerticalStrut(6));
		details.add(createProfileLink(entry.getPlayerName()));
		return details;
	}

	private boolean isEfficiencyExpanded(MvpEfficiencyEntry entry, MvpCategory category)
	{
		return isEfficiencyExpanded(entry.getPlayerName(), category);
	}

	boolean isEfficiencyExpanded(String playerName, MvpCategory category)
	{
		return normalizePlayer(playerName).equals(expandedGains.get(category));
	}

	void toggleEfficiencyExpansion(String playerName, MvpCategory category)
	{
		String player = normalizePlayer(playerName);
		if (!expandedGains.remove(category, player)) expandedGains.put(category, player);
		renderGains(category);
	}

	private static String metricLabel(String metric)
	{
		if (metric == null || metric.isEmpty())
		{
			return "";
		}
		String[] words = metric.replace('_', ' ').split(" ");
		StringBuilder label = new StringBuilder();
		for (String word : words)
		{
			if (word.isEmpty()) continue;
			if (label.length() > 0) label.append(' ');
			label.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return label.toString();
	}

	private JPanel createOwnEfficiencyRow(MvpEfficiencyEntry entry, MvpCategory category)
	{
		JPanel card = createOwnCard(createRankingSummary(entry.getPosition(), entry.getPlayerName(),
			entry.getAccountType(), entry.getPositionChange(), formatGain(category, entry.getGained()),
			LiveOnTheme.GREEN, LiveOnTheme.GREEN));
		if (isEfficiencyExpanded(entry, category))
		{
			JPanel details = createEfficiencyDetails(entry, category, LiveOnTheme.GREEN_SOFT,
				37 + placeWidth(entry.getPosition()));
			if (entry.getTotal() != null)
			{
				details.add(javax.swing.Box.createVerticalStrut(5));
				details.add(createAccountTotalBubble(entry.getTotal()));
			}
			card.add(details, BorderLayout.CENTER);
		}
		makeClickable(card, () -> toggleEfficiencyExpansion(entry.getPlayerName(), category),
			efficiencyHint(category, isEfficiencyExpanded(entry, category), true));
		LiveOnTheme.roundCard(card, LiveOnTheme.GREEN, new java.awt.Insets(7, 3, 7, 10));
		return card;
	}

	private static JPanel createAccountTotalBubble(double total)
	{
		JPanel bubble = new JPanel(new BorderLayout(4, 0));
		bubble.setBackground(LiveOnTheme.CARD);
		bubble.setAlignmentX(Component.LEFT_ALIGNMENT);
		JLabel label = new JLabel("Total");
		label.setToolTipText("Total da conta");
		label.setFont(META_FONT);
		label.setForeground(LiveOnTheme.TEXT_MUTED);
		JLabel value = new JLabel(formatHours(total));
		value.setFont(META_FONT);
		value.setForeground(LiveOnTheme.TEXT);
		bubble.add(label, BorderLayout.CENTER);
		bubble.add(value, BorderLayout.EAST);
		LiveOnTheme.roundCard(bubble, new java.awt.Insets(4, 7, 4, 7));
		bubble.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		return bubble;
	}

	private JPanel createOwnDropRow(MvpDropEntry entry)
	{
		JPanel card = createOwnCard(createRankingSummary(entry.getPosition(), entry.getPlayerName(),
			entry.getAccountType(), entry.getPositionChange(), formatValue(entry.getTotalValue()),
			LiveOnTheme.GREEN, LiveOnTheme.GREEN));
		if (isDropExpanded(entry.getPlayerName()))
		{
			card.add(createInlineDropDetails(entry, LiveOnTheme.GREEN_SOFT,
				37 + placeWidth(entry.getPosition())), BorderLayout.CENTER);
		}
		makeClickable(card, () -> toggleDropExpansion(entry.getPlayerName()), dropHint(isDropExpanded(entry.getPlayerName()), true));
		LiveOnTheme.roundCard(card, LiveOnTheme.GREEN, new java.awt.Insets(7, 3, 7, 10));
		return card;
	}

	/** "Sua posição" for someone absent from the ranking: no position, current name, zero value, not clickable. */
	private JPanel createOwnPlaceholder(String zeroText)
	{
		JPanel summary = createRankingSummary(0, ownPlayerName, null, 0, zeroText, LiveOnTheme.GREEN, LiveOnTheme.GREEN);
		JPanel card = createOwnCard(summary);
		LiveOnTheme.roundCard(card, LiveOnTheme.GREEN, new java.awt.Insets(7, 3, 7, 10));
		return card;
	}

	void setOwnPlayerName(String playerName)
	{
		String name = playerName == null ? "" : playerName.trim();
		if (name.equals(ownPlayerName)) return;
		ownPlayerName = name;
		renderDropRanking(liveRanking, liveOwnDrop);
		for (MvpCategory category : gainEntries.keySet()) renderGains(category);
	}

	private static JPanel createOwnCard(JPanel summary)
	{
		// With the green stripe and the card margins, the columns line up with the ranking rows above.
		summary.setBorder(BorderFactory.createEmptyBorder(0, 1, 0, 0));
		JPanel card = new JPanel(new BorderLayout());
		card.setBackground(LiveOnTheme.GREEN_SOFT);
		card.setAlignmentX(Component.LEFT_ALIGNMENT);
		card.add(summary, BorderLayout.NORTH);
		return card;
	}

	private void renderOwnDropFooter(MvpDropEntry own)
	{
		dropOwnPosition.removeAll();
		// Players with no 1m+ drop this month are absent from the ranking; still pin their row, at zero.
		boolean placeholder = own == null && dropsReceived && !ownPlayerName.isEmpty();
		boolean visible = placeholder || (own != null && own.getPosition() > 0);
		if (visible)
		{
			dropOwnPosition.add(dropSectionLabel("Sua posição"));
			dropOwnPosition.add(own != null ? createOwnDropRow(own) : createOwnPlaceholder(formatValue(0)));
		}
		dropOwnPosition.setVisible(visible);
		dropOwnPosition.revalidate();
		dropOwnPosition.repaint();
	}

	private void renderOwnEfficiencyFooter(JPanel footer, boolean known, MvpEfficiencyEntry own, MvpCategory category)
	{
		footer.removeAll();
		// Newer servers also send "own" for players with no gain this month (position 0); older ones
		// send null, so fall back to a zero row once the rankings have arrived.
		boolean placeholder = own == null && known && !ownPlayerName.isEmpty();
		boolean visible = placeholder || own != null;
		if (visible)
		{
			footer.add(dropSectionLabel("Sua posição"));
			footer.add(own != null ? createOwnEfficiencyRow(own, category) : createOwnPlaceholder(formatGain(category, 0)));
		}
		footer.setVisible(visible);
		footer.revalidate();
		footer.repaint();
	}

	private synchronized void applyDropPositionChanges(List<MvpDropEntry> ranking, MvpDropEntry own)
	{
		if ((ranking == null || ranking.isEmpty()) && own == null) return;
		loadPositionCache();
		if (ranking != null)
		{
			for (MvpDropEntry entry : ranking) applyPositionChange("drops", entry.getPlayerName(),
				entry.getPosition(), entry::setPositionChange);
		}
		if (own != null) applyPositionChange("drops", own.getPlayerName(), own.getPosition(), own::setPositionChange);
		savePositionCache();
	}

	private synchronized void applyEfficiencyPositionChanges(String rankingType,
		List<MvpEfficiencyEntry> ranking, MvpEfficiencyEntry own)
	{
		if ((ranking == null || ranking.isEmpty()) && own == null) return;
		loadPositionCache();
		if (ranking != null)
		{
			for (MvpEfficiencyEntry entry : ranking) applyPositionChange(rankingType, entry.getPlayerName(),
				entry.getPosition(), entry::setPositionChange);
		}
		if (own != null) applyPositionChange(rankingType, own.getPlayerName(), own.getPosition(), own::setPositionChange);
		savePositionCache();
	}

	private void applyPositionChange(String rankingType, String playerName, int currentPosition,
		java.util.function.IntConsumer setter)
	{
		if (currentPosition <= 0 || playerName == null) return;
		String key = positionCacheMonth + "." + rankingType + "." + normalizePlayer(playerName);
		int previous = parseCachedInt(positionCache.getProperty(key + ".position"));
		int change = previous > 0 && previous != currentPosition
			? previous - currentPosition : parseCachedInt(positionCache.getProperty(key + ".change"));
		if (previous <= 0) change = 0;
		if (previous != currentPosition
			|| change != parseCachedInt(positionCache.getProperty(key + ".change")))
		{
			positionCache.setProperty(key + ".position", Integer.toString(currentPosition));
			positionCache.setProperty(key + ".change", Integer.toString(change));
			positionCacheDirty = true;
		}
		setter.accept(change);
	}

	private void loadPositionCache()
	{
		String month = clanMonth().toString();
		if (positionCacheLoaded && month.equals(positionCacheMonth)) return;
		positionCacheMonth = month;
		if (positionCacheLoaded)
		{
			positionCache.clear();
			positionCacheDirty = true;
			return;
		}
		positionCacheLoaded = true;
		if (dataDirectory == null || !dataDirectory.joinSegment(POSITIONS_FILE).isFile()) return;
		try (InputStream input = dataDirectory.joinSegment(POSITIONS_FILE).openInputStream())
		{
			positionCache.load(input);
			positionCacheDirty = positionCache.keySet().removeIf(key -> !key.toString().startsWith(month + "."));
		}
		catch (IOException ignored)
		{
			positionCache.clear();
		}
	}

	private void savePositionCache()
	{
		if (!positionCacheDirty || dataDirectory == null) return;
		Filepath file = dataDirectory.joinSegment(POSITIONS_FILE);
		Filepath temporary = dataDirectory.joinSegment(POSITIONS_FILE + ".tmp");
		try
		{
			dataDirectory.createDirectories();
			try (OutputStream output = temporary.openOutputStream())
			{
				positionCache.store(output, "Live On MVP ranking positions");
			}
			file.deleteIfExists();
			temporary.moveTo(file);
			positionCacheDirty = false;
		}
		catch (IOException ignored)
		{
			// Ranking display continues normally when the optional cache cannot be saved.
		}
	}

	/** Before the first ranking arrives. Without a directory the positions are only remembered until RuneLite closes. */
	synchronized void setDataDirectory(Filepath directory)
	{
		dataDirectory = directory;
	}

	private YearMonth clanMonth()
	{
		return YearMonth.now(clock);
	}

	private static int parseCachedInt(String value)
	{
		try { return value == null ? 0 : Integer.parseInt(value); }
		catch (NumberFormatException ignored) { return 0; }
	}

	/** Keeps ranking cards pinned to the sidebar width instead of their text width. */
	private static final class WidthTrackingPanel extends JPanel implements Scrollable
	{
		@Override public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 12;
		}

		@Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return Math.max(12, visibleRect.height - 24);
		}

		@Override public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}

	private static String formatHours(double value)
	{
		return String.format(Locale.ROOT, "%.1fh", value);
	}

	private JPanel createDropLeader(MvpDropEntry entry, MvpDropEntry second)
	{
		boolean expanded = isDropExpanded(entry.getPlayerName());
		long lead = second == null ? 0 : entry.getTotalValue() - second.getTotalValue();
		JPanel card = createLeaderCard(MvpCategory.DROPS, entry.getPlayerName(), entry.getAccountType(),
			entry.getPositionChange(), formatValue(entry.getTotalValue()), lead > 0 ? "+" + formatValue(lead) + " à frente" : null);
		if (expanded)
		{
			card.add(createInlineDropDetails(entry, LiveOnTheme.GOLD_SOFT, LEADER_ICON + 8), BorderLayout.CENTER);
		}
		makeClickable(card, () -> toggleDropExpansion(entry.getPlayerName()), dropHint(expanded, false));
		LiveOnTheme.roundCard(card, GOLD, new java.awt.Insets(9, 8, 9, 10));
		return card;
	}

	/**
	 * Name, the tag it earns in the game ("MVP do mês"), value and lead over the 2nd place; callers add details and round it.
	 * The crown and the golden card belong to the MVPs: the other rankings use their own color.
	 */
	private JPanel createLeaderCard(MvpCategory category, String playerName, String accountType, int change,
		String valueText, String leadText)
	{
		Color accent = category.isMvp() ? GOLD : category.color;
		JPanel card = new JPanel(new BorderLayout());
		card.setBackground(category.isMvp() ? LiveOnTheme.GOLD_SOFT : LiveOnTheme.CARD);
		card.setAlignmentX(Component.LEFT_ALIGNMENT);
		JPanel summary = new JPanel(new BorderLayout(8, 0));
		JLabel crown = new JLabel(category.isMvp() ? "♛" : "", SwingConstants.CENTER);
		crown.setFont(crown.getFont().deriveFont(Font.BOLD, 18f));
		crown.setForeground(GOLD);
		if (!category.isMvp()) crown.setIcon(gameIcon(icons.get(category), LEADER_ICON, false));
		JLabel name = new LiveOnTheme.NameLabel(playerName, LiveOnTheme.bold());
		name.setToolTipText(LiveOnTheme.plainTooltip(playerName));
		applyAccountIcon(name, accountType);
		name.setForeground(LiveOnTheme.TEXT);
		JLabel tag = new JLabel(category.tag);
		tag.setForeground(category.color);
		tag.setFont(LiveOnTheme.small());
		tag.setToolTipText("Tag que o líder ganha na lista e no chat do clã");
		JLabel caption = new JLabel("do mês");
		caption.setForeground(LiveOnTheme.TEXT_MUTED);
		caption.setFont(LiveOnTheme.small());
		// Same width with a crown or a picture, so the name starts at the same place in every tab.
		crown.setPreferredSize(new Dimension(LEADER_ICON, LEADER_ICON));
		JPanel badge = new JPanel(new GridLayout(0, 1, 0, 1));
		badge.add(crown);
		if (change != 0)
		{
			// Under the crown there is spare width; next to the caption it wrapped out of view.
			JLabel movement = changeLabel(change);
			movement.setHorizontalAlignment(SwingConstants.CENTER);
			badge.add(movement);
		}
		JLabel value = new JLabel(valueText, SwingConstants.RIGHT);
		value.setForeground(accent);
		value.setFont(LiveOnTheme.bold());
		// Name shares its line only with the short value; the wider "+X à frente" goes under it,
		// so long names are not cut by a wide value column.
		// A big climb makes the column of the crown wider.
		int width = detailsWidth(LEADER_ICON + 8) - Math.max(0, badge.getPreferredSize().width - LEADER_ICON);
		boolean sharesLine = fitsBeside(name, value, 6, width);
		JPanel nameLine = new JPanel(new BorderLayout(6, 0));
		nameLine.add(name, BorderLayout.CENTER);
		if (sharesLine) nameLine.add(value, BorderLayout.EAST);
		JPanel captionLine = new JPanel(new BorderLayout(6, 0));
		JPanel title = new JPanel(new BorderLayout(4, 0));
		title.add(tag, BorderLayout.WEST);
		title.add(caption, BorderLayout.CENTER);
		captionLine.add(title, BorderLayout.WEST);
		if (!sharesLine) captionLine.add(value, BorderLayout.EAST);
		JPanel identity = new JPanel(new GridLayout(0, 1, 0, 1));
		identity.add(nameLine);
		identity.add(captionLine);
		if (leadText != null)
		{
			JLabel ahead = new JLabel(leadText, SwingConstants.RIGHT);
			ahead.setForeground(LiveOnTheme.TEXT_FAINT);
			ahead.setFont(LiveOnTheme.small());
			if (sharesLine && title.getPreferredSize().width + 6 + ahead.getPreferredSize().width <= width)
			{
				captionLine.add(ahead, BorderLayout.EAST);
			}
			else identity.add(ahead);
		}
		summary.add(badge, BorderLayout.WEST);
		summary.add(identity, BorderLayout.CENTER);
		card.add(summary, BorderLayout.NORTH);
		return card;
	}

	private static Color placeColor(int position)
	{
		return position == 2 ? SILVER : position == 3 ? BRONZE : LiveOnTheme.TEXT_MUTED;
	}

	private JPanel createDropRow(int position, MvpDropEntry entry, long leaderValue)
	{
		boolean expanded = isDropExpanded(entry.getPlayerName());
		DropRow row = new DropRow(Math.min(1d, entry.getTotalValue() / (double) leaderValue), expanded);
		row.add(createRankingSummary(position, entry.getPlayerName(), entry.getAccountType(),
			entry.getPositionChange(), formatValue(entry.getTotalValue()), placeColor(position), LiveOnTheme.TEXT),
			BorderLayout.NORTH);
		if (expanded)
		{
			JPanel details = createInlineDropDetails(entry, LiveOnTheme.CARD_HOVER, ROW_DETAILS_INDENT);
			details.setOpaque(false);
			row.add(details, BorderLayout.CENTER);
		}
		makeClickable(row, () -> toggleDropExpansion(entry.getPlayerName()), dropHint(expanded, false));
		addHoverHighlight(row, row);
		return row;
	}

	/** Position, movement, name and value in fixed columns, shared by every ranking row and "Sua posição". */
	private static JPanel createRankingSummary(int position, String playerName, String accountType, int change,
		String valueText, Color placeColor, Color nameColor)
	{
		JPanel summary = new JPanel(new BorderLayout(4, 0));
		summary.setOpaque(false);
		summary.setBorder(BorderFactory.createEmptyBorder(7, 4, 8, 7));
		JLabel place = new JLabel(position > 0 ? Integer.toString(position) : "–", SwingConstants.RIGHT);
		place.setForeground(placeColor);
		place.setFont(LiveOnTheme.bold());
		place.setPreferredSize(new Dimension(placeWidth(position), 16));
		JLabel movement = changeLabel(change);
		movement.setPreferredSize(new Dimension(Math.max(26, movement.getPreferredSize().width), 16));
		JPanel left = new JPanel(new BorderLayout(3, 0));
		left.setOpaque(false);
		left.add(place, BorderLayout.WEST);
		left.add(movement, BorderLayout.EAST);
		JLabel name = new LiveOnTheme.NameLabel(playerName, LiveOnTheme.regular());
		name.setToolTipText(LiveOnTheme.plainTooltip(playerName));
		applyAccountIcon(name, accountType);
		name.setForeground(nameColor);
		JLabel value = new JLabel(valueText, SwingConstants.RIGHT);
		value.setForeground(LiveOnTheme.TEXT);
		value.setFont(LiveOnTheme.bold());
		summary.add(left, BorderLayout.WEST);
		if (fitsBeside(name, value, 4, ROW_WIDTH - left.getPreferredSize().width - 4))
		{
			summary.add(name, BorderLayout.CENTER);
			summary.add(value, BorderLayout.EAST);
			return summary;
		}
		JPanel lines = new JPanel(new GridLayout(0, 1, 0, 1));
		lines.setOpaque(false);
		lines.add(name);
		lines.add(value);
		summary.add(lines, BorderLayout.CENTER);
		return summary;
	}

	/** Whether a name fits next to its value, at least in the small font; if not, the value goes under it. */
	private static boolean fitsBeside(JLabel name, JLabel value, int gap, int width)
	{
		int smallName = name.getPreferredSize().width - name.getFontMetrics(name.getFont()).stringWidth(name.getText())
			+ name.getFontMetrics(LiveOnTheme.small()).stringWidth(name.getText());
		return smallName + gap + value.getPreferredSize().width <= width;
	}

	/** Top-25 rows only need two digits; "Sua posição" can be 100+ and must not be cut to "...". */
	private static int placeWidth(int position)
	{
		return position >= 100 ? 26 : 18;
	}

	private static JLabel changeLabel(int change)
	{
		JLabel label = new JLabel(change > 0 ? "▲ " + change : change < 0 ? "▼ " + Math.abs(change) : "•");
		label.setFont(META_FONT);
		label.setForeground(change > 0 ? MOVE_UP : change < 0 ? MOVE_DOWN : LiveOnTheme.TEXT_FAINT);
		if (change != 0)
		{
			label.setToolTipText((change > 0 ? "Subiu " : "Caiu ") + Math.abs(change)
				+ (Math.abs(change) == 1 ? " posição" : " posições"));
		}
		return label;
	}

	private static JLabel dropSectionLabel(String text)
	{
		JLabel label = new JLabel(text);
		label.setForeground(LiveOnTheme.TEXT_MUTED);
		label.setFont(LiveOnTheme.small());
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		label.setBorder(BorderFactory.createEmptyBorder(11, 4, 5, 0));
		return label;
	}

	private static void addHoverHighlight(Component component, DropRow row)
	{
		component.addMouseListener(new MouseAdapter()
		{
			@Override public void mouseEntered(MouseEvent event) { row.setHover(true); }

			@Override public void mouseExited(MouseEvent event)
			{
				// Moving onto a child label fires an exit on the parent; only clear when truly outside.
				java.awt.Point point = SwingUtilities.convertPoint(event.getComponent(), event.getPoint(), row);
				if (!row.contains(point)) row.setHover(false);
			}
		});
		if (component instanceof java.awt.Container)
		{
			for (Component child : ((java.awt.Container) component).getComponents()) addHoverHighlight(child, row);
		}
	}

	/** A ranking row: rounded highlight on hover/expanded, and a thin bar showing its share of the leader. */
	private static final class DropRow extends JPanel
	{
		private final double share;
		private final boolean expanded;
		private boolean hover;

		private DropRow(double share, boolean expanded)
		{
			super(new BorderLayout());
			this.share = share;
			this.expanded = expanded;
			setOpaque(false);
			setAlignmentX(Component.LEFT_ALIGNMENT);
		}

		private void setHover(boolean hover)
		{
			if (this.hover == hover) return;
			this.hover = hover;
			repaint();
		}

		@Override public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		@Override protected void paintComponent(Graphics graphics)
		{
			Graphics2D g = (Graphics2D) graphics.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			if (hover || expanded)
			{
				g.setColor(LiveOnTheme.CARD_HOVER);
				g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
			}
			int barY = getHeight() - 3;
			int barWidth = Math.max(0, getWidth() - 16);
			g.setColor(LiveOnTheme.DIVIDER);
			g.fillRoundRect(8, barY, barWidth, 2, 2, 2);
			g.setColor(LiveOnTheme.CARD_EDGE);
			g.fillRoundRect(8, barY, (int) Math.round(barWidth * share), 2, 2, 2);
			g.dispose();
			super.paintComponent(graphics);
		}
	}

	private static String dropHint(boolean expanded, boolean own)
	{
		if (expanded) return "Clique para fechar";
		return own ? "Clique para ver seus 5 maiores drops" : "Clique para ver os 5 maiores drops";
	}

	private static String efficiencyHint(MvpCategory category, boolean expanded, boolean own)
	{
		if (expanded) return "Clique para fechar";
		if (!category.isMvp()) return "Clique para abrir o perfil";
		if (own) return "Clique para ver seu resumo de " + category.title;
		boolean bosses = category == MvpCategory.EHB;
		String subject = bosses ? "os bosses" : "as skills";
		return "Clique para ver " + subject + " com mais horas";
	}

	private static void makeClickable(Component component, Runnable toggle, String hint)
	{
		if (component instanceof javax.swing.JComponent
			&& Boolean.TRUE.equals(((javax.swing.JComponent) component).getClientProperty(NO_TOGGLE)))
		{
			return;
		}
		if (component instanceof javax.swing.JComponent)
		{
			javax.swing.JComponent clickable = (javax.swing.JComponent) component;
			clickable.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			if (clickable.getToolTipText() == null)
			{
				clickable.setToolTipText(hint);
			}
			clickable.addMouseListener(new MouseAdapter()
			{
				@Override public void mouseClicked(MouseEvent event) { toggle.run(); }
			});
		}
		if (component instanceof java.awt.Container)
		{
			for (Component child : ((java.awt.Container) component).getComponents())
			{
				makeClickable(child, toggle, hint);
			}
		}
	}

	boolean isDropExpanded(String playerName)
	{
		return normalizePlayer(playerName).equals(expandedDropPlayer);
	}

	void toggleDropExpansion(String playerName)
	{
		String player = normalizePlayer(playerName);
		expandedDropPlayer = player.equals(expandedDropPlayer) ? null : player;
		renderDropRanking(liveRanking, liveOwnDrop);
	}

	private static JPanel createInlineDropDetails(MvpDropEntry entry, Color background, int leftPadding)
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBackground(background);
		panel.setBorder(BorderFactory.createEmptyBorder(6, leftPadding, 8, leftPadding == ROW_DETAILS_INDENT ? 7 : 0));
		panel.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(createDropDetails(entry, detailsWidth(leftPadding)));
		panel.add(javax.swing.Box.createVerticalStrut(6));
		panel.add(createProfileLink(entry.getPlayerName()));
		return panel;
	}

	/** Room for text under a name: the sidebar minus the list margins, the scroll bar and the indent of the details. */
	private static int detailsWidth(int leftPadding)
	{
		return net.runelite.client.ui.PluginPanel.PANEL_WIDTH - 10 - 14 - 7
			- (leftPadding == ROW_DETAILS_INDENT ? 14 : 22) - leftPadding;
	}

	/** Long names continue on the next line instead of being cut. */
	static String wrapped(String text, int width)
	{
		java.awt.FontMetrics metrics = new JLabel().getFontMetrics(META_FONT);
		if (metrics.stringWidth(text) <= width && !javax.swing.plaf.basic.BasicHTML.isHTMLString(text)) return text;
		StringBuilder html = new StringBuilder("<html>");
		String line = "";
		for (String word : text.split(" "))
		{
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && metrics.stringWidth(longer) > width)
			{
				html.append(LiveOnTheme.escapeHtml(line)).append("<br>");
				longer = word;
			}
			line = longer;
		}
		return html.append(LiveOnTheme.escapeHtml(line)).append("</html>").toString();
	}

	private static JPanel createDropDetails(MvpDropEntry entry, int width)
	{
		JPanel details = new JPanel();
		details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
		details.setOpaque(false);
		details.setAlignmentX(Component.LEFT_ALIGNMENT);
		MvpDropDetail[] drops = entry.getTopDrops();
		if (drops == null || drops.length == 0)
		{
			JLabel unavailable = new JLabel("Sem drops na lista");
			unavailable.setForeground(LiveOnTheme.TEXT_MUTED);
			unavailable.setFont(META_FONT);
			unavailable.setHorizontalAlignment(SwingConstants.LEFT);
			details.add(unavailable);
			return details;
		}
		int displayed = 0;
		for (MvpDropDetail drop : drops)
		{
			if (drop.getValue() < 1_000_000L || displayed >= 5) continue;
			String readableItem = drop.getItem().replaceFirst("^(\\d+)x\\s*", "$1x ");
			JLabel item = new JLabel(wrapped(readableItem, width));
			item.setToolTipText(LiveOnTheme.plainTooltip(drop.getItem() + (drop.getSource() == null || drop.getSource().isEmpty()
				? "" : " • " + drop.getSource())));
			item.setForeground(new Color(215, 215, 215));
			item.setFont(META_FONT);
			item.setHorizontalAlignment(SwingConstants.LEFT);
			if (displayed > 0) details.add(javax.swing.Box.createVerticalStrut(4));
			details.add(item);
			displayed++;
		}
		return details;
	}

	private static String normalizePlayer(String value)
	{
		return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
	}

	private static void applyAccountIcon(JLabel label, String accountType)
	{
		Icon icon = accountTypeIcon(accountType);
		if (icon != null)
		{
			label.setIcon(icon);
			label.setIconTextGap(4);
			String typeLabel = accountTypeLabel(accountType);
			String currentTooltip = label.getToolTipText();
			label.setToolTipText(currentTooltip == null || currentTooltip.isEmpty()
				? typeLabel : currentTooltip + " • " + typeLabel);
		}
	}

	private static Icon accountTypeIcon(String accountType)
	{
		String normalized = accountType == null ? "" : accountType.trim().toLowerCase(Locale.ROOT);
		switch (normalized)
		{
			case "ironman": return IRONMAN_ICON;
			case "hardcore":
			case "hardcore_ironman": return HARDCORE_IRONMAN_ICON;
			case "ultimate":
			case "ultimate_ironman": return ULTIMATE_IRONMAN_ICON;
			default: return null;
		}
	}

	private static Icon officialIronIcon(String resource)
	{
		BufferedImage image = ImageUtil.loadImageResource(HiscorePlugin.class, resource);
		return image == null ? null : new ImageIcon(ImageUtil.resizeImage(image, 13, 13));
	}

	private static String accountTypeLabel(String accountType)
	{
		String normalized = accountType == null ? "" : accountType.trim().toLowerCase(Locale.ROOT);
		switch (normalized)
		{
			case "ironman": return "Ironman";
			case "hardcore":
			case "hardcore_ironman": return "Hardcore Ironman";
			case "ultimate":
			case "ultimate_ironman": return "Ultimate Ironman";
			default: return "Conta normal";
		}
	}

	private static String formatValue(long value)
	{
		if (value >= 1_000_000_000L) return String.format(Locale.ROOT, "%.2fB", value / 1_000_000_000d);
		if (value >= 1_000_000L) return String.format(Locale.ROOT, "%.1fM", value / 1_000_000d);
		return String.format(Locale.ROOT, "%,d", value);
	}
}
