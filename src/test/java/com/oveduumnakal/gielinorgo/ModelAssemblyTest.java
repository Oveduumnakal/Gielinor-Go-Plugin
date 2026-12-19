/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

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
}
