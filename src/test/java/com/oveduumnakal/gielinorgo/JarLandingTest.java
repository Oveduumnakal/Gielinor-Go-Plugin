/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks what a thrown jar does on the ground once it lands. */
public class JarLandingTest
{
	@Test
	public void aCaughtJarRocksWhileTheCreatureShrinksThenBursts()
	{
		assertEquals(TargetScript.CAUGHT_END - TargetScript.LAND, JarLanding.ROCK_CAUGHT);
		assertEquals(JarLanding.ROCK_CAUGHT + JarLanding.BURST_TICKS, JarLanding.ticks(CatchOutcome.CAUGHT));
		assertEquals(-1.0, JarLanding.burst(CatchOutcome.CAUGHT, JarLanding.ROCK_CAUGHT - 1), 0);
		assertEquals(0.0, JarLanding.burst(CatchOutcome.CAUGHT, JarLanding.ROCK_CAUGHT), 0);
		assertTrue(JarLanding.burst(CatchOutcome.CAUGHT, JarLanding.ticks(CatchOutcome.CAUGHT) - 1) < 1);
		assertEquals(-1.0, JarLanding.burst(CatchOutcome.CAUGHT, JarLanding.ticks(CatchOutcome.CAUGHT)), 0);
	}

	@Test
	public void aCaughtJarRocksTwiceAndSettlesUpright()
	{
		int crossings = 0;
		double last = JarLanding.tilt(CatchOutcome.CAUGHT, 1);
		double widest = 0;
		for (int since = 2; since < JarLanding.ROCK_CAUGHT; since++)
		{
			double now = JarLanding.tilt(CatchOutcome.CAUGHT, since);
			if (Math.signum(now) != Math.signum(last) && now != 0)
				crossings++;

			widest = Math.max(widest, Math.abs(now));
			last = now;
		}

		assertEquals("two rocks each way", 3, crossings);
		assertTrue(widest <= JarLanding.TILT);
		assertTrue(widest > JarLanding.TILT / 2);
		assertEquals(0.0, JarLanding.tilt(CatchOutcome.CAUGHT, 0), 1e-9);
		assertEquals(0.0, JarLanding.tilt(CatchOutcome.CAUGHT, JarLanding.ROCK_CAUGHT), 0);
	}

	@Test
	public void aJarTheCreatureRunsFromRocksOnceAndFades()
	{
		CatchOutcome fled = CatchOutcome.FLED;
		assertEquals(JarLanding.ROCK_FREED + JarLanding.FADE_FREED, JarLanding.ticks(fled));
		assertEquals(TargetScript.ACT_DELAY, JarLanding.ROCK_FREED);
		assertTrue(JarLanding.tilt(fled, JarLanding.ROCK_FREED / 4) > 0);
		assertTrue(JarLanding.tilt(fled, JarLanding.ROCK_FREED * 3 / 4) < 0);
		assertEquals(0.0, JarLanding.tilt(fled, JarLanding.ROCK_FREED), 0);
		assertEquals(1.0, JarLanding.opacity(fled, JarLanding.ROCK_FREED), 0);
		assertEquals(0.0, JarLanding.opacity(fled, JarLanding.ticks(fled)), 0);
		assertEquals("no burst", -1.0, JarLanding.burst(fled, JarLanding.ROCK_FREED + 1), 0);
		assertEquals("no cracks", -1.0, JarLanding.crack(fled, JarLanding.ROCK_FREED / 2), 0);
		assertEquals("no shards", -1.0, JarLanding.shatter(fled, JarLanding.ROCK_FREED), 0);
	}

	@Test
	public void aJarTheCreatureBreaksOutOfShakesCracksAndShatters()
	{
		CatchOutcome freed = CatchOutcome.BROKE_FREE;
		assertEquals(JarLanding.ROCK_FREED + JarLanding.SHATTER_TICKS, JarLanding.ticks(freed));
		double early = Math.abs(JarLanding.tilt(freed, JarLanding.ROCK_FREED / 8));
		double late = Math.abs(JarLanding.tilt(freed, JarLanding.ROCK_FREED * 5 / 8));
		assertTrue("the shake grows", late > early);
		assertEquals(-1.0, JarLanding.crack(freed, JarLanding.CRACK_FROM - 1), 0);
		assertEquals(0.0, JarLanding.crack(freed, JarLanding.CRACK_FROM), 0);
		assertTrue(JarLanding.crack(freed, JarLanding.ROCK_FREED - 1) > 0.9);
		int attack = TargetScript.ACT_TICK - TargetScript.LAND;
		assertEquals("breaks as the creature attacks", attack, JarLanding.ROCK_FREED);
		assertEquals(1.0, JarLanding.opacity(freed, JarLanding.ROCK_FREED - 1), 0);
		assertEquals("the whole jar is gone once it breaks", 0.0, JarLanding.opacity(freed, JarLanding.ROCK_FREED), 0);
		assertEquals(0.0, JarLanding.shatter(freed, JarLanding.ROCK_FREED), 0);
	}

	@Test
	public void everyBreakShakesAndCracksItsOwnWayButBreaksAsTheCreatureAttacks()
	{
		CatchOutcome freed = CatchOutcome.BROKE_FREE;
		boolean[] shakes = new boolean[JarLanding.SHAKES_MOST + 1];
		boolean[] starts = new boolean[JarLanding.CRACK_LATEST + 1];
		for (long seed = 1; seed <= 200; seed++)
		{
			int from = JarLanding.crackFrom(seed);
			shakes[JarLanding.shakes(seed)] = true;
			starts[from] = true;
			assertEquals(-1.0, JarLanding.crack(freed, from - 1, seed), 0);
			assertEquals(0.0, JarLanding.crack(freed, from, seed), 0);
			assertTrue(JarLanding.crack(freed, JarLanding.ROCK_FREED - 1, seed) > 0.85);
			assertEquals(-1.0, JarLanding.crack(freed, JarLanding.ROCK_FREED, seed), 0);
			assertEquals(0.0, JarLanding.tilt(freed, JarLanding.ROCK_FREED, seed), 0);
		}

		for (int n = JarLanding.SHAKES; n <= JarLanding.SHAKES_MOST; n++)
			assertTrue("shakes " + n + " times on some breaks", shakes[n]);

		assertTrue("some crack at once", starts[0]);
		assertTrue("some hold out", starts[JarLanding.CRACK_LATEST]);
		assertEquals(JarLanding.tilt(CatchOutcome.CAUGHT, 9), JarLanding.tilt(CatchOutcome.CAUGHT, 9, 77), 0);
		assertEquals(-1.0, JarLanding.shatter(freed, JarLanding.ticks(freed)), 0);
		assertEquals("no burst", -1.0, JarLanding.burst(freed, JarLanding.ROCK_FREED + 5), 0);
	}

	@Test
	public void aCaughtJarStaysSolidUntilTheEndOfItsBurst()
	{
		int end = JarLanding.ticks(CatchOutcome.CAUGHT);
		assertEquals(1.0, JarLanding.opacity(CatchOutcome.CAUGHT, 0), 0);
		assertEquals(1.0, JarLanding.opacity(CatchOutcome.CAUGHT, end - JarLanding.FADE_CAUGHT), 0);
		assertEquals(0.5, JarLanding.opacity(CatchOutcome.CAUGHT, end - JarLanding.FADE_CAUGHT / 2), 1e-9);
		assertEquals(0.0, JarLanding.opacity(CatchOutcome.CAUGHT, end), 0);
	}

	@Test
	public void noJarStandsWhenNoneWasThrown()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.NO_JARS, CatchOutcome.FULL, CatchOutcome.LOCKED})
		{
			assertEquals(0, JarLanding.ticks(outcome));
			assertEquals(0.0, JarLanding.tilt(outcome, 5), 0);
			assertEquals(0.0, JarLanding.opacity(outcome, 0), 0);
		}
	}
}
