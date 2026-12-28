package com.liveon;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rank items found on one account, kept between logins so the bank does not have to be opened every time.
 * Seeing the bank again replaces everything; until then a new item can only be added.
 */
final class RankMemory
{
	enum Found { QUEST, FIRE, INFERNAL, QUIVER, DIARY, MAX }

	private static final Pattern OBTAINED = Pattern.compile("(\\d+)\\s*/\\s*(\\d+)");

	final Set<Found> found = EnumSet.noneOf(Found.class);
	boolean bankKnown;
	int pets = -1;
	int petSlots;

	/** Written by {@link #text()}; anything unreadable is ignored. */
	static RankMemory parse(String text)
	{
		RankMemory memory = new RankMemory();
		if (text == null) return memory;
		for (String part : text.split(","))
		{
			String name = part.trim();
			if (name.equals("bank")) memory.bankKnown = true;
			else if (name.startsWith("pets=")) memory.readPets(name.substring(5));
			else
			{
				try { memory.found.add(Found.valueOf(name.toUpperCase(Locale.ROOT))); }
				catch (IllegalArgumentException ignored) { }
			}
		}
		return memory;
	}

	String text()
	{
		StringBuilder text = new StringBuilder(bankKnown ? "bank" : "");
		for (Found item : found) text.append(text.length() == 0 ? "" : ",").append(item.name().toLowerCase(Locale.ROOT));
		if (petSlots > 0) text.append(text.length() == 0 ? "" : ",").append("pets=").append(pets).append('/').append(petSlots);
		return text.toString();
	}

	/** Returns what the account has, counting what was seen before. */
	Set<Found> update(Set<Found> seen, boolean bankSeen)
	{
		if (bankSeen)
		{
			found.clear();
			bankKnown = true;
		}
		found.addAll(seen);
		return found;
	}

	/** "Obtained: 16/72", as the collection log shows it. */
	boolean readPets(String text)
	{
		Matcher matcher = OBTAINED.matcher(text);
		if (!matcher.find() || matcher.group(1).length() > 4 || matcher.group(2).length() > 4) return false;
		int obtained = Integer.parseInt(matcher.group(1));
		int slots = Integer.parseInt(matcher.group(2));
		if (slots == 0 || obtained > slots || (obtained == pets && slots == petSlots)) return false;
		pets = obtained;
		petSlots = slots;
		return true;
	}
}
