/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Keeps what the Field journal theme has drawn as pictures. Strokes and handwritten letters take far longer to draw
 * than a flat box, and a page shows the same ones in every frame, so each is drawn once and then copied, pixel for
 * pixel what drawing it again would give. A new page has more to draw than one frame has time for, so while the window
 * is painted each frame draws a share and shows the rest roughly, and a few frames later all is drawn. Whatever was
 * not shown for longest goes when there are too many. Holds no RuneLite types.
 */
final class PaperPrints
{
	/** How many pixels all kept pictures have together at most: a few pages of a large window. */
	private static final long KEPT_PIXELS = 7_000_000;

	/** Places closer together than this, in pixels, count as the same. */
	private static final double PLACES = 32;

	/** How much is drawn in one frame, in thousands of pixels, and what the smallest drawing counts for. */
	private static final double SHARE = 200;
	private static final double LEAST = 12;

	private static final Map<Object, BufferedImage> PRINTS = new LinkedHashMap<>(256, 0.75f, true);
	private static long pixels;
	private static double lastScale = 1;
	private static double left = Double.MAX_VALUE;
	private static long roughs;

	private PaperPrints()
	{
	}

	/**
	 * Draws something, from its picture when there is one.
	 *
	 * @param g the graphics
	 * @param bounds what the drawing stays inside
	 * @param hand whose drawing it is
	 * @param what tells it from anything else drawn in the same place
	 * @param painter draws it
	 * @param rough draws something like it quickly, for when this frame has no time for it
	 */
	static synchronized void draw(Graphics2D g, Rectangle2D bounds, Hand hand, Object what,
		Consumer<Graphics2D> painter, Consumer<Graphics2D> rough)
	{
		AffineTransform to = g.getTransform();
		double scale = to.getScaleX();
		boolean still = scale == lastScale && scale > 0 && to.getScaleY() == scale && to.getShearX() == 0
			&& to.getShearY() == 0;
		lastScale = scale;
		if (!still || hand.inkOnly)
		{
			painter.accept(g);
			return;
		}

		double x = to.getTranslateX() + bounds.getX() * scale;
		double y = to.getTranslateY() + bounds.getY() * scale;
		int across = (int) Math.floor(x);
		int up = (int) Math.floor(y);
		Object key = Arrays.asList(what, hand.place(bounds), scale, Math.round((x - across) * PLACES),
			Math.round((y - up) * PLACES), bounds.getWidth(), bounds.getHeight());
		BufferedImage print = PRINTS.get(key);
		if (print == null)
		{
			if (left <= 0)
			{
				Color color = g.getColor();
				roughs++;
				rough.accept(g);
				g.setColor(color);
				return;
			}

			left -= Math.max(LEAST, bounds.getWidth() * bounds.getHeight() * scale * scale / 1000);
			print = new BufferedImage((int) Math.ceil(bounds.getWidth() * scale) + 2,
				(int) Math.ceil(bounds.getHeight() * scale) + 2, BufferedImage.TYPE_INT_ARGB_PRE);
			Graphics2D own = print.createGraphics();
			own.setRenderingHints(g.getRenderingHints());
			own.translate(-across, -up);
			own.transform(to);
			painter.accept(own);
			own.dispose();
			keep(key, print);
		}

		g.setTransform(new AffineTransform());
		g.drawImage(print, across, up, null);
		g.setTransform(to);
	}

	/** Starts a frame of the window: from now until {@link #frameDone()} only a share of what is new is drawn. */
	static synchronized void frame()
	{
		left = SHARE;
	}

	/** Leaves what is new for the next frames, after something in this one that took long already. */
	static synchronized void enough()
	{
		if (left < Double.MAX_VALUE)
			left = 0;
	}

	/** Ends a frame of the window. Outside of one everything is drawn at once. */
	static synchronized void frameDone()
	{
		left = Double.MAX_VALUE;
	}

	/**
	 * Runs something that keeps what it draws, so nothing in it may be drawn roughly.
	 *
	 * @param work what draws
	 */
	static synchronized void whole(Runnable work)
	{
		double was = left;
		left = Double.MAX_VALUE;
		try
		{
			work.run();
		}
		finally
		{
			left = was;
		}
	}

	private static void keep(Object key, BufferedImage print)
	{
		PRINTS.put(key, print);
		pixels += size(print);
		Iterator<BufferedImage> oldest = PRINTS.values()
			.iterator();
		while (pixels > KEPT_PIXELS && PRINTS.size() > 1)
		{
			pixels -= size(oldest.next());
			oldest.remove();
		}
	}

	private static long size(BufferedImage print)
	{
		return (long) print.getWidth() * print.getHeight();
	}

	/** Forgets every picture, for when the window closes. */
	static synchronized void clear()
	{
		PRINTS.clear();
		pixels = 0;
	}

	/** @return how many things were shown roughly so far, so a picture that has one in it is not kept */
	static synchronized long roughs()
	{
		return roughs;
	}

	/** @return how many pictures are kept, for tests */
	static synchronized int size()
	{
		return PRINTS.size();
	}
}
