/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.Reader;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/** Every regional league, in the order the Battle tab lists them. Loaded from {@code leagues.json}. */
final class LeagueTable
{
	/** Resource path of the bundled leagues, relative to this package. */
	static final String RESOURCE = "leagues.json";

	/** The id of the one league of {@link #single}. */
	static final String SINGLE_ID = "league";

	/** One league as written in the data file. */
	private static final class Raw
	{
		private String id;
		private String name;
		private List<String> towns;
		private JsonElement elite;
	}

	private static final Type LIST_TYPE = new TypeToken<List<Raw>>()
	{
	}.getType();

	private final List<League> leagues;

	private LeagueTable(List<League> leagues)
	{
		this.leagues = Collections.unmodifiableList(new ArrayList<>(leagues));
	}

	/** @return a table with no leagues, so no Elite card ever shows */
	static LeagueTable empty()
	{
		return new LeagueTable(Collections.emptyList());
	}

	/**
	 * Makes a table of one league that holds every champion.
	 *
	 * @param elite its Elite challenge
	 * @return the table
	 */
	static LeagueTable single(EliteTable elite)
	{
		return new LeagueTable(Collections.singletonList(
			new League(SINGLE_ID, "", Collections.emptyList(), elite)));
	}

	/**
	 * Reads the leagues from JSON. A league with no id, name or towns is left out; one whose Elite challenge does not
	 * load keeps its champions and has no Elite.
	 *
	 * @param gson the Gson to parse with
	 * @param reader the JSON array of leagues
	 * @param species every catchable species
	 * @return the table, empty when the JSON is missing or malformed
	 */
	static LeagueTable load(Gson gson, Reader reader, SpeciesTable species)
	{
		try
		{
			List<Raw> loaded = gson.fromJson(reader, LIST_TYPE);
			if (loaded == null)
				return empty();

			List<League> kept = new ArrayList<>();
			for (Raw raw : loaded)
			{
				if (raw == null || raw.id == null || raw.name == null || raw.towns == null || raw.towns.isEmpty())
					continue;

				kept.add(new League(raw.id, raw.name, raw.towns, EliteTable.load(gson, raw.elite, species)));
			}

			return new LeagueTable(kept);
		}
		catch (JsonParseException e)
		{
			return empty();
		}
	}

	/** @return every league */
	List<League> all()
	{
		return leagues;
	}

	/**
	 * @param id a league's id
	 * @return the league, or null when there is none with that id
	 */
	League byId(String id)
	{
		for (League league : leagues)
		{
			if (league.id().equals(id))
				return league;
		}

		return null;
	}

	/**
	 * @param championId a City Champion's id
	 * @return the league the champion belongs to, or null when it is in none
	 */
	League of(String championId)
	{
		for (League league : leagues)
		{
			if (league.has(championId))
				return league;
		}

		return null;
	}

	/**
	 * Finds the league whose Elite challenge is held where a tile is.
	 *
	 * @param x world x
	 * @param y world y
	 * @param plane world plane
	 * @return the league, or null when the tile is at no Elite challenge
	 */
	League eliteAt(int x, int y, int plane)
	{
		for (League league : leagues)
		{
			if (league.elite().contains(x, y, plane))
				return league;
		}

		return null;
	}

	/** @return the first league that has an Elite challenge, or null when none has */
	League firstWithElite()
	{
		for (League league : leagues)
		{
			if (league.elite().available())
				return league;
		}

		return null;
	}
}
