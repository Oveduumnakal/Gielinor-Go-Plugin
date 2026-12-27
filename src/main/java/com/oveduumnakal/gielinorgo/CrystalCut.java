/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Cuts a model into the facets of a crystal. A facet is a face of the model, together with neighbours of about its
 * colour that are too small to see on their own. The cut belongs to the model and not to a picture of it, so the
 * facets stay where they are on the creature while it moves. Holds no RuneLite types.
 */
final class CrystalCut
{
	/** The facet of a triangle that is left out. */
	static final int NONE = -1;

	/** Triangles less solid than this are clear, such as jelly round the creature. */
	private static final double LEAST_SOLID = 1 / 3.0;

	/** Triangles fainter than this are left out: a glow that is hardly there, which as crystal would show its edges. */
	private static final double LEAST_SEEN = 0.08;

	/** How far apart in colour two faces may be and still become one facet, so that small eyes stay. */
	private static final double ALIKE = 0.12;

	/** How much a difference in light counts beside one in colour, as the light on a face is no colour of its own. */
	private static final double LIGHT_COUNTS = 0.5;
	private static final double COLOR_COUNTS = 2.0;

	/** The angle between two faces that counts as much as the largest difference in colour, in radians. */
	private static final double BEND = 0.55;

	/** How flat and how near the ground a loose piece of the model is to be its shadow, as shares of its height. */
	private static final double FLAT = 0.03;
	private static final double GROUND = 0.15;

	/** A model lower than this beside its width is flat all over, as a swarm of beetles is; no shadow is looked for. */
	private static final double LOW = 0.15;

	private static final long SEED = 820;

	/** The facet of each triangle, or {@link #NONE}. */
	final int[] facet;

	/** How many facets there are. */
	final int count;

	/** The colour of each facet in {@link Oklab}, three numbers each. */
	final float[] lab;

	/** How solid each facet is: 1, or less for clear crystal, which shows what is behind it. */
	final float[] solid;

	/** A number from 0 to 1 for each facet, which makes neighbours catch the light at different moments. */
	final float[] own;

	/** Two triangles that share an edge, and how unlike they are. */
	private static final class Edge
	{
		private final int first;
		private final int second;
		private final double color;
		private final double unlike;

		private Edge(int first, int second, double color, double unlike)
		{
			this.first = first;
			this.second = second;
			this.color = color;
			this.unlike = unlike;
		}
	}

	/**
	 * Cuts a model.
	 *
	 * @param mesh the model
	 * @param at its corners where they are seen, see {@link PortraitPainter#framed}
	 * @param least the smallest surface of a facet, in the same measure
	 */
	CrystalCut(PortraitPainter.Mesh mesh, double[][] at, double least)
	{
		int triangles = mesh.triangles();
		int[] places = places(mesh);
		boolean[] kept = kept(mesh, places, triangles);
		boolean[] clear = clear(mesh, kept, places, at);
		float[] colors = new float[triangles * 3];
		double[][] facing = new double[triangles][];
		double[] area = new double[triangles];
		int[] join = new int[triangles];
		for (int t = 0; t < triangles; t++)
		{
			join[t] = t;
			if (!kept[t])
				continue;

			facing[t] = facing(mesh, at, t);
			area[t] = length(facing[t]) / 2;
			Oklab.of(color(mesh, t), colors, t * 3);
		}

		double[] sizes = area.clone();
		for (Edge edge : edges(mesh, places, kept, colors, facing))
		{
			int a = root(join, edge.first);
			int b = root(join, edge.second);
			if (a == b || clear[a] != clear[b] || edge.color > ALIKE || Math.min(sizes[a], sizes[b]) >= least)
				continue;

			join[b] = a;
			sizes[a] += sizes[b];
		}

		facet = new int[triangles];
		int[] numbers = new int[triangles];
		Arrays.fill(numbers, NONE);
		int next = 0;
		for (int t = 0; t < triangles; t++)
		{
			int root = root(join, t);
			if (kept[t] && numbers[root] == NONE)
				numbers[root] = next++;

			facet[t] = kept[t] ? numbers[root] : NONE;
		}

		count = next;
		lab = new float[count * 3];
		own = new float[count];
		solid = new float[count];
		mix(mesh, colors, area, clear);
		Random random = new Random(SEED);
		for (int k = 0; k < count; k++)
			own[k] = random.nextFloat();
	}

	/** Gives each facet the mean colour and solidness of its triangles, each counting for its size. */
	private void mix(PortraitPainter.Mesh mesh, float[] colors, double[] area, boolean[] clear)
	{
		double[] sums = new double[count];
		for (int t = 0; t < facet.length; t++)
		{
			if (facet[t] == NONE)
				continue;

			double weight = area[t] + 1e-6;
			sums[facet[t]] += weight;
			solid[facet[t]] += clear[t] ? (float) (mesh.opacity(t) * weight) : 0;
			for (int c = 0; c < 3; c++)
				lab[facet[t] * 3 + c] += (float) (colors[t * 3 + c] * weight);
		}

		for (int i = 0; i < lab.length; i++)
			lab[i] /= (float) sums[i / 3];

		for (int k = 0; k < count; k++)
			solid[k] = solid[k] == 0 ? 1 : solid[k] / (float) sums[k];
	}

	/** Tells whether a facet is clear crystal. */
	boolean clear(int facet)
	{
		return solid[facet] < 1;
	}

	/**
	 * Tells whether a model may have clear facets, without cutting it.
	 *
	 * @param mesh the model
	 * @return whether any of its triangles is see-through enough
	 */
	static boolean mayBeClear(PortraitPainter.Mesh mesh)
	{
		for (int t = 0; t < mesh.triangles(); t++)
		{
			if (seen(mesh, t) && mesh.opacity(t) < LEAST_SOLID)
				return true;
		}

		return false;
	}

	private static boolean seen(PortraitPainter.Mesh mesh, int triangle)
	{
		return PortraitPainter.shown(mesh, triangle) && mesh.opacity(triangle) >= LEAST_SEEN;
	}

	/**
	 * Finds the triangles that become clear crystal: the see-through ones, and with them the less see-through ones of a
	 * loose piece that is mostly so, as a block of jelly is not solid on one side. When that leaves nothing solid only
	 * the first are clear, and a creature with nothing solid at all stays solid, or it would be lost before its scene.
	 */
	private static boolean[] clear(PortraitPainter.Mesh mesh, boolean[] kept, int[] places, double[][] at)
	{
		int[] pieces = pieces(mesh, places, kept);
		double[] more = new double[pieces.length];
		boolean[] single = new boolean[kept.length];
		for (int t = 0; t < kept.length; t++)
		{
			if (!kept[t])
				continue;

			single[t] = mesh.opacity(t) < LEAST_SOLID;
			more[pieces[mesh.corners[0][t]]] += length(facing(mesh, at, t)) * (single[t] ? 1 : -1);
		}

		boolean[] whole = single.clone();
		for (int t = 0; t < kept.length; t++)
			whole[t] |= kept[t] && mesh.opacity(t) < 1 && more[pieces[mesh.corners[0][t]]] > 0;

		return solidLeft(kept, whole) ? whole : solidLeft(kept, single) ? single : new boolean[kept.length];
	}

	private static boolean solidLeft(boolean[] kept, boolean[] clear)
	{
		for (int t = 0; t < kept.length; t++)
		{
			if (kept[t] && !clear[t])
				return true;
		}

		return false;
	}

	/** Finds the triangles that are cut: all that are shown, without the shadow some models have under them. */
	private static boolean[] kept(PortraitPainter.Mesh mesh, int[] places, int triangles)
	{
		boolean[] shown = new boolean[triangles];
		boolean[] kept = new boolean[triangles];
		for (int t = 0; t < triangles; t++)
			shown[t] = seen(mesh, t);

		int[] pieces = pieces(mesh, places, shown);
		boolean[] shadow = shadow(mesh, pieces, shown);
		boolean any = false;
		for (int t = 0; t < triangles; t++)
		{
			kept[t] = shown[t] && !shadow[pieces[mesh.corners[0][t]]];
			any |= kept[t];
		}

		if (any)
			return kept;

		for (int t = 0; t < triangles; t++)
			shown[t] = PortraitPainter.shown(mesh, t);

		return shown;
	}

	/** Tells for each vertex which loose piece of the model it is on, by the number of one vertex of that piece. */
	private static int[] pieces(PortraitPainter.Mesh mesh, int[] places, boolean[] shown)
	{
		int[] join = places.clone();
		for (int t = 0; t < shown.length; t++)
		{
			for (int c = 1; shown[t] && c < 3; c++)
				join[root(join, mesh.corners[c][t])] = root(join, mesh.corners[0][t]);
		}

		for (int i = 0; i < join.length; i++)
			join[i] = root(join, i);

		return join;
	}

	/** Finds the loose pieces that lie flat near the ground. A claw can reach lower, so not only the lowest counts. */
	private static boolean[] shadow(PortraitPainter.Mesh mesh, int[] pieces, boolean[] shown)
	{
		float[] top = new float[pieces.length];
		float[] low = new float[pieces.length];
		Arrays.fill(top, Float.MAX_VALUE);
		Arrays.fill(low, -Float.MAX_VALUE);
		float highest = Float.MAX_VALUE;
		float lowest = -Float.MAX_VALUE;
		float left = Float.MAX_VALUE;
		float right = -Float.MAX_VALUE;
		for (int t = 0; t < shown.length; t++)
		{
			for (int c = 0; shown[t] && c < 3; c++)
			{
				int vertex = mesh.corners[c][t];
				float y = mesh.y[vertex];
				int piece = pieces[vertex];
				top[piece] = Math.min(top[piece], y);
				low[piece] = Math.max(low[piece], y);
				highest = Math.min(highest, y);
				lowest = Math.max(lowest, y);
				left = Math.min(left, mesh.x[vertex]);
				right = Math.max(right, mesh.x[vertex]);
			}
		}

		double height = lowest - highest;
		boolean[] shadow = new boolean[pieces.length];
		for (int i = 0; height >= LOW * (right - left) && i < shadow.length; i++)
			shadow[i] = low[i] - top[i] <= FLAT * height && top[i] >= lowest - GROUND * height;

		return shadow;
	}

	private static List<Edge> edges(PortraitPainter.Mesh mesh, int[] places, boolean[] kept, float[] colors,
		double[][] facing)
	{
		Map<Long, Integer> sides = new HashMap<>();
		List<Edge> edges = new ArrayList<>();
		for (int t = 0; t < kept.length; t++)
		{
			for (int c = 0; kept[t] && c < 3; c++)
			{
				long from = places[mesh.corners[c][t]];
				long to = places[mesh.corners[(c + 1) % 3][t]];
				Integer other = sides.put(Math.min(from, to) << 32 | Math.max(from, to), t);
				if (other != null && other != t)
					edges.add(edge(other, t, colors, facing));
			}
		}

		edges.sort((a, b) -> Double.compare(a.unlike, b.unlike));
		return edges;
	}

	private static Edge edge(int first, int second, float[] colors, double[][] facing)
	{
		double sum = 0;
		for (int c = 0; c < 3; c++)
		{
			double apart = (colors[first * 3 + c] - colors[second * 3 + c]) * (c == 0 ? LIGHT_COUNTS : COLOR_COUNTS);
			sum += apart * apart;
		}

		double[] a = facing[first];
		double[] b = facing[second];
		double lengths = Math.max(1e-9, length(a) * length(b));
		double cosine = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]) / lengths;
		double color = Math.sqrt(sum);
		return new Edge(first, second, color, color / ALIKE + Math.acos(Math.max(-1, Math.min(1, cosine))) / BEND);
	}

	/** Gives vertices at the same place the same number, as parts of a model do not share the ones they meet at. */
	private static int[] places(PortraitPainter.Mesh mesh)
	{
		Map<List<Float>, Integer> seen = new HashMap<>();
		int[] places = new int[mesh.vertices()];
		for (int i = 0; i < places.length; i++)
		{
			Integer first = seen.putIfAbsent(Arrays.asList(mesh.x[i], mesh.y[i], mesh.z[i]), i);
			places[i] = first == null ? i : first;
		}

		return places;
	}

	/**
	 * Gives the way a triangle faces, as long as twice its surface.
	 *
	 * @param mesh the model
	 * @param at its corners: how far right, how far down and how near
	 * @param triangle the triangle
	 * @return how far right, up and toward the viewer
	 */
	static double[] facing(PortraitPainter.Mesh mesh, double[][] at, int triangle)
	{
		int a = mesh.corners[0][triangle];
		int b = mesh.corners[1][triangle];
		int c = mesh.corners[2][triangle];
		double ux = at[0][b] - at[0][a];
		double uy = at[1][a] - at[1][b];
		double uz = at[2][b] - at[2][a];
		double vx = at[0][c] - at[0][a];
		double vy = at[1][a] - at[1][c];
		double vz = at[2][c] - at[2][a];
		return new double[] {uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx};
	}

	static double length(double[] v)
	{
		return Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
	}

	private static int color(PortraitPainter.Mesh mesh, int triangle)
	{
		boolean flat = mesh.colors[2][triangle] == PortraitPainter.FLAT;
		int red = 0;
		int green = 0;
		int blue = 0;
		for (int c = 0; c < 3; c++)
		{
			Color color = PortraitPainter.color(mesh.colors[flat ? 0 : c][triangle]);
			red += color.getRed();
			green += color.getGreen();
			blue += color.getBlue();
		}

		return red / 3 << 16 | green / 3 << 8 | blue / 3;
	}

	private static int root(int[] join, int at)
	{
		int root = at;
		while (join[root] != root)
		{
			join[root] = join[join[root]];
			root = join[root];
		}

		return root;
	}
}
