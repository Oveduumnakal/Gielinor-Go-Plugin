/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.EnumSet;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The chart's order must agree with the battle rules, or its arrows would point the wrong way. */
public class StyleChartTest
{
	@Test
	public void eachStyleBeatsTheTwoThatFollowItClockwise()
	{
		CombatType[] order = StyleChart.CLOCKWISE;
		EnumSet<CombatType> seen = EnumSet.noneOf(CombatType.class);
		for (int i = 0; i < order.length; i++)
		{
			seen.add(order[i]);
			assertTrue(order[i].beats(order[(i + 1) % order.length]));
			assertTrue(order[i].beats(order[(i + 2) % order.length]));
		}

		assertEquals(EnumSet.allOf(CombatType.class), seen);
	}
}
