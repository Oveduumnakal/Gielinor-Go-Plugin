/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.EnumSet;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The chart's order must agree with the battle rules, and it picks out each style in turn. */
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

	@Test
	public void eachStyleIsPickedOutForASecondInTurn()
	{
		for (int i = 0; i < StyleChart.CLOCKWISE.length; i++)
			assertEquals(i, StyleChart.picked(i * StyleChart.TURN_MS + 500, MotionMode.FULL));

		assertEquals(0, StyleChart.picked(StyleChart.CLOCKWISE.length * StyleChart.TURN_MS, MotionMode.FULL));
		assertEquals(-1, StyleChart.picked(1500, MotionMode.REDUCED));
	}
}
