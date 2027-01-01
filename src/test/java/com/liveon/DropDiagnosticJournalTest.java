package com.liveon;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import static org.junit.Assert.*;

public class DropDiagnosticJournalTest
{
	@Test
	public void writesCorrelatedStagesWithoutAcceptingArbitraryIdentifiers() throws Exception
	{
		Path directory = Files.createTempDirectory("live-on-drop-diagnostics");
		Path file = directory.resolve("drop-diagnostics.log");
		DropDiagnosticJournal journal = new DropDiagnosticJournal(net.runelite.client.util.Filepath.Unchecked.getRooted(directory), Runnable::run);
		String eventId = "c3a471a5-c8ce-4695-bc5d-fcc7c525ef53";
		journal.record(eventId, "DETECTED", "items=1");
		journal.record("user-supplied-text", "DETECTED", "ignored");
		String timeline = Files.readString(file);
		assertTrue(timeline.contains(eventId + " DETECTED items=1"));
		assertFalse(timeline.contains("user-supplied-text"));
	}

	@Test
	public void aBigJournalIsSetAsideAndNothingIsLostBetweenLines() throws Exception
	{
		Path directory = Files.createTempDirectory("live-on-drop-diagnostics");
		Path file = directory.resolve("drop-diagnostics.log");
		DropDiagnosticJournal journal = new DropDiagnosticJournal(net.runelite.client.util.Filepath.Unchecked.getRooted(directory), Runnable::run);
		String eventId = "c3a471a5-c8ce-4695-bc5d-fcc7c525ef53";
		journal.record(eventId, "FIRST", "coração");
		journal.record(eventId, "SECOND", "");
		assertEquals(2, Files.readAllLines(file).size());
		assertTrue(Files.readString(file).contains("coração"));
		for (int turn = 0; turn < 2; turn++)
		{
			Files.write(file, new byte[300 * 1024]);
			journal.record(eventId, "AFTER", "");
			assertEquals(1, Files.readAllLines(file).size());
			assertEquals(300 * 1024, Files.size(directory.resolve("drop-diagnostics.log.old")));
		}
		new DropDiagnosticJournal(null, Runnable::run).record(eventId, "NOWHERE", "");
	}
}
