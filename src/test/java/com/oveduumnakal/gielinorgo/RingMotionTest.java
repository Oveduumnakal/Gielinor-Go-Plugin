/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks the jar's ringing: bursts of rocking with pulsing arcs on Full, still arcs on Reduced, nothing on Off. */
public class RingMotionTest
{
	private static final double EPSILON = 1e-9;

	/** A quarter of one wobble into the first burst, where the jar tips furthest so early on. */
	private static final long FIRST_TIP = RingMotion.BURST_MS / (4 * RingMotion.WOBBLES);

	@Test
	public void onFullTheJarRocksDuringABurstAndRestsAfter()
	{
		double mid = RingMotion.angle(MotionMode.FULL, RingMotion.BURST_MS / 2 + FIRST_TIP);
		assertTrue(Math.abs(mid) > Math.toRadians(RingMotion.MAX_DEGREES) * 0.9);
		assertEquals(0.0, RingMotion.angle(MotionMode.FULL, RingMotion.BURST_MS + 10), EPSILON);
		assertEquals(0.0, RingMotion.angle(MotionMode.FULL, RingMotion.PERIOD_MS - 1), EPSILON);
	}

	@Test
	public void theJarNeverTipsPastItsLimit()
	{
		double limit = Math.toRadians(RingMotion.MAX_DEGREES) + EPSILON;
		for (long t = 0; t < RingMotion.PERIOD_MS * 2; t += 7)
			assertTrue(Math.abs(RingMotion.angle(MotionMode.FULL, t)) <= limit);
	}

	@Test
	public void theRingingRepeatsEveryPeriod()
	{
		long t = RingMotion.BURST_MS / 3;
		assertEquals(RingMotion.angle(MotionMode.FULL, t),
			RingMotion.angle(MotionMode.FULL, t + 3 * RingMotion.PERIOD_MS), EPSILON);
	}

	@Test
	public void onReducedTheJarKeepsStillAndTheArcsShowSteadily()
	{
		for (long t = 0; t < RingMotion.PERIOD_MS; t += 100)
		{
			assertEquals(0.0, RingMotion.angle(MotionMode.REDUCED, t), EPSILON);
			assertEquals(RingMotion.STILL_STRENGTH, RingMotion.arcStrength(MotionMode.REDUCED, t, false), EPSILON);
			assertEquals(RingMotion.STILL_STRENGTH, RingMotion.arcStrength(MotionMode.REDUCED, t, true), EPSILON);
		}
	}

	@Test
	public void onOffNothingRings()
	{
		for (long t = 0; t < RingMotion.PERIOD_MS; t += 100)
		{
			assertEquals(0.0, RingMotion.angle(MotionMode.OFF, t), EPSILON);
			assertEquals(0.0, RingMotion.arcStrength(MotionMode.OFF, t, false), EPSILON);
			assertEquals(0.0, RingMotion.arcStrength(MotionMode.OFF, t, true), EPSILON);
		}
	}

	@Test
	public void theOuterArcLightsUpAfterTheInnerOne()
	{
		long early = (long) (RingMotion.BURST_MS * RingMotion.OUTER_LAG / 2);
		assertTrue(RingMotion.arcStrength(MotionMode.FULL, early, false) > 0.0);
		assertEquals(0.0, RingMotion.arcStrength(MotionMode.FULL, early, true), EPSILON);
		assertEquals(0.0, RingMotion.arcStrength(MotionMode.FULL, RingMotion.PERIOD_MS - 1, false), EPSILON);
	}

	@Test
	public void timeBeforeTheStartCountsAsTheStart()
	{
		assertEquals(RingMotion.angle(MotionMode.FULL, 0), RingMotion.angle(MotionMode.FULL, -500), EPSILON);
	}
}
