package com.liveon;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.Experience;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.*;

public class SessionSummaryTest
{
	private long now = 1_000_000;

	private void play(SessionSummary session, String player, int minutes, long xp, int level)
	{
		for (int tick = 0; tick < minutes * 100; tick++)
		{
			now += 600;
			session.tick(player, now, xp, skills(xp, level));
		}
	}

	private static int[] skills(long xp, int other)
	{
		int[] skills = new int[Skill.values().length];
		skills[Skill.ATTACK.ordinal()] = (int) xp;
		skills[Skill.DEFENCE.ordinal()] = other;
		// Some versions of the game API list the total as one more skill.
		for (Skill skill : Skill.values()) if ("Overall".equals(skill.getName())) skills[skill.ordinal()] = (int) xp;
		return skills;
	}

	private static List<String> bosses(SessionSummary.Snapshot session)
	{
		return session.bosses.stream().map(boss -> boss.boss + " " + boss.count).collect(Collectors.toList());
	}

	private static List<String> drops(SessionSummary.Snapshot session)
	{
		return session.drops.stream().map(drop -> drop.name + " (" + SessionSummary.amount(drop.value) + ")").collect(Collectors.toList());
	}

	@Test
	public void countsWhatHappenedSinceTheLogin()
	{
		SessionSummary session = new SessionSummary();
		session.login();
		// Stats still arriving: a small number here must not become a huge gain.
		session.tick("milico", now, 5_000, skills(5_000, 40));
		session.tick("milico", now += 600, 5_000, skills(5_000, 40));
		play(session, "milico", 100, 200_000_000, 2000);
		play(session, "milico", 60, 200_412_000, 2001);
		for (int count = 101; count <= 138; count++) session.kill("Vorkath", count);
		session.kill("Vorkath", 138);
		session.kill("Zulrah", 5);
		session.drop("Draconic visage", 1, 2_800_000, () -> null);
		session.drop("Dragon bones", 2, 4_000, () -> null);
		session.personalBest("Vorkath", 65.4);
		session.personalBest("Vorkath", 58);
		SessionSummary.Snapshot result = session.snapshot(null);
		assertEquals("2h 40min", result.time);
		assertEquals("412K", result.xp);
		assertEquals(2, result.skills.size());
		assertEquals("Attack", result.skills.get(0).skill);
		assertEquals(412_000, result.skills.get(0).xp);
		assertEquals("Defence", result.skills.get(1).skill);
		assertEquals(1, result.skills.get(1).xp);
		assertEquals("2.8M", result.dropValue);
		assertEquals(Arrays.asList("Vorkath 38", "Zulrah 1"), bosses(result));
		assertEquals("39", result.kills);
		assertNull(result.ehb);
		assertEquals("1.14", session.snapshot(EhbRatesTest.rates()).ehb);
		assertEquals("Vorkath 0:58", result.pbs.get(0).boss + " " + result.pbs.get(0).time);
		assertEquals(Collections.singletonList("Draconic visage (2.8M)"), drops(result));
	}

	@Test
	public void aShortPauseContinuesAndALongOneStartsAgain()
	{
		SessionSummary session = new SessionSummary();
		play(session, "milico", 30, 1_000, 100);
		session.kill("Zulrah", 1);
		now += 5 * 60_000;
		session.login();
		play(session, "milico", 30, 2_000, 100);
		// The pause itself is not played time, and the first tick only starts the clock.
		assertEquals("59 min", session.snapshot(null).time);
		assertEquals("1K", session.snapshot(null).xp);
		assertEquals(1, session.snapshot(null).bosses.size());
		now += 11 * 60_000;
		session.login();
		play(session, "milico", 5, 2_000, 100);
		assertEquals("0", session.snapshot(null).xp);
		assertEquals(0, session.snapshot(null).bosses.size());
	}

	@Test
	public void anotherAccountStartsAgainAndNothingIsShownForAQuickVisit()
	{
		SessionSummary session = new SessionSummary();
		assertNull(session.snapshot(null));
		play(session, "milico", 30, 1_000, 100);
		session.petDetails("Sraracha", null);
		assertNull("only after a pet", session.snapshot(null).petName);
		session.pet();
		session.petDetails(" Sraracha ", null);
		assertEquals("Sraracha", session.snapshot(null).petName);
		play(session, "outro", 2, 900, 50);
		assertNull(session.snapshot(null).petName);
		assertEquals("0", session.snapshot(null).xp);
		assertFalse(session.snapshot(null).pet);
		session.clear();
		session.tick("outro", now, 1, skills(1, 1));
		assertNull(session.snapshot(null));
	}

	@Test
	public void keepsTheBestAndCountsTheSameLootOnce()
	{
		SessionSummary session = new SessionSummary();
		play(session, "milico", 2, 1_000, 100);
		assertTrue(session.newLoot("a"));
		assertFalse(session.newLoot("a"));
		for (int value = 1; value <= 5; value++) session.drop("Item " + value, value == 5 ? 1500 : 1, value * 1_000_000L, () -> null);
		for (int boss = 1; boss <= 7; boss++) session.kill("Boss " + boss, boss);
		SessionSummary.Snapshot result = session.snapshot(null);
		assertEquals(Arrays.asList("1.500x Item 5 (5M)", "Item 4 (4M)"), drops(result));
		assertEquals(5, result.bosses.size());
		assertEquals(2, result.otherBosses);
	}

	@Test
	public void showsTheBestSkillsAndEveryNewLevel()
	{
		SessionSummary session = new SessionSummary();
		int[] skills = new int[Skill.values().length];
		for (int index = 0; index < skills.length; index++) skills[index] = Experience.getXpForLevel(80);
		skills[Skill.SLAYER.ordinal()] = 20_000_000;
		for (int tick = 0; tick < 10; tick++) session.tick("milico", now += 10_000, 1_000, skills);
		skills[Skill.SLAYER.ordinal()] += 9_000_000;
		skills[Skill.RANGED.ordinal()] += 5_000;
		skills[Skill.MAGIC.ordinal()] += 4_000;
		skills[Skill.ATTACK.ordinal()] += 3_000;
		skills[Skill.COOKING.ordinal()] = Experience.getXpForLevel(80) + 2;
		int[] cooking = skills.clone();
		session.tick("milico", now += 10_000, 1_000, cooking);
		assertEquals("Slayer Ranged Magic", session.snapshot(null).skills.stream().map(gain -> gain.skill).collect(Collectors.joining(" ")));
		cooking[Skill.PRAYER.ordinal()]--;
		cooking[Skill.PRAYER.ordinal()] = Experience.getXpForLevel(81);
		cooking[Skill.RANGED.ordinal()] = Experience.getXpForLevel(82);
		cooking[Skill.MAGIC.ordinal()] = Experience.getXpForLevel(83);
		cooking[Skill.ATTACK.ordinal()] = Experience.getXpForLevel(84);
		session.tick("milico", now += 10_000, 1_000, cooking);
		List<SessionSummary.SkillGain> gains = session.snapshot(null).skills;
		assertEquals("Slayer Attack Magic Ranged Prayer", gains.stream().map(gain -> gain.skill).collect(Collectors.joining(" ")));
		assertEquals(80, gains.get(1).levelBefore);
		assertEquals(84, gains.get(1).level);
	}

	@Test
	public void saysWhenThePictureChanged()
	{
		SessionSummary session = new SessionSummary();
		for (int tick = 0; tick < 13; tick++) session.tick("milico", now += 10_000, 1_000, skills(1_000, 1));
		SessionSummary.Snapshot before = session.snapshot(null);
		assertTrue(before.sameAs(session.snapshot(null)));
		assertFalse(session.takeNews());
		session.kill("Vorkath", 3);
		assertTrue(session.takeNews());
		assertFalse(session.takeNews());
		session.kill("Vorkath", 3);
		assertFalse("the same kill twice", session.takeNews());
		assertFalse(before.sameAs(session.snapshot(null)));
	}

	@Test
	public void listsEachNewCollectionLogItemOnce()
	{
		SessionSummary session = new SessionSummary();
		play(session, "milico", 30, 1_000, 100);
		assertEquals(0, session.snapshot(null).logTotal);
		session.logChat("New item added to your collection log: Sraracha");
		session.logPopup("Collection Log", "New item:  Sraracha");
		session.logPopup("Combat Task Completed!", "New item: other");
		session.logChat("Milico: New item added to your collection log: fake");
		assertEquals(java.util.Collections.singletonList("Sraracha"), session.snapshot(null).logItems);
		for (int item = 1; item <= 6; item++) session.logPopup("Collection Log", "New item: Item " + item);
		assertEquals(7, session.snapshot(null).logTotal);
		assertEquals("Item 6", session.snapshot(null).logItems.get(0));
		assertEquals(5, session.snapshot(null).logItems.size());
	}

	@Test
	public void writesNumbersAndTimes()
	{
		assertEquals("999", SessionSummary.amount(999));
		assertEquals("1K", SessionSummary.amount(1_000));
		assertEquals("1M", SessionSummary.amount(999_999));
		assertEquals("18.6M", SessionSummary.amount(18_600_000));
		assertEquals("2.1B", SessionSummary.amount(2_147_483_647L));
		assertEquals("0", SessionSummary.hours(0));
		assertEquals("12.3", SessionSummary.hours(12.34));
		assertEquals("1:05.40", SessionSummary.time(65.4));
		assertEquals("1:02:03", SessionSummary.time(3723));
	}
}
