/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Arrays;

/**
 * The shards a part is cut into, one after another in one list: the corners of each, all turning the same way, and how
 * big it is among the sizes there are. A shard may have any number of corners. Holds no RuneLite types.
 */
final class ShardSheet
{
	/** A piece smaller than this, in square pixels, at the edge of the part, is dropped. */
	private static final double LEAST_AREA = 0.01;

	/**
	 * Corners are put on a grid this fine, in parts of a pixel, so shards that touch share theirs exactly and no pixel
	 * is left bare between them.
	 */
	private static final double GRID = 64;

	private float[] points;
	private int[] starts;
	private double[] sizes;
	private int count;

	/** @param room how many triangles to have room for at first; it grows when more or larger shards come */
	ShardSheet(int room)
	{
		points = new float[Math.max(1, room) * 6];
		starts = new int[Math.max(1, room) + 1];
		sizes = new double[Math.max(1, room)];
	}

	/**
	 * Adds a shard. One with next to no area is left out.
	 *
	 * @param corners x and y of each corner in turn
	 * @param length how many of those numbers count
	 * @param size how big the shard is among the sizes there are, from 0 (a chip) to 1 (the biggest plate)
	 */
	void add(double[] corners, int length, double size)
	{
		double area = area(corners, length);
		if (Math.abs(area) < LEAST_AREA)
			return;

		int from = starts[count];
		if (from + length > points.length)
			points = Arrays.copyOf(points, Math.max(2 * points.length, from + length));

		if (count == sizes.length)
		{
			sizes = Arrays.copyOf(sizes, 2 * count);
			starts = Arrays.copyOf(starts, 2 * count + 1);
		}

		for (int i = 0; i < length; i += 2)
		{
			int at = area > 0 || i == 0 ? i : length - i;
			points[from + i] = snap(corners[at]);
			points[from + i + 1] = snap(corners[at + 1]);
		}

		sizes[count++] = size;
		starts[count] = from + length;
	}

	/**
	 * Puts a corner where the middles between it and others like it still lie on the grid, so a shard that ends half
	 * way along the side of another fits it exactly.
	 *
	 * @param at where the corner is, across or down
	 * @param times how many times the shard may be halved
	 * @return the nearest such place
	 */
	static double halvable(double at, int times)
	{
		double coarse = GRID / (1 << times);
		return Math.round(at * coarse) / coarse;
	}

	private static float snap(double at)
	{
		return (float) (Math.round(at * GRID) / GRID);
	}

	/** @return how many shards there are */
	int count()
	{
		return count;
	}

	/** @return x and y of every corner of every shard */
	float[] points()
	{
		return Arrays.copyOf(points, starts[count]);
	}

	/** @return where each shard's corners start in {@link #points}, and after the last one where they end */
	int[] starts()
	{
		return Arrays.copyOf(starts, count + 1);
	}

	/**
	 * @param i which shard
	 * @return how big it is among the sizes there are, from 0 to 1
	 */
	double size(int i)
	{
		return sizes[i];
	}

	/**
	 * Gives the area of a shape.
	 *
	 * @param corners x and y of each corner in turn
	 * @param length how many of those numbers count
	 * @return the area, below 0 when the corners turn the other way
	 */
	static double area(double[] corners, int length)
	{
		double twice = 0;
		for (int i = 0; i < length; i += 2)
		{
			int next = i + 2 == length ? 0 : i + 2;
			twice += corners[i] * corners[next + 1] - corners[next] * corners[i + 1];
		}

		return twice / 2;
	}
}
