/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks the jar that breaks when a creature breaks free. */
public class JarShatterTest
{
	@Test
	public void cracksGrowOverTheGlassAndStayOnIt()
	{
		assertTrue(JarShatter.cracks(-0.1, 1).isEmpty());
		assertTrue(JarShatter.cracks(1.1, 1).isEmpty());
		for (long seed = 1; seed < 30; seed++)
		{
			int earlier = points(JarShatter.cracks(0.1, seed));
			int later = points(JarShatter.cracks(0.9, seed));
			assertTrue("they grow, seed " + seed, later > earlier);
			for (double[] crack : JarShatter.cracks(1.0, seed))
			{
				assertEquals(0, crack.length % 3);
				for (int i = 0; i < crack.length; i += 3)
				{
					assertTrue(Math.abs(crack[i]) <= JarShatter.HALF_WIDTH);
					assertTrue(crack[i + 1] > 0 && crack[i + 1] <= JarShatter.SHOULDER + 0.05);
					assertTrue(crack[i + 2] > 0 && crack[i + 2] <= 1);
				}
			}
		}
	}

	@Test
	public void crackLinesThinTowardTheirTipsAndFormAWebLate()
	{
		List<double[]> early = JarShatter.cracks(0.3, 6);
		List<double[]> late = JarShatter.cracks(1.0, 6);
		assertTrue("more lines once the rings join", late.size() > early.size());
		for (double[] crack : late)
		{
			for (int i = 5; i < crack.length; i += 3)
				assertTrue(crack[i] <= crack[i - 3] + 1e-9);
		}
	}

	@Test
	public void piecesStartOnTheJarAndComeToRestAroundIt()
	{
		for (JarShatter.Piece piece : JarShatter.pieces(JarType.RUNE, 0.0, 9))
		{
			assertTrue(Math.abs(piece.x()) <= JarShatter.HALF_WIDTH);
			assertTrue(piece.y() > 0 && piece.y() < 1);
		}

		List<JarShatter.Piece> resting = solid(JarShatter.pieces(JarType.RUNE, 0.72, 9));
		List<JarShatter.Piece> later = solid(JarShatter.pieces(JarType.RUNE, 0.74, 9));
		assertEquals(resting.size(), later.size());
		for (int i = 0; i < resting.size(); i++)
		{
			JarShatter.Piece now = resting.get(i);
			JarShatter.Piece next = later.get(i);
			assertTrue("on the ground", Math.abs(now.y()) <= 0.15 + 1e-9);
			assertEquals("and still", now.x(), next.x(), 1e-9);
			assertEquals(now.y(), next.y(), 1e-9);
		}
	}

	@Test
	public void theCorkBlowsHighOutOfTheJarTumblingAndTrailingSmoke()
	{
		double highest = 0;
		double turned = 0;
		for (double p = 0; p <= 1; p += 0.01)
		{
			for (JarShatter.Piece piece : JarShatter.pieces(JarType.IRON, p, 4))
			{
				if (piece.kind() == JarShatter.Kind.CORK)
				{
					highest = Math.max(highest, piece.y());
					turned = Math.max(turned, Math.abs(piece.turn()));
				}
			}
		}

		assertTrue("rises well over the jar, " + highest, highest > 1.5 && highest < 4.0);
		assertTrue("tumbles end over end", turned > 2 * Math.PI);
		long puffs = JarShatter.pieces(JarType.IRON, 0.1, 4)
			.stream()
			.filter(piece -> piece.kind() == JarShatter.Kind.PUFF)
			.count();
		assertTrue("smoke at the mouth and behind the cork", puffs >= 4);
		assertTrue(JarShatter.pieces(JarType.IRON, 0.9, 4)
			.stream()
			.noneMatch(piece -> piece.kind() == JarShatter.Kind.PUFF));
	}

	@Test
	public void theSmokeIsSeeThroughAndColouredToTheJar()
	{
		for (JarShatter.Piece piece : JarShatter.pieces(JarType.VENOM, 0.05, 2))
		{
			if (piece.kind() == JarShatter.Kind.PUFF)
			{
				assertTrue(piece.alpha() <= JarShatter.SMOKE_ALPHA);
				assertEquals(JarShatter.smoke(JarType.VENOM), piece.color());
			}
		}

		assertTrue(JarShatter.smoke(JarType.EMBER) != JarShatter.smoke(JarType.TIDE));
		JarBurst.Layer first = JarBurst.theme(JarType.EMBER).get(0);
		int[] embers = first.colors();
		boolean themed = JarShatter.pieces(JarType.EMBER, 0.08, 2)
			.stream()
			.filter(piece -> piece.kind() == JarShatter.Kind.SPECK)
			.allMatch(piece -> contains(embers, piece.color()));
		assertTrue("the cork's specks glow in the jar's colours", themed);
	}

	@Test
	public void everyPopFliesItsOwnWayAndTheCorkIsDownBeforeTheFade()
	{
		double lowest = Double.MAX_VALUE;
		double highest = 0;
		boolean left = false;
		boolean right = false;
		for (long seed = 1; seed <= 40; seed++)
		{
			double peak = 0;
			for (double p = 0; p <= 1; p += 0.01)
				peak = Math.max(peak, cork(JarShatter.pieces(JarType.RUNE, p, seed)).y());

			lowest = Math.min(lowest, peak);
			highest = Math.max(highest, peak);
			JarShatter.Piece down = cork(JarShatter.pieces(JarType.RUNE, 0.7, seed));
			JarShatter.Piece later = cork(JarShatter.pieces(JarType.RUNE, 0.74, seed));
			assertEquals("at rest by the fade, seed " + seed, down.x(), later.x(), 1e-9);
			assertEquals("at rest by the fade, seed " + seed, down.y(), later.y(), 1e-9);
			left = left || down.x() < -JarShatter.HALF_WIDTH;
			right = right || down.x() > JarShatter.HALF_WIDTH;
		}

		assertTrue("some pops go higher than others", highest > lowest * 1.3);
		assertTrue("the cork lands to either side", left && right);
	}

	@Test
	public void theShatterLastsAsLongAsItsTicks()
	{
		assertEquals(JarLanding.SHATTER_TICKS * 0.02, JarShatter.SECONDS, 1e-9);
	}

	@Test
	public void theCorkPopsOffInTheJarsColourAndDropsSpillInItsTheme()
	{
		List<JarShatter.Piece> pieces = JarShatter.pieces(JarType.EMBER, 0.05, 2);
		int cork = JarShapes.cork(JarType.EMBER).getRGB() & 0xFFFFFF;
		assertTrue(pieces.stream().anyMatch(p -> p.kind() == JarShatter.Kind.CORK && p.color() == cork));
		JarBurst.Layer first = JarBurst.theme(JarType.EMBER).get(0);
		int[] theme = first.colors();
		for (JarShatter.Piece p : pieces)
		{
			if (p.kind() != JarShatter.Kind.DROP)
				continue;

			boolean themed = false;
			for (int color : theme)
				themed |= color == p.color();

			assertTrue(themed);
		}
	}

	@Test
	public void piecesFadeOutAtTheEnd()
	{
		assertTrue(JarShatter.pieces(JarType.IRON, 1.1, 1).isEmpty());
		for (JarShatter.Piece p : JarShatter.pieces(JarType.IRON, 0.98, 1))
			assertTrue(p.alpha() < 0.1);

		for (JarShatter.Piece p : solid(JarShatter.pieces(JarType.IRON, 0.3, 1)))
			assertTrue(p.alpha() > 0.8);
	}

	@Test
	public void theSameSeedBreaksTheJarTheSameWay()
	{
		List<JarShatter.Piece> first = JarShatter.pieces(JarType.TIDE, 0.3, 5);
		List<JarShatter.Piece> again = JarShatter.pieces(JarType.TIDE, 0.3, 5);
		for (int i = 0; i < first.size(); i++)
		{
			JarShatter.Piece a = first.get(i);
			JarShatter.Piece b = again.get(i);
			assertEquals(a.x(), b.x(), 0);
			assertEquals(a.y(), b.y(), 0);
		}
	}

	@Test
	public void theBreakPaintsWithoutError()
	{
		BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		JarShatterPainter.Fit fit = new JarShatterPainter.Fit(new double[] {60, 100}, new double[] {64, 60});
		for (JarType type : JarType.values())
		{
			JarShatterPainter.cracks(g, JarShatter.cracks(0.7, 3), fit, 1.0);
			JarShatterPainter.pieces(g, JarShatter.pieces(type, 0.3, 3), fit);
		}

		g.dispose();
		boolean drawn = false;
		for (int x = 0; x < 120 && !drawn; x++)
		{
			for (int y = 0; y < 120 && !drawn; y++)
				drawn = (image.getRGB(x, y) >>> 24) != 0;
		}

		assertTrue(drawn);
		assertFalse(JarShatter.cracks(0.5, 3).isEmpty());
	}

	@Test
	public void theFitFollowsTheJarAsItLeans()
	{
		JarShatterPainter.Fit upright = new JarShatterPainter.Fit(new double[] {50, 100}, new double[] {50, 60});
		double[] top = upright.place(0, 1);
		assertEquals(50, top[0], 1e-9);
		assertEquals(60, top[1], 1e-9);
		double[] right = upright.place(0.5, 0);
		assertEquals(70, right[0], 1e-9);
		JarShatterPainter.Fit leaning = new JarShatterPainter.Fit(new double[] {50, 100}, new double[] {60, 61});
		assertTrue(leaning.place(0, 0.5)[0] > 50);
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

	private static boolean contains(int[] colors, int color)
	{
		for (int each : colors)
		{
			if (each == color)
				return true;
		}

		return false;
	}

	private static List<JarShatter.Piece> solid(List<JarShatter.Piece> pieces)
	{
		List<JarShatter.Piece> out = new ArrayList<>();
		for (JarShatter.Piece piece : pieces)
		{
			if (piece.kind() != JarShatter.Kind.PUFF && piece.kind() != JarShatter.Kind.SPECK)
				out.add(piece);
		}

		return out;
	}

	private static int points(List<double[]> cracks)
	{
		int n = 0;
		for (double[] crack : cracks)
			n += crack.length / 3;

		return n;
	}
}
