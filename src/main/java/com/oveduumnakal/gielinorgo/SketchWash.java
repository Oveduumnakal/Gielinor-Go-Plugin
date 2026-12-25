/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Works out when each pixel of a part takes its colour in the Sketch animation, for every {@link SketchFill} but the
 * plain spread, which {@link SketchSpread} does. A big part takes longer than a frame has, so {@link SketchBook} runs
 * this on a thread of its own. Holds no RuneLite types.
 */
final class SketchWash
{
	/** The window scale the sizes below were picked at; at other scales they grow and shrink with it. */
	private static final double PICKED_AT = 0.8;

	private static final int BLOTS_ACROSS = 4;
	private static final int BLOTS_DOWN = 3;
	private static final double BLOT_LATE = 40;
	private static final double BLOT_LATER = 230;
	private static final double BLOT_ROUGH = 70;

	/** How far apart hatching strokes are, across them. */
	private static final double HATCH_GAP = 4.24;
	private static final double SLANT = Math.sqrt(0.5);

	private static final double PATCH_WIDTH = 215;
	private static final double PATCH_HEIGHT = 200;

	/** How much longer than its own turn a patch is worked on, in turns, so patches overlap in time. */
	private static final double PATCH_TURNS = 3.3;
	private static final double AFTER_PATCHES = 2.6;

	/** A patch is scribbled over three times: loosely, loosely at another slant, then tightly. */
	private static final double[] PASS_SLANT = {0, 0.3, 0.12};
	private static final double[] PASS_GAP = {10, 8, 3.6};
	private static final double[] PASS_NEEDS = {0.3, 0.27, 0.2};
	private static final double[] PASS_WIDTH = {1.9, 1.9, 2.4};
	private static final double[] PASS_START = {0, 0.3, 0.58};
	private static final double[] PASS_TAKES = {0.36, 0.34, 0.42};

	/** How far apart the dabs of one stroke are. */
	private static final double DAB = 1.2;
	private static final float BARE = 2;

	private final int w;
	private final int h;
	private final double fromX;
	private final double fromY;
	private final double unit;
	private final int seed;

	private SketchWash(int width, int height, double fromX, double fromY, double scale, int seed)
	{
		w = width;
		h = height;
		this.fromX = Math.max(0, Math.min(w, fromX));
		this.fromY = Math.max(0, Math.min(h, fromY));
		unit = scale / PICKED_AT;
		this.seed = seed;
	}

	/**
	 * Works out the turns.
	 *
	 * @param mix how the colours come in and what the unevenness is made from
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @param fromX where the part comes from, in its own pixels; it may lie outside
	 * @param fromY where the part comes from, in its own pixels
	 * @param scale the window scale
	 * @return each pixel's turn, row by row, from 0 to {@link SketchSpread#LAST}
	 */
	static byte[] turns(SketchMix mix, int width, int height, double fromX, double fromY, double scale)
	{
		SketchWash wash = new SketchWash(width, height, fromX, fromY, scale, mix.seed);
		switch (mix.fill)
		{
			case BLOTS:
				return SketchSpread.turns(wash.blots());
			case HATCHING:
				return SketchSpread.turns(wash.hatching());
			case PENCIL:
				return SketchSpread.turns(wash.pencil());
			default:
				return new SketchSpread(width, height, fromX, fromY).turns;
		}
	}

	private double chance(int x, int y, int salt)
	{
		return SketchSpread.chance(x, y, seed * 31 + salt);
	}

	private static double within(double value)
	{
		return Math.max(0.0, Math.min(1.0, value));
	}

	/** Has twelve blots grow at once; the one where the part comes from has a start on the others. */
	private float[] blots()
	{
		int count = BLOTS_ACROSS * BLOTS_DOWN;
		double[] x = new double[count];
		double[] y = new double[count];
		double[] late = new double[count];
		x[0] = fromX;
		y[0] = fromY;
		for (int i = 1; i < count; i++)
		{
			x[i] = w * (i % BLOTS_ACROSS + 0.15 + 0.7 * chance(i, 0, 7)) / BLOTS_ACROSS;
			y[i] = h * (i / BLOTS_ACROSS + 0.15 + 0.7 * chance(i, 0, 8)) / BLOTS_DOWN;
			late[i] = (BLOT_LATE + BLOT_LATER * chance(i, 0, 9)) * share();
		}

		SketchSpread.Uneven rough = new SketchSpread.Uneven(w, h, seed * 10 + 201);
		float[] out = new float[w * h];
		for (int at = 0; at < out.length; at++)
		{
			int px = at % w;
			int py = at / w;
			double soonest = Double.MAX_VALUE;
			for (int i = 0; i < count; i++)
			{
				double room = soonest - late[i];
				double far = (px - x[i]) * (px - x[i]) + (py - y[i]) * (py - y[i]);
				if (room > 0 && far < room * room)
					soonest = late[i] + Math.sqrt(far);
			}

			out[at] = (float) (soonest + (rough.at(px, py) - 0.5) * BLOT_ROUGH * share());
		}

		return out;
	}

	/** Gives how big this part is beside the window the sizes were picked for, so a menu's blots are small. */
	private double share()
	{
		return Math.hypot(w, h) / 780.0;
	}

	/** Draws slanted strokes one after another, each along its length, and then fills what is between them. */
	private float[] hatching()
	{
		double gap = Math.max(3.0, HATCH_GAP * unit);
		double reach = (w + h) * SLANT;
		SketchSpread.Uneven rough = new SketchSpread.Uneven(w, h, seed * 10 + 201);
		float[] out = new float[w * h];
		for (int at = 0; at < out.length; at++)
		{
			int x = at % w;
			int y = at / w;
			double across = (x + y) * SLANT + (rough.at(x, y) - 0.5) * 2 * unit;
			double along = (y + w - x) * SLANT;
			int stroke = (int) Math.floor(across / gap);
			double inked = within((0.22 - Math.abs(across / gap - stroke - 0.5)) * 7 + 0.5);
			double start = 0.8 * within(across / reach) + 0.15 * along / reach + 0.05 * chance(stroke, 0, 1);
			double between = 0.36 + 0.64 * start;
			out[at] = (float) (between + (0.62 * start - between) * inked);
		}

		return out;
	}

	/**
	 * Scribbles in one patch after another with a zigzag that never lifts, three times each. The first strokes only
	 * reach the high spots of the paper, and what is still bare after the last ones closes when its patch is done.
	 */
	private float[] pencil()
	{
		int columns = Math.max(2, (int) Math.round(w / (PATCH_WIDTH * unit)));
		int rows = Math.max(2, (int) Math.round(h / (PATCH_HEIGHT * unit)));
		double slot = 1 / (columns * rows + AFTER_PATCHES);
		float[] grain = grain();
		float[] out = new float[w * h];
		Arrays.fill(out, BARE);
		double[] done = new double[columns * rows];
		boolean up = fromY > h / 2.0;
		boolean left = fromX < w / 2.0;
		for (int k = 0; k < done.length; k++)
		{
			int row = up ? rows - 1 - k / columns : k / columns;
			int column = k / columns % 2 == 0 == left ? k % columns : columns - 1 - k % columns;
			done[row * columns + column] = Math.min(1.0, (k + PATCH_TURNS) * slot);
			double patchW = w / (double) columns;
			double patchH = h / (double) rows;
			for (int pass = 0; pass < PASS_GAP.length; pass++)
			{
				List<double[]> ends = zigzag(k, pass, column * patchW, row * patchH, patchW, patchH);
				double start = slot * (k + PATCH_TURNS * PASS_START[pass]);
				scribble(ends, k, pass, start, slot * PATCH_TURNS * PASS_TAKES[pass], grain, out);
			}
		}

		close(out, grain, done, columns, rows);
		return out;
	}

	/** Gives how high the paper is at each pixel, from 0 to 1. */
	private float[] grain()
	{
		SketchSpread.Uneven soft = new SketchSpread.Uneven(w, h, 3, 2.3 * Math.max(1.0, unit), 62);
		float[] out = new float[w * h];
		for (int at = 0; at < out.length; at++)
			out[at] = (float) (0.5 * SketchSpread.chance(at % w, at / w, 61) + 0.5 * soft.at(at % w, at / w));

		return out;
	}

	/** Gives the corners of one zigzag over a patch: slanted lines across it with uneven ends, joined up. */
	private List<double[]> zigzag(int patch, int pass, double left, double top, double width, double height)
	{
		double slant = -0.95 + (chance(patch, 1, 70) - 0.5) * 0.5 + PASS_SLANT[pass]
			+ (pass == 1 ? 0.2 * chance(patch, 2, 70) : 0);
		double c = Math.cos(slant);
		double s = Math.sin(slant);
		double middleX = left + width / 2;
		double middleY = top + height / 2;
		double reach = Math.hypot(width, height) / 2 + 8 * unit;
		double loose = Math.min(34 * unit, 0.3 * Math.min(width, height));
		List<double[]> ends = new ArrayList<>();
		int line = 0;
		for (double o = -reach; o <= reach; line++)
		{
			double x = middleX - s * o;
			double y = middleY + c * o;
			o += PASS_GAP[pass] * unit * (0.55 + 0.9 * chance(line, patch, 71 + pass));
			double enters = Math.max(Math.min((left - x) / c, (left + width - x) / c),
				Math.min((top - y) / s, (top + height - y) / s));
			double leaves = Math.min(Math.max((left - x) / c, (left + width - x) / c),
				Math.max((top - y) / s, (top + height - y) / s));
			if (leaves < enters)
				continue;

			double first = enters + loose * (0.18 - chance(line, patch, 74 + pass));
			double last = leaves - loose * (0.18 - chance(line, patch, 77 + pass));
			boolean back = ends.size() % 4 == 2;
			ends.add(new double[] {x + c * (back ? last : first), y + s * (back ? last : first)});
			ends.add(new double[] {x + c * (back ? first : last), y + s * (back ? first : last)});
		}

		return ends;
	}

	/** Moves the pencil along a zigzag, a little bowed between its corners and pressed harder in the middle. */
	private void scribble(List<double[]> ends, int patch, int pass, double start, double takes, float[] grain,
		float[] out)
	{
		double length = 0;
		for (int i = 1; i < ends.size(); i++)
			length += far(ends.get(i - 1), ends.get(i));

		double gone = 0;
		double wide = PASS_WIDTH[pass] * Math.max(0.8, unit);
		for (int i = 1; i < ends.size(); i++)
		{
			double[] a = ends.get(i - 1);
			double[] b = ends.get(i);
			double whole = Math.max(1.0, far(a, b));
			double bow = 9 * unit * (chance(i, patch, 80) - 0.3);
			for (double at = 0; at < whole; at += DAB * Math.max(0.8, unit))
			{
				double t = at / whole;
				double arch = Math.sin(Math.PI * t);
				double x = a[0] + (b[0] - a[0]) * t + (b[1] - a[1]) / whole * arch * bow;
				double y = a[1] + (b[1] - a[1]) * t - (b[0] - a[0]) / whole * arch * bow;
				double needs = PASS_NEEDS[pass] + 0.16 * (1 - arch) - 0.05;
				dab(x, y, wide, needs, (float) (start + takes * (gone + at) / length), grain, out);
			}

			gone += whole;
		}
	}

	private static double far(double[] a, double[] b)
	{
		return Math.hypot(b[0] - a[0], b[1] - a[1]);
	}

	/** Colours the high spots under the pencil's tip that are not coloured sooner. */
	private void dab(double x, double y, double wide, double needs, float when, float[] grain, float[] out)
	{
		int bottom = Math.min(h - 1, (int) Math.floor(y + wide));
		int right = Math.min(w - 1, (int) Math.floor(x + wide));
		for (int py = Math.max(0, (int) Math.ceil(y - wide)); py <= bottom; py++)
		{
			for (int px = Math.max(0, (int) Math.ceil(x - wide)); px <= right; px++)
			{
				int at = py * w + px;
				if (when >= out[at])
					continue;

				double off = (px - x) * (px - x) + (py - y) * (py - y);
				if (off <= wide * wide && grain[at] > needs + 0.1 * Math.sqrt(off) * PASS_WIDTH[0] / wide)
					out[at] = when;
			}
		}
	}

	/** Gives what is still bare its turn: when the patch it is in is done, with uneven borders between patches. */
	private void close(float[] out, float[] grain, double[] done, int columns, int rows)
	{
		double cell = 26 * unit;
		SketchSpread.Uneven down = new SketchSpread.Uneven(w, h, SketchSpread.STEP, cell, 63);
		SketchSpread.Uneven across = new SketchSpread.Uneven(w, h, SketchSpread.STEP, cell, 64);
		double wander = Math.min(110 * unit, 0.5 * Math.min(w / (double) columns, h / (double) rows));
		for (int at = 0; at < out.length; at++)
		{
			if (out[at] < BARE)
				continue;

			int x = at % w;
			int y = at / w;
			double rough = (grain[at] - 0.5) * wander / 2;
			double movedX = x + (across.at(x, y) - 0.5) * wander + rough;
			double movedY = y + (down.at(x, y) - 0.5) * wander + rough;
			int column = (int) Math.max(0, Math.min(columns - 1, movedX * columns / w));
			int row = (int) Math.max(0, Math.min(rows - 1, movedY * rows / h));
			out[at] = (float) Math.min(1.1, done[row * columns + column] + 0.02 + 0.1 * (1 - grain[at]));
		}
	}
}
