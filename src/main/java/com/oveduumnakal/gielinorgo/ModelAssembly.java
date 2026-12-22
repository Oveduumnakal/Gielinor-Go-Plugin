/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * How a creature's model builds itself up, triangle by triangle: growth starts at the lowest triangle and spreads to
 * the triangles that touch it, so it creeps over the surface from the feet up. The triangles at the growing front
 * glow in a lightened, richer version of their own colour and are a little see-through, then cool to their own
 * colour. A model is made of separate pieces (a body, a head, horns); a piece that touches the ground starts growing
 * at once, and any other piece starts from the spot where it is closest to what has already grown, so a horn grows
 * out of the head instead of appearing in the air. Triangles come in as plates of mixed sizes, each a little early or
 * late, so the front is ragged ({@link #varied}). The whole build takes longer for a bigger creature
 * ({@link #seconds(int)}). Holds no RuneLite types, so it can be tested on its own.
 */
final class ModelAssembly
{
	/** Share of the whole build a triangle spends glowing before it settles. */
	static final double FRONT = 0.2;

	/** Seconds a creature one tile wide takes to build. */
	static final double BASE_SECONDS = 1.5;

	/** Seconds added for each tile a creature is wider than one. */
	static final double SECONDS_PER_TILE = 1.125;

	/** The longest a build takes, however big the creature. */
	static final double MOST_SECONDS = 6.0;

	/** Client ticks in one second: one every 20 ms. */
	static final int CLIENT_TICKS_PER_SECOND = 50;

	/** The fewest steps a build in the scene is shown in. */
	static final int FEWEST_STEPS = 16;

	/** The most steps a build in the scene is shown in, which bounds how many models it makes. */
	static final int MOST_STEPS = 40;

	/**
	 * Client ticks the rest of a build is rushed into when a jar is thrown at a creature still building: 0.4 of a
	 * second, so it is whole well before the jar lands ({@link TargetScript#LAND}).
	 */
	static final int RUSH_TICKS = 20;

	/** How much of a triangle shows when it first appears; it is solid once it has settled. */
	static final double FIRST_OPACITY = 0.6;

	/** How much lighter a glowing triangle is, on the game's 0 to 127 lightness scale. */
	static final int GLOW_LIGHTER = 51;

	/** The lightest a glowing triangle gets, on the game's 0 to 127 lightness scale. */
	static final int GLOW_LIGHTEST = 112;

	/** How much richer a glowing triangle's colour is, on the game's 0 to 7 saturation scale. */
	static final int GLOW_RICHER = 2;

	/** Value of a lit triangle's third corner colour that marks it as not drawn. */
	static final int HIDDEN = -2;

	/** Share of the model's height, from its lowest point, within which a piece counts as standing on the ground. */
	private static final double GROUND_BAND = 0.04;

	/** How much farther a jump from one piece to another counts than the same distance over a surface. */
	private static final double JUMP_COST = 2.5;

	/** At most this many triangles of each piece are tried as the spot where it starts growing. */
	private static final int MOST_SAMPLES = 16;

	/** Bounds the work of finding where pieces start: pieces times tried triangles stays near this. */
	private static final int SAMPLE_BUDGET = 192;

	/**
	 * More loose pieces than this, such as a cloud of separate scales, each start growing at their own height, which
	 * keeps the work small; fewer each start from what has grown nearest them.
	 */
	private static final int MOST_ATTACHED = 96;

	private static final int MAX_TRANSPARENCY = 255;
	private static final int HUE_SHIFT = 10;
	private static final int SATURATION_SHIFT = 7;
	private static final int SATURATION_MASK = 7;
	private static final int LIGHTNESS_MASK = 127;
	private static final int HUE_MASK = 63;

	private ModelAssembly()
	{
	}

	/**
	 * Gives how long a creature takes to build: {@link #BASE_SECONDS} for one tile, and
	 * {@link #SECONDS_PER_TILE} for each tile more, up to {@link #MOST_SECONDS}.
	 *
	 * @param tiles how many tiles wide the creature stands in the game; values below 1 count as 1
	 * @return the length in seconds
	 */
	static double seconds(int tiles)
	{
		return Math.min(MOST_SECONDS, BASE_SECONDS + SECONDS_PER_TILE * (Math.max(1, tiles) - 1));
	}

	/**
	 * @param tiles how many tiles wide the creature stands in the game
	 * @return how long it takes to build, in client ticks
	 */
	static int clientTicks(int tiles)
	{
		return (int) Math.round(seconds(tiles) * CLIENT_TICKS_PER_SECOND);
	}

	/**
	 * Gives how many steps a build in the scene is shown in. Each step is a model of its own, so a short build uses
	 * fewer of them; about one every three client ticks, between {@link #FEWEST_STEPS} and {@link #MOST_STEPS}.
	 *
	 * @param ticks how long the build takes, in client ticks
	 * @return the number of steps
	 */
	static int steps(int ticks)
	{
		return Math.max(FEWEST_STEPS, Math.min(MOST_STEPS, (int) Math.round(ticks / 3.0)));
	}

	/**
	 * @param age client ticks since the build started
	 * @param ticks how long the build takes, in client ticks
	 * @param steps how many steps it is shown in
	 * @return the step to show, from 0 (nothing yet) to {@code steps} (finished)
	 */
	static int stepAt(int age, int ticks, int steps)
	{
		if (ticks <= 0 || age >= ticks)
			return steps;

		return Math.max(0, (int) ((long) age * steps / ticks));
	}

	/**
	 * Hurries a build that is under way so the rest of it plays within a time, from where it is. Its progress, age
	 * over length, stays where it was or a hair further on, never back, and the length is stretched so that exactly
	 * the given time is left.
	 *
	 * @param age client ticks since the build started
	 * @param ticks how long the build takes, in client ticks
	 * @param within client ticks the rest of it may take
	 * @return the new age and length, in client ticks; the same ones when no more than that is left already
	 */
	static int[] rush(int age, int ticks, int within)
	{
		int left = ticks - age;
		if (left <= within || within <= 0)
			return new int[] {age, ticks};

		int length = Math.max(within, (int) Math.ceil(within * (double) ticks / left));
		return new int[] {length - within, length};
	}

	/**
	 * Tells how far one triangle has got.
	 *
	 * @param key when the triangle starts, from 0 (first) to 1 (last), as {@link #order} gives it
	 * @param progress how far the whole build has got, from 0 to 1
	 * @return 0 while it is not shown yet, rising to 1 once it has settled into its own colour
	 */
	static double settled(float key, double progress)
	{
		if (progress >= 1.0)
			return 1.0;

		double start = key * (1.0 - FRONT);
		return Math.max(0.0, Math.min(1.0, (progress - start) / FRONT));
	}

	/**
	 * @param settled how far a shown triangle has settled, from {@link #settled}
	 * @return how much it glows, from 1 when it has just appeared to 0 once it has settled
	 */
	static double heat(double settled)
	{
		return 1.0 - Easing.OUT_CUBIC.apply(Math.max(0.0, Math.min(1.0, settled)));
	}

	/**
	 * @param settled how far a shown triangle has settled, from {@link #settled}
	 * @return how much of it shows, from {@link #FIRST_OPACITY} when it has just appeared to 1 once it has settled
	 */
	static double opacity(double settled)
	{
		return FIRST_OPACITY + (1.0 - FIRST_OPACITY) * Easing.OUT_CUBIC.apply(Math.max(0.0, Math.min(1.0, settled)));
	}

	/**
	 * Gives the glowing version of a colour: the same hue, lighter and a little richer. The glow is the triangle's own
	 * colour, never white.
	 *
	 * @param hsl a colour in the game's packed form: hue in the top 6 bits, saturation in the next 3, lightness in
	 *     the low 7
	 * @param heat how much it glows, from 0 (its own colour) to 1 (the full glow)
	 * @return the colour in the same form
	 */
	static int glow(int hsl, double heat)
	{
		if (heat <= 0.0)
			return hsl;

		int hue = hsl >> HUE_SHIFT & HUE_MASK;
		int saturation = hsl >> SATURATION_SHIFT & SATURATION_MASK;
		int lightness = hsl & LIGHTNESS_MASK;
		int glowLightness = Math.min(GLOW_LIGHTEST, lightness + GLOW_LIGHTER);
		int glowSaturation = Math.min(SATURATION_MASK, saturation + GLOW_RICHER);
		int newLightness = Math.max(lightness, (int) Math.round(lightness + (glowLightness - lightness) * heat));
		int newSaturation = (int) Math.round(saturation + (glowSaturation - saturation) * heat);
		return hue << HUE_SHIFT | newSaturation << SATURATION_SHIFT | newLightness;
	}

	/**
	 * Makes a face a share see-through, never less see-through than it was.
	 *
	 * @param transparency the face's value, 0 for solid up to 255 for unseen
	 * @param opacity the share that stays visible, from 0 to 1
	 * @return the new value
	 */
	static int fade(int transparency, double opacity)
	{
		int t = Math.max(0, Math.min(MAX_TRANSPARENCY, transparency));
		return MAX_TRANSPARENCY - (int) Math.round((MAX_TRANSPARENCY - t) * opacity);
	}

	/**
	 * Sets an unlit model's faces for one moment of the build, in place: faces not reached yet become unseen, faces at
	 * the front glow and are a little see-through, and faces that have settled keep what they had. A textured face
	 * keeps its colour, as its colour picks a texture, but is hidden and faded like the others.
	 *
	 * @param colors one colour per face in the game's packed form, changed in place; may be null
	 * @param transparencies one value per face, changed in place; must not be null
	 * @param textures one texture id per face, -1 for none; may be null
	 * @param order when each face starts, from {@link #order}
	 * @param progress how far the build has got, from 0 to 1
	 */
	static void paint(short[] colors, byte[] transparencies, short[] textures, float[] order, double progress)
	{
		int faces = Math.min(order.length, transparencies.length);
		for (int face = 0; face < faces; face++)
		{
			double settled = settled(order[face], progress);
			if (settled >= 1.0)
				continue;

			if (settled <= 0.0)
			{
				transparencies[face] = (byte) MAX_TRANSPARENCY;
				continue;
			}

			transparencies[face] = (byte) fade(transparencies[face] & 0xFF, opacity(settled));
			boolean textured = textures != null && face < textures.length && textures[face] != -1;
			if (colors != null && face < colors.length && !textured)
				colors[face] = (short) glow(colors[face] & 0xFFFF, heat(settled));
		}
	}

	/**
	 * Sets a lit model's faces for one moment of the build, on copies: faces not reached yet are marked
	 * {@link #HIDDEN}, faces at the front glow and are a little see-through, and faces that have settled keep what
	 * they had.
	 *
	 * @param colors three arrays, the lit colour of each face's first, second and third corner; the third is -1 for a
	 *     face of one flat colour and {@link #HIDDEN} for one that is not drawn
	 * @param transparencies one value per face, or null for all solid
	 * @param order when each face starts, from {@link #order}
	 * @param progress how far the build has got, from 0 to 1
	 * @param outColors where the three new colour arrays go; each is a copy
	 * @return the new transparencies, a copy
	 */
	static byte[] paintLit(int[][] colors, byte[] transparencies, float[] order, double progress, int[][] outColors)
	{
		int faces = Math.min(order.length, Math.min(colors[0].length, Math.min(colors[1].length, colors[2].length)));
		for (int corner = 0; corner < 3; corner++)
			outColors[corner] = Arrays.copyOf(colors[corner], colors[corner].length);

		byte[] faded = transparencies == null ? new byte[faces] : Arrays.copyOf(transparencies, Math.max(faces,
			transparencies.length));
		for (int face = 0; face < faces; face++)
		{
			double settled = settled(order[face], progress);
			if (settled >= 1.0)
				continue;

			if (settled <= 0.0)
			{
				outColors[2][face] = HIDDEN;
				continue;
			}

			faded[face] = (byte) fade(faded[face] & 0xFF, opacity(settled));
			double heat = heat(settled);
			boolean flat = outColors[2][face] == -1;
			for (int corner = 0; corner < 3; corner++)
			{
				if (corner == 2 && flat)
					continue;

				if (outColors[corner][face] >= 0)
					outColors[corner][face] = glow(outColors[corner][face], heat);
			}
		}

		return faded;
	}

	/**
	 * Works out when each triangle of a model starts to grow. Vertices at the same spot count as one, so pieces that
	 * were modelled apart but touch are grown as one. Growth spreads from triangle to touching triangle at an even
	 * pace over the surface; each piece standing on the ground starts at once, and each other piece starts from its
	 * triangle closest to what has grown when growth gets there.
	 *
	 * @param x vertex x coordinates
	 * @param y vertex y coordinates; up is negative, as in the game
	 * @param z vertex z coordinates
	 * @param first each face's first corner, as a vertex index
	 * @param second each face's second corner
	 * @param third each face's third corner
	 * @param faces how many faces to read
	 * @return for each face, when it starts, from 0 (first) to 1 (last); a face with a corner the model does not have
	 *     gets 1
	 */
	static float[] order(float[] x, float[] y, float[] z, int[] first, int[] second, int[] third, int faces)
	{
		int vertices = Math.min(x.length, Math.min(y.length, z.length));
		int count = Math.max(0, Math.min(faces, Math.min(first.length, Math.min(second.length, third.length))));
		float[] order = new float[count];
		if (count == 0)
			return order;

		int[] weld = weld(x, y, z, vertices);
		int[][] corners = {first, second, third};
		boolean[] usable = new boolean[count];
		double[] low = new double[count];
		double[][] middle = new double[count][3];
		double lowAll = Double.MAX_VALUE;
		double highAll = -Double.MAX_VALUE;
		for (int face = 0; face < count; face++)
		{
			usable[face] = true;
			double lowest = Double.MAX_VALUE;
			for (int corner = 0; corner < 3; corner++)
			{
				int v = corners[corner][face];
				if (v < 0 || v >= vertices)
				{
					usable[face] = false;
					break;
				}

				lowest = Math.min(lowest, -y[v]);
				middle[face][0] += x[v] / 3.0;
				middle[face][1] += y[v] / 3.0;
				middle[face][2] += z[v] / 3.0;
			}

			if (!usable[face])
				continue;

			low[face] = lowest;
			lowAll = Math.min(lowAll, lowest);
			highAll = Math.max(highAll, lowest);
		}

		if (lowAll == Double.MAX_VALUE)
		{
			Arrays.fill(order, 1f);
			return order;
		}

		int[][] touching = touching(corners, usable, weld, count, vertices);
		int[] piece = pieces(corners, usable, weld, count, vertices);
		double[] dist = new double[count];
		Arrays.fill(dist, Double.POSITIVE_INFINITY);
		Heap heap = new Heap(count);
		Map<Integer, Integer> lowestOf = new HashMap<>();
		for (int face = 0; face < count; face++)
		{
			if (!usable[face])
				continue;

			Integer have = lowestOf.get(piece[face]);
			if (have == null || low[face] < low[have])
				lowestOf.put(piece[face], face);
		}

		double band = Math.max(1e-6, (highAll - lowAll) * GROUND_BAND);
		for (int face : lowestOf.values())
		{
			if (low[face] - lowAll <= band)
			{
				dist[face] = low[face] - lowAll;
				heap.push(dist[face], face);
			}
		}

		Grown grown = new Grown(count);
		spread(heap, dist, touching, middle, grown);
		attachPieces(new Growth(piece, dist, middle, heap, touching, grown), lowestOf, usable, low, lowAll);

		double most = 0;
		for (int face = 0; face < count; face++)
		{
			if (usable[face] && dist[face] < Double.POSITIVE_INFINITY)
				most = Math.max(most, dist[face]);
		}

		for (int face = 0; face < count; face++)
		{
			if (!usable[face] || dist[face] == Double.POSITIVE_INFINITY)
				order[face] = 1f;
			else
				order[face] = most <= 0 ? 0f : (float) (dist[face] / most);
		}

		return order;
	}

	/**
	 * Works out when each triangle of a model starts to grow, like {@link #order}, but less evenly: triangles come in
	 * together as plates of mixed sizes, and each plate sets off a little early or late ({@link ShardVariety}).
	 *
	 * @param x vertex x coordinates
	 * @param y vertex y coordinates; up is negative, as in the game
	 * @param z vertex z coordinates
	 * @param first each face's first corner, as a vertex index
	 * @param second each face's second corner
	 * @param third each face's third corner
	 * @param faces how many faces to read
	 * @param seed picks the pattern; the same seed gives the same one
	 * @return for each face, when it starts, from 0 (first) to 1 (last); a face with a corner the model does not have
	 *     gets 1
	 */
	static float[] varied(float[] x, float[] y, float[] z, int[] first, int[] second, int[] third, int faces, long seed)
	{
		float[] order = order(x, y, z, first, second, third, faces);
		int vertices = Math.min(x.length, Math.min(y.length, z.length));
		int[][] corners = {first, second, third};
		boolean[] usable = new boolean[order.length];
		for (int face = 0; face < order.length; face++)
		{
			usable[face] = true;
			for (int[] corner : corners)
				usable[face] &= corner[face] >= 0 && corner[face] < vertices;
		}

		int[][] touching = touching(corners, usable, weld(x, y, z, vertices), order.length, vertices);
		return spread(ShardVariety.plates(order, touching, usable, seed));
	}

	/**
	 * Works out when each triangle starts for a creature rebuilding itself from a jar at its feet: outward from the
	 * spot on the ground under the model's middle, nearest first, straight through the air rather than over the
	 * surface, so the pieces nearest the jar come back first wherever they are.
	 *
	 * @param x vertex x coordinates
	 * @param y vertex y coordinates; up is negative, as in the game
	 * @param z vertex z coordinates
	 * @param first each face's first corner, as a vertex index
	 * @param second each face's second corner
	 * @param third each face's third corner
	 * @param faces how many faces to read
	 * @return for each face, when it starts, from 0 (nearest the jar) to 1 (farthest); a face with a corner the model
	 *     does not have gets 1
	 */
	static float[] outward(float[] x, float[] y, float[] z, int[] first, int[] second, int[] third, int faces)
	{
		double[][] middles = middles(x, y, z, new int[][] {first, second, third}, faces);
		double ground = -Double.MAX_VALUE;
		for (double[] middle : middles)
		{
			if (middle != null)
				ground = Math.max(ground, middle[3]);
		}

		double[] reach = new double[middles.length];
		for (int face = 0; face < middles.length; face++)
		{
			double[] middle = middles[face];
			reach[face] = middle == null ? Double.NaN : Math.sqrt(middle[0] * middle[0]
				+ (middle[1] - ground) * (middle[1] - ground) + middle[2] * middle[2]);
		}

		return spread(reach);
	}

	/**
	 * Works out when each triangle starts for a build that goes from the feet to the top by height alone. Played
	 * backward, it takes a creature apart from the head down.
	 *
	 * @param x vertex x coordinates
	 * @param y vertex y coordinates; up is negative, as in the game
	 * @param z vertex z coordinates
	 * @param first each face's first corner, as a vertex index
	 * @param second each face's second corner
	 * @param third each face's third corner
	 * @param faces how many faces to read
	 * @return for each face, when it starts, from 0 (lowest) to 1 (highest); a face with a corner the model does not
	 *     have gets 1
	 */
	static float[] upward(float[] x, float[] y, float[] z, int[] first, int[] second, int[] third, int faces)
	{
		double[][] middles = middles(x, y, z, new int[][] {first, second, third}, faces);
		double[] height = new double[middles.length];
		for (int face = 0; face < middles.length; face++)
			height[face] = middles[face] == null ? Double.NaN : -middles[face][1];

		return spread(height);
	}

	/**
	 * @param x vertex x coordinates
	 * @param y vertex y coordinates
	 * @param z vertex z coordinates
	 * @param corners the three corner arrays
	 * @param faces how many faces to read
	 * @return for each face the middle of its corners as x, y, z, and its lowest point's y (the largest, as up is
	 *     negative); null for a face with a corner the model does not have
	 */
	private static double[][] middles(float[] x, float[] y, float[] z, int[][] corners, int faces)
	{
		int vertices = Math.min(x.length, Math.min(y.length, z.length));
		int count = Math.max(0, Math.min(faces, Math.min(corners[0].length,
			Math.min(corners[1].length, corners[2].length))));
		double[][] middles = new double[count][];
		for (int face = 0; face < count; face++)
		{
			double[] middle = {0, 0, 0, -Double.MAX_VALUE};
			for (int corner = 0; corner < 3 && middle != null; corner++)
			{
				int v = corners[corner][face];
				if (v < 0 || v >= vertices)
				{
					middle = null;
					continue;
				}

				middle[0] += x[v] / 3.0;
				middle[1] += y[v] / 3.0;
				middle[2] += z[v] / 3.0;
				middle[3] = Math.max(middle[3], y[v]);
			}

			middles[face] = middle;
		}

		return middles;
	}

	/**
	 * Scales values to start times: the smallest starts at 0 and the largest at 1.
	 *
	 * @param values one per face; NaN for a face that is not drawn
	 * @return the start times, 1 for a face that is not drawn and 0 for all when every value is the same
	 */
	private static float[] spread(double[] values)
	{
		double least = Double.MAX_VALUE;
		double most = -Double.MAX_VALUE;
		for (double value : values)
		{
			if (Double.isNaN(value))
				continue;

			least = Math.min(least, value);
			most = Math.max(most, value);
		}

		float[] order = new float[values.length];
		for (int face = 0; face < values.length; face++)
		{
			if (Double.isNaN(values[face]))
				order[face] = 1f;
			else
				order[face] = most > least ? (float) ((values[face] - least) / (most - least)) : 0f;
		}

		return order;
	}

	/**
	 * Starts each piece that is not growing yet from its spot closest to what has grown, nearest first, until every
	 * piece grows. Past {@link #MOST_ATTACHED} pieces, each starts at its lowest triangle's height instead.
	 */
	private static void attachPieces(Growth growth, Map<Integer, Integer> lowestOf, boolean[] usable, double[] low,
		double lowAll)
	{
		int[][] samples = samples(lowestOf, growth.piece, usable, growth.dist);
		int pieces = samples.length;
		if (pieces == 0)
			return;

		if (pieces > MOST_ATTACHED)
		{
			for (int[] tried : samples)
				growth.start(tried[0], low[tried[0]] - lowAll);

			growth.spread();
			return;
		}

		int each = Math.max(1, Math.min(MOST_SAMPLES, SAMPLE_BUDGET / pieces));
		Map<Integer, Integer> indexOf = new HashMap<>();
		double[] best = new double[pieces];
		int[] bestFace = new int[pieces];
		boolean[] started = new boolean[pieces];
		for (int k = 0; k < pieces; k++)
		{
			samples[k] = Arrays.copyOf(samples[k], Math.min(samples[k].length, each));
			indexOf.put(growth.piece[samples[k][0]], k);
			best[k] = Double.POSITIVE_INFINITY;
			bestFace[k] = -1;
		}

		Heap queue = new Heap(pieces);
		int scanned = 0;
		int left = pieces;
		while (left > 0)
		{
			scanned = scan(growth, scanned, samples, started, best, bestFace, queue);
			int pick = -1;
			while (!queue.isEmpty() && pick < 0)
			{
				double cost = queue.topKey();
				int k = queue.pop();
				if (!started[k] && cost <= best[k])
					pick = k;
			}

			for (int k = 0; pick < 0 && k < pieces; k++)
				pick = started[k] ? -1 : k;

			int at = bestFace[pick] >= 0 ? bestFace[pick] : samples[pick][0];
			growth.start(at, bestFace[pick] >= 0 ? best[pick] : low[at] - lowAll);
			growth.spread();
			for (int i = scanned; i < growth.grown.size; i++)
			{
				Integer k = indexOf.get(growth.piece[growth.grown.faces[i]]);
				if (k != null && !started[k])
				{
					started[k] = true;
					left--;
				}
			}
		}
	}

	/**
	 * Picks, for each piece not growing yet, its lowest face and others spread through it.
	 *
	 * @return for each such piece, the faces to try, its lowest first
	 */
	private static int[][] samples(Map<Integer, Integer> lowestOf, int[] piece, boolean[] usable, double[] dist)
	{
		Map<Integer, Integer> sizes = new HashMap<>();
		for (int face = 0; face < piece.length; face++)
		{
			if (usable[face] && dist[face] == Double.POSITIVE_INFINITY)
				sizes.merge(piece[face], 1, Integer::sum);
		}

		Map<Integer, int[]> facesOf = new HashMap<>();
		Map<Integer, Integer> filled = new HashMap<>();
		for (int face = 0; face < piece.length; face++)
		{
			if (!usable[face] || dist[face] != Double.POSITIVE_INFINITY)
				continue;

			int p = piece[face];
			int[] list = facesOf.computeIfAbsent(p, k -> new int[sizes.get(k)]);
			list[filled.merge(p, 1, Integer::sum) - 1] = face;
		}

		int[][] picked = new int[facesOf.size()][];
		int next = 0;
		for (Map.Entry<Integer, int[]> entry : facesOf.entrySet())
		{
			int[] list = entry.getValue();
			int[] chosen = new int[Math.min(list.length, MOST_SAMPLES)];
			chosen[0] = lowestOf.get(entry.getKey());
			for (int i = 1; i < chosen.length; i++)
				chosen[i] = list[(int) ((long) i * list.length / chosen.length)];

			picked[next++] = chosen;
		}

		return picked;
	}

	/**
	 * Measures the faces grown since the last scan against every piece not growing yet, keeping each piece's cheapest
	 * start and queueing it when it got cheaper.
	 *
	 * @return how many grown faces have been scanned
	 */
	private static int scan(Growth growth, int from, int[][] samples, boolean[] started, double[] best, int[] bestFace,
		Heap queue)
	{
		int to = growth.grown.size;
		for (int k = 0; k < samples.length; k++)
		{
			if (started[k])
				continue;

			double was = best[k];
			for (int tried : samples[k])
			{
				double[] spot = growth.middle[tried];
				for (int i = from; i < to; i++)
				{
					int face = growth.grown.faces[i];
					double cost = growth.dist[face] + JUMP_COST * distance(growth.middle[face], spot);
					if (cost < best[k])
					{
						best[k] = cost;
						bestFace[k] = tried;
					}
				}
			}

			if (best[k] < was)
				queue.push(best[k], k);
		}

		return to;
	}

	private static void spread(Heap heap, double[] dist, int[][] touching, double[][] middle, Grown grown)
	{
		while (!heap.isEmpty())
		{
			double at = heap.topKey();
			int face = heap.pop();
			if (at > dist[face])
				continue;

			grown.add(face);

			for (int next : touching[face])
			{
				double reach = at + distance(middle[face], middle[next]);
				if (reach < dist[next])
				{
					dist[next] = reach;
					heap.push(reach, next);
				}
			}
		}
	}

	private static double distance(double[] a, double[] b)
	{
		double dx = a[0] - b[0];
		double dy = a[1] - b[1];
		double dz = a[2] - b[2];
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** @return for each vertex, the first vertex found at the same spot */
	private static int[] weld(float[] x, float[] y, float[] z, int vertices)
	{
		int[] weld = new int[vertices];
		Map<Long, Integer> spots = new HashMap<>();
		for (int v = 0; v < vertices; v++)
		{
			long key = ((long) Math.round(x[v]) & 0x1FFFFF) << 42 | ((long) Math.round(y[v]) & 0x1FFFFF) << 21
				| (long) Math.round(z[v]) & 0x1FFFFF;
			Integer have = spots.putIfAbsent(key, v);
			weld[v] = have == null ? v : have;
		}

		return weld;
	}

	/** @return for each face, the faces that share a corner with it */
	private static int[][] touching(int[][] corners, boolean[] usable, int[] weld, int count, int vertices)
	{
		int[] uses = new int[vertices + 1];
		for (int face = 0; face < count; face++)
		{
			if (!usable[face])
				continue;

			for (int corner = 0; corner < 3; corner++)
				uses[weld[corners[corner][face]] + 1]++;
		}

		for (int v = 0; v < vertices; v++)
			uses[v + 1] += uses[v];

		int[] facesAt = new int[uses[vertices]];
		int[] filled = Arrays.copyOf(uses, vertices);
		for (int face = 0; face < count; face++)
		{
			if (!usable[face])
				continue;

			for (int corner = 0; corner < 3; corner++)
				facesAt[filled[weld[corners[corner][face]]]++] = face;
		}

		int[][] touching = new int[count][];
		int[] marks = new int[count];
		Arrays.fill(marks, -1);
		int[] buffer = new int[count];
		for (int face = 0; face < count; face++)
		{
			if (!usable[face])
			{
				touching[face] = new int[0];
				continue;
			}

			int found = 0;
			for (int corner = 0; corner < 3; corner++)
			{
				int v = weld[corners[corner][face]];
				for (int i = uses[v]; i < uses[v + 1]; i++)
				{
					int other = facesAt[i];
					if (other != face && marks[other] != face)
					{
						marks[other] = face;
						buffer[found++] = other;
					}
				}
			}

			touching[face] = Arrays.copyOf(buffer, found);
		}

		return touching;
	}

	/** @return for each face, a number shared by every face of the same piece */
	private static int[] pieces(int[][] corners, boolean[] usable, int[] weld, int count, int vertices)
	{
		int[] parent = new int[vertices];
		for (int v = 0; v < vertices; v++)
			parent[v] = v;

		for (int face = 0; face < count; face++)
		{
			if (!usable[face])
				continue;

			int a = root(parent, weld[corners[0][face]]);
			int b = root(parent, weld[corners[1][face]]);
			int c = root(parent, weld[corners[2][face]]);
			parent[b] = a;
			parent[root(parent, c)] = a;
		}

		int[] piece = new int[count];
		for (int face = 0; face < count; face++)
			piece[face] = usable[face] ? root(parent, weld[corners[0][face]]) : -1;

		return piece;
	}

	private static int root(int[] parent, int v)
	{
		int r = v;
		while (parent[r] != r)
			r = parent[r];

		while (parent[v] != r)
		{
			int next = parent[v];
			parent[v] = r;
			v = next;
		}

		return r;
	}

	/** The faces that have started growing, in the order they started. */
	private static final class Grown
	{
		private final int[] faces;
		private final boolean[] seen;
		private int size;

		private Grown(int count)
		{
			faces = new int[count];
			seen = new boolean[count];
		}

		private void add(int face)
		{
			if (seen[face])
				return;

			seen[face] = true;
			faces[size++] = face;
		}
	}

	/** What spreading growth over a model works with. */
	private static final class Growth
	{
		private final int[] piece;
		private final double[] dist;
		private final double[][] middle;
		private final Heap heap;
		private final int[][] touching;
		private final Grown grown;

		private Growth(int[] piece, double[] dist, double[][] middle, Heap heap, int[][] touching, Grown grown)
		{
			this.piece = piece;
			this.dist = dist;
			this.middle = middle;
			this.heap = heap;
			this.touching = touching;
			this.grown = grown;
		}

		private void start(int face, double at)
		{
			if (at < dist[face])
			{
				dist[face] = at;
				heap.push(at, face);
			}
		}

		private void spread()
		{
			ModelAssembly.spread(heap, dist, touching, middle, grown);
		}
	}

	/** A small priority queue of faces by distance, nearest first. */
	private static final class Heap
	{
		private double[] keys;
		private int[] values;
		private int size;

		private Heap(int capacity)
		{
			keys = new double[Math.max(16, capacity)];
			values = new int[keys.length];
		}

		private boolean isEmpty()
		{
			return size == 0;
		}

		private double topKey()
		{
			return keys[0];
		}

		private void push(double key, int value)
		{
			if (size == keys.length)
			{
				keys = Arrays.copyOf(keys, size * 2);
				values = Arrays.copyOf(values, size * 2);
			}

			int i = size++;
			while (i > 0)
			{
				int up = (i - 1) / 2;
				if (keys[up] <= key)
					break;

				keys[i] = keys[up];
				values[i] = values[up];
				i = up;
			}

			keys[i] = key;
			values[i] = value;
		}

		private int pop()
		{
			int top = values[0];
			size--;
			if (size == 0)
				return top;

			double key = keys[size];
			int value = values[size];
			int i = 0;
			while (true)
			{
				int child = 2 * i + 1;
				if (child >= size)
					break;

				if (child + 1 < size && keys[child + 1] < keys[child])
					child++;

				if (keys[child] >= key)
					break;

				keys[i] = keys[child];
				values[i] = values[child];
				i = child;
			}

			keys[i] = key;
			values[i] = value;
			return top;
		}
	}
}
