/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.List;

/**
 * A creature as cut crystal, at one size. Every facet of its {@link CrystalCut} is polished flat and has one colour of
 * its own, lit by the way it faces; its edges are that colour, a little lighter. As the light moves, facets flash one
 * after another. Clear facets lie over the others, and what is behind them shows through. Which facet each spot shows
 * is worked out once for a pose, so moving only the light is quick. Its pictures are framed like
 * {@link PortraitPainter}'s of the same poses. One thread at a time may use it. Holds no RuneLite types.
 */
final class CrystalCreature
{
	/** How long the light takes to come round, in milliseconds. */
	static final long LIGHT_MS = 8000;

	/** Below this size in pixels every pixel is made of more samples, as thin parts would look ragged. */
	private static final int FINE_BELOW = 320;

	/** The height in pixels of the creature for which all other sizes are given. */
	private static final double UNITS = 235;

	/** The smallest facet, in square pixels at that height. */
	private static final double LEAST_FACET = 8;

	/** How many shades a facet has from its darker to its lighter end, and how far either end is from its own. */
	private static final int SHADES = 16;
	private static final double SLOPE = 0.12;

	/** How fast a facet gets lighter across, for each pixel. */
	private static final double SLOPING = 0.011;

	/** How strongly the edges show. */
	private static final double EDGE = 0.5;

	/** How far the soft shadow round the creature reaches, in pixels, and how dark it is. */
	private static final double HALO = 3;
	private static final double HALO_DARK = 0.75;
	private static final double HALO_MOST = 0.55;

	/** Where the steady light comes from, and where the light inside the crystal comes back from. */
	private static final double[] LIGHT = {-0.45, 0.6, 0.66};
	private static final double[] INSIDE = {0.62, -0.45, 0.64};

	/** How much more solid than on the model a clear facet is, and how much its edges and a flash of light add. */
	private static final double CLEAR = 0.08;
	private static final double CLEAR_EDGE = 0.32;
	private static final double CLEAR_FLASH = 0.45;

	/** How solid a clear facet is on the model from which on it gets all of that; a fainter one gets less. */
	private static final double CLEAR_FULL = 0.22;

	private static final int OUTSIDE = -1;

	private final int side;
	private final int samples;
	private final int wide;
	private final boolean grey;
	private final double unit;
	private final List<PortraitPainter.Mesh> poses;
	private final List<double[][]> framed;
	private final CrystalCut cut;

	/** For each sample the shade it shows: its facet's place in {@link #shades} and which of its shades, or outside. */
	private final int[] cells;
	private final int[] facets;
	private final float[] depth;

	/** The same for the clear facets in front of those, or null for a creature without any. */
	private final int[] veilCells;
	private final int[] veilFacets;
	private final float[] veilDepth;
	private final int[] shades;
	private final int[] solid;
	private final double[][] facing;
	private final double[][] middle;

	/** What the creature and its soft shadow reach of the picture in any pose, in pixels: left, top, right, bottom. */
	private final int[] reach;
	private float[] halo;
	private int posed = -1;

	/**
	 * Cuts a creature.
	 *
	 * @param shapes the creature in each pose, all of one model
	 * @param side how wide and high its picture is
	 * @param grey whether it is clear crystal without its colours, for a creature that fainted
	 */
	CrystalCreature(List<PortraitPainter.Mesh> shapes, int side, boolean grey)
	{
		this.side = side;
		this.grey = grey;
		samples = samples(side);
		wide = side * samples;
		poses = PortraitPainter.raiseShadow(shapes);
		framed = PortraitPainter.framed(poses, wide);
		unit = Math.max(0.75, Math.min(2.2, tall() / samples / UNITS)) * samples;
		cut = new CrystalCut(poses.get(0), framed.get(0), LEAST_FACET * unit * samples);
		cells = new int[wide * wide];
		facets = new int[wide * wide];
		depth = new float[wide * wide];
		shades = new int[cut.count * SHADES * 2];
		solid = new int[cut.count * 2];
		boolean clear = clear();
		veilCells = clear ? new int[wide * wide] : null;
		veilFacets = clear ? new int[wide * wide] : null;
		veilDepth = clear ? new float[wide * wide] : null;
		facing = new double[cut.count][3];
		middle = new double[cut.count][2];
		reach = reach();
	}

	private boolean clear()
	{
		boolean clear = false;
		for (int k = 0; k < cut.count; k++)
			clear |= cut.clear(k);

		return clear;
	}

	private int[] reach()
	{
		double[] reach = {side, side, 0, 0};
		double spare = 2 * soft() + 1;
		for (double[][] at : framed)
		{
			for (int i = 0; i < at[0].length; i++)
			{
				reach[0] = Math.min(reach[0], at[0][i] / samples - spare);
				reach[1] = Math.min(reach[1], at[1][i] / samples - spare);
				reach[2] = Math.max(reach[2], at[0][i] / samples + spare);
				reach[3] = Math.max(reach[3], at[1][i] / samples + spare);
			}
		}

		return new int[] {(int) Math.max(0, reach[0]), (int) Math.max(0, reach[1]),
			(int) Math.min(side, Math.ceil(reach[2])), (int) Math.min(side, Math.ceil(reach[3]))};
	}

	/** @return how far each of the two blurs of the soft shadow goes, in pixels */
	private int soft()
	{
		return (int) Math.max(1, Math.round(HALO * unit / samples));
	}

	/**
	 * @param side how wide and high a picture is
	 * @return how many samples a pixel has along each side
	 */
	private static int samples(int side)
	{
		return side < FINE_BELOW ? 3 : 2;
	}

	/**
	 * @param side how wide and high a picture is
	 * @param shape the creature
	 * @return how many such pictures' room a creature takes: the two it is shown in, and what is known of its samples
	 */
	static int pictures(int side, PortraitPainter.Mesh shape)
	{
		return 3 + (CrystalCut.mayBeClear(shape) ? 6 : 3) * samples(side) * samples(side);
	}

	/** @return how high the first pose is, in samples */
	private double tall()
	{
		double top = Double.MAX_VALUE;
		double low = -Double.MAX_VALUE;
		for (double y : framed.get(0)[1])
		{
			top = Math.min(top, y);
			low = Math.max(low, y);
		}

		return low - top;
	}

	/**
	 * Shows the creature.
	 *
	 * @param pose which pose it is in
	 * @param lightMs the time in milliseconds, for where the light is
	 * @param into the picture to write, one from an earlier call, or null for a new one
	 * @return the picture
	 */
	BufferedImage show(int pose, long lightMs, BufferedImage into)
	{
		if (posed != pose)
			pose(pose);

		light(Math.floorMod(lightMs, LIGHT_MS) / (double) LIGHT_MS);
		boolean fits = into != null && into.getWidth() == side;
		BufferedImage out = fits ? into : new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		DataBufferInt buffer = (DataBufferInt) out.getRaster()
			.getDataBuffer();
		int[] pixels = buffer.getData();
		for (int y = reach[1]; y < reach[3]; y++)
		{
			for (int x = reach[0]; x < reach[2]; x++)
				pixels[y * side + x] = halo[y * side + x] <= 0 ? 0 : pixel(x, y);
		}

		return out;
	}

	/** Mixes the samples of one pixel, and lays the soft shadow under what they leave open. */
	private int pixel(int x, int y)
	{
		int red = 0;
		int green = 0;
		int blue = 0;
		int covered = 0;
		for (int sy = 0; sy < samples; sy++)
		{
			int row = (y * samples + sy) * wide + x * samples;
			for (int i = row; i < row + samples; i++)
			{
				int left = 255;
				int veil = veilCells == null ? OUTSIDE : veilCells[i];
				if (veil != OUTSIDE)
				{
					int alpha = solid[veil / SHADES];
					int rgb = shades[veil];
					red += (rgb >> 16 & 0xFF) * alpha;
					green += (rgb >> 8 & 0xFF) * alpha;
					blue += (rgb & 0xFF) * alpha;
					covered += alpha;
					left -= alpha;
				}

				int cell = cells[i];
				if (cell == OUTSIDE)
					continue;

				int alpha = solid[cell / SHADES] * left / 255;
				int rgb = shades[cell];
				red += (rgb >> 16 & 0xFF) * alpha;
				green += (rgb >> 8 & 0xFF) * alpha;
				blue += (rgb & 0xFF) * alpha;
				covered += alpha;
			}
		}

		double own = covered / (255.0 * samples * samples);
		double all = own + halo[y * side + x] * (1 - own);
		if (covered == 0)
			return (int) (all * 255 + 0.5) << 24;

		double share = own / all / covered;
		return (int) (all * 255 + 0.5) << 24 | (int) (red * share + 0.5) << 16 | (int) (green * share + 0.5) << 8
			| (int) (blue * share + 0.5);
	}

	/** Works out what each facet looks like in the light of now. */
	private void light(double turn)
	{
		double around = 2 * Math.PI * turn;
		double[] beam = {0.45 * Math.cos(around), 0.35 + 0.35 * Math.sin(around), 0.8};
		double length = CrystalCut.length(beam);
		for (int k = 0; k < cut.count; k++)
		{
			double[] n = facing[k];
			double own = cut.own[k];
			double lit = Math.max(0, dot(n, LIGHT));
			double flash = Math.pow(Math.max(0, dot(n, beam) / length), 26);
			double within = Math.pow(Math.max(0, dot(n, INSIDE)), 5);
			double place = (middle[k][0] * 0.8 + middle[k][1] * 0.6) / 310;
			double glow = Math.pow(0.5 + 0.5 * Math.cos(2 * Math.PI * (place - turn + (own - 0.5) * 0.24)), 3.2)
				* Math.max(0, 0.55 + 0.45 * Math.cos(2 * Math.PI * (place * 1.4 + turn + own * 0.5))) * 0.85;
			double light = cut.lab[k * 3] * 0.60 + 0.12 + (lit - 0.38) * 0.50 + within * 0.26 + flash * 0.55
				+ (own - 0.5) * 0.20 + glow * 0.14;
			double rich = grey ? 0 : (1.75 + 0.7 * within) * (1 - flash * 0.7);
			double red = cut.lab[k * 3 + 1] * rich;
			double yellow = cut.lab[k * 3 + 2] * rich - (grey ? 0 : 0.018 * (1 - lit));
			double edge = EDGE * (0.10 + 0.10 * lit + 0.25 * flash);
			boolean clear = cut.clear(k);
			double much = Math.min(1, cut.solid[k] / CLEAR_FULL);
			double alpha = clear ? cut.solid[k] + much * much * (CLEAR + CLEAR_FLASH * flash)
				: 0.86 + 0.14 * flash + 0.1 * lit;
			solid[k * 2] = (int) (255 * Math.min(1, alpha));
			solid[k * 2 + 1] = (int) (255 * Math.min(1, clear ? alpha + much * much * CLEAR_EDGE : alpha));
			for (int s = 0; s < SHADES; s++)
			{
				double l = light + SLOPE * (2.0 * s / (SHADES - 1) - 1);
				shades[(k * 2) * SHADES + s] = shade(l, red, yellow);
				shades[(k * 2 + 1) * SHADES + s] = shade(l + edge, red, yellow);
			}
		}
	}

	private static int shade(double light, double red, double yellow)
	{
		return Oklab.rgb((float) Math.max(0, Math.min(0.99, light)), (float) red, (float) yellow);
	}

	private static double dot(double[] a, double[] b)
	{
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	/** Works out which facet each sample shows in a pose, and how each facet faces. */
	private void pose(int pose)
	{
		PortraitPainter.Mesh mesh = poses.get(pose);
		double[][] at = framed.get(pose);
		Arrays.fill(facets, OUTSIDE);
		Arrays.fill(depth, Float.NEGATIVE_INFINITY);
		if (veilFacets != null)
		{
			Arrays.fill(veilFacets, OUTSIDE);
			Arrays.fill(veilDepth, Float.NEGATIVE_INFINITY);
		}

		double[] sizes = new double[cut.count];
		for (int k = 0; k < cut.count; k++)
		{
			Arrays.fill(facing[k], 0);
			Arrays.fill(middle[k], 0);
		}

		for (int t = 0; t < cut.facet.length; t++)
		{
			int k = cut.facet[t];
			if (k == CrystalCut.NONE)
				continue;

			double[] n = CrystalCut.facing(mesh, at, t);
			double size = CrystalCut.length(n) + 1e-6;
			sizes[k] += size;
			for (int c = 0; c < 3; c++)
			{
				facing[k][c] += n[2] < 0 ? -n[c] : n[c];
				middle[k][0] += at[0][mesh.corners[c][t]] * size / 3;
				middle[k][1] += at[1][mesh.corners[c][t]] * size / 3;
			}

			if (!cut.clear(k))
				fill(mesh, at, t, facets, depth);
		}

		for (int t = 0; veilFacets != null && t < cut.facet.length; t++)
		{
			if (cut.facet[t] != CrystalCut.NONE && cut.clear(cut.facet[t]))
				fill(mesh, at, t, veilFacets, veilDepth);
		}

		for (int k = 0; k < cut.count; k++)
		{
			double length = Math.max(1e-9, CrystalCut.length(facing[k]));
			for (int c = 0; c < 3; c++)
				facing[k][c] /= length;

			middle[k][0] /= sizes[k] * unit;
			middle[k][1] /= sizes[k] * unit;
		}

		shadeCells();
		posed = pose;
	}

	/** Gives the samples of one triangle that nothing nearer covers to its facet, on one of the two layers. */
	private void fill(PortraitPainter.Mesh mesh, double[][] at, int triangle, int[] shown, float[] nearest)
	{
		int a = mesh.corners[0][triangle];
		int b = mesh.corners[1][triangle];
		int c = mesh.corners[2][triangle];
		double ax = at[0][a];
		double ay = at[1][a];
		double abx = at[0][b] - ax;
		double aby = at[1][b] - ay;
		double acx = at[0][c] - ax;
		double acy = at[1][c] - ay;
		double area = abx * acy - aby * acx;
		if (area == 0)
			return;

		int left = (int) Math.max(0, Math.floor(ax + Math.min(0, Math.min(abx, acx))));
		int right = (int) Math.min(wide - 1, Math.ceil(ax + Math.max(0, Math.max(abx, acx))));
		int top = (int) Math.max(0, Math.floor(ay + Math.min(0, Math.min(aby, acy))));
		int bottom = (int) Math.min(wide - 1, Math.ceil(ay + Math.max(0, Math.max(aby, acy))));
		double near = at[2][a];
		double toB = at[2][b] - near;
		double toC = at[2][c] - near;
		double stepB = acy / area;
		double stepC = -aby / area;
		double across = left + 0.5 - ax;
		for (int y = top; y <= bottom; y++)
		{
			double down = y + 0.5 - ay;
			double ofB = (across * acy - down * acx) / area;
			double ofC = (down * abx - across * aby) / area;
			int row = y * wide;
			for (int i = row + left; i <= row + right; i++, ofB += stepB, ofC += stepC)
			{
				if (ofB < 0 || ofC < 0 || ofB + ofC > 1)
					continue;

				float nearness = (float) (near + ofB * toB + ofC * toC);
				if (nearness <= depth[i] || nearness <= nearest[i])
					continue;

				nearest[i] = nearness;
				shown[i] = cut.facet[triangle];
			}
		}
	}

	/** Picks the shade of each sample from where it lies on its facet, and makes the soft shadow for this pose. */
	private void shadeCells()
	{
		float[] cover = new float[side * side];
		float part = 1f / (samples * samples);
		for (int y = reach[1] * samples; y < reach[3] * samples; y++)
		{
			for (int x = reach[0] * samples; x < reach[2] * samples; x++)
			{
				int i = y * wide + x;
				float open = 1;
				if (veilCells != null)
				{
					veilCells[i] = cell(veilFacets, x, y);
					open = veilCells[i] == OUTSIDE ? 1 : 1 - cut.solid[veilFacets[i]];
				}

				cells[i] = cell(facets, x, y);
				cover[y / samples * side + x / samples] += part * (cells[i] == OUTSIDE ? 1 - open : 1);
			}
		}

		halo = Blur.soft(Blur.soft(cover, side, side, soft()), side, side, soft());
		for (int i = 0; i < halo.length; i++)
			halo[i] = halo[i] < 1e-3f ? 0 : (float) Math.min(HALO_MOST, halo[i] * HALO_DARK);
	}

	/** Gives the shade of one sample from the facet it is on, or outside. */
	private int cell(int[] facets, int x, int y)
	{
		int k = facets[y * wide + x];
		if (k == OUTSIDE)
			return OUTSIDE;

		double across = (x / unit - middle[k][0]) * 0.6 - (y / unit - middle[k][1]) * 0.8;
		double slope = across * (cut.own[k] > 0.5 ? SLOPING : -SLOPING) / SLOPE;
		int shade = (int) Math.round((Math.max(-1, Math.min(1, slope)) + 1) / 2 * (SHADES - 1));
		return (k * 2 + (edge(facets, x, y) ? 1 : 0)) * SHADES + shade;
	}

	/** Tells whether a sample lies next to another facet, or on the rim of the creature. */
	private boolean edge(int[] facets, int x, int y)
	{
		int i = y * wide + x;
		int facet = facets[i];
		return x == 0 || y == 0 || x == wide - 1 || y == wide - 1 || facets[i - 1] != facet || facets[i + 1] != facet
			|| facets[i - wide] != facet || facets[i + wide] != facet;
	}
}
