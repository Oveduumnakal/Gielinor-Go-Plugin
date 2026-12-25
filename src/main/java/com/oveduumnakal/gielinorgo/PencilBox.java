/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * Has pictures drawn in coloured pencil ({@link Pencil}) on a thread of its own, and keeps the last few drawings.
 * Painting asks and never waits: until a drawing is there the picture itself is shown, and the drawing then fades in
 * over it. The pictures of a creature that moves are drawn one after another; the first can be shown at once, and it
 * moves when all are done. Holds no RuneLite types.
 */
final class PencilBox
{
	/** How long a drawing that was not there yet takes to fade in, in milliseconds. */
	static final long FADE_MS = 300;

	/** How many pixels all drawings have together at most: the last few creatures and their backgrounds. */
	private static final long KEPT_PIXELS = 12_000_000;

	/** How long drawings are kept that nobody asks for, in milliseconds. */
	private static final long IDLE_MS = 60_000;

	/** Picks where strokes lie; the same for everything, so a drawing that is made again comes out the same. */
	private static final long SEED = 802;

	private final Executor executor;
	private final Map<Object, Drawing> drawings = new LinkedHashMap<>(16, 0.75f, true);
	private boolean asked;
	private long askedAt;

	/** @param executor where pictures are drawn; not the game thread */
	PencilBox(Executor executor)
	{
		this.executor = executor;
	}

	/**
	 * Lets the drawings go when nobody has asked for one lately.
	 *
	 * @param nowMs the time in milliseconds
	 */
	synchronized void sweep(long nowMs)
	{
		if (asked)
			askedAt = nowMs;

		asked = false;
		if (nowMs - askedAt > IDLE_MS)
			clear();
	}

	/** Lets every drawing go, for when the plugin stops. */
	synchronized void clear()
	{
		for (Drawing drawing : drawings.values())
			drawing.dropped = true;

		drawings.clear();
	}

	/** @return how many drawings are kept, for tests */
	synchronized int size()
	{
		return drawings.size();
	}

	/** One picture, or the pictures of one creature that moves, drawn at one size. */
	static final class Drawing
	{
		private final int width;
		private final int height;
		private final long pixels;
		private volatile List<BufferedImage> done = Collections.emptyList();
		private volatile boolean dropped;
		private boolean asked;
		private long since;

		private Drawing(int width, int height, int count)
		{
			pixels = (long) width * height * count;
			this.width = width;
			this.height = height;
		}

		/** @return how many of its pictures are drawn */
		int size()
		{
			return done.size();
		}

		/**
		 * @param index which picture
		 * @return the drawing of it
		 */
		BufferedImage at(int index)
		{
			return done.get(index);
		}

		/**
		 * Gives how far the drawing has faded in: at once when it was there the first time it was wanted.
		 *
		 * @param nowMs the time in milliseconds
		 * @return from 0 to 1
		 */
		double shown(long nowMs)
		{
			if (!asked)
				since = done.isEmpty() ? nowMs : nowMs - FADE_MS;

			asked = true;
			if (done.isEmpty())
				since = nowMs;

			return Math.max(0.0, Math.min(1.0, (nowMs - since) / (double) FADE_MS));
		}

		/**
		 * Has the drawing fade in again from now, for when something else is shown in its place.
		 *
		 * @param nowMs the time in milliseconds
		 */
		void hide(long nowMs)
		{
			asked = true;
			since = nowMs;
		}
	}

	/**
	 * Gives the drawing of a scene, and has it made when there is none.
	 *
	 * @param key tells the scene from others
	 * @param picture the scene
	 * @param width how wide it is shown
	 * @param height how high it is shown
	 * @return the drawing, which may have no picture yet
	 */
	Drawing scene(Object key, BufferedImage picture, int width, int height)
	{
		return drawing(key, Collections.singletonList(picture), width, height, false);
	}

	/**
	 * Gives the drawing of a creature, and has it made when there is none.
	 *
	 * @param key tells the creature from others, and standing from moving
	 * @param pictures its pictures, square, in order
	 * @param side how large they are shown
	 * @return the drawing, which may not have all pictures yet
	 */
	Drawing creature(Object key, List<BufferedImage> pictures, int side)
	{
		return drawing(key, pictures, side, side, true);
	}

	private synchronized Drawing drawing(Object key, List<BufferedImage> pictures, int width, int height,
		boolean creature)
	{
		asked = true;
		int w = Math.max(1, width);
		int h = Math.max(1, height);
		Drawing have = drawings.get(key);
		if (have != null && have.width == w && have.height == h)
			return have;

		if (have != null)
			have.dropped = true;

		Drawing next = new Drawing(w, h, pictures.size());
		drawings.put(key, next);
		trim();
		draw(next, new ArrayList<>(pictures), creature);
		return next;
	}

	/** Lets the drawings go that were not asked for longest, while there are too many. */
	private void trim()
	{
		long pixels = 0;
		for (Drawing drawing : drawings.values())
			pixels += drawing.pixels;

		Iterator<Drawing> oldest = drawings.values()
			.iterator();
		while (pixels > KEPT_PIXELS && drawings.size() > 2)
		{
			Drawing gone = oldest.next();
			pixels -= gone.pixels;
			gone.dropped = true;
			oldest.remove();
		}
	}

	/** Draws the next picture and hands in the one after it, so other work on the thread gets its turn between. */
	private void draw(Drawing drawing, List<BufferedImage> pictures, boolean creature)
	{
		executor.execute(() ->
		{
			if (drawing.dropped)
				return;

			List<BufferedImage> done = new ArrayList<>(drawing.done);
			BufferedImage large = large(pictures.get(done.size()), drawing.width * Pencil.FINE,
				drawing.height * Pencil.FINE);
			done.add(creature ? Pencil.creature(large, SEED) : Pencil.scene(large, SEED));
			drawing.done = done;
			if (done.size() < pictures.size())
				draw(drawing, pictures, creature);
		});
	}

	private static BufferedImage large(BufferedImage picture, int width, int height)
	{
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(picture, 0, 0, width, height, null);
		g.dispose();
		return out;
	}
}
