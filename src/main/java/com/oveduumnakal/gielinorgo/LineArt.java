/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The lines a pen would draw of a model: its outline, its open edges, its creases and where its colour changes,
 * joined into strokes. Which edges can be lines is worked out once for a model; {@link #trace} picks the ones that are
 * seen from where the camera is. Holds no RuneLite types.
 */
final class LineArt
{
	private static final double CREASE = 0.62;
	private static final int COLOUR_STEP = 8;
	private static final int LONGEST = 14;
	private static final double STRAIGHT = 0.45;
	private static final double SHORTEST_EDGE = 0.006;
	private static final double SHORTEST_STROKE = 0.03;
	private static final double SHORTEST_PIXELS = 5;
	private static final int DEPTH_SIDE = 220;
	private static final double DEPTH_SLACK = 0.04;
	private static final int PROBES = 5;
	private static final int PROBES_SEEN = 3;

	/** One line of the pen: the vertices it goes through, from the lowest end on. */
	static final class Stroke
	{
		private final int[] vertices;
		private final double key;

		private Stroke(int[] vertices, double key)
		{
			this.vertices = vertices;
			this.key = key;
		}

		/** @return the vertices it goes through, as indices into the model's */
		int[] vertices()
		{
			return vertices;
		}

		/** @return when it is drawn, from 0 (first) to 1 (last) */
		double key()
		{
			return key;
		}
	}

	/** An edge between two triangles; the second is -1 at an open edge. */
	private static final class Edge
	{
		private final int from;
		private final int to;
		private final int face;
		private int other = -1;
		private boolean sharp;

		private Edge(int from, int to, int face)
		{
			this.from = from;
			this.to = to;
			this.face = face;
		}
	}

	private final int[][] corners;
	private final int[] spot;
	private final boolean[] skipped;
	private final float[] order;
	private final List<Edge> edges;
	private final float[] height;

	private LineArt(int[][] corners, int[] spot, boolean[] skipped, float[] order, List<Edge> edges, float[] height)
	{
		this.corners = corners;
		this.spot = spot;
		this.skipped = skipped;
		this.order = order;
		this.edges = edges;
		this.height = height;
	}

	/**
	 * Finds the edges of a model that can be lines.
	 *
	 * @param vertices the model's vertex x, y and z; up is negative
	 * @param corners each face's first, second and third corner
	 * @param colors one packed colour per face; may be null
	 * @param skipped which faces are left out, such as a shadow
	 * @param order when each face is drawn, from 0 to 1; it also says how many faces there are
	 * @return the model's lines
	 */
	static LineArt of(float[][] vertices, int[][] corners, short[] colors, boolean[] skipped, float[] order)
	{
		int count = Math.min(vertices[0].length, Math.min(vertices[1].length, vertices[2].length));
		int[] spot = new int[count];
		Map<List<Float>, Integer> spots = new HashMap<>();
		for (int v = 0; v < count; v++)
		{
			Integer known = spots.putIfAbsent(Arrays.asList(vertices[0][v], vertices[1][v], vertices[2][v]), v);
			spot[v] = known == null ? v : known;
		}

		boolean[] left = Arrays.copyOf(skipped, order.length);
		double[][] normals = new double[order.length][];
		Map<Long, Edge> edges = new HashMap<>();
		List<Edge> found = new ArrayList<>();
		for (int face = 0; face < order.length; face++)
		{
			for (int[] corner : corners)
				left[face] |= corner[face] < 0 || corner[face] >= count;

			if (left[face])
				continue;

			normals[face] = normal(vertices, corners, face);
			for (int side = 0; side < 3; side++)
			{
				int from = corners[side][face];
				int to = corners[(side + 1) % 3][face];
				if (spot[from] == spot[to])
					continue;

				long key = (long) Math.min(spot[from], spot[to]) << 32 | Math.max(spot[from], spot[to]);
				Edge edge = edges.get(key);
				if (edge == null)
				{
					edge = new Edge(from, to, face);
					edges.put(key, edge);
					found.add(edge);
				}
				else if (edge.other < 0)
				{
					edge.other = face;
					edge.sharp = sharp(normals, colors, edge.face, face);
				}
			}
		}

		return new LineArt(corners, spot, left, order, found, vertices[1]);
	}

	private static double[] normal(float[][] at, int[][] corners, int face)
	{
		int a = corners[0][face];
		int b = corners[1][face];
		int c = corners[2][face];
		double[] u = {at[0][b] - at[0][a], at[1][b] - at[1][a], at[2][b] - at[2][a]};
		double[] v = {at[0][c] - at[0][a], at[1][c] - at[1][a], at[2][c] - at[2][a]};
		double[] n = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
		double length = Math.max(1e-9, Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]));
		return new double[] {n[0] / length, n[1] / length, n[2] / length};
	}

	private static boolean sharp(double[][] normals, short[] colors, int one, int other)
	{
		double[] a = normals[one];
		double[] b = normals[other];
		if (a[0] * b[0] + a[1] * b[1] + a[2] * b[2] < CREASE)
			return true;

		return colors != null && one < colors.length && other < colors.length
			&& Math.abs(((colors[one] & 0xFFFF) >> 7) - ((colors[other] & 0xFFFF) >> 7)) > COLOUR_STEP;
	}

	/**
	 * Picks the lines seen from where the camera is and joins them into strokes.
	 *
	 * @param canvas each vertex on the canvas as x, y and how far away it is; null for one behind the camera
	 * @return the strokes, the first to be drawn first
	 */
	List<Stroke> trace(double[][] canvas)
	{
		boolean[] front = new boolean[order.length];
		boolean[] hidden = skipped.clone();
		for (int face = 0; face < order.length; face++)
		{
			for (int[] corner : corners)
				hidden[face] = hidden[face] || corner[face] >= canvas.length || canvas[corner[face]] == null;

			front[face] = !hidden[face] && area(canvas, face) < 0;
		}

		Depth depth = new Depth(canvas, front);
		List<Edge> lines = new ArrayList<>();
		Map<Integer, List<Edge>> meeting = new HashMap<>();
		for (Edge edge : edges)
		{
			if (hidden[edge.face] || edge.other >= 0 && hidden[edge.other])
				continue;

			boolean one = front[edge.face];
			boolean two = edge.other >= 0 && front[edge.other];
			if (!one && !two || one && two && !edge.sharp || !depth.seen(canvas[edge.from], canvas[edge.to]))
				continue;

			lines.add(edge);
			meeting.computeIfAbsent(spot[edge.from], at -> new ArrayList<>()).add(edge);
			meeting.computeIfAbsent(spot[edge.to], at -> new ArrayList<>()).add(edge);
		}

		lines.sort(Comparator.comparingDouble(edge -> order[edge.face]));
		return join(lines, meeting, canvas, Math.max(SHORTEST_PIXELS, depth.side() * SHORTEST_STROKE));
	}

	private List<Stroke> join(List<Edge> lines, Map<Integer, List<Edge>> meeting, double[][] canvas, double shortest)
	{
		List<Stroke> strokes = new ArrayList<>();
		Set<Edge> used = new HashSet<>();
		for (Edge first : lines)
		{
			if (!used.add(first))
				continue;

			Deque<Integer> path = new ArrayDeque<>();
			path.add(first.from);
			path.add(first.to);
			extend(path, first.from, first.to, true, meeting, canvas, used);
			extend(path, first.to, first.from, false, meeting, canvas, used);
			int[] vertices = path.stream()
				.mapToInt(Integer::intValue)
				.toArray();
			if (length(vertices, canvas) < shortest)
				continue;

			if (height[vertices[0]] < height[vertices[vertices.length - 1]])
				turnRound(vertices);

			strokes.add(new Stroke(vertices, order[first.face]));
		}

		return strokes;
	}

	private void extend(Deque<Integer> path, int before, int end, boolean last, Map<Integer, List<Edge>> meeting,
		double[][] canvas, Set<Edge> used)
	{
		int was = before;
		int tip = end;
		while (path.size() <= LONGEST)
		{
			Edge best = null;
			int next = -1;
			double straightest = STRAIGHT;
			for (Edge edge : meeting.get(spot[tip]))
			{
				if (used.contains(edge))
					continue;

				int far = spot[edge.from] == spot[tip] ? edge.to : edge.from;
				double straight = straight(canvas[was], canvas[tip], canvas[far]);
				if (straight > straightest)
				{
					straightest = straight;
					best = edge;
					next = far;
				}
			}

			if (best == null)
				return;

			used.add(best);
			if (last)
				path.addLast(next);
			else
				path.addFirst(next);

			was = tip;
			tip = next;
		}
	}

	private static double straight(double[] a, double[] b, double[] c)
	{
		double x = b[0] - a[0];
		double y = b[1] - a[1];
		double u = c[0] - b[0];
		double v = c[1] - b[1];
		return (x * u + y * v) / Math.max(1e-6, Math.hypot(x, y) * Math.hypot(u, v));
	}

	private static double length(int[] vertices, double[][] canvas)
	{
		double length = 0;
		for (int i = 1; i < vertices.length; i++)
			length += Math.hypot(canvas[vertices[i]][0] - canvas[vertices[i - 1]][0],
				canvas[vertices[i]][1] - canvas[vertices[i - 1]][1]);

		return length;
	}

	private static void turnRound(int[] values)
	{
		for (int i = 0; i < values.length / 2; i++)
		{
			int kept = values[i];
			values[i] = values[values.length - 1 - i];
			values[values.length - 1 - i] = kept;
		}
	}

	private double area(double[][] canvas, int face)
	{
		double[] a = canvas[corners[0][face]];
		double[] b = canvas[corners[1][face]];
		double[] c = canvas[corners[2][face]];
		return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
	}

	/** A small picture of how far away the front of the model is, to tell which edges are behind it. */
	private final class Depth
	{
		private final float[] away;
		private final int wide;
		private final int tall;
		private final double left;
		private final double top;
		private final double scale;
		private final double side;
		private final double slack;

		private Depth(double[][] canvas, boolean[] front)
		{
			double[] low = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
			double[] high = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
			for (int face = 0; face < front.length; face++)
			{
				if (!front[face])
					continue;

				for (int[] corner : corners)
				{
					for (int axis = 0; axis < 3; axis++)
					{
						low[axis] = Math.min(low[axis], canvas[corner[face]][axis]);
						high[axis] = Math.max(high[axis], canvas[corner[face]][axis]);
					}
				}
			}

			boolean empty = low[0] > high[0];
			side = empty ? 1 : Math.max(1, Math.max(high[0] - low[0], high[1] - low[1]));
			scale = DEPTH_SIDE / side;
			left = empty ? 0 : low[0];
			top = empty ? 0 : low[1];
			wide = empty ? 1 : (int) Math.ceil((high[0] - low[0]) * scale) + 1;
			tall = empty ? 1 : (int) Math.ceil((high[1] - low[1]) * scale) + 1;
			slack = empty ? 0 : Math.max(2, (high[2] - low[2]) * DEPTH_SLACK);
			away = new float[wide * tall];
			Arrays.fill(away, Float.MAX_VALUE);
			for (int face = 0; face < front.length; face++)
			{
				if (front[face])
					fill(canvas[corners[0][face]], canvas[corners[1][face]], canvas[corners[2][face]]);
			}
		}

		private double side()
		{
			return side;
		}

		private void fill(double[] a, double[] b, double[] c)
		{
			double ax = (a[0] - left) * scale;
			double ay = (a[1] - top) * scale;
			double bx = (b[0] - left) * scale;
			double by = (b[1] - top) * scale;
			double cx = (c[0] - left) * scale;
			double cy = (c[1] - top) * scale;
			double area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
			int right = Math.min(wide - 1, (int) Math.max(ax, Math.max(bx, cx)));
			int bottom = Math.min(tall - 1, (int) Math.max(ay, Math.max(by, cy)));
			for (int y = Math.max(0, (int) Math.min(ay, Math.min(by, cy))); y <= bottom; y++)
			{
				for (int x = Math.max(0, (int) Math.min(ax, Math.min(bx, cx))); x <= right; x++)
				{
					double px = x + 0.5;
					double py = y + 0.5;
					double u = ((bx - px) * (cy - py) - (by - py) * (cx - px)) / area;
					double v = ((cx - px) * (ay - py) - (cy - py) * (ax - px)) / area;
					if (u < 0 || v < 0 || u + v > 1)
						continue;

					float z = (float) (u * a[2] + v * b[2] + (1 - u - v) * c[2]);
					away[y * wide + x] = Math.min(away[y * wide + x], z);
				}
			}
		}

		/** Tells whether most of an edge lies on the front of the model, and it is long enough to see. */
		private boolean seen(double[] a, double[] b)
		{
			if (Math.hypot(a[0] - b[0], a[1] - b[1]) < side * SHORTEST_EDGE)
				return false;

			int seen = 0;
			for (int probe = 0; probe < PROBES; probe++)
			{
				double t = probe / (PROBES - 1.0);
				if (open(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t))
					seen++;
			}

			return seen >= PROBES_SEEN;
		}

		private boolean open(double x, double y, double z)
		{
			int column = (int) ((x - left) * scale);
			int row = (int) ((y - top) * scale);
			for (int down = Math.max(0, row - 1); down <= Math.min(tall - 1, row + 1); down++)
			{
				for (int across = Math.max(0, column - 1); across <= Math.min(wide - 1, column + 1); across++)
				{
					if (away[down * wide + across] >= z - slack)
						return true;
				}
			}

			return false;
		}
	}
}
