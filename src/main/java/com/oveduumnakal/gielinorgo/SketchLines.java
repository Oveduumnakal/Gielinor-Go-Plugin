/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Arrays;

/**
 * The lines of a painted part, found in its picture, for the Sketch animation: how much ink each pixel takes and when
 * the pen gets to it. Letters, borders and other thin marks are kept in full, and the edge between two areas becomes
 * one thin line. Each line is drawn from the end nearest the place the part came from to its other end, a long one
 * over more time. Finding them takes far longer than a frame has, so {@link SketchBook} does it on a thread of its
 * own. Once made it never changes. Holds no RuneLite types.
 */
final class SketchLines
{
	/** The last moment of the drawing; the first is 0. */
	static final int LAST = 250;

	private static final int MARGIN = 3;

	/**
	 * How thick a letter's strokes are at most, half the box a mark must stand out from, and how near the strongest
	 * mark beside it is looked for: in pixels, for each step of the font's size.
	 */
	private static final int STROKE = 2;
	private static final int BOX_ACROSS = 13;
	private static final int BOX_DOWN = 9;
	private static final int BESIDE = 3;
	private static final int SEEN_ALPHA = 150;

	/** How far a mark must stand out from what is around it, out of 255. */
	private static final int FAINTEST_MARK = 12;

	/** How far it must stand out as a share of the strongest mark beside it, so the haze round a letter is no line. */
	private static final double MARK_SHARE = 0.45;

	/** How much lighter or darker than both its sides a thin mark is, on dark windows and on paper. */
	private static final int THIN_ON_DARK = 22;
	private static final int THIN_ON_PAPER = 26;

	/** What joins a letter's strokes: pixels beside a thin mark that stand out nearly as much as it does. */
	private static final int JOIN_MARK = 24;
	private static final double JOIN_SHARE = 0.6;

	private static final int EDGE = 46;
	private static final int THIN_ROUNDS = 6;

	/** A line's share of the whole drawing's time: this much, and as much again for every so many pixels. */
	private static final double LINE_TIME = 0.05;
	private static final double LINE_PIXELS = 900.0;
	private static final double LONGEST_LINE = 0.5;

	/** How early or late a line may set off by chance. */
	private static final double LOOSE = 0.08;

	private static final int SHORTEST_LINE = 3;
	private static final int[] STEP_X = {1, 1, 0, -1, -1, -1, 0, 1};
	private static final int[] STEP_Y = {0, 1, 1, 1, 0, -1, -1, -1};

	final byte[] when;
	final byte[] ink;

	private SketchLines(byte[] when, byte[] ink)
	{
		this.when = when;
		this.ink = ink;
	}

	/**
	 * Finds the lines in a picture.
	 *
	 * @param argb the picture, row by row, its colours multiplied by their opacity
	 * @param spread when each pixel has its turn; it also gives the picture's size
	 * @param scale the window scale, for how thick letters are
	 * @param paper whether it is dark on bright
	 * @return the lines
	 */
	static SketchLines trace(int[] argb, SketchSpread spread, double scale, boolean paper)
	{
		Tracer tracer = new Tracer(argb, spread, scale, paper);
		tracer.findMarks();
		tracer.joinMarks();
		tracer.findEdges();
		tracer.thin();
		tracer.draw();
		tracer.fillMarks();
		return new SketchLines(tracer.when, tracer.ink);
	}

	/**
	 * @param argb a colour
	 * @return how light it is, from 0 to 255
	 */
	static int light(int argb)
	{
		return ((argb >> 16 & 0xFF) * 3 + (argb >> 8 & 0xFF) * 6 + (argb & 0xFF)) / 10;
	}

	/** One picture being traced. */
	private static final class Tracer
	{
		private final int[] argb;
		private final SketchSpread spread;
		private final double scale;
		private final int w;
		private final int h;
		private final int reach;
		private final int thinness;
		private final int[] light;
		private final int[] stands;
		private final int[] strongest;
		private final boolean[] mark;
		private final boolean[] line;
		private final byte[] when;
		private final byte[] ink;

		private Tracer(int[] argb, SketchSpread spread, double scale, boolean paper)
		{
			this.argb = argb;
			this.spread = spread;
			this.scale = Math.max(1.0, scale);
			w = spread.width;
			h = spread.height;
			int step = WindowFonts.step(WindowFonts.BODY_UNITS, scale);
			reach = STROKE * step;
			thinness = paper ? THIN_ON_PAPER : THIN_ON_DARK;
			light = new int[argb.length];
			for (int i = 0; i < argb.length; i++)
				light[i] = light(argb[i]);

			stands = standsOut(BOX_ACROSS * step, BOX_DOWN * step);
			strongest = strongestNear(BESIDE * step);
			mark = new boolean[argb.length];
			line = new boolean[argb.length];
			when = new byte[argb.length];
			ink = new byte[argb.length];
			Arrays.fill(when, (byte) LAST);
		}

		private boolean seen(int i)
		{
			return argb[i] >>> 24 >= SEEN_ALPHA;
		}

		/** Gives how much lighter each pixel is than the average of the box round it; darker is below 0. */
		private int[] standsOut(int across, int down)
		{
			int[] sum = new int[(w + 1) * (h + 1)];
			for (int y = 0; y < h; y++)
			{
				int run = 0;
				for (int x = 0; x < w; x++)
				{
					run += light[y * w + x];
					sum[(y + 1) * (w + 1) + x + 1] = sum[y * (w + 1) + x + 1] + run;
				}
			}

			int[] out = new int[light.length];
			for (int y = 0; y < h; y++)
			{
				int top = Math.max(0, y - down) * (w + 1);
				int bottom = Math.min(h, y + down + 1) * (w + 1);
				int rows = (bottom - top) / (w + 1);
				for (int x = 0; x < w; x++)
				{
					int left = Math.max(0, x - across);
					int right = Math.min(w, x + across + 1);
					int total = sum[bottom + right] - sum[top + right] - sum[bottom + left] + sum[top + left];
					out[y * w + x] = light[y * w + x] - total / ((right - left) * rows);
				}
			}

			return out;
		}

		/** Gives how far the strongest pixel near each stands out. */
		private int[] strongestNear(int near)
		{
			int[] across = new int[light.length];
			int[] out = new int[light.length];
			for (int i = 0; i < light.length; i++)
			{
				int x = i % w;
				for (int d = Math.max(-near, -x); d <= Math.min(near, w - 1 - x); d++)
					across[i] = Math.max(across[i], Math.abs(stands[i + d]));
			}

			for (int i = 0; i < light.length; i++)
			{
				int y = i / w;
				for (int d = Math.max(-near, -y); d <= Math.min(near, h - 1 - y); d++)
					out[i] = Math.max(out[i], across[i + d * w]);
			}

			return out;
		}

		/** Finds thin marks: strokes of letters, borders and the like, lighter or darker than both their sides. */
		private void findMarks()
		{
			for (int y = reach; y < h - reach; y++)
			{
				for (int x = reach; x < w - reach; x++)
				{
					int i = y * w + x;
					int out = stands[i];
					if (Math.abs(out) < FAINTEST_MARK || Math.abs(out) < MARK_SHARE * strongest[i] || !seen(i))
						continue;

					if (isThin(i, out < 0 ? -1 : 1))
						keep(i);
				}
			}
		}

		/**
		 * Tells whether a pixel stands out from both its sides, however near the next stroke of its letter is. A
		 * slanted stroke must also go on both ways, or the inside of every corner would count as one.
		 */
		private boolean isThin(int i, int way)
		{
			int least = way * light[i] - thinness;
			for (int d = 1; d <= reach; d++)
			{
				boolean falls = weaker(i - d * (w + 1), way, least) && weaker(i + d * (w + 1), way, least);
				boolean climbs = weaker(i - d * (w - 1), way, least) && weaker(i + d * (w - 1), way, least);
				boolean slanted = falls && !weaker(i - d * (w - 1), way, least) && !weaker(i + d * (w - 1), way, least)
					|| climbs && !weaker(i - d * (w + 1), way, least) && !weaker(i + d * (w + 1), way, least);
				if (slanted || weaker(i - d, way, least) && weaker(i + d, way, least)
					|| weaker(i - d * w, way, least) && weaker(i + d * w, way, least))
					return true;
			}

			return false;
		}

		private boolean weaker(int i, int way, int least)
		{
			return way * light[i] < least;
		}

		private void keep(int i)
		{
			mark[i] = true;
			line[i] = true;
			ink[i] = (byte) Math.round(255 * Math.min(1.0, 0.25 + Math.abs(stands[i]) / (double) strongest[i]));
		}

		/** Adds what joins the strokes of a letter, where they are as thick as they are long and so not thin marks. */
		private void joinMarks()
		{
			int[] found = new int[light.length];
			for (int round = 0; round <= reach; round++)
			{
				int count = 0;
				for (int y = 1; y < h - 1; y++)
				{
					for (int x = 1; x < w - 1; x++)
					{
						int i = y * w + x;
						if (!mark[i] && seen(i) && Math.abs(stands[i]) >= JOIN_MARK
							&& Math.abs(stands[i]) >= JOIN_SHARE * strongest[i] && besideMark(i))
							found[count++] = i;
					}
				}

				for (int n = 0; n < count; n++)
					keep(found[n]);
			}
		}

		private boolean besideMark(int i)
		{
			boolean dark = stands[i] < 0;
			return mark[i + 1] && stands[i + 1] < 0 == dark || mark[i - 1] && stands[i - 1] < 0 == dark
				|| mark[i + w] && stands[i + w] < 0 == dark || mark[i - w] && stands[i - w] < 0 == dark;
		}

		/** Finds the edges between areas, where no thin mark runs along them already. */
		private void findEdges()
		{
			for (int y = MARGIN; y < h - MARGIN; y++)
			{
				for (int x = MARGIN; x < w - MARGIN; x++)
				{
					int i = y * w + x;
					int across = Math.abs(light[i + 1] - light[i - 1]);
					int down = Math.abs(light[i + w] - light[i - w]);
					if (across + down <= EDGE || mark[i] || !seen(i))
						continue;

					int step = across >= down ? 2 : 2 * w;
					int most = Math.max(across, down);
					if (most >= Math.abs(light[i + step] - light[i]) && most > Math.abs(light[i] - light[i - step]))
						line[i] = !nearMark(i);
				}
			}
		}

		private boolean nearMark(int i)
		{
			return mark[i] || mark[i - 1] || mark[i + 1] || mark[i - w] || mark[i - w - 1] || mark[i - w + 1]
				|| mark[i + w] || mark[i + w - 1] || mark[i + w + 1];
		}

		/** Wears every line down to one pixel, by the method of Zhang and Suen. */
		private void thin()
		{
			int[] on = new int[light.length];
			int count = 0;
			for (int y = 1; y < h - 1; y++)
			{
				for (int x = 1; x < w - 1; x++)
				{
					if (line[y * w + x])
						on[count++] = y * w + x;
				}
			}

			int[] gone = new int[count];
			boolean more = true;
			for (int round = 0; round < THIN_ROUNDS && more; round++)
			{
				more = false;
				for (int half = 0; half < 2; half++)
				{
					int worn = 0;
					int left = 0;
					for (int n = 0; n < count; n++)
					{
						int i = on[n];
						if (!line[i])
							continue;

						on[left++] = i;
						if (wearsAway(i, half == 0))
							gone[worn++] = i;
					}

					count = left;
					for (int n = 0; n < worn; n++)
						line[gone[n]] = false;

					more |= worn > 0;
				}
			}
		}

		private boolean wearsAway(int i, boolean first)
		{
			int up = bit(i - w);
			int right = bit(i + 1);
			int down = bit(i + w);
			int left = bit(i - 1);
			int[] round = {up, bit(i - w + 1), right, bit(i + w + 1), down, bit(i + w - 1), left, bit(i - w - 1)};
			int sum = 0;
			int turns = 0;
			for (int n = 0; n < 8; n++)
			{
				sum += round[n];
				turns += round[(n + 1) % 8] & ~round[n];
			}

			if (sum < 2 || sum > 6 || turns != 1)
				return false;

			return first ? up * right * down == 0 && right * down * left == 0
				: up * right * left == 0 && up * down * left == 0;
		}

		private int bit(int i)
		{
			return line[i] ? 1 : 0;
		}

		/** Follows each line from an end, then what is left, which has no ends, and times it. */
		private void draw()
		{
			boolean[] done = new boolean[light.length];
			int[] path = new int[light.length];
			for (boolean loops : new boolean[] {false, true})
			{
				for (int i = 0; i < light.length; i++)
				{
					if (line[i] && !done[i] && (loops || neighbours(i) <= 1))
						time(path, follow(i, path, done));
				}
			}
		}

		private int neighbours(int i)
		{
			int count = 0;
			for (int d = 0; d < 8; d++)
				count += line[i + STEP_Y[d] * w + STEP_X[d]] ? 1 : 0;

			return count;
		}

		/** Walks along a line, going as straight on as it can. */
		private int follow(int start, int[] path, boolean[] done)
		{
			int count = 0;
			int at = start;
			int way = -1;
			while (true)
			{
				done[at] = true;
				path[count++] = at;
				int best = -1;
				int least = 9;
				for (int d = 0; d < 8; d++)
				{
					int next = at + STEP_Y[d] * w + STEP_X[d];
					int turn = way < 0 ? d % 2 : Math.min((d - way + 8) % 8, (way - d + 8) % 8);
					if (line[next] && !done[next] && turn < least)
					{
						least = turn;
						best = d;
					}
				}

				if (best < 0)
					return count;

				way = best;
				at += STEP_Y[best] * w + STEP_X[best];
			}
		}

		private void time(int[] path, int count)
		{
			double first = spread.turn(path[0]) / (double) SketchSpread.LAST;
			double last = spread.turn(path[count - 1]) / (double) SketchSpread.LAST;
			double takes = Math.min(LONGEST_LINE, LINE_TIME + count / (LINE_PIXELS * scale));
			double from = Math.min(first, last) * (1 - takes) * (1 - LOOSE)
				+ LOOSE * SketchSpread.chance(path[0] % w, path[0] / w, 3);
			for (int n = 0; n < count; n++)
			{
				int i = path[last < first ? count - 1 - n : n];
				int moment = (int) Math.round(LAST * Math.min(1.0, from + takes * n / count));
				if (mark[i])
					when[i] = (byte) moment;
				else if (count >= SHORTEST_LINE)
					dab(i, moment);
			}
		}

		/** Inks an edge line: solid in its middle and soft at its sides. */
		private void dab(int i, int moment)
		{
			put(i, moment, 255);
			put(i + 1, moment, 107);
			put(i + w, moment, 107);
			put(i - 1, moment, 56);
			put(i - w, moment, 56);
		}

		private void put(int i, int moment, int strength)
		{
			if (mark[i] || strength <= (ink[i] & 0xFF))
				return;

			ink[i] = (byte) strength;
			when[i] = (byte) moment;
		}

		/** Has the pen ink a thin mark over its full width: each pixel with the nearest of the line through it. */
		private void fillMarks()
		{
			for (int y = MARGIN; y < h - MARGIN; y++)
			{
				for (int x = MARGIN; x < w - MARGIN; x++)
				{
					int i = y * w + x;
					if (mark[i] && !line[i])
						when[i] = (byte) nearestMoment(i);
				}
			}
		}

		private int nearestMoment(int i)
		{
			for (int far = 1; far <= MARGIN; far++)
			{
				int soonest = LAST + 1;
				for (int d = -far; d <= reach; d++)
				{
					soonest = Math.min(soonest, Math.min(moment(i - far * w + d), moment(i + far * w + d)));
					soonest = Math.min(soonest, Math.min(moment(i + d * w - far), moment(i + d * w + far)));
				}

				if (soonest <= LAST)
					return soonest;
			}

			return (int) (LAST * (0.15 + 0.85 * spread.turn(i) / SketchSpread.LAST));
		}

		private int moment(int i)
		{
			return mark[i] && line[i] ? when[i] & 0xFF : LAST + 1;
		}
	}
}
