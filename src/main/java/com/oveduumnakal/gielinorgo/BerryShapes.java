/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.List;

/**
 * What each berry looks like, in the same style as the jars and bag items: solid shapes with a painted highlight,
 * drawn by {@link JarRenderer}. The colours follow the OSRS berries. Most hang in threes from a stem under two leaves;
 * Dwellberries rest on their leaves. Each berry has a dark edge, so the three stay apart even when drawn small. The
 * berries are cut much finer than a jar, so they read as smooth fruit. Holds no RuneLite types.
 */
final class BerryShapes
{
	/** The berries and their colours: the fruit, the stem and the leaves. */
	enum Berry
	{
		RED(0xD22E1E, 0x6B4A0C, 0x1F6B22),
		CADAVA(0xD81FBC, 0x6B4A0C, 0x1F6B22),
		DWELL(0x58C4FF, 0x1F6B22, 0x1F6B22),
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

	/** How many pieces go round a berry, and how many from its bottom to its top. */
	private static final int AROUND = 36;
	private static final int UP = 18;

	/** How far a berry's dark edge reaches past it, in the jar's units. */
	private static final double EDGE_WIDE = 3.2;
	private static final Color EDGE = new Color(0x231C18);

	private static final double[] LIGHT = {-0.46, 0.60, 0.65};

	/** Each hanging berry as x, height, z and radius, the farthest first. */
	private static final double[][] HANGING = {{29, 37, -8, 22}, {-27, 44, 0, 23}, {2, 21, 14, 22}};

	/** Each resting Dwellberry, likewise. */
	private static final double[][] RESTING = {{10, 76, -6, 22}, {-24, 43, 2, 23}, {19, 29, 14, 23}};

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
			fruit(faces, places[i], berry.fruit, 2 + 2 * i);

		return model;
	}

	/** Adds one berry as its dark edge, then the ball over it, then its highlight. */
	private static void fruit(List<JarModel.Face> faces, double[] at, Color color, int order)
	{
		double r = at[3];
		double[][] edge = new double[AROUND][];
		for (int i = 0; i < AROUND; i++)
		{
			double angle = i * 2 * Math.PI / AROUND;
			edge[i] = new double[] {at[0] + Math.sin(angle) * (r + EDGE_WIDE),
				at[1] + Math.cos(angle) * (r + EDGE_WIDE) - JarLathe.PIVOT, at[2]};
		}

		faces.add(new JarModel.Face(JarModel.Layer.CONTENT, EDGE, order, 0, edge));
		for (int up = 0; up < UP; up++)
		{
			for (int side = 0; side < AROUND; side++)
			{
				double[][] corners = {ball(up, side), ball(up, side + 1), ball(up + 1, side + 1), ball(up + 1, side)};
				double[] middle = ball(up + 0.5, side + 0.5);
				double lit = Math.max(0, middle[0] * LIGHT[0] + middle[1] * LIGHT[1] + middle[2] * LIGHT[2]);
				double[][] points = new double[corners.length][];
				for (int i = 0; i < points.length; i++)
				{
					points[i] = new double[] {at[0] + corners[i][0] * r, at[1] + corners[i][1] * r - JarLathe.PIVOT,
						at[2] + corners[i][2] * r};
				}

				faces.add(new JarModel.Face(JarModel.Layer.CONTENT, scaled(color, 0.62 + 0.52 * lit), order + 1, 0,
					points));
			}
		}

		glint(faces, at);
	}

	/** @return the point of a ball of radius 1 that lies so many pieces up from the bottom and round from the front */
	private static double[] ball(double up, double side)
	{
		double high = Math.PI * (up / UP - 0.5);
		double round = side * 2 * Math.PI / AROUND;
		return new double[] {Math.cos(high) * Math.sin(round), Math.sin(high), Math.cos(high) * Math.cos(round)};
	}

	/** One soft oval highlight, up and to the left. */
	private static void glint(List<JarModel.Face> faces, double[] at)
	{
		double[][] points = new double[AROUND][];
		for (int i = 0; i < AROUND; i++)
		{
			double angle = i * 2 * Math.PI / AROUND;
			double along = Math.cos(angle) * 0.26;
			double across = Math.sin(angle) * 0.15;
			double x = -0.38 + along * 0.71 - across * 0.71;
			double y = 0.40 + along * 0.71 + across * 0.71;
			points[i] = new double[] {at[0] + x * at[3], at[1] + y * at[3] - JarLathe.PIVOT, at[2] + at[3] * 0.9};
		}

		faces.add(new JarModel.Face(JarModel.Layer.SHINE, new Color(255, 255, 255, 150), 0, 0, points));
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
