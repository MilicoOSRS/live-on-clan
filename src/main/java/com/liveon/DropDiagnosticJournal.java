package com.liveon;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.Executor;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/** Small local delivery timeline. Never writes payloads, tokens, names or screenshots. */
@Slf4j
final class DropDiagnosticJournal
{
	private static final long MAX_BYTES = 256 * 1024;
	private final Filepath directory;
	private final Executor executor;

	/** Without a directory nothing is written. */
	DropDiagnosticJournal(Filepath directory, Executor executor)
	{
		this.directory = directory;
		this.executor = executor;
	}

	void record(String eventId, String stage, String detail)
	{
		if (directory == null || eventId == null || !eventId.matches("[0-9a-fA-F-]{36}")) return;
		String line = Instant.now() + " " + eventId + " " + stage + " " + detail + System.lineSeparator();
		try
		{
			executor.execute(() -> {
				try
				{
					directory.createDirectories();
					Filepath file = directory.joinSegment("drop-diagnostics.log");
					if (file.exists() && file.size() > MAX_BYTES)
					{
						Filepath old = directory.joinSegment("drop-diagnostics.log.old");
						old.deleteIfExists();
						file.moveTo(old);
					}
					String earlier = "";
					if (file.exists())
						try (InputStream input = file.openInputStream()) { earlier = new String(input.readAllBytes(), StandardCharsets.UTF_8); }
					file.write((earlier + line).getBytes(StandardCharsets.UTF_8));
				}
				catch (IOException exception)
				{
					log.debug("Unable to write drop diagnostic journal", exception);
				}
			});
		}
		catch (java.util.concurrent.RejectedExecutionException ignored)
		{
			// Shutdown can race with a final event.
		}
	}
}
