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
 * The small picture of each held item, rendered from {@link HeldShapes} once for each size it is drawn at. An item
 * that cannot be rendered gives null, and the caller then shows text only.
 */
final class HeldIcons
{
	private static final Logger log = LoggerFactory.getLogger(HeldIcons.class);
	private static final Map<Integer, BufferedImage> CACHE = new HashMap<>();

	private HeldIcons()
	{
	}

	/**
	 * Finds an item's picture at one size, rendering it the first time.
	 *
	 * @param item the item, or null
	 * @param pixels the side wanted; held between 1 and {@link JarIcons#LARGEST}
	 * @return the square picture, or null when there is none
	 */
	static synchronized BufferedImage source(HeldItem item, int pixels)
	{
		if (item == null)
			return null;

		int side = Math.max(1, Math.min(JarIcons.LARGEST, pixels));
		int key = item.ordinal() * (JarIcons.LARGEST + 1) + side;
		BufferedImage cached = CACHE.get(key);
		if (cached != null)
			return cached;

		try
		{
			int edge = side <= 18 ? 0x73 : side <= 26 ? 0xA6 : 0xE0;
			BufferedImage image = JarRenderer.render(HeldShapes.build(item), new JarFixedView(side, 0, 0),
				new Rectangle(0, 0, side, side), side <= 96 ? 4 : 2, 0.5, edge);
			if (CACHE.size() >= JarIcons.LARGEST)
				CACHE.clear();

			CACHE.put(key, image);
			return image;
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: no picture for {}", item, e);
			return null;
		}
	}

	/**
	 * Draws an item's picture sharply into a square.
	 *
	 * @param g the graphics
	 * @param item the item, or null
	 * @param x the left edge of the square
	 * @param y the top edge
	 * @param size the side of the square
	 * @return false when there is no picture, so nothing was drawn
	 */
	static boolean draw(Graphics2D g, HeldItem item, double x, double y, double size)
	{
		BufferedImage image = source(item, JarIcons.pixels(g, size));
		if (image == null)
			return false;

		CrispImages.draw(g, image, x, y, size);
		return true;
	}
}
