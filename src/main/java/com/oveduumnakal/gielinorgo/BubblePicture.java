/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/** A picture of a whole bubble, kept to be painted over for each frame. Holds no RuneLite types. */
final class BubblePicture
{
	/** The side of the square a bubble is painted in, in pixels: its width with room for its shadow and rings. */
	static final int SIDE = 48;

	private BufferedImage picture;

	/**
	 * Paints a whole bubble in as many pixels as it takes up on the screen.
	 *
	 * @param g the graphics the bubble will be drawn on
	 * @param left the left of the square on it
	 * @param top the top of the square
	 * @param whole paints the whole bubble at its resting place on the graphics it is given
	 * @return the picture, good until the next call
	 */
	BufferedImage paint(Graphics2D g, double left, double top, Consumer<Graphics2D> whole)
	{
		AffineTransform toDevice = g.getTransform();
		double scale = Math.max(1.0, Math.hypot(toDevice.getScaleX(), toDevice.getShearY()));
		int side = (int) Math.ceil(SIDE * scale);
		if (picture == null || picture.getWidth() != side)
			picture = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB_PRE);

		Graphics2D off = picture.createGraphics();
		try
		{
			off.setComposite(AlphaComposite.Clear);
			off.fillRect(0, 0, side, side);
			off.setComposite(AlphaComposite.SrcOver);
			off.setRenderingHints(g.getRenderingHints());
			off.setFont(g.getFont());
			off.scale(side / (double) SIDE, side / (double) SIDE);
			off.translate(-left, -top);
			whole.accept(off);
		}
		finally
		{
			off.dispose();
		}

		return picture;
	}
}
