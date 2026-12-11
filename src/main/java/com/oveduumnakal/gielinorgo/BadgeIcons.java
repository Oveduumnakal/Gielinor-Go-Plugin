/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The picture of each city's badge, rendered from its model ({@link BadgeShapes}) with the jar renderer, once for each
 * look and size it is drawn at. A badge that cannot be rendered gives null, and the caller then draws the plain shield.
 */
final class BadgeIcons
{
	/** The badge's units across the square a picture shows. */
	private static final double FRAME = 110;

	/** Pictures up to this side have a fainter ring, which would otherwise swallow them. */
	private static final int SMALL_UP_TO = 20;

	/** How solid a badge that is not yet earned is. */
	private static final float LOCKED_ALPHA = 0.65f;

	/** How many pictures are kept before the cache starts again. */
	private static final int MAX_CACHED = 320;

	private static final Logger log = LoggerFactory.getLogger(BadgeIcons.class);
	private static final Map<String, BufferedImage> CACHE = new HashMap<>();

	/** A camera that looks straight at the flat badge. */
	private static final class Straight implements JarView
	{
		private final int size;

		private Straight(int size)
		{
			this.size = size;
		}

		@Override
		public double[] view(double[] point)
		{
			return point;
		}

		@Override
		public double[] reflection(double[] point)
		{
			return point;
		}

		@Override
		public double reflectionStrength()
		{
			return 1.0;
		}

		@Override
		public double[] screen(double[] turned)
		{
			return new double[] {size / 2.0 + turned[0] * pixelsPerUnit(), size / 2.0 - turned[1] * pixelsPerUnit()};
		}

		@Override
		public boolean faces(double[] at, double[] normal)
		{
			return normal[2] > 0;
		}

		@Override
		public double pixelsPerUnit()
		{
			return size / FRAME;
		}
	}

	private BadgeIcons()
	{
	}

	/**
	 * Finds a badge's picture at one size, rendering it the first time.
	 *
	 * @param champion the id of the champion whose city it is
	 * @param look how far it is earned
	 * @param pixels the side wanted; held between 1 and {@link JarIcons#LARGEST}
	 * @return the square picture, or null when the city has no badge
	 */
	static synchronized BufferedImage source(String champion, BattleBlock.Sigil look, int pixels)
	{
		CityBadges.Design design = CityBadges.of(champion);
		if (design == null || look == BattleBlock.Sigil.NONE)
			return null;

		int side = Math.max(1, Math.min(JarIcons.LARGEST, pixels));
		String key = champion + '/' + look + '/' + side;
		BufferedImage cached = CACHE.get(key);
		if (cached != null)
			return cached;

		try
		{
			BufferedImage image = render(design, look, side);
			if (CACHE.size() >= MAX_CACHED)
				CACHE.clear();

			CACHE.put(key, image);
			return image;
		}
		catch (RuntimeException e)
		{
			log.debug("Gielinor Go: no picture for the {} badge", champion, e);
			return null;
		}
	}

	/**
	 * Draws a badge sharply into a square, at the real pixel size the square covers.
	 *
	 * @param g the graphics
	 * @param champion the id of the champion whose city it is
	 * @param look how far it is earned
	 * @param at the square
	 * @return false when there is no picture, so nothing was drawn
	 */
	static boolean draw(Graphics2D g, String champion, BattleBlock.Sigil look, Rectangle at)
	{
		int size = Math.min(at.width, at.height);
		BufferedImage image = source(champion, look, JarIcons.pixels(g, size));
		if (image == null)
			return false;

		CrispImages.draw(g, image, at.x + (at.width - size) / 2.0, at.y + (at.height - size) / 2.0, size);
		return true;
	}

	private static BufferedImage render(CityBadges.Design design, BattleBlock.Sigil look, int side)
	{
		BufferedImage picture = JarRenderer.render(BadgeShapes.build(design, look), new Straight(side),
			new Rectangle(0, 0, side, side), side <= 96 ? 4 : 2, 0, side <= SMALL_UP_TO ? 0x90 : 0xE0);
		if (look != BattleBlock.Sigil.LOCKED)
			return picture;

		BufferedImage faded = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = faded.createGraphics();
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, LOCKED_ALPHA));
		g.drawImage(picture, 0, 0, null);
		g.dispose();
		return faded;
	}
}
