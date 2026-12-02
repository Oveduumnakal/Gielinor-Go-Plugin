/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks where the rival stands behind the opposing creature, and that a battle result remembers the rival. */
public class RivalFigureTest
{
	@Test
	public void theRivalStandsOneTileFurtherFromThePlayerThanTheCreature()
	{
		assertArrayEquals(new int[]{0, 1}, RivalFigure.behind(0, 3).get(0));
		assertArrayEquals(new int[]{0, -1}, RivalFigure.behind(0, -3).get(0));
		assertArrayEquals(new int[]{1, 0}, RivalFigure.behind(3, 0).get(0));
		assertArrayEquals(new int[]{-1, 0}, RivalFigure.behind(-3, 0).get(0));
	}

	@Test
	public void aDiagonalStepIsTriedFirstThenTheLongerAxis()
	{
		List<int[]> steps = RivalFigure.behind(3, 3);
		assertEquals(2, steps.size());
		assertArrayEquals(new int[]{1, 1}, steps.get(0));
		assertArrayEquals(new int[]{1, 0}, steps.get(1));
	}

	@Test
	public void aStraightStepHasNoSecondChoice()
	{
		assertEquals(1, RivalFigure.behind(0, 3).size());
	}

	@Test
	public void nothingIsBehindACreatureOnThePlayersOwnSpot()
	{
		assertEquals(Collections.emptyList(), RivalFigure.behind(0, 0));
	}

	@Test
	public void aBattleResultIsNotAgainstTheRivalUnlessSaidSo()
	{
		TeamBattleResult result = new TeamBattleResult(true, Collections.emptyList());
		assertFalse(result.rival());
		assertTrue(result.withRival(true).rival());
		TeamBattleResult both = result.withRival(true);
		assertTrue(both.withLeadFirst(true).rival());
	}
}
