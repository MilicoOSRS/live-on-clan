package com.liveon;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Experience;
import net.runelite.api.Skill;

/** What the player did since logging in. Stays on this computer: nothing here is ever sent. Client thread only. */
final class SessionSummary
{
	/** Changing worlds or a short disconnection continues the same session. */
	static final long RESUME_MILLIS = 10 * 60_000;
	private static final long LONGEST_TICK_MILLIS = 10_000;
	private static final long SHORTEST_MILLIS = 60_000;
	private static final long HIGHLIGHT_VALUE = 1_000_000;
	private static final int SETTLE_TICKS = 3;
	private static final int HIGHLIGHTS = 2;
	private static final int BOSSES = 5;
	private static final int SKILLS = 3;
	private static final int LOG_ITEMS = 5;
	private static final Pattern LOG_CHAT = Pattern.compile("^New item added to your collection log:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern LOG_POPUP = Pattern.compile("^New item:\\s*(.+)$", Pattern.CASE_INSENSITIVE);

	/** Ready to be drawn, never changes. */
	static final class Snapshot
	{
		String time;
		String xp;
		List<SkillGain> skills = Collections.emptyList();
		String dropValue;
		String kills;
		/** Null while the rates are unknown. */
		String ehb;
		List<Kills> bosses = Collections.emptyList();
		int otherBosses;
		/** Newest first. */
		List<String> logItems = Collections.emptyList();
		int logTotal;
		boolean pet;
		/** Null until the game says which one it was. */
		String petName;
		BufferedImage petIcon;
		List<Record> pbs = Collections.emptyList();
		List<Drop> drops = Collections.emptyList();

		/** True when drawing it would give the same picture. */
		boolean sameAs(Snapshot other)
		{
			return content().equals(other.content());
		}

		private String content()
		{
			StringBuilder text = new StringBuilder();
			for (Object value : new Object[]{time, xp, dropValue, kills, ehb, otherBosses, pet, petName}) text.append(value).append('|');
			for (SkillGain gain : skills)
				text.append(gain.skill).append(amount(gain.xp)).append('>').append(gain.level).append('|');
			for (Kills boss : bosses) text.append(boss.boss).append('=').append(boss.count).append('|');
			for (Record pb : pbs) text.append(pb.boss).append('=').append(pb.time).append('|');
			text.append(logTotal).append(logItems).append('|');
			for (Drop drop : drops) text.append(drop.name).append('=').append(drop.value).append('|');
			return text.toString();
		}
	}

	static final class SkillGain
	{
		final String skill;
		final long xp;
		final int levelBefore;
		final int level;

		SkillGain(String skill, long xp, int levelBefore, int level)
		{
			this.skill = skill;
			this.xp = xp;
			this.levelBefore = levelBefore;
			this.level = level;
		}
	}

	static final class Kills
	{
		final String boss;
		final int count;

		Kills(String boss, int count)
		{
			this.boss = boss;
			this.count = count;
		}
	}

	static final class Record
	{
		final String boss;
		final String time;

		Record(String boss, String time)
		{
			this.boss = boss;
			this.time = time;
		}
	}

	static final class Drop
	{
		final String name;
		final long value;
		final BufferedImage icon;

		Drop(String name, long value, BufferedImage icon)
		{
			this.name = name;
			this.value = value;
			this.icon = icon;
		}
	}

	private String account = "";
	private long lastTick;
	private long played;
	private int settling;
	private long firstXp;
	private long lastXp;
	private int[] firstSkills;
	private int[] lastSkills;
	private long dropValue;
	private boolean pet;
	private String petName;
	private BufferedImage petIcon;
	private boolean news;
	private final Map<String, Integer> kills = new LinkedHashMap<>();
	private final Map<String, Integer> lastCounts = new LinkedHashMap<>();
	private final Map<String, Double> pbs = new LinkedHashMap<>();
	private final List<Drop> drops = new ArrayList<>();
	private final Set<String> countedLoot = new HashSet<>();
	private final Map<String, String> logItems = new LinkedHashMap<>();

	/** The stats may arrive in pieces right after a login. */
	void login()
	{
		settling = SETTLE_TICKS;
	}

	/** The experiences are in the order of {@link Skill}. */
	void tick(String player, long now, long xp, int[] skills)
	{
		if (player == null || player.isEmpty()) return;
		if (!player.equals(account) || now - lastTick > RESUME_MILLIS)
		{
			clear();
			account = player;
			lastTick = now;
			settling = SETTLE_TICKS;
		}
		long elapsed = now - lastTick;
		if (elapsed > 0 && elapsed <= LONGEST_TICK_MILLIS) played += elapsed;
		lastTick = now;
		if (settling > 0)
		{
			settling--;
			return;
		}
		if (xp <= 0) return;
		if (firstXp == 0)
		{
			firstXp = xp;
			firstSkills = skills.clone();
			lastSkills = skills.clone();
		}
		lastXp = Math.max(lastXp, xp);
		for (int index = 0; index < Math.min(lastSkills.length, skills.length); index++)
			if (skills[index] > lastSkills[index]) lastSkills[index] = skills[index];
	}

	void kill(String boss, int count)
	{
		if (boss == null || boss.trim().isEmpty()) return;
		Integer previous = lastCounts.put(boss, count);
		if (previous == null || previous != count)
		{
			kills.merge(boss, 1, Integer::sum);
			news = true;
		}
	}

	/** False when this loot was already counted: the same event can be tried again while the session gets ready. */
	boolean newLoot(String eventId)
	{
		return countedLoot.add(eventId);
	}

	/** The icon is only asked for when the drop is worth showing. */
	void drop(String name, int quantity, long value, Supplier<BufferedImage> icon)
	{
		if (value <= 0) return;
		dropValue += value;
		news = true;
		if (value >= HIGHLIGHT_VALUE)
			drops.add(new Drop((quantity > 1 ? String.format(Locale.ROOT, "%,d", quantity).replace(',', '.') + "x " : "") + name, value, icon.get()));
	}

	void personalBest(String boss, double seconds)
	{
		if (boss == null || boss.trim().isEmpty() || !Double.isFinite(seconds) || seconds <= 0) return;
		pbs.merge(boss.trim(), seconds, Math::min);
		news = true;
	}

	void pet()
	{
		pet = true;
		news = true;
	}

	/** The name comes in another message, a few ticks after the pet. */
	void petDetails(String name, BufferedImage icon)
	{
		if (!pet || name == null || name.trim().isEmpty()) return;
		petName = name.trim();
		petIcon = icon;
		news = true;
	}

	/** The chat message and the pop-up depend on the player's settings; an item enters the log only once. */
	void logChat(String message)
	{
		logItem(LOG_CHAT.matcher(message));
	}

	void logPopup(String title, String text)
	{
		if ("Collection log".equalsIgnoreCase(title.trim())) logItem(LOG_POPUP.matcher(text.trim()));
	}

	private void logItem(Matcher item)
	{
		if (item.find() && logItems.putIfAbsent(item.group(1).trim().toLowerCase(Locale.ROOT), item.group(1).trim()) == null)
			news = true;
	}

	/** True once after a kill, drop, record or pet, which the player expects to see right away. */
	boolean takeNews()
	{
		boolean result = news;
		news = false;
		return result;
	}

	/** Null when there is nothing worth showing. */
	Snapshot snapshot(EhbRates rates)
	{
		if (played < SHORTEST_MILLIS) return null;
		Snapshot result = new Snapshot();
		long minutes = played / 60_000;
		result.time = minutes < 60 ? minutes + " min" : minutes / 60 + "h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + "min");
		result.xp = amount(Math.max(0, lastXp - firstXp));
		result.skills = skillGains();
		result.dropValue = amount(dropValue);
		List<Map.Entry<String, Integer>> sorted = new ArrayList<>(kills.entrySet());
		sorted.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
		List<Kills> bosses = new ArrayList<>();
		int total = 0;
		for (Map.Entry<String, Integer> entry : sorted)
		{
			total += entry.getValue();
			if (bosses.size() < BOSSES) bosses.add(new Kills(entry.getKey(), entry.getValue()));
		}
		result.kills = amount(total);
		result.ehb = rates == null ? null : hours(rates.ehb(kills));
		result.bosses = bosses;
		result.otherBosses = sorted.size() - bosses.size();
		List<String> newest = new ArrayList<>(logItems.values());
		Collections.reverse(newest);
		result.logTotal = newest.size();
		result.logItems = new ArrayList<>(newest.subList(0, Math.min(LOG_ITEMS, newest.size())));
		result.pet = pet;
		result.petName = petName;
		result.petIcon = petIcon;
		List<Record> times = new ArrayList<>();
		pbs.forEach((boss, seconds) -> times.add(new Record(boss, time(seconds))));
		result.pbs = times.subList(Math.max(0, times.size() - HIGHLIGHTS), times.size());
		List<Drop> best = new ArrayList<>(drops);
		best.sort(Comparator.comparingLong((Drop drop) -> drop.value).reversed());
		result.drops = new ArrayList<>(best.subList(0, Math.min(HIGHLIGHTS, best.size())));
		return result;
	}

	/** The ones with most experience, always with those that levelled up. */
	private List<SkillGain> skillGains()
	{
		List<SkillGain> gains = new ArrayList<>();
		if (firstSkills == null) return gains;
		Skill[] names = Skill.values();
		for (int index = 0; index < Math.min(firstSkills.length, names.length); index++)
		{
			int gained = lastSkills[index] - firstSkills[index];
			if (gained > 0 && !"Overall".equals(names[index].getName()))
				gains.add(new SkillGain(names[index].getName(), gained,
					Experience.getLevelForXp(firstSkills[index]), Experience.getLevelForXp(lastSkills[index])));
		}
		gains.sort(Comparator.comparingLong((SkillGain gain) -> gain.xp).reversed());
		List<SkillGain> shown = new ArrayList<>();
		for (SkillGain gain : gains)
			// Virtual levels are not levels in the game.
			if (shown.size() < SKILLS || gain.levelBefore < Math.min(gain.level, 99)) shown.add(gain);
		return shown;
	}

	void clear()
	{
		account = "";
		lastTick = 0;
		played = 0;
		firstXp = 0;
		lastXp = 0;
		firstSkills = null;
		lastSkills = null;
		dropValue = 0;
		pet = false;
		petName = null;
		petIcon = null;
		news = false;
		kills.clear();
		lastCounts.clear();
		pbs.clear();
		drops.clear();
		countedLoot.clear();
		logItems.clear();
	}

	/** Same short form as the rankings: 950, 412K, 18.6M. */
	static String amount(long value)
	{
		if (value < 1_000) return String.valueOf(value);
		double shown = value;
		String unit = "";
		for (String next : new String[]{"K", "M", "B"})
		{
			if (shown < 999.95) break;
			shown /= 1_000;
			unit = next;
		}
		return String.format(Locale.ROOT, "%.1f", shown).replaceFirst("\\.0$", "") + unit;
	}

	static String hours(double value)
	{
		if (value < 0.005) return "0";
		return String.format(Locale.ROOT, value < 10 ? "%.2f" : "%.1f", value);
	}

	static String time(double seconds)
	{
		long hundredths = Math.round(seconds * 100);
		long whole = hundredths / 100;
		String text = whole >= 3600
			? String.format(Locale.ROOT, "%d:%02d:%02d", whole / 3600, whole % 3600 / 60, whole % 60)
			: String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
		return hundredths % 100 == 0 ? text : text + String.format(Locale.ROOT, ".%02d", hundredths % 100);
	}
}
