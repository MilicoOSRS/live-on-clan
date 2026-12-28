package com.liveon;

import com.google.gson.Gson;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Kills per hour of each boss on Wise Old Man, to turn the kills of a session into EHB without waiting for its next update. */
final class EhbRates
{
	private static final class Rate
	{
		String boss;
		double rate;
	}

	private final Map<String, Double> perHour;

	private EhbRates(Map<String, Double> perHour)
	{
		this.perHour = Collections.unmodifiableMap(perHour);
	}

	/** Answer of /v2/efficiency/rates?metric=ehb. Null when nothing in it can be used. */
	static EhbRates parse(Gson gson, String json)
	{
		Rate[] rates = gson.fromJson(json, Rate[].class);
		Map<String, Double> perHour = new HashMap<>();
		if (rates != null)
			for (Rate rate : rates)
				if (rate != null && rate.boss != null && Double.isFinite(rate.rate) && rate.rate > 0)
					perHour.put(key(rate.boss), rate.rate);
		return perHour.isEmpty() ? null : new EhbRates(perHour);
	}

	/** Group ironmen are ranked as regular accounts there. */
	static String accountType(int ironmanVarbit)
	{
		switch (ironmanVarbit)
		{
			case 1:
			case 3: return "ironman";
			case 2: return "ultimate";
			default: return "main";
		}
	}

	/** Bosses and modes without a rate, such as the entry mode of a raid, are worth nothing. */
	double ehb(Map<String, Integer> kills)
	{
		double total = 0;
		for (Map.Entry<String, Integer> entry : kills.entrySet())
		{
			Double rate = perHour.get(key(entry.getKey()));
			if (rate != null) total += entry.getValue() / rate;
		}
		return total;
	}

	/** The same boss as the game chat ("Tombs of Amascut: Expert Mode") and the site ("tombs_of_amascut_expert") write it. */
	static String key(String boss)
	{
		String key = boss.toLowerCase(Locale.ROOT).replaceAll("['’]", "").replaceAll("[^a-z0-9]+", " ").trim();
		return key.replaceFirst("^the ", "").replaceAll("\\s*\\bawakened\\b\\s*", " ").trim()
			.replaceFirst("^(barrows|lunar) chests$", "$1 chest")
			.replaceFirst("^tombs of amascut expert mode$", "tombs of amascut expert");
	}
}
