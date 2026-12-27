/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/**
 * Cuts the biome backgrounds into pieces of stained glass and writes them beside the pictures, for
 * {@link GlassPieces}. Pixels grow into pieces: again and again the two neighbours are joined that differ least for
 * the length of line that goes away, so pieces end up small where there is much to see and long where there is not.
 * Very long ones are then cut across, and slivers join a neighbour.
 */
final class GlassCutter
{
	/** How many pieces are left when no more are joined. */
	private static final int PIECES = 760;

	/** The least a piece may cover, in pixels. */
	private static final int LEAST = 10;

	/** The longest a piece may be, in pixels. */
	private static final double LONGEST = 110;

	/** How much a pixel's place counts beside its colour: little across and more down, so pieces lie flat. */
	private static final double ACROSS = 0.001;
	private static final double DOWN = 0.007;

	/** How much the broad light of the scene bends flat areas into bands. */
	private static final double BEND = 0.5;

	private final int width;
	private final int height;
	private final float[] lab;
	private final float[] calm;

	private GlassCutter(BufferedImage scene)
	{
		width = scene.getWidth();
		height = scene.getHeight();
		lab = new float[width * height * 3];
		for (int i = 0; i < width * height; i++)
			Oklab.of(scene.getRGB(i % width, i / width), lab, i * 3);

		calm = calm(3);
	}

	/**
	 * @param args the folder of the biomes in the resources
	 * @throws IOException when a picture cannot be read or written
	 */
	public static void main(String[] args) throws IOException
	{
		File[] biomes = new File(args[0]).listFiles(File::isDirectory);
		Arrays.sort(biomes);
		Stream.of(biomes)
			.parallel()
			.forEach(GlassCutter::cut);
	}

	private static void cut(File biome)
	{
		try
		{
			GlassCutter cutter = new GlassCutter(ImageIO.read(new File(biome, "reference.jpg")));
			GlassPieces pieces = cutter.pieces();
			File file = new File(biome, GlassPieces.FILE);
			ImageIO.write(pieces.packed(), "png", file);
			System.out.println(biome.getName() + ": " + pieces.count + " pieces, " + file.length() + " bytes");
		}
		catch (IOException e)
		{
			throw new IllegalStateException(biome.getName(), e);
		}
	}

	private GlassPieces pieces()
	{
		int[] at = tidied(GlassPieces.patches(grown(), width));
		at = tidied(shortened(at));
		return new GlassPieces(width, height, at, sharp());
	}

	/** Smooths the scene without blurring its edges: a pixel takes the mean of the calmest side of what is round it. */
	private float[] calm(int reach)
	{
		float[] out = new float[lab.length];
		for (int i = 0; i < width * height; i++)
		{
			double best = Double.MAX_VALUE;
			for (int side = 0; side < 8; side++)
			{
				double cx = Math.cos(side * Math.PI / 4) * reach * 0.7;
				double cy = Math.sin(side * Math.PI / 4) * reach * 0.7;
				double[] sum = new double[3];
				double squares = 0;
				int n = 0;
				for (int dy = -reach; dy <= reach; dy++)
				{
					for (int dx = -reach; dx <= reach; dx++)
					{
						if ((dx - cx) * (dx - cx) + (dy - cy) * (dy - cy) > reach * reach * 0.55)
							continue;

						int j = place(i % width + dx, i / width + dy) * 3;
						for (int k = 0; k < 3; k++)
						{
							sum[k] += lab[j + k];
							squares += lab[j + k] * lab[j + k];
						}

						n++;
					}
				}

				double spread = squares / n;
				for (int k = 0; k < 3; k++)
					spread -= sum[k] / n * (sum[k] / n);

				if (spread >= best)
					continue;

				best = spread;
				for (int k = 0; k < 3; k++)
					out[i * 3 + k] = (float) (sum[k] / n);
			}
		}

		return out;
	}

	private int place(int x, int y)
	{
		return Math.max(0, Math.min(height - 1, y)) * width + Math.max(0, Math.min(width - 1, x));
	}

	/** Tells where the scene has edges, so outlines are kept there and rounded elsewhere; in 4 steps, to pack well. */
	private float[] sharp()
	{
		float[] out = new float[width * height];
		for (int y = 1; y < height - 1; y++)
		{
			for (int x = 1; x < width - 1; x++)
			{
				int i = y * width + x;
				double sum = 0;
				for (int k = 0; k < 3; k++)
				{
					double dx = calm[(i + 1) * 3 + k] - calm[(i - 1) * 3 + k];
					double dy = calm[(i + width) * 3 + k] - calm[(i - width) * 3 + k];
					sum += (dx * dx + dy * dy) * (k == 0 ? 1 : 3);
				}

				out[i] = (float) Math.min(1, Math.sqrt(sum) * 9);
			}
		}

		out = Blur.soft(Blur.soft(out, width, height, 2), width, height, 2);
		for (int i = 0; i < out.length; i++)
			out[i] = Math.round(Math.min(1, out[i] * 1.6f) * 3) / 3f;

		return out;
	}

	/** Gives the bands flat areas fall into: they lie across the scene, bent by its broad light and a slow wave. */
	private double[] bands()
	{
		float[] light = new float[width * height];
		for (int i = 0; i < light.length; i++)
			light[i] = calm[i * 3];

		light = Blur.soft(Blur.soft(light, width, height, 7), width, height, 7);
		double[] out = new double[light.length];
		for (int i = 0; i < out.length; i++)
		{
			double x = i % width;
			double y = i / width;
			double wave = (GlassNoise.at(x / 95 + 3, y / 60 + 9) - 0.5) * 46
				+ (GlassNoise.at(x / 38 + 31, y / 26 + 5) - 0.5) * 13;
			out[i] = (y + wave) * DOWN + light[i] * BEND;
		}

		return out;
	}

	/** Two pieces that touch, and what joining them costs. */
	private static final class Pair
	{
		private final double cost;
		private final int a;
		private final int b;

		private Pair(double cost, int a, int b)
		{
			this.cost = cost;
			this.a = a;
			this.b = b;
		}
	}

	/** Joins pixels into pieces until few enough are left, and gives each pixel's piece. */
	private int[] grown()
	{
		int n = width * height;
		int[] up = new int[n];
		double[] size = new double[n];
		double[][] sums = new double[5][n];
		double[] bands = bands();
		for (int i = 0; i < n; i++)
		{
			up[i] = i;
			size[i] = 1;
			sums[0][i] = calm[i * 3];
			sums[1][i] = calm[i * 3 + 1] * 1.6;
			sums[2][i] = calm[i * 3 + 2] * 1.6;
			sums[3][i] = i % width * ACROSS;
			sums[4][i] = bands[i];
		}

		int left = n;
		double most = 1e-7;
		while (left > PIECES)
		{
			int joined = 0;
			boolean[] taken = new boolean[n];
			for (Pair pair : pairs(up, size, sums, most))
			{
				if (taken[pair.a] || taken[pair.b] || left <= PIECES)
					continue;

				taken[pair.a] = true;
				taken[pair.b] = true;
				int into = size[pair.a] < size[pair.b] ? pair.b : pair.a;
				int from = into == pair.a ? pair.b : pair.a;
				up[from] = into;
				size[into] += size[from];
				for (double[] sum : sums)
					sum[into] += sum[from];

				joined++;
				left--;
			}

			if (joined < left / 60 + 1)
				most *= 1.5;
		}

		int[] out = new int[n];
		for (int i = 0; i < n; i++)
			out[i] = top(up, i);

		return out;
	}

	/** Finds the pairs of pieces that cost less than a limit to join, cheapest first. */
	private List<Pair> pairs(int[] up, double[] size, double[][] sums, double most)
	{
		long[] lines = new long[up.length * 2];
		int count = 0;
		for (int i = 0; i < up.length; i++)
		{
			int a = top(up, i);
			int right = i % width < width - 1 ? top(up, i + 1) : a;
			int below = i + width < up.length ? top(up, i + width) : a;
			if (right != a)
				lines[count++] = (long) Math.min(a, right) << 32 | Math.max(a, right);

			if (below != a)
				lines[count++] = (long) Math.min(a, below) << 32 | Math.max(a, below);
		}

		Arrays.sort(lines, 0, count);
		List<Pair> out = new ArrayList<>();
		int end;
		for (int i = 0; i < count; i = end)
		{
			end = i;
			while (end < count && lines[end] == lines[i])
				end++;

			int a = (int) (lines[i] >>> 32);
			int b = (int) lines[i];
			double apart = 0;
			for (double[] sum : sums)
			{
				double d = sum[a] / size[a] - sum[b] / size[b];
				apart += d * d;
			}

			double cost = size[a] * size[b] / (size[a] + size[b]) * apart / (end - i);
			if (cost < most)
				out.add(new Pair(cost, a, b));
		}

		out.sort(Comparator.comparingDouble(pair -> pair.cost));
		return out;
	}

	private static int top(int[] up, int i)
	{
		int at = i;
		while (up[at] != at)
		{
			up[at] = up[up[at]];
			at = up[at];
		}

		return at;
	}

	private static int count(int[] at)
	{
		return Arrays.stream(at)
			.max()
			.orElse(-1) + 1;
	}

	/** Cuts long pieces across, as a glazier has to; thin ones may be shorter. */
	private int[] shortened(int[] at)
	{
		int count = count(at);
		double[][] sums = new double[count][6];
		for (int i = 0; i < at.length; i++)
		{
			double x = i % width;
			double y = i / width;
			double[] s = sums[at[i]];
			double[] add = {1, x, y, x * x, y * y, x * y};
			for (int k = 0; k < add.length; k++)
				s[k] += add[k];
		}

		double[] turn = new double[count];
		double[] low = new double[count];
		double[] high = new double[count];
		Arrays.fill(low, Double.MAX_VALUE);
		Arrays.fill(high, -Double.MAX_VALUE);
		for (int k = 0; k < count; k++)
		{
			double[] s = sums[k];
			double x = s[1] / s[0];
			double y = s[2] / s[0];
			turn[k] = 0.5 * Math.atan2(2 * (s[5] / s[0] - x * y), s[3] / s[0] - x * x - s[4] / s[0] + y * y)
				+ (k * 7919 % 100 / 100.0 - 0.5) * 0.5;
		}

		for (int i = 0; i < at.length; i++)
		{
			low[at[i]] = Math.min(low[at[i]], along(i, turn[at[i]]));
			high[at[i]] = Math.max(high[at[i]], along(i, turn[at[i]]));
		}

		int[] out = new int[at.length];
		for (int i = 0; i < at.length; i++)
		{
			int k = at[i];
			double length = Math.max(1, high[k] - low[k]);
			double longest = Math.max(LONGEST * 0.45, Math.min(LONGEST, sums[k][0] / length * 9));
			int parts = Math.min(64, (int) Math.ceil(length / longest));
			int part = 0;
			for (int q = 1; q < parts; q++)
			{
				double off = ((k * 31 + q * 17) * 7919 % 100 / 100.0 - 0.5) * 0.45;
				if (along(i, turn[k]) > low[k] + length * (q + off) / parts)
					part = q;
			}

			out[i] = k * 64 + part;
		}

		return GlassPieces.patches(out, width);
	}

	private double along(int i, double turn)
	{
		return i % width * Math.cos(turn) + i / width * Math.sin(turn);
	}

	/** Lets every sliver join the neighbour it shares most line with and looks most like. */
	private int[] tidied(int[] from)
	{
		int[] at = from;
		for (int round = 0; round < 12; round++)
		{
			int[] into = slivers(at);
			if (into == null)
				break;

			int[] next = new int[at.length];
			for (int i = 0; i < at.length; i++)
				next[i] = into[at[i]];

			at = GlassPieces.patches(next, width);
		}

		return at;
	}

	/** Gives which piece each piece becomes part of, or null when there are no slivers. */
	private int[] slivers(int[] at)
	{
		int count = count(at);
		double[] size = new double[count];
		double[] line = new double[count];
		double[][] sums = new double[count][3];
		Map<Long, Integer> shared = new HashMap<>();
		for (int i = 0; i < at.length; i++)
		{
			size[at[i]]++;
			for (int k = 0; k < 3; k++)
				sums[at[i]][k] += calm[i * 3 + k];

			if (i % width < width - 1)
				share(at[i], at[i + 1], line, shared);

			if (i + width < at.length)
				share(at[i], at[i + width], line, shared);
		}

		int[] into = new int[count];
		double[] best = new double[count];
		Arrays.fill(best, Double.MAX_VALUE);
		Arrays.setAll(into, k -> k);
		boolean any = false;
		for (Map.Entry<Long, Integer> entry : shared.entrySet())
		{
			int a = (int) (entry.getKey() >>> 32);
			int b = (int) (long) entry.getKey();
			if (size[a] >= LEAST && size[a] / line[a] > 0.62)
				continue;

			double apart = 0.02;
			for (int k = 0; k < 3; k++)
				apart += (k == 0 ? 1 : 2.5) * Math.pow(sums[a][k] / size[a] - sums[b][k] / size[b], 2);

			apart /= entry.getValue();
			if (apart < best[a])
			{
				best[a] = apart;
				into[a] = b;
				any = true;
			}
		}

		for (int k = 0; k < count; k++)
		{
			if (into[k] != k && into[into[k]] == k)
				into[into[k]] = into[k];
		}

		return any ? into : null;
	}

	private static void share(int a, int b, double[] line, Map<Long, Integer> shared)
	{
		if (a == b)
			return;

		line[a]++;
		line[b]++;
		shared.merge((long) a << 32 | b, 1, Integer::sum);
		shared.merge((long) b << 32 | a, 1, Integer::sum);
	}
}
