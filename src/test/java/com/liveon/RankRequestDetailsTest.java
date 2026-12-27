package com.liveon;

import com.google.gson.Gson;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class RankRequestDetailsTest
{
	private static String text(String json)
	{
		return RankRequestsPanel.detailsText(new Gson().fromJson(json, RankRequestsPanel.RankRequest.class));
	}

	@Test
	public void staffSeesTheEhbFromTheServerInsteadOfTheOneSentByThePlayer()
	{
		assertEquals("✕ EHB no Wise Old Man: 355/400\n✓ Quest cape detectado",
			text("{\"id\": 1, \"rank_name\": \"Tenente\", \"ehb\": 355, \"ehb_required\": 400,"
				+ "\"details\": [\"✓ Quest cape detectado\", \"✓ EHB no Wise Old Man: 999/600\"]}"));
		assertEquals("! EHB: não verificado", text("{\"ehb\": null, \"ehb_required\": 400, \"details\": []}"));
	}

	@Test
	public void olderServerSendsNoData()
	{
		assertEquals("", text("{\"id\": 1, \"player_name\": \"Milico\", \"rank_name\": \"Cabo\"}"));
	}
}
