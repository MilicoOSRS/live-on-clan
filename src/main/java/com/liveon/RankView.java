package com.liveon;

import javax.swing.Icon;

/** One picture of the account for the ranks tab. */
final class RankView
{
	final String account;
	final String clanRank;
	final Icon clanIcon;
	final RankRules rules;
	/** Highest rank the account can ask for, or empty. */
	final String best;
	final Icon bestIcon;
	/** Rank to work for now, or empty when there is none. */
	final String next;
	final Icon nextIcon;

	RankView(String account, String clanRank, Icon clanIcon, RankRules rules, java.util.function.Function<String, Icon> icons)
	{
		this.account = account == null ? "" : account.trim();
		this.clanRank = clanRank == null ? "" : clanRank.trim();
		this.clanIcon = clanIcon;
		this.rules = rules;
		best = rules.best();
		next = nextRank(this.clanRank, best);
		bestIcon = best.isEmpty() ? null : icons.apply(best);
		nextIcon = next.isEmpty() ? null : icons.apply(next);
	}

	static String nextRank(String clanRank, String best)
	{
		int current = RankRules.index(clanRank);
		if (current < 0) return "";
		int next = Math.max(RankRules.FIRST_REQUESTED, Math.max(current, RankRules.index(best)) + 1);
		return next < RankRules.RANKS.size() ? RankRules.RANKS.get(next) : "";
	}
}
