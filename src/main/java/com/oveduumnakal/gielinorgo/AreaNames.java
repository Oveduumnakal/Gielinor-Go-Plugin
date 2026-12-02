/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.Reader;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/**
 * Names the place a creature was met, from a bundled list of areas as rectangles of world tiles. Loaded from
 * {@code areas.json}: towns first and wider regions after them, and the first area that holds a tile names it, so a
 * town inside a region is named for the town. A tile no area holds is {@link #UNDERGROUND} below ground and
 * {@link #FALLBACK} elsewhere. The rectangles are generous, not surveyed. Only the name is ever kept or sent: never
 * the tile.
 */
final class AreaNames
{
	/** Resource path of the bundled area list, relative to this package. */
	static final String RESOURCE = "areas.json";

	/** The name of a tile that no area holds. */
	static final String FALLBACK = "Gielinor";

	/** The name of a tile that no area holds and that is most likely in a cave or dungeon. */
	static final String UNDERGROUND = "Underground";

	private static final Type LIST_TYPE = new TypeToken<List<TeamTowns.Town>>()
	{
	}.getType();

	private final TeamTowns areas;

	/**
	 * Builds the lookup.
	 *
	 * @param areas the areas in order, as the town list reads them
	 */
	private AreaNames(TeamTowns areas)
	{
		this.areas = areas;
	}

	/** @return a lookup that holds no area, so every tile is {@link #FALLBACK} or {@link #UNDERGROUND} */
	static AreaNames empty()
	{
		return new AreaNames(TeamTowns.empty());
	}

	/**
	 * Reads the area list from JSON.
	 *
	 * @param gson the Gson to parse with
	 * @param reader the JSON array of areas
	 * @return the lookup, with no areas when the JSON is missing or malformed
	 */
	static AreaNames load(Gson gson, Reader reader)
	{
		try
		{
			List<TeamTowns.Town> loaded = gson.fromJson(reader, LIST_TYPE);
			return new AreaNames(new TeamTowns(loaded == null ? Collections.emptyList() : loaded));
		}
		catch (JsonParseException e)
		{
			return empty();
		}
	}

	/**
	 * Names a tile.
	 *
	 * @param x world x
	 * @param y world y
	 * @return the first area that holds the tile, else {@link #UNDERGROUND} or {@link #FALLBACK}; never null
	 */
	String nameAt(int x, int y)
	{
		TeamTowns.Town area = areas.at(x, y);
		if (area != null)
			return area.name();

		return Terrain.underground(x, y) ? UNDERGROUND : FALLBACK;
	}

	/** @return how many areas the lookup holds */
	int size()
	{
		return areas.all().size();
	}
}
