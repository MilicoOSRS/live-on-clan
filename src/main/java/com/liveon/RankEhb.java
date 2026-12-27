package com.liveon;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

/** Total Efficient Hours Bossed of one account, as Wise Old Man reports it, and what each rank asks for. */
final class RankEhb
{
	private static final int[] STEPS = {400, 500, 600};

	private final String accountKey;
	private final int hours;

	RankEhb(String accountKey, double hours)
	{
		this.accountKey = accountKey;
		this.hours = (int) Math.floor(hours);
	}

	/** Reads the player answer of Wise Old Man. */
	static RankEhb parsePlayer(Gson gson, String json, String accountKey)
	{
		JsonObject player = gson.fromJson(json, JsonObject.class);
		if (player == null || !player.has("ehb") || player.get("ehb").isJsonNull())
			throw new IllegalStateException("Wise Old Man did not send the EHB");
		return new RankEhb(accountKey, player.get("ehb").getAsDouble());
	}

	/** Hours of the given account, or -1 when they are not known. */
	static int hoursOf(RankEhb value, String accountKey)
	{
		return value != null && value.accountKey.equals(accountKey) ? value.hours : -1;
	}

	/** Zero for the ranks without an EHB requirement. */
	static int required(String rank)
	{
		if ("Tenente".equalsIgnoreCase(rank)) return STEPS[0];
		if ("Capitão".equalsIgnoreCase(rank)) return STEPS[1];
		if ("Major".equalsIgnoreCase(rank)) return STEPS[2];
		return 0;
	}

	/** Unknown hours never take a rank away: the staff still reviews the request. */
	static boolean meets(int hours, String rank)
	{
		return hours < 0 || hours >= required(rank);
	}

	static String requirement(int hours, int required)
	{
		if (hours < 0) return "! EHB: não verificado — buscando no Wise Old Man";
		return (hours >= required ? "✓ " : "✕ ") + "EHB no Wise Old Man: " + hours + "/" + required;
	}

	/** For the list of verified data: the next step this account still has to reach. */
	static String overview(int hours)
	{
		for (int step : STEPS) if (hours < step) return requirement(hours, step);
		return requirement(hours, STEPS[STEPS.length - 1]);
	}
}
