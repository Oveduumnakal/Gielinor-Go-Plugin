/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks the list that names where a creature was met: the bundled file, the order and the fallbacks. */
public class AreaNamesTest
{
	private final Gson gson = new Gson();

	private AreaNames bundled() throws IOException
	{
		try (InputStream in = AreaNames.class.getResourceAsStream(AreaNames.RESOURCE);
			Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			return AreaNames.load(gson, reader);
		}
	}

	@Test
	public void everyBundledAreaIsNamedAndHasARealRectangle() throws IOException
	{
		try (InputStream in = AreaNames.class.getResourceAsStream(AreaNames.RESOURCE);
			Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			TeamTowns list = TeamTowns.load(gson, reader);
			Set<String> names = new HashSet<>();
			for (TeamTowns.Town area : list.all())
				assertTrue("duplicate area " + area.name(), names.add(area.name()));

			assertTrue("expected a good list, got " + names.size(), names.size() >= 40);
			assertEquals("no area was dropped as unusable", names.size(), bundled().size());
		}
	}

	@Test
	public void aTownIsNamedForTheTownNotTheRegionAroundIt() throws IOException
	{
		AreaNames names = bundled();

		assertEquals("Lumbridge", names.nameAt(3222, 3218));
		assertEquals("Varrock", names.nameAt(3213, 3428));
		assertEquals("Wilderness", names.nameAt(3100, 3700));
	}

	@Test
	public void aPlaceNoAreaHoldsGetsTheFallbackOrUnderground() throws IOException
	{
		AreaNames names = bundled();

		assertEquals(AreaNames.FALLBACK, names.nameAt(100, 100));
		assertEquals(AreaNames.UNDERGROUND, names.nameAt(100, 9700));
		assertEquals(AreaNames.FALLBACK, AreaNames.empty().nameAt(3222, 3218));
	}

	@Test
	public void aBrokenFileGivesAnEmptyLookup()
	{
		assertEquals(0, AreaNames.load(gson, new StringReader("not json")).size());
		assertEquals(0, AreaNames.load(gson, new StringReader("")).size());
	}
}
