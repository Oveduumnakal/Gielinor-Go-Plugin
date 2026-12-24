/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Checks the pen lines on a creature in Sketch, on a box: which edges are lines and how they come and go. */
public class CreatureThreadsTest
{
	private static final int SIZE = 400;
	private static final double[] PLACE = {0, 0, 0};
	private static final float[][] BOX = {{-50, 50, 50, -50, -50, 50, 50, -50}, {0, 0, 0, 0, -100, -100, -100, -100},
		{-50, -50, 50, 50, -50, -50, 50, 50}};
	private static final int[][] FACES = {{0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 0, 0}, {1, 5, 2, 6, 3, 7, 0, 4, 5, 6, 2, 3},
		{5, 4, 6, 5, 7, 6, 4, 7, 6, 7, 1, 2}};
	private static final JarLiveView.Camera CAMERA = new JarLiveView.Camera(new double[] {0, -600, -300}, 0,
		Math.toRadians(25), 600, SIZE / 2.0, SIZE / 2.0);
	private static final CreatureLook LOOK = CreatureLook.of(WindowTheme.FIELD_JOURNAL, WindowAnimation.SKETCH);

	private static LineArt art()
	{
		float[] order = ModelAssembly.order(BOX[0], BOX[1], BOX[2], FACES[0], FACES[1], FACES[2], 12);
		return LineArt.of(BOX, FACES, null, new boolean[12], order);
	}

	private static double[][] canvas(double turn)
	{
		return CreatureThreads.project(BOX, 8, PLACE, turn, CAMERA);
	}

	private static BufferedImage paint(CreatureSketch.Kind kind, double p)
	{
		BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		new CreatureThreads(art(), kind, LOOK, JarFlightOverlay.mouth(0, 0, 0))
			.paint(g, canvas(0.5), 0.5, CAMERA, p);
		g.dispose();
		return image;
	}

	private static Rectangle painted(BufferedImage image)
	{
		Rectangle box = new Rectangle(-1, -1);
		for (int y = 0; y < SIZE; y++)
			for (int x = 0; x < SIZE; x++)
				if (image.getRGB(x, y) >>> 24 > 100)
					box.add(new Rectangle(x, y, 1, 1));

		return box;
	}

	private static int count(BufferedImage image)
	{
		int count = 0;
		for (int argb : image.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE))
			count += argb >>> 24 > 100 ? 1 : 0;

		return count;
	}

	@Test
	public void aBoxHasTheNineEdgesThatAreSeenAndNoDiagonals()
	{
		double[][] canvas = canvas(0.5);
		int edges = 0;
		for (LineArt.Stroke stroke : art().trace(canvas))
		{
			int[] at = stroke.vertices();
			edges += at.length - 1;
			for (int i = 1; i < at.length; i++)
			{
				int axes = 0;
				for (float[] axis : BOX)
					axes += axis[at[i]] != axis[at[i - 1]] ? 1 : 0;

				assertEquals("along one side of the box", 1, axes);
			}
		}

		assertEquals(9, edges);
	}

	@Test
	public void linesAreDrawnBitByBitAsItAppears()
	{
		assertEquals(0, count(paint(CreatureSketch.Kind.APPEAR, 0.0)));
		int part = count(paint(CreatureSketch.Kind.APPEAR, 0.35));
		int all = count(paint(CreatureSketch.Kind.APPEAR, 0.7));
		assertTrue(part + " of " + all, part > 0 && part < all * 0.9);
		assertEquals("only colours are left", 0, count(paint(CreatureSketch.Kind.APPEAR, 1.0)));
	}

	@Test
	public void onACatchTheThreadsEndInTheJar()
	{
		double[] jar = CAMERA.canvas(0, 0, JarFlightOverlay.mouth(0, 0, 0)[2]);
		assertTrue(count(paint(CreatureSketch.Kind.CATCH, 0.15)) > 0);
		BufferedImage late = paint(CreatureSketch.Kind.CATCH, 0.8);
		Rectangle left = painted(late);
		assertTrue(count(late) < count(paint(CreatureSketch.Kind.CATCH, 0.15)));
		assertTrue("they reach the mouth: " + left, left.contains(jar[0], jar[1] - 2));
		assertEquals(0, count(paint(CreatureSketch.Kind.CATCH, 1.0)));
		assertEquals("none are out yet", 0, count(paint(CreatureSketch.Kind.FREE, 0.0)));
	}

	@Test
	public void aCreatureThatRunsOffIsRubbedOut()
	{
		int whole = count(paint(CreatureSketch.Kind.RUN, 0.4));
		int less = count(paint(CreatureSketch.Kind.RUN, 0.75));
		assertTrue(whole > less && less > 0);
		assertEquals(0, count(paint(CreatureSketch.Kind.RUN, 1.0)));
	}

	@Test
	public void aCreatureBehindTheCameraHasNoLines()
	{
		double[][] canvas = CreatureThreads.project(BOX, 8, new double[] {0, -2000, 0}, 0, CAMERA);
		assertNull(canvas[0]);
		List<LineArt.Stroke> strokes = art().trace(canvas);
		assertTrue(strokes.isEmpty());
	}
}
