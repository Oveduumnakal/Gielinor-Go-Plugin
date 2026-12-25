/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Random;

/**
 * Keeps the Tessellation looks from growing too evenly. Shards come in mixed sizes, from small chips to big plates, and
 * each sets off a little early or late, a chip by more than a plate, so the growing edge is ragged but still moves the
 * way the growth goes. On a creature a plate is a patch of touching triangles that starts as one; on a part of the
 * window it is one larger triangle ({@link UiReveal}). The same seed always gives the same pattern. Holds no RuneLite
 * types.
 */
final class ShardVariety
{
	/** How far a small chip's start may move in all, half of it early and half late, as a share of the growth. */
	static final double CHIP_SHIFT = 0.28;

	/** How far a big plate's start may move in all, half of it early and half late, as a share of the growth. */
	static final double PLATE_SHIFT = 0.12;

	/** How many triangles the sizes of plate on a creature hold, smallest first. */
	private static final int[] PLATE_FACES = {1, 4, 14, 34};

	/** The share of plates up to and including each size. */
	private static final double[] PLATE_ODDS = {0.35, 0.6, 0.85, 1.0};

	/** A plate holds at most one in this many of a creature's triangles, so a simple model still has many plates. */
	private static final int FEWEST_PLATES = 50;

	private ShardVariety()
	{
	}

	/**
	 * Gives how much earlier or later than its turn a shard starts.
	 *
	 * @param random where the chance comes from
	 * @param size how big the shard is among the sizes there are, from 0 (a chip) to 1 (the biggest plate)
	 * @return the shift as a share of the growth, below 0 for early
	 */
	static double shift(Random random, double size)
	{
		return (random.nextDouble() - 0.5) * (CHIP_SHIFT + (PLATE_SHIFT - CHIP_SHIFT) * size);
	}

	/**
	 * Groups a creature's triangles into plates of mixed sizes, each a patch of touching triangles, and gives every
	 * triangle of a plate one start: the middle of what they had, shifted a little.
	 *
	 * @param order when each triangle starts in an even growth, from 0 to 1
	 * @param touching for each triangle, the triangles that touch it
	 * @param usable for each triangle, whether it can be drawn
	 * @param seed picks the pattern
	 * @return the new starts, not yet scaled to run from 0 to 1; NaN for a triangle that cannot be drawn
	 */
	static double[] plates(float[] order, int[][] touching, boolean[] usable, long seed)
	{
		int count = order.length;
		Random random = new Random(seed);
		int[] turns = shuffled(count, random);
		int most = Math.max(1, count / FEWEST_PLATES);
		double[] starts = new double[count];
		boolean[] taken = new boolean[count];
		int[] plate = new int[PLATE_FACES[PLATE_FACES.length - 1]];
		for (int from : turns)
		{
			if (!usable[from])
			{
				starts[from] = Double.NaN;
				continue;
			}

			if (taken[from])
				continue;

			int kind = kind(random.nextDouble());
			int size = gather(from, Math.min(most, PLATE_FACES[kind]), touching, taken, plate);
			double sum = 0;
			for (int i = 0; i < size; i++)
				sum += order[plate[i]];

			double start = sum / size + shift(random, kind / (double) (PLATE_FACES.length - 1));
			for (int i = 0; i < size; i++)
				starts[plate[i]] = start;
		}

		return starts;
	}

	/** @return the place in {@link #PLATE_FACES} that a chance from 0 to 1 picks */
	private static int kind(double chance)
	{
		int kind = 0;
		while (kind < PLATE_ODDS.length - 1 && chance >= PLATE_ODDS[kind])
			kind++;

		return kind;
	}

	/**
	 * Takes a triangle and the free ones around it, nearest first, until there are enough or no more touch.
	 *
	 * @return how many were taken; they are at the front of {@code plate}
	 */
	private static int gather(int from, int wanted, int[][] touching, boolean[] taken, int[] plate)
	{
		plate[0] = from;
		taken[from] = true;
		int size = 1;
		for (int i = 0; i < size && size < wanted; i++)
		{
			for (int next : touching[plate[i]])
			{
				if (taken[next] || size >= wanted)
					continue;

				taken[next] = true;
				plate[size++] = next;
			}
		}

		return size;
	}

	private static int[] shuffled(int count, Random random)
	{
		int[] turns = new int[count];
		for (int i = 0; i < count; i++)
		{
			int j = random.nextInt(i + 1);
			turns[i] = turns[j];
			turns[j] = i;
		}

		return turns;
	}
}
