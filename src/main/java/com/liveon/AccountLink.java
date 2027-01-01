package com.liveon;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Links this computer to the player's account on the clan website. The plugin creates the key, the player confirms the
 * code on the website while logged in with Discord, and only then is the key kept.
 */
@Slf4j
final class AccountLink
{
	enum State
	{
		/** Nothing to show: logged out, or a server that does not know about links yet. */
		HIDDEN,
		/** The account never linked a computer; everything works by name, as before. */
		OPTIONAL,
		/** The account is linked and this computer is not: the server refuses drops and staff actions from here. */
		REQUIRED,
		/** Waiting for the confirmation on the website. */
		WAITING,
		LINKED
	}

	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
	static final long CHECK_SECONDS = 4;

	private final OkHttpClient http;
	private final Gson gson;
	private final ScheduledExecutorService executor;
	private final Supplier<HttpUrl> server;
	private final LinkKeys keys;
	private final Consumer<String> browser;
	private final BiConsumer<State, String> listener;
	private final long checkMillis;

	private String account = "";
	private State state = State.HIDDEN;
	/** The server refuses this computer until it is linked; stays true while the player confirms the code. */
	private volatile boolean blocked;
	private Consumer<String> saveKey = key -> {};
	/** Changes on every login and every new attempt, so that late answers are ignored. */
	private int generation;

	AccountLink(OkHttpClient http, Gson gson, ScheduledExecutorService executor, Supplier<HttpUrl> server,
		LinkKeys keys, Consumer<String> browser, BiConsumer<State, String> listener, long checkMillis)
	{
		this.http = http;
		this.gson = gson;
		this.executor = executor;
		this.server = server;
		this.keys = keys;
		this.browser = browser;
		this.listener = listener;
		this.checkMillis = checkMillis;
	}

	/** A confirmed member is playing. {@code storedKey} is what an earlier link left for this account. */
	synchronized void login(String player, String storedKey, Consumer<String> save)
	{
		if (state == State.WAITING && player.equalsIgnoreCase(account)) return;
		boolean sameAccount = player.equalsIgnoreCase(account);
		generation++;
		account = player;
		saveKey = save;
		keys.use(player, storedKey);
		if (!sameAccount) show(State.HIDDEN, "");
		refresh();
	}

	/** Drops wait on disk meanwhile, instead of being sent again and again to be refused. */
	boolean blocks()
	{
		return blocked;
	}

	synchronized void logout()
	{
		generation++;
		account = "";
		keys.use("", "");
		show(State.HIDDEN, "");
	}

	/** Asks the server whether this account needs a key and whether ours is good. */
	synchronized void refresh()
	{
		HttpUrl base = server.get();
		if (account.isEmpty() || base == null || state == State.WAITING) return;
		int asked = generation;
		http.newCall(status(base, null)).enqueue(new Answer()
		{
			@Override void done(int code, JsonObject body)
			{
				synchronized (AccountLink.this)
				{
					// A passing failure keeps what is on screen.
					if (asked != generation || state == State.WAITING) return;
					if (code == 404) show(State.HIDDEN, "");
					else if (code == 200) show(!flag(body, "linked") ? State.OPTIONAL
						: flag(body, "thisComputer") ? State.LINKED : State.REQUIRED, "");
				}
			}
		});
	}

	/** The player clicked the button: ask for a code and open the website. Clicking again starts over. */
	synchronized void start()
	{
		HttpUrl base = server.get();
		if (account.isEmpty() || base == null) return;
		int attempt = ++generation;
		State before = state != State.WAITING ? state : blocked ? State.REQUIRED : State.OPTIONAL;
		String key = LinkKeys.newKey();
		JsonObject body = new JsonObject();
		body.addProperty("playerName", account);
		body.addProperty("keyHash", LinkKeys.hash(key));
		show(State.WAITING, "");
		http.newCall(new Request.Builder().url(base.newBuilder().addPathSegments("plugin-link/start").build())
			.header("X-Live-On-Player", account).header("Authorization", "LiveOnPlayer " + account)
			.post(RequestBody.create(JSON, gson.toJson(body))).build()).enqueue(new Answer()
		{
			@Override void done(int code, JsonObject answer)
			{
				synchronized (AccountLink.this)
				{
					if (attempt != generation) return;
					String linkCode = code == 201 && answer != null && answer.has("code") && answer.get("code").isJsonPrimitive()
						? answer.get("code").getAsString() : "";
					// It goes to the panel and to the address of the website: nothing but a code is accepted.
					if (!linkCode.matches("[A-Za-z0-9-]{4,20}"))
					{
						stop(before, code == 429 ? "Muitas tentativas. Aguarde 10 minutos." : "Não deu para linkar agora. Tente de novo.");
						return;
					}
					long seconds = answer.has("expiresIn") && answer.get("expiresIn").toString().matches("\\d{1,6}") ? answer.get("expiresIn").getAsLong() : 600;
					show(State.WAITING, linkCode);
					browser.accept(LiveOnUrls.linkPlugin(linkCode));
					check(attempt, key, before, System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds));
				}
			}
		});
	}

	private void check(int attempt, String key, State before, long deadline)
	{
		if (executor.isShutdown()) return;
		executor.schedule(() ->
		{
			synchronized (this)
			{
				HttpUrl base = server.get();
				if (attempt != generation || base == null) return;
				http.newCall(status(base, key)).enqueue(new Answer()
				{
					@Override void done(int code, JsonObject body)
					{
						synchronized (AccountLink.this)
						{
							if (attempt != generation) return;
							if (code == 200 && flag(body, "thisComputer"))
							{
								generation++;
								keys.use(account, key);
								saveKey.accept(key);
								show(State.LINKED, "");
							}
							else if (System.nanoTime() - deadline > 0) stop(before, "O código venceu. Clique para gerar outro.");
							else check(attempt, key, before, deadline);
						}
					}
				});
			}
		}, checkMillis, TimeUnit.MILLISECONDS);
	}

	private void stop(State before, String reason)
	{
		generation++;
		show(before == State.HIDDEN ? State.OPTIONAL : before, reason);
	}

	private Request status(HttpUrl base, String key)
	{
		Request.Builder request = new Request.Builder().url(base.newBuilder().addPathSegments("plugin-link/status").build())
			.header("X-Live-On-Player", account).header("Authorization", "LiveOnPlayer " + account)
			.cacheControl(new okhttp3.CacheControl.Builder().noCache().noStore().build()).get();
		if (key != null) request.header(LinkKeys.HEADER, key);
		return request.build();
	}

	private void show(State next, String detail)
	{
		state = next;
		if (next != State.WAITING) blocked = next == State.REQUIRED;
		listener.accept(next, detail);
	}

	private static boolean flag(JsonObject body, String name)
	{
		return body != null && body.has(name) && "true".equals(body.get(name).toString());
	}

	private abstract class Answer implements Callback
	{
		/** {@code code} is 0 when there was no usable answer. */
		abstract void done(int code, JsonObject body);

		@Override public void onFailure(Call call, IOException exception)
		{
			log.debug("Account link request failed", exception);
			done(0, null);
		}

		@Override public void onResponse(Call call, Response response)
		{
			JsonObject body = null;
			int code = response.code();
			try (Response ignored = response)
			{
				if (response.body() != null) body = gson.fromJson(response.body().string(), JsonObject.class);
			}
			catch (IOException | RuntimeException exception)
			{
				log.debug("Unexpected account link answer (HTTP {})", code, exception);
				if (code < 400) code = 0;
			}
			done(code, body);
		}
	}
}
