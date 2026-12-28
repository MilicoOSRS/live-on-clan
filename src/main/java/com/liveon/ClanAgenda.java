package com.liveon;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The clan events registered on the website: what the panel says about each one and when to remind the player. */
final class ClanAgenda
{
	static final long REMINDER_SECONDS = 15 * 60;
	private static final String[] WEEKDAYS = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");

	/** Answer of the clan server. Times are epoch seconds. */
	static final class Payload
	{
		List<Event> events;
	}

	static final class Event
	{
		long id;
		String name;
		long startsAt;
		long endsAt;
		int world;
		String details;
		String url;
		boolean weekly;

		boolean running(long now) { return startsAt <= now && now < endsAt; }
	}

	private volatile List<Event> events = Collections.emptyList();
	private final Set<Long> reminders = new LinkedHashSet<>();
	private final Set<String> reminded = new HashSet<>();

	void update(Collection<Event> received)
	{
		List<Event> usable = new ArrayList<>();
		if (received != null)
			for (Event event : received)
				if (event != null && event.name != null && !event.name.trim().isEmpty() && event.startsAt < event.endsAt)
					usable.add(event);
		events = Collections.unmodifiableList(usable);
	}

	/** Without the ones that ended since the last answer. */
	List<Event> visible(long now)
	{
		List<Event> visible = new ArrayList<>();
		for (Event event : events) if (now < event.endsAt) visible.add(event);
		return visible;
	}

	synchronized void loadReminders(String saved)
	{
		reminders.clear();
		if (saved == null) return;
		for (String id : saved.split(",")) if (id.matches("\\d{1,18}")) reminders.add(Long.parseLong(id));
	}

	synchronized boolean hasReminder(long id)
	{
		return reminders.contains(id);
	}

	/** Turns the reminder on or off and returns the text to save. Only the newest 50 are kept. */
	synchronized String toggleReminder(long id)
	{
		if (!reminders.remove(id)) reminders.add(id);
		while (reminders.size() > 50) reminders.remove(reminders.iterator().next());
		StringBuilder saved = new StringBuilder();
		for (long value : reminders) saved.append(saved.length() == 0 ? "" : ",").append(value);
		return saved.toString();
	}

	/** The reminders to show now, each one only once per date. A weekly event reminds every week. */
	synchronized List<String> dueReminders(long now, ZoneId zone)
	{
		List<String> due = new ArrayList<>();
		for (Event event : events)
		{
			long missing = event.startsAt - now;
			if (missing <= 0 || missing > REMINDER_SECONDS || !reminders.contains(event.id)
				|| !reminded.add(event.id + "@" + event.startsAt)) continue;
			due.add(event.name + " começa em " + span(missing) + " (" + TIME.format(at(event.startsAt, zone)) + ")"
				+ (event.world > 0 ? ", mundo " + event.world : ""));
		}
		return due;
	}

	static String when(Event event, long now, ZoneId zone)
	{
		ZonedDateTime start = at(event.startsAt, zone);
		long days = daysUntil(event, now, zone);
		String day = days == 0 ? "Hoje" : days == 1 ? "Amanhã"
			: WEEKDAYS[start.getDayOfWeek().getValue() - 1] + ", " + DAY.format(start);
		return day + ", " + TIME.format(start) + (event.world > 0 ? " · Mundo " + event.world : "");
	}

	static String countdown(Event event, long now, ZoneId zone)
	{
		if (event.running(now)) return "Termina em " + span(event.endsAt - now);
		long missing = event.startsAt - now;
		if (missing < 24 * 60 * 60) return "Começa em " + span(missing);
		long days = daysUntil(event, now, zone);
		return days == 1 ? "Falta 1 dia" : "Faltam " + days + " dias";
	}

	private static long daysUntil(Event event, long now, ZoneId zone)
	{
		return ChronoUnit.DAYS.between(at(now, zone).toLocalDate(), at(event.startsAt, zone).toLocalDate());
	}

	/** Rounded up, so that it never says zero before the time comes. */
	private static String span(long seconds)
	{
		long minutes = Math.max(1, (seconds + 59) / 60);
		if (minutes < 60) return minutes + " min";
		if (minutes < 24 * 60) return minutes / 60 + "h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + "min");
		long days = (minutes + 24 * 60 - 1) / (24 * 60);
		return days == 1 ? "1 dia" : days + " dias";
	}

	private static ZonedDateTime at(long epochSeconds, ZoneId zone)
	{
		return Instant.ofEpochSecond(epochSeconds).atZone(zone);
	}
}
