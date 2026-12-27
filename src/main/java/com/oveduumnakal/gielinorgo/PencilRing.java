/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Random;

/**
 * Paints the bubbles of the Field journal: a round scrap of paper, its rim coloured in with pencil and gone round twice
 * in ink, with handwritten numbers. The other themes have bubbles of their own. A bubble strays the same way every time
 * and at every size, so it does not flicker while it grows, and its drawing is kept. Holds no RuneLite types.
 */
final class PencilRing
{
	/** How far the paper inside the coloured rim reaches, as a share of the radius. */
	static final double INNER = 0.76;

	static final Color INK = new Color(0x2A1A0C);
	static final Color PAPER = new Color(0xF3E8CC);

	/** The radius a bubble is drawn at before it is scaled to its size. */
	private static final double DRAWN = 15;

	/** How far from the middle a drawing reaches at {@link #DRAWN}: its shadow and the rings round it. */
	private static final double REACH = 21;

	private static final double SHADOW = 1.8;
	private static final double RINGS_APART = 2.8;
	private static final double SLANT = 0.8;
	private static final double TURN = 2 * Math.PI;
	private static final int POINTS = 72;

	/** Sizes closer together than this many in a pixel share a drawing. */
	private static final double SIZES = 4;
	private static final PictureCache<Object> KEPT = new PictureCache<>(160, 4L * 1024 * 1024);

	/** What is drawn round the middle of a bubble. */
	private enum Drawing
	{
		BODY, RING
	}

	private PencilRing()
	{
	}

	/**
	 * Paints a bubble without its picture.
	 *
	 * @param g the graphics, whose opacity it is painted in
	 * @param cx the centre across
	 * @param cy the centre down
	 * @param r the radius
	 * @param colour the colour of its rim, which also picks how it strays
	 */
	static void body(Graphics2D g, double cx, double cy, double r, Color colour)
	{
		draw(g, cx, cy, r, colour, Drawing.BODY);
	}

	/**
	 * Goes round a bubble once more.
	 *
	 * @param g the graphics, whose opacity it is painted in
	 * @param cx the centre across
	 * @param cy the centre down
	 * @param r the bubble's radius
	 * @param colour the colour of the ring
	 */
	static void ring(Graphics2D g, double cx, double cy, double r, Color colour)
	{
		draw(g, cx, cy, r, colour, Drawing.RING);
	}

	/**
	 * Writes a short text on a bubble, on a pale edge so it can be read over anything.
	 *
	 * @param g the graphics; its font and colour are left changed
	 * @param text the text
	 * @param cx its middle across
	 * @param bottom where its letters stand
	 * @param size how large it is written, in pixels
	 */
	static void write(Graphics2D g, String text, double cx, double bottom, double size)
	{
		Font font = HandLetters.ofStep(WindowFonts.Face.BOLD, 1)
			.deriveFont((float) size);
		Shape letters = font.createGlyphVector(g.getFontRenderContext(), text)
			.getOutline();
		Rectangle2D box = letters.getBounds2D();
		Shape placed = AffineTransform.getTranslateInstance(cx - box.getCenterX(), bottom - box.getMaxY())
			.createTransformedShape(letters);
		g.setColor(PAPER);
		g.setStroke(round(size * 0.22));
		g.draw(placed);
		g.setColor(INK);
		g.fill(placed);
	}

	/** Forgets every kept drawing. */
	static void clear()
	{
		synchronized (KEPT)
		{
			KEPT.clear();
		}
	}

	private static void draw(Graphics2D g, double cx, double cy, double r, Color colour, Drawing what)
	{
		double device = CrispImages.deviceScale(g);
		double size = Math.max(1, Math.round(r * device * SIZES)) / SIZES;
		int half = (int) Math.ceil(size / DRAWN * REACH);
		Object key = Arrays.asList(what, colour.getRGB(), size);
		BufferedImage image;
		synchronized (KEPT)
		{
			image = KEPT.get(key);
			if (image == null)
			{
				image = drawn(what, colour, size / DRAWN, half);
				KEPT.put(key, image);
			}
		}

		double out = half / device;
		AffineTransform place = AffineTransform.getTranslateInstance(cx - out, cy - out);
		place.scale(1 / device, 1 / device);
		g.drawImage(image, place, null);
	}

	private static BufferedImage drawn(Drawing what, Color colour, double scale, int half)
	{
		BufferedImage image = new BufferedImage(2 * half, 2 * half, BufferedImage.TYPE_INT_ARGB_PRE);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.translate(half, half);
		g.scale(scale, scale);
		Random chance = new Random(colour.getRGB() * 31L + what.ordinal());
		if (what == Drawing.RING)
			pen(g, DRAWN + RINGS_APART, colour, 1.3, chance);
		else
			body(g, colour, chance);

		g.dispose();
		return image;
	}

	private static void body(Graphics2D g, Color colour, Random chance)
	{
		Shape sheet = scrap(DRAWN, 0.02, chance);
		g.setColor(new Color(0, 0, 0, 22));
		for (int i = 1; i <= 3; i++)
			g.fill(AffineTransform.getTranslateInstance(0.35 * i, SHADOW * i / 3)
				.createTransformedShape(sheet));

		g.setColor(PAPER);
		g.fill(sheet);
		Area rim = new Area(sheet);
		rim.subtract(new Area(scrap(DRAWN * INNER, 0.03, chance)));
		g.setColor(faded(colour, 95));
		g.fill(rim);
		Shape clip = g.getClip();
		g.clip(rim);
		Color pencil = WindowTheme.mix(colour, INK, 0.12);
		g.setStroke(round(0.95));
		for (double x = -3 * DRAWN; x < DRAWN; x += 1.25)
		{
			Path2D stroke = new Path2D.Double();
			double from = x + chance.nextGaussian() * 0.4;
			stroke.moveTo(from, DRAWN + 1);
			stroke.quadTo(from + DRAWN * SLANT + chance.nextGaussian(), 0, from + 2 * DRAWN * SLANT, -DRAWN - 1);
			g.setColor(faded(pencil, 150 + chance.nextInt(90)));
			g.draw(stroke);
		}

		g.setClip(clip);
		pen(g, DRAWN, INK, 1.0, chance);
		pen(g, DRAWN * INNER, faded(INK, 150), 0.5, chance);
	}

	/** Goes round twice with a pen, once a little too far and once not quite. */
	private static void pen(Graphics2D g, double r, Color colour, double width, Random chance)
	{
		g.setColor(colour);
		g.setStroke(round(width));
		for (int pass = 0; pass < 2; pass++)
		{
			double from = chance.nextDouble() * TURN;
			double wide = r * (1 + strays(chance) * 0.035);
			double high = r * (1 + strays(chance) * 0.035);
			double x = strays(chance) * 0.45;
			double y = strays(chance) * 0.45;
			double way = TURN + (pass == 0 ? 0.35 : -0.5);
			Path2D line = new Path2D.Double();
			for (int i = 0; i <= POINTS; i++)
			{
				double turn = from + way * i / POINTS;
				double out = 1 + 0.02 * i / POINTS;
				double px = x + Math.cos(turn) * wide * out;
				double py = y + Math.sin(turn) * high * out;
				if (i == 0)
					line.moveTo(px, py);
				else
					line.lineTo(px, py);
			}

			g.draw(line);
		}
	}

	/** @return how far a line strays, mostly little and never so far that it leaves the picture */
	private static double strays(Random chance)
	{
		return Math.max(-1.6, Math.min(1.6, chance.nextGaussian()));
	}

	/** @return a circle cut out by hand */
	private static Shape scrap(double r, double uneven, Random chance)
	{
		double[] waves = new double[6];
		for (int i = 0; i < waves.length; i++)
			waves[i] = i < 3 ? strays(chance) * uneven / Math.sqrt(3) : chance.nextDouble() * TURN;

		Path2D shape = new Path2D.Double();
		for (int i = 0; i < POINTS; i++)
		{
			double turn = TURN * i / POINTS;
			double out = r;
			for (int wave = 0; wave < 3; wave++)
				out += r * waves[wave] * Math.sin((wave + 2) * turn + waves[wave + 3]);

			if (i == 0)
				shape.moveTo(Math.cos(turn) * out, Math.sin(turn) * out);
			else
				shape.lineTo(Math.cos(turn) * out, Math.sin(turn) * out);
		}

		shape.closePath();
		return shape;
	}

	private static Color faded(Color colour, int alpha)
	{
		return new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), alpha);
	}

	private static BasicStroke round(double width)
	{
		return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	}
}
