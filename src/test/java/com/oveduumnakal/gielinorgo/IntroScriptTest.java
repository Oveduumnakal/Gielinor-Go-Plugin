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
		assertEquals(6, lines.get(14).section());
		int section = 0;
		for (IntroScript.Line line : lines)
		{
			assertTrue(line.section() >= section);
			section = line.section();
		}

		assertEquals(1, lines.get(3)
			.remarks()
			.size());
		assertEquals(1, lines.get(4)
			.remarks()
			.size());
		assertEquals(IntroScript.Picture.JAR_SHUT, lines.get(4).picture());
		assertTrue("the Man never takes a line of his own",
			lines.stream().allMatch(line -> line.speaker() == IntroScript.Speaker.WOM));
	}

	@Test
	public void theLookIsPickedBeforeAnythingElseInAReplayToo()
	{
		assertEquals(IntroScript.Kind.LOOK, script.lines(false)
			.get(0)
			.kind());
		assertEquals(IntroScript.Kind.LOOK, script.lines(true)
			.get(0)
			.kind());
	}

	@Test
	public void aReplayLeavesOutTheJarsTheStarterAndTheRival()
	{
		List<String> words = script.lines(true)
			.stream()
			.map(IntroScript.Line::text)
			.collect(Collectors.toList());

		assertEquals(13, words.size());
		assertEquals("Right, that's everything. Back to it, then.", words.get(words.size() - 1));
		assertFalse(words.stream().anyMatch(line -> line.contains("Bronze jars")));
		assertFalse(words.stream().anyMatch(line -> line.contains("Bryn")));
		assertFalse(script.lines(true)
			.stream()
			.anyMatch(line -> line.kind() == IntroScript.Kind.STARTER));
	}

	@Test
	public void theMansRemarksComeOnlyWhereTheJarIs()
	{
		for (IntroScript.Line line : script.lines(false))
		{
			if (!line.remarks().isEmpty())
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
			.get(10)
			.text()
			.contains("25% harder and a losing one hits 20% softer"));
	}

	/** The buttons under the line are named Automatic and Turn based, so the line uses the same words. */
	@Test
	public void theBattleTypeLineUsesTheButtonsNames()
	{
		String words = script.lines(false)
			.stream()
			.filter(line -> line.kind() == IntroScript.Kind.BATTLE_TYPE)
			.map(IntroScript.Line::text)
			.collect(Collectors.joining());

		assertTrue(words, words.contains("Automatic, or turn based?"));
	}

	/** Only the picked starter card shows what it grows into, so the line has to say to pick one. */
	@Test
	public void theStarterLineSaysToPickACardToSeeWhatItGrowsInto()
	{
		String words = script.lines(false)
			.stream()
			.filter(line -> line.kind() == IntroScript.Kind.STARTER)
			.map(IntroScript.Line::text)
			.collect(Collectors.joining());

		assertTrue(words, words.contains("Pick a card to see what it grows into"));
		assertFalse(words, words.contains("Each card shows"));
	}

	@Test
	public void theBeatenCreatureTextsMatchTheNumberTheGameUses()
	{
		assertEquals(1.5, CatchRules.KNOCKED_OUT_BONUS, 0.0);
		assertTrue(script.lines(false)
			.stream()
			.anyMatch(line -> line.text() != null && line.text()
				.contains("your jars are 1.5 times as effective")));
		assertTrue(BattleDemo.caption(false, BattleDemo.steps(false) - 1)
			.contains("1.5 times as effective"));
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
