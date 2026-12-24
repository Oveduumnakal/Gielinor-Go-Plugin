/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Checks the example window beside the theme and animation buttons of the intro, and where they all sit. */
public class LookDemoTest
{
	@Test
	public void theExampleOpensRestsClosesAndStartsOver()
	{
		for (WindowAnimation how : new WindowAnimation[] {WindowAnimation.SHARD, WindowAnimation.SKETCH})
		{
			long opens = how.slowestMs();
			long closes = Math.round(ShellMotion.FOLD_SHARE * opens);
			long round = opens + LookDemo.REST_MS + closes + LookDemo.GAP_MS;
			assertEquals(0.0, LookDemo.at(MotionMode.FULL, how, 0).built, 0.01);
			assertEquals(0.5, LookDemo.at(MotionMode.FULL, how, opens / 2).built, 0.01);
			assertEquals(1.0, LookDemo.at(MotionMode.FULL, how, opens + 10).built, 0.0);
			assertTrue(LookDemo.at(MotionMode.FULL, how, opens + LookDemo.REST_MS + closes / 2).built < 0.6);
			assertEquals("gone between two openings", 0.0, LookDemo.at(MotionMode.FULL, how, round - 10).alpha, 0.0);
			assertEquals(0.5, LookDemo.at(MotionMode.FULL, how, round + opens / 2).built, 0.01);
		}
	}

	@Test
	public void smoothFadesAndNothingMovesWhenThingsMayNot()
	{
		ShellMotion.Frame half = LookDemo.at(MotionMode.FULL, WindowAnimation.SMOOTH, WindowTimes.OPEN / 3);
		assertEquals(1.0, half.built, 0.0);
		assertTrue(half.alpha > 0 && half.alpha < 1);
		for (MotionMode still : new MotionMode[] {MotionMode.REDUCED, MotionMode.OFF})
		{
			for (long ms = 0; ms < 4_000; ms += 100)
			{
				ShellMotion.Frame frame = LookDemo.at(still, WindowAnimation.SKETCH, ms);
				assertEquals(1.0, frame.built, 0.0);
				assertEquals(1.0, frame.alpha, 0.0);
			}
		}
	}

	@Test
	public void thePointerShowsAnAnimationWithoutPickingIt()
	{
		assertEquals(WindowAnimation.SKETCH, IntroChoices.lit(IntroPage.optionId(5), WindowAnimation.SHARD));
		assertEquals(WindowAnimation.SHARD, IntroChoices.lit(IntroPage.optionId(2), WindowAnimation.SHARD));
		assertEquals(WindowAnimation.SHARD, IntroChoices.lit(null, WindowAnimation.SHARD));
	}

	@Test
	public void theButtonsAndTheExampleFitTheStageWithoutTouching()
	{
		for (int[] size : new int[][] {{500, 190}, {620, 250}, {720, 318}, {1300, 620}})
		{
			Rectangle stage = new Rectangle(10, 40, size[0], size[1]);
			WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, size[0] / 620.0);
			List<Rectangle> boxes = IntroChoices.looks(style, stage);
			assertEquals(6, boxes.size());
			for (int i = 0; i < boxes.size(); i++)
			{
				assertTrue("button " + i + " at " + size[0], stage.contains(boxes.get(i)));
				if (i > 0)
					assertTrue(boxes.get(i).y >= boxes.get(i - 1).y + boxes.get(i - 1).height);
			}

			Rectangle room = IntroChoices.lookRoom(style, stage);
			Rectangle window = LookDemo.window(style, room);
			assertTrue(stage.contains(window));
			assertTrue(window.x >= boxes.get(0).x + boxes.get(0).width);
			assertTrue("wide enough to see", window.width > size[0] / 3);
		}
	}
}
