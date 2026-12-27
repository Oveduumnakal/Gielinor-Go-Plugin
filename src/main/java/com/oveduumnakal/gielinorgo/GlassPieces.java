/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;

/**
 * How a scene is cut into pieces of stained glass: the number of the piece at every pixel. The pieces follow the
 * shapes in the scene, which takes a while to work out, so {@code scripts/stained-glass/cut.sh} does it once and they
 * are bundled at the size of the scene; {@link #grown} draws their outlines smoothly at the size shown. Holds no
 * RuneLite types.
 */
final class GlassPieces
{
	/** The bundled file's name, in the biome's folder. */
	static final String FILE = "glass.png";

	/** How far outlines are rounded where the scene is sharp and where it is not, in pixels of the scene. */
	private static final double SHARP = 0.95;
	private static final double SOFT = 2.1;

	/** How far round a pixel pieces have a say in whose it is, for the softest outline. */
	private static final int REACH = 5;

	final int width;
	final int height;

	/** The number of the piece at every pixel, row by row, from 0. */
	final int[] at;

	/** How many pieces there are. */
	final int count;

	/** How sharp the scene is at every pixel, from 0 to 1, or null for pieces that are drawn at their size. */
	private final float[] sharp;

	/**
	 * @param width how wide
	 * @param height how high
	 * @param at the number of the piece at every pixel
	 * @param sharp how sharp the scene is there, or null
	 */
	GlassPieces(int width, int height, int[] at, float[] sharp)
	{
		this.width = width;
		this.height = height;
		this.at = at;
		this.sharp = sharp;
		count = Arrays.stream(at)
			.max()
			.orElse(-1) + 1;
	}

	/**
	 * Reads the pieces of a bundled scene. This reads a file, so it is not for the game thread.
	 *
	 * @param biome the scene's folder name
	 * @return its pieces
	 * @throws IOException when the file is missing or cannot be read
	 */
	static GlassPieces load(String biome) throws IOException
	{
		try (InputStream in = GlassPieces.class.getResourceAsStream("biomes/" + biome + "/" + FILE))
		{
			BufferedImage packed = in == null ? null : ImageIO.read(in);
			if (packed == null)
				throw new IOException("No glass for " + biome);

			return unpacked(packed);
		}
	}

	/** Reads pieces out of a picture: a piece's number in red and green, how sharp the scene is there in blue. */
	static GlassPieces unpacked(BufferedImage packed)
	{
		int width = packed.getWidth();
		int height = packed.getHeight();
		int[] at = packed.getRGB(0, 0, width, height, null, 0, width);
		float[] sharp = new float[at.length];
		for (int i = 0; i < at.length; i++)
		{
			sharp[i] = (at[i] & 0xFF) / 255f;
			at[i] = at[i] >> 8 & 0xFFFF;
		}

		return new GlassPieces(width, height, at, sharp);
	}

	/** @return the picture {@link #unpacked} reads */
	BufferedImage packed()
	{
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < at.length; i++)
			out.setRGB(i % width, i / width, at[i] << 8 | Math.round(sharp[i] * 255));

		return out;
	}

	/**
	 * Draws the pieces at another size with rounded outlines: a pixel belongs to the piece that has most of what lies
	 * round it.
	 *
	 * @param toWidth how wide
	 * @param toHeight how high
	 * @return the same pieces at that size
	 */
	GlassPieces grown(int toWidth, int toHeight)
	{
		boolean[] inside = inside();
		int[] out = new int[toWidth * toHeight];
		int[] near = new int[(2 * REACH + 1) * (2 * REACH + 1)];
		double[] share = new double[near.length];
		for (int row = 0; row < toHeight; row++)
		{
			double y = (row + 0.5) * height / toHeight - 0.5;
			for (int column = 0; column < toWidth; column++)
			{
				double x = (column + 0.5) * width / toWidth - 0.5;
				int i = within((int) Math.round(y), height) * width + within((int) Math.round(x), width);
				out[row * toWidth + column] = inside[i] ? at[i] : most(x, y, i, near, share);
			}
		}

		return new GlassPieces(toWidth, toHeight, out, null);
	}

	/** Finds the piece that has most of what lies round a place, near things counting more. */
	private int most(double x, double y, int i, int[] near, double[] share)
	{
		double soft = SOFT - (SOFT - SHARP) * sharp[i];
		int reach = (int) Math.ceil(soft * 2);
		int left = (int) Math.round(x);
		int top = (int) Math.round(y);
		int found = 0;
		for (int dy = -reach; dy <= reach; dy++)
		{
			int row = within(top + dy, height) * width;
			for (int dx = -reach; dx <= reach; dx++)
			{
				int piece = at[row + within(left + dx, width)];
				double across = left + dx - x;
				double down = top + dy - y;
				int k = 0;
				while (k < found && near[k] != piece)
					k++;

				if (k == found)
				{
					near[found] = piece;
					share[found++] = 0;
				}

				share[k] += Math.exp(-(across * across + down * down) / (2 * soft * soft));
			}
		}

		int best = 0;
		for (int k = 1; k < found; k++)
		{
			if (share[k] > share[best])
				best = k;
		}

		return near[best];
	}

	/** Tells which pixels are so far inside a piece that no other piece has a say. */
	private boolean[] inside()
	{
		boolean[] across = new boolean[at.length];
		boolean[] both = new boolean[at.length];
		for (int i = 0; i < at.length; i++)
			across[i] = alone(i, i % width, width, 1);

		for (int i = 0; i < at.length; i++)
		{
			boolean all = alone(i, i / width, height, width);
			for (int d = -REACH; all && d <= REACH; d++)
				all = across[within(i / width + d, height) * width + i % width];

			both[i] = all;
		}

		return both;
	}

	private boolean alone(int i, int place, int length, int step)
	{
		for (int d = -REACH; d <= REACH; d++)
		{
			if (at[i + (within(place + d, length) - place) * step] != at[i])
				return false;
		}

		return true;
	}

	private static int within(int v, int length)
	{
		return Math.max(0, Math.min(length - 1, v));
	}

	/**
	 * Numbers the patches of pixels that touch and have the same value.
	 *
	 * @param values a value for each pixel, row by row
	 * @param width how wide the picture is
	 * @return the number of each pixel's patch, from 0
	 */
	static int[] patches(int[] values, int width)
	{
		int[] out = new int[values.length];
		Arrays.fill(out, -1);
		int[] open = new int[values.length];
		int count = 0;
		for (int i = 0; i < values.length; i++)
		{
			if (out[i] >= 0)
				continue;

			int left = 0;
			open[left++] = i;
			out[i] = count;
			while (left > 0)
			{
				int here = open[--left];
				int x = here % width;
				left = join(values, out, open, left, here, x > 0 ? here - 1 : here);
				left = join(values, out, open, left, here, x < width - 1 ? here + 1 : here);
				left = join(values, out, open, left, here, here >= width ? here - width : here);
				left = join(values, out, open, left, here, here + width < values.length ? here + width : here);
			}

			count++;
		}

		return out;
	}

	private static int join(int[] values, int[] out, int[] open, int left, int here, int next)
	{
		if (out[next] >= 0 || values[next] != values[here])
			return left;

		out[next] = out[here];
		open[left] = next;
		return left + 1;
	}
}
