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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.List;

/**
 * Draws a {@link JarShatter} on the screen, fitted to the jar: the cracks follow the glass as the jar leans, and the
 * pieces fly about the middle of its base. Holds no RuneLite types.
 */
final class JarShatterPainter
{
	/** The thinnest a line is drawn, in pixels. */
	private static final float THINNEST = 1f;

	private static final Color CRACK_SHADOW = new Color(20, 24, 34, 90);
	private static final Color CRACK_LIGHT = new Color(255, 255, 255, 210);

	/** Where the jar is on the canvas: the middle of its base, which way is up along it, and its height. */
	static final class Fit
	{
		private final double baseX;
		private final double baseY;
		private final double upX;
		private final double upY;
		private final double pixels;

		/**
		 * Fits a jar from where its base and its top are drawn.
		 *
		 * @param base the middle of the base on the canvas, x and y
		 * @param top the top of the cork on the canvas, x and y
		 */
		Fit(double[] base, double[] top)
		{
			this.baseX = base[0];
			this.baseY = base[1];
			double length = Math.hypot(top[0] - base[0], top[1] - base[1]);
			this.pixels = Math.max(1, length);
			this.upX = length == 0 ? 0 : (top[0] - base[0]) / length;
			this.upY = length == 0 ? -1 : (top[1] - base[1]) / length;
		}

		/** @return how tall the jar is on the canvas, in pixels */
		double pixels()
		{
			return pixels;
		}

		/**
		 * Places a point of the jar on the canvas.
		 *
		 * @param x jar heights to the jar's right
		 * @param y jar heights up along the jar
		 * @return the point on the canvas
		 */
		double[] place(double x, double y)
		{
			return new double[] {baseX + (-upY * x + upX * y) * pixels, baseY + (upX * x + upY * y) * pixels};
		}

		/**
		 * Places a point on the canvas as if the jar stood upright, for pieces that have left it.
		 *
		 * @param x jar heights to the right
		 * @param y jar heights up
		 * @return the point on the canvas
		 */
		double[] upright(double x, double y)
		{
			return new double[] {baseX + x * pixels, baseY - y * pixels};
		}
	}

	private JarShatterPainter()
	{
	}

	/**
	 * Draws cracks on the glass: each a fine bright line with a faint dark edge beside it, as light catches a crack in
	 * glass, thinning toward its tip, and a small chip where the glass gave first.
	 *
	 * @param g the canvas
	 * @param cracks the cracks, from {@link JarShatter#cracks}, as x, y and width triples
	 * @param fit where the jar is
	 * @param opacity how solid they are, from 0 to 1
	 */
	static void cracks(Graphics2D g, List<double[]> cracks, Fit fit, double opacity)
	{
		Graphics2D canvas = start(g, opacity);
		try
		{
			double base = Math.max(0.7, fit.pixels() * 0.014);
			for (double[] crack : cracks)
			{
				for (int i = 3; i < crack.length; i += 3)
				{
					double[] from = fit.place(crack[i - 3], crack[i - 2]);
					double[] to = fit.place(crack[i], crack[i + 1]);
					float width = (float) Math.max(0.6, base * crack[i - 1]);
					canvas.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
					canvas.setColor(CRACK_SHADOW);
					canvas.draw(new Line2D.Double(from[0] + 0.8, from[1] + 0.8, to[0] + 0.8, to[1] + 0.8));
					canvas.setColor(CRACK_LIGHT);
					canvas.draw(new Line2D.Double(from[0], from[1], to[0], to[1]));
				}
			}

			if (!cracks.isEmpty())
			{
				double[] chip = fit.place(cracks.get(0)[0], cracks.get(0)[1]);
				double r = base * 1.4;
				canvas.setColor(CRACK_LIGHT);
				canvas.fill(new Ellipse2D.Double(chip[0] - r, chip[1] - r, r * 2, r * 2));
			}
		}
		finally
		{
			canvas.dispose();
		}
	}

	/**
	 * Draws the pieces of a broken jar.
	 *
	 * @param g the canvas
	 * @param pieces the pieces, from {@link JarShatter#pieces}
	 * @param fit where the jar stood
	 */
	static void pieces(Graphics2D g, List<JarShatter.Piece> pieces, Fit fit)
	{
		Graphics2D canvas = start(g, 1.0);
		try
		{
			for (JarShatter.Piece piece : pieces)
			{
				if (piece.alpha() <= 0.01)
					continue;

				canvas.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, piece.alpha())));
				double[] middle = fit.upright(piece.x(), piece.y());
				if (piece.kind() == JarShatter.Kind.PUFF || piece.kind() == JarShatter.Kind.SPECK)
				{
					puff(canvas, middle, piece.outline()[2] * fit.pixels(), new Color(piece.color()));
					continue;
				}

				if (piece.kind() == JarShatter.Kind.DROP)
				{
					double r = Math.max(1.2, piece.outline()[2] * fit.pixels());
					canvas.setColor(new Color(piece.color()));
					canvas.fill(new Ellipse2D.Double(middle[0] - r, middle[1] - r, r * 2, r * 2));
					continue;
				}

				Path2D shape = outline(piece, middle, fit.pixels());
				Color color = new Color(piece.color());
				boolean glass = piece.kind() == JarShatter.Kind.GLASS;
				canvas.setColor(glass ? new Color(color.getRed(), color.getGreen(), color.getBlue(), 150) : color);
				canvas.fill(shape);
				canvas.setStroke(new BasicStroke((float) Math.max(THINNEST, fit.pixels() * 0.012)));
				canvas.setColor(glass ? Color.WHITE : color.darker());
				canvas.draw(shape);
			}
		}
		finally
		{
			canvas.dispose();
		}
	}

	/**
	 * Draws a soft round puff, solid in the middle and clear at its edge.
	 *
	 * @param g the canvas
	 * @param middle its middle on the canvas, x and y
	 * @param radius its radius, in pixels
	 * @param color its colour
	 */
	static void puff(Graphics2D g, double[] middle, double radius, Color color)
	{
		float r = (float) Math.max(1.5, radius);
		Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
		g.setPaint(new RadialGradientPaint((float) middle[0], (float) middle[1], r, new float[] {0f, 0.6f, 1f},
			new Color[] {color, new Color(color.getRed(), color.getGreen(), color.getBlue(), 150), clear}));
		g.fill(new Ellipse2D.Double(middle[0] - r, middle[1] - r, r * 2, r * 2));
	}

	private static Path2D outline(JarShatter.Piece piece, double[] middle, double pixels)
	{
		double[] corners = piece.outline();
		double cos = Math.cos(piece.turn());
		double sin = Math.sin(piece.turn());
		Path2D shape = new Path2D.Double();
		for (int i = 0; i < corners.length; i += 2)
		{
			double x = middle[0] + (corners[i] * cos - corners[i + 1] * sin) * pixels;
			double y = middle[1] - (corners[i] * sin + corners[i + 1] * cos) * pixels;
			if (i == 0)
				shape.moveTo(x, y);
			else
				shape.lineTo(x, y);
		}

		shape.closePath();
		return shape;
	}

	private static Graphics2D start(Graphics2D g, double opacity)
	{
		Graphics2D canvas = (Graphics2D) g.create();
		canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		canvas.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		canvas.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, opacity))));
		return canvas;
	}
}
