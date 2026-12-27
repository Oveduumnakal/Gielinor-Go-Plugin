/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;

/**
 * A scene as a stained glass window, for Glass silver's Summary. {@link GlassPaint} makes the window once; the lead
 * and the pieces then stay where they are while the light behind them changes. What moves in the scene lights whole
 * pieces, and slow sunlight crosses the window: every piece is tilted a little differently, so they light up one by
 * one and their edges glint. Like the rest of the theme's glass it can be seen through a little, least where the sun
 * is on it and hardly at all on the lead. Holds no RuneLite types.
 */
final class StainedGlass
{
	/** How long sunlight takes to cross once and start again, in milliseconds. */
	static final long SUN_MS = 8_000;

	/** Below this width the window is painted twice as large and brought down, so thin lead stays smooth. */
	private static final int FINE_BELOW = 640;

	/** How strong the sunlight is. */
	private static final double SUN = 0.85;

	/** How solid the glass is, how much more the sunlight makes it, and how solid the lead is. */
	private static final float SOLID = 0.78f;
	private static final float SOLID_IN_SUN = 0.18f;
	private static final float SOLID_LEAD = 0.95f;

	/** Changes in the scene below the first are shown by whole pieces, above the second as they are. */
	private static final double SMALL = 0.06;
	private static final double LARGE = 0.20;

	private final int width;
	private final int height;
	private final double unit;

	/** The scene without what moves, also in Oklab, and the pieces at its size. */
	private final int[] scene;
	private final float[] still;
	private final GlassPieces cut;
	private final int[] sizes;

	/** The window, for each pixel: its colour in Oklab, how much is glass, how it glints, and its piece. */
	private final float[] window;
	private final float[] glass;
	private final float[] glint;
	private final short[] piece;
	private final float[] middleX;
	private final float[] middleY;

	private final float[] change;
	private final float[] pieceChange;
	private final float[] sun;

	/** For each column of the window, where in the scene it looks and how far on toward the next pixel. */
	private final int[] left;
	private final float[] onward;

	/**
	 * Makes the window of a scene.
	 *
	 * @param scene the scene without what moves in it, at the size of the pieces
	 * @param cut its pieces
	 * @param width how wide the window is shown
	 * @param height how high it is shown
	 */
	StainedGlass(BufferedImage scene, GlassPieces cut, int width, int height)
	{
		this.cut = cut;
		this.width = width;
		this.height = height;
		unit = width / GlassPaint.UNITS;
		this.scene = pixels(scene);
		still = lab(this.scene);
		change = new float[still.length];
		pieceChange = new float[cut.count * 3];
		sun = new float[cut.count];
		sizes = new int[cut.count];
		for (int k : cut.at)
			sizes[k]++;

		left = new int[width];
		onward = new float[width];
		for (int x = 0; x < width; x++)
		{
			float at = place(x, width, cut.width);
			left[x] = (int) at;
			onward[x] = at - left[x];
		}

		int fine = width < FINE_BELOW ? 2 : 1;
		GlassPieces large = cut.grown(width * fine, height * fine);
		GlassPaint paint = new GlassPaint(pixels(sized(scene, large.width, large.height)), large);
		window = new float[width * height * 3];
		glass = new float[width * height];
		glint = new float[width * height];
		piece = new short[width * height];
		float[] gap = new float[width * height];
		for (int i = 0; i < piece.length; i++)
			bringDown(paint, large, fine, i, gap);

		glints(gap);
		middleX = new float[cut.count];
		middleY = new float[cut.count];
		middles();
	}

	/**
	 * Makes the window of a bundled scene. This reads files, so it is not for the game thread.
	 *
	 * @param biome the scene's folder name
	 * @param width how wide the window is shown
	 * @param height how high it is shown
	 * @return the window
	 * @throws IOException when the scene or its pieces cannot be read
	 */
	static StainedGlass load(String biome, int width, int height) throws IOException
	{
		GlassPieces cut = GlassPieces.load(biome);
		try (InputStream in = StainedGlass.class.getResourceAsStream("biomes/" + biome + "/reference.jpg"))
		{
			BufferedImage scene = in == null ? null : ImageIO.read(in);
			if (scene == null || scene.getWidth() != cut.width || scene.getHeight() != cut.height)
				throw new IOException("The glass does not fit " + biome);

			return new StainedGlass(scene, cut, width, height);
		}
	}

	/** Takes one pixel over from the painted window, which may be larger. */
	private void bringDown(GlassPaint paint, GlassPieces large, int fine, int i, float[] gap)
	{
		int from = (i / width * large.width + i % width) * fine;
		int parts = fine * fine;
		int r = parts / 2;
		int g = r;
		int b = r;
		double lead = 0;
		for (int k = 0; k < parts; k++)
		{
			int j = from + k / fine * large.width + k % fine;
			r += paint.pixels[j] >> 16 & 0xFF;
			g += paint.pixels[j] >> 8 & 0xFF;
			b += paint.pixels[j] & 0xFF;
			lead += Math.max(0, Math.min(1, 0.5 - paint.gap[j]));
			gap[i] += (float) (Math.min(paint.gap[j] / fine, 6 * unit) / parts / unit);
		}

		Oklab.of(r / parts << 16 | g / parts << 8 | b / parts, window, i * 3);
		glass[i] = (float) (1 - lead / parts);
		piece[i] = (short) large.at[from];
	}

	/** Finds the edges that face the sun: a thin line just inside the lead. */
	private void glints(float[] gap)
	{
		float[] soft = Blur.soft(gap, width, height, 1);
		for (int y = 1; y < height - 1; y++)
		{
			for (int x = 1; x < width - 1; x++)
			{
				int i = y * width + x;
				double dx = soft[i + 1] - soft[i - 1];
				double dy = soft[i + width] - soft[i - width];
				double facing = -0.7 * (dx + dy) / (Math.hypot(dx, dy) + 1e-3);
				if (facing > 0)
					glint[i] = (float) (0.2 * facing * Math.exp(-Math.pow((gap[i] - 1.1) / 0.9, 2)));
			}
		}
	}

	private void middles()
	{
		int[] count = new int[cut.count];
		for (int i = 0; i < piece.length; i++)
		{
			count[piece[i]]++;
			middleX[piece[i]] += i % width / unit;
			middleY[piece[i]] += i / width / unit;
		}

		for (int k = 0; k < count.length; k++)
		{
			middleX[k] /= Math.max(1, count[k]);
			middleY[k] /= Math.max(1, count[k]);
		}
	}

	/** @return how many pieces it has */
	int pieces()
	{
		return cut.count;
	}

	/**
	 * Shows the scene as it is now through the window.
	 *
	 * @param scene the scene, at the size it was given in at first
	 * @param nowMs the time in milliseconds, for where the sunlight is
	 * @param into the picture to write, one from an earlier call, or null for a new one
	 * @return the window, which can be seen through a little
	 */
	BufferedImage show(BufferedImage scene, long nowMs, BufferedImage into)
	{
		BufferedImage out = into != null ? into : new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		changes(scene);
		shine(Math.floorMod(nowMs, SUN_MS) / (double) SUN_MS);
		int[] pixels = pixels(out);
		float[] c = new float[3];
		float size = (float) unit;
		for (int y = 0; y < height; y++)
		{
			float down = place(y, height, cut.height);
			for (int x = 0; x < width; x++)
			{
				int i = y * width + x;
				int k = piece[i];
				float open = glass[i];
				behind(((int) down * cut.width + left[x]) * 3, onward[x], down - (int) down, k, c);
				float b = sun[k];
				float light = window[i * 3] + open * c[0];
				float more = 1 + open * 0.38f * b;
				float slope = 1 + ((x / size - middleX[k]) * 0.8f + (y / size - middleY[k]) * 0.6f) * 0.012f;
				light += open * ((0.185f * slope * (0.55f + 0.9f * light) + glint[i]) * b - 0.021f)
					+ (1 - open) * 0.1f * b;
				float red = (window[i * 3 + 1] + open * c[1]) * more + open * 0.004f * b;
				float yellow = (window[i * 3 + 2] + open * c[2]) * more + open * 0.01f * b;
				float solid = open * Math.min(1, SOLID + SOLID_IN_SUN * b) + (1 - open) * SOLID_LEAD;
				int rgb = Oklab.rgb(Math.max(0, Math.min(0.99f, light)), red, yellow) & 0xFFFFFF;
				pixels[i] = Math.round(solid * 255) << 24 | rgb;
			}
		}

		return out;
	}

	/** Finds how the scene differs from the one that stands still, at each pixel and for each piece. */
	private void changes(BufferedImage current)
	{
		Arrays.fill(pieceChange, 0);
		int[] now = pixels(current);
		for (int i = 0; i < now.length; i++)
		{
			if (now[i] == scene[i])
			{
				Arrays.fill(change, i * 3, i * 3 + 3, 0);
				continue;
			}

			Oklab.of(now[i], change, i * 3);
			for (int k = 0; k < 3; k++)
			{
				change[i * 3 + k] -= still[i * 3 + k];
				pieceChange[cut.at[i] * 3 + k] += change[i * 3 + k];
			}
		}

		for (int k = 0; k < pieceChange.length; k++)
			pieceChange[k] /= Math.max(1, sizes[k / 3]);
	}

	/** Works out how much sunlight each piece catches. */
	private void shine(double t)
	{
		for (int k = 0; k < sun.length; k++)
		{
			double u = (middleX[k] * 0.8 + middleY[k] * 0.6) / 310;
			double v = (middleY[k] * 0.86 - middleX[k] * 0.5) / 215;
			double shaft = Math.pow(0.5 + 0.5 * wave(u - t + (GlassNoise.of(k, 41) - 0.5) * 0.24), 3.2);
			double leaves = v + t + (GlassNoise.of(k, 43) - 0.5) * 0.5 + 0.3 * Math.sin(2 * Math.PI * (u * 0.7 + t));
			sun[k] = (float) (SUN * shaft * (0.55 + 0.45 * wave(leaves)));
		}
	}

	private static double wave(double turns)
	{
		return Math.cos(2 * Math.PI * turns);
	}

	/**
	 * Gives how the light behind one pixel has changed: small changes by the piece, large ones as they are.
	 *
	 * @param above where the changes of the pixel up and left of it are
	 * @param fx how far on it is toward the next pixel across
	 * @param fy how far on it is toward the next pixel down
	 * @param k its piece
	 * @param out where the change goes
	 */
	private void behind(int above, float fx, float fy, int k, float[] out)
	{
		int below = above + cut.width * 3;
		float size = 0;
		for (int j = 0; j < 3; j++)
		{
			out[j] = (change[above + j] * (1 - fx) + change[above + 3 + j] * fx) * (1 - fy)
				+ (change[below + j] * (1 - fx) + change[below + 3 + j] * fx) * fy;
			size += (j == 0 ? 1 : 2) * out[j] * out[j];
		}

		float own = 0;
		if (size > SMALL * SMALL)
		{
			float in = (float) Math.min(1, (Math.sqrt(size) - SMALL) / (LARGE - SMALL));
			own = in * in * (3 - 2 * in);
		}

		float most = 0.22f + 0.4f * own;
		for (int j = 0; j < 3; j++)
		{
			float sum = pieceChange[k * 3 + j] * 1.25f * (1 - own) + out[j] * (0.45f + 0.55f * own);
			float limit = j == 0 ? most : 0.12f;
			out[j] = Math.max(-limit, Math.min(limit, j == 0 ? sum : sum * 1.4f));
		}
	}

	/** Tells where in a scene a row or column of the window looks, short of the last pixel. */
	private static float place(int v, int shown, int length)
	{
		return Math.max(0, Math.min(length - 1.001f, (v + 0.5f) * length / shown - 0.5f));
	}

	private static float[] lab(int[] from)
	{
		float[] out = new float[from.length * 3];
		for (int i = 0; i < from.length; i++)
			Oklab.of(from[i], out, i * 3);

		return out;
	}

	private static BufferedImage sized(BufferedImage scene, int width, int height)
	{
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.drawImage(scene, 0, 0, width, height, null);
		g.dispose();
		return out;
	}

	/** Gives a picture's own pixels where it keeps them as numbers, or else a copy. */
	private static int[] pixels(BufferedImage picture)
	{
		if (picture.getType() == BufferedImage.TYPE_INT_RGB || picture.getType() == BufferedImage.TYPE_INT_ARGB)
		{
			DataBufferInt data = (DataBufferInt) picture.getRaster().getDataBuffer();
			return data.getData();
		}

		return picture.getRGB(0, 0, picture.getWidth(), picture.getHeight(), null, 0, picture.getWidth());
	}
}
