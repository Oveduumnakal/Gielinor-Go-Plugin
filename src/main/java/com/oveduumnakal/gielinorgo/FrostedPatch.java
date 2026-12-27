/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;

/**
 * Dark frosted glass over a part of a picture, for small labels with white text: what lies behind is blurred until no
 * line of it is left, and darkened until the text can be read on snow as well as in a cave. Holds no RuneLite types.
 */
final class FrostedPatch
{
	private static final int DARK = 0x11161B;

	/** How much of the picture's colour is given up for the dark. */
	private static final double DARKENED = 0.74;

	/** How many spots of colour are left over the height of a patch. */
	private static final double SPOTS = 2;

	private FrostedPatch()
	{
	}

	/**
	 * Paints a patch.
	 *
	 * @param g the graphics
	 * @param shape where it goes
	 * @param picture the picture behind it
	 * @param at where that picture is shown
	 */
	static void paint(Graphics2D g, Shape shape, BufferedImage picture, Rectangle at)
	{
		Rectangle box = shape.getBounds();
		if (box.isEmpty() || at.isEmpty())
			return;

		double spot = Math.max(1, box.height / SPOTS);
		int across = (int) Math.ceil(box.width / spot) + 1;
		int down = (int) Math.ceil(box.height / spot) + 1;
		BufferedImage spots = new BufferedImage(across, down, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < across * down; i++)
		{
			double x = box.x + i % across * spot - at.x;
			double y = box.y + i / across * spot - at.y;
			spots.setRGB(i % across, i / across, around(picture, x * picture.getWidth() / at.width,
				y * picture.getHeight() / at.height, spot * picture.getWidth() / at.width));
		}

		BufferedImage patch = new BufferedImage(box.width, box.height, BufferedImage.TYPE_INT_RGB);
		Graphics2D into = patch.createGraphics();
		into.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		int half = (int) Math.round(spot / 2);
		into.drawImage(spots, -half, -half, (int) Math.ceil(across * spot), (int) Math.ceil(down * spot), null);
		into.dispose();

		Paint saved = g.getPaint();
		g.setPaint(new TexturePaint(patch, box));
		g.fill(shape);
		g.setPaint(saved);
	}

	/** Gives the mean colour round a place in a picture, darkened. */
	private static int around(BufferedImage picture, double x, double y, double reach)
	{
		int step = Math.max(1, (int) (reach / 6));
		long red = 0;
		long green = 0;
		long blue = 0;
		int count = 0;
		for (int py = (int) (y - reach); py <= y + reach; py += step)
		{
			for (int px = (int) (x - reach); px <= x + reach; px += step)
			{
				int rgb = picture.getRGB(Math.max(0, Math.min(picture.getWidth() - 1, px)),
					Math.max(0, Math.min(picture.getHeight() - 1, py)));
				red += rgb >> 16 & 0xFF;
				green += rgb >> 8 & 0xFF;
				blue += rgb & 0xFF;
				count++;
			}
		}

		return darkened(red / count, DARK >> 16) << 16 | darkened(green / count, DARK >> 8) << 8
			| darkened(blue / count, DARK);
	}

	private static int darkened(long own, int dark)
	{
		return (int) Math.round(own * (1 - DARKENED) + (dark & 0xFF) * DARKENED);
	}
}
