/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * When each pixel of a part has its turn in the Sketch animation: its distance from the place the part came from, made
 * uneven so the sheet and the colours spread with a ragged edge. Holds no RuneLite types.
 */
final class SketchSpread
{
	/** The latest turn a pixel can have; the earliest is 0. */
	static final int LAST = 255;

	/** How much of a turn is chance rather than distance. */
	private static final double ROUGH = 0.4;

	/** How many pixels apart the unevenness is worked out; between them it is blended. */
	private static final int STEP = 8;

	private static final double WIDE_SHARE = 0.68;
	private static final double WIDE = 70.0;
	private static final double NARROW = 24.0;

	/** How far a source may move, as a share of the part's diagonal, before its turns no longer fit. */
	private static final double NEAR = 0.04;

	final int width;
	final int height;
	final byte[] turns;
	private final double fromX;
	private final double fromY;

	/**
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @param fromX where the part comes from, in its own pixels; it may lie outside
	 * @param fromY where the part comes from, in its own pixels
	 */
	SketchSpread(int width, int height, double fromX, double fromY)
	{
		this.width = width;
		this.height = height;
		this.fromX = fromX;
		this.fromY = fromY;
		float[] raw = raw();
		float low = Float.MAX_VALUE;
		float high = -Float.MAX_VALUE;
		for (float value : raw)
		{
			low = Math.min(low, value);
			high = Math.max(high, value);
		}

		turns = new byte[raw.length];
		float span = high <= low ? 1 : high - low;
		for (int i = 0; i < raw.length; i++)
			turns[i] = (byte) Math.round(LAST * (raw[i] - low) / span);
	}

	/**
	 * @param w a part's width in pixels
	 * @param h its height
	 * @param x where it comes from
	 * @param y where it comes from
	 * @return whether these turns serve for that part
	 */
	boolean fits(int w, int h, double x, double y)
	{
		return w == width && h == height && Math.hypot(x - fromX, y - fromY) <= NEAR * Math.hypot(w, h);
	}

	/**
	 * @param pixel a pixel, counted row by row
	 * @return its turn, from 0 to {@link #LAST}
	 */
	int turn(int pixel)
	{
		return turns[pixel] & 0xFF;
	}

	private float[] raw()
	{
		int columns = width / STEP + 2;
		float[] grid = new float[columns * (height / STEP + 2)];
		for (int i = 0; i < grid.length; i++)
		{
			double x = i % columns * STEP;
			double y = i / columns * STEP;
			grid[i] = (float) (ROUGH * (WIDE_SHARE * noise(x / WIDE, y / WIDE, 1)
				+ (1 - WIDE_SHARE) * noise(x / NARROW, y / NARROW, 2)));
		}

		float[] out = new float[width * height];
		double share = (1 - ROUGH / 2) / Math.max(1, Math.hypot(width, height));
		for (int y = 0; y < height; y++)
		{
			int row = y / STEP * columns;
			float down = y % STEP / (float) STEP;
			double dy = (y - fromY) * (y - fromY);
			for (int x = 0; x < width; x++)
			{
				int at = row + x / STEP;
				float across = x % STEP / (float) STEP;
				float top = grid[at] + (grid[at + 1] - grid[at]) * across;
				float bottom = grid[at + columns] + (grid[at + columns + 1] - grid[at + columns]) * across;
				double far = Math.sqrt((x - fromX) * (x - fromX) + dy) * share;
				out[y * width + x] = (float) far + top + (bottom - top) * down;
			}
		}

		return out;
	}

	private static double noise(double x, double y, int seed)
	{
		int left = (int) Math.floor(x);
		int top = (int) Math.floor(y);
		double u = smooth(x - left);
		double v = smooth(y - top);
		double above = chance(left, top, seed) * (1 - u) + chance(left + 1, top, seed) * u;
		double below = chance(left, top + 1, seed) * (1 - u) + chance(left + 1, top + 1, seed) * u;
		return above * (1 - v) + below * v;
	}

	private static double smooth(double t)
	{
		return t * t * (3 - 2 * t);
	}

	/**
	 * Gives a number that looks random but is the same every time.
	 *
	 * @param x a place
	 * @param y a place
	 * @param seed picks another set of numbers
	 * @return the number, from 0 to 1
	 */
	static double chance(int x, int y, int seed)
	{
		int n = x * 374_761_393 + y * 668_265_263 + seed * 974_711;
		n = (n ^ n >>> 13) * 1_274_126_177;
		return ((n ^ n >>> 16) & 0xFFFF) / 65_535.0;
	}
}
