/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Tests the flee: the jar tipping over and rolling, its cork popping, and the creature's dash. */
public class JarFleeTest
{
	private static final CatchOutcome FLED = CatchOutcome.FLED;

	@Test
	public void theJarIsGoneWhenTheCreatureIs()
	{
		assertEquals(TargetScript.FLED_END - TargetScript.LAND, JarLanding.ticks(FLED));
		assertEquals(JarFlee.END, JarLanding.ticks(FLED));
		assertEquals(JarLanding.OUT, JarFlee.OUT);
	}

	@Test
	public void theEmptyJarTipsOntoItsSideBouncesAndRollsToAStop()
	{
		int down = JarLanding.OUT + JarLanding.TOPPLE_TICKS;
		for (long seed = 1; seed <= 20; seed++)
		{
			int side = JarLanding.side(seed);
			assertEquals(0.0, JarLanding.tilt(FLED, JarLanding.OUT, seed), 1e-9);
			double half = JarLanding.tilt(FLED, JarLanding.OUT + JarLanding.TOPPLE_TICKS / 2, seed);
			assertTrue("falls faster and faster", Math.abs(half) < Math.PI / 4);
			assertEquals(side * Math.PI / 2, JarLanding.tilt(FLED, down, seed), 1e-9);
			assertTrue("bounces", Math.abs(JarLanding.tilt(FLED, down + 2, seed)) < Math.PI / 2 - 0.05);
			assertEquals(side * Math.PI / 2, JarLanding.tilt(FLED, JarFlee.END - 1, seed), 1e-9);
			assertEquals(0.0, JarLanding.roll(FLED, down, seed), 0);
			double stopped = JarLanding.roll(FLED, down + JarLanding.ROLL_TICKS, seed);
			assertEquals(JarLanding.ROLL * JarLanding.rollReach(seed), Math.abs(stopped), 1e-9);
			assertEquals(stopped, JarLanding.roll(FLED, JarFlee.END - 1, seed), 0);
		}

		assertEquals(0.0, JarLanding.roll(CatchOutcome.BROKE_FREE, down + 5, 3), 0);
		assertFalse(JarLanding.opened(FLED, JarLanding.OUT - 1));
		assertTrue(JarLanding.opened(FLED, JarLanding.OUT));
		assertFalse(JarLanding.opened(CatchOutcome.CAUGHT, JarLanding.OUT));
	}

	@Test
	public void everyFleePlaysItsOwnWay()
	{
		boolean left = false;
		boolean right = false;
		boolean corkLeft = false;
		boolean corkRight = false;
		double shortest = Double.MAX_VALUE;
		double longest = 0;
		boolean[] shakes = new boolean[JarLanding.SHAKES_MOST + 1];
		for (long seed = 1; seed <= 60; seed++)
		{
			double fallen = JarLanding.tilt(FLED, JarFlee.END - 1, seed);
			left = left || fallen < 0;
			right = right || fallen > 0;
			double rolled = Math.abs(JarLanding.roll(FLED, JarFlee.END - 1, seed));
			shortest = Math.min(shortest, rolled);
			longest = Math.max(longest, rolled);
			shakes[JarLanding.shakes(seed)] = true;
			double landed = cork(JarShatter.popped(JarType.TIDE, 0.75, seed)).x();
			assertTrue("lands half a jar to a jar and a half away, then bounces on a little, " + landed,
				Math.abs(landed) >= JarShatter.HALF_WIDTH * 0.99 && Math.abs(landed) <= 3.6 * JarShatter.HALF_WIDTH);
			corkLeft = corkLeft || landed < 0;
			corkRight = corkRight || landed > 0;
		}

		assertTrue("tips to either side", left && right);
		assertTrue("the cork lands to either side", corkLeft && corkRight);
		assertTrue("some roll further than others", longest > shortest * 2);
		for (int n = JarLanding.SHAKES; n <= JarLanding.SHAKES_MOST; n++)
			assertTrue("struggles " + n + " times on some throws", shakes[n]);
	}

	@Test
	public void anOpenedJarHasNoCorkAndNothingInIt()
	{
		for (JarType type : JarType.values())
		{
			JarModel full = JarShapes.build(type, true);
			JarModel empty = JarShapes.opened(type);
			assertTrue(type.name(), empty.faces().size() < full.faces()
				.size());
		}
	}

	@Test
	public void aToppledJarLiesOnItsBodyAndRollsWithoutSlipping()
	{
		JarLiveView.Camera level = new JarLiveView.Camera(new double[] {0, -3000, 0}, 0, 0, 700, 400, 300);
		double radius = JarLiveView.RADIUS * JarLiveView.JAR_HEIGHT / JarShapes.HEIGHT;
		double roll = 0.7;
		double step = 0.01;
		JarLiveView now = JarLiveView.toppled(level, new double[] {0, 0, 0}, Math.PI / 2, roll);
		JarLiveView next = JarLiveView.toppled(level, new double[] {0, 0, 0}, Math.PI / 2, roll + step);
		double[] lowest = null;
		double[] contact = null;
		for (int i = 0; i < 360; i++)
		{
			double angle = Math.toRadians(i);
			double[] ring = {JarLiveView.RADIUS * Math.cos(angle), 0, JarLiveView.RADIUS * Math.sin(angle)};
			double[] seen = now.view(ring);
			if (lowest == null || seen[1] < lowest[1])
			{
				lowest = seen;
				contact = ring;
			}
		}

		assertEquals("its axis lies a radius over the ground", -radius, lowest[1], 0.2);
		double moved = next.view(contact)[2] - lowest[2];
		assertEquals("the ground under it does not slide", -radius * step, moved, radius * step * 0.1);
	}

	@Test
	public void theCorkPopsAboutAJarsHeightAndSettlesBeforeItFades()
	{
		for (long seed = 1; seed <= 20; seed++)
		{
			double highest = 0;
			for (double p = 0; p <= 1; p += 0.01)
				highest = Math.max(highest, cork(JarShatter.popped(JarType.TIDE, p, seed)).y());

			assertTrue("seed " + seed + " rose " + highest, highest > 1.0 && highest < 1.8);
			JarShatter.Piece settled = cork(JarShatter.popped(JarType.TIDE, 0.75, seed));
			JarShatter.Piece later = cork(JarShatter.popped(JarType.TIDE, 0.77, seed));
			assertEquals(settled.x(), later.x(), 1e-9);
			assertEquals(settled.y(), later.y(), 1e-9);
		}

		assertTrue(JarShatter.popped(JarType.TIDE, -0.1, 1).isEmpty());
		assertEquals(-1.0, JarLanding.pop(FLED, JarLanding.OUT - 1), 0);
		assertEquals(0.0, JarLanding.pop(FLED, JarLanding.OUT), 0);
		assertEquals(-1.0, JarLanding.pop(CatchOutcome.BROKE_FREE, JarLanding.OUT), 0);
	}

	@Test
	public void theExclaimPopsUpAsTheCreatureGetsOutAndFades()
	{
		assertNull(JarFlee.exclaim(FLED, JarFlee.OUT - 1));
		assertNull(JarFlee.exclaim(CatchOutcome.BROKE_FREE, JarFlee.OUT + 3));
		double[] swelling = JarFlee.exclaim(FLED, JarFlee.OUT + 5);
		double[] settled = JarFlee.exclaim(FLED, JarFlee.OUT + 12);
		assertNotNull(swelling);
		assertTrue("swells, then settles", swelling[0] > settled[0]);
		assertEquals(1.0, settled[0], 1e-9);
		assertTrue(JarFlee.exclaim(FLED, JarFlee.OUT + JarFlee.EXCLAIM_TICKS - 1)[1] < 0.2);
		assertNull(JarFlee.exclaim(FLED, JarFlee.OUT + JarFlee.EXCLAIM_TICKS));
	}

	@Test
	public void dustBurstsAsItJumpsOutAndTrailsItsRun()
	{
		assertTrue(JarFlee.dust(FLED, JarFlee.OUT - 1, 1).isEmpty());
		assertTrue(JarFlee.dust(CatchOutcome.CAUGHT, JarFlee.OUT + 2, 1).isEmpty());
		List<JarFlee.Puff> jump = JarFlee.dust(FLED, JarFlee.OUT + 2, 1);
		assertTrue(jump.size() >= 4);
		for (JarFlee.Puff puff : jump)
			assertEquals(JarFlee.OUT, puff.born());

		List<JarFlee.Puff> running = JarFlee.dust(FLED, JarFlee.DASH + 20, 1);
		assertTrue("puffs kicked up along the run", running.stream()
			.anyMatch(puff -> puff.born() > JarFlee.DASH));
		for (JarFlee.Puff puff : running)
		{
			assertTrue(puff.born() <= JarFlee.DASH + 20);
			assertTrue(puff.alpha() >= 0 && puff.alpha() <= 0.75);
			assertTrue(puff.size() > 0);
		}

		assertEquals(running.size(), JarFlee.dust(FLED, JarFlee.DASH + 20, 1).size());
	}

	@Test
	public void speedLinesShowOnceItRunsFastAndGoAsItFades()
	{
		assertEquals(0.0, JarFlee.streaks(FLED, JarFlee.DASH), 0);
		assertEquals(1.0, JarFlee.streaks(FLED, JarFlee.DASH + 20), 1e-9);
		assertTrue(JarFlee.streaks(FLED, JarFlee.END - 2) < 0.2);
		assertEquals(0.0, JarFlee.streaks(FLED, JarFlee.END), 0);
		assertEquals(0.0, JarFlee.streaks(CatchOutcome.BROKE_FREE, JarFlee.DASH + 20), 0);
	}

	@Test
	public void paintingTheFleeRunsWithoutError()
	{
		BufferedImage image = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		double[][] feet = new double[JarFlee.END + 1][];
		for (int i = 0; i < feet.length; i++)
			feet[i] = new double[] {100 + i, 150};

		JarFleePainter.dust(g, JarFlee.dust(FLED, JarFlee.DASH + 10, 4), feet, 30);
		JarFleePainter.exclaim(g, new double[] {100, 60}, JarFlee.exclaim(FLED, JarFlee.OUT + 8), 30);
		JarFleePainter.streaks(g, new double[] {120, 150}, new double[] {1, 0}, 80, 1.0);
		g.dispose();
		boolean drawn = false;
		for (int x = 0; x < 200 && !drawn; x++)
		{
			for (int y = 0; y < 200 && !drawn; y++)
				drawn = (image.getRGB(x, y) >>> 24) != 0;
		}

		assertTrue(drawn);
	}

	private static JarShatter.Piece cork(List<JarShatter.Piece> pieces)
	{
		for (JarShatter.Piece piece : pieces)
		{
			if (piece.kind() == JarShatter.Kind.CORK)
				return piece;
		}

		throw new AssertionError("no cork");
	}
}
