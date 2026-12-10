/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks how a catch chain grows, ends, helps the gilded odds and shows. */
public class ChainGameTest
{
	private static final Species GOBLIN = new Species("Goblin", 13, CombatType.STAB);
	private static final Species CHICKEN = new Species("Chicken", 1, CombatType.STAB);

	private final List<String> messages = new ArrayList<>();
	private GoGame game;

	@Before
	public void setUp()
	{
		SpeciesTable table = new SpeciesTable(Arrays.asList(GOBLIN, CHICKEN));
		game = new GoGame(table, new Random(11), () -> 1_000_000L, notice -> messages.add(notice.text()));
		game.data().addJars(JarType.BRONZE, 500);
	}

	private void chain(Species species, int count)
	{
		game.data().chainSpecies = species.key();
		game.data().chainCount = count;
	}

	private CatchOutcome throwAt(Species species, int combatLevel)
	{
		return game.tryCatch(new WildEntry(1, species, 3, combatLevel));
	}

	/** Throws at an easy creature until one jar holds, putting back a chain that a runaway ended on the way. */
	private void catchOne(Species species)
	{
		SaveData data = game.data();
		String chained = data.chainSpecies;
		int count = data.chainCount;
		while (throwAt(species, 1) != CatchOutcome.CAUGHT)
		{
			data.chainSpecies = chained;
			data.chainCount = count;
		}
	}

	private List<TrackerView.Line> pinnedLines()
	{
		PanelState state = game.snapshot();
		TrackerView tracker = state.tracker();
		return tracker.lines();
	}

	@Test
	public void eachCatchOfOneSpeciesAddsToItsChain()
	{
		catchOne(CHICKEN);
		catchOne(CHICKEN);
		catchOne(CHICKEN);

		assertEquals(3, game.chainCount(CHICKEN));
		assertEquals(0, game.chainCount(GOBLIN));
	}

	@Test
	public void catchingAnotherSpeciesStartsOverAndSaysSo()
	{
		chain(CHICKEN, 14);

		catchOne(GOBLIN);

		assertEquals(1, game.chainCount(GOBLIN));
		assertEquals(0, game.chainCount(CHICKEN));
		assertTrue(messages.toString(), messages.contains("Chicken chain ended at 14"));
	}

	@Test
	public void onlyARunAwayEndsTheChainNotABreakFree()
	{
		chain(GOBLIN, 5);

		CatchOutcome outcome = throwAt(GOBLIN, 5000);
		while (outcome != CatchOutcome.FLED)
		{
			if (outcome == CatchOutcome.BROKE_FREE)
				assertEquals(5, game.chainCount(GOBLIN));
			else
				chain(GOBLIN, 5);

			outcome = throwAt(GOBLIN, 5000);
		}

		assertEquals(0, game.chainCount(GOBLIN));
		assertNull(game.data().chainSpecies);
	}

	@Test
	public void anotherSpeciesRunningAwayLeavesTheChain()
	{
		chain(CHICKEN, 5);

		CatchOutcome outcome = throwAt(GOBLIN, 5000);
		while (outcome == CatchOutcome.BROKE_FREE)
			outcome = throwAt(GOBLIN, 5000);

		if (outcome == CatchOutcome.FLED)
			assertEquals(5, game.chainCount(CHICKEN));
	}

	@Test
	public void reachingAStepIsAnnounced()
	{
		chain(CHICKEN, 9);

		catchOne(CHICKEN);

		assertTrue(messages.toString(), messages.contains("Chicken chain: 10 (gilded x2)!"));
	}

	@Test
	public void theChainMakesOnlyItsSpeciesGildedMoreOften()
	{
		chain(CHICKEN, 10);
		assertEquals(250, game.gildedOneIn(CHICKEN, 500));
		assertEquals(500, game.gildedOneIn(GOBLIN, 500));

		chain(CHICKEN, 31);
		assertEquals(125, game.gildedOneIn(CHICKEN, 500));

		game.data().milestones.add(Milestones.CHARM_ID);
		assertEquals(62, game.gildedOneIn(CHICKEN, 500));
	}

	@Test
	public void aPinnedChainShowsInTheTasksBoxUntilCleared()
	{
		chain(CHICKEN, 14);
		assertTrue(pinnedLines().isEmpty());

		game.pinChain(true);
		List<TrackerView.Line> lines = pinnedLines();

		assertEquals(1, lines.size());
		assertEquals("Chicken chain", lines.get(0).label());
		assertEquals("14 / 20", lines.get(0).valueText());
		assertEquals(TrackerView.Kind.TASK, lines.get(0).kind());

		game.unpinTasks();
		assertTrue(pinnedLines().isEmpty());
	}

	@Test
	public void aSaveFromBeforeChainsHasNone()
	{
		SaveData old = new SaveData();
		old.chainCount = 7;

		old.sanitized();

		assertEquals(0, old.chainCount);
		assertNull(old.chainSpecies);
	}
}
