/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * Lays thin see-through strokes on a sheet, many thousands a second. A stroke covers each pixel once, however often it
 * bends over it, as one line drawn by Java would; but as it only knows thin lines with round ends it is several times
 * as fast. A sheet can be closed in places; no stroke is laid that runs only there.
 */
final class PencilLines
{
	/** How many points a stroke has at most; it is cut off after that. */
	static final int MOST_POINTS = 64;

	private final int[] argb;
	private final int w;
	private final int h;

	/** How large the pad is that a stroke is worked out on; none reaches further. A power of two. */
	private static final int PAD = 128;

	/**
	 * The stroke being laid: its corners, how much of each pixel it covers, and which pixels those are. The pad stands
	 * for whichever part of the sheet the stroke is on: jumping about in a table as large as the sheet would be slow.
	 */
	private final float[] xs = new float[MOST_POINTS];
	private final float[] ys = new float[MOST_POINTS];
	private int points;
	private final float[] covers = new float[PAD * PAD];
	private final int[] touched = new int[PAD * PAD];
	private final int[] pads = new int[PAD * PAD];
	private int touches;

	/** Which tiles may be drawn on, or null for all; and the tile each column and row lies in. */
	private boolean[] open;
	private final int[] column;
	private final int[] row;

	/**
	 * @param argb the sheet's pixels, row by row
	 * @param w how many pixels a row has
	 * @param tile how large a tile is
	 */
	PencilLines(int[] argb, int w, int tile)
	{
		this.argb = argb;
		this.w = w;
		h = argb.length / w;
		column = new int[w];
		row = new int[h];
		int across = (w + tile - 1) / tile;
		for (int x = 0; x < w; x++)
			column[x] = x / tile;

		for (int y = 0; y < h; y++)
			row[y] = y / tile * across;
	}

	/** @param tiles which tiles may be drawn on, row by row, or null for all */
	void open(boolean[] tiles)
	{
		open = tiles;
	}

	/**
	 * Puts the pencil down.
	 *
	 * @param x how far across
	 * @param y how far down
	 */
	void from(double x, double y)
	{
		points = 0;
		to(x, y);
	}

	/**
	 * Leads the pencil on.
	 *
	 * @param x how far across
	 * @param y how far down
	 */
	void to(double x, double y)
	{
		if (points == MOST_POINTS)
			return;

		xs[points] = (float) x;
		ys[points++] = (float) y;
	}

	/** @return whether the pencil has not moved since it was put down */
	boolean still()
	{
		return points < 2;
	}

	/**
	 * Lays the stroke that was led on the sheet.
	 *
	 * @param width how wide it is
	 * @param rgb its colour
	 * @param strength how solid it is, from 0 to 255
	 */
	void lay(double width, int rgb, int strength)
	{
		float reach = (float) width / 2 + 0.5f;
		for (int i = 1; i < points; i++)
		{
			if (open == null || isOpen(xs[i - 1], ys[i - 1]) || isOpen(xs[i], ys[i]))
				cover(xs[i - 1], ys[i - 1], xs[i], ys[i], reach);
		}

		float solid = strength / 255f;
		for (int i = 0; i < touches; i++)
		{
			int at = touched[i];
			int on = pads[i];
			argb[at] = over(argb[at], rgb, covers[on] * solid);
			covers[on] = 0;
		}

		touches = 0;
	}

	private boolean isOpen(float x, float y)
	{
		return open[row[Math.max(0, Math.min(h - 1, (int) y))] + column[Math.max(0, Math.min(w - 1, (int) x))]];
	}

	/** Notes how much of each pixel one straight piece covers, where that is more than the stroke already does. */
	private void cover(float ax, float ay, float bx, float by, float reach)
	{
		float dx = bx - ax;
		float dy = by - ay;
		float square = Math.max(1e-6f, dx * dx + dy * dy);
		float part = 1 / square;
		float most = reach * reach;
		float full = (reach - 1) * Math.abs(reach - 1);
		float side = reach * (float) Math.sqrt(square);
		boolean flat = Math.abs(dy) < 0.05f;
		float slope = flat ? 0 : dx / dy;
		float spread = flat ? w : Math.abs(side / dy);
		float low = Math.min(ax, bx) - reach;
		float high = Math.max(ax, bx) + reach;
		int top = Math.max(0, (int) (Math.min(ay, by) - reach));
		int bottom = Math.min(h - 1, (int) (Math.max(ay, by) + reach));
		for (int y = top; y <= bottom; y++)
		{
			float py = y + 0.5f - ay;
			float middle = ax + py * slope;
			int left = (int) Math.max(0, Math.max(low, middle - spread) - 0.5f);
			int right = (int) Math.min(w - 1, Math.min(high, middle + spread));
			for (int x = left; x <= right; x++)
			{
				float px = x + 0.5f - ax;
				float along = (px * dx + py * dy) * part;
				along = along < 0 ? 0 : along > 1 ? 1 : along;
				float offX = px - along * dx;
				float offY = py - along * dy;
				float off = offX * offX + offY * offY;
				if (off < most)
					note(x, y, off <= full ? 1 : reach - (float) Math.sqrt(off));
			}
		}
	}

	private void note(int x, int y, float cover)
	{
		int on = (y & PAD - 1) * PAD + (x & PAD - 1);
		float have = covers[on];
		if (cover <= have)
			return;

		if (have == 0)
		{
			pads[touches] = on;
			touched[touches++] = y * w + x;
		}

		covers[on] = cover;
	}

	private static int over(int under, int rgb, float amount)
	{
		if (under >>> 24 == 255)
		{
			int part = (int) (amount * 256 + 0.5f);
			int rest = 256 - part;
			int both = (under & 0xFF00FF) * rest + (rgb & 0xFF00FF) * part + 0x800080 >>> 8 & 0xFF00FF;
			int green = (under & 0xFF00) * rest + (rgb & 0xFF00) * part + 0x8000 >>> 8 & 0xFF00;
			return 0xFF000000 | both | green;
		}

		float below = (under >>> 24) / 255f * (1 - amount);
		float all = amount + below;
		if (all <= 0)
			return under;

		float share = amount / all;
		int red = (int) ((under >> 16 & 0xFF) * (1 - share) + (rgb >> 16 & 0xFF) * share + 0.5f);
		int green = (int) ((under >> 8 & 0xFF) * (1 - share) + (rgb >> 8 & 0xFF) * share + 0.5f);
		int blue = (int) ((under & 0xFF) * (1 - share) + (rgb & 0xFF) * share + 0.5f);
		return (int) (all * 255 + 0.5f) << 24 | red << 16 | green << 8 | blue;
	}
}
