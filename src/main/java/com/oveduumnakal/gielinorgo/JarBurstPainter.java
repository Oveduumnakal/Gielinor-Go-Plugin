/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.List;

/**
 * Draws the particles of a {@link JarBurst} on the screen, scaled to the jar they pop out of. Each shape is a few
 * plain strokes and fills, so a burst of forty particles costs next to nothing. Holds no RuneLite types.
 */
final class JarBurstPainter
{
	/** The thinnest a line is drawn, in pixels, so a far jar's burst still shows. */
	private static final float THINNEST = 1f;

	/** The smallest a particle is drawn, in pixels. */
	private static final double SMALLEST = 1.5;

	private JarBurstPainter()
	{
	}

	/**
	 * Draws a burst.
	 *
	 * @param g the canvas
	 * @param particles the burst at this moment
	 * @param mouthX where the jar's mouth is on the canvas
	 * @param mouthY the same, downward
	 * @param jarPixels how tall the jar is on the canvas, the size of one unit of the burst
	 * @param opacity how solid the whole burst is, from 0 to 1
	 */
	static void paint(Graphics2D g, List<JarBurst.Particle> particles, double mouthX, double mouthY, double jarPixels,
		double opacity)
	{
		Graphics2D canvas = (Graphics2D) g.create();
		try
		{
			canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			canvas.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			for (JarBurst.Particle p : particles)
			{
				double alpha = Math.max(0, Math.min(1, p.alpha() * opacity));
				if (alpha <= 0.01)
					continue;

				canvas.setComposite(AlphaComposite.SrcOver.derive((float) alpha));
				double x = mouthX + p.x() * jarPixels;
				double y = mouthY - p.y() * jarPixels;
				double size = Math.max(SMALLEST, p.size() * jarPixels);
				draw(canvas, p, x, y, size, jarPixels);
			}
		}
		finally
		{
			canvas.dispose();
		}
	}

	private static void draw(Graphics2D g, JarBurst.Particle p, double x, double y, double size, double jarPixels)
	{
		Color color = new Color(p.color());
		switch (p.shape())
		{
			case SPARK:
				spark(g, color, x, y, size, p.angle());
				break;
			case GLOW:
				glow(g, color, x, y, size);
				break;
			case BUBBLE:
				bubble(g, color, x, y, size);
				break;
			case STREAK:
				streak(g, color, x, y, size, p.angle(), size * 6);
				break;
			case CHIP:
				chip(g, color, x, y, size, p.angle());
				break;
			case PUFF:
				glow(g, color, x, y, size);
				break;
			case RAY:
				ray(g, color, x, y, size, p.angle(), p.length() * jarPixels);
				break;
			case DROP:
				oval(g, color, x, y, size * 1.8, size, -p.angle());
				break;
			case LEAF:
				oval(g, color, x, y, size, size * 0.5, p.angle());
				break;
			case FEATHER:
				feather(g, color, x, y, size, p.angle());
				break;
			default:
				break;
		}
	}

	private static void spark(Graphics2D g, Color color, double x, double y, double size, double turn)
	{
		Path2D star = new Path2D.Double();
		for (int i = 0; i < 8; i++)
		{
			double reach = i % 2 == 0 ? size : size * 0.28;
			double a = turn * 0.25 + i * Math.PI / 4;
			double px = x + Math.cos(a) * reach;
			double py = y - Math.sin(a) * reach;
			if (i == 0)
				star.moveTo(px, py);
			else
				star.lineTo(px, py);
		}

		star.closePath();
		g.setColor(color);
		g.fill(star);
		g.setColor(new Color(255, 255, 255, 200));
		g.fill(new Ellipse2D.Double(x - size * 0.18, y - size * 0.18, size * 0.36, size * 0.36));
	}

	private static void glow(Graphics2D g, Color color, double x, double y, double size)
	{
		float radius = (float) Math.max(1, size);
		Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
		g.setPaint(new RadialGradientPaint((float) x, (float) y, radius, new float[] {0f, 0.45f, 1f},
			new Color[] {Color.WHITE, color, clear}));
		g.fill(new Ellipse2D.Double(x - size, y - size, size * 2, size * 2));
	}

	private static void bubble(Graphics2D g, Color color, double x, double y, double size)
	{
		g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 90));
		g.fill(new Ellipse2D.Double(x - size, y - size, size * 2, size * 2));
		g.setColor(color);
		g.setStroke(new BasicStroke((float) Math.max(THINNEST, size * 0.25)));
		g.draw(new Ellipse2D.Double(x - size, y - size, size * 2, size * 2));
		g.setColor(Color.WHITE);
		g.fill(new Ellipse2D.Double(x - size * 0.5, y - size * 0.6, size * 0.45, size * 0.45));
	}

	private static void streak(Graphics2D g, Color color, double x, double y, double width, double angle,
		double length)
	{
		double dx = Math.cos(angle) * length / 2;
		double dy = -Math.sin(angle) * length / 2;
		g.setColor(color);
		g.setStroke(new BasicStroke((float) Math.max(THINNEST, width), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(new Line2D.Double(x - dx, y - dy, x + dx, y + dy));
	}

	private static void ray(Graphics2D g, Color color, double x, double y, double width, double angle,
		double length)
	{
		double reach = Math.max(width * 2, length * 0.35);
		double dx = Math.cos(angle) * reach;
		double dy = -Math.sin(angle) * reach;
		g.setColor(color);
		g.setStroke(new BasicStroke((float) Math.max(THINNEST, width), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(new Line2D.Double(x - dx, y - dy, x, y));
	}

	private static void chip(Graphics2D g, Color color, double x, double y, double size, double turn)
	{
		Path2D stone = new Path2D.Double();
		stone.moveTo(-size, -size * 0.4);
		stone.lineTo(-size * 0.2, -size);
		stone.lineTo(size, -size * 0.3);
		stone.lineTo(size * 0.6, size * 0.8);
		stone.lineTo(-size * 0.7, size * 0.6);
		stone.closePath();
		AffineTransform place = AffineTransform.getTranslateInstance(x, y);
		place.rotate(turn);
		g.setColor(color);
		g.fill(place.createTransformedShape(stone));
	}

	private static void oval(Graphics2D g, Color color, double x, double y, double long1, double short1,
		double turn)
	{
		AffineTransform place = AffineTransform.getTranslateInstance(x, y);
		place.rotate(turn);
		g.setColor(color);
		g.fill(place.createTransformedShape(new Ellipse2D.Double(-long1, -short1, long1 * 2, short1 * 2)));
	}

	private static void feather(Graphics2D g, Color color, double x, double y, double size, double turn)
	{
		oval(g, color, x, y, size, size * 0.28, turn);
		double dx = Math.cos(turn) * size;
		double dy = Math.sin(turn) * size;
		g.setColor(color.darker());
		g.setStroke(new BasicStroke((float) Math.max(THINNEST, size * 0.08)));
		g.draw(new Line2D.Double(x - dx * 1.2, y - dy * 1.2, x + dx, y + dy));
	}
}
