/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.io.StringReader;
import java.util.List;
import java.util.stream.Collectors;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the bundled intro script and that an unsound one loads as nothing. */
public class IntroScriptTest
{
	private final Gson gson = new Gson();
	private final IntroScript script = IntroScript.load(gson);

	@Test
	public void theFirstRunSaysEighteenLinesInSixSections()
	{
		List<IntroScript.Line> lines = script.lines(false);

		assertEquals(18, lines.size());
		assertEquals(1, lines.get(0).section());
		assertEquals(6, lines.get(17).section());
		int section = 0;
		for (IntroScript.Line line : lines)
		{
			assertTrue(line.section() >= section);
			section = line.section();
		}

		assertEquals(IntroScript.Speaker.MAN, lines.get(2).speaker());
		assertEquals(IntroScript.Picture.JAR_SHUT, lines.get(6).picture());
	}

	@Test
	public void aReplayLeavesOutTheJarsTheStarterAndTheRival()
	{
		List<String> words = script.lines(true)
			.stream()
			.map(IntroScript.Line::text)
			.collect(Collectors.toList());

		assertEquals(15, words.size());
		assertEquals("Back to it, then.", words.get(words.size() - 1));
		assertFalse(words.stream().anyMatch(line -> line.contains("Bronze jars")));
		assertFalse(words.stream().anyMatch(line -> line.contains("Bryn")));
		assertFalse(script.lines(true)
			.stream()
			.anyMatch(line -> line.kind() == IntroScript.Kind.STARTER));
	}

	@Test
	public void whatIsSaidOverAHeadHasTheManBesideTheJar()
	{
		for (IntroScript.Line line : script.lines(false))
		{
			if (line.overhead())
				assertTrue(line.text(), line.picture() == IntroScript.Picture.JAR_OPEN
					|| line.picture() == IntroScript.Picture.JAR_SHUT);
		}
	}

	@Test
	public void theStylesLineMatchesTheNumbersTheGameUses()
	{
		assertEquals(1.25, CombatType.STRONG, 0.0);
		assertEquals(0.8, CombatType.WEAK, 0.0);
		assertTrue(script.lines(false)
			.get(11)
			.text()
			.contains("25% harder, a losing one 20% softer"));
	}

	@Test
	public void anUnsoundFileLoadsAsNothing()
	{
		String noEnding = "{\"lines\":[{\"section\":1,\"speaker\":\"WOM\",\"text\":\"a\"}]}";

		assertTrue(IntroScript.load(gson, new StringReader(noEnding)).lines(false).isEmpty());
		assertTrue(IntroScript.load(gson, new StringReader("{not json")).lines(false).isEmpty());
		assertTrue(IntroScript.load(gson, new StringReader("")).lines(true).isEmpty());
	}
}
