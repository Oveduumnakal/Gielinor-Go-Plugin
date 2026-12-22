/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Checks that shards come in mixed sizes, a little out of turn, without losing the way the growth goes. */
public class ShardVarietyTest
{
	private static final int ROWS = 60;
	private static final int COLS = 20;

	private final float[] x = new float[(ROWS + 1) * (COLS + 1)];
	private final float[] y = new float[x.length];
	private final float[] z = new float[x.length];
	private final int[][] corners = new int[3][ROWS * COLS * 2];

	/** Makes a wall of triangles standing on the ground. */
	public ShardVarietyTest()
	{
		for (int v = 0; v < x.length; v++)
		{
			x[v] = v % (COLS + 1) * 10;
			y[v] = -(v / (COLS + 1)) * 10;
		}

		for (int face = 0; face < corners[0].length; face++)
		{
			int square = face / 2;
			int low = square / COLS * (COLS + 1) + square % COLS;
			corners[0][face] = low;
			corners[1][face] = face % 2 == 0 ? low + 1 : low + COLS + 2;
			corners[2][face] = face % 2 == 0 ? low + COLS + 2 : low + COLS + 1;
		}
	}

	private float[] varied(long seed)
	{
		return ModelAssembly.varied(x, y, z, corners[0], corners[1], corners[2], corners[0].length, seed);
	}

	private float[] even()
	{
		return ModelAssembly.order(x, y, z, corners[0], corners[1], corners[2], corners[0].length);
	}

	@Test
	public void aCreatureComesInAsPlatesOfMixedSizes()
	{
		Map<Float, Integer> plates = new HashMap<>();
		for (float start : varied(1))
			plates.merge(start, 1, Integer::sum);

		int chips = 0;
		int big = 0;
		for (int size : plates.values())
		{
			chips += size == 1 ? 1 : 0;
			big += size >= 14 ? 1 : 0;
		}

		assertTrue("chips " + chips, chips > 10);
		assertTrue("big plates " + big, big > 10);
	}

	@Test
	public void theGrowthStillRunsFromTheGroundUp()
	{
		float[] even = even();
		float[] varied = varied(2);
		float least = 1;
		float most = 0;
		for (int face = 0; face < even.length; face++)
		{
			least = Math.min(least, varied[face]);
			most = Math.max(most, varied[face]);
			assertEquals("near its turn", even[face], varied[face], 0.3f);
		}

		assertEquals("something starts at once", 0f, least, 0f);
		assertEquals("and the build ends on time", 1f, most, 0f);
	}

	@Test
	public void theSeedPicksThePattern()
	{
		assertArrayEquals(varied(3), varied(3), 0f);
		assertFalse(Arrays.equals(varied(3), varied(4)));
	}

	@Test
	public void aTriangleThatCannotBeDrawnComesLast()
	{
		corners[1][7] = x.length;
		corners[2][9] = -1;
		float[] varied = varied(5);
		assertEquals(1f, varied[7], 0f);
		assertEquals(1f, varied[9], 0f);
	}

	@Test
	public void aSimpleModelIsNotSwallowedByOnePlate()
	{
		int[][] touching = new int[40][];
		boolean[] usable = new boolean[40];
		float[] order = new float[40];
		for (int face = 0; face < 40; face++)
		{
			touching[face] = face == 0 ? new int[] {1} : face == 39 ? new int[] {38} : new int[] {face - 1, face + 1};
			usable[face] = true;
			order[face] = face / 39f;
		}

		double[] starts = ShardVariety.plates(order, touching, usable, 6);
		Arrays.sort(starts);
		for (int face = 1; face < 40; face++)
			assertTrue("each on its own", starts[face] > starts[face - 1]);

		assertEquals(0, ShardVariety.plates(new float[0], new int[0][], new boolean[0], 6).length);
	}

	@Test
	public void aChipMayMoveFartherThanAPlate()
	{
		Random random = new Random(7);
		double chip = 0;
		double plate = 0;
		for (int i = 0; i < 2000; i++)
		{
			chip = Math.max(chip, Math.abs(ShardVariety.shift(random, 0)));
			plate = Math.max(plate, Math.abs(ShardVariety.shift(random, 1)));
		}

		assertEquals(ShardVariety.CHIP_SHIFT / 2, chip, 0.005);
		assertEquals(ShardVariety.PLATE_SHIFT / 2, plate, 0.005);
	}
}
