package com.liveon;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.io.IOException;
import java.io.InputStream;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingConstants;
import javax.swing.Scrollable;
import javax.swing.text.BadLocationException;
import javax.swing.table.DefaultTableModel;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;

final class ClanMessagesPanel extends PluginPanel
{
	private static final int MAX_CHAT_LINES = 500;
	private static final int RETAIN_CHAT_LINES = 350;
	private final JTextArea messages = new JTextArea();
	private final JTextArea composer = new JTextArea(2, 20);
	private final JButton publish = new JButton("Publicar");
	private final JButton publishNotice = new JButton("Publicar aviso fixado");
	private final JButton removeNotice = new JButton("Remover aviso atual");
	private final JTextArea noticeComposer = new JTextArea(4, 20);
	// What the server last sent to the staff forms, to tell unsaved typing from an old value.
	private String loadedNotice = "";
	private boolean loadedEventEnabled;
	private String loadedEventName = "";
	private String loadedEventMessage = "";
	private final JLabel noticeStatus = new JLabel("Nenhum aviso carregado");
	private final javax.swing.JCheckBox pinBroadcast = new javax.swing.JCheckBox("Fixar broadcast");
	private final javax.swing.JToggleButton broadcastMode = new javax.swing.JToggleButton("Broadcast", true);
	private final javax.swing.JToggleButton clanMode = new javax.swing.JToggleButton("Clan channel");
	private final JLabel status = new JLabel("Desconectado");
	private final JPanel linkRow = new JPanel(new BorderLayout(0, 4));
	private final JLabel linkText = new JLabel("", SwingConstants.CENTER);
	private final JButton linkButton = new JButton();
	private AccountLink.State linkState = AccountLink.State.HIDDEN;
	private Runnable linkAction = () -> {};
	private final JLabel footerStatus = new JLabel("Desconectado", SwingConstants.CENTER);
	private final java.awt.CardLayout mainCardsLayout = new java.awt.CardLayout();
	private final JPanel mainCards = new JPanel(mainCardsLayout);
	private final JPanel navigationGrid = new JPanel(new java.awt.GridBagLayout());
	private final JPanel mainArea = new JPanel(new BorderLayout(0, 4));
	private final java.util.List<JButton> navigationButtons = new java.util.ArrayList<>();
	private final JButton staffGear = new JButton();
	private final BingoPanel bingoTab = new BingoPanel();
	private boolean bingoVisible;
	private boolean authenticatedView;
	private boolean staffView;
	private String currentPage = "home";
	private final JPanel clanHeader;
	private final JPanel accessTab = new JPanel(new BorderLayout(5, 5));
	private final JPanel chatTab = new JPanel(new BorderLayout(5, 5));
	private final JPanel staffTab = new JPanel(new BorderLayout(5, 5));
	private final MvpPanel mvpTab;
	private final PbPanel pbTab;
	private final RanksPanel ranksTab;
	private final RankRequestsPanel rankRequestsTab;
	/** Every page keeps its scroll pane, so the position is not lost when the tabs are rebuilt. */
	private final java.util.Map<JPanel, JScrollPane> pages = new java.util.HashMap<>();
	private javax.swing.Timer verifyTimer;
	private final LiveOnPanel liveOnTab;
	private final MvpManagementPanel mvpManagementTab;
	private final ClanTagsPanel clanTagsTab;
	private final JTabbedPane staffSections = new JTabbedPane();
	private JPanel messagesStaffSection;
	private JPanel noticesStaffSection;
	private JPanel eventStaffSection;
	private JPanel bingoStaffSection;
	private JPanel mvpTagsStaffSection;
	private JPanel livesStaffSection;
	private final javax.swing.JCheckBox eventEnabled = new javax.swing.JCheckBox("Exibir overlay do evento");
	private final JTextField eventName = new JTextField();
	private final JTextField eventMessage = new JTextField();
	private final JLabel eventStatus = new JLabel(" ");
	private final DefaultTableModel sentMessagesModel = new DefaultTableModel(new String[]{"Staff", "Tipo", "Mensagem"}, 0)
	{
		@Override public boolean isCellEditable(int row, int column) { return false; }
	};
	private final JTable sentMessagesTable = new JTable(sentMessagesModel);
	private final JLabel sentMessagesStatus = new JLabel(" ");
	private java.util.List<StaffSentMessage> currentSentMessages = new java.util.ArrayList<>();
	// Message label shown in the Access tab under the verify button
	private final JLabel accessMessage = new JLabel();
	private final JPanel connectionWarningPanel = new JPanel(new BorderLayout());
	private final JLabel connectionWarningLabel = new JLabel("", SwingConstants.CENTER);
	private int connectionWarningAttempts;

	ClanMessagesPanel(Runnable publishBroadcastAction, Runnable publishClanAction, Runnable verifyTokenAction, Runnable clearMessagesAction, Runnable refreshRanksAction, Runnable requestRankAction, Runnable refreshRankRequestsAction, java.util.function.Consumer<Integer> deleteRankRequestAction, java.util.function.Consumer<RankRequestsPanel.RankRequest> confirmRankRequestAction, java.util.function.Consumer<RankRequestsPanel.RankRequest> declineRankRequestAction, Runnable refreshSentMessagesAction, java.util.function.Consumer<StaffSentMessage> deleteSentMessageAction, java.util.function.Consumer<StaffSentMessage> resendSentMessageAction, java.util.function.Consumer<StaffSentMessage> togglePinnedMessageAction, java.util.function.Consumer<String> publishPanelNoticeAction, Runnable removePanelNoticeAction, java.util.function.Consumer<ClanMessagesPlugin.EventOverlayState> saveEventOverlayAction, Runnable refreshLivesAction, java.util.function.BiConsumer<String, String> saveLiveChannelAction, java.util.function.Consumer<LiveChannel> deleteLiveChannelAction, Runnable refreshMvpMembersAction, java.util.function.Consumer<String> saveMvpMemberAction, java.util.function.Consumer<MvpMember> deleteMvpMemberAction, Runnable refreshClanTagsAction, java.util.function.BiConsumer<String, String> createClanTagAction, java.util.function.BiConsumer<ClanTag, String> addClanTagMemberAction, java.util.function.Consumer<ClanTag> deleteClanTagAction, java.util.function.BiConsumer<ClanTag, ClanTagMember> removeClanTagMemberAction, Runnable refreshPbCategoriesAction, java.util.function.Consumer<PbCategory> selectPbCategoryAction, String initialStaffAccessKey, java.util.function.Consumer<String> saveStaffAccessKeyAction)
	{
		super(false);
		mvpTab = new MvpPanel();
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
		createAccessTab(verifyTokenAction);
		createChatTab();
		mvpManagementTab = new MvpManagementPanel(refreshMvpMembersAction, saveMvpMemberAction, deleteMvpMemberAction);
		clanTagsTab = new ClanTagsPanel(refreshClanTagsAction, createClanTagAction,
			addClanTagMemberAction, deleteClanTagAction, removeClanTagMemberAction);
		ranksTab = new RanksPanel(refreshRanksAction, requestRankAction);
		rankRequestsTab = new RankRequestsPanel(refreshRankRequestsAction, deleteRankRequestAction, confirmRankRequestAction, declineRankRequestAction);
		liveOnTab = new LiveOnPanel(refreshLivesAction, saveLiveChannelAction, deleteLiveChannelAction);
		pbTab = new PbPanel(refreshPbCategoriesAction, selectPbCategoryAction);
		createStaffTab(publishBroadcastAction, publishClanAction, clearMessagesAction, refreshSentMessagesAction,
			deleteSentMessageAction, resendSentMessageAction, togglePinnedMessageAction,
			publishPanelNoticeAction, removePanelNoticeAction, saveEventOverlayAction,
			initialStaffAccessKey, saveStaffAccessKeyAction);
		clanHeader = createClanHeader();
		clanHeader.setVisible(false);
		add(clanHeader, BorderLayout.NORTH);
		setAuthenticated(false, false);
		// RuneLite resizes its window to the minimum height of the side panel: it must not depend on the open page.
		mainArea.setMinimumSize(new Dimension(0, 0));
		add(mainArea, BorderLayout.CENTER);
		add(createLinksFooter(), BorderLayout.SOUTH);
		setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH, 650));
	}

	private JPanel createClanHeader()
	{
		Font brandFont = loadBrandFont();
		JPanel header = new JPanel(new BorderLayout(4, 0));
		header.setBackground(new java.awt.Color(20, 22, 19));
		header.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 2, 0, new java.awt.Color(166, 226, 46)),
			BorderFactory.createEmptyBorder(3, 2, 3, 2)));
		JLabel logo = new JLabel(loadIcon("/live-on-logo.png", 52));
		logo.setToolTipText("Live On Clan");
		header.add(logo, BorderLayout.WEST);
		JPanel brand = new JPanel(new java.awt.GridBagLayout());
		brand.setOpaque(false);
		JPanel lettering = new JPanel(new BorderLayout(0, 1));
		lettering.setOpaque(false);
		JPanel title = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
		title.setOpaque(false);
		JLabel liveTitle = new JLabel("LIVE ");
		liveTitle.setFont(brandFont.deriveFont(21f));
		liveTitle.setForeground(new java.awt.Color(242, 242, 239));
		JLabel onTitle = new JLabel("ON");
		onTitle.setFont(brandFont.deriveFont(21f));
		onTitle.setForeground(new java.awt.Color(166, 226, 46));
		title.add(liveTitle);
		title.add(onTitle);
		JLabel subtitle = new JLabel("CLAN", SwingConstants.CENTER);
		subtitle.setFont(brandFont.deriveFont(12f));
		subtitle.setIcon(loadIcon("/brazil-flag.png", 22));
		subtitle.setHorizontalTextPosition(SwingConstants.LEFT);
		subtitle.setIconTextGap(5);
		subtitle.setToolTipText("Live On Clan · Brasil");
		subtitle.setForeground(new java.awt.Color(235, 235, 230));
		lettering.add(title, BorderLayout.NORTH);
		lettering.add(subtitle, BorderLayout.CENTER);
		brand.add(lettering);
		header.add(brand, BorderLayout.CENTER);
		staffGear.setIcon(loadIcon("/staff-icon.png", 22));
		staffGear.setName("staff");
		staffGear.setToolTipText("Abrir painel da staff");
		staffGear.getAccessibleContext().setAccessibleName("Staff");
		staffGear.setPreferredSize(new Dimension(25, 28));
		staffGear.setFocusPainted(false);
		staffGear.setContentAreaFilled(true);
		staffGear.setOpaque(true);
		staffGear.setRolloverEnabled(true);
		staffGear.getModel().addChangeListener(event -> styleStaffGear("staff".equals(currentPage)));
		styleStaffGear(false);
		staffGear.addActionListener(event -> { if (staffGear.isVisible()) selectPage("staff"); });
		JPanel staffGearHolder = new JPanel(new BorderLayout());
		staffGearHolder.setOpaque(false);
		staffGearHolder.add(staffGear, BorderLayout.NORTH);
		header.add(staffGearHolder, BorderLayout.EAST);
		return header;
	}

	private static Font loadBrandFont()
	{
		try (InputStream stream = ClanMessagesPanel.class.getResourceAsStream("/RussoOne-Regular.ttf"))
		{
			if (stream != null) return Font.createFont(Font.TRUETYPE_FONT, stream);
		}
		catch (FontFormatException | IOException ignored)
		{
			// Keep the header usable if the bundled font cannot be loaded.
		}
		return new Font(Font.SANS_SERIF, Font.BOLD, 12);
	}

	private JPanel createLinksFooter()
	{
		JPanel footer = new JPanel(new BorderLayout());
		footer.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(1, 0, 0, 0, new java.awt.Color(55, 55, 55)),
			BorderFactory.createEmptyBorder(4, 10, 0, 10)));
		JPanel links = new JPanel(new java.awt.GridBagLayout());

		JButton site = new JButton("liveon.gg");
		site.setIcon(loadIconPreservingAspect("/live-on-logo.png", 18));
		site.setIconTextGap(6);
		site.setFont(site.getFont().deriveFont(Font.BOLD));
		site.setToolTipText("Abrir o site do Live ON");
		site.setMargin(new java.awt.Insets(3, 6, 3, 6));
		site.addActionListener(event -> LinkBrowser.browse(LiveOnUrls.SITE));

		JButton discord = new JButton();
		discord.setIcon(loadIcon("/links/discord.png", 16));
		discord.setToolTipText("Abrir Discord do Live ON");
		discord.setMargin(new java.awt.Insets(3, 6, 3, 6));
		discord.addActionListener(event -> LinkBrowser.browse("https://www.discord.gg/liveon"));

		JButton wom = new JButton();
		wom.setIcon(loadIconPreservingAspect("/links/wom.png", 16));
		wom.setToolTipText("Abrir grupo no Wise Old Man");
		wom.setMargin(new java.awt.Insets(3, 6, 3, 6));
		wom.addActionListener(event -> LinkBrowser.browse("https://wiseoldman.net/groups/1945"));

		java.awt.GridBagConstraints cell = new java.awt.GridBagConstraints();
		cell.fill = java.awt.GridBagConstraints.HORIZONTAL;
		cell.insets = new java.awt.Insets(0, 0, 0, 5);
		cell.ipady = 1;
		cell.weightx = 3;
		links.add(site, cell);
		cell.weightx = 1;
		links.add(discord, cell);
		cell.insets = new java.awt.Insets(0, 0, 0, 0);
		links.add(wom, cell);
		footerStatus.setForeground(new java.awt.Color(165, 165, 165));
		footerStatus.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
		linkButton.setMargin(new java.awt.Insets(3, 6, 3, 6));
		linkButton.addActionListener(event -> linkAction.run());
		linkRow.setBorder(BorderFactory.createEmptyBorder(0, 0, 5, 0));
		linkRow.add(linkText, BorderLayout.CENTER);
		linkRow.add(linkButton, BorderLayout.SOUTH);
		linkRow.setVisible(false);
		footer.add(linkRow, BorderLayout.NORTH);
		footer.add(links, BorderLayout.CENTER);
		footer.add(footerStatus, BorderLayout.SOUTH);
		return footer;
	}

	private ImageIcon loadIcon(String resource, int size)
	{
		java.awt.image.BufferedImage image = ImageUtil.loadImageResource(getClass(), resource);
		if (image == null)
		{
			return null;
		}
		java.awt.Image scaled = image.getScaledInstance(size, size, java.awt.Image.SCALE_SMOOTH);
		return new ImageIcon(scaled);
	}

	private ImageIcon loadIconPreservingAspect(String resource, int size)
	{
		java.awt.image.BufferedImage image = ImageUtil.loadImageResource(getClass(), resource);
		if (image == null)
		{
			return null;
		}
		double scale = Math.min((double) size / image.getWidth(), (double) size / image.getHeight());
		int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
		int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
		return new ImageIcon(image.getScaledInstance(width, height, java.awt.Image.SCALE_SMOOTH));
	}

	private static final int UI_ICON_SIZE = 16;
	private static final int UI_ICON_SUPERSAMPLE = 4;

	private ImageIcon createUiIcon(String type)
	{
		if ("trophy".equals(type)) return LiveOnTheme.trophyIcon(new java.awt.Color(166, 226, 46), UI_ICON_SIZE);
		int scaled = UI_ICON_SIZE * UI_ICON_SUPERSAMPLE;
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(scaled, scaled, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL, java.awt.RenderingHints.VALUE_STROKE_PURE);
		graphics.scale(UI_ICON_SUPERSAMPLE, UI_ICON_SUPERSAMPLE);
		graphics.setColor("live".equals(type) ? new java.awt.Color(50, 210, 90)
			: ("home".equals(type) || "crown".equals(type) || "trophy".equals(type) || "bingo".equals(type) || "star".equals(type) || "ranks".equals(type) || "key".equals(type) || "tag".equals(type))
				? new java.awt.Color(166, 226, 46) : new java.awt.Color(210, 210, 210));
		graphics.setStroke(new java.awt.BasicStroke(1.4f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));

		if ("refresh".equals(type))
		{
			graphics.drawArc(2, 2, 11, 11, 35, 285);
			graphics.fillPolygon(new int[]{11, 15, 14}, new int[]{1, 3, 6}, 3);
		}
		else if ("resend".equals(type))
		{
			graphics.drawLine(2, 12, 8, 6);
			graphics.drawLine(8, 6, 13, 6);
			graphics.fillPolygon(new int[]{8, 8, 14}, new int[]{2, 10, 6}, 3);
		}
		else if ("pin".equals(type))
		{
			graphics.drawLine(4, 3, 12, 11);
			graphics.drawLine(8, 8, 3, 13);
			graphics.drawLine(7, 2, 13, 8);
			graphics.drawLine(9, 1, 14, 6);
		}
		else if ("trash".equals(type))
		{
			graphics.drawRect(4, 5, 8, 9);
			graphics.drawLine(3, 4, 13, 4);
			graphics.drawLine(6, 2, 10, 2);
			graphics.drawLine(7, 7, 7, 12);
			graphics.drawLine(9, 7, 9, 12);
		}
		else if ("key".equals(type))
		{
			graphics.drawOval(2, 2, 7, 7);
			graphics.drawLine(8, 8, 14, 14);
			graphics.drawLine(11, 11, 13, 9);
			graphics.drawLine(13, 13, 15, 11);
		}
		else if ("bingo".equals(type))
		{
			for (int row = 0; row < 3; row++)
			{
				for (int column = 0; column < 3; column++)
				{
					if (row == 1 && column == 1) graphics.fillOval(6, 6, 4, 4);
					else graphics.drawOval(2 + column * 5, 2 + row * 5, 2, 2);
				}
			}
		}
		else if ("crown".equals(type))
		{
			graphics.fillPolygon(new int[]{2, 4, 7, 8, 9, 12, 14, 13, 3},
				new int[]{5, 9, 4, 9, 4, 9, 5, 12, 12}, 9);
			graphics.fillRect(3, 12, 10, 2);
		}
		else if ("home".equals(type))
		{
			graphics.drawPolygon(new int[]{2, 8, 14}, new int[]{8, 2, 8}, 3);
			graphics.drawRect(4, 7, 8, 7);
			graphics.drawRect(7, 10, 3, 4);
		}
		else if ("ranks".equals(type))
		{
			graphics.drawPolygon(new int[]{8, 14, 12, 8, 4, 2}, new int[]{1, 4, 11, 15, 11, 4}, 6);
			graphics.drawLine(5, 6, 11, 6);
			graphics.drawLine(6, 9, 10, 9);
		}
		else if ("star".equals(type))
		{
			graphics.fillPolygon(new int[]{8, 10, 15, 11, 12, 8, 4, 5, 1, 6},
				new int[]{1, 6, 6, 9, 14, 11, 14, 9, 6, 6}, 10);
		}
		else if ("live".equals(type))
		{
			graphics.fillOval(4, 4, 8, 8);
		}
		else if ("message".equals(type))
		{
			graphics.drawRoundRect(2, 3, 12, 8, 2, 2);
			graphics.drawLine(5, 11, 4, 14);
			graphics.drawLine(5, 11, 8, 11);
		}
		else if ("requests".equals(type))
		{
			graphics.drawRect(3, 3, 10, 11);
			graphics.drawLine(6, 1, 10, 1);
			graphics.drawLine(5, 6, 11, 6);
			graphics.drawLine(5, 9, 11, 9);
		}
		else if ("tag".equals(type))
		{
			graphics.drawPolygon(new int[]{2, 9, 14, 14, 9, 2}, new int[]{4, 2, 6, 10, 14, 12}, 6);
			graphics.fillOval(5, 6, 2, 2);
		}
		graphics.dispose();
		java.awt.Image downscaled = image.getScaledInstance(UI_ICON_SIZE, UI_ICON_SIZE, java.awt.Image.SCALE_AREA_AVERAGING);
		return new ImageIcon(downscaled);
	}

	private void addNavigationButton(String title, String iconType, JPanel component, String pageKey, String tooltip)
	{
		component.setMinimumSize(new Dimension(0, 0));
		if (component instanceof MvpPanel || component == bingoTab)
		{
			// These sections already own their scrolling. Wrapping them in another
			// scroll pane makes the inner pane consume wheel events without moving.
			mainCards.add(component, pageKey);
		}
		else
		{
			mainCards.add(page(component, false), pageKey);
		}
		LiveOnTheme.PillButton button = new LiveOnTheme.PillButton(title, createUiIcon(iconType));
		button.setName(pageKey);
		button.setToolTipText(tooltip);
		// One row of icon-over-label tabs: every tab gets the same width, so none is left alone.
		button.setVerticalTextPosition(SwingConstants.BOTTOM);
		button.setHorizontalTextPosition(SwingConstants.CENTER);
		button.setIconTextGap(2);
		button.setMargin(new java.awt.Insets(5, 0, 6, 0));
		button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
		button.addActionListener(event -> selectPage(pageKey));
		navigationButtons.add(button);
		int index = navigationButtons.size() - 1;
		java.awt.GridBagConstraints constraints = new java.awt.GridBagConstraints();
		constraints.gridx = index;
		constraints.gridy = 0;
		constraints.weightx = 1.0;
		constraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
		constraints.insets = new java.awt.Insets(0, index > 0 ? 2 : 0, 6, 0);
		navigationGrid.add(button, constraints);
	}

	/** A section opens below its button, which can be the last thing in sight. */
	private static void scrollIntoView(JPanel section)
	{
		SwingUtilities.invokeLater(() ->
		{
			java.awt.Container page = SwingUtilities.getAncestorOfClass(JScrollPane.class, section);
			if (page != null) page.validate();
			section.scrollRectToVisible(new Rectangle(0, 0, section.getWidth(), section.getHeight()));
		});
	}

	private JScrollPane page(JPanel component, boolean fillHeight)
	{
		return pages.computeIfAbsent(component, content -> pageScroll(content, fillHeight));
	}

	static JScrollPane pageScroll(JPanel component)
	{
		return pageScroll(component, false);
	}

	/**
	 * The bar always has its place, so that the page does not get narrower when it becomes longer.
	 * {@code fillHeight} stretches a short page to the bottom of the panel.
	 */
	static JScrollPane pageScroll(JPanel component, boolean fillHeight)
	{
		ViewportWidthPanel viewportContent = new ViewportWidthPanel(fillHeight);
		viewportContent.add(component, BorderLayout.CENTER);
		JScrollPane pageScroll = new JScrollPane(viewportContent)
		{
			@Override public javax.swing.JScrollBar createVerticalScrollBar()
			{
				return new ScrollBar(javax.swing.JScrollBar.VERTICAL)
				{
					@Override public void paint(java.awt.Graphics graphics)
					{
						if (getVisibleAmount() < getMaximum() - getMinimum())
						{
							super.paint(graphics);
							return;
						}
						// Nothing to scroll: only its place is kept.
						graphics.setColor(component.getBackground());
						graphics.fillRect(0, 0, getWidth(), getHeight());
					}
				};
			}
		};
		pageScroll.setBorder(BorderFactory.createEmptyBorder());
		pageScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		pageScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
		pageScroll.getVerticalScrollBar().setUnitIncrement(16);
		pageScroll.setMinimumSize(new Dimension(0, 0));
		passWheelToPage(component, pageScroll);
		return pageScroll;
	}

	/** A table or text box inside the page keeps the wheel even with nothing left to scroll: then the page moves. */
	private static void passWheelToPage(java.awt.Container container, JScrollPane page)
	{
		for (Component child : container.getComponents())
		{
			if (child instanceof JScrollPane)
			{
				JScrollPane inner = (JScrollPane) child;
				inner.addMouseWheelListener(event ->
				{
					javax.swing.JScrollBar bar = inner.getVerticalScrollBar();
					boolean moves = bar.isVisible() && (event.getWheelRotation() < 0 ? bar.getValue() > bar.getMinimum()
						: bar.getValue() + bar.getVisibleAmount() < bar.getMaximum());
					if (!moves) page.dispatchEvent(SwingUtilities.convertMouseEvent(inner, event, page));
				});
			}
			else if (child instanceof java.awt.Container) passWheelToPage((java.awt.Container) child, page);
		}
	}

	private static final class ViewportWidthPanel extends JPanel implements Scrollable
	{
		private final boolean fillHeight;

		private ViewportWidthPanel(boolean fillHeight)
		{
			super(new BorderLayout());
			this.fillHeight = fillHeight;
			setMinimumSize(new Dimension(0, 0));
		}

		@Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
		@Override public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) { return 16; }
		@Override public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) { return Math.max(16, visibleRect.height - 16); }
		@Override public boolean getScrollableTracksViewportWidth() { return true; }
		@Override public boolean getScrollableTracksViewportHeight()
		{
			return fillHeight && getParent() != null && getParent().getHeight() > getPreferredSize().height;
		}
	}

	private void selectPage(String pageKey)
	{
		currentPage = pageKey;
		mainCardsLayout.show(mainCards, pageKey);
		for (JButton button : navigationButtons)
		{
			boolean selected = pageKey.equals(button.getName());
			if (button == staffGear)
			{
				styleStaffGear(selected);
				continue;
			}
			if (button instanceof LiveOnTheme.PillButton) ((LiveOnTheme.PillButton) button).setActive(selected);
		}
	}

	private void styleStaffGear(boolean selected)
	{
		boolean pressed = staffGear.getModel().isPressed();
		boolean highlighted = selected || pressed || staffGear.getModel().isRollover();
		staffGear.setBackground(pressed
			? new java.awt.Color(56, 76, 35)
			: highlighted ? new java.awt.Color(42, 48, 36) : new java.awt.Color(28, 28, 28));
		staffGear.setBorder(highlighted
			? BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(new java.awt.Color(166, 226, 46)),
				BorderFactory.createEmptyBorder(2, 2, 2, 2))
			: BorderFactory.createEmptyBorder(3, 3, 3, 3));
	}

	private static void updateStaffTabStyle(JTabbedPane sections)
	{
		for (int index = 0; index < sections.getTabCount(); index++)
		{
			java.awt.Component component = sections.getTabComponentAt(index);
			if (!(component instanceof JButton)) continue;
			JButton button = (JButton) component;
			boolean selected = index == sections.getSelectedIndex();
			LiveOnTheme.styleTabButton(button, selected, LiveOnTheme.GREEN);
		}
	}

	private JButton verifyButton;
	private void createAccessTab(Runnable verifyTokenAction)
	{
		accessTab.setBorder(BorderFactory.createEmptyBorder(18, 8, 12, 8));
		JPanel welcome = new JPanel();
		welcome.setLayout(new BoxLayout(welcome, BoxLayout.Y_AXIS));
		welcome.add(Box.createVerticalGlue());
		JLabel logo = new JLabel();
		java.awt.image.BufferedImage logoImage = ImageUtil.loadImageResource(getClass(), "/live-on-logo.png");
		if (logoImage != null)
		{
			java.awt.Image scaled = logoImage.getScaledInstance(180, 180, java.awt.Image.SCALE_SMOOTH);
			logo.setIcon(new ImageIcon(scaled));
		}
		logo.setHorizontalAlignment(JLabel.CENTER);
		logo.setAlignmentX(Component.CENTER_ALIGNMENT);
		welcome.add(logo);
		welcome.add(Box.createVerticalStrut(8));
		JLabel title = new JLabel("Bem-vindo ao Live On Clan", SwingConstants.CENTER);
		title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
		title.setAlignmentX(Component.CENTER_ALIGNMENT);
		welcome.add(title);
		welcome.add(Box.createVerticalStrut(12));
		// Authentication via RSN + WOM group verification. Use default button size so countdown fits.
		verifyButton = new JButton("Verificar agora");
		verifyButton.setBackground(new java.awt.Color(190, 104, 0));
		verifyButton.setForeground(java.awt.Color.WHITE);
		verifyButton.addActionListener(event -> verifyTokenAction.run());
		verifyButton.setAlignmentX(Component.CENTER_ALIGNMENT);
		verifyButton.setMaximumSize(new Dimension(190, 30));
		welcome.add(verifyButton);
		welcome.add(Box.createVerticalStrut(8));
		connectionWarningPanel.setBackground(new java.awt.Color(57, 43, 20));
		connectionWarningPanel.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(new java.awt.Color(205, 126, 15)),
			BorderFactory.createEmptyBorder(7, 8, 7, 8)));
		connectionWarningPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
		connectionWarningPanel.setMaximumSize(new Dimension(205, 58));
		connectionWarningLabel.setForeground(new java.awt.Color(255, 193, 72));
		connectionWarningPanel.add(connectionWarningLabel, BorderLayout.CENTER);
		connectionWarningPanel.setVisible(false);
		welcome.add(connectionWarningPanel);
		accessMessage.setHorizontalAlignment(JLabel.CENTER);
		accessMessage.setForeground(new java.awt.Color(235, 178, 55));
		accessMessage.setAlignmentX(Component.CENTER_ALIGNMENT);
		accessMessage.setText("");
		accessMessage.setVisible(false);
		welcome.add(accessMessage);
		welcome.add(Box.createVerticalStrut(14));
		JLabel description = new JLabel(
			"<html><div style='width:147px;text-align:center'>Acompanhe a disputa pelos MVPs<br>"
				+ "Confira os melhores PBs do clã<br>"
				+ "Saiba quem está ao vivo na Twitch<br>"
				+ "Atualize seu rank automaticamente<br>"
				+ "Receba os comunicados oficiais do clã.</div></html>",
			SwingConstants.CENTER);
		description.setForeground(new java.awt.Color(185, 185, 185));
		description.setAlignmentX(Component.CENTER_ALIGNMENT);
		welcome.add(description);
		welcome.add(Box.createVerticalStrut(8));
		JLabel membersOnly = new JLabel("Exclusivo para membros", SwingConstants.CENTER);
		membersOnly.setForeground(new java.awt.Color(210, 160, 55));
		membersOnly.setAlignmentX(Component.CENTER_ALIGNMENT);
		welcome.add(membersOnly);
		welcome.add(Box.createVerticalStrut(14));
		welcome.add(LiveOnPanel.createApplyCard());
		welcome.add(Box.createVerticalGlue());
		accessTab.add(welcome, BorderLayout.CENTER);
	}

	void setVerifyEnabled(boolean enabled)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (verifyButton != null)
			{
				if (verifyTimer != null) verifyTimer.stop();
				verifyButton.setEnabled(enabled);
				if (enabled) verifyButton.setText("Verificar agora");
			}
		});
	}

	void startVerifyCooldown(int seconds)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (verifyButton == null) return;
			// Two countdowns at once would fight over the text and enable the button too soon.
			if (verifyTimer != null) verifyTimer.stop();
			verifyButton.setEnabled(false);
			final int[] remaining = { seconds };
			javax.swing.Timer timer = new javax.swing.Timer(1000, null);
			verifyTimer = timer;
			timer.addActionListener(e ->
			{
				remaining[0]--;
				if (remaining[0] <= 0)
				{
					timer.stop();
					verifyButton.setEnabled(true);
					verifyButton.setText("Verificar agora");
				}
				else
				{
					verifyButton.setText("Verificar em " + remaining[0] + "s");
				}
			});
			verifyButton.setText("Verificar em " + remaining[0] + "s");
			timer.setInitialDelay(1000);
			timer.start();
		});
	}

	private void createChatTab()
	{
		messages.setEditable(false);
		messages.setLineWrap(true);
		messages.setWrapStyleWord(true);
		chatTab.add(new JScrollPane(messages), BorderLayout.CENTER);
		chatTab.add(status, BorderLayout.SOUTH);
	}

	private void createStaffTab(Runnable publishBroadcastAction, Runnable publishClanAction, Runnable clearMessagesAction, Runnable refreshSentMessagesAction, java.util.function.Consumer<StaffSentMessage> deleteSentMessageAction, java.util.function.Consumer<StaffSentMessage> resendSentMessageAction, java.util.function.Consumer<StaffSentMessage> togglePinnedMessageAction, java.util.function.Consumer<String> publishPanelNoticeAction, Runnable removePanelNoticeAction, java.util.function.Consumer<ClanMessagesPlugin.EventOverlayState> saveEventOverlayAction, String initialStaffAccessKey, java.util.function.Consumer<String> saveStaffAccessKeyAction)
	{
		staffTab.setBackground(LiveOnTheme.BACKGROUND);
		staffTab.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LiveOnTheme.DIVIDER));
		JPanel publisher = new JPanel(new BorderLayout(5, 5));
		JPanel composerHeader = new JPanel(new BorderLayout());
		JLabel composerTitle = new JLabel("Mensagem para o clã");
		composerTitle.setForeground(LiveOnTheme.ORANGE);
		composerTitle.setFont(LiveOnTheme.bold());
		JButton expandComposer = new JButton("Expandir");
		expandComposer.setMargin(new java.awt.Insets(1, 5, 1, 5));
		JPanel composerTitleRow = new JPanel(new BorderLayout(4, 0));
		composerTitleRow.add(composerTitle, BorderLayout.CENTER);
		composerTitleRow.add(expandComposer, BorderLayout.EAST);
		composerHeader.add(composerTitleRow, BorderLayout.NORTH);
		javax.swing.ButtonGroup publishModes = new javax.swing.ButtonGroup();
		publishModes.add(broadcastMode);
		publishModes.add(clanMode);
		JPanel modeSelector = new JPanel(new GridLayout(1, 2, 2, 0));
		modeSelector.setBorder(BorderFactory.createEmptyBorder(4, 0, 2, 0));
		modeSelector.add(broadcastMode);
		modeSelector.add(clanMode);
		clanMode.setMargin(new java.awt.Insets(2, 2, 2, 2));
		pinBroadcast.setToolTipText("Entregar este broadcast também aos próximos jogadores que entrarem");
		JPanel composerOptions = new JPanel(new BorderLayout());
		composerOptions.add(modeSelector, BorderLayout.NORTH);
		composerOptions.add(pinBroadcast, BorderLayout.SOUTH);
		composerHeader.add(composerOptions, BorderLayout.SOUTH);
		publisher.add(composerHeader, BorderLayout.NORTH);
		broadcastMode.addActionListener(event -> pinBroadcast.setEnabled(true));
		clanMode.addActionListener(event -> pinBroadcast.setEnabled(false));
		composer.setLineWrap(true);
		composer.setWrapStyleWord(true);
		composer.setBackground(LiveOnTheme.CARD);
		composer.setForeground(LiveOnTheme.TEXT);
		composer.setCaretColor(LiveOnTheme.TEXT);
		JScrollPane composerScrollPane = new JScrollPane(composer);
		composerScrollPane.setBorder(BorderFactory.createLineBorder(LiveOnTheme.CARD_EDGE));
		composerScrollPane.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 20, 48));
		expandComposer.addActionListener(event ->
		{
			boolean expanded = "Expandir".equals(expandComposer.getText());
			expandComposer.setText(expanded ? "Recolher" : "Expandir");
			composerScrollPane.setPreferredSize(new Dimension(
				PluginPanel.PANEL_WIDTH - 20, expanded ? 120 : 48));
			publisher.setMaximumSize(new Dimension(Integer.MAX_VALUE, publisher.getPreferredSize().height));
			publisher.revalidate();
		});
		publisher.add(composerScrollPane, BorderLayout.CENTER);
		publish.setText("Enviar mensagem");
		publish.setBackground(LiveOnTheme.ACTION);
		publish.setForeground(java.awt.Color.WHITE);
		publish.addActionListener(event ->
		{
			if (broadcastMode.isSelected()) publishBroadcastAction.run();
			else publishClanAction.run();
		});
		JButton clear = new JButton(createUiIcon("trash"));
		clear.setToolTipText("Limpar todas as mensagens");
		clear.setPreferredSize(new Dimension(36, 26));
		clear.addActionListener(event ->
		{
			int result = JOptionPane.showConfirmDialog(this, "Apagar todas as mensagens do clã?", "Confirmar limpeza", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
			if (result == JOptionPane.YES_OPTION) clearMessagesAction.run();
		});
		JPanel publishActions = new JPanel(new BorderLayout(4, 0));
		publishActions.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
		publishActions.add(publish, BorderLayout.CENTER);
		publishActions.add(clear, BorderLayout.EAST);
		publisher.add(publishActions, BorderLayout.SOUTH);

		JPanel history = new JPanel(new BorderLayout(5, 5));
		history.setBorder(BorderFactory.createTitledBorder("Mensagens enviadas"));
		LiveOnTheme.plainCells(sentMessagesTable);
		sentMessagesTable.setBackground(LiveOnTheme.CARD);
		sentMessagesTable.setForeground(LiveOnTheme.TEXT);
		sentMessagesTable.setGridColor(LiveOnTheme.DIVIDER);
		sentMessagesTable.setSelectionBackground(LiveOnTheme.CARD_HOVER);
		sentMessagesTable.setSelectionForeground(LiveOnTheme.TEXT);
		sentMessagesTable.getTableHeader().setBackground(LiveOnTheme.CARD_HOVER);
		sentMessagesTable.getTableHeader().setForeground(LiveOnTheme.TEXT_MUTED);
		sentMessagesTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
		sentMessagesTable.getColumnModel().getColumn(0).setPreferredWidth(55);
		sentMessagesTable.getColumnModel().getColumn(0).setMaxWidth(70);
		sentMessagesTable.getColumnModel().getColumn(1).setPreferredWidth(58);
		sentMessagesTable.getColumnModel().getColumn(1).setMaxWidth(72);
		history.add(new JScrollPane(sentMessagesTable), BorderLayout.CENTER);
		JButton refresh = new JButton(createUiIcon("refresh"));
		refresh.setToolTipText("Atualizar mensagens");
		refresh.addActionListener(event -> refreshSentMessagesAction.run());
		JButton resend = new JButton(createUiIcon("resend"));
		resend.setToolTipText("Reenviar mensagem selecionada");
		resend.addActionListener(event -> withSelectedSentMessage(resendSentMessageAction));
		JButton remove = new JButton(createUiIcon("trash"));
		remove.setToolTipText("Remover mensagem selecionada");
		remove.addActionListener(event -> withSelectedSentMessage(deleteSentMessageAction));
		JButton togglePinned = new JButton(createUiIcon("pin"));
		togglePinned.setToolTipText("Fixar ou desfixar broadcast selecionado");
		togglePinned.addActionListener(event -> withSelectedSentMessage(togglePinnedMessageAction));
		JPanel historyActions = new JPanel(new GridLayout(1, 4, 3, 0));
		historyActions.add(refresh);
		historyActions.add(resend);
		historyActions.add(togglePinned);
		historyActions.add(remove);
		sentMessagesStatus.setForeground(LiveOnTheme.TEXT_MUTED);
		sentMessagesStatus.setFont(LiveOnTheme.small());
		JPanel historyFooter = new JPanel(new BorderLayout(3, 3));
		historyFooter.add(historyActions, BorderLayout.NORTH);
		historyFooter.add(sentMessagesStatus, BorderLayout.SOUTH);
		history.add(historyFooter, BorderLayout.SOUTH);

		publisher.setMaximumSize(new Dimension(Integer.MAX_VALUE, publisher.getPreferredSize().height));
		history.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 12, 175));
		history.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));
		messagesStaffSection = new JPanel();
		messagesStaffSection.setLayout(new BoxLayout(messagesStaffSection, BoxLayout.Y_AXIS));
		publisher.setAlignmentX(Component.LEFT_ALIGNMENT);
		history.setAlignmentX(Component.LEFT_ALIGNMENT);
		messagesStaffSection.add(publisher);
		messagesStaffSection.add(Box.createVerticalStrut(5));
		messagesStaffSection.add(history);
		messagesStaffSection.add(Box.createVerticalGlue());
		noticesStaffSection = createNoticesManagement(publishPanelNoticeAction, removePanelNoticeAction);
		eventStaffSection = createEventManagement(saveEventOverlayAction);
		bingoStaffSection = createBingoManagement();
		mvpTagsStaffSection = createMvpTagsManagement();
		livesStaffSection = liveOnTab.managementPanel();
		staffSections.setTabLayoutPolicy(JTabbedPane.WRAP_TAB_LAYOUT);
		LiveOnTheme.styleTabs(staffSections, LiveOnTheme.GREEN);
		rebuildStaffSections(false);
		staffSections.addChangeListener(event -> updateStaffTabStyle(staffSections));
		staffTab.add(staffSections, BorderLayout.CENTER);

		JPanel security = new JPanel(new BorderLayout(4, 4));
		security.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LiveOnTheme.DIVIDER));
		JButton securityToggle = new JButton("▸ Segurança da staff");
		securityToggle.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
		securityToggle.setForeground(LiveOnTheme.TEXT_MUTED);
		JPasswordField staffAccessKey = new JPasswordField(
			initialStaffAccessKey == null ? "" : initialStaffAccessKey);
		staffAccessKey.setToolTipText("Chave administrativa configurada no servidor");
		staffAccessKey.setBackground(LiveOnTheme.CARD);
		staffAccessKey.setForeground(LiveOnTheme.TEXT);
		staffAccessKey.setCaretColor(LiveOnTheme.TEXT);
		staffAccessKey.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(LiveOnTheme.CARD_EDGE),
			BorderFactory.createEmptyBorder(2, 4, 2, 4)));
		JButton saveStaffKey = new JButton("Salvar chave");
		JLabel staffKeyStatus = new JLabel(" ");
		staffKeyStatus.setForeground(LiveOnTheme.TEXT_MUTED);
		staffKeyStatus.setFont(LiveOnTheme.small());
		saveStaffKey.addActionListener(event ->
		{
			char[] password = staffAccessKey.getPassword();
			try
			{
				saveStaffAccessKeyAction.accept(new String(password).trim());
				staffKeyStatus.setText(password.length == 0 ? "Chave removida" : "Chave salva");
			}
			finally
			{
				java.util.Arrays.fill(password, '\0');
			}
		});
		JPanel securityFooter = new JPanel(new BorderLayout(4, 4));
		securityFooter.add(saveStaffKey, BorderLayout.NORTH);
		securityFooter.add(staffKeyStatus, BorderLayout.SOUTH);
		JPanel securityContent = new JPanel(new BorderLayout(4, 4));
		securityContent.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
		securityContent.add(staffAccessKey, BorderLayout.CENTER);
		securityContent.add(securityFooter, BorderLayout.SOUTH);
		securityContent.setVisible(false);
		securityToggle.addActionListener(event ->
		{
			boolean show = !securityContent.isVisible();
			securityContent.setVisible(show);
			securityToggle.setText(show ? "▾ Segurança da staff" : "▸ Segurança da staff");
			security.revalidate();
		});
		security.add(securityToggle, BorderLayout.NORTH);
		security.add(securityContent, BorderLayout.CENTER);
		staffTab.add(security, BorderLayout.SOUTH);
	}

	private JPanel createNoticesManagement(java.util.function.Consumer<String> publishPanelNoticeAction,
		Runnable removePanelNoticeAction)
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
		JLabel explanation = new JLabel("<html><div style='width:175px'><b>Aviso fixo no painel</b><br><br>"
			+ "Este aviso ficará visível<br>"
			+ "no topo da aba Painel.<br><br>"
			+ "Ao publicar um novo aviso,<br>"
			+ "o atual será substituído.</div></html>");
		explanation.setForeground(LiveOnTheme.TEXT_MUTED);
		explanation.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(explanation);
		panel.add(Box.createVerticalStrut(7));
		noticeComposer.setLineWrap(true);
		noticeComposer.setWrapStyleWord(true);
		noticeComposer.setToolTipText("Texto que será exibido na seção Avisos da página Início");
		noticeComposer.setBackground(LiveOnTheme.CARD);
		noticeComposer.setForeground(LiveOnTheme.TEXT);
		noticeComposer.setCaretColor(LiveOnTheme.TEXT);
		JScrollPane noticeScroll = new JScrollPane(noticeComposer);
		noticeScroll.setBorder(BorderFactory.createLineBorder(LiveOnTheme.CARD_EDGE));
		noticeScroll.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 24, 72));
		noticeScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
		noticeScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(noticeScroll);
		panel.add(Box.createVerticalStrut(7));
		publishNotice.setBackground(LiveOnTheme.ACTION);
		publishNotice.setForeground(java.awt.Color.WHITE);
		publishNotice.addActionListener(event ->
		{
			String text = noticeComposer.getText().trim();
			if (text.isEmpty())
			{
				noticeStatus.setText("Digite o aviso antes de publicar");
				return;
			}
			noticeStatus.setText("Publicando...");
			publishPanelNoticeAction.accept(text);
		});
		removeNotice.addActionListener(event ->
		{
			noticeStatus.setText("Removendo...");
			removePanelNoticeAction.run();
		});
		noticeStatus.setForeground(LiveOnTheme.TEXT_MUTED);
		noticeStatus.setFont(LiveOnTheme.small());
		JPanel actions = new JPanel(new GridLayout(0, 1, 4, 0));
		actions.add(publishNotice);
		actions.add(removeNotice);
		actions.add(noticeStatus);
		actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, actions.getPreferredSize().height));
		actions.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(actions);
		panel.add(Box.createVerticalGlue());
		return panel;
	}

	private JPanel createEventManagement(
		java.util.function.Consumer<ClanMessagesPlugin.EventOverlayState> saveEventOverlayAction)
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBorder(BorderFactory.createEmptyBorder(8, 6, 8, 6));
		JLabel title = new JLabel("OVERLAY DO EVENTO");
		title.setForeground(LiveOnTheme.GREEN);
		title.setFont(LiveOnTheme.bold());
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(title);
		panel.add(Box.createVerticalStrut(5));
		eventEnabled.setAlignmentX(Component.LEFT_ALIGNMENT);
		eventEnabled.setForeground(LiveOnTheme.TEXT);
		panel.add(eventEnabled);
		addEventField(panel, "Campo 1", eventName, "Texto da primeira linha");
		JLabel clockHint = new JLabel("Relógio automático · Brasília");
		clockHint.setForeground(LiveOnTheme.TEXT_FAINT);
		clockHint.setFont(LiveOnTheme.small());
		panel.add(clockHint);
		addEventField(panel, "Campo 2", eventMessage, "Texto da segunda linha");
		JButton save = new JButton("Salvar overlay");
		save.setBackground(LiveOnTheme.ACTION);
		save.setForeground(java.awt.Color.WHITE);
		save.setAlignmentX(Component.LEFT_ALIGNMENT);
		save.addActionListener(event ->
		{
			ClanMessagesPlugin.EventOverlayState state = new ClanMessagesPlugin.EventOverlayState();
			state.enabled = eventEnabled.isSelected();
			state.eventName = eventName.getText().trim();
			state.staffMessage = eventMessage.getText().trim();
			eventStatus.setText("Salvando...");
			saveEventOverlayAction.accept(state);
		});
		panel.add(Box.createVerticalStrut(8));
		panel.add(save);
		eventStatus.setForeground(LiveOnTheme.TEXT_MUTED);
		eventStatus.setFont(LiveOnTheme.small());
		eventStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(eventStatus);
		panel.add(Box.createVerticalGlue());
		return panel;
	}

	private JPanel createBingoManagement()
	{
		JPanel bingoManagement = bingoTab.administration();
		JPanel overlayFooter = new JPanel();
		overlayFooter.setLayout(new BoxLayout(overlayFooter, BoxLayout.Y_AXIS));
		JButton overlayToggle = new JButton("▸ Overlay do bingo");
		overlayToggle.setHorizontalAlignment(SwingConstants.LEFT);
		overlayToggle.setForeground(LiveOnTheme.TEXT_MUTED);
		overlayToggle.setAlignmentX(Component.LEFT_ALIGNMENT);
		overlayToggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		eventStaffSection.setAlignmentX(Component.LEFT_ALIGNMENT);
		eventStaffSection.setMaximumSize(new Dimension(Integer.MAX_VALUE, 205));
		eventStaffSection.setVisible(false);
		overlayToggle.addActionListener(event ->
		{
			boolean expanded = !eventStaffSection.isVisible();
			eventStaffSection.setVisible(expanded);
			if (expanded) scrollIntoView(eventStaffSection);
			overlayToggle.setText(expanded ? "▾ Overlay do bingo" : "▸ Overlay do bingo");
			overlayFooter.revalidate();
			overlayFooter.repaint();
		});
		overlayFooter.add(eventStaffSection);
		overlayFooter.add(overlayToggle);
		JPanel combined = new JPanel(new BorderLayout());
		combined.add(bingoManagement, BorderLayout.CENTER);
		combined.add(overlayFooter, BorderLayout.SOUTH);
		return combined;
	}

	private JPanel createMvpTagsManagement()
	{
		JPanel mvpBody = new JPanel(new BorderLayout(0, 4));
		JLabel fixedMvp = new JLabel("MVP · etiqueta fixa");
		fixedMvp.setToolTipText("A etiqueta MVP faz parte do ranking e não pode ser excluída");
		fixedMvp.setForeground(LiveOnTheme.TEXT_MUTED);
		fixedMvp.setFont(LiveOnTheme.small());
		mvpBody.add(fixedMvp, BorderLayout.NORTH);
		mvpBody.add(mvpManagementTab, BorderLayout.CENTER);
		mvpBody.setPreferredSize(new Dimension(190, 300));
		mvpBody.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
		mvpBody.setAlignmentX(Component.LEFT_ALIGNMENT);
		mvpBody.setVisible(false);

		JButton mvpToggle = new JButton("▸ MVP");
		mvpToggle.setHorizontalAlignment(SwingConstants.LEFT);
		mvpToggle.setForeground(LiveOnTheme.TEXT_MUTED);
		mvpToggle.setAlignmentX(Component.LEFT_ALIGNMENT);
		mvpToggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		JPanel mvpFooter = new JPanel();
		mvpFooter.setLayout(new BoxLayout(mvpFooter, BoxLayout.Y_AXIS));
		mvpToggle.addActionListener(event ->
		{
			boolean expanded = !mvpBody.isVisible();
			mvpBody.setVisible(expanded);
			if (expanded) scrollIntoView(mvpBody);
			mvpToggle.setText(expanded ? "▾ MVP" : "▸ MVP");
			mvpFooter.revalidate();
			mvpFooter.repaint();
		});
		mvpFooter.add(mvpBody);
		mvpFooter.add(mvpToggle);

		JPanel combined = new JPanel(new BorderLayout());
		combined.add(clanTagsTab, BorderLayout.CENTER);
		combined.add(mvpFooter, BorderLayout.SOUTH);
		return combined;
	}

	private static void addEventField(JPanel panel, String label, JTextField field, String tooltip)
	{
		JLabel title = new JLabel(label);
		title.setForeground(LiveOnTheme.TEXT_MUTED);
		title.setFont(LiveOnTheme.small());
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		field.setToolTipText(tooltip);
		field.setBackground(LiveOnTheme.CARD);
		field.setForeground(LiveOnTheme.TEXT);
		field.setCaretColor(LiveOnTheme.TEXT);
		field.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(LiveOnTheme.CARD_EDGE),
			BorderFactory.createEmptyBorder(2, 4, 2, 4)));
		field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		field.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(Box.createVerticalStrut(5));
		panel.add(title);
		panel.add(field);
	}

	private void addStaffSection(String title, JPanel content, String tooltip, String iconType)
	{
		JScrollPane component = page(content, true);
		staffSections.addTab(title, component);
		JButton button = new JButton(createUiIcon(iconType));
		button.setToolTipText(tooltip);
		button.setPreferredSize(new Dimension(34, 26));
		button.setFocusPainted(false);
		button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
		button.addActionListener(event ->
		{
			int index = staffSections.indexOfComponent(component);
			if (index >= 0) staffSections.setSelectedIndex(index);
		});
		staffSections.setTabComponentAt(staffSections.indexOfComponent(component), button);
		updateStaffTabStyle(staffSections);
	}

	void setDeputyOwner(boolean deputyOwner)
	{
		SwingUtilities.invokeLater(() ->
		{
			bingoTab.refreshPermissions();
			rebuildStaffSections(deputyOwner);
			staffTab.revalidate();
			staffTab.repaint();
		});
	}

	private void rebuildStaffSections(boolean deputyOwner)
	{
		java.awt.Component selected = staffSections.getSelectedComponent();
		staffSections.removeAll();
		addStaffSection("Ranks", rankRequestsTab, "Solicitações de rank", "requests");
		addStaffSection("Broadcast", messagesStaffSection, "Enviar broadcasts e mensagens", "message");
		addStaffSection("Lives", livesStaffSection, "Gerenciar canais da Twitch", "live");
		addStaffSection("Bingo", bingoStaffSection, "Bingo e overlay do evento", "bingo");
		if (deputyOwner)
		{
			addStaffSection("Etiquetas", mvpTagsStaffSection, "Gerenciar MVP e etiquetas do clã", "tag");
		}
		addStaffSection("Aviso painel", noticesStaffSection, "Gerenciar aviso fixo do Painel", "pin");
		int selectedIndex = selected == null ? -1 : staffSections.indexOfComponent(selected);
		if (selectedIndex >= 0) staffSections.setSelectedIndex(selectedIndex);
	}

	private void withSelectedSentMessage(java.util.function.Consumer<StaffSentMessage> action)
	{
		int selectedRow = sentMessagesTable.getSelectedRow();
		if (selectedRow < 0 || selectedRow >= currentSentMessages.size())
		{
			sentMessagesStatus.setText("Selecione uma mensagem");
			return;
		}
		action.accept(currentSentMessages.get(selectedRow));
	}

	BingoPanel bingo() { return bingoTab; }

	void updateBingo(com.google.gson.JsonObject board)
	{
		SwingUtilities.invokeLater(() -> {
			if (!authenticatedView) return;
			bingoTab.update(board);
			boolean visible = board.get("visible").getAsBoolean();
			if (visible != bingoVisible) { bingoVisible = visible; setAuthenticated(authenticatedView, staffView); }
		});
	}

	void setAuthenticated(boolean authenticated, boolean staff)
	{
		SwingUtilities.invokeLater(() ->
		{
			authenticatedView = authenticated; staffView = staff;
			refreshLinkRow();
			if (!authenticated) bingoVisible = false;
			mvpTab.setStaff(authenticated && staff);
			staffGear.setVisible(authenticated && staff);
			clanHeader.setVisible(authenticated);
			revalidate();
			repaint();
			publishNotice.setEnabled(authenticated && staff);
			removeNotice.setEnabled(authenticated && staff);
			mainArea.removeAll();
			mainCards.removeAll();
			navigationGrid.removeAll();
			navigationButtons.clear();
			if (!authenticated)
			{
				mainCards.add(page(accessTab, true), "access");
				mainArea.add(mainCards, BorderLayout.CENTER);
				mainCardsLayout.show(mainCards, "access");
				mainArea.revalidate();
				mainArea.repaint();
				return;
			}
			addNavigationButton("Painel", "home", liveOnTab, "home", "Painel principal do clã");
			addNavigationButton("MVPs", "crown", mvpTab, "mvp", "Rankings MVP");
			addNavigationButton("PBs", "trophy", pbTab, "pbs", "Recordes pessoais do clã");
			addNavigationButton("Ranks", "star", ranksTab, "ranks", "Solicitação de ranks");
			if (bingoVisible) addNavigationButton("Bingo", "bingo", bingoTab, "bingo", "Progresso e itens que faltam");
			if (staff)
			{
				mainCards.add(staffTab, "staff");
				navigationButtons.add(staffGear);
			}
			mainArea.add(navigationGrid, BorderLayout.NORTH);
			mainArea.add(mainCards, BorderLayout.CENTER);
			String destination = currentPage;
			if (("bingo".equals(destination) && !bingoVisible) || ("staff".equals(destination) && !staff)) destination = "home";
			selectPage(destination);
			mainArea.revalidate();
			mainArea.repaint();
		});
	}

	void setConnectionDisabled(boolean disabled)
	{
		SwingUtilities.invokeLater(() ->
		{
			if (verifyTimer != null) verifyTimer.stop();
			verifyButton.setEnabled(true);
			verifyButton.setText("Verificar agora");
			if (disabled)
			{
				connectionWarningAttempts = 0;
				connectionWarningPanel.setVisible(false);
				accessMessage.setText("");
				accessMessage.setVisible(false);
				footerStatus.setText("Aguardando verificação");
			}
			else
			{
				connectionWarningAttempts = 0;
				connectionWarningPanel.setVisible(false);
				accessMessage.setText("");
				accessMessage.setVisible(false);
				footerStatus.setText("Conectando...");
			}
		});
	}

	void showConnectionRequired()
	{
		SwingUtilities.invokeLater(() ->
		{
			connectionWarningAttempts++;
			connectionWarningLabel.setText(connectionWarningAttempts == 1
				? "<html><center>Ative <b>Conectar ao clan</b><br>nas configurações do plugin.</center></html>"
				: "<html><center>A conexão continua desativada.<br>Ative a opção e tente novamente.</center></html>");
			connectionWarningPanel.setVisible(true);
			accessMessage.setVisible(false);
			footerStatus.setText("Conexão desativada");
			accessTab.revalidate();
			accessTab.repaint();
		});
	}

	void setLinkAction(Runnable action)
	{
		linkAction = action;
	}

	/** Any thread. {@code detail} is the code to confirm while waiting, otherwise why the last attempt stopped. */
	void setAccountLink(AccountLink.State state, String detail)
	{
		SwingUtilities.invokeLater(() ->
		{
			boolean justLinked = state == AccountLink.State.LINKED && linkState == AccountLink.State.WAITING;
			linkState = state;
			String text = detail;
			String color = LiveOnTheme.hex(LiveOnTheme.ORANGE);
			String button = "Linkar ao Discord";
			if (state == AccountLink.State.REQUIRED)
			{
				if (text.isEmpty()) text = "Plugin não linkado neste PC. Seus drops ficam guardados aqui até você linkar.";
				button = "Linkar ao Discord";
			}
			else if (state == AccountLink.State.WAITING)
			{
				text = detail.isEmpty() ? "Gerando o código..." : "Confirme no site o código <b>" + LiveOnTheme.escapeHtml(detail) + "</b>";
				button = "Gerar outro código";
			}
			else if (justLinked)
			{
				text = "Plugin linkado ao seu Discord";
				color = LiveOnTheme.hex(LiveOnTheme.GREEN);
			}
			linkText.setText("<html><div style='width:150px;text-align:center'><font color='" + color + "'>" + text
				+ "</font></div></html>");
			linkText.setVisible(!text.isEmpty());
			linkButton.setText(button);
			linkButton.setToolTipText("<html>Depois de linkar, ninguém consegue usar só o seu nick<br>"
				+ "para enviar drops ou agir como staff no seu lugar.</html>");
			linkButton.setVisible(state != AccountLink.State.LINKED);
			linkRow.putClientProperty("needed", state != AccountLink.State.HIDDEN && (state != AccountLink.State.LINKED || justLinked));
			refreshLinkRow();
		});
	}

	private void refreshLinkRow()
	{
		linkRow.setVisible(authenticatedView && Boolean.TRUE.equals(linkRow.getClientProperty("needed")));
		revalidate();
		repaint();
	}

	void setAuthenticatedPlayer(String playerName)
	{
		mvpTab.setOwnPlayerName(playerName);
		SwingUtilities.invokeLater(() -> footerStatus.setText(
			playerName == null || playerName.trim().isEmpty()
				? "Desconectado"
				: "<html><font color='" + LiveOnTheme.hex(LiveOnTheme.GREEN) + "'>●</font> Conectado como <b>"
					+ LiveOnTheme.escapeHtml(playerName.trim())
					+ "</b></html>"));
	}

	void setBroadcastAllowed(boolean allowed)
	{
		SwingUtilities.invokeLater(() ->
		{
			broadcastMode.setEnabled(allowed);
			if (!allowed)
			{
				clanMode.setSelected(true);
				pinBroadcast.setSelected(false);
				pinBroadcast.setEnabled(false);
			}
			else
			{
				pinBroadcast.setEnabled(broadcastMode.isSelected());
			}
			staffTab.revalidate();
			staffTab.repaint();
		});
	}

	void setAccessMessage(String text)
	{
		SwingUtilities.invokeLater(() ->
		{
			connectionWarningAttempts = 0;
			connectionWarningPanel.setVisible(false);
			if (text == null || text.trim().isEmpty())
			{
				accessMessage.setText("");
				accessMessage.setVisible(false);
			}
			else
			{
				accessMessage.setText(centered(text));
				accessMessage.setVisible(true);
			}
		});
	}

	String getDraft() { return composer.getText().trim(); }
	String getCurrentRank() { return ranksTab.getCurrentRank(); }
	void clearDraft() { composer.setText(""); }
	void setDraft(String text, boolean pinned)
	{
		SwingUtilities.invokeLater(() ->
		{
			composer.setText(text == null ? "" : text);
			pinBroadcast.setSelected(pinned);
		});
	}
	void clearMessages() { SwingUtilities.invokeLater(() -> messages.setText("")); }
	void setPublishing(boolean value) { SwingUtilities.invokeLater(() -> publish.setEnabled(!value)); }
	void setDataDirectory(net.runelite.client.util.Filepath directory) { mvpTab.setDataDirectory(directory); }
	void setMvpDrops(java.util.List<MvpDropEntry> ranking, MvpDropEntry own)
	{
		mvpTab.updateDropRanking(ranking, own);
	}
	void setMvpCollections(MvpEfficiencyRanking logs, MvpEfficiencyRanking pets) { mvpTab.updateCollections(logs, pets); }
	void setMvpIcon(MvpCategory category, java.awt.image.BufferedImage image) { mvpTab.setIcon(category, image); }
	void setMvpMonthTotal(long total) { mvpTab.setMonthTotal(total); }
	void setMvpParticipationEnabled(boolean enabled) { mvpTab.setParticipationEnabled(enabled); }
	void updatePbCategories(java.util.List<PbCategory> categories) { pbTab.updateCategories(categories); }
	void beginPbRankingRequest(long generation) { pbTab.beginRankingRequest(generation); }
	void updatePbRanking(PbRankingResponse response, long generation) { pbTab.updateRanking(response, generation); }
	void failPbRanking(long generation) { pbTab.failRanking(generation); }
	void setPbRefreshEnabled(boolean enabled) { pbTab.setRefreshEnabled(enabled); }
	void setPbParticipationEnabled(boolean enabled) { pbTab.setParticipationEnabled(enabled); }
	void setMvpEfficiency(java.util.List<MvpEfficiencyEntry> ehb, MvpEfficiencyEntry ownEhb,
		java.util.List<MvpEfficiencyEntry> ehp, MvpEfficiencyEntry ownEhp)
	{
		mvpTab.updateEfficiencyRankings(ehb, ownEhb, ehp, ownEhp);
	}
	void updateRanks(RankView view) { ranksTab.update(view); }
	void clearRanksStatus() { ranksTab.setStatus(" "); }
	void setRankRequestState(boolean pending, int cooldownSeconds)
	{
		ranksTab.setRankRequestState(pending, cooldownSeconds);
	}
	private static String centered(String text)
	{
		return "<html><div style='width:147px;text-align:center'>" + text + "</div></html>";
	}

	/** Longer messages take a second line instead of being cut. */
	private void setFooterStatus(String text)
	{
		boolean fits = text == null || footerStatus.getFontMetrics(footerStatus.getFont()).stringWidth(text) <= PluginPanel.PANEL_WIDTH - 35;
		footerStatus.setText(fits ? text : centered(text));
	}

	void setStatus(String text)
	{
		SwingUtilities.invokeLater(() ->
		{
			status.setText(text);
			setFooterStatus(text);
			ranksTab.setStatus(text);
		});
	}
	void setStatusSuccess(String text)
	{
		SwingUtilities.invokeLater(() ->
		{
			status.setText(text);
			setFooterStatus(text);
			ranksTab.setStatusSuccess(text);
		});
	}
	void addMessage(ClanMessage message)
	{
		SwingUtilities.invokeLater(() ->
		{
			messages.append("[" + (message.getAuthor() == null ? "Clã" : message.getAuthor()) + "] " + message.getMessage() + "\n");
			if (Boolean.TRUE.equals(message.getPinned())
				|| (message.getPinned() instanceof Number && ((Number) message.getPinned()).intValue() != 0))
			{
				liveOnTab.updatePinnedBroadcast(message.getMessage());
			}
			trimMessageHistory();
		});
	}

	private void trimMessageHistory()
	{
		int lineCount = messages.getLineCount();
		if (lineCount <= MAX_CHAT_LINES)
		{
			return;
		}
		try
		{
			int removeUpToLine = Math.max(0, lineCount - RETAIN_CHAT_LINES);
			int removeEndOffset = messages.getLineStartOffset(removeUpToLine);
			messages.replaceRange("", 0, removeEndOffset);
		}
		catch (BadLocationException exception)
		{
			messages.setText("");
		}
	}
	void updateRankRequests(java.util.List<RankRequestsPanel.RankRequest> requests)
	{
		rankRequestsTab.update(requests);
	}
	void setRankRequestsStatus(String text)
	{
		rankRequestsTab.setStatus(text);
	}
	void updateRankRequestActivity(java.util.List<RankRequestsPanel.RankRequestActivity> activities)
	{
		rankRequestsTab.updateActivity(activities);
	}
	void updateSentMessages(java.util.List<StaffSentMessage> sentMessages)
	{
		SwingUtilities.invokeLater(() ->
		{
			TableSelection.refill(sentMessagesTable, currentSentMessages, sentMessages, sentMessage -> sentMessage.id, () ->
			{
				sentMessagesModel.setRowCount(0);
				for (StaffSentMessage sentMessage : sentMessages)
				{
					String compactMode = "CLAN".equalsIgnoreCase(sentMessage.mode) ? "Clan" : "Broadcast";
					if (sentMessage.isPinned()) compactMode += " •";
					sentMessagesModel.addRow(new Object[]{sentMessage.author == null ? "—" : sentMessage.author, compactMode, sentMessage.message});
				}
			});
			currentSentMessages = new java.util.ArrayList<>(sentMessages);
			sentMessagesStatus.setText(sentMessages.size() + " mensagem(ns)");
		});
	}
	void setSentMessagesStatus(String text)
	{
		SwingUtilities.invokeLater(() -> sentMessagesStatus.setText(text));
	}
	void connectAgenda(ClanAgenda agenda, java.util.function.LongConsumer toggleReminderAction)
	{
		SwingUtilities.invokeLater(() -> liveOnTab.agendaSection().connect(agenda, toggleReminderAction));
	}

	/** Null hides it. */
	void showSession(SessionSummary.Snapshot session)
	{
		SwingUtilities.invokeLater(() -> liveOnTab.sessionSection().show(session));
	}

	void updateAgenda()
	{
		SwingUtilities.invokeLater(() -> liveOnTab.agendaSection().render());
	}

	void updatePanelNotice(String message)
	{
		SwingUtilities.invokeLater(() ->
		{
			String value = message == null ? "" : message.trim();
			// This runs every minute: never replace a notice the staff is still writing.
			if (!isUnsavedDraft(noticeComposer.getText(), loadedNotice, value))
			{
				if (!noticeComposer.getText().equals(value)) noticeComposer.setText(value);
				noticeStatus.setText(value.isEmpty() ? "Nenhum aviso publicado" : "Aviso atual carregado");
			}
			loadedNotice = value;
			liveOnTab.updatePinnedNotice(value);
		});
	}
	void clearPanelNotice()
	{
		SwingUtilities.invokeLater(() ->
		{
			noticeComposer.setText("");
			loadedNotice = "";
			liveOnTab.updatePinnedNotice("");
		});
	}
	void updatePinnedBroadcast(String message) { liveOnTab.updatePinnedBroadcast(message); }

	/** True when a field holds text that is neither what was last loaded into it nor what the server has now. */
	static boolean isUnsavedDraft(String current, String loaded, String incoming)
	{
		String text = current.trim();
		return !text.equals(loaded) && !text.equals(incoming);
	}
	void setPanelNoticeStatus(String text)
	{
		SwingUtilities.invokeLater(() -> noticeStatus.setText(text));
	}
	void updateEventOverlay(ClanMessagesPlugin.EventOverlayState state)
	{
		SwingUtilities.invokeLater(() ->
		{
			boolean enabled = state != null && state.enabled;
			String name = state == null || state.eventName == null ? "" : state.eventName.trim();
			String text = state == null || state.staffMessage == null ? "" : state.staffMessage.trim();
			// This runs every few seconds: keep the whole form while any part of it has unsaved changes.
			boolean unsaved = (eventEnabled.isSelected() != loadedEventEnabled && eventEnabled.isSelected() != enabled)
				|| isUnsavedDraft(eventName.getText(), loadedEventName, name)
				|| isUnsavedDraft(eventMessage.getText(), loadedEventMessage, text);
			if (unsaved || eventName.hasFocus() || eventMessage.hasFocus()) return;
			loadedEventEnabled = enabled;
			loadedEventName = name;
			loadedEventMessage = text;
			eventEnabled.setSelected(enabled);
			eventName.setText(name);
			eventMessage.setText(text);
			eventStatus.setText(state != null && state.enabled ? "Overlay ativo" : "Overlay desativado");
		});
	}
	void setEventOverlayStatus(String text)
	{
		SwingUtilities.invokeLater(() -> eventStatus.setText(text));
	}
	void updateOnlineLives(java.util.List<LiveChannel> channels) { liveOnTab.updateOnline(channels); }
	void updateRecentActivities(java.util.List<RecentActivity> activities) { liveOnTab.updateRecent(activities); }
	void updateDropOfDay(RecentActivity drop) { liveOnTab.updateDropOfDay(drop); }
	void updateManagedLives(java.util.List<LiveChannel> channels) { liveOnTab.updateManaged(channels); }
	void setLivesStatus(String text) { liveOnTab.setStatus(text); }
	void clearLiveFields() { liveOnTab.clearFields(); }
	void updateMvpMembers(java.util.List<MvpMember> members) { mvpManagementTab.update(members); }
	void setMvpMembersStatus(String text) { mvpManagementTab.setStatus(text); }
	void clearMvpMemberField() { mvpManagementTab.clearField(); }
	void updateClanTags(ClanTagsResponse response) { clanTagsTab.update(response); }
	void setClanTagsStatus(String text) { clanTagsTab.setStatus(text); }
	void clearClanTagCode() { clanTagsTab.clearCode(); }
	void clearClanTagMember() { clanTagsTab.clearMember(); }

	boolean isPinSelected()
	{
		return broadcastMode.isSelected() && pinBroadcast.isSelected();
	}

	static final class StaffSentMessage
	{
		String id;
		String author;
		String message;
		String mode;
		Object pinned;

		boolean isPinned()
		{
			return Boolean.TRUE.equals(pinned)
				|| (pinned instanceof Number && ((Number) pinned).intValue() != 0);
		}
	}
}
