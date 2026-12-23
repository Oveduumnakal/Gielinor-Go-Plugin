/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Rectangle;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks where the quick-nav bubbles rest, in what order they come out, and when they show. */
public class QuickNavTest
{
	private static final Rectangle SCREEN = new Rectangle(0, 0, 1000, 800);
	private static final Rectangle JAR = new Rectangle(500, 400, 44, 44);
	private static final double[] ON_JAR = {522, 422};
	private static final double[] AWAY = {900, 700};

	private static double[] cell(double[][] cells, WindowTab tab)
	{
		return cells[QuickNav.rank(tab)];
	}

	@Test
	public void theBubblesComeOutInTheOrderBagCollectionTasksBattleStorage()
	{
		assertEquals(0, QuickNav.rank(WindowTab.BAG));
		assertEquals(1, QuickNav.rank(WindowTab.COLLECTION));
		assertEquals(2, QuickNav.rank(WindowTab.TASKS));
		assertEquals(3, QuickNav.rank(WindowTab.BATTLE));
		assertEquals(4, QuickNav.rank(WindowTab.STORAGE));
		assertEquals(-1, QuickNav.rank(WindowTab.PARTY));
	}

	@Test
	public void roomToSpareLeavesTheBubblesOnTheCompassPointsAroundTheJar()
	{
		double[][] cells = QuickNav.cells(500, 400, SCREEN);
		double step = QuickNav.NEAR;
		assertArrayEquals(new double[] {500, 400 - step}, cell(cells, WindowTab.BAG), 0.0);
		assertArrayEquals(new double[] {500 - step, 400 - step}, cell(cells, WindowTab.COLLECTION), 0.0);
		assertArrayEquals(new double[] {500 - step, 400}, cell(cells, WindowTab.TASKS), 0.0);
		assertArrayEquals(new double[] {500 - step, 400 + step}, cell(cells, WindowTab.BATTLE), 0.0);
		assertArrayEquals(new double[] {500, 400 + step}, cell(cells, WindowTab.STORAGE), 0.0);
	}

	@Test
	public void nearTheLeftEdgeTheGridFlipsToTheJarsOtherSide()
	{
		double[][] cells = QuickNav.cells(20, 400, SCREEN);
		double step = QuickNav.NEAR;
		assertArrayEquals(new double[] {20, 400 - step}, cell(cells, WindowTab.BAG), 0.0);
		assertArrayEquals(new double[] {20 + step, 400 - step}, cell(cells, WindowTab.COLLECTION), 0.0);
		assertArrayEquals(new double[] {20 + step, 400}, cell(cells, WindowTab.TASKS), 0.0);
		assertArrayEquals(new double[] {20 + step, 400 + step}, cell(cells, WindowTab.BATTLE), 0.0);
		assertArrayEquals(new double[] {20, 400 + step}, cell(cells, WindowTab.STORAGE), 0.0);
	}

	@Test
	public void nearTheTopTheJarMovesToTheTopCellSoNothingHangsOffScreen()
	{
		double[][] cells = QuickNav.cells(500, 20, SCREEN);
		for (double[] at : cells)
			assertTrue(at[1] - QuickNav.RADIUS >= 0);

		assertTrue(cell(cells, WindowTab.BAG)[1] > 20);
		assertTrue(cell(cells, WindowTab.STORAGE)[1] > 20);
	}

	@Test
	public void nearTheBottomTheJarMovesToTheBottomCell()
	{
		double[][] cells = QuickNav.cells(500, 780, SCREEN);
		for (double[] at : cells)
			assertTrue(at[1] + QuickNav.RADIUS <= 800);
	}

	@Test
	public void inTheTopLeftCornerEveryBubbleIsOnScreenAndOffTheJar()
	{
		double[][] cells = QuickNav.cells(22, 22, SCREEN);
		for (double[] at : cells)
		{
			assertTrue(at[0] - QuickNav.RADIUS >= 0 && at[1] - QuickNav.RADIUS >= 0);
			assertTrue(Math.hypot(at[0] - 22, at[1] - 22) >= QuickNav.NEAR);
		}
	}

	@Test
	public void noBubbleTouchesTheJarsIcon()
	{
		double half = WindowToggle.SIZE / 2.0;
		for (double[] jar : new double[][] {{500, 400}, {20, 400}, {500, 20}, {22, 22}, {980, 780}})
		{
			for (double[] at : QuickNav.cells(jar[0], jar[1], SCREEN))
			{
				boolean clearAcross = Math.abs(at[0] - jar[0]) - QuickNav.RADIUS >= half;
				boolean clearDown = Math.abs(at[1] - jar[1]) - QuickNav.RADIUS >= half;
				assertTrue(clearAcross || clearDown);
			}
		}
	}

	@Test
	public void noBubbleSitsOnAnother()
	{
		for (double[] jar : new double[][] {{500, 400}, {20, 400}, {500, 20}, {22, 22}, {980, 780}})
		{
			double[][] cells = QuickNav.cells(jar[0], jar[1], SCREEN);
			for (int i = 0; i < cells.length; i++)
			{
				for (int j = i + 1; j < cells.length; j++)
					assertTrue(Math.hypot(cells[i][0] - cells[j][0], cells[i][1] - cells[j][1]) >= QuickNav.STEP);
			}
		}
	}

	@Test
	public void restingOnTheJarOpensTheBubblesOnlyAfterAShortWhile()
	{
		QuickNav nav = new QuickNav();
		nav.tick(0, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		assertFalse(nav.open());
		nav.tick(QuickNav.OPEN_MS - 1, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		assertFalse(nav.open());
		nav.tick(QuickNav.OPEN_MS, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		assertTrue(nav.open());
		assertEquals(5, nav.frames(QuickNav.OPEN_MS + 5000).size());
	}

	@Test
	public void passingOverTheJarOpensNothing()
	{
		QuickNav nav = new QuickNav();
		nav.tick(0, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		nav.tick(100, MotionMode.OFF, JAR, AWAY, SCREEN, true, true);
		nav.tick(QuickNav.OPEN_MS + 100, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		assertFalse(nav.open());
	}

	@Test
	public void theBubblesStayWhileThePointerIsOnThemAndGoWhenItLeaves()
	{
		QuickNav nav = openNav();
		long now = 10_000;
		double[][] cells = QuickNav.cells(JAR.getCenterX(), JAR.getCenterY(), SCREEN);
		double[] onBag = cell(cells, WindowTab.BAG);
		nav.tick(now, MotionMode.OFF, JAR, onBag, SCREEN, true, true);
		nav.tick(now + QuickNav.CLOSE_MS * 3, MotionMode.OFF, JAR, onBag, SCREEN, true, true);
		assertTrue(nav.open());
		nav.tick(now + QuickNav.CLOSE_MS * 3 + 1, MotionMode.OFF, JAR, AWAY, SCREEN, true, true);
		nav.tick(now + QuickNav.CLOSE_MS * 4 + 1, MotionMode.OFF, JAR, AWAY, SCREEN, true, true);
		nav.tick(now + QuickNav.CLOSE_MS * 5 + 1, MotionMode.OFF, JAR, AWAY, SCREEN, true, true);
		assertFalse(nav.open());
	}

	@Test
	public void aBubbleCanBeFoundUnderThePointerOnceItIsOut()
	{
		QuickNav nav = openNav();
		double[][] cells = QuickNav.cells(JAR.getCenterX(), JAR.getCenterY(), SCREEN);
		double[] at = cell(cells, WindowTab.TASKS);
		QuickNav.Dot found = nav.at(at[0], at[1]);
		assertNotNull(found);
		assertEquals(WindowTab.TASKS, found.tab());
		assertNull(nav.at(JAR.getCenterX(), JAR.getCenterY()));
	}

	@Test
	public void storageIsGreyedAwayFromACityOrABank()
	{
		QuickNav nav = new QuickNav();
		nav.tick(0, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, false);
		nav.tick(QuickNav.OPEN_MS, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, false);
		List<QuickNav.Dot> dots = nav.frames(QuickNav.OPEN_MS + 5000);
		for (QuickNav.Dot dot : dots)
			assertEquals(dot.tab() != WindowTab.STORAGE, dot.enabled());

		assertTrue(QuickNav.tip(dots.get(QuickNav.rank(WindowTab.STORAGE))).startsWith("Storage: only in"));
		assertEquals("Bag", QuickNav.tip(dots.get(QuickNav.rank(WindowTab.BAG))));
	}

	@Test
	public void theBubblesGoWhenTheWindowCannotOpenOrTheJarIsGone()
	{
		QuickNav nav = openNav();
		nav.tick(10_000, MotionMode.OFF, JAR, ON_JAR, SCREEN, false, true);
		assertFalse(nav.open());
		nav = openNav();
		nav.tick(10_000, MotionMode.OFF, null, ON_JAR, SCREEN, true, true);
		assertFalse(nav.open());
		assertTrue(nav.frames(10_000).isEmpty());
	}

	@Test
	public void withFullMotionTheBubblesPopOutOneAfterAnotherFromTheJar()
	{
		QuickNav nav = new QuickNav();
		nav.tick(0, MotionMode.FULL, JAR, ON_JAR, SCREEN, true, true);
		nav.tick(QuickNav.OPEN_MS, MotionMode.FULL, JAR, ON_JAR, SCREEN, true, true);
		long start = QuickNav.OPEN_MS;
		List<QuickNav.Dot> early = nav.frames(start + 150);
		assertTrue("the third has set off", early.get(2).alpha() > 0);
		double first = early.get(0).alpha();
		double last = early.get(4).alpha();
		assertTrue(first > last);
		assertEquals(0.0, last, 0.0);
		List<QuickNav.Dot> done = nav.frames(start + 700);
		for (QuickNav.Dot dot : done)
		{
			assertEquals(dot.restX(), dot.x(), 0.001);
			assertEquals(dot.restY(), dot.y(), 0.001);
			assertEquals(1.0, dot.alpha(), 0.001);
		}
	}

	private static QuickNav openNav()
	{
		QuickNav nav = new QuickNav();
		nav.tick(0, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		nav.tick(QuickNav.OPEN_MS, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		nav.frames(QuickNav.OPEN_MS + 5000);
		nav.tick(QuickNav.OPEN_MS + 5000, MotionMode.OFF, JAR, ON_JAR, SCREEN, true, true);
		return nav;
	}
}
