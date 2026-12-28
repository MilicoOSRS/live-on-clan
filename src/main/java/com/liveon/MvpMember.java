package com.liveon;

import com.google.gson.annotations.SerializedName;

final class MvpMember
{
	int id;
	@SerializedName("player_name")
	String playerName;
	/** Rankings this player leads ("drops", "ehb", "ehp"); null for staff picks and older servers. */
	java.util.List<String> categories;
}
