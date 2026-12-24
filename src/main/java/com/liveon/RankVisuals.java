package com.liveon;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;

final class RankVisuals
{
	private static final String[][] CUSTOM_RANKS = {
		{"coronel", "coronel.png"},
		{"major", "major.png"},
		{"capitão", "capitao.png"},
		{"capitao", "capitao.png"},
		{"tenente", "tenente.png"},
		{"cadete", "cadete.png"},
		{"sargento", "sargento.png"},
		{"aluno", "aluno.png"},
		{"cabo", "cabo.png"}
	};

	private RankVisuals()
	{
	}

	static Icon rankIconFor(String rankName)
	{
		String file = rankFile(rankName);
		if (file != null)
		{
			BufferedImage image = loadRankImage(file);
			if (image != null)
			{
				return new ImageIcon(image);
			}
		}
		return null;
	}

	static Color rankColor(String rankName)
	{
		String rank = normalize(rankName);
		if (rank.contains("owner") || rank.contains("jmod")) return new Color(202, 155, 56);
		if (rank.contains("administrator")) return new Color(177, 75, 220);
		if (rank.contains("deputy")) return new Color(220, 150, 60);
		if (rank.contains("guest")) return new Color(140, 140, 140);
		if (rank.contains("coronel")) return new Color(184, 135, 42);
		if (rank.contains("major")) return new Color(142, 98, 190);
		if (rank.contains("capit")) return new Color(205, 126, 42);
		if (rank.contains("tenente")) return new Color(70, 125, 190);
		if (rank.contains("cadete")) return new Color(80, 155, 95);
		if (rank.contains("sargento")) return new Color(110, 145, 175);
		if (rank.contains("aluno") || rank.contains("cabo")) return new Color(125, 125, 125);
		return new Color(70, 180, 90);
	}

	private static String rankFile(String rankName)
	{
		String normalized = normalize(rankName);
		for (String[] rank : CUSTOM_RANKS)
		{
			if (normalized.contains(rank[0]))
			{
				return rank[1];
			}
		}
		return null;
	}

	private static String normalize(String value)
	{
		return value == null ? "" : value.toLowerCase(Locale.ROOT);
	}

	private static BufferedImage loadRankImage(String file)
	{
		try (InputStream stream = RankVisuals.class.getResourceAsStream("/ranks/" + file))
		{
			return stream == null ? null : ImageIO.read(stream);
		}
		catch (IOException exception)
		{
			return null;
		}
	}
}

