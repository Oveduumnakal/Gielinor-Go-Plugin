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
import java.util.regex.Pattern;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks the examine lines the Creature Log shows. */
public class ExamineTableTest
{
	/** Species keys the wiki's monster box gives no examine line for. None is left since the species cut of #353. */
	private static final Set<String> WITHOUT = new HashSet<>();

	private final Gson gson = new Gson();

	@Test
	public void aLineIsFoundByKeyOrName()
	{
		ExamineTable table = ExamineTable.load(gson, new StringReader("{\"goblin\":\"An ugly green creature.\"}"));

		assertEquals("An ugly green creature.", table.textFor("goblin"));
		assertEquals("An ugly green creature.", table.textFor("  Goblin "));
		assertNull(table.textFor("imp"));
		assertEquals(1, table.size());
	}

	@Test
	public void missingOrMalformedJsonGivesAnEmptyTable()
	{
		assertEquals(0, ExamineTable.load(gson, new StringReader("[1,")).size());
		assertEquals(0, ExamineTable.load(gson, new StringReader("")).size());
		assertEquals(0, ExamineTable.empty().size());
	}

	/** Every species has a line or is on the short list; Hunter creatures have no wiki monster box and are left out. */
	@Test
	public void everySpeciesHasALineOrIsOnTheShortList() throws IOException
	{
		SpeciesTable species = bundledSpecies();
		ExamineTable table = bundledExamine();

		for (Species entry : species.all())
		{
			if (entry.hunter())
				continue;

			String line = table.textFor(entry.key());
			if (WITHOUT.contains(entry.key()))
			{
				assertNull(entry.name() + " now has a line: take it off the list", line);
				continue;
			}

			assertNotNull(entry.name() + " has no examine line", line);
			assertTrue(entry.name() + " has an empty line", !line.isEmpty());
		}
	}

	/** The wiki's HTML codes, bold and italic marks and {@code [sic]} notes never reach the player (#594). */
	@Test
	public void noNameOrExamineLineCarriesWikiMarkup() throws IOException
	{
		Pattern markup = Pattern.compile("&#|&[a-z]+;|''|\\[sic\\]|\\[\\[|<|\u2022|&$");
		ExamineTable table = bundledExamine();
		for (Species entry : bundledSpecies().all())
		{
			assertFalse(entry.name(), markup.matcher(entry.name()).find());
			String line = table.textFor(entry.key());
			if (line != null)
				assertFalse(entry.name() + ": " + line, markup.matcher(line).find());
		}
	}

	/** A species with no NPC id has no model, so it could hatch or fight and never be drawn (#595). */
	@Test
	public void everySpeciesHasAnNpcToDrawItFrom() throws IOException
	{
		for (Species entry : bundledSpecies().all())
			assertTrue(entry.name() + " has no NPC id", entry.ids().length > 0);
	}

	private SpeciesTable bundledSpecies() throws IOException
	{
		try (InputStream in = GielinorGoPlugin.class.getResourceAsStream("species.json");
			Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			return SpeciesTable.load(gson, reader);
		}
	}

	private ExamineTable bundledExamine() throws IOException
	{
		try (InputStream in = GielinorGoPlugin.class.getResourceAsStream(ExamineTable.RESOURCE);
			Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			return ExamineTable.load(gson, reader);
		}
	}
}
