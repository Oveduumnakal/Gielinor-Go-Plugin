/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/** The rules for what can be pinned to the tracker. */
public class PinRulesTest
{
	private static final TrackerView.Kind EGG = TrackerView.Kind.EGG;
	private static final TrackerView.Kind TASK = TrackerView.Kind.TASK;

	@Test
	public void eachBoxHoldsFivePins()
	{
		assertNull(PinRules.canPin(EGG, 0, false, false));
		assertNull(PinRules.canPin(EGG, 4, false, false));
		assertEquals("Pinned eggs are full (5)", PinRules.canPin(EGG, 5, false, false));
		assertEquals("Pinned eggs are full (5)", PinRules.canPin(EGG, 6, false, false));
		assertNull(PinRules.canPin(TASK, 4, false, false));
		assertEquals("Pinned tasks are full (5)", PinRules.canPin(TASK, 5, false, false));
	}

	@Test
	public void unpinningIsAlwaysAllowed()
	{
		assertNull(PinRules.canPin(EGG, 5, true, false));
		assertNull(PinRules.canPin(TASK, 5, true, true));
	}

	@Test
	public void aFinishedTaskCannotBePinned()
	{
		assertEquals("Already done", PinRules.canPin(TASK, 0, false, true));
		assertNotNull(PinRules.canPin(TASK, 5, false, true));
	}

	@Test
	public void theDoneLineStaysForFourSeconds()
	{
		assertEquals(4000L, PinRules.DONE_HOLD_MS);
		assertEquals(5, PinRules.MAX_PINS);
	}
}
