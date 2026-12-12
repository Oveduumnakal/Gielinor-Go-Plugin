/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Draws what plays about a creature that got out of a jar and ran ({@link JarFlee}): the "!" over its head, the dust at
 * its feet and the speed lines behind it. Sizes are in jar heights, given in pixels by the caller.
 */
final class JarFleePainter
{
	/** The fill of the "!". */
	private static final Color EXCLAIM = new Color(0xFFD23F);

	/** The edge round the "!". */
	private static final Color EXCLAIM_EDGE = new Color(0x2A1E05);

	/** The colour of the speed lines. */
	private static final Color STREAK = new Color(255, 255, 255, 200);

	/** How tall the "!" is at rest, in jar heights. */
	private static final double EXCLAIM_SIZE = 1.1;

	/** Speed lines drawn behind a running creature. */
	private static final int STREAKS = 3;

	private JarFleePainter()
	{
	}

	/**
	 * Draws the dust kicked up so far.
	 *
	 * @param g the canvas
	 * @param puffs the puffs, from {@link JarFlee#dust}
	 * @param feet where the creature's feet were on the canvas at each client tick since the landing, x and y, or null
	 *     for a tick it could not be placed
	 * @param pixels how tall the jar is on the canvas, in pixels
	 */
	static void dust(Graphics2D g, List<JarFlee.Puff> puffs, double[][] feet, double pixels)
	{
		Color dust = new Color(JarFlee.DUST);
		for (JarFlee.Puff puff : puffs)
		{
			double[] at = puff.born() < feet.length ? feet[puff.born()] : null;
			if (at == null)
				continue;

			double[] middle = {at[0] + puff.x() * pixels, at[1] - puff.y() * pixels};
			Graphics2D canvas = (Graphics2D) g.create();
			try
			{
				canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				canvas.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, puff.alpha()))));
				JarShatterPainter.puff(canvas, middle, puff.size() * pixels, dust);
			}
			finally
			{
				canvas.dispose();
			}
		}
	}

	/**
	 * Draws the "!" over the creature's head.
	 *
	 * @param g the canvas
	 * @param head the top of the creature's head on the canvas, x and y
	 * @param exclaim its size, how solid it is and how far it has drifted up, from {@link JarFlee#exclaim}
	 * @param pixels how tall the jar is on the canvas, in pixels
	 */
	static void exclaim(Graphics2D g, double[] head, double[] exclaim, double pixels)
	{
		double tall = Math.max(8, EXCLAIM_SIZE * pixels) * exclaim[0];
		Graphics2D canvas = (Graphics2D) g.create();
		try
		{
			canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			canvas.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, exclaim[1]))));
			Font font = new Font(Font.SANS_SERIF, Font.BOLD, 100);
			FontRenderContext context = canvas.getFontRenderContext();
			TextLayout layout = new TextLayout("!", font, context);
			Rectangle2D bounds = layout.getBounds();
			double scale = tall / bounds.getHeight();
			double width = bounds.getWidth() * scale;
			double bottom = head[1] - exclaim[2] * pixels - 0.15 * pixels;
			AffineTransform place = AffineTransform.getTranslateInstance(head[0] - width / 2 - bounds.getX() * scale,
				bottom - bounds.getMaxY() * scale);
			place.scale(scale, scale);
			Shape mark = layout.getOutline(place);
			canvas.setStroke(new BasicStroke((float) Math.max(1.5, tall * 0.12), BasicStroke.CAP_ROUND,
				BasicStroke.JOIN_ROUND));
			canvas.setColor(EXCLAIM_EDGE);
			canvas.draw(mark);
			canvas.setColor(EXCLAIM);
			canvas.fill(mark);
		}
		finally
		{
			canvas.dispose();
		}
	}

	/**
	 * Draws speed lines trailing behind the running creature, against the way it moves on the canvas.
	 *
	 * @param g the canvas
	 * @param feet where its feet are on the canvas, x and y
	 * @param way which way it moves on the canvas, x and y, of length 1
	 * @param tall how tall the creature is on the canvas, in pixels
	 * @param strength how strong the lines are, from 0 to 1
	 */
	static void streaks(Graphics2D g, double[] feet, double[] way, double tall, double strength)
	{
		if (strength <= 0)
			return;

		Graphics2D canvas = (Graphics2D) g.create();
		try
		{
			canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			canvas.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, strength)));
			canvas.setColor(STREAK);
			canvas.setStroke(new BasicStroke((float) Math.max(1, tall * 0.025), BasicStroke.CAP_ROUND,
				BasicStroke.JOIN_ROUND));
			double[] back = {-way[0], -way[1]};
			for (int i = 0; i < STREAKS; i++)
			{
				double up = tall * (0.25 + 0.25 * i);
				double gap = tall * (0.35 + 0.1 * i);
				double length = tall * (0.5 + 0.15 * ((i + 1) % 2)) * strength;
				double[] from = {feet[0] + back[0] * gap, feet[1] - up + back[1] * gap};
				double[] to = {from[0] + back[0] * length, from[1] + back[1] * length};
				canvas.draw(new Line2D.Double(from[0], from[1], to[0], to[1]));
			}
		}
		finally
		{
			canvas.dispose();
		}
	}
}
