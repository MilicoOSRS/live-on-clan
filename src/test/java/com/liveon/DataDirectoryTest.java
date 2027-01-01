package com.liveon;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import net.runelite.client.RuneLite;
import net.runelite.client.util.Filepath;
import okhttp3.Request;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class DataDirectoryTest
{
	@Rule public TemporaryFolder temporary = new TemporaryFolder();

	/** Drops that wait to be sent and the ranking positions come along to the folder RuneLite gives to each plugin. */
	@Test public void theOldFolderMovesToTheNewOne() throws Exception
	{
		Path runeLite = RuneLite.RUNELITE_DIR.toPath();
		for (String home : new String[]{System.getenv("USERPROFILE"), System.getenv("HOME")})
			Assume.assumeTrue("never in the real folder", home == null || !runeLite.equals(Paths.get(home, ".runelite")));
		Path old = runeLite.resolve("live-on-clan");
		Path moved = runeLite.resolve("plugin-data").resolve("live-on-clan");
		Assume.assumeFalse(Files.exists(moved));
		Files.createDirectories(old.resolve("pending-drops"));
		Files.writeString(old.resolve("pending-drops").resolve("one.json"), "{}");
		Files.writeString(old.resolve("mvp-positions.properties"), "a=1");
		try
		{
			for (int start = 0; start < 2; start++)
			{
				Filepath directory = new ClanMessagesPlugin().dataDirectory();
				assertNotNull(directory);
				assertEquals(moved.toAbsolutePath().normalize(), Filepath.Unchecked.getPath(directory));
				assertFalse(Files.exists(old));
				assertEquals("{}", Files.readString(moved.resolve("pending-drops").resolve("one.json")));
				assertEquals("a=1", Files.readString(moved.resolve("mvp-positions.properties")));
			}
		}
		finally
		{
			Filepath.Unchecked.getRooted(moved).deleteRecursively();
		}
	}

	@Test public void theRankingRemembersPositionsAfterARestart() throws Exception
	{
		Filepath directory = Filepath.Unchecked.getRooted(temporary.getRoot().toPath().resolve("data"));
		int[] positions = {5, 2, 2, 7};
		int[] changes = {0, 3, 3, -5};
		for (int start = 0; start < positions.length; start++)
		{
			MvpDropEntry entry = new com.google.gson.Gson().fromJson("{\"player_name\":\"Milico\",\"total_value\":1000000,\"position\":"
				+ positions[start] + "}", MvpDropEntry.class);
			MvpPanel[] panel = new MvpPanel[1];
			javax.swing.SwingUtilities.invokeAndWait(() -> panel[0] = new MvpPanel());
			panel[0].setDataDirectory(directory);
			panel[0].updateDropRanking(Collections.singletonList(entry), null);
			assertEquals(changes[start], entry.getPositionChange());
			assertTrue(directory.joinSegment("mvp-positions.properties").isFile());
			assertFalse(directory.joinSegment("mvp-positions.properties.tmp").exists());
		}
	}

	@Test public void everyRequestSaysWhichPluginIsAsking()
	{
		Request request = new Request.Builder().url("https://example.invalid/").header("User-Agent", "RuneLite/1.13.10").build();
		assertEquals("RuneLite/1.13.10 Live-On-RuneLite-Plugin (+https://github.com/MilicoOSRS/live-on-clan)",
			ClanMessagesPlugin.identified(request).header("User-Agent"));
	}
}
