/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Shows a picture as cut glass, for Glass silver's Summary page: flat facets, each in the mean colour of the picture
 * behind it, tilted its own way so it catches more or less light, with a bright line along the edges that face the
 * light. The corners lie where the picture has edges, close together where much is going on and far apart where not, so
 * its shapes stay clear.
 *
 * <p>The facets are cut once, from {@link #CUT_SIDE} or so pixels across whatever the size shown. The pictures of a
 * scene or a creature that moves are then all shown through the same facets, so only colours change and nothing
 * flickers. Cutting takes far longer than a frame has and showing a picture a few milliseconds, so both belong on a
 * thread of their own. Holds no RuneLite types.
 */
final class GlassCut
{
	/** Picks where the facets lie; the same for everything, so a picture that is cut again comes out the same. */
	private static final long SEED = 813;

	/** How many places each way a pixel is tested in, so the facets' edges are smooth. */
	private static final int FINE = 2;
	private static final int PARTS = FINE * FINE;

	/** How wide the picture is taken when the facets are cut: a scene, and a creature. */
	private static final int CUT_SIDE = 400;
	private static final int CREATURE_SIDE = 220;

	/** How strong an edge must be to draw a corner to it. */
	private static final double EDGE = 6;

	/** How many of a creature's pictures say where its edges are. */
	private static final int LOOKED_AT = 6;
	private static final double SOLID = 0.02;
	private static final int OUTSIDE = 2;

	/** How much of a facet is its mean colour; the rest is the picture seen through it. */
	private static final double CREATURE_OWN = 0.72;

	/** How much brighter or darker a facet is by its tilt, and by the place in it. */
	private static final double SCENE_TILT = 0.1;
	private static final double CREATURE_TILT = 0.07;
	private static final double FALL = 0.09;

	private static final double LINE_WIDTH = 1.4;
	private static final double LINE = 0.04;
	private static final double LINE_LIT = 0.2;
	private static final double LINE_SHADE = 0.16;
	private static final int SHARE = 256;

	private final int width;
	private final int height;
	private final boolean creature;
	private final int facets;

	/** Which facet each part of each pixel lies in. */
	private final short[] facet;

	/** How bright each pixel is beside its facet, {@link #SHARE} being the same. */
	private final short[] bright;

	/** How much of each pixel is a line, {@link #SHARE} being all of it: white above 0 and dark below. */
	private final short[] line;

	private GlassCut(List<double[]> points, double scale, int width, int height, boolean creature)
	{
		this.width = width;
		this.height = height;
		this.creature = creature;
		facet = new short[width * height * PARTS];
		bright = new short[width * height];
		line = new short[width * height];
		Arrays.fill(bright, (short) SHARE);
		List<int[]> triangles = Triangles.join(points);
		facets = triangles.size() + 1;
		for (int i = 0; i < triangles.size(); i++)
		{
			double[] corners = new double[6];
			for (int k = 0; k < 3; k++)
			{
				corners[2 * k] = points.get(triangles.get(i)[k])[0] * scale;
				corners[2 * k + 1] = points.get(triangles.get(i)[k])[1] * scale;
			}

			new Facet(corners, i + 1).lay();
		}
	}

	/**
	 * Cuts the glass for a scene.
	 *
	 * @param picture the scene, or the first picture of one that moves
	 * @param width how wide it is shown
	 * @param height how high it is shown
	 * @return the glass
	 */
	static GlassCut scene(BufferedImage picture, int width, int height)
	{
		int w = Math.max(1, width);
		int h = Math.max(1, height);
		int down = Math.max(1, (int) Math.round(CUT_SIDE * (double) h / w));
		Points points = new Points(Collections.singletonList(picture), CUT_SIDE, down, false);
		return new GlassCut(points.chosen, w / (double) CUT_SIDE, w, h, false);
	}

	/**
	 * Cuts the glass for a creature.
	 *
	 * @param pictures its pictures, square, all of those that will be shown
	 * @param side how large they are shown
	 * @return the glass
	 */
	static GlassCut creature(List<BufferedImage> pictures, int side)
	{
		int shown = Math.max(1, side);
		List<BufferedImage> some = new ArrayList<>();
		int step = Math.max(1, pictures.size() / LOOKED_AT);
		for (int i = 0; i < pictures.size(); i += step)
			some.add(pictures.get(i));

		Points points = new Points(some, CREATURE_SIDE, CREATURE_SIDE, true);
		return new GlassCut(points.chosen, shown / (double) CREATURE_SIDE, shown, shown, true);
	}

	/** @return how wide its pictures are */
	int width()
	{
		return width;
	}

	/** @return how high its pictures are */
	int height()
	{
		return height;
	}

	/** @return how many facets there are, for tests */
	int facets()
	{
		return facets - 1;
	}

	/**
	 * Shows a picture through the glass.
	 *
	 * @param picture the picture
	 * @param out where it goes, as large as the glass and with an alpha channel, or null for a new one
	 * @return the picture in glass
	 */
	BufferedImage show(BufferedImage picture, BufferedImage out)
	{
		int[] from = pixels(sized(picture, width, height));
		int[] mean = means(from);
		BufferedImage to = out == null ? new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB) : out;
		int[] shown = pixels(to);
		int own = creature ? (int) (CREATURE_OWN * SHARE) : SHARE;
		for (int i = 0; i < shown.length; i++)
		{
			int alpha = from[i] >>> 24;
			if (alpha == 0)
			{
				shown[i] = 0;
				continue;
			}

			int r = 0;
			int g = 0;
			int b = 0;
			for (int part = i * PARTS; part < (i + 1) * PARTS; part++)
			{
				int colour = mean[facet[part] & 0xFFFF];
				r += colour >> 16 & 0xFF;
				g += colour >> 8 & 0xFF;
				b += colour & 0xFF;
			}

			shown[i] = alpha << 24 | tone(r / PARTS, from[i] >> 16 & 0xFF, own, i) << 16
				| tone(g / PARTS, from[i] >> 8 & 0xFF, own, i) << 8 | tone(b / PARTS, from[i] & 0xFF, own, i);
		}

		return to;
	}

	private int tone(int facetTone, int through, int own, int i)
	{
		int tone = (facetTone * own + through * (SHARE - own)) / SHARE * bright[i] / SHARE;
		int share = Math.abs(line[i]);
		int inked = (tone * (SHARE - share) + (line[i] > 0 ? 255 : tone * 2 / 5) * share) / SHARE;
		return Math.max(0, Math.min(255, inked));
	}

	/** Gives the mean colour behind each facet; what is see-through does not count. */
	private int[] means(int[] from)
	{
		long[] sums = new long[facets * 4];
		for (int i = 0; i < from.length; i++)
		{
			int alpha = from[i] >>> 24;
			int at = (facet[i * PARTS] & 0xFFFF) * 4;
			sums[at] += (from[i] >> 16 & 0xFF) * alpha;
			sums[at + 1] += (from[i] >> 8 & 0xFF) * alpha;
			sums[at + 2] += (from[i] & 0xFF) * alpha;
			sums[at + 3] += alpha;
		}

		int[] out = new int[facets];
		for (int i = 0; i < facets; i++)
		{
			long all = sums[i * 4 + 3];
			if (all > 0)
				out[i] = (int) (sums[i * 4] / all) << 16 | (int) (sums[i * 4 + 1] / all) << 8
					| (int) (sums[i * 4 + 2] / all);
		}

		return out;
	}

	/** One triangle of glass, while it is laid on the pixels it covers. */
	private final class Facet
	{
		private final double[] corners;
		private final int number;
		private final double size;
		private final double middleX;
		private final double middleY;
		private final double tiltX;
		private final double tiltY;

		/** How each side's line looks: above 0 the side faces the light. */
		private final double[] lit = new double[3];
		private int nearest;

		private Facet(double[] given, int number)
		{
			double area = ShardSheet.area(given, given.length);
			corners = area >= 0 ? given
				: new double[] {given[0], given[1], given[4], given[5], given[2], given[3]};
			this.number = number;
			size = Math.sqrt(Math.max(1, Math.abs(area)));
			middleX = (corners[0] + corners[2] + corners[4]) / 3;
			middleY = (corners[1] + corners[3] + corners[5]) / 3;
			SplittableRandom chance = new SplittableRandom(SEED * 31 + number);
			double way = chance.nextDouble() * Math.PI * 2;
			double lean = 0.35 + chance.nextDouble() * 0.65;
			tiltX = Math.cos(way) * lean;
			tiltY = Math.sin(way) * lean;
			for (int side = 0; side < 3; side++)
			{
				int next = (2 * side + 2) % 6;
				double x = corners[next] - corners[2 * side];
				double y = corners[next + 1] - corners[2 * side + 1];
				lit[side] = (x - y) / Math.max(1e-9, Math.hypot(x, y)) / Math.sqrt(2);
			}
		}

		private void lay()
		{
			int left = (int) Math.max(0, Math.floor(Math.min(corners[0], Math.min(corners[2], corners[4]))));
			int right = (int) Math.min(width, Math.ceil(Math.max(corners[0], Math.max(corners[2], corners[4]))));
			int top = (int) Math.max(0, Math.floor(Math.min(corners[1], Math.min(corners[3], corners[5]))));
			int bottom = (int) Math.min(height, Math.ceil(Math.max(corners[1], Math.max(corners[3], corners[5]))));
			for (int y = top; y < bottom; y++)
			{
				for (int x = left; x < right; x++)
				{
					for (int part = 0; part < PARTS; part++)
					{
						if (inside(x + (part % FINE + 0.5) / FINE, y + (part / FINE + 0.5) / FINE) >= 0)
							facet[(y * width + x) * PARTS + part] = (short) number;
					}

					double deep = inside(x + 0.5, y + 0.5);
					if (deep >= 0)
						light(x, y, deep);
				}
			}
		}

		/** Gives how far inside a point is, below 0 when it is not, and notes the side it is nearest to. */
		private double inside(double x, double y)
		{
			double least = Double.MAX_VALUE;
			for (int side = 0; side < 3; side++)
			{
				int next = (2 * side + 2) % 6;
				double alongX = corners[next] - corners[2 * side];
				double alongY = corners[next + 1] - corners[2 * side + 1];
				double deep = (alongX * (y - corners[2 * side + 1]) - alongY * (x - corners[2 * side]))
					/ Math.max(1e-9, Math.hypot(alongX, alongY));
				if (deep < least)
				{
					least = deep;
					nearest = side;
				}
			}

			return least;
		}

		private void light(int x, int y, double deep)
		{
			double sheen = -(tiltX + tiltY) / Math.sqrt(2) * (creature ? CREATURE_TILT : SCENE_TILT);
			double fall = -((x - middleX) * tiltX + (y - middleY) * tiltY) / size * FALL;
			int at = y * width + x;
			bright[at] = (short) Math.round((1 + sheen + fall) * SHARE);
			double near = Math.max(0, 1 - deep / LINE_WIDTH);
			double facing = lit[nearest];
			double strength = facing > 0 ? LINE + LINE_LIT * facing : -LINE + LINE_SHADE * facing;
			line[at] = (short) Math.round(near * strength * SHARE);
		}
	}

	/** Chooses where the facets' corners go. */
	private static final class Points
	{
		private final List<double[]> chosen = new ArrayList<>();
		private final int w;
		private final int h;
		private final float[] edges;

		private Points(List<BufferedImage> pictures, int w, int h, boolean creature)
		{
			this.w = w;
			this.h = h;
			edges = new float[w * h];
			float[] whole = new float[w * h];
			for (BufferedImage picture : pictures)
				look(pixels(sized(picture, w, h)), whole, creature);

			frame();
			float[] busy = Blur.soft(Blur.soft(edges, w, h, 6), w, h, 6);
			SplittableRandom chance = new SplittableRandom(SEED);
			for (int n = 0; n < w * h / 5; n++)
			{
				double x = chance.nextDouble() * w;
				double y = chance.nextDouble() * h;
				int led = led((int) x, (int) y, creature ? 3 : 6);
				int at = led < 0 ? (int) y * w + (int) x : led;
				if (creature && led < 0 && whole[at] < SOLID)
					continue;

				double detail = Math.min(1, busy[at] / (creature ? 26 : 15));
				put(led < 0 ? x : at % w, led < 0 ? y : at / w, creature ? 13 - 7 * detail : 34 - 26 * detail);
			}
		}

		/** Takes in how strong the edges of a picture are; what is clear counts as far darker than any creature. */
		private void look(int[] argb, float[] whole, boolean creature)
		{
			float[] light = new float[argb.length];
			for (int i = 0; i < argb.length; i++)
			{
				float alpha = (argb[i] >>> 24) / 255f;
				whole[i] = Math.max(whole[i], alpha);
				light[i] = ((argb[i] >> 16 & 0xFF) * 0.3f + (argb[i] >> 8 & 0xFF) * 0.59f + (argb[i] & 0xFF) * 0.11f)
					* alpha - 120 * (1 - alpha);
			}

			light = Blur.soft(light, w, h, creature ? 1 : 2);
			for (int y = 1; y < h - 1; y++)
			{
				for (int x = 1; x < w - 1; x++)
				{
					int i = y * w + x;
					double steep = Math.hypot(light[i + 1] - light[i - 1], light[i + w] - light[i - w]);
					edges[i] = Math.max(edges[i], (float) steep);
				}
			}
		}

		/** Puts corners just outside the picture, so the facets cover all of it. */
		private void frame()
		{
			int across = 8;
			int down = Math.max(1, Math.round(8f * h / w));
			for (int i = 0; i <= across; i++)
			{
				double x = -OUTSIDE + (w + 2.0 * OUTSIDE) * i / across;
				chosen.add(new double[] {x, -OUTSIDE});
				chosen.add(new double[] {x, h + OUTSIDE});
			}

			for (int i = 1; i < down; i++)
			{
				double y = -OUTSIDE + (h + 2.0 * OUTSIDE) * i / down;
				chosen.add(new double[] {-OUTSIDE, y});
				chosen.add(new double[] {w + OUTSIDE, y});
			}
		}

		/** Gives the place of the strongest edge near a point, the nearer the better, or -1 where there is none. */
		private int led(int x, int y, int reach)
		{
			double best = EDGE;
			int found = -1;
			for (int v = Math.max(0, y - reach); v <= Math.min(h - 1, y + reach); v++)
			{
				for (int u = Math.max(0, x - reach); u <= Math.min(w - 1, x + reach); u++)
				{
					double strength = edges[v * w + u] - Math.hypot(u - x, v - y) * 0.6;
					if (strength > best)
					{
						best = strength;
						found = v * w + u;
					}
				}
			}

			return found;
		}

		private void put(double x, double y, double gap)
		{
			for (double[] other : chosen)
			{
				if (Math.hypot(other[0] - x, other[1] - y) < gap)
					return;
			}

			chosen.add(new double[] {x, y});
		}
	}

	private static BufferedImage sized(BufferedImage picture, int width, int height)
	{
		if (picture.getWidth() == width && picture.getHeight() == height
			&& picture.getType() == BufferedImage.TYPE_INT_ARGB)
			return picture;

		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(picture, 0, 0, width, height, null);
		g.dispose();
		return out;
	}

	private static int[] pixels(BufferedImage image)
	{
		DataBufferInt data = (DataBufferInt) image.getRaster()
			.getDataBuffer();
		return data.getData();
	}
}
