package com.liveon;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Timeout;

/**
 * Sends the periodic reads of one poll as a single request. Each caller keeps its own request and callback: inside
 * {@link #batch} the GETs are held back, sent together to /sync and answered one by one as if they had travelled alone.
 * What did not change since the last poll comes back without a body.
 */
@Slf4j
final class SyncClient
{
	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
	private static final long UNSUPPORTED_NANOS = TimeUnit.MINUTES.toNanos(30);
	private static final int MAX_REMEMBERED = 40;

	private final OkHttpClient http;
	private final Gson gson;
	private final ThreadLocal<List<Part>> collecting = new ThreadLocal<>();
	private final Map<String, Known> known = new LinkedHashMap<String, Known>(16, 0.75f, true)
	{
		@Override protected boolean removeEldestEntry(Map.Entry<String, Known> eldest) { return size() > MAX_REMEMBERED; }
	};
	private volatile boolean unsupported;
	private volatile long unsupportedSince;

	SyncClient(OkHttpClient http, Gson gson)
	{
		this.http = http;
		this.gson = gson;
	}

	/** A normal call, except for reads made while a batch is being put together on this thread. */
	Call newCall(Request request)
	{
		List<Part> parts = collecting.get();
		return parts != null && "GET".equals(request.method()) ? new Part(request, parts) : http.newCall(request);
	}

	void batch(HttpUrl base, Runnable polls)
	{
		List<Part> parts = new ArrayList<>();
		collecting.set(parts);
		try
		{
			polls.run();
		}
		finally
		{
			collecting.remove();
			send(base, parts);
		}
	}

	private void send(HttpUrl base, List<Part> parts)
	{
		if (parts.isEmpty()) return;
		Request first = parts.get(0).request;
		JsonArray list = new JsonArray();
		for (Part part : parts)
		{
			String url = part.request.url().toString();
			if (!url.startsWith(base.toString()) || !sameAccount(first, part.request))
			{
				sendApart(parts);
				return;
			}
			part.path = url.substring(base.toString().length());
			part.known = remembered(part);
			JsonObject entry = new JsonObject();
			entry.addProperty("path", part.path);
			if (part.known != null) entry.addProperty("etag", part.known.etag);
			list.add(entry);
		}
		if (parts.size() == 1 || (unsupported && System.nanoTime() - unsupportedSince < UNSUPPORTED_NANOS))
		{
			sendApart(parts);
			return;
		}
		JsonObject body = new JsonObject();
		body.add("parts", list);
		Request request = first.newBuilder().url(base.newBuilder().addPathSegment("sync").build())
			.post(RequestBody.create(JSON, gson.toJson(body))).build();
		http.newCall(request).enqueue(new Callback()
		{
			@Override public void onFailure(Call call, IOException exception)
			{
				for (Part part : parts) part.fail(exception);
			}

			@Override public void onResponse(Call call, Response response)
			{
				String text;
				try (Response ignored = response)
				{
					text = response.body() == null ? "" : response.body().string();
				}
				catch (IOException exception)
				{
					for (Part part : parts) part.fail(exception);
					return;
				}
				if (response.code() == 404 || response.code() == 405)
				{
					// The server does not have /sync yet: go back to one request per read for a while.
					unsupportedSince = System.nanoTime();
					unsupported = true;
					sendApart(parts);
				}
				else if (response.isSuccessful())
				{
					unsupported = false;
					answer(parts, text);
				}
				else for (Part part : parts) part.answer(response.code(), null, text);
			}
		});
	}

	private void answer(List<Part> parts, String text)
	{
		JsonArray answers = null;
		try
		{
			JsonObject payload = gson.fromJson(text, JsonObject.class);
			if (payload != null) answers = payload.getAsJsonArray("parts");
		}
		catch (RuntimeException exception)
		{
			log.debug("Unexpected sync answer", exception);
		}
		for (int index = 0; index < parts.size(); index++)
		{
			Part part = parts.get(index);
			Known fresh = null;
			int status = 0;
			try
			{
				JsonObject entry = answers == null ? null : answers.get(index).getAsJsonObject();
				if (entry != null && part.path.equals(entry.get("path").getAsString()))
				{
					status = entry.get("status").getAsInt();
					fresh = status == 304 ? part.known : new Known(entry);
				}
			}
			catch (RuntimeException exception)
			{
				log.debug("Unexpected sync answer for {}", part.path, exception);
				fresh = null;
			}
			if (fresh == null)
			{
				part.fail(new IOException("Missing sync answer"));
				continue;
			}
			if (status == 200) remember(part, fresh);
			part.answer(status == 304 ? 200 : status, fresh.headers, fresh.body);
		}
	}

	private void sendApart(List<Part> parts)
	{
		for (Part part : parts)
		{
			if (part.canceled) part.fail(new IOException("Canceled"));
			else http.newCall(part.request).enqueue(part.callback);
		}
	}

	private static boolean sameAccount(Request first, Request second)
	{
		return java.util.Objects.equals(first.header("X-Live-On-Player"), second.header("X-Live-On-Player"))
			&& java.util.Objects.equals(first.header("Authorization"), second.header("Authorization"));
	}

	private static String key(Part part)
	{
		return part.request.header("X-Live-On-Player") + '\n' + part.request.url();
	}

	private Known remembered(Part part)
	{
		synchronized (known) { return known.get(key(part)); }
	}

	private void remember(Part part, Known answer)
	{
		if (answer.etag.isEmpty()) return;
		synchronized (known) { known.put(key(part), answer); }
	}

	private static final class Known
	{
		private final String etag;
		private final JsonObject headers;
		private final String body;

		private Known(JsonObject entry)
		{
			etag = entry.has("etag") ? entry.get("etag").getAsString() : "";
			headers = entry.has("headers") ? entry.getAsJsonObject("headers") : new JsonObject();
			body = entry.get("body").toString();
		}
	}

	/** One held-back read. Only what the callers use is supported: enqueue and cancel. */
	private static final class Part implements Call
	{
		private final Request request;
		private final List<Part> batch;
		private Callback callback;
		private String path;
		private Known known;
		private volatile boolean canceled;

		private Part(Request request, List<Part> batch)
		{
			this.request = request;
			this.batch = batch;
		}

		@Override public void enqueue(Callback responseCallback)
		{
			if (callback != null) throw new IllegalStateException("Already Executed");
			callback = responseCallback;
			batch.add(this);
		}

		private void fail(IOException exception)
		{
			try { callback.onFailure(this, exception); }
			catch (RuntimeException failure) { log.warn("Poll callback failed for {}", request.url().encodedPath(), failure); }
		}

		private void answer(int status, JsonObject headers, String body)
		{
			if (canceled)
			{
				fail(new IOException("Canceled"));
				return;
			}
			try
			{
				Response.Builder response = new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
					.code(status).message("sync").body(ResponseBody.create(JSON, body));
				if (headers != null)
				{
					for (Map.Entry<String, JsonElement> header : headers.entrySet())
						if (!header.getValue().isJsonNull()) response.header(header.getKey(), header.getValue().getAsString());
				}
				callback.onResponse(this, response.build());
			}
			catch (IOException | RuntimeException failure)
			{
				// One unreadable answer must not stop the others.
				log.warn("Poll callback failed for {}", request.url().encodedPath(), failure);
			}
		}

		@Override public Request request() { return request; }
		@Override public Response execute() { throw new UnsupportedOperationException(); }
		@Override public void cancel() { canceled = true; }
		@Override public boolean isExecuted() { return callback != null; }
		@Override public boolean isCanceled() { return canceled; }
		@Override public Timeout timeout() { return Timeout.NONE; }
		@Override public Call clone() { return new Part(request, batch); }
	}
}
