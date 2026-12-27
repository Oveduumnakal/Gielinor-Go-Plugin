/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Joins points into triangles that are as far from slivers as those points allow: no point lies inside the circle
 * through the corners of any triangle (a Delaunay triangulation). Holds no RuneLite types.
 */
final class Triangles
{
	/** How far away the corners of the triangle lie that holds all points while they are added. */
	private static final double FAR = 20_000;
	private static final double FLAT = 1e-9;

	private final double[] xs;
	private final double[] ys;
	private List<int[]> found = new ArrayList<>();

	/** The middle and the squared radius of the circle through each triangle's corners. */
	private List<double[]> circles = new ArrayList<>();

	private Triangles(double[] xs, double[] ys)
	{
		this.xs = xs;
		this.ys = ys;
	}

	/**
	 * Joins points.
	 *
	 * @param points x and y of each point, no two alike
	 * @return the places in the list of each triangle's three corners
	 */
	static List<int[]> join(List<double[]> points)
	{
		int count = points.size();
		double[] xs = new double[count + 3];
		double[] ys = new double[count + 3];
		for (int i = 0; i < count; i++)
		{
			xs[i] = points.get(i)[0];
			ys[i] = points.get(i)[1];
		}

		xs[count] = -FAR;
		ys[count] = -FAR;
		xs[count + 1] = FAR;
		ys[count + 1] = -FAR;
		ys[count + 2] = FAR;
		Triangles all = new Triangles(xs, ys);
		all.add(count, count + 1, count + 2);
		for (int i = 0; i < count; i++)
			all.put(i);

		all.found.removeIf(corners -> corners[0] >= count || corners[1] >= count || corners[2] >= count);
		return all.found;
	}

	/** Takes in a point: the triangles whose circle it lies in go, and the hole is filled with triangles to it. */
	private void put(int point)
	{
		List<int[]> kept = new ArrayList<>(found.size() + 2);
		List<double[]> keptCircles = new ArrayList<>(found.size() + 2);
		Map<Long, int[]> rim = new LinkedHashMap<>();
		for (int i = 0; i < found.size(); i++)
		{
			double[] circle = circles.get(i);
			int[] corners = found.get(i);
			double dx = circle[0] - xs[point];
			double dy = circle[1] - ys[point];
			if (dx * dx + dy * dy >= circle[2])
			{
				kept.add(corners);
				keptCircles.add(circle);
				continue;
			}

			for (int side = 0; side < 3; side++)
			{
				int a = corners[side];
				int b = corners[(side + 1) % 3];
				long key = (long) Math.min(a, b) << 32 | Math.max(a, b);
				if (rim.remove(key) == null)
					rim.put(key, new int[] {a, b});
			}
		}

		found = kept;
		circles = keptCircles;
		for (int[] side : rim.values())
			add(side[0], side[1], point);
	}

	private void add(int a, int b, int c)
	{
		double twice = 2 * (xs[a] * (ys[b] - ys[c]) + xs[b] * (ys[c] - ys[a]) + xs[c] * (ys[a] - ys[b]));
		found.add(new int[] {a, b, c});
		if (Math.abs(twice) < FLAT)
		{
			circles.add(new double[] {0, 0, Double.MAX_VALUE});
			return;
		}

		double as = xs[a] * xs[a] + ys[a] * ys[a];
		double bs = xs[b] * xs[b] + ys[b] * ys[b];
		double cs = xs[c] * xs[c] + ys[c] * ys[c];
		double x = (as * (ys[b] - ys[c]) + bs * (ys[c] - ys[a]) + cs * (ys[a] - ys[b])) / twice;
		double y = (as * (xs[c] - xs[b]) + bs * (xs[a] - xs[c]) + cs * (xs[b] - xs[a])) / twice;
		circles.add(new double[] {x, y, (xs[a] - x) * (xs[a] - x) + (ys[a] - y) * (ys[a] - y)});
	}
}
