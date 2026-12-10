/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks the Creature Log's line that says where to get a species, and the bundled places. */
public class FoundLineTest
{
	private static final Species GOBLIN = new Species("Goblin", 2, CombatType.SLASH);

	@Test
	public void aSpeciesWithPlacesSaysWhereItIsFound()
	{
		assertEquals("Found near: Lumbridge, Goblin Cave",
			FoundLine.of(GOBLIN, false, "Lumbridge, Goblin Cave", null, false));
		assertEquals("Found near: Lumbridge, or by Fishing level 5+",
			FoundLine.of(GOBLIN, false, "Lumbridge", "Fishing level 5+", false));
	}

	@Test
	public void aBossComesFromItsEgg()
	{
		assertEquals("Egg from Goblin kills", FoundLine.of(GOBLIN, true, "Lumbridge", null, false));
	}

	@Test
	public void aSkillingSpeciesNamesTheSkill()
	{
		assertEquals("Found by Fishing level 40+", FoundLine.of(GOBLIN, false, "Lumbridge", "Fishing level 40+", true));
		assertEquals("Found by Fishing level 40+", FoundLine.of(GOBLIN, false, null, "Fishing level 40+", false));
	}

	@Test
	public void aHunterCreatureWithNoPlaceNamesItsLevel()
	{
		Species fox = new Species("Pyre fox", 57, CombatType.SLASH).asHunter();

		assertEquals("A Hunter creature, level 57", FoundLine.of(fox, false, null, null, false));
		assertNull(FoundLine.of(GOBLIN, false, null, null, false));
	}

	@Test
	public void theBundledPlacesReadAndCoverCommonSpecies() throws Exception
	{
		try (Reader reader = new InputStreamReader(
			FoundLineTest.class.getResourceAsStream(LocationTable.RESOURCE), StandardCharsets.UTF_8))
		{
			LocationTable table = LocationTable.load(new Gson(), reader);

			assertTrue(table.size() > 700);
			assertNotNull(table.placesOf("Goblin"));
			assertNotNull(table.placesOf("Cow"));
			assertNull(table.placesOf("No such monster"));
		}
	}
}
