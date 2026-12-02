/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The script of the intro's battle demo, which of its two panels is in colour, and that every moment paints. */
public class BattleDemoTest
{
	@Test
	public void bothTypesStartByHoveringTheCopyAndClickingBattle()
	{
		for (boolean turnBased : new boolean[] {false, true})
		{
			BattleDemo.Frame hovering = BattleDemo.at(turnBased, 1200);
			assertEquals(BattleDemo.Spot.COPY, hovering.to);
			assertTrue(hovering.bubblesOut >= 0);
			BattleDemo.Frame clicking = BattleDemo.at(turnBased, 2150);
			assertEquals(BattleDemo.Spot.BATTLE_BUBBLE, clicking.to);
			assertTrue(clicking.clicking);
			assertEquals(0, clicking.step);
			assertTrue(BattleDemo.at(turnBased, 2500).bubblesBack >= 0);
		}
	}

	@Test
	public void anAutomaticBattleHasNoBattleBoxAndUsesTheBubblesOverTheCreature()
	{
		for (long t = 0; t < BattleDemo.LOOP_MS; t += 100)
			assertEquals(0.0, BattleDemo.at(false, t).box, 0.0);

		assertEquals(BattleDemo.Spot.ITEM_DOT, BattleDemo.at(false, BattleDemo.ITEM_CLICK).to);
		assertEquals(BattleDemo.Spot.SALVE_DOT, BattleDemo.at(false, BattleDemo.SALVE_CLICK).to);
		assertTrue(BattleDemo.at(false, BattleDemo.SALVE_CLICK + 200).mineHp
			> BattleDemo.at(false, BattleDemo.SALVE_CLICK - 200).mineHp);
	}

	@Test
	public void anAutomaticBattleKnocksTheFoeOutBeforeTheJarIsThrown()
	{
		BattleDemo.Frame thrown = BattleDemo.at(false, 11400);
		assertTrue(thrown.foeDown);
		assertTrue(thrown.jar >= 0);
		assertEquals(BattleDemo.Spot.JAR_BUBBLE, BattleDemo.at(false, 11100).to);
		assertEquals(1.0, BattleDemo.at(false, 13000).caught, 0.0);
	}

	@Test
	public void aTurnBasedBattleWaitsInTheBattleBox()
	{
		assertEquals(1.0, BattleDemo.at(true, 3600).box, 0.0);
		assertTrue(BattleDemo.at(true, 4000).moves);
		assertFalse(BattleDemo.at(true, 4600).moves);
		assertEquals(BattleDemo.Spot.CATCH_BUTTON, BattleDemo.at(true, 6900).to);
		assertFalse(BattleDemo.at(true, 7300).foeDown);
		assertEquals(0.0, BattleDemo.at(true, 9000).box, 0.0);
	}

	@Test
	public void theDemoStartsAgain()
	{
		assertEquals(BattleDemo.at(true, 500).ms, BattleDemo.at(true, BattleDemo.LOOP_MS + 500).ms);
		assertEquals(0, BattleDemo.at(false, BattleDemo.LOOP_MS).step);
		assertEquals(BattleDemo.steps(false) - 1, BattleDemo.at(false, BattleDemo.LOOP_MS - 1).step);
	}

	@Test
	public void theColouredPanelFollowsThePointerAndThenTheSelection()
	{
		assertEquals(0, BattleDemo.lit(null, false));
		assertEquals(1, BattleDemo.lit(null, true));
		assertEquals(1, BattleDemo.lit(IntroPage.optionId(1), false));
		assertEquals(0, BattleDemo.lit(IntroPage.optionId(0), true));
		assertEquals(1, BattleDemo.lit(IntroPage.ID_CONFIRM, true));
	}

	@Test
	public void everyMomentPaintsInEveryTheme()
	{
		for (WindowTheme theme : WindowTheme.values())
		{
			WindowStyle style = WindowStyle.of(theme, 1.0);
			for (boolean turnBased : new boolean[] {false, true})
			{
				for (long t = 0; t < BattleDemo.LOOP_MS; t += 250)
				{
					int width = turnBased ? BattleDemoPainter.TURN_MIN_W : BattleDemoPainter.SCENE_W;
					BufferedImage image = new BufferedImage(width, BattleDemoPainter.WORLD_H,
						BufferedImage.TYPE_INT_ARGB);
					Graphics2D g = image.createGraphics();
					WindowStyle.prepare(g);
					BattleDemoPainter.paintWorld(g, style, MotionMode.FULL, t, turnBased,
						BattleDemo.at(turnBased, t), null, null, width);
					g.dispose();
					assertTrue(image.getRGB(width / 2, BattleDemoPainter.WORLD_H - 4) != 0);
				}
			}
		}
	}

	private static int[] world(MotionMode mode, long t)
	{
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, 1.0);
		int width = BattleDemoPainter.SCENE_W;
		BufferedImage image = new BufferedImage(width, BattleDemoPainter.WORLD_H, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		WindowStyle.prepare(g);
		BattleDemoPainter.paintWorld(g, style, mode, t, false, BattleDemo.at(false, t), null, null, width);
		g.dispose();
		return image.getRGB(0, 0, width, BattleDemoPainter.WORLD_H, null, 0, width);
	}

	@Test
	public void theBubblesOverTheCreaturePopOutInTheDemoLikeInTheGame()
	{
		long justOpened = BattleDemo.LEAD_ON + FollowerBubbles.OPEN_MS + 100;

		assertFalse(java.util.Arrays.equals(world(MotionMode.FULL, justOpened), world(MotionMode.OFF, justOpened)));
	}

	@Test
	public void theBubblesOverTheCreatureFlyBackInTheDemoAfterThePointerLeaves()
	{
		long leaving = BattleDemo.LEAD_OFF + FollowerBubbles.CLOSE_MS + 100;

		assertFalse(java.util.Arrays.equals(world(MotionMode.FULL, leaving), world(MotionMode.OFF, leaving)));
	}
}
