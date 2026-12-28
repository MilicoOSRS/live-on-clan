package com.liveon;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** What the plugin knows about one account and what each clan rank asks for. */
final class RankRules
{
	/** Lowest first. The first two are given by the staff without a request. */
	static final List<String> RANKS = Collections.unmodifiableList(Arrays.asList(
		"Recruta", "Soldado", "Cabo", "Aluno", "Sargento", "Cadete",
		"Tenente", "Capitão", "Major", "Coronel", "General"));
	static final int FIRST_REQUESTED = 2;
	static final int COLONEL = RANKS.indexOf("Coronel");
	static final int GENERAL = RANKS.indexOf("General");

	enum State { DONE, MISSING, UNKNOWN }

	static final class Requirement
	{
		final String label;
		final State state;
		/** "180/304", or what to do when it could not be read yet. */
		final String value;
		/** One of a group in which a single one is enough. */
		final boolean alternative;
		/** Points towards {@link #needed}, for the bar; 0 of 0 when there is none. */
		int reached;
		int needed;

		private Requirement(String label, State state, String value, boolean alternative)
		{
			this.label = label;
			this.state = state;
			this.value = value;
			this.alternative = alternative;
		}

		private Requirement asAlternative()
		{
			return new Requirement(label, state, value, true);
		}
	}

	int ehb = -1;
	int totalLevel;
	int questPoints = -1;
	boolean questCape;
	boolean fireCape;
	boolean infernalCape;
	boolean quiver;
	boolean diaryCape;
	boolean maxCape;
	/** False until the bank was seen once: an item that was not found may still be there. */
	boolean bankKnown;
	int combatPoints = -1;
	CombatAchievementTiers tiers;
	boolean easy;
	boolean medium;
	boolean hard;
	boolean elite;
	boolean master;
	boolean grandmaster;
	/** Live On Diary, in percent. -1 when the clan server did not send it. */
	int clanDiary = -1;
	int logged = -1;
	int logSlots;
	int pets = -1;
	int petSlots;

	/** Position of a rank name, also of the untranslated titles of the lower ranks, or -1 for a special one. */
	static int index(String rank)
	{
		String name = rank == null ? "" : rank.trim().toLowerCase(Locale.ROOT);
		switch (name)
		{
			case "helper": case "membro": case "member": return 0;
			case "recruit": case "soldier": case "private": return 1;
			case "corporal": return 2;
			case "novice": return 3;
			case "sergeant": return 4;
			case "cadet": return 5;
			case "lieutenant": return 6;
			case "captain": return 7;
			case "colonel": return 9;
			case "brigadier": return 10;
			default: break;
		}
		for (int index = 0; index < RANKS.size(); index++)
			if (RANKS.get(index).toLowerCase(Locale.ROOT).equals(name)) return index;
		return -1;
	}

	/** Highest rank this account can ask for, or empty. Not every rank includes the requirements of the one before. */
	String best()
	{
		for (int index = RANKS.size() - 1; index >= FIRST_REQUESTED; index--)
			if (eligible(RANKS.get(index))) return RANKS.get(index);
		return "";
	}

	private boolean eligible(String rank)
	{
		boolean alternatives = false;
		boolean anyAlternative = false;
		for (Requirement requirement : requirements(rank))
		{
			boolean done = requirement.state == State.DONE;
			if (requirement.alternative)
			{
				alternatives = true;
				anyAlternative |= done;
			}
			// Unknown hours never take a rank away: the staff still reviews the request.
			else if (!done && !(requirement.state == State.UNKNOWN && requirement.label.equals("EHB"))) return false;
		}
		return !alternatives || anyAlternative;
	}

	List<Requirement> requirements(String rank)
	{
		List<Requirement> list = new ArrayList<>();
		int hours = RankEhb.required(rank);
		if (hours > 0) list.add(points("EHB", ehb, hours, "buscando"));
		switch (index(rank))
		{
			case 2:
				list.add(points("Quest points", questPoints, 200, "carregando"));
				list.add(item("Fire cape", fireCape));
				break;
			case 3:
				list.add(points("Quest points", questPoints, 250, "carregando"));
				list.add(item("Fire cape", fireCape));
				list.add(combat("CA Easy", tiers.easy, easy));
				break;
			case 4:
				list.add(points("Quest points", questPoints, 300, "carregando"));
				list.add(item("Fire cape", fireCape));
				list.add(combat("CA Medium", tiers.medium, medium));
				break;
			case 5:
				list.add(item("Quest cape", questCape));
				list.add(item("Fire cape", fireCape));
				list.add(combat("CA Hard", tiers.hard, hard));
				break;
			case 6:
				list.add(item("Quest cape", questCape));
				list.add(item("Quiver ou Infernal", quiver || infernalCape));
				list.add(combat("CA Elite", tiers.elite, elite));
				break;
			case 7:
			case 8:
				list.add(item("Diary cape", diaryCape));
				list.add(item("Dizana's quiver", quiver));
				list.add(item("Infernal cape", infernalCape));
				if (index(rank) == 8) list.add(points("Total level", totalLevel, 2300, "carregando"));
				list.add(combat("CA Master", tiers.master, master));
				break;
			case 9:
			case 10:
				list.add(item("Diary cape", diaryCape));
				list.add(maxCape ? new Requirement("Max cape", State.DONE, "", false)
					: points("Total level", totalLevel, 2376, "carregando"));
				list.add(combat("CA Grandmaster", tiers.grandmaster, grandmaster));
				if (index(rank) == GENERAL) list.addAll(generalAlternatives());
				break;
			default:
				break;
		}
		return list;
	}

	private List<Requirement> generalAlternatives()
	{
		List<Requirement> list = new ArrayList<>();
		list.add(clanDiary < 0 ? new Requirement("Diary Live On", State.UNKNOWN, "buscando", true)
			: new Requirement("Diary Live On", clanDiary >= 100 ? State.DONE : State.MISSING, Math.min(100, clanDiary) + "%", true));
		int gilded = gildedSlots(logSlots);
		list.add(points("Gilded log", gilded > 0 ? logged : -1, gilded, "abra o Collection Log").asAlternative());
		list.add(points("All pets", petSlots > 0 ? pets : -1, petSlots, "abra All Pets no log").asAlternative());
		return list;
	}

	/** Gilded staff of collection: 90% of the log, rounded down to a multiple of 25. */
	static int gildedSlots(int slots)
	{
		return Math.max(0, slots) * 9 / 10 / 25 * 25;
	}

	/** Requirements met and needed; a group of alternatives counts as one. */
	static int[] progress(List<Requirement> requirements)
	{
		int done = 0;
		int total = 0;
		boolean alternatives = false;
		boolean anyAlternative = false;
		for (Requirement requirement : requirements)
		{
			if (requirement.alternative)
			{
				alternatives = true;
				anyAlternative |= requirement.state == State.DONE;
				continue;
			}
			total++;
			if (requirement.state == State.DONE) done++;
		}
		if (alternatives) total++;
		if (anyAlternative) done++;
		return new int[]{done, total};
	}

	private static Requirement points(String label, int value, int needed, String unknown)
	{
		if (value < 0) return new Requirement(label, State.UNKNOWN, unknown, false);
		return new Requirement(label, value >= needed ? State.DONE : State.MISSING, value + "/" + needed, false);
	}

	private Requirement item(String label, boolean found)
	{
		if (found) return new Requirement(label, State.DONE, "", false);
		return bankKnown ? new Requirement(label, State.MISSING, "falta", false)
			: new Requirement(label, State.UNKNOWN, "abra o banco", false);
	}

	private Requirement combat(String label, int needed, boolean done)
	{
		// A helmet can prove the tier before the points are known.
		if (done) return new Requirement(label, State.DONE, combatPoints >= needed ? combatPoints + "/" + needed : "", false);
		Requirement requirement = points(label, combatPoints, needed, "carregando");
		if (requirement.state != State.MISSING) return requirement;
		requirement.reached = combatPoints;
		requirement.needed = needed;
		return requirement;
	}

	/** Everything that was read, for the staff who review the request. */
	List<String> details()
	{
		List<String> list = new ArrayList<>();
		if (!bankKnown) list.add("! Banco ainda não verificado");
		list.add(line(points("Quest points", questPoints, 300, "não verificado")));
		list.add(line(item("Quest cape", questCape)));
		list.add(line(item("Fire cape", fireCape)));
		list.add(line(item("Infernal cape", infernalCape)));
		list.add(line(item("Dizana's quiver", quiver)));
		list.add(line(item("Diary cape", diaryCape)));
		list.add(maxCape ? "✓ Max cape / 2376 total" : "✕ Total level: " + totalLevel + "/2376");
		String tier = grandmaster ? "Grandmaster" : master ? "Master" : elite ? "Elite" : hard ? "Hard" : medium ? "Medium"
			: easy ? "Easy" : "nenhum tier";
		list.add(combatPoints < 0 ? "! Combat Achievements: não verificado"
			: (easy ? "✓ " : "✕ ") + "Combat Achievements: " + tier + " (" + combatPoints + " pontos)");
		list.add(RankEhb.overview(ehb));
		for (Requirement requirement : generalAlternatives())
			if (requirement.state != State.UNKNOWN) list.add(line(requirement));
		return list;
	}

	private static String line(Requirement requirement)
	{
		String mark = requirement.state == State.DONE ? "✓ " : requirement.state == State.MISSING ? "✕ " : "! ";
		return mark + requirement.label + (requirement.value.isEmpty() ? "" : ": " + requirement.value);
	}
}
