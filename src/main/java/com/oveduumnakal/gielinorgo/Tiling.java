/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A few tiles that fill the plane without gaps when they are repeated along two steps, and cuts a part into them. A
 * tile over the part's edge is cut off there. Holds no RuneLite types.
 */
final class Tiling
{
	private static final double TOP = Math.sqrt(3) / 2;

	/** Tiles whose areas differ by less than this share count as one size. */
	private static final double SAME = 0.01;

	private final double[] across;
	private final double[] down;
	private final double[][] tiles;
	private final double[] sizes;
	private final double meanArea;
	private final double left;
	private final double top;
	private final double right;
	private final double bottom;

	private Tiling(double[] across, double[] down, List<double[]> tiles)
	{
		this.across = across;
		this.down = down;
		this.tiles = tiles.toArray(new double[0][]);
		sizes = new double[this.tiles.length];
		double least = Double.MAX_VALUE;
		double most = 0;
		double sum = 0;
		double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
		for (int i = 0; i < sizes.length; i++)
		{
			double[] tile = this.tiles[i];
			sizes[i] = Math.abs(ShardSheet.area(tile, tile.length));
			least = Math.min(least, sizes[i]);
			most = Math.max(most, sizes[i]);
			sum += sizes[i];
			for (int k = 0; k < tile.length; k += 2)
			{
				box[0] = Math.min(box[0], tile[k]);
				box[1] = Math.min(box[1], tile[k + 1]);
				box[2] = Math.max(box[2], tile[k]);
				box[3] = Math.max(box[3], tile[k + 1]);
			}
		}

		for (int i = 0; i < sizes.length; i++)
			sizes[i] = most - least < SAME * most ? 0.5 : (sizes[i] - least) / (most - least);

		meanArea = sum / sizes.length;
		left = box[0];
		top = box[1];
		right = box[2];
		bottom = box[3];
	}

	/** @return plain squares */
	static Tiling squareGrid()
	{
		return new Tiling(new double[]{1, 0}, new double[]{0, 1}, List.of(new double[]{0, 0, 1, 0, 1, 1, 0, 1}));
	}

	/** @return hexagons of three diamonds each, which read as stacked cubes */
	static Tiling rhombille()
	{
		double[] hexagon = ring(0, 0, 1, 6, 30);
		List<double[]> tiles = new ArrayList<>();
		for (int i = 0; i < 6; i += 2)
		{
			int next = 2 * ((i + 1) % 6);
			int last = 2 * ((i + 2) % 6);
			tiles.add(new double[]{0, 0, hexagon[2 * i], hexagon[2 * i + 1], hexagon[next], hexagon[next + 1],
				hexagon[last], hexagon[last + 1]});
		}

		return new Tiling(new double[]{2 * TOP, 0}, new double[]{TOP, 1.5}, tiles);
	}

	/** @return tilted squares with two triangles between neighbours */
	static Tiling snubSquare()
	{
		double step = snubStep();
		return new Tiling(new double[]{step, 0}, new double[]{0, step}, snubTiles(0, 0));
	}

	/**
	 * Gives the five-sided tiles made by joining the middles of the snub square's tiles around each of its corners.
	 *
	 * @return the tiles
	 */
	static Tiling cairo()
	{
		double step = snubStep();
		List<double[]> around = new ArrayList<>();
		for (int row = -1; row <= 1; row++)
		{
			for (int col = -1; col <= 1; col++)
				around.addAll(snubTiles(col * step, row * step));
		}

		double[] corners = ring(0, 0, Math.sqrt(0.5), 4, 30);
		List<double[]> tiles = new ArrayList<>();
		for (int i = 0; i < corners.length; i += 2)
			tiles.add(joined(corners[i], corners[i + 1], around));

		return new Tiling(new double[]{step, 0}, new double[]{0, step}, tiles);
	}

	/**
	 * Cuts a part into tiles, with the middle of the pattern in the middle of the part.
	 *
	 * @param width the part's width
	 * @param height the part's height
	 * @param area how big a tile is, on average
	 * @return the tiles
	 */
	ShardSheet cut(int width, int height, double area)
	{
		double scale = Math.sqrt(area / meanArea);
		double w = width / 2.0 / scale;
		double h = height / 2.0 / scale;
		ShardSheet sheet = new ShardSheet((int) (1.3 * width * height / area) + 16);
		double[] placed = new double[32];
		double[] spare = new double[32];
		int firstRow = (int) Math.floor((-h - bottom) / down[1]);
		int lastRow = (int) Math.ceil((h - top) / down[1]);
		for (int row = firstRow; row <= lastRow; row++)
		{
			double shift = row * down[0];
			int firstCol = (int) Math.floor((-w - right - shift) / across[0]);
			int lastCol = (int) Math.ceil((w - left - shift) / across[0]);
			for (int col = firstCol; col <= lastCol; col++)
			{
				for (int i = 0; i < tiles.length; i++)
				{
					double[] tile = tiles[i];
					for (int k = 0; k < tile.length; k += 2)
					{
						placed[k] = (tile[k] + shift + col * across[0]) * scale + width / 2.0;
						placed[k + 1] = (tile[k + 1] + row * down[1]) * scale + height / 2.0;
					}

					sheet.add(placed, trim(placed, tile.length, spare, width, height), sizes[i]);
				}
			}
		}

		return sheet;
	}

	/** Cuts off what lies outside the part, one side after another, and gives how many numbers are left. */
	private static int trim(double[] shape, int length, double[] spare, int width, int height)
	{
		int left = length;
		for (int side = 0; side < 4 && left > 0; side++)
		{
			int axis = side % 2;
			double limit = side < 2 ? 0 : axis == 0 ? width : height;
			double sign = side < 2 ? 1 : -1;
			int kept = 0;
			for (int i = 0; i < left; i += 2)
			{
				int next = i + 2 == left ? 0 : i + 2;
				double here = sign * (shape[i + axis] - limit);
				double there = sign * (shape[next + axis] - limit);
				if (here >= 0)
				{
					spare[kept++] = shape[i];
					spare[kept++] = shape[i + 1];
				}

				if (here > 0 && there < 0 || here < 0 && there > 0)
				{
					double t = here / (here - there);
					spare[kept + axis] = limit;
					spare[kept + 1 - axis] = shape[i + 1 - axis] + t * (shape[next + 1 - axis] - shape[i + 1 - axis]);
					kept += 2;
				}
			}

			System.arraycopy(spare, 0, shape, 0, kept);
			left = kept;
		}

		return left;
	}

	private static double snubStep()
	{
		return Math.sqrt(2 + Math.sqrt(3));
	}

	/** The two squares of one step of the snub square, and a triangle on each side of the first. */
	private static List<double[]> snubTiles(double x, double y)
	{
		double radius = Math.sqrt(0.5);
		double half = snubStep() / 2;
		double[] square = ring(x, y, radius, 4, 30);
		List<double[]> tiles = new ArrayList<>();
		tiles.add(square);
		tiles.add(ring(x + half, y + half, radius, 4, 60));
		for (int i = 0; i < 8; i += 2)
		{
			int next = (i + 2) % 8;
			double middleX = (square[i] + square[next]) / 2;
			double middleY = (square[i + 1] + square[next + 1]) / 2;
			tiles.add(new double[]{square[next], square[next + 1], square[i], square[i + 1],
				middleX + (middleX - x) * 2 * TOP, middleY + (middleY - y) * 2 * TOP});
		}

		return tiles;
	}

	/** Joins the middles of the tiles that have a corner at a point, in turn around it. */
	private static double[] joined(double x, double y, List<double[]> tiles)
	{
		List<double[]> middles = new ArrayList<>();
		for (double[] tile : tiles)
		{
			boolean touches = false;
			double sumX = 0;
			double sumY = 0;
			for (int i = 0; i < tile.length; i += 2)
			{
				touches |= Math.hypot(tile[i] - x, tile[i + 1] - y) < 1e-6;
				sumX += tile[i];
				sumY += tile[i + 1];
			}

			if (touches)
				middles.add(new double[]{2 * sumX / tile.length, 2 * sumY / tile.length});
		}

		middles.sort(Comparator.comparingDouble(m -> Math.atan2(m[1] - y, m[0] - x)));
		double[] out = new double[2 * middles.size()];
		for (int i = 0; i < middles.size(); i++)
		{
			out[2 * i] = middles.get(i)[0];
			out[2 * i + 1] = middles.get(i)[1];
		}

		return out;
	}

	private static double[] ring(double x, double y, double radius, int corners, double firstDegrees)
	{
		double[] out = new double[2 * corners];
		for (int i = 0; i < corners; i++)
		{
			double angle = Math.toRadians(firstDegrees + i * 360.0 / corners);
			out[2 * i] = x + radius * Math.cos(angle);
			out[2 * i + 1] = y + radius * Math.sin(angle);
		}

		return out;
	}
}
