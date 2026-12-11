/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * One regional league: the City Champions of one part of the world, by id, and the Elite challenge that ends it. A
 * league that lists no towns holds every champion.
 */
final class League
{
	private final String id;
	private final String name;
	private final List<String> towns;
	private final EliteTable elite;

	League(String id, String name, List<String> towns, EliteTable elite)
	{
		this.id = id;
		this.name = name;
		this.towns = Collections.unmodifiableList(new ArrayList<>(towns));
		this.elite = elite;
	}

	/** @return the key a win of this league is saved under */
	String id()
	{
		return id;
	}

	/** @return the league's name, such as {@code Morytania}; empty for a league that holds every champion */
	String name()
	{
		return name;
	}

	/** @return the ids of the league's City Champions, easiest first */
	List<String> towns()
	{
		return towns;
	}

	/** @return the league's Elite challenge, an empty table when it has none */
	EliteTable elite()
	{
		return elite;
	}

	/**
	 * @param championId a City Champion's id
	 * @return whether the champion belongs to this league
	 */
	boolean has(String championId)
	{
		return towns.isEmpty() || towns.contains(championId);
	}

	/** @return how many sigils open the league's Elite challenge: one from each of its champions */
	int sigilsNeeded()
	{
		return towns.isEmpty() ? EliteRun.SIGILS_NEEDED : towns.size();
	}

	/**
	 * Counts the sigils of this league that the player holds.
	 *
	 * @param held the ids of every champion the player has beaten
	 * @return how many of them belong to this league
	 */
	int sigils(Set<String> held)
	{
		if (towns.isEmpty())
			return held.size();

		int count = 0;
		for (String town : towns)
		{
			if (held.contains(town))
				count++;
		}

		return count;
	}
}
