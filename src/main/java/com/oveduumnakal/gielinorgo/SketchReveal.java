/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.function.Supplier;

/**
 * Shows a part being drawn, for the Sketch animation. A bare sheet spreads from the place the part came from, the
 * part's own lines are drawn on it, each from one end to the other, and then the colours wash in behind them. Run
 * backwards, the colours drain, the lines are taken back and the sheet goes. The lines come from {@link SketchBook}
 * and may be a little late when the part is new: they then start late and are drawn faster. Later than
 * {@link #LATEST} they are left out and the colours come in early instead. Kept by {@link UiReveal}, one for each
 * place a part is shown. Each time a part opens it is drawn in another {@link SketchMix}, which it keeps until it has
 * closed. Holds no RuneLite types.
 */
final class SketchReveal
{
	/** How far into the drawing lines may still start; without any by then, the colours come in. */
	static final double LATEST = 0.3;

	private static final double SHEET_BY = 0.175;
	private static final double SHEET_EDGE = 0.15;
	private static final double LINES_FROM = 0.05;
	private static final double LINES_TO = 0.67;
	private static final double COLOUR_FROM = 0.56;

	/** How long the pen takes over one spot, as a share of the drawing. */
	private static final double WET = 0.02;

	/** How much sooner than the new page has come the old one is gone. */
	private static final double CLEARS = 2.4;
	private static final double CLEAR_EDGE = 0.1;

	/** A step back in the drawing larger than a frame makes: another part is being drawn in this place. */
	private static final double JUMP = 0.3;

	private static final int FULL = 256;

	private SketchSpread spread;
	private SketchBook.Sheet sheet;

	/** Whether the lines are still to be asked for. */
	private boolean waits;
	private SketchLines lines;
	private byte[] when;
	private double linesFrom;
	private SketchMix mix = SketchMix.PLAIN;

	/** How the colours of the mix come in, kept while the part is open so that it closes the same way. */
	private SketchBook.Wash wash;

	/** Whether the wash was late when the colours had to start: they spread instead, until the next opening. */
	private boolean late;

	/** Where the part came from when the wash was asked for, as shares of its size. */
	private double wideFrom;
	private double highFrom;

	/** When each pixel takes its colour in this drawing, or null before the colours start. */
	private byte[] colours;
	private double last;
	private BufferedImage canvas;

	/** @param next how the part is drawn from now on, for one that opens now */
	void renew(SketchMix next)
	{
		mix = next;
		wash = null;
		late = false;
		rest();
	}

	/** @return how the part is drawn now */
	SketchMix mix()
	{
		return mix;
	}

	/**
	 * Gets ready for a part that is open to close, when its size has changed since it opened.
	 *
	 * @param at where it is, in device pixels
	 * @param scale the window scale
	 */
	void ready(Rectangle at, double scale)
	{
		boolean busy = wash != null && wash.turns() == null;
		if (!busy && wash != null && !wash.fits(at.width, at.height))
			ask(at, wideFrom * at.width, highFrom * at.height, scale);
	}

	/** Says that the part is there in full or gone, so the next drawing starts afresh. */
	void rest()
	{
		sheet = null;
		lines = null;
		when = null;
		colours = null;
		spread = null;
	}

	/**
	 * Paints a part as far as it is drawn.
	 *
	 * @param g the graphics
	 * @param picture the finished part, in the top-left corner of the picture
	 * @param at where it goes, in device pixels
	 * @param from where it comes from, in device pixels
	 * @param progress how far it is drawn, from 0 to 1
	 * @param style the style it was painted in
	 * @param inked paints the part again with only what is inked in it, for finding the lines, or null to find them in
	 *     the picture itself
	 */
	void paint(Graphics2D g, BufferedImage picture, Rectangle at, Point2D from, double progress, WindowStyle style,
		Supplier<BufferedImage> inked)
	{
		int[] whole = pixels(picture);
		int stride = picture.getWidth();
		if (spread == null || spread.width != at.width || spread.height != at.height || progress < last - JUMP)
			begin(whole, stride, at, from, style, inked);
		else if (waits)
			look(whole, stride, style, inked);

		last = progress;
		if (lines == null && sheet != null && sheet.lines() != null && progress < LATEST)
		{
			take(sheet.lines());
			linesFrom = Math.max(LINES_FROM, progress);
		}

		int[] out = pixels(canvas(at));
		double colourFrom = progress >= LATEST && lines == null ? LATEST : COLOUR_FROM;
		if (colours == null && progress > colourFrom)
		{
			colours = pick();
			if (sheet != null && inked != null)
				SketchBook.looks(sheet, whole, stride);
		}

		compose(whole, stride, out, progress, colourFrom, style.theme());
		show(g, at);
	}

	/**
	 * Paints what is left of a part that makes way for another one, going from the source outward.
	 *
	 * @param g the graphics
	 * @param picture the part, in the top-left corner of the picture
	 * @param at where it goes, in device pixels
	 * @param from where the other one comes from, in device pixels
	 * @param gone how far it has gone, from 0 to 1
	 */
	void clear(Graphics2D g, BufferedImage picture, Rectangle at, Point2D from, double gone)
	{
		if (spread == null || !spread.fits(at.width, at.height, from.getX() - at.x, from.getY() - at.y))
			spread = spreadOf(at, from);

		int[] left = new int[SketchSpread.LAST + 1];
		for (int turn = 0; turn < left.length; turn++)
			left[turn] = share((turn / (double) SketchSpread.LAST - gone * CLEARS) / CLEAR_EDGE + 1);

		int[] whole = pixels(picture);
		int stride = picture.getWidth();
		int[] out = pixels(canvas(at));
		for (int y = 0; y < at.height; y++)
		{
			for (int x = 0; x < at.width; x++)
				out[y * at.width + x] = part(whole[y * stride + x], left[spread.turn(y * at.width + x)]);
		}

		show(g, at);
	}

	/** Asks for the lines. Painting the part once more for them takes a while, so that is left to the second frame. */
	private void look(int[] whole, int stride, WindowStyle style, Supplier<BufferedImage> inked)
	{
		waits = false;
		SketchBook book = SketchBook.shared();
		sheet = book == null ? null : book.sheet(whole, stride, spread, style,
			inked == null ? null : () -> pixels(inked.get()));
		take(sheet == null ? null : sheet.lines());
	}

	private void begin(int[] whole, int stride, Rectangle at, Point2D from, WindowStyle style,
		Supplier<BufferedImage> inked)
	{
		spread = spreadOf(at, from);
		SketchBook book = SketchBook.shared();
		sheet = book == null || inked == null ? null : book.known(whole, stride, spread, style);
		take(sheet == null ? null : sheet.lines());
		waits = inked != null && sheet == null;
		if (inked == null)
			look(whole, stride, style, null);

		linesFrom = LINES_FROM;
		colours = null;
		if (mix.fill != SketchFill.SPREAD && !late && (wash == null || !wash.fits(at.width, at.height)))
			ask(at, from.getX() - at.x, from.getY() - at.y, style.scale());
	}

	private void take(SketchLines found)
	{
		lines = found;
		when = found == null ? null : found.when(mix.order, mix.seed);
	}

	private void ask(Rectangle at, double x, double y, double scale)
	{
		wideFrom = x / at.width;
		highFrom = y / at.height;
		SketchBook book = SketchBook.shared();
		wash = book == null ? null : book.wash(mix, at.width, at.height, x, y, scale);
	}

	/** Gives when each pixel takes its colour, now that they start: by the mix, or spreading when that is late. */
	private byte[] pick()
	{
		byte[] own = late || wash == null ? null : wash.turns();
		late = own == null && mix.fill != SketchFill.SPREAD;
		return own == null ? spread.turns : own;
	}

	private static SketchSpread spreadOf(Rectangle at, Point2D from)
	{
		SketchBook book = SketchBook.shared();
		double x = from.getX() - at.x;
		double y = from.getY() - at.y;
		return book == null ? new SketchSpread(at.width, at.height, x, y) : book.spread(at.width, at.height, x, y);
	}

	/** Lays the sheet, the lines drawn so far and the colours that have washed in over one another. */
	private void compose(int[] whole, int stride, int[] out, double progress, double colourFrom, WindowTheme theme)
	{
		int[] laid = new int[SketchSpread.LAST + 1];
		int[] coloured = new int[SketchSpread.LAST + 1];
		byte[] taken = colours == null ? spread.turns : colours;
		double edge = late ? SketchFill.SPREAD.edge() : mix.fill.edge();
		double washed = (progress - colourFrom) / (1 - colourFrom) * (1 + edge);
		for (int turn = 0; turn < laid.length; turn++)
		{
			double key = turn / (double) SketchSpread.LAST;
			laid[turn] = share((progress / SHEET_BY - key) / SHEET_EDGE);
			coloured[turn] = share((washed - key) / edge);
		}

		int[] drawn = new int[FULL];
		double pen = lines == null ? -1 : (progress - linesFrom) / (LINES_TO - linesFrom);
		for (int moment = 0; moment < FULL; moment++)
			drawn[moment] = share((pen - moment / (double) SketchLines.LAST) / WET);

		int[] sheets = steps(theme.sheet());
		int[] inks = steps(theme.pencil());
		int w = spread.width;
		for (int y = 0; y < spread.height; y++)
		{
			for (int i = y * w, from = y * stride; i < (y + 1) * w; i++, from++)
			{
				int turn = spread.turn(i);
				int colour = coloured[taken[i] & 0xFF];
				int done = whole[from];
				if (colour >= FULL || done == 0)
				{
					out[i] = done;
					continue;
				}

				int base = sheets[laid[turn] * solid(done >>> 24) >> 8];
				if (lines != null && lines.ink[i] != 0)
					base = over(inks[(lines.ink[i] & 0xFF) * drawn[when[i] & 0xFF] >> 8], base);

				out[i] = colour == 0 ? base : part(done, colour) + part(base, FULL - colour);
			}
		}
	}

	/** Gives how much of the sheet lies under a pixel: none under a shadow, all of it under the part itself. */
	private static int solid(int alpha)
	{
		return Math.max(0, Math.min(FULL, (alpha - 128) * FULL / 76));
	}

	private static int share(double value)
	{
		return (int) Math.round(FULL * Math.max(0.0, Math.min(1.0, value)));
	}

	/** Gives a colour at every opacity from none to its own, multiplied by it. */
	private static int[] steps(Color color)
	{
		int[] out = new int[FULL + 1];
		for (int i = 0; i <= FULL; i++)
		{
			double alpha = color.getAlpha() / 255.0 * i / FULL;
			out[i] = (int) (255 * alpha) << 24 | (int) (color.getRed() * alpha) << 16
				| (int) (color.getGreen() * alpha) << 8 | (int) (color.getBlue() * alpha);
		}

		return out;
	}

	private static int part(int argb, int share)
	{
		return (argb >>> 8 & 0xFF00FF) * share & 0xFF00FF00 | (argb & 0xFF00FF) * share >>> 8 & 0xFF00FF;
	}

	private static int over(int top, int under)
	{
		int alpha = top >>> 24;
		return top + part(under, FULL - alpha - (alpha >> 7));
	}

	private static int[] pixels(BufferedImage image)
	{
		return ((DataBufferInt) image.getRaster()
			.getDataBuffer()).getData();
	}

	private BufferedImage canvas(Rectangle at)
	{
		if (canvas == null || canvas.getWidth() != at.width || canvas.getHeight() != at.height)
			canvas = new BufferedImage(at.width, at.height, BufferedImage.TYPE_INT_ARGB_PRE);

		return canvas;
	}

	private void show(Graphics2D g, Rectangle at)
	{
		AffineTransform saved = g.getTransform();
		g.setTransform(new AffineTransform());
		g.drawImage(canvas, at.x, at.y, null);
		g.setTransform(saved);
	}
}
