/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Checks the build-up of a model: how long it takes, the order its triangles grow in, and how the growing front
 * glows in its own colour.
 */
public class ModelAssemblyTest
{
	/** A model made of strips of triangles, built up one piece at a time. */
	private static final class Shape
	{
		private final List<float[]> vertices = new ArrayList<>();
		private final List<int[]> faces = new ArrayList<>();

		/**
		 * Adds a flat strip standing upright from one height to another, one triangle pair per row.
		 *
		 * @param x where it stands, sideways
		 * @param from the height of its bottom, up positive
		 * @param to the height of its top
		 * @param rows how many rows of triangles it has
		 * @return the faces it added, bottom first
		 */
		private int[] strip(float x, float from, float to, int rows)
		{
			int base = vertices.size();
			for (int row = 0; row <= rows; row++)
			{
				float height = from + (to - from) * row / rows;
				vertices.add(new float[] {x, -height, 0});
				vertices.add(new float[] {x + 10, -height, 0});
			}

			int[] added = new int[rows * 2];
			for (int row = 0; row < rows; row++)
			{
				int a = base + row * 2;
				added[row * 2] = faces.size();
				faces.add(new int[] {a, a + 1, a + 3});
				added[row * 2 + 1] = faces.size();
				faces.add(new int[] {a, a + 3, a + 2});
			}

			return added;
		}

		private float[] order()
		{
			return keys(0);
		}

		/**
		 * @param kind 0 for the growth order, 1 for outward from the ground under the middle, 2 for by height
		 * @return when each face starts
		 */
		private float[] keys(int kind)
		{
			int n = vertices.size();
			float[] x = new float[n];
			float[] y = new float[n];
			float[] z = new float[n];
			for (int i = 0; i < n; i++)
			{
				x[i] = vertices.get(i)[0];
				y[i] = vertices.get(i)[1];
				z[i] = vertices.get(i)[2];
			}

			int[][] corners = new int[3][faces.size()];
			for (int f = 0; f < faces.size(); f++)
			{
				for (int c = 0; c < 3; c++)
					corners[c][f] = faces.get(f)[c];
			}

			if (kind == 1)
				return ModelAssembly.outward(x, y, z, corners[0], corners[1], corners[2], faces.size());

			if (kind == 2)
				return ModelAssembly.upward(x, y, z, corners[0], corners[1], corners[2], faces.size());

			return ModelAssembly.order(x, y, z, corners[0], corners[1], corners[2], faces.size());
		}
	}

	@Test
	public void aBiggerCreatureTakesLongerUpToFourSeconds()
	{
		assertEquals(1.0, ModelAssembly.seconds(1), 1e-9);
		assertEquals(1.75, ModelAssembly.seconds(2), 1e-9);
		assertEquals(4.0, ModelAssembly.seconds(5), 1e-9);
		assertEquals(4.0, ModelAssembly.seconds(9), 1e-9);
		assertEquals(1.0, ModelAssembly.seconds(0), 1e-9);
		assertEquals(50, ModelAssembly.clientTicks(1));
		assertEquals(200, ModelAssembly.clientTicks(5));
	}

	@Test
	public void stepsRunFromNothingToFinished()
	{
		int ticks = ModelAssembly.clientTicks(1);
		int steps = ModelAssembly.steps(ticks);
		assertTrue(steps >= ModelAssembly.FEWEST_STEPS && steps <= ModelAssembly.MOST_STEPS);
		assertEquals(0, ModelAssembly.stepAt(0, ticks, steps));
		assertEquals(steps, ModelAssembly.stepAt(ticks, ticks, steps));
		int last = 0;
		for (int age = 0; age <= ticks; age++)
		{
			int step = ModelAssembly.stepAt(age, ticks, steps);
			assertTrue(step >= last);
			last = step;
		}

		assertEquals(ModelAssembly.MOST_STEPS, ModelAssembly.steps(ModelAssembly.clientTicks(5)));
	}

	@Test
	public void growthClimbsAStripFromTheBottomUp()
	{
		Shape shape = new Shape();
		int[] faces = shape.strip(0, 0, 100, 10);
		float[] order = shape.order();
		assertEquals(0f, order[faces[0]], 0.11f);
		assertEquals(1f, order[faces[faces.length - 1]], 1e-6f);
		for (int row = 1; row < 10; row++)
			assertTrue("row " + row, order[faces[row * 2]] > order[faces[(row - 1) * 2]]);
	}

	@Test
	public void aFloatingPieceStartsWhereItIsNearestToWhatHasGrown()
	{
		Shape shape = new Shape();
		int[] post = shape.strip(0, 0, 100, 10);
		int[] arm = shape.strip(12, 90, 140, 5);
		float[] order = shape.order();
		float postTop = order[post[post.length - 1]];
		float armBottom = order[arm[0]];
		float armTop = order[arm[arm.length - 1]];
		assertTrue("the arm waits for the post to reach it", armBottom > order[post[10]]);
		assertTrue("the arm grows up from its foot", armTop > armBottom);
		assertTrue(postTop <= 1f && armTop <= 1f);
	}

	@Test
	public void piecesOnTheGroundAllStartAtOnce()
	{
		Shape shape = new Shape();
		int[] left = shape.strip(0, 0, 50, 5);
		int[] right = shape.strip(100, 0, 50, 5);
		float[] order = shape.order();
		assertEquals(order[left[0]], order[right[0]], 1e-6f);
		assertEquals(order[left[9]], order[right[9]], 1e-6f);
	}

	@Test
	public void verticesAtTheSameSpotJoinPieces()
	{
		Shape shape = new Shape();
		int[] bottom = shape.strip(0, 0, 50, 5);
		int[] top = shape.strip(0, 50, 100, 5);
		float[] order = shape.order();
		assertTrue(order[top[0]] > order[bottom[9]] - 0.15f);
		assertTrue(order[top[0]] < order[top[9]]);
	}

	@Test
	public void aFaceWithAMissingCornerComesLast()
	{
		float[] order = ModelAssembly.order(new float[] {0, 10, 0}, new float[] {0, 0, -10}, new float[3],
			new int[] {0, 0}, new int[] {1, 1}, new int[] {2, 9}, 2);
		assertEquals(0f, order[0], 1e-6f);
		assertEquals(1f, order[1], 1e-6f);
	}

	@Test
	public void anEmptyModelHasNoOrder()
	{
		assertEquals(0, ModelAssembly.order(new float[0], new float[0], new float[0], new int[0], new int[0],
			new int[0], 0).length);
	}

	@Test
	public void aTriangleIsHiddenThenGlowsThenSettles()
	{
		float key = 0.5f;
		assertEquals(0.0, ModelAssembly.settled(key, 0.0), 1e-9);
		assertEquals(0.0, ModelAssembly.settled(key, 0.4), 1e-9);
		double mid = ModelAssembly.settled(key, 0.5);
		assertTrue(mid > 0.0 && mid < 1.0);
		assertEquals(1.0, ModelAssembly.settled(key, 0.6), 1e-9);
		assertEquals(1.0, ModelAssembly.settled(1f, 1.0), 1e-9);
		assertEquals(1.0, ModelAssembly.heat(0.0), 1e-9);
		assertEquals(0.0, ModelAssembly.heat(1.0), 1e-9);
		assertEquals(ModelAssembly.FIRST_OPACITY, ModelAssembly.opacity(0.0), 1e-9);
		assertEquals(1.0, ModelAssembly.opacity(1.0), 1e-9);
	}

	@Test
	public void theGlowKeepsTheHueAndIsLighterAndRicher()
	{
		int hue = 21;
		int saturation = 3;
		int lightness = 40;
		int color = hue << 10 | saturation << 7 | lightness;
		int glowing = ModelAssembly.glow(color, 1.0);
		assertEquals(hue, glowing >> 10 & 63);
		assertEquals(saturation + ModelAssembly.GLOW_RICHER, glowing >> 7 & 7);
		assertEquals(lightness + ModelAssembly.GLOW_LIGHTER, glowing & 127);
		assertEquals(color, ModelAssembly.glow(color, 0.0));
		int bright = 5 << 10 | 7 << 7 | 120;
		int brightGlow = ModelAssembly.glow(bright, 1.0);
		assertEquals(7, brightGlow >> 7 & 7);
		assertEquals(120, brightGlow & 127);
	}

	@Test
	public void paintingHidesUnreachedFacesAndGlowsTheFront()
	{
		short own = (short) (10 << 10 | 2 << 7 | 30);
		short[] colors = {own, own, own};
		byte[] transparencies = new byte[3];
		short[] textures = {-1, -1, 5};
		float[] order = {0f, 0.5f, 0.5f};
		ModelAssembly.paint(colors, transparencies, textures, order, 0.45);
		assertEquals(own, colors[0]);
		assertEquals(0, transparencies[0]);
		assertTrue((colors[1] & 127) > 30);
		assertEquals(10, colors[1] >> 10 & 63);
		int seen = transparencies[1] & 0xFF;
		assertTrue(seen > 0 && seen < 255);
		assertEquals(own, colors[2]);

		byte[] hidden = new byte[3];
		ModelAssembly.paint(colors.clone(), hidden, null, order, 0.1);
		assertEquals(255, hidden[1] & 0xFF);
	}

	@Test
	public void paintingLitFacesWorksOnCopies()
	{
		int own = 10 << 10 | 2 << 7 | 30;
		int[][] colors = {{own, own}, {own, own}, {own, -1}};
		float[] order = {0.5f, 0.9f};
		int[][] out = new int[3][];
		byte[] faded = ModelAssembly.paintLit(colors, null, order, 0.45, out);
		assertEquals(own, colors[0][0]);
		assertTrue((out[0][0] & 127) > 30);
		assertEquals(ModelAssembly.HIDDEN, out[2][1]);
		assertTrue((faded[0] & 0xFF) > 0);
		assertEquals(2, faded.length);
	}

	@Test
	public void aRebuildSpreadsOutwardFromTheGroundUnderTheMiddle()
	{
		Shape shape = new Shape();
		int[] middle = shape.strip(-5, 0, 40, 4);
		int[] far = shape.strip(60, 0, 40, 4);
		int[] high = shape.strip(-5, 200, 240, 4);
		float[] order = shape.keys(1);
		assertEquals("the foot of the middle strip comes back first", 0f, order[middle[0]], 0.05f);
		assertTrue("nearer the jar first", order[middle[0]] < order[far[0]]);
		assertTrue(order[far[far.length - 1]] < order[high[0]]);
		assertEquals("the farthest comes back last", 1f, order[high[high.length - 1]], 1e-6f);
	}

	@Test
	public void byHeightTheLowestGoesFirstWhateverTouchesWhat()
	{
		Shape shape = new Shape();
		int[] low = shape.strip(0, 0, 20, 2);
		int[] floating = shape.strip(100, 50, 70, 2);
		int[] top = shape.strip(0, 80, 100, 2);
		float[] order = shape.keys(2);
		assertEquals(0f, order[low[0]], 1e-6f);
		assertTrue(order[low[3]] < order[floating[0]]);
		assertTrue(order[floating[3]] < order[top[0]]);
		assertEquals(1f, order[top[3]], 1e-6f);
	}

	@Test
	public void theNewOrdersGiveAFaceThatCannotBeDrawnTheLastPlace()
	{
		float[] x = {0, 10, 0};
		float[] y = {0, 0, -10};
		float[] z = {0, 0, 0};
		int[] first = {0, 0};
		int[] second = {1, 7};
		int[] third = {2, 2};
		assertEquals(1f, ModelAssembly.outward(x, y, z, first, second, third, 2)[1], 0f);
		assertEquals(1f, ModelAssembly.upward(x, y, z, first, second, third, 2)[1], 0f);
		assertEquals("one face alone starts at once", 0f, ModelAssembly.upward(x, y, z, first, second, third, 2)[0],
			0f);
	}

	@Test
	public void playedBackwardTheTopGoesFirstAndGlowsBeforeItGoes()
	{
		float[] order = {0f, 0.5f, 1f};
		byte[] seen = new byte[3];
		short[] colors = {100, 100, 100};
		ModelAssembly.paint(colors, seen, null, order, 1.0 - 0.5);
		assertEquals("the top is gone", -1, seen[2]);
		assertEquals("the feet stay", 0, seen[0]);
		assertEquals(100, colors[0]);
		assertTrue("the middle glows on its way out", colors[1] != 100);
		assertTrue("and is a little see-through", seen[1] != 0);
	}

	@Test
	public void aRushedBuildCarriesOnFromWhereItWasAndEndsInTime()
	{
		int[][] builds = {{40, 200}, {20, 200}, {180, 200}, {5, 50}, {10, 87}};
		for (int[] build : builds)
		{
			int[] rushed = ModelAssembly.rush(build[0], build[1], ModelAssembly.RUSH_TICKS);
			String which = build[0] + " of " + build[1];
			assertEquals(which, ModelAssembly.RUSH_TICKS, rushed[1] - rushed[0]);
			assertTrue(which, rushed[0] / (double) rushed[1] >= build[0] / (double) build[1]);
			assertEquals(which, build[0] / (double) build[1], rushed[0] / (double) rushed[1], 0.05);
		}

		assertArrayEquals("nearly done already", new int[] {195, 200}, ModelAssembly.rush(195, 200,
			ModelAssembly.RUSH_TICKS));
		assertArrayEquals("just begun", new int[] {0, ModelAssembly.RUSH_TICKS}, ModelAssembly.rush(0, 200,
			ModelAssembly.RUSH_TICKS));
		assertTrue("whole well before the jar lands", ModelAssembly.RUSH_TICKS < TargetScript.LAND);
	}

	@Test
	public void aRushedBuildNeverStepsBackward()
	{
		int ticks = ModelAssembly.clientTicks(5);
		int steps = ModelAssembly.steps(ticks);
		for (int age = 0; age < ticks; age++)
		{
			int before = ModelAssembly.stepAt(age, ticks, steps);
			int[] rushed = ModelAssembly.rush(age, ticks, ModelAssembly.RUSH_TICKS);
			int after = ModelAssembly.stepAt(rushed[0], rushed[1], steps);
			assertTrue("at " + age + ": " + before + " then " + after, after >= before);
			assertEquals(steps, ModelAssembly.stepAt(rushed[1], rushed[1], steps));
		}
	}
}
