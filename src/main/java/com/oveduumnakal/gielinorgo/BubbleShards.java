/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * Paints an action bubble as shards that fly over from its source, for the Shard looks: the bubble is painted whole
 * into a small picture, cut into triangles of mixed sizes, and each triangle flies along the bubble's path by itself,
 * the ones on the far side first, glowing in its own colour until it lands. Going back is the same run backwards. Only
 * the drawing differs from the other looks: the path, the timing and the places a click counts stay those of
 * {@link BubbleMotion}. Holds no RuneLite types.
 */
final class BubbleShards
{
	/** Half the side of the square a bubble is cut from, in pixels: its radius with room for its shadow and rings. */
	static final int HALF = 24;

	private static final int SIDE = 2 * HALF;
	private static final int DIRECTIONS = 16;
	private static final double SOURCE_AWAY = 30;

	/** The share of the flight one shard takes; the rest is how much later the last one leaves than the first. */
	private static final double OWN_SHARE = 0.55;
	private static final double FIRST_SPREAD = 0.35;
	private static final double FIRST_SIZE = 0.55;
	private static final double FADE_IN = 4;
	private static final double GLOW_FILL = 0.4;
	private static final double GLOW_EDGE = 0.8;
	private static final int GLOW_MIN_ALPHA = 40;
	private static final BasicStroke EDGE = new BasicStroke(0.5f);

	private final Cut[] cuts = new Cut[DIRECTIONS];
	private BufferedImage picture;

	/** The square cut into triangles, for a bubble that comes from one direction. */
	private static final class Cut
	{
		private final UiReveal.Lattice lattice;
		private final Shape[] shapes;
		private final double[] middleX;
		private final double[] middleY;

		private Cut(double angle)
		{
			lattice = new UiReveal.Lattice(SIDE, SIDE, UiReveal.MIN_CELL, HALF - SOURCE_AWAY * Math.cos(angle),
				HALF - SOURCE_AWAY * Math.sin(angle));
			int count = lattice.size();
			shapes = new Shape[count];
			middleX = new double[count];
			middleY = new double[count];
			for (int i = 0; i < count; i++)
			{
				shapes[i] = lattice.triangle(i);
				Rectangle2D box = shapes[i].getBounds2D();
				middleX[i] = box.getCenterX();
				middleY[i] = box.getCenterY();
			}
		}
	}

	/**
	 * Gives how far one shard has flown.
	 *
	 * @param built how much of the bubble has come over, from 0 to 1
	 * @param key when the shard leaves, from 0 (first) to 1 (last)
	 * @return 0 before it leaves, 1 once it has landed
	 */
	static double flown(double built, double key)
	{
		return BubbleMotion.clamp((built - key * (1.0 - OWN_SHARE)) / OWN_SHARE);
	}

	/**
	 * Paints the shards of a bubble where they are now.
	 *
	 * @param g the graphics; its state is restored
	 * @param flight how far the bubble has come
	 * @param whole paints the whole bubble at its resting place on the graphics it is given
	 */
	void paint(Graphics2D g, BubbleFlight flight, Consumer<Graphics2D> whole)
	{
		if (flight.built() <= 0)
			return;

		AffineTransform transform = g.getTransform();
		Composite composite = g.getComposite();
		Paint paint = g.getPaint();
		Stroke stroke = g.getStroke();
		Point2D rest = flight.rest();
		BufferedImage image = picture(g, Math.round(rest.getX()) - HALF, Math.round(rest.getY()) - HALF, whole);
		TexturePaint texture = new TexturePaint(image, new Rectangle2D.Double(0, 0, SIDE, SIDE));
		Cut cut = cut(flight);
		Path2D.Float landed = new Path2D.Float(Path2D.WIND_NON_ZERO);
		for (int i = 0; i < cut.shapes.length; i++)
		{
			if (flown(flight.built(), cut.lattice.key[i]) >= 1.0)
				cut.lattice.add(landed, i);
		}

		g.translate(Math.round(rest.getX()) - HALF, Math.round(rest.getY()) - HALF);
		g.setPaint(texture);
		g.fill(landed);
		g.setTransform(transform);
		g.setStroke(EDGE);
		for (int i = 0; i < cut.shapes.length; i++)
		{
			double flown = flown(flight.built(), cut.lattice.key[i]);
			if (flown <= 0 || flown >= 1.0)
				continue;

			int argb = image.getRGB(pixel(cut.middleX[i], image), pixel(cut.middleY[i], image));
			shard(g, flight, cut, i, flown, texture, argb);
			g.setTransform(transform);
		}

		g.setComposite(composite);
		g.setPaint(paint);
		g.setStroke(stroke);
	}

	private static void shard(Graphics2D g, BubbleFlight flight, Cut cut, int i, double flown, TexturePaint texture,
		int argb)
	{
		double eased = Easing.OUT_CUBIC.apply(flown);
		double spread = FIRST_SPREAD + (1.0 - FIRST_SPREAD) * eased;
		double size = FIRST_SIZE + (1.0 - FIRST_SIZE) * eased;
		Point2D at = flight.at(eased);
		Point2D rest = flight.rest();
		double driftX = Math.round(rest.getX()) - rest.getX();
		double driftY = Math.round(rest.getY()) - rest.getY();
		g.translate(at.getX() + driftX + (cut.middleX[i] - HALF) * spread,
			at.getY() + driftY + (cut.middleY[i] - HALF) * spread);
		g.scale(size, size);
		g.translate(-cut.middleX[i], -cut.middleY[i]);
		alpha(g, FADE_IN * flown);
		g.setPaint(texture);
		g.fill(cut.shapes[i]);
		if (argb >>> 24 < GLOW_MIN_ALPHA)
			return;

		g.setPaint(UiReveal.glow(argb & 0xFFFFFF));
		alpha(g, (1.0 - eased) * GLOW_FILL);
		g.fill(cut.shapes[i]);
		alpha(g, (1.0 - eased) * GLOW_EDGE);
		g.draw(cut.shapes[i]);
	}

	private static void alpha(Graphics2D g, double alpha)
	{
		g.setComposite(AlphaComposite.SrcOver.derive((float) BubbleMotion.clamp(alpha)));
	}

	private static int pixel(double at, BufferedImage image)
	{
		return Math.max(0, Math.min(image.getWidth() - 1, (int) (at * image.getWidth() / SIDE)));
	}

	private Cut cut(BubbleFlight flight)
	{
		Point2D from = flight.origin();
		Point2D rest = flight.rest();
		double angle = Math.atan2(from.getY() - rest.getY(), from.getX() - rest.getX());
		int direction = Math.floorMod((int) Math.round(angle * DIRECTIONS / (2 * Math.PI)), DIRECTIONS);
		if (cuts[direction] == null)
			cuts[direction] = new Cut(direction * 2 * Math.PI / DIRECTIONS);

		return cuts[direction];
	}

	/** Paints the whole bubble into the picture, in as many pixels as it takes up on the screen. */
	private BufferedImage picture(Graphics2D g, double left, double top, Consumer<Graphics2D> whole)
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
