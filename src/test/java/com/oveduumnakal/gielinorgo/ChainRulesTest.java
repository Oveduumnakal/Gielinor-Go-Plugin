/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** Checks the steps of a catch chain and the words for it. */
public class ChainRulesTest
{
	@Test
	public void theOddsGetBetterAtTenTwentyAndThirtyOne()
	{
		assertEquals(1, ChainRules.multiplier(0));
		assertEquals(1, ChainRules.multiplier(9));
		assertEquals(2, ChainRules.multiplier(10));
		assertEquals(2, ChainRules.multiplier(19));
		assertEquals(3, ChainRules.multiplier(20));
		assertEquals(3, ChainRules.multiplier(30));
		assertEquals(4, ChainRules.multiplier(31));
		assertEquals(4, ChainRules.multiplier(500));
	}

	@Test
	public void theNextStepIsNamedUntilThereIsNone()
	{
		assertEquals(10, ChainRules.nextStep(1));
		assertEquals(20, ChainRules.nextStep(10));
		assertEquals(31, ChainRules.nextStep(20));
		assertEquals(0, ChainRules.nextStep(31));
	}

	@Test
	public void theLineSaysTheOddsOnceTheyAreBetter()
	{
		assertEquals("Goblin chain: 4", ChainRules.line("Goblin", 4));
		assertEquals("Goblin chain: 14 (gilded x2)", ChainRules.line("Goblin", 14));
	}
}
