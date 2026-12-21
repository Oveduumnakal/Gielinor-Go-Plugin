/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the timing of what the creature does when a jar lands on it. */
public class TargetScriptTest
{
	private static final CatchOutcome[] REACTING =
		{CatchOutcome.CAUGHT, CatchOutcome.BROKE_FREE, CatchOutcome.FLED};

	@Test
	public void nothingIsHiddenBeforeTheJarLands()
	{
		for (CatchOutcome outcome : REACTING)
		{
			for (int age = 0; age < TargetScript.LAND; age++)
			{
				assertFalse(outcome + " " + age, TargetScript.hidden(outcome, age));
				assertFalse(outcome + " " + age, TargetScript.copyShown(outcome, age));
				assertEquals(TargetScript.Step.NONE, TargetScript.stepAt(outcome, age));
			}

			assertTrue(outcome.toString(), TargetScript.hidden(outcome, TargetScript.LAND));
			assertTrue(outcome.toString(), TargetScript.copyShown(outcome, TargetScript.LAND));
		}
	}

	@Test
	public void theCreatureFlinchesAtTheLanding()
	{
		for (CatchOutcome outcome : REACTING)
			assertEquals(TargetScript.Step.HIT, TargetScript.stepAt(outcome, TargetScript.LAND));
	}

	@Test
	public void theSecondActIsTheRightOne()
	{
		assertEquals(TargetScript.LAND + 20, TargetScript.ACT_TICK);
		assertEquals(TargetScript.Step.NONE, TargetScript.stepAt(CatchOutcome.BROKE_FREE, TargetScript.ACT_TICK));
		int at = TargetScript.ATTACK_TICK;
		assertEquals("attacks once it has popped back out", TargetScript.OUT_TICK + TargetScript.POP_OUT_TICKS, at);
		assertEquals(TargetScript.Step.ATTACK, TargetScript.stepAt(CatchOutcome.BROKE_FREE, at));
		assertEquals(TargetScript.Step.NONE, TargetScript.stepAt(CatchOutcome.CAUGHT, at));
		assertEquals(TargetScript.Step.NONE, TargetScript.stepAt(CatchOutcome.FLED, at));
		assertEquals(TargetScript.Turn.TO_PLAYER, TargetScript.turnOf(CatchOutcome.BROKE_FREE));
		assertEquals(TargetScript.Turn.AWAY, TargetScript.turnOf(CatchOutcome.FLED));
		assertEquals(TargetScript.Turn.NONE, TargetScript.turnOf(CatchOutcome.CAUGHT));
		assertEquals(TargetScript.Step.NONE, TargetScript.stepAt(CatchOutcome.BROKE_FREE, at + 1));
	}

	@Test
	public void aCaughtCreatureShrinksFromOneToNothingWithoutGrowing()
	{
		assertEquals(1.0, TargetScript.size(CatchOutcome.CAUGHT, TargetScript.LAND), 0.0);
		assertEquals(1.0, TargetScript.size(CatchOutcome.CAUGHT, TargetScript.ACT_TICK), 0.0);
		assertEquals(0.0, TargetScript.size(CatchOutcome.CAUGHT, TargetScript.CAUGHT_END), 0.0);
		double last = 1.0;
		for (int age = 0; age <= TargetScript.CAUGHT_END + 10; age++)
		{
			double size = TargetScript.size(CatchOutcome.CAUGHT, age);
			assertTrue("age " + age, size <= last && size >= 0.0);
			last = size;
		}

		assertEquals(25, TargetScript.SHRINK_TICKS);
		assertEquals(TargetScript.LAND + 45, TargetScript.CAUGHT_END);
	}

	@Test
	public void aCaughtCreatureHandsOverToTheVanishAtTheEnd()
	{
		assertTrue(TargetScript.hidden(CatchOutcome.CAUGHT, TargetScript.CAUGHT_END - 1));
		assertFalse(TargetScript.hidden(CatchOutcome.CAUGHT, TargetScript.CAUGHT_END));
		assertTrue(TargetScript.done(CatchOutcome.CAUGHT, TargetScript.CAUGHT_END));
		assertFalse(TargetScript.copyShown(CatchOutcome.CAUGHT, TargetScript.CAUGHT_END));
	}

	@Test
	public void aFleeingCreatureFadesWithoutRisingAndRunsThreeTiles()
	{
		assertEquals(1.0, TargetScript.opacity(CatchOutcome.FLED, TargetScript.ACT_TICK), 0.0);
		assertEquals(0.0, TargetScript.opacity(CatchOutcome.FLED, TargetScript.FLED_END), 0.0);
		assertEquals(0.0, TargetScript.runTiles(CatchOutcome.FLED, TargetScript.ACT_TICK), 0.0);
		assertEquals(4.0, TargetScript.runTiles(CatchOutcome.FLED, TargetScript.FLED_END), 1e-9);
		assertEquals(4.0, TargetScript.runTiles(CatchOutcome.FLED, TargetScript.FLED_END + 50), 1e-9);
		double opacity = 1.0;
		double run = 0.0;
		for (int age = 0; age <= TargetScript.FLED_END + 10; age++)
		{
			double now = TargetScript.opacity(CatchOutcome.FLED, age);
			double ran = TargetScript.runTiles(CatchOutcome.FLED, age);
			assertTrue("age " + age, now <= opacity && ran >= run && ran <= 4.0);
			opacity = now;
			run = ran;
		}

		assertEquals(TargetScript.DASH_TICK + TargetScript.RUN_TICKS, TargetScript.FLED_END);
	}

	@Test
	public void aCreatureThatBrokeFreeComesBackAtTheEnd()
	{
		CatchOutcome broke = CatchOutcome.BROKE_FREE;
		assertEquals(TargetScript.ATTACK_TICK + TargetScript.ATTACK_TICKS, TargetScript.BROKE_FREE_END);
		for (int age = 0; age <= TargetScript.CAUGHT_END; age++)
			assertEquals(TargetScript.size(CatchOutcome.CAUGHT, age), TargetScript.size(broke, age), 1e-12);

		assertEquals("in the jar", 0.0, TargetScript.size(broke, TargetScript.OUT_TICK - 1), 0.0);
		assertEquals(1.0, TargetScript.size(broke, TargetScript.ATTACK_TICK + 10), 0.0);
		assertEquals(1.0, TargetScript.opacity(broke, TargetScript.ATTACK_TICK + 10), 0.0);
	}

	@Test
	public void everyScriptReachesDone()
	{
		for (CatchOutcome outcome : REACTING)
		{
			assertFalse(outcome.toString(), TargetScript.done(outcome, TargetScript.LAND));
			assertTrue(outcome.toString(), TargetScript.done(outcome, TargetScript.end(outcome)));
			assertTrue(outcome.toString(), TargetScript.done(outcome, 100000));
			assertFalse(outcome.toString(), TargetScript.hidden(outcome, 100000));
		}
	}

	@Test
	public void throwsThatNeverHitHideNothing()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.NO_JARS, CatchOutcome.FULL})
		{
			for (int age = 0; age < 400; age++)
			{
				assertFalse(TargetScript.hidden(outcome, age));
				assertFalse(TargetScript.copyShown(outcome, age));
				assertEquals(TargetScript.Step.NONE, TargetScript.stepAt(outcome, age));
			}

			assertTrue(TargetScript.done(outcome, 0));
		}
	}

	@Test
	public void aFleeingCreatureStandsStartledThenDashesFasterAndFadesLate()
	{
		CatchOutcome fled = CatchOutcome.FLED;
		assertEquals(0.0, TargetScript.runTiles(fled, TargetScript.DASH_TICK), 0.0);
		assertEquals(1.0, TargetScript.opacity(fled, TargetScript.DASH_TICK), 0.0);
		int length = TargetScript.FLED_END - TargetScript.DASH_TICK;
		int quarter = TargetScript.DASH_TICK + length / 4;
		int last = TargetScript.FLED_END - length / 4;
		double early = TargetScript.runTiles(fled, quarter) - TargetScript.runTiles(fled, TargetScript.DASH_TICK);
		double late = TargetScript.runTiles(fled, TargetScript.FLED_END) - TargetScript.runTiles(fled, last);
		assertTrue("it speeds up", late > 2 * early);
		int halfway = TargetScript.DASH_TICK + length / 2;
		assertEquals("still solid halfway", 1.0, TargetScript.opacity(fled, halfway), 0.0);
		assertTrue(TargetScript.opacity(fled, last) < 1.0);
	}

	@Test
	public void aFleeingCreatureShrinksIntoTheJarLikeACatchThenPopsBackOut()
	{
		CatchOutcome fled = CatchOutcome.FLED;
		for (int age = 0; age <= TargetScript.CAUGHT_END; age++)
			assertEquals(TargetScript.size(CatchOutcome.CAUGHT, age), TargetScript.size(fled, age), 1e-12);

		assertEquals(0.0, TargetScript.size(fled, TargetScript.OUT_TICK - 1), 0);
		assertFalse("hidden in the jar", TargetScript.copyShown(fled, TargetScript.OUT_TICK - 1));
		assertTrue(TargetScript.size(fled, TargetScript.OUT_TICK + 2) > 0.5);
		assertEquals(1.0, TargetScript.size(fled, TargetScript.OUT_TICK + TargetScript.POP_OUT_TICKS), 0);
		assertTrue(TargetScript.copyShown(fled, TargetScript.DASH_TICK));
		assertEquals(TargetScript.OUT_TICK, TargetScript.turnTick(fled));
		assertEquals(TargetScript.OUT_TICK, TargetScript.turnTick(CatchOutcome.BROKE_FREE));
		assertTrue("the run starts after it is out", TargetScript.DASH_TICK > TargetScript.OUT_TICK);
	}

	@Test
	public void inAShardLookTheBodyIsHiddenWhileItsShardsStreamInAndWhileItIsInTheJar()
	{
		for (CatchOutcome outcome : REACTING)
		{
			assertEquals(1.0, TargetScript.shardSize(outcome, TargetScript.STREAM_TICK - 1), 0);
			assertEquals(0.0, TargetScript.shardSize(outcome, TargetScript.STREAM_TICK), 0);
			assertEquals(0.0, TargetScript.shardSize(outcome, TargetScript.OUT_TICK - 1), 0);
		}

		assertEquals("a caught creature stays in", 0.0, TargetScript.shardSize(CatchOutcome.CAUGHT,
			TargetScript.OUT_TICK + 5), 0);
		assertEquals("no pop: it is whole again as it rebuilds", 1.0, TargetScript.shardSize(CatchOutcome.BROKE_FREE,
			TargetScript.OUT_TICK), 0);
		assertEquals(1.0, TargetScript.shardSize(CatchOutcome.FLED, TargetScript.FLED_END - 1), 0);
		assertEquals("a throw that touches nothing", 1.0, TargetScript.shardSize(CatchOutcome.NO_JARS, 70), 0);
	}

	@Test
	public void theShardsStreamInHalfAgainAsLongAsTheShrinkAndEndWithIt()
	{
		assertEquals(Math.round(TargetScript.SHRINK_TICKS * 1.5), TargetScript.STREAM_TICKS);
		assertTrue("the jar has landed first", TargetScript.STREAM_TICK > TargetScript.LAND);
		assertEquals(TargetScript.CAUGHT_END, TargetScript.STREAM_TICK + TargetScript.STREAM_TICKS);
		for (CatchOutcome outcome : REACTING)
		{
			assertEquals(-1.0, TargetScript.stream(outcome, TargetScript.STREAM_TICK - 1), 0);
			assertEquals(0.0, TargetScript.stream(outcome, TargetScript.STREAM_TICK), 0);
			assertEquals(0.5, TargetScript.stream(outcome, TargetScript.STREAM_TICK + TargetScript.STREAM_TICKS / 2),
				0.05);
			assertEquals(-1.0, TargetScript.stream(outcome, TargetScript.CAUGHT_END), 0);
		}

		assertEquals(-1.0, TargetScript.stream(CatchOutcome.NO_JARS, TargetScript.STREAM_TICK), 0);
	}

	@Test
	public void aCreatureThatGetsAwayRebuildsAsItComesOutAndAFleeingOneUnbuildsToTheEndOfItsRun()
	{
		for (int age = 0; age <= TargetScript.FLED_END; age++)
		{
			assertEquals(age == TargetScript.OUT_TICK, TargetScript.rebuildsAt(CatchOutcome.BROKE_FREE, age));
			assertEquals(age == TargetScript.OUT_TICK, TargetScript.rebuildsAt(CatchOutcome.FLED, age));
			assertFalse(TargetScript.rebuildsAt(CatchOutcome.CAUGHT, age));
			assertEquals(age == TargetScript.UNBUILD_TICK, TargetScript.unbuildsAt(CatchOutcome.FLED, age));
			assertFalse(TargetScript.unbuildsAt(CatchOutcome.BROKE_FREE, age));
		}

		assertEquals("half again as long as the fade",
			Math.round(TargetScript.RUN_TICKS * (1.0 - TargetScript.FADE_FROM) * 1.5), TargetScript.UNBUILD_TICKS);
		assertTrue("it starts once the run has", TargetScript.UNBUILD_TICK > TargetScript.DASH_TICK);
		assertEquals("and ends with the run", TargetScript.FLED_END,
			TargetScript.UNBUILD_TICK + TargetScript.UNBUILD_TICKS);
		assertTrue("the rebuild is done before a fleeing creature unbuilds",
			TargetScript.OUT_TICK + TargetScript.REBUILD_TICKS < TargetScript.UNBUILD_TICK);
	}
}
