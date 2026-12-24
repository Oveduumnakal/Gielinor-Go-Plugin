/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Checks the build-up of a part of the window: triangles sized and timed by the part's size, the lattice that covers
 * it, growth from the source, and the glow in the part's own colour.
 */
public class UiRevealTest
{
	private static final Color FILL = new Color(40, 90, 200);

	@Test
	public void theMainWindowUsesTheMediumTriangleAndSmallerPartsSmallerOnes()
	{
		double main = UiReveal.cell(500, 330);
		assertEquals(11.0, main, 1e-9);
		assertEquals(22.5, UiReveal.cell(1000, 660), 1e-9);
		double menu = UiReveal.cell(150, 100);
		assertTrue("menu " + menu, menu < main && menu > UiReveal.MIN_CELL);
		assertEquals(UiReveal.MIN_CELL, UiReveal.cell(10, 10), 1e-9);
		assertEquals(0.0, UiReveal.cell(37, 23) * 2 % 1, 1e-9);
	}

	@Test
	public void largerPartsTakeLongerAndTheWindowTakesLongest()
	{
		assertEquals(WindowAnimation.SHARD.slowestMs(), WindowAnimation.SHARD.buildMs(800, 520, 1.0));
		assertEquals(WindowAnimation.SHARD.slowestMs(), WindowAnimation.SHARD.buildMs(1600, 1040, 2.0));
		assertEquals(WindowAnimation.SHARD.fastestMs(), WindowAnimation.SHARD.buildMs(0, 0, 1.0));
		long menu = WindowAnimation.SHARD.buildMs(150, 100, 1.0);
		long card = WindowAnimation.SHARD.buildMs(240, 200, 1.0);
		assertTrue("menu " + menu, menu > WindowAnimation.SHARD.fastestMs() && menu < card);
		assertTrue("card " + card, card < WindowAnimation.SHARD.slowestMs());
		assertEquals(WindowAnimation.SHARD.buildMs(150, 100, 1.0), WindowAnimation.SHARD.buildMs(300, 200, 2.0));
	}

	@Test
	public void aTriangleEasesInOverTheLastFifthOfItsGrowth()
	{
		assertEquals(0.0, UiReveal.arrival(0.0, 0.0), 1e-9);
		assertEquals(0.5, UiReveal.arrival(UiReveal.FRONT / 2, 0.0), 1e-9);
		assertEquals(1.0, UiReveal.arrival(UiReveal.FRONT, 0.0), 1e-9);
		assertEquals(0.0, UiReveal.arrival(1.0 - UiReveal.FRONT, 1.0), 1e-9);
		assertEquals(1.0, UiReveal.arrival(1.0, 1.0), 1e-9);
	}

	@Test
	public void theLatticeCoversThePartOnceAndGrowsAwayFromTheSource()
	{
		UiReveal.Lattice cut = new UiReveal.Lattice(203, 117, 13, 0, 117);
		double area = 0;
		double least = 1;
		double most = 0;
		double reach = Math.hypot(203, 117);
		for (int i = 0; i < cut.size(); i++)
		{
			int o = i * 6;
			float[] p = cut.points;
			double twice = (p[o + 2] - p[o]) * (p[o + 5] - p[o + 1]) - (p[o + 4] - p[o]) * (p[o + 3] - p[o + 1]);
			assertTrue("same turn", twice > 0);
			area += twice / 2;
			assertTrue(cut.key[i] >= 0 && cut.key[i] <= 1);
			double cx = (p[o] + p[o + 2] + p[o + 4]) / 3;
			double cy = (p[o + 1] + p[o + 3] + p[o + 5]) / 3;
			double d = Math.hypot(cx, cy - 117);
			least = Math.min(least, cut.key[i]);
			most = Math.max(most, cut.key[i]);
			assertEquals("near its turn", d / reach, cut.key[i], ShardVariety.CHIP_SHIFT);
		}

		assertEquals(203.0 * 117.0, area, 0.5);
		assertEquals(0.0, least, 1e-9);
		assertEquals(1.0, most, 1e-9);
	}

	@Test
	public void theLatticeMixesThreeSizesOfTriangle()
	{
		double cell = 10;
		UiReveal.Lattice cut = new UiReveal.Lattice(400, 300, cell, 0, 0);
		int[] sizes = new int[3];
		for (int i = 0; i < cut.size(); i++)
		{
			double small = cell * cell * Math.sqrt(3) / 4;
			for (int size = 0; size < 3; size++)
			{
				if (Math.abs(area(cut, i) - small * (1 << 2 * size)) < 0.01 * small)
					sizes[size]++;
			}
		}

		assertTrue("chips " + sizes[0], sizes[0] > sizes[1]);
		assertTrue("middle ones " + sizes[1], sizes[1] > sizes[2]);
		assertTrue("plates " + sizes[2], sizes[2] > 5);
	}

	@Test
	public void theTrianglesStayTheSameWhenOnlyTheSourceMoves()
	{
		UiReveal.Lattice before = new UiReveal.Lattice(203, 117, 5, 0, 117);
		UiReveal.Lattice after = new UiReveal.Lattice(203, 117, 5, 40, 90);
		assertArrayEquals(before.points, after.points, 0f);
	}

	private static double area(UiReveal.Lattice cut, int i)
	{
		int o = i * 6;
		float[] p = cut.points;
		return ((p[o + 2] - p[o]) * (p[o + 5] - p[o + 1]) - (p[o + 4] - p[o]) * (p[o + 3] - p[o + 1])) / 2;
	}

	@Test
	public void thePartGrowsFromItsSourceAndEndsWhole()
	{
		BufferedImage direct = canvas();
		paint(direct, 1.0);
		BufferedImage none = canvas();
		paint(none, 0.0);
		BufferedImage half = canvas();
		paint(half, 0.5);
		assertEquals(FILL.getRGB(), direct.getRGB(25, 25));
		assertEquals(0, none.getRGB(25, 25) >>> 24);
		assertEquals(0, none.getRGB(170, 120) >>> 24);
		assertEquals("the corner at the source is in", FILL.getRGB(), half.getRGB(23, 23));
		assertEquals("the far corner is not yet", 0, half.getRGB(175, 125) >>> 24);
	}

	@Test
	public void aHeldPartClearsFromTheSourceOutward()
	{
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SHARD, 1.0);
		Rectangle2D area = new Rectangle2D.Double(0, 0, 200, 140);
		Point2D source = new Point2D.Double(0, 0);
		UiReveal reveal = new UiReveal();
		BufferedImage untouched = canvas();
		Graphics2D first = untouched.createGraphics();
		reveal.clear(first, area, source, 0.5);
		reveal.hold(first, style, area, (layer, st) ->
		{
			layer.setColor(FILL);
			layer.fillRect(0, 0, 200, 140);
		});
		first.dispose();
		assertEquals("holding shows nothing", 0, untouched.getRGB(100, 70) >>> 24);

		BufferedImage whole = cleared(reveal, area, source, 0.0);
		BufferedImage half = cleared(reveal, area, source, 0.5);
		BufferedImage none = cleared(reveal, area, source, 1.0);
		assertEquals(FILL.getRGB(), whole.getRGB(5, 5));
		assertEquals("the corner at the source goes first", 0, half.getRGB(5, 5) >>> 24);
		assertEquals("the far corner is still there", FILL.getRGB(), half.getRGB(195, 135));
		assertEquals(0, none.getRGB(195, 135) >>> 24);
		BufferedImage resized = cleared(reveal, new Rectangle2D.Double(0, 0, 150, 100), source, 0.0);
		assertEquals("a part of another size is not shown", 0, resized.getRGB(50, 50) >>> 24);
		reveal.release();
		assertEquals(0, cleared(reveal, area, source, 0.0).getRGB(5, 5) >>> 24);
	}

	private static BufferedImage cleared(UiReveal reveal, Rectangle2D area, Point2D source, double gone)
	{
		BufferedImage image = canvas();
		Graphics2D g = image.createGraphics();
		reveal.clear(g, area, source, gone);
		g.dispose();
		return image;
	}

	@Test
	public void theGlowIsTheTrianglesOwnColourLighter()
	{
		Color glow = UiReveal.glow(FILL.getRGB() & 0xFFFFFF);
		float[] from = Color.RGBtoHSB(FILL.getRed(), FILL.getGreen(), FILL.getBlue(), null);
		float[] to = Color.RGBtoHSB(glow.getRed(), glow.getGreen(), glow.getBlue(), null);
		assertEquals(from[0], to[0], 0.02);
		assertTrue("lighter", glow.getRed() + glow.getGreen() + glow.getBlue()
			> FILL.getRed() + FILL.getGreen() + FILL.getBlue());
		Color grey = UiReveal.glow(0x404040);
		assertEquals(grey.getRed(), grey.getBlue());
		assertTrue(grey.getRed() > 0x40);
	}

	@Test
	public void glassPaintedOffScreenReadsTheSceneWhereThePartReallyIs()
	{
		List<Rectangle> asked = new ArrayList<>();
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_GLASS, WindowAnimation.SHARD, 1.0)
			.withWashes((surface, box) ->
			{
				asked.add(box);
				return null;
			});
		BufferedImage image = new BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.translate(30, 40);
		Rectangle2D box = new Rectangle2D.Double(10, 10, 80, 60);
		style.washFor(g, "card", box);
		new UiReveal().paint(g, style, new Rectangle2D.Double(0, 0, 120, 100), new Point2D.Double(0, 0), 0.5,
			(layer, st) -> st.washFor(layer, "card", box));
		g.dispose();
		assertEquals(2, asked.size());
		assertEquals(asked.get(0), asked.get(1));
	}

	@Test
	public void aGrowingPartIsPaintedAgainOnlyWhenWhatItShowsChanges()
	{
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SHARD, 1.0);
		UiReveal reveal = new UiReveal();
		int[] paints = {0};
		Graphics2D g = canvas().createGraphics();
		Object[] contents = {"a", "a", "a", "b", "b", null, null, "b"};
		int[] expected = {1, 1, 1, 2, 2, 3, 4, 5};
		for (int i = 0; i < contents.length; i++)
		{
			reveal.paint(g, style, new Rectangle2D.Double(0, 0, 200, 140), new Point2D.Double(0, 0), 0.1 + 0.1 * i,
				contents[i], (layer, st) -> paints[0]++);
			assertEquals("after frame " + i, expected[i], paints[0]);
		}

		reveal.paint(g, style, new Rectangle2D.Double(0, 0, 150, 100), new Point2D.Double(0, 0), 0.9, "b",
			(layer, st) -> paints[0]++);
		assertEquals("another size", 6, paints[0]);
		g.dispose();
	}

	private static BufferedImage canvas()
	{
		return new BufferedImage(220, 160, BufferedImage.TYPE_INT_ARGB);
	}

	private static void paint(BufferedImage image, double progress)
	{
		Graphics2D g = image.createGraphics();
		g.translate(10, 10);
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SHARD, 1.0);
		new UiReveal().paint(g, style, new Rectangle2D.Double(0, 0, 200, 140), new Point2D.Double(0, 0), progress,
			(layer, st) ->
			{
				layer.setColor(FILL);
				layer.fillRect(0, 0, 200, 140);
			});
		g.dispose();
	}
}
