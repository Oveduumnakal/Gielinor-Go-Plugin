/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks what the body does when a jar lands on it, for a lying and a standing start. */
public class BodyCatchTest
{
	@Test
	public void aFarThrowMakesTheWholeSceneWaitForTheJar()
	{
		BodyCatch scene = new BodyCatch(CatchOutcome.CAUGHT, false, false, 20);
		for (int i = 0; i < TargetScript.LAND; i++)
			scene.tick();

		assertEquals(TargetScript.Step.NONE, scene.step());
		for (int i = 0; i < 20; i++)
			scene.tick();

		assertEquals(TargetScript.Step.HIT, scene.step());
		assertEquals(1.0, scene.size(), 0.0);
		for (int i = scene.age(); i < TargetScript.CAUGHT_END + 19; i++)
			scene.tick();

		assertFalse(scene.removesBody());
		scene.tick();
		assertTrue(scene.removesBody());
	}

	private static BodyCatch at(CatchOutcome outcome, boolean lying, int age)
	{
		BodyCatch scene = new BodyCatch(outcome, lying);
		for (int i = 0; i < age; i++)
			scene.tick();

		return scene;
	}

	@Test
	public void aBeatenCreatureThatBreaksFreeDoesNotGetUp()
	{
		BodyCatch scene = new BodyCatch(CatchOutcome.BROKE_FREE, true, true);
		for (int age = 0; age <= TargetScript.end(CatchOutcome.BROKE_FREE); age++)
		{
			assertFalse(scene.getsUp());
			assertEquals(TargetScript.Step.NONE, scene.step());
			assertEquals(TargetScript.Turn.NONE, scene.turn());
			scene.tick();
		}
	}

	@Test
	public void aStandingCreatureFlinchesAtTheLanding()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.CAUGHT, CatchOutcome.BROKE_FREE,
			CatchOutcome.FLED})
			assertEquals(TargetScript.Step.HIT, at(outcome, false, TargetScript.LAND).step());
	}

	@Test
	public void aLyingCreatureDoesNotFlinch()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.CAUGHT, CatchOutcome.BROKE_FREE,
			CatchOutcome.FLED})
			for (int age = 0; age <= TargetScript.CAUGHT_END; age++)
				assertFalse(outcome + " " + age, at(outcome, true, age).step() == TargetScript.Step.HIT);
	}

	@Test
	public void aLyingCreatureThatBreaksFreeGetsUpAsItPopsOutThenAttacks()
	{
		BodyCatch scene = at(CatchOutcome.BROKE_FREE, true, TargetScript.OUT_TICK);
		assertTrue(scene.getsUp());
		assertEquals(TargetScript.Turn.TO_PLAYER, scene.turn());
		assertEquals(TargetScript.Step.ATTACK, at(CatchOutcome.BROKE_FREE, true, TargetScript.ATTACK_TICK).step());
		assertFalse(at(CatchOutcome.BROKE_FREE, true, TargetScript.ACT_TICK).getsUp());
		assertFalse(at(CatchOutcome.BROKE_FREE, true, TargetScript.OUT_TICK - 1).getsUp());
		assertFalse(at(CatchOutcome.BROKE_FREE, true, TargetScript.OUT_TICK + 1).getsUp());
	}

	@Test
	public void aLyingCreatureThatFleesGetsUpAndTurnsAwayAsItPopsBackOut()
	{
		assertFalse(at(CatchOutcome.FLED, true, TargetScript.ACT_TICK).getsUp());
		BodyCatch scene = at(CatchOutcome.FLED, true, TargetScript.OUT_TICK);
		assertTrue(scene.getsUp());
		assertEquals(TargetScript.Turn.AWAY, scene.turn());
	}

	@Test
	public void aStandingCreatureNeverNeedsToGetUp()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.CAUGHT, CatchOutcome.BROKE_FREE,
			CatchOutcome.FLED})
			for (int age = 0; age <= TargetScript.FLED_END; age++)
				assertFalse(at(outcome, false, age).getsUp());
	}

	@Test
	public void aLyingCaughtCreatureStaysDownAndShrinks()
	{
		for (int age = 0; age <= TargetScript.CAUGHT_END; age++)
		{
			BodyCatch scene = at(CatchOutcome.CAUGHT, true, age);
			assertFalse(scene.getsUp());
			assertEquals(TargetScript.Step.NONE, scene.step());
			assertEquals(TargetScript.Turn.NONE, scene.turn());
		}

		assertEquals(1.0, at(CatchOutcome.CAUGHT, true, TargetScript.ACT_TICK).size(), 0.0);
		assertEquals(0.0, at(CatchOutcome.CAUGHT, true, TargetScript.CAUGHT_END).size(), 0.0);
	}

	@Test
	public void theBodyIsRemovedForACaughtAndAFledCreature()
	{
		assertFalse(at(CatchOutcome.CAUGHT, true, TargetScript.CAUGHT_END - 1).removesBody());
		assertTrue(at(CatchOutcome.CAUGHT, true, TargetScript.CAUGHT_END).removesBody());
		assertFalse(at(CatchOutcome.FLED, false, TargetScript.FLED_END - 1).removesBody());
		assertTrue(at(CatchOutcome.FLED, false, TargetScript.FLED_END).removesBody());
		assertEquals(0.0, at(CatchOutcome.FLED, false, TargetScript.FLED_END).opacity(), 0.0);
		assertEquals(TargetScript.RUN_TILES, at(CatchOutcome.FLED, false, TargetScript.FLED_END).runTiles(), 0.0);
		assertFalse(at(CatchOutcome.CAUGHT, false, TargetScript.CAUGHT_END).standsAgain());
		assertFalse(at(CatchOutcome.FLED, false, TargetScript.FLED_END).standsAgain());
	}

	@Test
	public void aCreatureThatBrokeFreeStandsAgainOnce()
	{
		for (int age = 0; age < TargetScript.BROKE_FREE_END + 5; age++)
		{
			BodyCatch scene = at(CatchOutcome.BROKE_FREE, false, age);
			assertFalse(scene.removesBody());
			assertEquals(age == TargetScript.BROKE_FREE_END, scene.standsAgain());
		}
	}

	@Test
	public void onlyCaughtAndFledCreaturesAreGoneAfterTheScene()
	{
		assertTrue(BodyCatch.leavesHidden(CatchOutcome.CAUGHT));
		assertTrue(BodyCatch.leavesHidden(CatchOutcome.FLED));
		assertFalse(BodyCatch.leavesHidden(CatchOutcome.BROKE_FREE));
		assertFalse(BodyCatch.leavesHidden(CatchOutcome.NO_JARS));
		assertFalse(BodyCatch.leavesHidden(CatchOutcome.FULL));
	}

	@Test
	public void aResultThatThrowsNothingIsNotPlayed()
	{
		assertFalse(BodyCatch.plays(CatchOutcome.NO_JARS));
		assertFalse(BodyCatch.plays(CatchOutcome.FULL));
		assertTrue(BodyCatch.plays(CatchOutcome.CAUGHT));
		assertTrue(BodyCatch.plays(CatchOutcome.BROKE_FREE));
		assertTrue(BodyCatch.plays(CatchOutcome.FLED));
	}

	@Test
	public void theSceneRemembersWhetherTheBodyLay()
	{
		assertTrue(at(CatchOutcome.CAUGHT, true, 0).startedLying());
		assertFalse(at(CatchOutcome.CAUGHT, false, 0).startedLying());
	}

	private static BodyCatch shard(CatchOutcome outcome, boolean lying, boolean beaten)
	{
		return new BodyCatch(outcome, lying, beaten, 0, WindowAnimation.SHARD);
	}

	@Test
	public void inAShardLookTheBodyBreaksUpOnceRebuildsOnceAndUnbuildsOnce()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.CAUGHT, CatchOutcome.BROKE_FREE,
			CatchOutcome.FLED})
		{
			BodyCatch scene = shard(outcome, false, false);
			int streams = 0;
			int rebuilds = 0;
			int unbuilds = 0;
			for (int age = 0; age <= TargetScript.end(outcome); age++)
			{
				if (scene.streams())
				{
					streams++;
					assertEquals(TargetScript.STREAM_TICK, scene.age());
					assertEquals(0.0, scene.stream(), 0);
				}

				rebuilds += scene.rebuilds() ? 1 : 0;
				unbuilds += scene.unbuilds() ? 1 : 0;
				assertEquals(outcome + " " + age, 1.0, scene.opacity(), 0);
				scene.tick();
			}

			assertEquals(outcome.toString(), 1, streams);
			assertEquals(outcome.toString(), outcome == CatchOutcome.CAUGHT ? 0 : 1, rebuilds);
			assertEquals(outcome.toString(), outcome == CatchOutcome.FLED ? 1 : 0, unbuilds);
		}
	}

	@Test
	public void inAShardLookTheBodyKeepsItsSizeButIsHiddenInTheJar()
	{
		BodyCatch scene = shard(CatchOutcome.BROKE_FREE, false, false);
		for (int age = 0; age < TargetScript.STREAM_TICK; age++)
			scene.tick();

		assertEquals(0.0, scene.size(), 0);
		for (int age = scene.age(); age < TargetScript.OUT_TICK; age++)
			scene.tick();

		assertEquals("whole as it rebuilds, no pop", 1.0, scene.size(), 0);
		assertTrue(scene.rebuilds());
	}

	@Test
	public void aBeatenCreatureThatStaysDownPopsBackOutInAShardLook()
	{
		BodyCatch scene = shard(CatchOutcome.BROKE_FREE, true, true);
		for (int age = 0; age <= TargetScript.end(CatchOutcome.BROKE_FREE); age++)
		{
			assertFalse(scene.rebuilds());
			if (scene.age() >= TargetScript.OUT_TICK)
				assertEquals(TargetScript.size(CatchOutcome.BROKE_FREE, scene.age()), scene.size(), 0);

			scene.tick();
		}
	}

	@Test
	public void inSketchTheDrawingAloneTakesTheBodyInAndOutOfTheJar()
	{
		for (CatchOutcome outcome : new CatchOutcome[] {CatchOutcome.CAUGHT, CatchOutcome.BROKE_FREE,
			CatchOutcome.FLED})
		{
			BodyCatch scene = new BodyCatch(outcome, true, true, 0, WindowAnimation.SKETCH);
			int streams = 0;
			int rebuilds = 0;
			for (int age = 0; age <= TargetScript.end(outcome); age++)
			{
				streams += scene.streams() ? 1 : 0;
				rebuilds += scene.rebuilds() ? 1 : 0;
				boolean inJar = age >= TargetScript.CAUGHT_END && (age < TargetScript.OUT_TICK
					|| outcome == CatchOutcome.CAUGHT);
				assertEquals(outcome + " " + age, inJar ? 0.0 : 1.0, scene.size(), 0);
				assertEquals(outcome + " " + age, 1.0, scene.opacity(), 0);
				scene.tick();
			}

			assertEquals(outcome.toString(), 1, streams);
			assertEquals("a beaten one is drawn lying", outcome == CatchOutcome.CAUGHT ? 0 : 1, rebuilds);
		}
	}

	@Test
	public void withoutAShardLookNothingBreaksUp()
	{
		BodyCatch scene = new BodyCatch(CatchOutcome.FLED, false, false, 0);
		for (int age = 0; age <= TargetScript.end(CatchOutcome.FLED); age++)
		{
			assertFalse(scene.streams() || scene.rebuilds() || scene.unbuilds());
			assertEquals(-1.0, scene.stream(), 0);
			assertEquals(TargetScript.size(CatchOutcome.FLED, age), scene.size(), 0);
			scene.tick();
		}
	}

	@Test
	public void aFarThrowMakesTheShardsWaitForTheJar()
	{
		BodyCatch scene = new BodyCatch(CatchOutcome.CAUGHT, false, false, 12, WindowAnimation.SHARD);
		for (int age = 0; age < TargetScript.STREAM_TICK + 12; age++)
		{
			assertFalse(scene.streams());
			scene.tick();
		}

		assertTrue(scene.streams());
	}
}
