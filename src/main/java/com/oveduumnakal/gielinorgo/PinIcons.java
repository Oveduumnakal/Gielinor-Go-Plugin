/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The picture of the pin, pinned and not, rendered from {@link PinShapes} once for each size it is drawn at. A pin
 * that cannot be rendered gives null, and the button is then left empty with its click area and words.
 */
final class PinIcons
{
	/** How far the pin leans, in degrees; negative puts its head to the right. */
	private static final double LEAN = -40;

	private static final Logger log = LoggerFactory.getLogger(PinIcons.class);
	private static final Map<Integer, BufferedImage> CACHE = new HashMap<>();

	private PinIcons()
	{
	}

	/**
	 * Finds the pin's picture at one size, rendering it the first time.
	 *
	 * @param pinned whether it is the picture of a pinned thing
	 * @param pixels the side wanted; held between 1 and {@link JarIcons#LARGEST}
	 * @return the square picture, or null when there is none
	 */
	static synchronized BufferedImage source(boolean pinned, int pixels)
	{
		int side = Math.max(1, Math.min(JarIcons.LARGEST, pixels));
		int key = side * 2 + (pinned ? 1 : 0);
		BufferedImage cached = CACHE.get(key);
		if (cached != null)
			return cached;

		try
		{
			int edge = side <= 18 ? 0x73 : side <= 26 ? 0xA6 : 0xE0;
			BufferedImage image = JarRenderer.render(PinShapes.build(pinned),
				new JarFixedView(side, 0, Math.toRadians(LEAN)), new Rectangle(0, 0, side, side),
				side <= 96 ? 4 : 2, 0.5, edge);
			if (CACHE.size() >= JarIcons.LARGEST)
				CACHE.clear();

			CACHE.put(key, image);
			return image;
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: no picture for the pin", e);
			return null;
		}
	}

	/**
	 * Draws the pin sharply into a square.
	 *
	 * @param g the graphics
	 * @param pinned whether it is the picture of a pinned thing
	 * @param x the left edge of the square
	 * @param y the top edge
	 * @param size the side of the square
	 */
	static void draw(Graphics2D g, boolean pinned, double x, double y, double size)
	{
		CrispImages.draw(g, source(pinned, JarIcons.pixels(g, size)), x, y, size);
	}
}
