package com.liveon;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.Test;
import static org.junit.Assert.*;

public class SyncClientTest
{
	private static final HttpUrl BASE = HttpUrl.get("https://example.invalid/");

	private interface Server { String answer(Request request, JsonObject body) throws IOException; }

	private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
	private final Map<String, String> results = new ConcurrentHashMap<>();
	private int status = 200;

	private OkHttpClient http(Server server)
	{
		return new OkHttpClient.Builder().addInterceptor(chain ->
		{
			Request request = chain.request();
			requests.add(request.method() + " " + request.url().encodedPath());
			JsonObject body = null;
			if (request.body() != null)
			{
				Buffer buffer = new Buffer();
				request.body().writeTo(buffer);
				body = new Gson().fromJson(buffer.readUtf8(), JsonObject.class);
			}
			String answer = server.answer(request, body);
			return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("test")
				.code(body == null ? 200 : status).body(ResponseBody.create(null, answer)).build();
		}).build();
	}

	private void read(SyncClient sync, String path)
	{
		read(sync, path, null);
	}

	private void read(SyncClient sync, String path, RuntimeException failure)
	{
		sync.newCall(new Request.Builder().url(BASE + path).header("X-Live-On-Player", "Milico").build())
			.enqueue(new Callback()
			{
				@Override public void onFailure(Call call, IOException exception) { results.put(path, "failed"); }
				@Override public void onResponse(Call call, Response response) throws IOException
				{
					results.put(path, response.code() + " " + response.body().string()
						+ response.header("X-Marker", ""));
					if (failure != null) throw failure;
				}
			});
	}

	private static void finish(OkHttpClient http) throws InterruptedException
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
		while (http.dispatcher().runningCallsCount() + http.dispatcher().queuedCallsCount() > 0)
		{
			assertTrue("calls did not finish", System.nanoTime() < deadline);
			Thread.sleep(5);
		}
	}

	/** Answers each part with its own path; what the client already knows comes back as 304. */
	private static String parts(JsonObject body)
	{
		JsonArray answers = new JsonArray();
		body.getAsJsonArray("parts").forEach(element ->
		{
			String path = element.getAsJsonObject().get("path").getAsString();
			JsonObject answer = new JsonObject();
			answer.addProperty("path", path);
			boolean same = element.getAsJsonObject().has("etag");
			answer.addProperty("status", path.startsWith("admin") ? 403 : same ? 304 : 200);
			if (!path.startsWith("admin")) answer.addProperty("etag", "tag-" + path);
			JsonObject headers = new JsonObject();
			if (!same) headers.addProperty("X-Marker", "!");
			answer.add("headers", headers);
			if (!same) answer.addProperty("body", path);
			answers.add(answer);
		});
		JsonObject result = new JsonObject();
		result.add("parts", answers);
		return result.toString();
	}

	@Test
	public void onePollIsOneRequestAndEachReaderGetsItsOwnAnswer() throws Exception
	{
		OkHttpClient http = http((request, body) -> parts(body));
		SyncClient sync = new SyncClient(http, new Gson());
		for (int poll = 0; poll < 2; poll++)
		{
			results.clear();
			sync.batch(BASE, () ->
			{
				read(sync, "messages?after=1", new IllegalStateException("reader failed"));
				read(sync, "lives");
				read(sync, "admin/rank-requests");
			});
			finish(http);
			assertEquals("200 \"messages?after=1\"!", results.get("messages?after=1"));
			assertEquals("Unchanged answers are repeated from memory", "200 \"lives\"!", results.get("lives"));
			assertTrue(results.get("admin/rank-requests").startsWith("403"));
		}
		assertEquals(java.util.Arrays.asList("POST /sync", "POST /sync"), requests);
	}

	@Test
	public void olderServerIsReadOneByOne() throws Exception
	{
		status = 404;
		OkHttpClient http = http((request, body) -> body == null ? "alone" : "{\"error\": \"not_found\"}");
		SyncClient sync = new SyncClient(http, new Gson());
		for (int poll = 0; poll < 2; poll++)
		{
			sync.batch(BASE, () -> { read(sync, "messages"); read(sync, "lives"); });
			finish(http);
		}
		assertEquals("200 alone", results.get("messages"));
		assertEquals("/sync is not tried again right away", 1, Collections.frequency(requests, "POST /sync"));
		assertEquals(5, requests.size());
	}

	@Test
	public void everyReaderHearsAboutAFailure() throws Exception
	{
		status = 503;
		OkHttpClient http = http((request, body) -> "{\"error\": \"membership_refreshing\"}");
		SyncClient sync = new SyncClient(http, new Gson());
		sync.batch(BASE, () -> { read(sync, "messages"); read(sync, "lives"); });
		finish(http);
		assertTrue(results.get("messages").startsWith("503"));
		assertTrue(results.get("lives").startsWith("503"));

		status = 200;
		for (String broken : new String[]{"<html>", "{}", "{\"parts\": [{\"path\": \"other\", \"status\": 200}]}"})
		{
			results.clear();
			OkHttpClient brokenHttp = http((request, body) -> broken);
			SyncClient brokenSync = new SyncClient(brokenHttp, new Gson());
			brokenSync.batch(BASE, () -> { read(brokenSync, "messages"); read(brokenSync, "lives"); });
			finish(brokenHttp);
			assertEquals(broken, "failed", results.get("messages"));
			assertEquals(broken, "failed", results.get("lives"));
		}
	}

	@Test
	public void outsideAPollRequestsGoStraightOut() throws Exception
	{
		OkHttpClient http = http((request, body) -> "alone");
		SyncClient sync = new SyncClient(http, new Gson());
		read(sync, "messages");
		sync.batch(BASE, () -> { });
		finish(http);
		assertEquals(Collections.singletonList("GET /messages"), requests);
	}

	/** Only runs against a real clan server started by hand: LIVEON_SYNC_URL=http://127.0.0.1:port/ */
	@Test
	public void talksToTheRealServer() throws Exception
	{
		String url = System.getenv("LIVEON_SYNC_URL");
		org.junit.Assume.assumeTrue(url != null);
		HttpUrl base = HttpUrl.get(url);
		String[] paths = {"messages?after=0&sessionStart=1", "event-overlay", "bingo", "lives", "mvp-members", "clan-tags",
			"panel/notice", "stats/mvp-drops?includeOwn=1", "stats/mvp-efficiency?includeOwn=1", "stats/recent-activity",
			"stats/mvp-drops?since=2026-12-22T03%3A00%3A00Z"};
		List<Integer> networkCalls = Collections.synchronizedList(new ArrayList<>());
		OkHttpClient http = new OkHttpClient.Builder().addNetworkInterceptor(chain ->
		{
			Response response = chain.proceed(chain.request());
			networkCalls.add(response.code());
			return response;
		}).build();
		SyncClient sync = new SyncClient(http, new Gson());
		for (int poll = 0; poll < 2; poll++)
		{
			results.clear();
			sync.batch(base, () ->
			{
				for (String path : paths)
					sync.newCall(new Request.Builder().url(base + path).header("X-Live-On-Player", "Regular Member").build())
						.enqueue(new Callback()
						{
							@Override public void onFailure(Call call, IOException error) { results.put(path, "failed " + error); }
							@Override public void onResponse(Call call, Response response) throws IOException
							{
								results.put(path, response.code() + " " + response.body().string());
							}
						});
			});
			finish(http);
			for (String path : paths) assertTrue(path + " -> " + results.get(path), results.get(path).startsWith("200 "));
		}
		assertEquals(java.util.Arrays.asList(200, 200), networkCalls);
	}
}
