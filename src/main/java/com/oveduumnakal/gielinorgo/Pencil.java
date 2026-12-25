/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.SplittableRandom;

/**
 * Draws a picture over again in coloured pencil, for the Field journal's Summary page: thousands of thin strokes that
 * follow its shapes, each in the colour of the picture where it starts and ending where that colour does, with more
 * pressure where the picture is darker than round it and crossed dark strokes in its shadows. A creature also gets a
 * dark outline. It is drawn {@link #FINE} times as large and then brought down, so a line can be thinner than a pixel.
 *
 * <p>Every stroke has its own place and chance, which do not depend on the picture. The pictures of a creature that
 * moves are therefore drawn with the same strokes, and only those where something moved change. A drawing takes far
 * longer than a frame has, so {@link PencilBox} makes them on a thread of its own. Holds no RuneLite types.
 */
final class Pencil
{
	/** How many times larger than it is shown a drawing is made. */
	static final int FINE = 3;

	private static final Color PAPER = new Color(0xF3E8CC);

	/** How strongly the usual slant pulls strokes where no shape leads them. */
	private static final double USUAL_PULL = 70;
	private static final double USUAL_SLANT = -0.7;

	/** How far the colour may stray, summed over red, green and blue, before a stroke ends. */
	private static final double STRAYS = 66;
	private static final double SHADOW_STRAYS = 150;

	/** How dark a shadow stroke is beside the picture. */
	private static final double SHADOW_PRESS = 0.72;
	private static final double RICHER = 1.14;

	/** How far a stroke goes before it may turn again. */
	private static final double STEP = 4;
	private static final double MOST_TURN = 0.3;

	private static final double SCENE_PAPER = 0.2;
	private static final double CREATURE_PAPER = 0.24;
	private static final double TOOTH = 0.12;
	private static final double TOOTH_FROM = 0.35;

	private static final double OUTLINES = 1.9;
	private static final float OUTLINE_WIDTH = 1.9f;
	private static final int OUTLINE_STRENGTH = 185;

	/** Where one kind of stroke goes and how it is pressed. */
	private enum Where
	{
		/** Everywhere. */
		ALL,

		/** Where the picture is darker than round it, pressed harder. */
		DARKER,

		/** Where the picture is lighter than round it, pressed less. */
		LIGHTER,

		/** In shadows, with a dark pencil. */
		SHADOW
	}

	/** One time over the paper with one pencil. */
	private static final class Layer
	{
		private final Where where;
		private final double turn;
		private final double length;
		private final double width;
		private final double cover;
		private final double uneven;
		private final int strength;

		private Layer(Where where, double turn, double length, double width, double cover, double uneven, int strength)
		{
			this.where = where;
			this.turn = turn;
			this.length = length;
			this.width = width;
			this.cover = cover;
			this.uneven = uneven;
			this.strength = strength;
		}
	}

	private static final Layer[] SCENE =
	{
		new Layer(Where.ALL, 0, 44, 2.3, 1.2, 0.066, 170),
		new Layer(Where.ALL, 0, 30, 1.35, 2.1, 0.11, 205),
		new Layer(Where.DARKER, 0, 20, 1.2, 0.9, 0.11, 190),
		new Layer(Where.LIGHTER, 0, 18, 1.1, 0.45, 0.11, 170),
		new Layer(Where.SHADOW, 0.9, 34, 1.15, 0.75, 0.1, 150),
		new Layer(Where.SHADOW, -0.5, 34, 1.15, 0.5, 0.1, 150),
	};

	private static final Layer[] CREATURE =
	{
		new Layer(Where.ALL, 0, 30, 2.1, 1.0, 0.1, 165),
		new Layer(Where.ALL, 0, 24, 1.3, 1.9, 0.15, 205),
		new Layer(Where.DARKER, 0, 18, 1.2, 1.4, 0.13, 195),
		new Layer(Where.LIGHTER, 0, 16, 1.1, 0.7, 0.12, 180),
		new Layer(Where.SHADOW, 0.9, 26, 1.15, 0.7, 0.1, 135),
		new Layer(Where.SHADOW, -0.5, 26, 1.15, 0.45, 0.1, 135),
	};

	private final int w;
	private final int h;
	private final int fineW;
	private final int fineH;
	private final long seed;

	/** The red, green and blue of the large picture, from 0 to 255. */
	private final float[][] colour;

	/** How solid the large picture is, from 0 to 1. */
	private final float[] solid;

	/** The way the shapes run at each pixel of the small picture, and how much darker than round it each is. */
	private float[] lean;
	private float[] darker;

	/** What counts as a shadow: darker than this, by chance up to the range more. */
	private double shade = 60;
	private double shadeRange = 55;

	private Pencil(BufferedImage large, long seed)
	{
		fineW = large.getWidth();
		fineH = large.getHeight();
		w = fineW / FINE;
		h = fineH / FINE;
		this.seed = seed;
		int[] argb = pixels(large);
		colour = new float[3][argb.length];
		solid = new float[argb.length];
		int[] paper = {PAPER.getRed(), PAPER.getGreen(), PAPER.getBlue()};
		for (int i = 0; i < argb.length; i++)
		{
			float alpha = (argb[i] >>> 24) / 255f;
			solid[i] = alpha;
			for (int k = 0; k < 3; k++)
				colour[k][i] = (argb[i] >> 16 - 8 * k & 0xFF) * alpha + paper[k] * (1 - alpha);
		}
	}

	/**
	 * Draws a scene.
	 *
	 * @param large the scene, {@link #FINE} times as large as it will be shown, with nothing see-through
	 * @param seed picks where the strokes lie
	 * @return the drawing
	 */
	static BufferedImage scene(BufferedImage large, long seed)
	{
		Pencil pencil = new Pencil(large, seed);
		float[][] small = {pencil.brought(pencil.colour[0]), pencil.brought(pencil.colour[1]),
			pencil.brought(pencil.colour[2])};
		float[][] round = pencil.soft(small, 3, 3);
		pencil.lean = pencil.along(small);
		pencil.darker = new float[pencil.w * pencil.h];
		for (int i = 0; i < pencil.darker.length; i++)
			pencil.darker[i] = light(round, i) - light(small, i);

		return pencil.draw(SCENE, SCENE_PAPER, null);
	}

	/**
	 * Draws a creature, on a sheet that is clear round it.
	 *
	 * @param picture the creature's picture, {@link #FINE} times as large as it will be shown
	 * @param seed picks where the strokes lie; the same for every picture of one that moves
	 * @return the drawing
	 */
	static BufferedImage creature(BufferedImage picture, long seed)
	{
		Pencil pencil = new Pencil(picture, seed);
		float[][] small = {pencil.brought(pencil.colour[0]), pencil.brought(pencil.colour[1]),
			pencil.brought(pencil.colour[2])};
		float[] whole = pencil.brought(pencil.solid);
		return pencil.draw(CREATURE, CREATURE_PAPER, pencil.study(small, whole));
	}

	/**
	 * Takes in a creature: gives a dark or flat one more light and contrast, or its shapes would drown in the strokes.
	 *
	 * @param small its red, green and blue as it will be shown
	 * @param whole how solid it is there
	 * @return the outline's colour, after how solid the creature is round each pixel
	 */
	private Outline study(float[][] small, float[] whole)
	{
		float[][] round = roundOwn(small, whole);
		int[] count = new int[256];
		int all = 0;
		double[] body = new double[3];
		for (int i = 0; i < whole.length; i++)
		{
			if (whole[i] <= 0.95f)
				continue;

			count[Math.max(0, Math.min(255, (int) light(small, i)))]++;
			all++;
			for (int k = 0; k < 3; k++)
				body[k] += small[k][i];
		}

		int low = 0;
		for (int n = count[0]; low < 255 && n < all * 0.05; n += count[low])
			low++;

		int high = 255;
		for (int n = count[255]; high > 0 && n < all * 0.05; n += count[high])
			high--;

		double gain = Math.max(1, Math.min(1.2, 105.0 / Math.max(1, high)));
		double pop = high - low < 70 ? 1.5 : 0.7;
		for (int i = 0; i < solid.length; i++)
		{
			int at = i / fineW / FINE * w + i % fineW / FINE;
			for (int k = 0; k < 3 && solid[i] >= 0.5f; k++)
			{
				double lifted = (colour[k][i] + (colour[k][i] - round[k][at]) * pop) * gain;
				colour[k][i] = (float) Math.max(0, Math.min(255, lifted));
			}
		}

		lean = along(small);
		darker = new float[w * h];
		for (int i = 0; i < darker.length; i++)
			darker[i] = whole[i] < 0.6f ? 0 : (float) ((light(round, i) - light(small, i)) * (1 + pop));

		shade = low * gain;
		shadeRange = Math.max(1, (high - low) * gain * 0.3);
		int n = Math.max(1, all);
		Color ink = new Color((int) Math.min(58, 6 + body[0] / n * 0.34), (int) Math.min(40, 4 + body[1] / n * 0.3),
			(int) Math.min(30, 3 + body[2] / n * 0.3), OUTLINE_STRENGTH);
		return new Outline(ink, soft(new float[][] {whole}, 1)[0]);
	}

	/** Gives the mean colour round each place, of the creature only, so its edge does not count the paper beside it. */
	private float[][] roundOwn(float[][] small, float[] whole)
	{
		int[] paper = {PAPER.getRed(), PAPER.getGreen(), PAPER.getBlue()};
		float[][] own = new float[4][w * h];
		for (int i = 0; i < whole.length; i++)
		{
			own[3][i] = whole[i];
			for (int k = 0; k < 3; k++)
				own[k][i] = small[k][i] - paper[k] * (1 - whole[i]);
		}

		own = soft(own, 3, 3);
		float[][] out = new float[3][w * h];
		for (int i = 0; i < whole.length; i++)
		{
			for (int k = 0; k < 3; k++)
				out[k][i] = own[3][i] < 0.02f ? 0 : own[k][i] / own[3][i];
		}

		return out;
	}

	/** Where a creature ends and what its outline is drawn in. */
	private static final class Outline
	{
		private final Color ink;
		private final float[] whole;

		private Outline(Color ink, float[] whole)
		{
			this.ink = ink;
			this.whole = whole;
		}
	}

	private BufferedImage draw(Layer[] layers, double paper, Outline outline)
	{
		BufferedImage sheet = new BufferedImage(fineW, fineH, BufferedImage.TYPE_INT_ARGB);
		int[] argb = pixels(sheet);
		for (int i = 0; i < argb.length; i++)
		{
			Color own = new Color((int) colour[0][i], (int) colour[1][i], (int) colour[2][i]);
			argb[i] = (int) (solid[i] * 255) << 24 | WindowTheme.mix(own, PAPER, paper).getRGB() & 0xFFFFFF;
		}

		Graphics2D g = sheet.createGraphics();
		WindowStyle.prepare(g);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		for (int i = 0; i < layers.length; i++)
			fill(g, layers[i], seed * 31 + i);

		if (outline != null)
			outline(g, outline);

		g.dispose();
		return shown(argb);
	}

	private void fill(Graphics2D g, Layer layer, long salt)
	{
		g.setStroke(new BasicStroke((float) layer.width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		int strokes = (int) (fineW * (double) fineH * layer.cover / (layer.length * layer.width));
		for (int n = 0; n < strokes; n++)
		{
			SplittableRandom chance = new SplittableRandom(salt * 1_000_003 + n);
			double x = chance.nextDouble() * fineW;
			double y = chance.nextDouble() * fineH;
			int at = (int) y * fineW + (int) x;
			double wants = shade + shadeRange * chance.nextDouble();
			double strays = chance.nextDouble() + chance.nextDouble() + chance.nextDouble() - 1.5;
			double press = 1 + strays * 2 * layer.uneven;
			float dark = darker[small(x, y)];
			if (solid[at] < 0.5f || layer.where == Where.DARKER && dark < 3 || layer.where == Where.LIGHTER && dark > -4
				|| layer.where == Where.SHADOW && light(colour, at) > wants)
				continue;

			if (layer.where == Where.DARKER)
				press -= Math.min(0.38, dark * 0.016);
			else if (layer.where == Where.LIGHTER)
				press += Math.min(0.3, -dark * 0.012);
			else if (layer.where == Where.SHADOW)
				press = SHADOW_PRESS;

			g.setColor(pencil(at, press, layer.strength));
			g.draw(stroke(x, y, layer, chance));
		}
	}

	private Color pencil(int at, double press, int strength)
	{
		double light = light(colour, at);
		int[] out = new int[3];
		for (int k = 0; k < 3; k++)
			out[k] = (int) Math.max(0, Math.min(255, (light + (colour[k][at] - light) * RICHER) * press));

		return new Color(out[0], out[1], out[2], strength);
	}

	/** Leads one stroke along the shapes until its length is up or the colour changes. */
	private Path2D stroke(double fromX, double fromY, Layer layer, SplittableRandom chance)
	{
		double x = fromX;
		double y = fromY;
		int from = (int) y * fineW + (int) x;
		double length = layer.length * (0.5 + chance.nextDouble());
		double way = lean[small(x, y)] + layer.turn + (chance.nextDouble() - 0.5) * 0.2;
		way += chance.nextBoolean() ? Math.PI : 0;
		double strays = layer.where == Where.SHADOW ? SHADOW_STRAYS : STRAYS;
		Path2D path = new Path2D.Double();
		path.moveTo(x, y);
		for (double gone = 0; gone < length; gone += STEP)
		{
			x += Math.cos(way) * STEP;
			y += Math.sin(way) * STEP;
			if (x < 0 || y < 0 || x >= fineW || y >= fineH)
				break;

			int at = (int) y * fineW + (int) x;
			if (solid[at] < 0.3f || apart(at, from) > strays)
				break;

			path.lineTo(x, y);
			double turn = Math.IEEEremainder(lean[small(x, y)] + layer.turn - way, Math.PI);
			way += Math.max(-MOST_TURN, Math.min(MOST_TURN, turn * 0.5));
		}

		if (path.getCurrentPoint().getX() == fromX && path.getCurrentPoint().getY() == fromY)
			path.lineTo(fromX + Math.cos(way) * 2, fromY + Math.sin(way) * 2);

		return path;
	}

	private double apart(int a, int b)
	{
		return Math.abs(colour[0][a] - colour[0][b]) + Math.abs(colour[1][a] - colour[1][b])
			+ Math.abs(colour[2][a] - colour[2][b]);
	}

	/** Draws the outline: many short dark strokes along the edge, some a little off it. */
	private void outline(Graphics2D g, Outline outline)
	{
		float[] whole = outline.whole;
		g.setStroke(new BasicStroke(OUTLINE_WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(outline.ink);
		for (int n = 0; n < w * h * OUTLINES; n++)
		{
			SplittableRandom chance = new SplittableRandom(seed * 7_919 + 91_000_000_007L + n);
			double x = chance.nextDouble() * w;
			double y = chance.nextDouble() * h;
			int from = (int) y * w + (int) x;
			if (whole[from] < 0.3f || whole[from] > 0.72f)
				continue;

			double length = 5 + chance.nextDouble() * 9;
			double way = lean[from];
			x += (chance.nextDouble() - 0.5) * 0.5;
			y += (chance.nextDouble() - 0.5) * 0.5;
			Path2D path = new Path2D.Double();
			path.moveTo(x * FINE, y * FINE);
			for (double gone = 0; gone < length; gone++)
			{
				x += Math.cos(way);
				y += Math.sin(way);
				if (x < 0 || y < 0 || x >= w || y >= h)
					break;

				int at = (int) y * w + (int) x;
				if (whole[at] < 0.15f || whole[at] > 0.9f)
					break;

				path.lineTo(x * FINE, y * FINE);
				double turn = Math.IEEEremainder(lean[at] - way, Math.PI);
				way += Math.max(-0.5, Math.min(0.5, turn * 0.7));
			}

			g.draw(path);
		}
	}

	/** Gives the place in the small picture of a point in the large one. */
	private int small(double x, double y)
	{
		return Math.min(h - 1, (int) y / FINE) * w + Math.min(w - 1, (int) x / FINE);
	}

	/** Brings the drawing down to its size, with a little bare paper where the paper is low. */
	private BufferedImage shown(int[] argb)
	{
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		int[] small = pixels(out);
		for (int i = 0; i < small.length; i++)
		{
			int[] sum = new int[4];
			for (int d = 0; d < FINE * FINE; d++)
			{
				int from = argb[(i / w * FINE + d / FINE) * fineW + i % w * FINE + d % FINE];
				int alpha = from >>> 24;
				sum[3] += alpha;
				for (int k = 0; k < 3; k++)
					sum[k] += (from >> 16 - 8 * k & 0xFF) * alpha;
			}

			if (sum[3] == 0)
				continue;

			double bare = Math.max(0, SketchSpread.chance(i % w, i / w, (int) seed + 5) - TOOTH_FROM) * TOOTH;
			Color own = new Color(sum[0] / sum[3], sum[1] / sum[3], sum[2] / sum[3]);
			small[i] = sum[3] / (FINE * FINE) << 24 | WindowTheme.mix(own, PAPER, bare).getRGB() & 0xFFFFFF;
		}

		return out;
	}

	/** Gives one colour of the large picture at the size it is shown. */
	private float[] brought(float[] large)
	{
		float[] out = new float[w * h];
		for (int i = 0; i < out.length; i++)
		{
			for (int d = 0; d < FINE * FINE; d++)
				out[i] += large[(i / w * FINE + d / FINE) * fineW + i % w * FINE + d % FINE];

			out[i] /= FINE * FINE;
		}

		return out;
	}

	/** Gives the way the shapes run at each place, and the usual slant where nothing leads. */
	private float[] along(float[][] small)
	{
		float[] green = soft(new float[][] {small[1]}, 1)[0];
		float[][] turns = new float[3][w * h];
		for (int y = 1; y < h - 1; y++)
		{
			for (int x = 1; x < w - 1; x++)
			{
				int i = y * w + x;
				float across = green[i + 1] - green[i - 1];
				float down = green[i + w] - green[i - w];
				turns[0][i] = across * across;
				turns[1][i] = down * down;
				turns[2][i] = across * down;
			}
		}

		turns = soft(turns, 5, 4);
		double pullX = Math.cos(2 * USUAL_SLANT) * USUAL_PULL;
		double pullY = Math.sin(2 * USUAL_SLANT) * USUAL_PULL;
		float[] out = new float[w * h];
		for (int i = 0; i < out.length; i++)
			out[i] = (float) (Math.atan2(pullY - 2 * turns[2][i], pullX - turns[0][i] + turns[1][i]) / 2);

		return out;
	}

	/** Blurs each picture, once for every reach given. */
	private float[][] soft(float[][] pictures, int... reaches)
	{
		float[][] out = pictures.clone();
		for (int reach : reaches)
		{
			for (int k = 0; k < out.length; k++)
				out[k] = blurred(blurred(out[k], w, h, 1, w, reach), h, w, w, 1, reach);
		}

		return out;
	}

	/** Gives the mean of so many pixels on both sides along each line, by keeping a running sum. */
	private static float[] blurred(float[] from, int length, int lines, int step, int next, int reach)
	{
		float[] out = new float[from.length];
		for (int line = 0; line < lines; line++)
		{
			double sum = 0;
			int count = 0;
			for (int i = 0; i < Math.min(reach, length); i++, count++)
				sum += from[line * next + i * step];

			for (int i = 0; i < length; i++)
			{
				if (i + reach < length)
				{
					sum += from[line * next + (i + reach) * step];
					count++;
				}

				if (i - reach > 0)
				{
					sum -= from[line * next + (i - reach - 1) * step];
					count--;
				}

				out[line * next + i * step] = (float) (sum / count);
			}
		}

		return out;
	}

	private static float light(float[][] colour, int i)
	{
		return colour[0][i] * 0.3f + colour[1][i] * 0.59f + colour[2][i] * 0.11f;
	}

	private static int[] pixels(BufferedImage image)
	{
		if (image.getType() == BufferedImage.TYPE_INT_ARGB)
		{
			DataBufferInt data = (DataBufferInt) image.getRaster().getDataBuffer();
			return data.getData();
		}

		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}
}
