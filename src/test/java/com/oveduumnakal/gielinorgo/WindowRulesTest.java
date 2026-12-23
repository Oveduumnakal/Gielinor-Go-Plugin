/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks when the painted window may open, why it closes, and when its Storage tab can be chosen. */
public class WindowRulesTest
{
	@Test
	public void aBattleIsOnWhenAnySceneOrDirectorIsOn()
	{
		assertFalse(WindowRules.battleOn(false, false, false));
		assertTrue(WindowRules.battleOn(true, false, false));
		assertTrue(WindowRules.battleOn(false, true, false));
		assertTrue(WindowRules.battleOn(false, false, true));
	}

	@Test
	public void theJarRingsOnlyForANewPlayerWhoHasNotOpenedTheWindow()
	{
		assertTrue(WindowRules.rings(true, false, false));
		assertFalse(WindowRules.rings(true, true, false));
		assertFalse(WindowRules.rings(true, false, true));
		assertFalse(WindowRules.rings(false, false, false));
	}

	@Test
	public void opensOnlyWhenLoadedAndNoBattleIsOn()
	{
		assertTrue(WindowRules.mayOpen(false, true));
		assertFalse(WindowRules.mayOpen(true, true));
		assertFalse(WindowRules.mayOpen(false, false));
		assertFalse(WindowRules.mayOpen(true, false));
	}

	@Test
	public void everyClosedCombinationIsRefused()
	{
		for (int bits = 0; bits < 4; bits++)
		{
			boolean battle = (bits & 1) != 0;
			boolean loaded = (bits & 2) != 0;
			boolean fine = loaded && !battle;

			assertEquals("battle " + battle + " loaded " + loaded, fine, WindowRules.mayOpen(battle, loaded));
			assertEquals(fine, WindowRules.blockedNotice(battle, loaded) == null);
		}
	}

	@Test
	public void theBlockedNoticeNamesTheReason()
	{
		assertEquals(NoticeMessage.LOADING, WindowRules.blockedNotice(false, false));
		assertEquals(NoticeMessage.LOADING, WindowRules.blockedNotice(true, false));
		assertEquals(NoticeMessage.BLOCKED_BATTLE, WindowRules.blockedNotice(true, true));
		assertNull(WindowRules.blockedNotice(false, true));
	}

	@Test
	public void theClosedNoticeNamesTheReasonAndABattleWins()
	{
		assertEquals(NoticeMessage.CLOSED_COMBAT, WindowRules.closedNotice(true, false));
		assertEquals(NoticeMessage.CLOSED_BATTLE, WindowRules.closedNotice(false, true));
		assertEquals(NoticeMessage.CLOSED_BATTLE, WindowRules.closedNotice(true, true));
		assertNull(WindowRules.closedNotice(false, false));
	}

	@Test
	public void storageFollowsTheTeamSwapRule()
	{
		assertFalse(WindowRules.storageEnabled(false, false));
		assertTrue(WindowRules.storageEnabled(true, false));
		assertTrue(WindowRules.storageEnabled(false, true));
		assertTrue(WindowRules.storageEnabled(true, true));

		for (int bits = 0; bits < 4; bits++)
		{
			boolean city = (bits & 1) != 0;
			boolean bank = (bits & 2) != 0;
			assertEquals(TeamSwapRule.allowed(city, bank, false), WindowRules.storageEnabled(city, bank));
		}
	}

	@Test
	public void aDeferredResultWaitsForTheSceneAndTheLines()
	{
		assertFalse(WindowRules.deferredDue(10, 300, true, true, false));
		assertFalse(WindowRules.deferredDue(10, 300, false, false, false));
		assertTrue(WindowRules.deferredDue(10, 300, false, true, false));
	}

	@Test
	public void aDeferredResultIsWrittenAsSoonAsTheWildCreatureIsDown()
	{
		assertTrue(WindowRules.deferredDue(10, 300, true, false, true));
	}

	@Test
	public void aDeferredResultIsWrittenAfterTheLimitEvenIfTheSceneNeverEnds()
	{
		assertFalse(WindowRules.deferredDue(300, 300, true, false, false));
		assertTrue(WindowRules.deferredDue(301, 300, true, false, false));
	}
}
