package com.liveon;

import java.util.Collections;
import java.util.List;

final class PbRankingResponse
{
	boolean has_own_pbs;
	List<Entry> ranking = Collections.emptyList();
	Entry own;

	static final class Entry
	{
		String player_name;
		double seconds;
		int position;
	}
}
