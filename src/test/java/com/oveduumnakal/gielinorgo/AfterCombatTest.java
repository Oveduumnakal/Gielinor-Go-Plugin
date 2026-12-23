/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks when the player is told after a fight that a wild creature is still waiting. */
public class AfterCombatTest
{
	private static final List<Integer> NONE = Collections.emptyList();

	@Test
	public void saidOnceWhenTheFightEndsWithACreatureStillThere()
	{
		AfterCombat after = new AfterCombat();
		assertFalse("during the fight", after.due(true, Arrays.asList(1, 2), id -> true));
		assertFalse(after.due(true, Arrays.asList(1, 2), id -> true));
		assertTrue("as it ends", after.due(false, NONE, id -> true));
		assertFalse("once only", after.due(false, NONE, id -> true));
	}

	@Test
	public void nothingIsSaidWhenWhatWasHiddenIsGone()
	{
		AfterCombat after = new AfterCombat();
		after.due(true, Arrays.asList(1), id -> true);
		assertFalse("logged out or left behind", after.due(false, NONE, id -> false));
		assertFalse("and it is forgotten", after.due(false, NONE, id -> true));
	}

	@Test
	public void nothingIsSaidAfterAFightThatHidNothing()
	{
		AfterCombat after = new AfterCombat();
		after.due(true, NONE, id -> true);
		assertFalse(after.due(false, NONE, id -> true));
	}

	@Test
	public void oneCreatureLeftOfSeveralIsEnough()
	{
		AfterCombat after = new AfterCombat();
		after.due(true, Arrays.asList(1, 2, 3), id -> true);
		assertTrue(after.due(false, NONE, id -> id == 3));
	}
}
