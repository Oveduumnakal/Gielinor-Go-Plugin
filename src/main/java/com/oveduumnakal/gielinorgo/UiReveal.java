/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Shows a part of the window, a menu or a pop-up building up from small triangles, the way creatures build up from
 * theirs, for the build-up looks. The part is painted as usual into a picture off screen, cut into a lattice of
 * triangles, and each triangle shows once the growth, spreading out from the place the part came from (the jar
 * button, the tab clicked, the pointer), reaches it. A triangle eases in over the last fifth of the growth with a
 * glow of its own colour on its edge. Run backwards, the same growth folds the part back into its source. Triangles
 * are sized to the part: the main window uses the medium size, about 36 across, and smaller parts use smaller
 * triangles in proportion, as do their times: the window takes 650 ms and a small menu about 250 ms. One reveal is
 * kept per place that uses it, holding its picture and lattice between frames. Holds no RuneLite types.
 */
final class UiReveal
{
	/** The share of the growth over which one triangle eases in. */
	static final double FRONT = 0.2;

	/** How long the quickest part takes to build, in milliseconds. */
	static final long FASTEST_MS = 200;

	/** How long the main window takes to build, in milliseconds; nothing takes longer. */
	static final long SLOWEST_MS = 650;

	/** The smallest triangle side, in pixels. */
	static final double MIN_CELL = 3;

	/** The triangle side of the main window as a share of the square root of its area: the medium size. */
	static final double MAIN_CELL_SHARE = 14 / Math.sqrt(500.0 * 330.0);

	private static final double ROW = Math.sqrt(3) / 2;
	private static final int BINS = 4;
	private static final double FIRST_OPACITY = 0.55;
	private static final double GLOW_FILL = 0.34;
	private static final double GLOW_EDGE = 0.8;
	private static final int GLOW_MIN_ALPHA = 40;
	private static final int GLOW_STEPS = 6;
	private static final double FAINTEST_GLOW = 0.1;

	private BufferedImage image;
	private Lattice lattice;

	/**
	 * Gives the side of the triangles a part is cut into.
	 *
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @return the side in pixels, in half pixels, never below {@link #MIN_CELL}
	 */
	static double cell(double width, double height)
	{
		double side = MAIN_CELL_SHARE * Math.sqrt(Math.max(0.0, width * height));
		return Math.max(MIN_CELL, Math.round(side * 2) / 2.0);
	}

	/**
	 * Gives how long a part takes to build: larger parts take longer, the main window longest.
	 *
	 * @param width the part's width in pixels
	 * @param height the part's height in pixels
	 * @param scale the window scale, so the main window at any size takes the same time
	 * @return the time in milliseconds, from {@link #FASTEST_MS} to {@link #SLOWEST_MS}
	 */
	static long durationMs(double width, double height, double scale)
	{
		double main = WindowFit.DESIGN_W * WindowFit.DESIGN_H * scale * scale;
		double share = main <= 0 ? 1.0 : Math.sqrt(Math.max(0.0, width * height) / main);
		double ms = FASTEST_MS + (SLOWEST_MS - FASTEST_MS) * share;
		return Math.round(Math.max(FASTEST_MS, Math.min(SLOWEST_MS, ms)));
	}

	/**
	 * Gives how far a triangle has come in.
	 *
	 * @param progress how far the growth has come, from 0 to 1
	 * @param key when the triangle starts, from 0 (at the source) to 1 (farthest away)
	 * @return 0 before it starts, 1 once it is in, between while it eases in
	 */
	static double arrival(double progress, double key)
	{
		double q = (progress - key * (1.0 - FRONT)) / FRONT;
		return Math.max(0.0, Math.min(1.0, q));
	}

	/**
	 * Gives the colour of the glow on a triangle's edge: the triangle's own colour, lighter and a little richer.
	 *
	 * @param rgb the triangle's colour, as 0xRRGGBB
	 * @return the glow colour, opaque
	 */
	static Color glow(int rgb)
	{
		float[] hsb = Color.RGBtoHSB(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, null);
		float hue = hsb[0];
		float sat = hsb[1];
		float max = hsb[2];
		double light = max * (1 - sat / 2);
		double hslSat = light <= 0 || light >= 1 ? 0 : (max - light) / Math.min(light, 1 - light);
		double nextLight = Math.min(0.8, light + 0.2 + 0.14 * hslSat);
		double nextSat = hslSat > 0.08 ? Math.min(1.0, hslSat + 0.2) : hslSat;
		double nextMax = nextLight + nextSat * Math.min(nextLight, 1 - nextLight);
		double hsbSat = nextMax <= 0 ? 0 : 2 * (1 - nextLight / nextMax);
		return Color.getHSBColor(hue, (float) hsbSat, (float) nextMax);
	}

	/**
	 * Paints a part, built up as far as the growth has come. At 1 or more it is simply painted.
	 *
	 * @param g the graphics
	 * @param style the style the part paints in
	 * @param area the part's bounds, with its shadow, in the graphics' units
	 * @param source where the growth starts, in the graphics' units; it may lie outside the part
	 * @param progress how far the growth has come, from 0 (nothing) to 1 (all of it)
	 * @param painter paints the part, given the graphics to paint on and the style to paint in, whose glass reads the
	 *     scene where the part really is
	 */
	void paint(Graphics2D g, WindowStyle style, Rectangle2D area, Point2D source, double progress,
		BiConsumer<Graphics2D, WindowStyle> painter)
	{
		if (progress >= 1.0)
		{
			painter.accept(g, style);
			return;
		}

		if (progress <= 0.0 || area.isEmpty())
			return;

		AffineTransform toDevice = g.getTransform();
		Rectangle onDevice = toDevice.createTransformedShape(area).getBounds();
		if (onDevice.isEmpty())
			return;

		BufferedImage picture = picture(onDevice.width, onDevice.height);
		Graphics2D off = picture.createGraphics();
		try
		{
			off.setRenderingHints(g.getRenderingHints());
			off.setFont(g.getFont());
			AffineTransform shifted = AffineTransform.getTranslateInstance(-onDevice.x, -onDevice.y);
			shifted.concatenate(toDevice);
			off.setTransform(shifted);
			painter.accept(off, style.shifted(onDevice.x, onDevice.y));
		}
		finally
		{
			off.dispose();
		}

		Point2D from = toDevice.transform(source, null);
		Lattice cut = lattice(onDevice.width, onDevice.height, from.getX() - onDevice.x, from.getY() - onDevice.y);
		AffineTransform savedTransform = g.getTransform();
		Composite savedComposite = g.getComposite();
		Object savedAntialias = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		Stroke savedStroke = g.getStroke();
		try
		{
			g.setTransform(AffineTransform.getTranslateInstance(onDevice.x, onDevice.y));
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			draw(g, picture, cut, progress, savedComposite);
		}
		finally
		{
			g.setTransform(savedTransform);
			g.setComposite(savedComposite);
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, savedAntialias);
			g.setStroke(savedStroke);
		}
	}

	private BufferedImage picture(int width, int height)
	{
		if (image == null || image.getWidth() < width || image.getHeight() < height
			|| image.getWidth() > 2 * width && image.getHeight() > 2 * height)
		{
			image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
			return image;
		}

		Graphics2D clear = image.createGraphics();
		clear.setComposite(AlphaComposite.Clear);
		clear.fillRect(0, 0, image.getWidth(), image.getHeight());
		clear.dispose();
		return image;
	}

	private Lattice lattice(int width, int height, double fromX, double fromY)
	{
		if (lattice == null || !lattice.fits(width, height, fromX, fromY))
			lattice = new Lattice(width, height, cell(width, height), fromX, fromY);

		return lattice;
	}

	private static void draw(Graphics2D g, BufferedImage picture, Lattice cut, double progress, Composite under)
	{
		float own = under instanceof AlphaComposite ? ((AlphaComposite) under).getAlpha() : 1f;
		Path2D.Float done = new Path2D.Float(Path2D.WIND_NON_ZERO);
		Path2D.Float[] easing = new Path2D.Float[BINS];
		for (int i = 0; i < BINS; i++)
			easing[i] = new Path2D.Float(Path2D.WIND_NON_ZERO);

		int count = cut.size();
		double[] heat = new double[count];
		for (int i = 0; i < count; i++)
		{
			double q = arrival(progress, cut.key[i]);
			if (q <= 0)
				continue;

			if (q >= 1)
			{
				cut.add(done, i);
				continue;
			}

			double eased = Easing.OUT_CUBIC.apply(q);
			heat[i] = 1.0 - eased;
			cut.add(easing[Math.min(BINS - 1, (int) (eased * BINS))], i);
		}

		Shape clip = g.getClip();
		g.setComposite(AlphaComposite.SrcOver.derive(own));
		g.clip(done);
		g.drawImage(picture, 0, 0, null);
		g.setClip(clip);
		for (int i = 0; i < BINS; i++)
		{
			double opacity = FIRST_OPACITY + (1.0 - FIRST_OPACITY) * (i + 0.5) / BINS;
			g.setComposite(AlphaComposite.SrcOver.derive((float) (own * opacity)));
			g.clip(easing[i]);
			g.drawImage(picture, 0, 0, null);
			g.setClip(clip);
		}

		Map<Integer, Path2D.Float> glows = new HashMap<>();
		for (int i = 0; i < count; i++)
		{
			if (heat[i] < FAINTEST_GLOW)
				continue;

			int argb = picture.getRGB(cut.sampleX(i, picture.getWidth()), cut.sampleY(i, picture.getHeight()));
			int alpha = argb >>> 24;
			if (alpha < GLOW_MIN_ALPHA)
				continue;

			int strength = Math.min(GLOW_STEPS - 1, (int) (heat[i] * alpha / 255.0 * GLOW_STEPS));
			int bucket = (argb & 0xF0F0F0) << 4 | strength;
			cut.add(glows.computeIfAbsent(bucket, b -> new Path2D.Float(Path2D.WIND_NON_ZERO)), i);
		}

		float edge = (float) Math.max(0.5, Math.min(1.6, cut.cell * 0.06));
		g.setStroke(new BasicStroke(edge, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));
		for (Map.Entry<Integer, Path2D.Float> each : glows.entrySet())
		{
			int bucket = each.getKey();
			double strength = ((bucket & 0xF) + 0.5) / GLOW_STEPS;
			int rgb = bucket >>> 4 & 0xF0F0F0 | 0x080808;
			g.setColor(glow(rgb));
			g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1.0, own * strength * GLOW_FILL)));
			g.fill(each.getValue());
			g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1.0, own * strength * GLOW_EDGE)));
			g.draw(each.getValue());
		}
	}

	/**
	 * A part's area cut into triangles, each with the time it starts. Rows of equal triangles alternate pointing up
	 * and down; the outer ones are clipped to the area. A triangle's start is its distance from the source, scaled
	 * so the nearest starts at 0 and the farthest at 1.
	 */
	static final class Lattice
	{
		final int width;
		final int height;
		final double cell;
		final double fromX;
		final double fromY;
		final float[] points;
		final double[] key;

		Lattice(int width, int height, double cell, double fromX, double fromY)
		{
			this.width = width;
			this.height = height;
			this.cell = cell;
			this.fromX = fromX;
			this.fromY = fromY;
			double rowHeight = cell * ROW;
			int rows = (int) Math.ceil(height / rowHeight);
			int cols = (int) Math.ceil(width / cell) + 2;
			float[] all = new float[rows * (cols + 1) * 2 * 6];
			int n = 0;
			for (int r = 0; r < rows; r++)
			{
				for (int c = 0; c <= cols; c++)
				{
					double[] topLeft = vertex(r, c, rowHeight);
					double[] topRight = vertex(r, c + 1, rowHeight);
					double[] bottomLeft = vertex(r + 1, c, rowHeight);
					double[] bottomRight = vertex(r + 1, c + 1, rowHeight);
					if (r % 2 == 0)
					{
						n = put(all, n, topLeft, topRight, bottomLeft);
						n = put(all, n, bottomLeft, bottomRight, topRight);
					}
					else
					{
						n = put(all, n, bottomLeft, bottomRight, topLeft);
						n = put(all, n, topLeft, topRight, bottomRight);
					}
				}
			}

			points = Arrays.copyOf(all, n);
			key = keys(points, fromX, fromY);
		}

		/** @return how many triangles there are */
		int size()
		{
			return points.length / 6;
		}

		boolean fits(int w, int h, double x, double y)
		{
			return w == width && h == height && Math.abs(x - fromX) < 0.5 && Math.abs(y - fromY) < 0.5;
		}

		private double[] vertex(int row, int col, double rowHeight)
		{
			double x = (col - 1) * cell + (row % 2 == 1 ? cell / 2 : 0);
			double y = row * rowHeight;
			return new double[]{Math.max(0, Math.min(width, x)), Math.max(0, Math.min(height, y))};
		}

		private static int put(float[] out, int n, double[] a, double[] b, double[] c)
		{
			double area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
			if (Math.abs(area) < 0.02)
				return n;

			double[] second = area > 0 ? b : c;
			double[] third = area > 0 ? c : b;
			out[n] = (float) a[0];
			out[n + 1] = (float) a[1];
			out[n + 2] = (float) second[0];
			out[n + 3] = (float) second[1];
			out[n + 4] = (float) third[0];
			out[n + 5] = (float) third[1];
			return n + 6;
		}

		private static double[] keys(float[] points, double fromX, double fromY)
		{
			int count = points.length / 6;
			double[] out = new double[count];
			double near = Double.MAX_VALUE;
			double far = 0;
			for (int i = 0; i < count; i++)
			{
				int o = i * 6;
				double cx = (points[o] + points[o + 2] + points[o + 4]) / 3.0;
				double cy = (points[o + 1] + points[o + 3] + points[o + 5]) / 3.0;
				out[i] = Math.hypot(cx - fromX, cy - fromY);
				near = Math.min(near, out[i]);
				far = Math.max(far, out[i]);
			}

			double span = far - near;
			for (int i = 0; i < count; i++)
				out[i] = span <= 0 ? 0 : (out[i] - near) / span;

			return out;
		}

		void add(Path2D.Float path, int i)
		{
			int o = i * 6;
			path.moveTo(points[o], points[o + 1]);
			path.lineTo(points[o + 2], points[o + 3]);
			path.lineTo(points[o + 4], points[o + 5]);
			path.closePath();
		}

		Shape triangle(int i)
		{
			Path2D.Float path = new Path2D.Float();
			add(path, i);
			return path;
		}

		int sampleX(int i, int limit)
		{
			int o = i * 6;
			int x = (int) ((points[o] + points[o + 2] + points[o + 4]) / 3.0);
			return Math.max(0, Math.min(limit - 1, x));
		}

		int sampleY(int i, int limit)
		{
			int o = i * 6;
			int y = (int) ((points[o + 1] + points[o + 3] + points[o + 5]) / 3.0);
			return Math.max(0, Math.min(limit - 1, y));
		}
	}
}
