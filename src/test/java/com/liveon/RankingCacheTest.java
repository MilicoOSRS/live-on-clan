package com.liveon;

import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import okhttp3.Cache;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.junit.Test;
import static org.junit.Assert.*;

public class RankingCacheTest
{
	/** The clan server marks /stats answers as cacheable for 30 s although they contain the player's own position. */
	@Test
	public void rankingIsNotReusedForAnotherAccountButStillUsesTheEtag() throws Exception
	{
		HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", exchange -> {
			String player = exchange.getRequestHeaders().getFirst("X-Live-On-Player");
			String etag = "\"" + player + "\"";
			exchange.getResponseHeaders().add("ETag", etag);
			exchange.getResponseHeaders().add("Cache-Control", "public, max-age=30");
			exchange.getResponseHeaders().add("Vary", "Accept-Encoding");
			if (etag.equals(exchange.getRequestHeaders().getFirst("If-None-Match")))
			{
				exchange.sendResponseHeaders(304, -1);
			}
			else
			{
				byte[] body = player.getBytes(java.nio.charset.StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
			}
			exchange.close();
		});
		server.start();
		File folder = Files.createTempDirectory("ranking-cache-test").toFile();
		Cache cache = new Cache(folder, 1024 * 1024);
		OkHttpClient http = new OkHttpClient.Builder().cache(cache).build();
		String url = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort() + "/stats";
		try
		{
			assertEquals("Milico 200", ask(http, url, "Milico"));
			assertEquals("Unchanged answers cost an empty 304", "Milico 304", ask(http, url, "Milico"));
			assertEquals("Riven 200", ask(http, url, "Riven"));
		}
		finally
		{
			server.stop(0);
			http.dispatcher().executorService().shutdownNow();
			http.connectionPool().evictAll();
			cache.delete();
		}
	}

	private static String ask(OkHttpClient http, String url, String player) throws Exception
	{
		Request request = new Request.Builder().url(url).header("X-Live-On-Player", player)
			.cacheControl(ClanMessagesPlugin.REVALIDATE).build();
		try (Response response = http.newCall(request).execute())
		{
			assertNotNull(response.networkResponse());
			return response.body().string() + " " + response.networkResponse().code();
		}
	}
}
