package com.liveon;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.function.Supplier;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Proves to the clan server that this computer belongs to the account, once the player linked it on the website.
 * Works as a network interceptor so that every request made in the account's name carries the key, including the drops
 * waiting on disk, and so that a redirect to another host never receives it.
 */
final class LinkKeys implements Interceptor
{
	static final String HEADER = "X-Live-On-Key";
	private static final long MAX_ERROR_BYTES = 1024;

	private final Supplier<HttpUrl> server;
	private final Runnable onRefused;
	private volatile String account = "";
	private volatile String key = "";

	LinkKeys(Supplier<HttpUrl> server, Runnable onRefused)
	{
		this.server = server;
		this.onRefused = onRefused;
	}

	/** The key applies to one account only: another character on the same client must not send it. */
	void use(String accountName, String accountKey)
	{
		key = "";
		account = accountName == null ? "" : accountName;
		key = accountKey == null ? "" : accountKey;
	}

	@Override public Response intercept(Chain chain) throws IOException
	{
		Request request = chain.request();
		String player = request.header("X-Live-On-Player");
		if (player == null || !sameServer(request.url(), server.get()))
			return chain.proceed(request.header(HEADER) == null ? request : request.newBuilder().removeHeader(HEADER).build());
		String current = key;
		if (request.header(HEADER) == null && !current.isEmpty() && player.equalsIgnoreCase(account))
			request = request.newBuilder().header(HEADER, current).build();
		Response response = chain.proceed(request);
		if (response.code() == 401 && response.peekBody(MAX_ERROR_BYTES).string().contains("\"link_required\""))
			onRefused.run();
		return response;
	}

	private static boolean sameServer(HttpUrl url, HttpUrl base)
	{
		return base != null && url.scheme().equals(base.scheme()) && url.host().equals(base.host())
			&& url.port() == base.port();
	}

	static String newKey()
	{
		byte[] bytes = new byte[32];
		new SecureRandom().nextBytes(bytes);
		return hex(bytes);
	}

	/** Only this leaves the computer before the link is confirmed; the server never stores the key itself. */
	static String hash(String key)
	{
		try
		{
			return hex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception)
		{
			throw new IllegalStateException(exception);
		}
	}

	private static String hex(byte[] bytes)
	{
		StringBuilder text = new StringBuilder(bytes.length * 2);
		for (byte value : bytes) text.append(String.format("%02x", value));
		return text.toString();
	}
}
