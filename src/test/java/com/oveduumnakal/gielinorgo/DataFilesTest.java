/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/** Checks the shared loader of the data files: a file is parsed, and a missing one gives the fallback. */
public class DataFilesTest
{
	@Test
	public void aFileThatIsThereIsParsed()
	{
		SpeciesTable species = DataFiles.read(SpeciesTable.RESOURCE, "the species list",
			reader -> SpeciesTable.load(new Gson(), reader), () -> null);

		assertNotNull(species.find("Goblin"));
	}

	@Test
	public void aMissingFileGivesTheFallback()
	{
		String read = DataFiles.read("no-such-file.json", "nothing", reader -> "parsed", () -> "fallback");

		assertEquals("fallback", read);
	}
}
