/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * What each berry looks like, in the same style as the jars and bag items: turned, faceted shapes with painted
 * highlights, drawn by {@link JarRenderer}. The colours follow the OSRS berries. Most hang in threes from a stem under
 * two leaves; Dwellberries rest on their leaves. Holds no RuneLite types.
 */
final class BerryShapes
{
	/** The berries and their colours: the fruit, the stem and the leaves. */
	enum Berry
	{
		RED(0xD22E1E, 0x6B4A0C, 0x1F6B22),
		CADAVA(0xD81FBC, 0x6B4A0C, 0x1F6B22),
		DWELL(0x2288E6, 0x1F6B22, 0x1F6B22),
		JANGER(0x98AC16, 0x6E6A0E, 0x1F6B22),
		WHITE(0xE6DEDE, 0x6B4A0C, 0x1F6B22),
		POISON_IVY(0xD8B478, 0x2A7A1E, 0x4E9446);

		private final Color fruit;
		private final Color stem;
		private final Color leaf;

		Berry(int fruit, int stem, int leaf)
		{
			this.fruit = new Color(fruit);
			this.stem = new Color(stem);
			this.leaf = new Color(leaf);
		}
	}

	/** The outline of a berry of radius 1, as pairs of radius and height from its middle. */
	private static final double[][] ROUND = {{0, -1}, {0.56, -0.86}, {0.93, -0.45}, {1, 0.08}, {0.84, 0.58},
		{0.46, 0.9}, {0, 0.97}};

	private static final double[] LIGHT = {-0.46, 0.60, 0.65};

	/** Each hanging berry as x, height, z and radius, the farthest first. */
	private static final double[][] HANGING = {{29, 37, -8, 22}, {-27, 44, 0, 23}, {2, 21, 14, 22}};

	/** Each resting Dwellberry, likewise. */
	private static final double[][] RESTING = {{12, 70, -6, 22}, {-16, 39, 2, 23}, {15, 28, 14, 23}};

	/** The two top leaves of a hanging cluster, each as a light half and a dark half. */
	private static final double[][][] TOP_LEAVES = {
		{{14, 108}, {-6, 122}, {-24, 122}, {-48, 108}},
		{{14, 108}, {-48, 108}, {-22, 99}, {-4, 99}},
		{{14, 108}, {35, 103}, {56, 80}},
		{{14, 108}, {56, 80}, {35, 84}, {19, 89}}};

	/** The three leaves under the Dwellberries, likewise. */
	private static final double[][][] BASE_LEAVES = {
		{{38, 22}, {-8, 38}, {-42, 26}, {-60, 12}},
		{{38, 22}, {-60, 12}, {-34, 6}, {-6, 2}},
		{{32, 30}, {14, 66}, {30, 102}, {44, 120}},
		{{32, 30}, {44, 120}, {50, 118}, {42, 84}, {44, 36}},
		{{40, 24}, {50, 44}, {44, 6}},
		{{50, 44}, {62, 2}, {44, 6}}};

	private BerryShapes()
	{
	}

	/**
	 * Builds one berry.
	 *
	 * @param berry which berry
	 * @return the model
	 */
	static JarModel build(Berry berry)
	{
		JarModel model = new JarModel();
		List<JarModel.Face> faces = model.faces();
		boolean resting = berry == Berry.DWELL;
		double[][][] leaves = resting ? BASE_LEAVES : TOP_LEAVES;
		if (!resting)
		{
			stem(faces, berry.stem, new double[] {8, 82}, new double[] {14, 108}, 6.0);
			stem(faces, berry.stem, new double[] {8, 84}, new double[] {29, 42}, 4.5);
			stem(faces, berry.stem, new double[] {8, 84}, new double[] {-8, 64}, 4.5);
			stem(faces, berry.stem, new double[] {-8, 65}, new double[] {-27, 48}, 4.0);
			stem(faces, berry.stem, new double[] {-8, 65}, new double[] {2, 28}, 4.0);
		}

		for (int i = 0; i < leaves.length; i++)
			flat(faces, leaves[i], -12, i % 2 == 0 ? berry.leaf : scaled(berry.leaf, 0.72), 1);

		double[][] places = resting ? RESTING : HANGING;
		for (int i = 0; i < places.length; i++)
			fruit(faces, places[i], berry.fruit, 2 + i);

		return model;
	}

	private static void fruit(List<JarModel.Face> faces, double[] at, Color color, int order)
	{
		double r = at[3];
		double[][] profile = new double[ROUND.length][];
		for (int i = 0; i < profile.length; i++)
			profile[i] = new double[] {ROUND[i][0] * r, ROUND[i][1] * r + JarLathe.PIVOT};

		List<JarModel.Face> turned = new ArrayList<>();
		JarLathe.lathe(turned, profile, JarModel.Layer.CONTENT, color, order);
		for (JarModel.Face face : turned)
		{
			double[][] points = new double[face.points().length][];
			double[] middle = new double[3];
			for (int i = 0; i < points.length; i++)
			{
				double[] p = face.points()[i];
				points[i] = new double[] {p[0] + at[0], p[1] + at[1] - JarLathe.PIVOT, p[2] + at[2]};
				for (int k = 0; k < 3; k++)
					middle[k] += p[k] / points.length;
			}

			double length = Math.max(1e-6, Math.sqrt(middle[0] * middle[0] + middle[1] * middle[1]
				+ middle[2] * middle[2]));
			double lit = Math.max(0, (middle[0] * LIGHT[0] + middle[1] * LIGHT[1] + middle[2] * LIGHT[2]) / length);
			faces.add(new JarModel.Face(JarModel.Layer.CONTENT, scaled(color, 0.55 + 0.58 * lit), order, 0, points));
		}

		glint(faces, at, new double[][] {{-0.60, 0.20}, {-0.46, 0.52}, {-0.20, 0.60}, {-0.26, 0.40}, {-0.42, 0.18}},
			200);
		glint(faces, at, new double[][] {{-0.56, -0.12}, {-0.42, -0.10}, {-0.44, 0.04}, {-0.58, 0.02}}, 150);
	}

	private static void glint(List<JarModel.Face> faces, double[] at, double[][] outline, int alpha)
	{
		double[][] points = new double[outline.length][];
		for (int i = 0; i < points.length; i++)
		{
			points[i] = new double[] {at[0] + outline[i][0] * at[3], at[1] + outline[i][1] * at[3] - JarLathe.PIVOT,
				at[2] + at[3] * 0.9};
		}

		faces.add(new JarModel.Face(JarModel.Layer.SHINE, new Color(255, 255, 255, alpha), 0, 0, points));
	}

	private static void stem(List<JarModel.Face> faces, Color color, double[] from, double[] to, double width)
	{
		double dx = to[0] - from[0];
		double dy = to[1] - from[1];
		double length = Math.max(1e-6, Math.hypot(dx, dy));
		double ax = -dy / length * width / 2;
		double ay = dx / length * width / 2;
		flat(faces, new double[][] {{from[0] + ax, from[1] + ay}, {to[0] + ax, to[1] + ay}, {to[0], to[1]},
			{from[0], from[1]}}, -14, color, 0);
		flat(faces, new double[][] {{from[0], from[1]}, {to[0], to[1]}, {to[0] - ax, to[1] - ay},
			{from[0] - ax, from[1] - ay}}, -14, scaled(color, 0.72), 0);
	}

	private static void flat(List<JarModel.Face> faces, double[][] outline, double depth, Color color, int order)
	{
		double[][] points = new double[outline.length][];
		for (int i = 0; i < points.length; i++)
			points[i] = new double[] {outline[i][0], outline[i][1] - JarLathe.PIVOT, depth};

		faces.add(new JarModel.Face(JarModel.Layer.CONTENT, color, order, 0, points));
	}

	private static Color scaled(Color color, double factor)
	{
		return new Color(clamp(color.getRed() * factor), clamp(color.getGreen() * factor),
			clamp(color.getBlue() * factor));
	}

	private static int clamp(double value)
	{
		return (int) Math.max(0, Math.min(255, value));
	}
}
