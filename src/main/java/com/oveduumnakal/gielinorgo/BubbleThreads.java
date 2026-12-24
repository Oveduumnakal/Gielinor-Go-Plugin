/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Paints an action bubble that is coming or going in Sketch: a pen line runs from what it belongs to and circles round
 * into its ring, a sheet fills the ring, the picture's lines are drawn on it and then its colours wash in. Going back
 * is the same run backwards. Only the drawing differs from the other animations: the timing and the places a click
 * counts stay those of {@link BubbleMotion}. Holds no RuneLite types.
 */
final class BubbleThreads
{
	private static final int SIDE = BubblePicture.SIDE;
	private static final int HALF = SIDE / 2;
	private static final int KEPT = 48;
	private static final int LAST_TURN = 250;
	private static final double PEN = 1.7;
	private static final double HALO = 2.4;
	private static final double SAG = 16;
	private static final double STEP = 2;
	private static final double SHEET = 0.95;
	private static final int WASH_POINTS = 40;
	private static final int RGB = 0xFFFFFF;

	private final BubblePicture picture = new BubblePicture();
	private final Map<Object, SketchLines> traced = new LinkedHashMap<>(16, 0.75f, true)
	{
		@Override
		protected boolean removeEldestEntry(Map.Entry<Object, SketchLines> eldest)
		{
			return size() > KEPT;
		}
	};

	/**
	 * Paints a bubble where its drawing is now.
	 *
	 * @param g the graphics; its state is restored
	 * @param theme the window's theme, which gives the ink and the sheet
	 * @param flight how far the bubble has come
	 * @param r the bubble's radius at rest
	 * @param key what the bubble shows: bubbles with an equal key share their lines
	 * @param whole paints the whole bubble at its resting place on the graphics it is given
	 */
	void paint(Graphics2D g, WindowTheme theme, BubbleFlight flight, double r, Object key, Consumer<Graphics2D> whole)
	{
		double built = flight.built();
		if (built <= 0)
			return;

		CreatureLook look = CreatureLook.of(theme, WindowAnimation.SKETCH);
		double x = Math.round(flight.rest().getX());
		double y = Math.round(flight.rest().getY());
		Graphics2D copy = (Graphics2D) g.create();
		try
		{
			copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			copy.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			double leaving = 1.0 - CreatureSketch.ramp(built, 0.85, 1.0);
			double sheet = CreatureSketch.ramp(built, 0.4, 0.62) * SHEET * leaving;
			copy.setColor(new Color(look.paper()));
			copy.setComposite(AlphaComposite.SrcOver.derive((float) sheet));
			copy.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
			double lines = CreatureSketch.ramp(built, 0.45, 0.8);
			if (lines > 0)
				picture(copy, look.ink(), theme.paper(), x, y, key, whole,
					new double[] {lines, CreatureSketch.ramp(built, 0.7, 0.96), leaving});

			copy.setComposite(AlphaComposite.SrcOver);
			CreatureThreads.ink(copy, line(flight, x, y, r, built), PEN, HALO, leaving, look);
		}
		finally
		{
			copy.dispose();
		}
	}

	/**
	 * Paints what is on the bubble.
	 *
	 * @param parts how much of the lines is drawn, how far the colours have washed in and how much of the lines still
	 *     shows, each from 0 to 1
	 */
	private void picture(Graphics2D g, Color ink, boolean paper, double x, double y, Object key,
		Consumer<Graphics2D> whole, double[] parts)
	{
		double lines = parts[0];
		double wash = parts[1];
		BufferedImage image = picture.paint(g, x - HALF, y - HALF, whole);
		int side = image.getWidth();
		SketchLines found = traced.get(key);
		if (found == null || found.when.length != side * side)
		{
			DataBufferInt pixels = (DataBufferInt) image.getRaster().getDataBuffer();
			found = SketchLines.trace(pixels.getData().clone(), new SketchSpread(side, side, side / 2.0, side / 2.0),
				side / (double) SIDE, paper);
			traced.put(key, found);
		}

		int[] drawn = new int[side * side];
		for (int i = 0; i < drawn.length; i++)
		{
			if ((found.when[i] & 0xFF) <= lines * LAST_TURN)
				drawn[i] = (found.ink[i] & 0xFF) << 24 | ink.getRGB() & RGB;
		}

		BufferedImage pen = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		pen.setRGB(0, 0, side, side, drawn, 0, side);
		g.setComposite(AlphaComposite.SrcOver.derive((float) parts[2]));
		g.drawImage(pen, (int) x - HALF, (int) y - HALF, SIDE, SIDE, null);
		g.setComposite(AlphaComposite.SrcOver);
		if (wash <= 0)
			return;

		Shape clip = g.getClip();
		g.clip(blot(x, y, SIDE * wash * wash * (3 - 2 * wash)));
		g.drawImage(image, (int) x - HALF, (int) y - HALF, SIDE, SIDE, null);
		g.setClip(clip);
	}

	/** @return an uneven round shape, as wet colour spreads on paper */
	private static Shape blot(double x, double y, double r)
	{
		Path2D.Double shape = new Path2D.Double();
		for (int i = 0; i < WASH_POINTS; i++)
		{
			double turn = i * 2 * Math.PI / WASH_POINTS;
			double reach = r * (0.88 + 0.08 * Math.sin(3 * turn + x) + 0.04 * Math.sin(7 * turn + y));
			if (i == 0)
				shape.moveTo(x + Math.cos(turn) * reach, y + Math.sin(turn) * reach);
			else
				shape.lineTo(x + Math.cos(turn) * reach, y + Math.sin(turn) * reach);
		}

		shape.closePath();
		return shape;
	}

	/** @return the pen's line from the source to the ring and round it, as much of it as is there now */
	private static Path2D line(BubbleFlight flight, double x, double y, double r, double built)
	{
		Point2D from = flight.origin();
		double angle = Math.atan2(from.getY() - y, from.getX() - x);
		double startX = x + Math.cos(angle) * r;
		double startY = y + Math.sin(angle) * r;
		double way = Math.max(1, Math.hypot(from.getX() - x, from.getY() - y) - r);
		double run = CreatureSketch.ramp(built, 0.0, 0.62);
		double head = run * run * (3 - 2 * run) * (way + 2 * Math.PI * r);
		double tail = CreatureSketch.ramp(built, 0.22, 0.62) * way;
		double side = Math.signum(x - from.getX());
		Path2D.Double path = new Path2D.Double();
		boolean started = false;
		for (double along = tail; along <= head + STEP; along += STEP)
		{
			double at = Math.min(along, head);
			double px;
			double py;
			if (at < way)
			{
				double t = at / way;
				double sag = Math.sin(Math.PI * t) * SAG;
				px = from.getX() + (startX - from.getX()) * t + sag * side;
				py = from.getY() + (startY - from.getY()) * t - sag / 2;
			}
			else
			{
				px = x + Math.cos(angle + (at - way) / r) * r;
				py = y + Math.sin(angle + (at - way) / r) * r;
			}

			if (started)
				path.lineTo(px, py);
			else
				path.moveTo(px, py);

			started = true;
		}

		return path;
	}
}
