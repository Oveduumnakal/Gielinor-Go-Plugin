/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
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
	public void everyPatternCoversThePartOnceAndGrowsAwayFromTheSource()
	{
		for (ShardPattern pattern : ShardPattern.values())
		{
			UiReveal.Lattice cut = new UiReveal.Lattice(pattern, 203, 117, 13, 0, 117);
			String name = pattern.name();
			double area = 0;
			double least = 1;
			double most = 0;
			for (int i = 0; i < cut.size(); i++)
			{
				double own = area(cut, i);
				assertTrue(name + ": same turn", own > 0);
				area += own;
				assertTrue(name, cut.key[i] >= 0 && cut.key[i] <= 1);
				double d = Math.hypot(cut.sampleX(i, 203), cut.sampleY(i, 117) - 117);
				least = Math.min(least, cut.key[i]);
				most = Math.max(most, cut.key[i]);
				assertEquals(name + ": near its turn", d / Math.hypot(203, 117), cut.key[i], ShardVariety.CHIP_SHIFT);
			}

			assertEquals(name, 203.0 * 117.0, area, 1.0);
			assertEquals(name, 0.0, least, 1e-9);
			assertEquals(name, 1.0, most, 1e-9);
		}
	}

	@Test
	public void noPatternLeavesAGapOrAnOverlapAtAnySize()
	{
		int[][] sizes = {{652, 428}, {1300, 860}, {151, 212}, {48, 48}, {600, 30}, {7, 5}};
		for (ShardPattern pattern : ShardPattern.values())
		{
			for (int[] size : sizes)
			{
				UiReveal.Lattice cut = new UiReveal.Lattice(pattern, size[0], size[1],
					UiReveal.cell(size[0], size[1]), 0, 0);
				int[] hits = new int[size[0] * size[1]];
				for (int i = 0; i < cut.size(); i++)
					count(cut.shard(i), hits, size[0], size[1]);

				for (int hit : hits)
					assertEquals(pattern + " " + size[0] + "x" + size[1], 1, hit);
			}
		}
	}

	/** Adds one to every pixel whose middle, moved off any line a pattern is likely to have, lies in a shard. */
	private static void count(Shape shard, int[] hits, int width, int height)
	{
		Rectangle box = shard.getBounds();
		for (int y = Math.max(0, box.y); y < Math.min(height, box.y + box.height + 1); y++)
		{
			for (int x = Math.max(0, box.x); x < Math.min(width, box.x + box.width + 1); x++)
			{
				if (shard.contains(x + 0.5037, y + 0.4971))
					hits[y * width + x]++;
			}
		}
	}

	@Test
	public void theOtherPatternsHaveShardsTwiceAsBigAsTheTriangles()
	{
		double cell = UiReveal.cell(652, 428);
		int triangles = new UiReveal.Lattice(ShardPattern.TRIANGLES, 652, 428, cell, 0, 0).size();
		assertEquals(2.0, UiReveal.TILE_AREA * cell * cell / (652.0 * 428.0 / triangles), 0.05);
		UiReveal.Lattice squares = new UiReveal.Lattice(ShardPattern.SQUARE_GRID, 652, 428, cell, 0, 0);
		double biggest = 0;
		for (int i = 0; i < squares.size(); i++)
			biggest = Math.max(biggest, area(squares, i));

		assertEquals(UiReveal.TILE_AREA * cell * cell, biggest, 1.5);
	}

	@Test
	public void aPartKeepsItsPatternUntilItOpensAgain()
	{
		UiReveal reveal = new UiReveal();
		assertEquals(ShardPattern.TRIANGLES, reveal.pattern());
		for (int i = 0; i < 50; i++)
		{
			ShardPattern before = reveal.pattern();
			BufferedImage image = canvas();
			paint(image, reveal, 0.4);
			paint(image, reveal, 1.0);
			paint(image, reveal, 0.4);
			assertEquals("through opening and closing", before, reveal.pattern());
			reveal.renew();
			assertTrue("another one next time", i == 0 || before != reveal.pattern());
		}
	}

	@Test
	public void everyPatternBuildsUpToTheWholePart()
	{
		for (ShardPattern pattern : ShardPattern.values())
		{
			UiReveal reveal = new UiReveal();
			reveal.cutIn(pattern);
			BufferedImage half = canvas();
			paint(half, reveal, 0.5);
			assertEquals(pattern + ": the corner at the source is in", FILL.getRGB(), half.getRGB(23, 23));
			assertEquals(pattern + ": the far corner is not yet", 0, half.getRGB(175, 125) >>> 24);
			BufferedImage late = canvas();
			paint(late, reveal, 0.9999);
			int bare = 0;
			for (int y = 10; y < 150; y++)
				for (int x = 10; x < 210; x++)
					bare += late.getRGB(x, y) >>> 24 > 200 ? 0 : 1;

			assertEquals(pattern + ": bare pixels", 0, bare);
		}
	}

	@Test
	public void theLatticeMixesThreeSizesOfTriangle()
	{
		double cell = 10;
		UiReveal.Lattice cut = new UiReveal.Lattice(ShardPattern.TRIANGLES, 400, 300, cell, 0, 0);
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
	public void theShardsStayTheSameWhenOnlyTheSourceMoves()
	{
		for (ShardPattern pattern : ShardPattern.values())
		{
			UiReveal.Lattice before = new UiReveal.Lattice(pattern, 203, 117, 5, 0, 117);
			UiReveal.Lattice after = new UiReveal.Lattice(pattern, 203, 117, 5, 40, 90);
			assertArrayEquals(before.points, after.points, 0f);
			assertArrayEquals(before.starts, after.starts);
		}
	}

	private static double area(UiReveal.Lattice cut, int i)
	{
		double[] corners = new double[cut.starts[i + 1] - cut.starts[i]];
		for (int o = 0; o < corners.length; o++)
			corners[o] = cut.points[cut.starts[i] + o];

		return ShardSheet.area(corners, corners.length);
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
		paint(image, new UiReveal(), progress);
	}

	private static void paint(BufferedImage image, UiReveal reveal, double progress)
	{
		Graphics2D g = image.createGraphics();
		g.translate(10, 10);
		WindowStyle style = WindowStyle.of(WindowTheme.RUNELITE_DARK, WindowAnimation.SHARD, 1.0);
		reveal.paint(g, style, new Rectangle2D.Double(0, 0, 200, 140), new Point2D.Double(0, 0), progress,
			(layer, st) ->
			{
				layer.setColor(FILL);
				layer.fillRect(0, 0, 200, 140);
			});
		g.dispose();
	}
}
