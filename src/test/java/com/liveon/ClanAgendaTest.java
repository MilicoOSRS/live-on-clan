package com.liveon;

import com.google.gson.Gson;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class ClanAgendaTest
{
	private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
	private static final long NOW = at("2026-12-23T19:35");

	private static long at(String text) { return LocalDateTime.parse(text).atZone(ZONE).toEpochSecond(); }

	private static ClanAgenda.Event event(long id, String start, int hours)
	{
		ClanAgenda.Event event = new ClanAgenda.Event();
		event.id = id;
		event.name = "Massa de Nex";
		event.startsAt = at(start);
		event.endsAt = event.startsAt + hours * 3600L;
		return event;
	}

	private static String texts(ClanAgenda.Event event, long now)
	{
		return ClanAgenda.when(event, now, ZONE) + " | " + ClanAgenda.countdown(event, now, ZONE);
	}

	@Test
	public void saysWhenItStartsInTheTimeOfThePlayer()
	{
		ClanAgenda.Event today = event(1, "2026-12-23T21:00", 2);
		today.world = 416;
		assertEquals("Hoje, 21:00 · Mundo 416 | Começa em 1h 25min", texts(today, NOW));
		assertEquals("Hoje, 21:00 · Mundo 416 | Começa em 1 min", texts(today, today.startsAt - 1));
		assertEquals("Começa em 2h", ClanAgenda.countdown(today, today.startsAt - 7200, ZONE));
		assertEquals("Termina em 2h", ClanAgenda.countdown(today, today.startsAt, ZONE));
		assertEquals("Amanhã, 19:00 | Começa em 23h 25min", texts(event(1, "2026-12-24T19:00", 1), NOW));
		assertEquals("Amanhã, 21:00 | Falta 1 dia", texts(event(1, "2026-12-24T21:00", 1), NOW));
		assertEquals("Sáb, 02/01, 12:00 | Faltam 10 dias", texts(event(1, "2027-01-02T12:00", 1), NOW));
		assertEquals("Termina em 3 dias", ClanAgenda.countdown(event(1, "2026-12-23T19:00", 72), NOW, ZONE));
		assertEquals("Qua, 23/12, 23:30", ClanAgenda.when(event(1, "2026-12-23T23:30", 1), at("2026-12-20T10:00"), ZONE));
		assertEquals("Qui, 24/12, 02:30", ClanAgenda.when(event(1, "2026-12-23T23:30", 1), at("2026-12-20T10:00"), ZoneId.of("UTC")));
	}

	@Test
	public void leavesWhenItEnds()
	{
		ClanAgenda agenda = new ClanAgenda();
		ClanAgenda.Event event = event(1, "2026-12-23T19:00", 1);
		agenda.update(Arrays.asList(event, null, new ClanAgenda.Event()));
		assertEquals(1, agenda.visible(NOW).size());
		assertTrue(event.running(NOW));
		assertEquals(0, agenda.visible(event.endsAt).size());
		agenda.update(null);
		assertEquals(0, agenda.visible(NOW).size());
	}

	@Test
	public void remindsOnceAndOnlyWhoAsked()
	{
		ClanAgenda agenda = new ClanAgenda();
		ClanAgenda.Event nex = event(7, "2026-12-23T21:00", 2);
		nex.world = 416;
		agenda.update(Arrays.asList(nex, event(8, "2026-12-23T21:00", 2)));
		assertEquals("7", agenda.toggleReminder(7));
		assertEquals(Collections.emptyList(), agenda.dueReminders(nex.startsAt - 901, ZONE));
		assertEquals(Collections.singletonList("Massa de Nex começa em 15 min (21:00), mundo 416"),
			agenda.dueReminders(nex.startsAt - 900, ZONE));
		assertEquals(Collections.emptyList(), agenda.dueReminders(nex.startsAt - 890, ZONE));
		// The next week of the same event is another date.
		nex.startsAt += 7 * 86400;
		nex.endsAt += 7 * 86400;
		assertEquals(1, agenda.dueReminders(nex.startsAt - 60, ZONE).size());
		assertEquals("", agenda.toggleReminder(7));
	}

	@Test
	public void remindersSurviveARestart()
	{
		ClanAgenda agenda = new ClanAgenda();
		agenda.loadReminders("7,x,,9");
		assertTrue(agenda.hasReminder(7) && agenda.hasReminder(9));
		assertEquals("7,9,3", agenda.toggleReminder(3));
		agenda.loadReminders(null);
		assertFalse(agenda.hasReminder(7));
		for (int id = 1; id <= 60; id++) agenda.toggleReminder(id);
		assertFalse(agenda.hasReminder(10));
		assertTrue(agenda.hasReminder(60));
	}

	@Test
	public void readsTheServerAnswer()
	{
		ClanAgenda.Payload payload = new Gson().fromJson("{\"events\": [{\"id\": 1, \"startsAt\": 10, \"endsAt\": 20, \"world\": 416,"
			+ " \"weekly\": true, \"name\": \"Nex\", \"details\": \"\", \"url\": \"\"}]}", ClanAgenda.Payload.class);
		assertEquals("Nex", payload.events.get(0).name);
		assertEquals(20, payload.events.get(0).endsAt);
		assertTrue(payload.events.get(0).weekly);
	}
}
