/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Arrays;

/**
 * Paints a scene as a stained glass window that stands still. Every piece is a sheet of glass with one slope of colour
 * and streaks along it, over which some of the scene shows; the scene's own fine dark strokes are painted on it. Lead
 * runs between the pieces, wide where they differ and thin where they are alike. Holds no RuneLite types.
 */
final class GlassPaint
{
	/** How wide the scene is in the units everything here is measured in: about a pixel of the usual Summary. */
	static final double UNITS = 527;

	/** Half the width of the thinnest lead, and the most that is added where two pieces differ. */
	private static final double LEAD = 0.32;
	private static final double MORE_LEAD = 0.64;

	/** How much of the scene shows over a piece's own colour. */
	private static final double SCENE = 0.85;

	/** How much stronger the colours are. */
	private static final double RICH = 1.6;

	/** The least size a painted stroke has, so specks are left out. */
	private static final double SPECK = 24;

	/** What {@link #gap} says far from any lead. */
	private static final float FAR = 99;

	/** The window, row by row. */
	final int[] pixels;

	/** How far each pixel is from the nearest lead, in pixels; below zero on it. */
	final float[] gap;

	private final int width;
	private final int height;
	private final double unit;
	private final int[] at;
	private final float[] lab;
	private final Sheet[] sheets;

	/**
	 * Paints a scene.
	 *
	 * @param scene the scene at the size of the pieces, row by row
	 * @param pieces how it is cut
	 */
	GlassPaint(int[] scene, GlassPieces pieces)
	{
		width = pieces.width;
		height = pieces.height;
		unit = width / UNITS;
		at = pieces.at;
		lab = new float[scene.length * 3];
		for (int i = 0; i < scene.length; i++)
			Oklab.of(scene[i], lab, i * 3);

		sheets = sheets(pieces.count);
		gap = gap();
		pixels = painted(strokes());
	}

	/** One piece: its middle, the way it lies and, for light, red and yellow, its mean and how that changes. */
	private static final class Sheet
	{
		private final double[] sums = new double[15];
		private double x;
		private double y;
		private double along;
		private double across;
		private final double[] mean = new double[3];
		private final double[] right = new double[3];
		private final double[] down = new double[3];

		private void add(double px, double py, float[] lab, int i)
		{
			sums[0]++;
			sums[1] += px;
			sums[2] += py;
			sums[3] += px * px;
			sums[4] += py * py;
			sums[5] += px * py;
			for (int k = 0; k < 3; k++)
			{
				sums[6 + k] += lab[i + k];
				sums[9 + k] += lab[i + k] * px;
				sums[12 + k] += lab[i + k] * py;
			}
		}

		/** Fits the slope of colour that is nearest to what was added. */
		private void fit()
		{
			double n = Math.max(1, sums[0]);
			x = sums[1] / n;
			y = sums[2] / n;
			double xx = sums[3] / n - x * x + 1e-6;
			double yy = sums[4] / n - y * y + 1e-6;
			double xy = sums[5] / n - x * y;
			double det = xx * yy - xy * xy;
			double turn = 0.5 * Math.atan2(2 * xy, xx - yy);
			along = Math.cos(turn);
			across = Math.sin(turn);
			for (int k = 0; k < 3; k++)
			{
				mean[k] = sums[6 + k] / n;
				double vx = sums[9 + k] / n - mean[k] * x;
				double vy = sums[12 + k] / n - mean[k] * y;
				right[k] = (vx * yy - vy * xy) / det;
				down[k] = (vy * xx - vx * xy) / det;
			}
		}

		private double colour(int k, double px, double py)
		{
			double most = k == 0 ? 0.13 : 0.05;
			double slope = 1.15 * (right[k] * (px - x) + down[k] * (py - y));
			return mean[k] + Math.max(-most, Math.min(most, slope));
		}

		/** Tells how different two pieces look. */
		private double apart(Sheet other)
		{
			double sum = 0;
			for (int k = 0; k < 3; k++)
				sum += (k == 0 ? 1 : 3) * (mean[k] - other.mean[k]) * (mean[k] - other.mean[k]);

			return Math.sqrt(sum);
		}
	}

	private Sheet[] sheets(int count)
	{
		Sheet[] out = new Sheet[count];
		for (int k = 0; k < count; k++)
			out[k] = new Sheet();

		for (int i = 0; i < at.length; i++)
			out[at[i]].add(i % width / (double) width, i / width / (double) width, lab, i * 3);

		for (Sheet sheet : out)
			sheet.fit();

		return out;
	}

	/** Measures how far each pixel is from the lead, whose width changes smoothly along it. */
	private float[] gap()
	{
		float[] wide = new float[at.length];
		float[] edges = new float[at.length];
		for (int i = 0; i < at.length; i++)
		{
			if (i % width < width - 1)
				edge(i, i + 1, wide, edges);

			if (i + width < at.length)
				edge(i, i + width, wide, edges);
		}

		int even = Math.max(1, (int) (3 * unit));
		float[] widths = twice(wide, even);
		float[] counts = twice(edges, even);
		float[] out = new float[at.length];
		Arrays.fill(out, FAR);
		int reach = (int) Math.ceil(3.2 * unit);
		float[] away = new float[(2 * reach + 1) * (2 * reach + 1)];
		for (int k = 0; k < away.length; k++)
			away[k] = (float) Math.hypot(k % (2 * reach + 1) - reach - 0.5, k / (2 * reach + 1) - reach - 0.5);

		for (int i = 0; i < at.length; i++)
		{
			if (edges[i] > 0)
				spread(out, i, widths[i] / counts[i], reach, away);
		}

		return out;
	}

	private void edge(int i, int j, float[] wide, float[] edges)
	{
		if (at[i] == at[j])
			return;

		double apart = sheets[at[i]].apart(sheets[at[j]]);
		edges[i] = 1;
		wide[i] = (float) Math.max(wide[i], unit * (LEAD + Math.min(MORE_LEAD, 3.6 * apart)));
	}

	/** Tells the pixels round one piece of lead how near it is. */
	private void spread(float[] out, int i, float half, int reach, float[] away)
	{
		int x = i % width;
		int y = i / width;
		int side = 2 * reach + 1;
		for (int dy = Math.max(-reach, -y); dy <= Math.min(reach, height - 1 - y); dy++)
		{
			int row = (dy + reach) * side + reach;
			for (int dx = Math.max(-reach, -x); dx <= Math.min(reach, width - 1 - x); dx++)
			{
				float d = away[row + dx] - half;
				int j = i + dy * width + dx;
				if (d < out[j])
					out[j] = d;
			}
		}
	}

	private float[] twice(float[] from, int reach)
	{
		return Blur.soft(Blur.soft(from, width, height, reach), width, height, reach);
	}

	/** Finds the scene's own fine dark strokes: what is darker than what lies round it. Specks are left out. */
	private float[] strokes()
	{
		float[] light = new float[at.length];
		for (int i = 0; i < light.length; i++)
			light[i] = lab[i * 3];

		float[] out = darker(light, 0.8, 2.6, 0.022, 22);
		float[] fine = darker(light, 0.45, 1.3, 0.008, 42);
		int[] drawn = new int[out.length];
		for (int i = 0; i < out.length; i++)
		{
			out[i] = Math.min(1, Math.max(out[i], fine[i]));
			drawn[i] = out[i] > 0.12 ? 1 : 0;
		}

		int[] patches = GlassPieces.patches(drawn, width);
		int[] sizes = new int[patches.length];
		for (int patch : patches)
			sizes[patch]++;

		for (int i = 0; i < out.length; i++)
		{
			if (drawn[i] == 1 && sizes[patches[i]] < SPECK * unit * unit)
				out[i] = 0;
		}

		return out;
	}

	private float[] darker(float[] light, double near, double round, double least, double steep)
	{
		float[] close = twice(light, Math.max(1, (int) (near * unit)));
		float[] wide = twice(light, Math.max(2, (int) (round * unit)));
		for (int i = 0; i < close.length; i++)
			close[i] = (float) Math.max(0, (wide[i] - close[i] - least) * steep);

		return close;
	}

	private int[] painted(float[] strokes)
	{
		int[] out = new int[at.length];
		for (int i = 0; i < out.length; i++)
		{
			double lead = Math.max(0, Math.min(1, 0.5 - gap[i]));
			int glass = lead < 1 ? glass(i, strokes[i]) : 0;
			out[i] = lead > 0 ? mix(glass, lead(i), lead) : glass;
		}

		return out;
	}

	/** Lead is a little lighter along its middle. */
	private int lead(int i)
	{
		double core = Math.max(0, Math.min(1, (-gap[i] / unit - 0.35) / 0.5));
		int grey = (int) (20 + 20 * core);
		return 0xFF000000 | grey << 16 | grey << 8 | grey + 3;
	}

	private int glass(int i, float stroke)
	{
		int piece = at[i];
		Sheet sheet = sheets[piece];
		int x = i % width;
		int y = i / width;
		double[] c = new double[3];
		for (int k = 0; k < 3; k++)
		{
			c[k] = sheet.colour(k, x / (double) width, y / (double) width);
			c[k] += (lab[i * 3 + k] - c[k]) * SCENE;
		}

		double along = (x * sheet.along + y * sheet.across) / unit;
		double across = (y * sheet.along - x * sheet.across) / unit;
		double streak = GlassNoise.at(along * 0.045 + piece * 13, across * 0.42 + piece * 7) * 0.6
			+ GlassNoise.at(along * 0.11 + piece * 5, across + piece * 3) * 0.4 - 0.5;
		double light = c[0] + (GlassNoise.of(piece, 77) - 0.5) * 0.045 + streak * 0.085;
		light = 0.5 + (light - 0.5) * 1.12 + 0.035;
		double in = gap[i] / unit;
		light += 0.05 * Math.exp(-Math.pow((in - 2.2) / 0.9, 2)) - 0.10 * Math.exp(-Math.max(0, in) / 1.3);
		light *= 1 - 0.59 * stroke;
		double rich = RICH * (1 + 0.25 * (GlassNoise.of(piece, 5) - 0.5));
		double tint = (GlassNoise.of(piece, 9) - 0.5) * 0.012;
		return Oklab.rgb((float) Math.max(0, Math.min(0.985, light)), (float) (c[1] * rich + tint),
			(float) (c[2] * rich + tint * 0.6));
	}

	private static int mix(int from, int to, double share)
	{
		int out = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8)
			out |= (int) ((from >> shift & 0xFF) * (1 - share) + (to >> shift & 0xFF) * share + 0.5) << shift;

		return out;
	}
}
