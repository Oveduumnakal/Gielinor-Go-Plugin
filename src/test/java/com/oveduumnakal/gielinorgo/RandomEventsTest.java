/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link RandomEvents}.
 */
public class RandomEventsTest
{
	/** Random event NPCs are recognised whatever their case or colour tags. */
	@Test
	public void recognisesRandomEvents()
	{
		assertTrue(RandomEvents.isRandomEvent("Genie"));
		assertTrue(RandomEvents.isRandomEvent("Drunken Dwarf"));
		assertTrue(RandomEvents.isRandomEvent("<col=ffff00>Dr Jekyll</col>"));
		assertTrue(RandomEvents.isRandomEvent("Sandwich lady"));
	}

	/** Real monsters and missing names are never excluded. */
	@Test
	public void keepsRealCombat()
	{
		assertFalse(RandomEvents.isRandomEvent("Goblin"));
		assertFalse(RandomEvents.isRandomEvent("Zombie"));
		assertFalse(RandomEvents.isRandomEvent("Rock golem"));
		assertFalse(RandomEvents.isRandomEvent(null));
	}

	/** A name a creature species also has is a real monster, so fighting it must count. */
	@Test
	public void noSpeciesIsTakenForARandomEvent() throws IOException
	{
		SpeciesTable species;
		try (Reader reader = new InputStreamReader(SpeciesTable.class.getResourceAsStream(SpeciesTable.RESOURCE),
			StandardCharsets.UTF_8))
		{
			species = SpeciesTable.load(new Gson(), reader);
		}

		for (Species entry : species.all())
			assertFalse(entry.name(), RandomEvents.isRandomEvent(entry.name()));
	}
}
