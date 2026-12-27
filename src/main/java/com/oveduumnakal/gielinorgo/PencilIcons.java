/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * Has the small pictures on the Field journal's bubbles drawn in coloured pencil ({@link Pencil}), each once and larger
 * than it is shown: at the size of a bubble there are too few pixels for a stroke, and the drawing scaled down stays
 * clear. Painting never waits: the picture itself is given until its drawing is there. Holds no RuneLite types.
 */
final class PencilIcons
{
	/** How large a drawing is made, in pixels. */
	static final int SIDE = 48;

	private static final long SEED = 814;

	/** From how solid on a pixel belongs to the thing itself and not to its soft edge. */
	private static final int INSIDE = 40;
	private static final int WHITE = 0xFF;
	private static final Map<Object, BufferedImage> DRAWN = new HashMap<>();
	private static final Set<Object> ASKED = new HashSet<>();
	private static Executor thread = Runnable::run;

	private PencilIcons()
	{
	}

	/**
	 * Says where the drawings are made, and forgets those there are.
	 *
	 * @param executor runs the drawing; without one asked for, it is done at once
	 */
	static synchronized void drawOn(Executor executor)
	{
		thread = executor;
		clear();
	}

	/** Forgets every drawing. */
	static synchronized void clear()
	{
		DRAWN.clear();
		ASKED.clear();
	}

	/**
	 * Gives the drawing of a picture, and has it made when there is none.
	 *
	 * @param key tells the picture from others
	 * @param picture the picture, square
	 * @return the drawing, or the picture itself while that is not there
	 */
	static BufferedImage of(Object key, BufferedImage picture)
	{
		Executor on;
		synchronized (PencilIcons.class)
		{
			BufferedImage have = DRAWN.get(key);
			if (have != null)
				return have;

			on = ASKED.add(key) ? thread : null;
		}

		if (on != null)
			on.execute(() -> draw(key, picture));

		return drawn(key, picture);
	}

	private static synchronized BufferedImage drawn(Object key, BufferedImage picture)
	{
		return DRAWN.getOrDefault(key, picture);
	}

	private static void draw(Object key, BufferedImage picture)
	{
		BufferedImage drawing = Pencil.creature(CrispImages.scaled(backed(picture), SIDE * Pencil.FINE), SEED);
		synchronized (PencilIcons.class)
		{
			if (ASKED.contains(key))
				DRAWN.put(key, drawing);
		}
	}

	/** Puts white behind what can be seen through, such as a jar's glass, or the pencil would shade it dark. */
	private static BufferedImage backed(BufferedImage picture)
	{
		int w = picture.getWidth();
		int h = picture.getHeight();
		int[] argb = picture.getRGB(0, 0, w, h, null, 0, w);
		for (int i = 0; i < argb.length; i++)
		{
			int alpha = argb[i] >>> 24;
			if (alpha < INSIDE)
				continue;

			int out = WHITE << 24;
			for (int shift = 0; shift < 24; shift += 8)
				out |= ((argb[i] >> shift & 0xFF) * alpha + WHITE * (255 - alpha)) / 255 << shift;

			argb[i] = out;
		}

		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		out.setRGB(0, 0, w, h, argb, 0, w);
		return out;
	}
}
