/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * Finds the lines of parts for the Sketch animation on a thread of its own, and keeps the last few it found. A part
 * that is shown again looks nearly the same, so its lines are there from the first frame; one shown for the first
 * time gets them a few frames late. It also works out how colours come in, which is only needed later in the drawing.
 * Holds no RuneLite types.
 */
final class SketchBook
{
	/** How many parts' lines are kept: the window, its pages and a few pop-ups. */
	private static final int KEPT = 12;

	private static volatile SketchBook shared;

	private final Executor tracer;
	private final Deque<Sheet> sheets = new ArrayDeque<>();
	private SketchSpread latest;

	/** @param tracer runs the work of finding lines, away from the game thread */
	SketchBook(Executor tracer)
	{
		this.tracer = tracer;
	}

	/**
	 * Sets the book every part draws from. The plugin sets it when it starts and clears it when it stops.
	 *
	 * @param book the book, or null for none, which leaves the lines out
	 */
	static void share(SketchBook book)
	{
		shared = book;
	}

	/** @return the book every part draws from, or null when there is none */
	static SketchBook shared()
	{
		return shared;
	}

	/** One part's lines, there once they are found. */
	static final class Sheet
	{
		final SketchSpread spread;
		private volatile Pattern pattern;
		private final boolean paper;
		private final long hand;
		private volatile SketchLines lines;

		private Sheet(SketchSpread spread, Pattern pattern, boolean paper, long hand)
		{
			this.hand = hand;
			this.spread = spread;
			this.pattern = pattern;
			this.paper = paper;
		}

		/** @return the lines, or null while they are still being looked for */
		SketchLines lines()
		{
			return lines;
		}
	}

	/** When each pixel of one part takes its colour, there once it is worked out. */
	static final class Wash
	{
		private final int width;
		private final int height;
		private volatile byte[] turns;

		private Wash(int width, int height)
		{
			this.width = width;
			this.height = height;
		}

		/**
		 * @param w a part's width in pixels
		 * @param h its height
		 * @return whether this is for a part of that size
		 */
		boolean fits(int w, int h)
		{
			return w == width && h == height;
		}

		/** @return the turns, or null while they are still being worked out */
		byte[] turns()
		{
			return turns;
		}
	}

	/** A quick note of where a picture has edges, to tell whether another shows much the same. */
	static final class Pattern
	{
		private static final int STEP = 5;
		private static final int EDGE = 20;

		/** The share of all the edges in two pictures that both must have to count as the same. */
		private static final double ALIKE = 0.8;

		private final boolean[] edges;

		/**
		 * @param argb the picture
		 * @param stride how many pixels one of its rows takes
		 * @param width the width to look at
		 * @param height the height to look at
		 */
		Pattern(int[] argb, int stride, int width, int height)
		{
			int columns = Math.max(0, (width - 2 + STEP - 1) / STEP);
			int rows = (height + STEP - 1) / STEP;
			edges = new boolean[columns * rows];
			for (int i = 0; i < edges.length; i++)
			{
				int at = i / columns * STEP * stride + i % columns * STEP;
				edges[i] = Math.abs(SketchLines.light(argb[at]) - SketchLines.light(argb[at + 2])) > EDGE;
			}
		}

		/**
		 * @param other the note of another picture
		 * @return whether the two pictures show much the same
		 */
		boolean alike(Pattern other)
		{
			if (edges.length != other.edges.length)
				return false;

			int both = 0;
			int either = 0;
			for (int i = 0; i < edges.length; i++)
			{
				both += edges[i] && other.edges[i] ? 1 : 0;
				either += edges[i] || other.edges[i] ? 1 : 0;
			}

			return both >= ALIKE * either;
		}
	}

	/**
	 * Gives the lines of a part, looking for them when no part like it was drawn lately.
	 *
	 * @param argb the part's picture, whose colours are multiplied by their opacity; it is copied before this returns
	 * @param stride how many pixels one of its rows takes
	 * @param spread when each pixel has its turn
	 * @param style the style it was painted in
	 * @param inked gives the same picture with only what is inked in it, or null to find the lines in the picture
	 * @return the sheet its lines are on, or will be
	 */
	Sheet sheet(int[] argb, int stride, SketchSpread spread, WindowStyle style, Supplier<int[]> inked)
	{
		int w = spread.width;
		int h = spread.height;
		boolean paper = style.theme().paper();
		Pattern pattern = new Pattern(argb, stride, w, h);
		long hand = paper ? style.hand().seed : 0;
		Sheet known = find(spread, pattern, paper, hand);
		if (known != null)
			return known;

		int[] copy = inked == null ? new int[w * h] : inked.get();
		for (int y = 0; y < h && inked == null; y++)
			System.arraycopy(argb, y * stride, copy, y * w, w);

		Sheet sheet = new Sheet(spread, pattern, paper, hand);
		synchronized (sheets)
		{
			sheets.addFirst(sheet);
			while (sheets.size() > KEPT)
				sheets.removeLast();
		}

		double scale = style.scale();
		tracer.execute(() -> sheet.lines = SketchLines.trace(copy, spread, scale, paper));
		return sheet;
	}

	/**
	 * Starts working out when each pixel of a part takes its colour.
	 *
	 * @param mix how the part is drawn
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @param fromX where it comes from, in its own pixels
	 * @param fromY where it comes from, in its own pixels
	 * @param scale the window scale
	 * @return what the turns are on, or will be
	 */
	Wash wash(SketchMix mix, int width, int height, double fromX, double fromY, double scale)
	{
		Wash wash = new Wash(width, height);
		tracer.execute(() -> wash.turns = SketchWash.turns(mix, width, height, fromX, fromY, scale));
		return wash;
	}

	/**
	 * Gives the sheet of a part that was shown before, without looking for lines.
	 *
	 * @param argb the picture
	 * @param stride how many pixels a row of the picture has
	 * @param spread how the part spreads
	 * @param style the style it was painted in
	 * @return the sheet, or null for a part that is new
	 */
	Sheet known(int[] argb, int stride, SketchSpread spread, WindowStyle style)
	{
		boolean paper = style.theme().paper();
		return find(spread, new Pattern(argb, stride, spread.width, spread.height), paper,
			paper ? style.hand().seed : 0);
	}

	/**
	 * Remembers how a part looks now that all of it is drawn, so its lines are found again when it closes.
	 *
	 * @param sheet the part's sheet
	 * @param argb the picture
	 * @param stride how many pixels a row of the picture has
	 */
	static void looks(Sheet sheet, int[] argb, int stride)
	{
		sheet.pattern = new Pattern(argb, stride, sheet.spread.width, sheet.spread.height);
	}

	private Sheet find(SketchSpread spread, Pattern pattern, boolean paper, long hand)
	{
		synchronized (sheets)
		{
			for (Iterator<Sheet> each = sheets.iterator(); each.hasNext();)
			{
				Sheet sheet = each.next();
				if (sheet.paper != paper || sheet.hand != hand || sheet.spread != spread
					|| !sheet.pattern.alike(pattern))
					continue;

				each.remove();
				sheets.addFirst(sheet);
				return sheet;
			}

			return null;
		}
	}

	/**
	 * Gives when each pixel of a part has its turn, worked out again only for a new size or source.
	 *
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @param fromX where it comes from, in its own pixels
	 * @param fromY where it comes from, in its own pixels
	 * @return the turns
	 */
	SketchSpread spread(int width, int height, double fromX, double fromY)
	{
		synchronized (sheets)
		{
			for (Sheet sheet : sheets)
			{
				if (sheet.spread.fits(width, height, fromX, fromY))
					return sheet.spread;
			}

			if (latest == null || !latest.fits(width, height, fromX, fromY))
				latest = new SketchSpread(width, height, fromX, fromY);

			return latest;
		}
	}
}
