package com.liveon;

import java.awt.Color;

/** The rankings of the MVP tab. The leader of each one wears its tag, in its color, in the clan list and chat. */
enum MvpCategory
{
	DROPS("Drops", "MVP", 0xffc628),
	EHB("EHB", "MVP", 0xff6b5e),
	EHP("EHP", "MVP", 0x4fe0cf),
	/** Same colors the server gives the automatic LOG and PET clan tags. */
	LOGS("Logs", "LOG", 0x66b2ff),
	PETS("Pets", "PET", 0xc68cff);

	final String title;
	final String tag;
	final Color color;

	MvpCategory(String title, String tag, int rgb)
	{
		this.title = title;
		this.tag = tag;
		this.color = new Color(rgb);
	}

	boolean isMvp()
	{
		return "MVP".equals(tag);
	}

	String markup()
	{
		return " <col=" + String.format("%06x", color.getRGB() & 0xffffff) + ">" + tag + "</col>";
	}

	/**
	 * One MVP tag per ranking the player leads. Members added by the staff lead none, and older servers do not
	 * say which one: both keep the golden tag.
	 */
	static String badges(java.util.Collection<String> led)
	{
		StringBuilder badges = new StringBuilder();
		for (MvpCategory category : values())
		{
			if (category.isMvp() && led != null && led.contains(category.name().toLowerCase(java.util.Locale.ROOT)))
			{
				badges.append(category.markup());
			}
		}
		return badges.length() == 0 ? DROPS.markup() : badges.toString();
	}
}
