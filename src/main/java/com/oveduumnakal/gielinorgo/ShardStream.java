/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * The shards a creature breaks into as it goes into the jar in a Tessellation look, in place of shrinking. Each
 * triangle of the creature, as it stood posed when its second act began, comes away on its own: the ones nearest the
 * jar set off first, each flies on an arc into the jar's mouth, glowing in its own colour, shrinking, and fading as it
 * goes in. Positions are in local units, with x east, y north and height larger downward, as the game counts them.
 * Holds no RuneLite types, so where every shard is can be tested.
 */
final class ShardStream
{
	/** Share of the stream over which the shards set off, nearest the jar first; each flies for the rest. */
	static final double SET_OFF = 0.6;

	/** How big a shard is when it reaches the jar's mouth, against its own size. */
	static final double SMALLEST = 0.25;

	/** How high the farthest shard arcs on its way, as a share of the farthest distance from the jar. */
	static final double ARC = 0.35;

	/** How high the nearest shard arcs, as a share of the farthest one's arc. */
	static final double LOWEST_ARC = 0.4;

	/** Share of its flight by which a shard glows in full. */
	static final double GLOW_BY = 0.25;

	/** Share of its flight after which a shard fades into the jar. */
	static final double FADE_FROM = 0.8;

	/** Angle units in a full turn of a model, as the game counts its orientation. */
	static final int FULL_TURN = 2048;

	/** Value of a lit triangle's third corner colour that marks it as one flat colour. */
	private static final int FLAT = -1;

	/** Value of a lit triangle's third corner colour that marks it as not drawn. */
	private static final int HIDDEN = -2;

	private static final int SOLID = 255;

	/** One shard at one moment: its corners, colour and how much of it shows. */
	static final class Shard
	{
		private final double[][] corners;
		private final int rgb;
		private final double opacity;

		private Shard(double[][] corners, int rgb, double opacity)
		{
			this.corners = corners;
			this.rgb = rgb;
			this.opacity = opacity;
		}

		/** @return its three corners, each as x, y and height in local units */
		double[][] corners()
		{
			return corners;
		}

		/** @return its colour as red, green and blue */
		int rgb()
		{
			return rgb;
		}

		/** @return how much of it shows, from 0 to 1 */
		double opacity()
		{
			return opacity;
		}
	}

	private final double[][][] corners;
	private final double[][] middles;
	private final int[] colours;
	private final int[] glows;
	private final double[] opacities;
	private double[] keyedFor;
	private double[] keys;
	private double reach;

	private ShardStream(double[][][] corners, double[][] middles, int[] colours, int[] glows, double[] opacities)
	{
		this.corners = corners;
		this.middles = middles;
		this.colours = colours;
		this.glows = glows;
		this.opacities = opacities;
	}

	/**
	 * Breaks a posed, lit model into shards where it stands. A triangle that is not drawn, is fully see-through or
	 * has a corner the model does not have is left out.
	 *
	 * @param vertices the model's vertex x, y and z, as the game gives them: y is up negative, z is north
	 * @param corners for each triangle, the vertex index of its first, second and third corner
	 * @param colors for each triangle, the lit colour of its first, second and third corner in the game's packed
	 *     form; the third is -1 for a triangle of one flat colour and -2 for one that is not drawn
	 * @param transparencies for each triangle, 0 for solid up to 255 for unseen; may be null
	 * @param place where the model stands: its x, y and the height of the ground under it in local units
	 * @param orientation the way it faces, {@link #FULL_TURN} to a turn
	 * @return the shards, standing where the triangles were
	 */
	static ShardStream of(float[][] vertices, int[][] corners, int[][] colors, byte[] transparencies, double[] place,
		int orientation)
	{
		int count = Math.min(vertices[0].length, Math.min(vertices[1].length, vertices[2].length));
		int faces = Integer.MAX_VALUE;
		for (int corner = 0; corner < 3; corner++)
			faces = Math.min(faces, Math.min(corners[corner].length, colors[corner].length));

		double turn = orientation * 2 * Math.PI / FULL_TURN;
		double sin = Math.sin(turn);
		double cos = Math.cos(turn);
		List<double[][]> kept = new ArrayList<>();
		List<int[]> paints = new ArrayList<>();
		List<Double> shows = new ArrayList<>();
		for (int face = 0; face < faces; face++)
		{
			double opacity = transparencies == null || face >= transparencies.length ? 1.0
				: 1.0 - (transparencies[face] & SOLID) / (double) SOLID;
			double[][] at = new double[3][];
			for (int corner = 0; corner < 3 && at != null; corner++)
			{
				int v = corners[corner][face];
				if (v < 0 || v >= count)
				{
					at = null;
					continue;
				}

				double x = vertices[0][v];
				double north = vertices[2][v];
				at[corner] = new double[] {place[0] + x * cos + north * sin, place[1] + north * cos - x * sin,
					place[2] + vertices[1][v]};
			}

			if (at == null || colors[2][face] == HIDDEN || opacity <= 0)
				continue;

			kept.add(at);
			paints.add(paint(colors, face));
			shows.add(opacity);
		}

		int shards = kept.size();
		double[][] middles = new double[shards][];
		int[] colours = new int[shards];
		int[] glows = new int[shards];
		double[] opacities = new double[shards];
		for (int i = 0; i < shards; i++)
		{
			middles[i] = middle(kept.get(i));
			colours[i] = paints.get(i)[0];
			glows[i] = paints.get(i)[1];
			opacities[i] = shows.get(i);
		}

		return new ShardStream(kept.toArray(new double[0][][]), middles, colours, glows, opacities);
	}

	/** @return how many shards there are */
	int size()
	{
		return corners.length;
	}

	/**
	 * Tells where every shard still out of the jar is at a moment of the stream.
	 *
	 * @param progress how far the stream has got, from 0 as the shards set off to 1 once all are in
	 * @param mouth the middle of the jar's mouth: x, y and height in local units
	 * @return the shards still to be seen, in no particular order
	 */
	List<Shard> at(double progress, double[] mouth)
	{
		key(mouth);
		List<Shard> shown = new ArrayList<>(corners.length);
		for (int i = 0; i < corners.length; i++)
		{
			double flight = Math.max(0.0, Math.min(1.0, (progress - keys[i] * SET_OFF) / (1.0 - SET_OFF)));
			if (flight >= 1.0)
				continue;

			double along = Easing.IN_OUT_SINE.apply(flight);
			double[] middle = middles[i];
			double lift = Math.sin(along * Math.PI) * ARC * reach * (LOWEST_ARC + (1.0 - LOWEST_ARC) * keys[i]);
			double[] centre = {middle[0] + (mouth[0] - middle[0]) * along, middle[1] + (mouth[1] - middle[1]) * along,
				middle[2] + (mouth[2] - middle[2]) * along - lift};
			double scale = 1.0 - (1.0 - SMALLEST) * along;
			double[][] placed = new double[3][3];
			for (int corner = 0; corner < 3; corner++)
			{
				for (int axis = 0; axis < 3; axis++)
					placed[corner][axis] = centre[axis] + (corners[i][corner][axis] - middle[axis]) * scale;
			}

			double heat = Math.min(1.0, flight / GLOW_BY);
			double fade = flight > FADE_FROM ? 1.0 - (flight - FADE_FROM) / (1.0 - FADE_FROM) : 1.0;
			shown.add(new Shard(placed, mix(colours[i], glows[i], heat), opacities[i] * fade));
		}

		return shown;
	}

	/**
	 * Works out when each shard sets off, the first time the jar's mouth is known or when it has moved: nearest the
	 * mouth first.
	 */
	private void key(double[] mouth)
	{
		if (keys != null && keyedFor != null && keyedFor[0] == mouth[0] && keyedFor[1] == mouth[1]
			&& keyedFor[2] == mouth[2])
			return;

		double[] distance = new double[middles.length];
		double least = Double.MAX_VALUE;
		double most = 0;
		for (int i = 0; i < middles.length; i++)
		{
			double[] m = middles[i];
			distance[i] = Math.sqrt((m[0] - mouth[0]) * (m[0] - mouth[0]) + (m[1] - mouth[1]) * (m[1] - mouth[1])
				+ (m[2] - mouth[2]) * (m[2] - mouth[2]));
			least = Math.min(least, distance[i]);
			most = Math.max(most, distance[i]);
		}

		keys = new double[middles.length];
		for (int i = 0; i < middles.length; i++)
			keys[i] = most > least ? (distance[i] - least) / (most - least) : 0.0;

		reach = most;
		keyedFor = mouth.clone();
	}

	/**
	 * @param colors the three corner colour arrays
	 * @param face the triangle
	 * @return its colour and its full glow, each as red, green and blue: the mean of its corners
	 */
	private static int[] paint(int[][] colors, int face)
	{
		boolean flat = colors[2][face] == FLAT;
		int corners = flat ? 1 : 3;
		int[] own = new int[3];
		int[] glow = new int[3];
		for (int corner = 0; corner < corners; corner++)
		{
			int packed = colors[corner][face];
			add(own, PortraitPainter.color(packed));
			add(glow, PortraitPainter.color(ModelAssembly.glow(packed, 1.0)));
		}

		return new int[] {rgb(own, corners), rgb(glow, corners)};
	}

	private static void add(int[] sum, Color colour)
	{
		sum[0] += colour.getRed();
		sum[1] += colour.getGreen();
		sum[2] += colour.getBlue();
	}

	private static int rgb(int[] sum, int count)
	{
		return Math.round(sum[0] / (float) count) << 16 | Math.round(sum[1] / (float) count) << 8
			| Math.round(sum[2] / (float) count);
	}

	/**
	 * @param from a colour as red, green and blue
	 * @param to another
	 * @param share how far toward the second, from 0 to 1
	 * @return the mix
	 */
	static int mix(int from, int to, double share)
	{
		int mixed = 0;
		for (int shift = 16; shift >= 0; shift -= 8)
		{
			int a = from >> shift & 0xFF;
			int b = to >> shift & 0xFF;
			mixed |= (int) Math.round(a + (b - a) * share) << shift;
		}

		return mixed;
	}

	/**
	 * @param at three corners
	 * @return the middle of them
	 */
	private static double[] middle(double[][] at)
	{
		return new double[] {(at[0][0] + at[1][0] + at[2][0]) / 3, (at[0][1] + at[1][1] + at[2][1]) / 3,
			(at[0][2] + at[1][2] + at[2][2]) / 3};
	}
}
