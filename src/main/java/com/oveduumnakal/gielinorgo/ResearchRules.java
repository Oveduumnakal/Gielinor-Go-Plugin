/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The research tasks of each species: three to five goals made from what the plugin already knows about it. Doing
 * them all pays a jar and trainer XP, and enough finished species earn a title. It has no RuneLite types.
 */
final class ResearchRules
{
	/** Catches the catch task asks for; an Epic or Legendary species asks for one. */
	static final int CATCH_TARGET = 3;

	/** Wins the battle task asks for. */
	static final int WIN_TARGET = 5;

	/** Trainer XP for finishing one species' research, which also pays a jar. */
	static final int REWARD_XP = 100;

	/** Finished species that earn the Researcher title. */
	static final int TITLE_AT = 50;

	private static final String[] CAVE_WORDS = {"dungeon", "cave", "sewer", "catacomb", "mine", "lair", "tunnel",
		"crypt"};

	private ResearchRules()
	{
	}

	/** What a species' tasks depend on. */
	static final class Facts
	{
		/** Whether a boss egg holds it, so it is got by hatching rather than caught in the wild. */
		boolean boss;

		/** The name of its signature move, or null for none. */
		String move;

		/** Where it spawns, or null when unknown. */
		String places;

		/** Whether it can evolve. */
		boolean evolves;
	}

	/**
	 * Picks the move a species' research asks to see: the strongest attack a wild one knows.
	 *
	 * @param wild the moves a wild creature of the species knows at its usual level
	 * @return the move's name, or null when it has no named attack
	 */
	static String signature(List<Move> wild)
	{
		Move best = null;
		for (Move move : wild)
		{
			if (move.damaging() && !move.plain() && (best == null || move.power() > best.power()))
				best = move;
		}

		return best == null ? null : best.name();
	}

	/**
	 * Lists a species' tasks with how far each is.
	 *
	 * @param species the species
	 * @param facts what the tasks depend on
	 * @param caught how many of it the player has caught or hatched
	 * @param record the rest of the player's progress
	 * @return the tasks, in the order the Creature Log shows them
	 */
	static List<ResearchTask> tasks(Species species, Facts facts, int caught, ResearchRecord record)
	{
		List<ResearchTask> tasks = new ArrayList<>();
		boolean scarce = species.rarity() == Rarity.EPIC || species.rarity() == Rarity.LEGENDARY;
		int catches = facts.boss || scarce ? 1 : CATCH_TARGET;
		String catchLabel = facts.boss ? "Hatch or own one" : catches == 1 ? "Catch one" : "Catch " + catches;
		tasks.add(new ResearchTask(catchLabel, caught, catches));
		tasks.add(new ResearchTask(facts.boss ? "Win " + WIN_TARGET + " wild battles with one"
			: "Win " + WIN_TARGET + " battles against it", record.wins, WIN_TARGET));
		if (facts.move != null)
			tasks.add(new ResearchTask("See it use " + facts.move, record.move ? 1 : 0, 1));

		if (!facts.boss && species.traits().contains(Trait.UNHOLY))
			tasks.add(new ResearchTask("Catch one at night", record.night ? 1 : 0, 1));
		else if (!facts.boss && underground(facts.places))
			tasks.add(new ResearchTask("Catch one underground", record.cave ? 1 : 0, 1));

		if (facts.evolves)
			tasks.add(new ResearchTask("Evolve one", record.evolved ? 1 : 0, 1));

		return tasks;
	}

	/**
	 * @param places where a species spawns, or null
	 * @return whether any of the places is underground, judged by its name
	 */
	static boolean underground(String places)
	{
		if (places == null)
			return false;

		String lower = places.toLowerCase(Locale.ROOT);
		for (String word : CAVE_WORDS)
		{
			if (lower.contains(word))
				return true;
		}

		return false;
	}
}
