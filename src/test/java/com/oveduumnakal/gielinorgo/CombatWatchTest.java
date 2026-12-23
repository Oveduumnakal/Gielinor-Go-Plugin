/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for {@link CombatWatch}.
 */
public class CombatWatchTest
{
	/** Tests the combat window. */
	@Test
	public void combatLastsFiveSecondsPastTheLastBlow()
	{
		CombatWatch watch = new CombatWatch();
		assertFalse("never fought", watch.inCombat(1_000));

		watch.noteFighting(10_000);
		assertTrue(watch.inCombat(10_000));
		assertTrue(watch.inCombat(14_900));
		assertFalse(watch.inCombat(15_100));

		watch.noteFighting(20_000);
		assertTrue(watch.inCombat(24_900));
		watch.reset();
		assertFalse(watch.inCombat(20_000));
	}

	/** A fight is reported as started once, however long it goes on. */
	@Test
	public void aFightStartsOnce()
	{
		CombatWatch watch = new CombatWatch();
		assertFalse(watch.started(1_000));

		watch.noteFighting(10_000);
		assertTrue(watch.started(10_000));
		assertFalse(watch.started(10_020));
		watch.noteFighting(13_000);
		assertFalse("still the same fight", watch.started(17_900));

		assertFalse(watch.started(18_100));
		watch.noteFighting(30_000);
		assertTrue("the next fight", watch.started(30_000));
		watch.reset();
		watch.noteFighting(31_000);
		assertTrue("after a logout", watch.started(31_000));
	}

	/** Only an NPC that can be attacked is a fight. */
	@Test
	public void onlyAnAttackableNpcCounts()
	{
		String[] monster = {null, "Attack", null, null, "Examine"};
		assertTrue(CombatWatch.counts("Goblin", monster, false));
		assertFalse("fishing spot", CombatWatch.counts("Fishing spot", new String[]{"Net", "Bait"}, false));
		assertFalse("banker", CombatWatch.counts("Banker", new String[]{"Talk-to", null, "Bank"}, false));
		assertFalse("no actions", CombatWatch.counts("Goblin", new String[5], false));
		assertFalse("no actions at all", CombatWatch.counts("Goblin", null, false));
	}

	/** A pet or other follower and a random event are never a fight, whatever their actions. */
	@Test
	public void followersAndRandomEventsDoNotCount()
	{
		String[] attack = {"Attack"};
		assertFalse(CombatWatch.counts("Vet'ion jr.", attack, true));
		assertFalse(CombatWatch.counts("Drunken Dwarf", attack, false));
		assertTrue(CombatWatch.counts(null, attack, false));
	}
}
