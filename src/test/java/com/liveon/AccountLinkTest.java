package com.liveon;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class AccountLinkTest
{
	private final List<String> shown = new CopyOnWriteArrayList<>();
	private final List<String> opened = new CopyOnWriteArrayList<>();
	private final List<String> received = new CopyOnWriteArrayList<>();
	private final AtomicReference<String> saved = new AtomicReference<>();
	private final AtomicReference<String> pendingHash = new AtomicReference<>("");
	private final AtomicReference<String> acceptedHash = new AtomicReference<>("");
	private final AtomicInteger refused = new AtomicInteger();
	private volatile int statusCode = 200;
	private volatile int startCode = 201;
	private volatile long expiresIn = 600;
	private volatile String startAnswer;
	private HttpServer server;
	private HttpUrl base;
	private ScheduledExecutorService executor;
	private LinkKeys keys;
	private OkHttpClient http;
	private AccountLink link;

	@Before public void open() throws Exception
	{
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		base = HttpUrl.parse("http://127.0.0.1:" + server.getAddress().getPort());
		server.createContext("/", exchange -> {
			String path = exchange.getRequestURI().getPath();
			String key = exchange.getRequestHeaders().getFirst(LinkKeys.HEADER);
			received.add(path + " " + key);
			ByteArrayOutputStream body = new ByteArrayOutputStream();
			InputStream input = exchange.getRequestBody();
			for (int value; (value = input.read()) >= 0;) body.write(value);
			int code = 200;
			String answer = "{}";
			if (path.equals("/plugin-link/start"))
			{
				code = startCode;
				pendingHash.set(new Gson().fromJson(body.toString("UTF-8"), JsonObject.class).get("keyHash").getAsString());
				answer = startAnswer != null ? startAnswer : "{\"code\":\"ABCD-EFGH\",\"expiresIn\":" + expiresIn + "}";
			}
			else if (path.equals("/plugin-link/status"))
			{
				code = statusCode;
				boolean linked = !acceptedHash.get().isEmpty();
				answer = "{\"linked\":" + linked + ",\"thisComputer\":"
					+ (linked && key != null && LinkKeys.hash(key).equals(acceptedHash.get())) + "}";
			}
			else if (path.equals("/refused"))
			{
				code = 401;
				answer = "{\"error\": \"link_required\"}";
			}
			byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(code, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
		executor = Executors.newSingleThreadScheduledExecutor();
		keys = new LinkKeys(() -> base, refused::incrementAndGet);
		http = new OkHttpClient.Builder().addNetworkInterceptor(keys).build();
		link = new AccountLink(http, new Gson(), executor, () -> base, keys, opened::add,
			(state, detail) -> shown.add(state + ":" + detail), 20);
	}

	@After public void close()
	{
		link.logout();
		executor.shutdownNow();
		server.stop(0);
		http.dispatcher().executorService().shutdown();
	}

	private void waitFor(String expected) throws Exception
	{
		long limit = System.nanoTime() + 5_000_000_000L;
		while (System.nanoTime() < limit)
		{
			if (!shown.isEmpty() && shown.get(shown.size() - 1).equals(expected)) return;
			Thread.sleep(5);
		}
		throw new AssertionError("Expected " + expected + " in " + shown);
	}

	private void get(HttpUrl url, String player) throws Exception
	{
		Request.Builder request = new Request.Builder().url(url);
		if (player != null) request.header("X-Live-On-Player", player);
		try (Response response = http.newCall(request.build()).execute())
		{
			assertNotNull(response.body().string()); // still readable after the check for "link_required"
		}
	}

	@Test public void theKeyIsKeptOnlyAfterTheWebsiteConfirms() throws Exception
	{
		link.login("Kenwood BR", null, saved::set);
		waitFor("OPTIONAL:");
		link.start();
		waitFor("WAITING:ABCD-EFGH");
		assertEquals("https://liveon.gg/vincular-plugin?codigo=ABCD-EFGH", opened.get(0));
		assertNull(saved.get());
		get(base.resolve("/stats"), "Kenwood BR");
		assertTrue(received.contains("/stats null"));
		link.login("Kenwood BR", null, saved::set); // a world hop meanwhile does not cancel the attempt
		acceptedHash.set(pendingHash.get());
		waitFor("LINKED:");
		assertEquals(pendingHash.get(), LinkKeys.hash(saved.get()));
		get(base.resolve("/stats"), "Kenwood BR");
		assertTrue(received.contains("/stats " + saved.get()));
		assertEquals(1, opened.size());
	}

	@Test public void onlyACodeIsAcceptedAsACode() throws Exception
	{
		for (String code : new String[]{"\"<img src='http://127.0.0.1:9/x'>\"", "\"ABCD&x=1\"", "\"\"", "{}", "[1]", "null",
			"\"../../conta\"", "\"ABCD-EFGH-ABCD-EFGH-ABCD\""})
		{
			shown.clear();
			startAnswer = "{\"code\":" + code + "}";
			link.login("Kenwood BR", null, saved::set);
			waitFor("OPTIONAL:");
			link.start();
			waitFor("OPTIONAL:Não deu para linkar agora. Tente de novo.");
			assertTrue(code, opened.isEmpty());
		}
		startAnswer = "{\"code\":\"ABCD-EFGH\",\"expiresIn\":{}}";
		link.start();
		waitFor("WAITING:ABCD-EFGH");
	}

	@Test public void aLinkedAccountOnAnotherComputerAsksForALink() throws Exception
	{
		acceptedHash.set(LinkKeys.hash("other computer"));
		link.login("Kenwood BR", "old key", saved::set);
		waitFor("REQUIRED:");
		assertTrue(link.blocks());
		expiresIn = 0;
		link.start();
		link.start(); // a second click must not forget that the server refuses this computer
		waitFor("REQUIRED:O código venceu. Clique para gerar outro.");
		assertTrue(link.blocks());
		link.login("Tammz", "other computer", saved::set);
		waitFor("LINKED:");
		assertFalse(link.blocks());
	}

	@Test public void failuresGoBackToTheButton() throws Exception
	{
		link.login("Kenwood BR", null, saved::set);
		waitFor("OPTIONAL:");
		startCode = 429;
		link.start();
		waitFor("OPTIONAL:Muitas tentativas. Aguarde 10 minutos.");
		startCode = 201;
		expiresIn = 0;
		link.start();
		waitFor("OPTIONAL:O código venceu. Clique para gerar outro.");
		assertNull(saved.get());
	}

	@Test public void aServerWithoutLinksShowsNothing() throws Exception
	{
		statusCode = 404;
		link.login("Kenwood BR", null, saved::set);
		waitFor("HIDDEN:");
		Thread.sleep(100);
		assertFalse(shown.toString(), shown.stream().anyMatch(text -> !text.equals("HIDDEN:")));
	}

	@Test public void theKeyGoesOnlyToTheClanServerAndOnlyForItsAccount() throws Exception
	{
		keys.use("Kenwood BR", "secret");
		get(base.resolve("/one"), "kenwood br");
		get(base.resolve("/two"), "Tammz");
		get(base.resolve("/three"), null);
		get(base.newBuilder().host("localhost").encodedPath("/four").build(), "Kenwood BR");
		assertEquals(java.util.Arrays.asList("/one secret", "/two null", "/three null", "/four null"), received);
		get(base.resolve("/refused"), "Kenwood BR");
		assertEquals(1, refused.get());
	}

	@Test public void keysAreRandomAndHashed()
	{
		assertEquals(64, LinkKeys.newKey().length());
		assertFalse(LinkKeys.newKey().equals(LinkKeys.newKey()));
		assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", LinkKeys.hash("abc"));
	}
}
