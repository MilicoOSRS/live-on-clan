package com.liveon;

/** When to ask Wise Old Man for the EHB the clan server did not send: retried alone until it answers. */
final class EhbLookup
{
	private static final long REFRESH_MILLIS = 10 * 60 * 1000L;
	private static final long FIRST_RETRY_MILLIS = 10 * 1000L;
	private static final long LAST_RETRY_MILLIS = 5 * 60 * 1000L;

	private String accountKey = "";
	private boolean running;
	private long nextAt;
	private int failures;

	/** True when the caller must ask now. */
	synchronized boolean begin(String account, long now)
	{
		if (!account.equals(accountKey))
		{
			accountKey = account;
			running = false;
			nextAt = 0;
			failures = 0;
		}
		if (running || now < nextAt) return false;
		running = true;
		return true;
	}

	synchronized void finished(String account, boolean found, long now)
	{
		if (!account.equals(accountKey)) return;
		running = false;
		nextAt = now + (found ? REFRESH_MILLIS : Math.min(LAST_RETRY_MILLIS, FIRST_RETRY_MILLIS << failures));
		failures = found ? 0 : Math.min(failures + 1, 5);
	}

	/** Only after a failed attempt of this account: the first one follows the answer of the clan server. */
	synchronized boolean retryDue(String account, long now)
	{
		return account.equals(accountKey) && !running && failures > 0 && now >= nextAt;
	}
}
