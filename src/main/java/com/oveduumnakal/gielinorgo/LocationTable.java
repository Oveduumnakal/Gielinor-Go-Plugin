/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.Reader;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

/**
 * Where each species is found, for the Creature Log. Loaded once from the bundled {@code locations.json}, which
 * {@code scripts/gen-locations.py} writes from the wiki's spawn tables.
 */
final class LocationTable
{
	/** Resource path of the bundled places, relative to this package. */
	static final String RESOURCE = "locations.json";

	private static final Type MAP_TYPE = new TypeToken<Map<String, String>>()
	{
	}.getType();

	private final Map<String, String> byKey = new HashMap<>();

	/**
	 * Builds the table.
	 *
	 * @param places the places of each species, by species name
	 */
	LocationTable(Map<String, String> places)
	{
		for (Map.Entry<String, String> entry : places.entrySet())
		{
			if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().trim().isEmpty())
				byKey.put(Species.keyFor(entry.getKey()), entry.getValue().trim());
		}
	}

	/** @return a table that knows no places */
	static LocationTable empty()
	{
		return new LocationTable(Collections.emptyMap());
	}

	/**
	 * Reads the table from JSON.
	 *
	 * @param gson the Gson to parse with
	 * @param reader the JSON object of species name to places
	 * @return the table, empty when the JSON is missing or malformed
	 */
	static LocationTable load(Gson gson, Reader reader)
	{
		try
		{
			Map<String, String> places = gson.fromJson(reader, MAP_TYPE);
			return places == null ? empty() : new LocationTable(places);
		}
		catch (JsonParseException e)
		{
			return empty();
		}
	}

	/**
	 * Finds the places of a species.
	 *
	 * @param speciesKey the species key or name
	 * @return the places, such as {@code Lumbridge, Goblin Cave}, or null when none are known
	 */
	String placesOf(String speciesKey)
	{
		return byKey.get(Species.keyFor(speciesKey));
	}

	/** @return how many species have a place */
	int size()
	{
		return byKey.size();
	}
}
