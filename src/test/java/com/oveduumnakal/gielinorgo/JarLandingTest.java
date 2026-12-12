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
	public void aJarTheCreatureGetsOutOfRocksLikeACatchStrugglesThenTipsOver()
	{
		CatchOutcome fled = CatchOutcome.FLED;
		assertEquals(TargetScript.FLED_END - TargetScript.LAND, JarLanding.ticks(fled));
		for (int since = 0; since < JarLanding.ROCK_CAUGHT; since++)
		{
			double caught = JarLanding.tilt(CatchOutcome.CAUGHT, since);
			assertEquals("rocks as a catch does", caught, JarLanding.tilt(fled, since), 1e-12);
		}

		double early = 0;
		double late = 0;
		int held = JarLanding.OUT - JarLanding.ROCK_CAUGHT;
		for (int since = JarLanding.ROCK_CAUGHT; since < JarLanding.OUT; since++)
		{
			double lean = Math.abs(JarLanding.tilt(fled, since));
			if (since < JarLanding.ROCK_CAUGHT + held / 2)
				early = Math.max(early, lean);
			else
				late = Math.max(late, lean);
		}

		assertTrue("struggles harder and harder", late > early && early > 0);
		assertEquals(Math.PI / 2, JarLanding.tilt(fled, JarLanding.OUT + 20), 1e-9);
		assertEquals(1.0, JarLanding.opacity(fled, JarLanding.OUT), 0);
		assertEquals(0.0, JarLanding.opacity(fled, JarLanding.ticks(fled)), 0);
		assertEquals("no burst", -1.0, JarLanding.burst(fled, JarLanding.ROCK_CAUGHT + 1), 0);
		assertEquals("no cracks", -1.0, JarLanding.crack(fled, JarLanding.OUT - 2), 0);
		assertEquals("no shards", -1.0, JarLanding.shatter(fled, JarLanding.OUT), 0);
	}

	@Test
	public void aJarTheCreatureBreaksOutOfRocksLikeACatchShakesHardCracksAndShatters()
	{
		CatchOutcome freed = CatchOutcome.BROKE_FREE;
		assertEquals(JarLanding.OUT + JarLanding.SHATTER_TICKS, JarLanding.ticks(freed));
		for (int since = 0; since < JarLanding.ROCK_CAUGHT; since++)
		{
			double caught = JarLanding.tilt(CatchOutcome.CAUGHT, since);
			assertEquals("rocks as a catch does", caught, JarLanding.tilt(freed, since), 1e-12);
		}

		double fled = 0;
		double broke = 0;
		for (int since = JarLanding.ROCK_CAUGHT; since < JarLanding.OUT; since++)
		{
			fled = Math.max(fled, Math.abs(JarLanding.tilt(CatchOutcome.FLED, since)));
			broke = Math.max(broke, Math.abs(JarLanding.tilt(freed, since)));
		}

		assertTrue("shakes harder than a jar the creature slips out of", broke > fled);
		int first = JarLanding.ROCK_CAUGHT + JarLanding.CRACK_FROM;
		assertEquals(-1.0, JarLanding.crack(freed, first - 1), 0);
		assertEquals(0.0, JarLanding.crack(freed, first), 0);
		assertTrue(JarLanding.crack(freed, JarLanding.OUT - 1) > 0.9);
		int out = TargetScript.OUT_TICK - TargetScript.LAND;
		assertEquals("breaks as the creature pops back out", out, JarLanding.OUT);
		assertEquals(1.0, JarLanding.opacity(freed, JarLanding.OUT - 1), 0);
		assertEquals("the whole jar is gone once it breaks", 0.0, JarLanding.opacity(freed, JarLanding.OUT), 0);
		assertEquals(0.0, JarLanding.shatter(freed, JarLanding.OUT), 0);
	}

	@Test
	public void everyBreakShakesAndCracksItsOwnWayButBreaksAsTheCreaturePopsOut()
	{
		CatchOutcome freed = CatchOutcome.BROKE_FREE;
		boolean[] shakes = new boolean[JarLanding.SHAKES_MOST + 1];
		boolean[] starts = new boolean[JarLanding.CRACK_LATEST + 1];
		for (long seed = 1; seed <= 200; seed++)
		{
			int from = JarLanding.ROCK_CAUGHT + JarLanding.crackFrom(seed);
			shakes[JarLanding.shakes(seed)] = true;
			starts[JarLanding.crackFrom(seed)] = true;
			assertEquals(-1.0, JarLanding.crack(freed, from - 1, seed), 0);
			assertEquals(0.0, JarLanding.crack(freed, from, seed), 0);
			assertTrue(JarLanding.crack(freed, JarLanding.OUT - 1, seed) > 0.85);
			assertEquals(-1.0, JarLanding.crack(freed, JarLanding.OUT, seed), 0);
			assertEquals(0.0, JarLanding.tilt(freed, JarLanding.OUT, seed), 0);
		}

		for (int n = JarLanding.SHAKES; n <= JarLanding.SHAKES_MOST; n++)
			assertTrue("shakes " + n + " times on some breaks", shakes[n]);

		assertTrue("some crack at once", starts[0]);
		assertTrue("some hold out", starts[JarLanding.CRACK_LATEST]);
		assertEquals(JarLanding.tilt(CatchOutcome.CAUGHT, 9), JarLanding.tilt(CatchOutcome.CAUGHT, 9, 77), 0);
		assertEquals(-1.0, JarLanding.shatter(freed, JarLanding.ticks(freed)), 0);
		assertEquals("no burst", -1.0, JarLanding.burst(freed, JarLanding.OUT + 5), 0);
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
