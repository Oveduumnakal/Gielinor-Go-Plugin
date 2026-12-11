/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;

/**
 * Builds a city's badge as a brilliant-cut stone for the jar renderer: a ring of facets round a flat table, the city's
 * emblem on the table with a shadow under it, and two glints. A badge not yet earned is grey with no glints, and a
 * rematch winner's is gold all over. Holds no RuneLite types.
 */
final class BadgeShapes
{
	/** How far out the ring of corners between the edge and the table lies, as a part of an edge's middle. */
	private static final double MIDDLE = 0.78;

	/** The size of the flat table against the whole stone. */
	private static final double TABLE = 0.6;

	/** The size the emblems are drawn at. */
	private static final double EMBLEM = 0.72;

	/** How much a facet facing the light is brightened. */
	private static final double SHADING = 0.45;

	private static final Color SHADOW = new Color(0x241C28);
	private static final Color GOLD_DARK = new Color(0x8A5A0C);
	private static final Color GOLD_MID = new Color(0xE0AC2C);
	private static final Color GOLD_LIGHT = new Color(0xFFF3B8);

	private BadgeShapes()
	{
	}

	/**
	 * Builds one badge.
	 *
	 * @param design the city's badge
	 * @param look how far it is earned: locked, the plain sigil or the gold one
	 * @return the model
	 */
	static JarModel build(CityBadges.Design design, BattleBlock.Sigil look)
	{
		JarModel badge = new JarModel();
		Color color = design.color();
		double[][] rim = design.frame().outline();
		int n = rim.length;
		double[][] table = new double[n][];
		double[][] middle = new double[n][];
		for (int i = 0; i < n; i++)
		{
			double[] a = rim[i];
			double[] b = rim[(i + 1) % n];
			table[i] = new double[] {a[0] * TABLE, a[1] * TABLE};
			middle[i] = new double[] {(a[0] + b[0]) * MIDDLE / 2, (a[1] + b[1]) * MIDDLE / 2};
		}

		for (int i = 0; i < n; i++)
		{
			int next = (i + 1) % n;
			int before = (i + n - 1) % n;
			facet(badge, look, color, -0.22, rim[i], rim[next], middle[i]);
			facet(badge, look, color, 0.16, rim[i], middle[i], table[i], middle[before]);
			facet(badge, look, color, -0.04, table[i], table[next], middle[i]);
		}

		face(badge, look, brighter(color, 1.1), 2, table);
		for (BadgeParts.Part part : design.emblem())
			face(badge, look, SHADOW, 3, placed(part, 1.8, -2.4));

		int order = 4;
		for (BadgeParts.Part part : design.emblem())
			face(badge, look, part.color(), order++, placed(part, 0, 0));

		if (look != BattleBlock.Sigil.LOCKED)
		{
			glint(badge, look, corner(rim, -1, 1), 13, order);
			glint(badge, look, corner(rim, 1, -1), 7, order);
		}

		return badge;
	}

	private static double[][] placed(BadgeParts.Part part, double right, double up)
	{
		double[][] outline = part.outline();
		double[][] out = new double[outline.length][];
		for (int i = 0; i < out.length; i++)
			out[i] = new double[] {outline[i][0] * EMBLEM + right, outline[i][1] * EMBLEM + up};

		return out;
	}

	/** Adds a facet of the ring, lighter when it faces up and to the left. */
	private static void facet(JarModel badge, BattleBlock.Sigil look, Color color, double turn, double[]... corners)
	{
		double x = 0;
		double y = 0;
		for (double[] corner : corners)
		{
			x += corner[0] / corners.length;
			y += corner[1] / corners.length;
		}

		double lit = (x * -0.61 + y * 0.79) / Math.max(1, Math.hypot(x, y));
		face(badge, look, brighter(color, 1 + SHADING * lit + turn), 1, corners);
	}

	/** Finds the corner of the rim furthest toward one side. */
	private static double[] corner(double[][] rim, int right, int up)
	{
		double[] best = rim[0];
		for (double[] at : rim)
		{
			if (at[0] * right + at[1] * up > best[0] * right + best[1] * up)
				best = at;
		}

		return best;
	}

	private static void glint(JarModel badge, BattleBlock.Sigil look, double[] corner, double radius, int order)
	{
		BadgeParts.Part sparkle = BadgeParts.star(Color.WHITE, corner[0] * 0.72, corner[1] * 0.72, radius,
			radius * 0.2, 4);
		face(badge, look, sparkle.color(), order, sparkle.outline());
	}

	private static void face(JarModel badge, BattleBlock.Sigil look, Color color, int order, double[][] corners)
	{
		double[][] points = new double[corners.length][];
		for (int i = 0; i < corners.length; i++)
			points[i] = new double[] {corners[i][0], corners[i][1], 0};

		badge.faces().add(new JarModel.Face(JarModel.Layer.CONTENT, toned(color, look), order, 0, points));
	}

	private static Color brighter(Color c, double factor)
	{
		if (factor > 1)
			return blend(c, Color.WHITE, factor - 1);

		return blend(Color.BLACK, c, factor);
	}

	private static Color toned(Color c, BattleBlock.Sigil look)
	{
		double light = (0.3 * c.getRed() + 0.59 * c.getGreen() + 0.11 * c.getBlue()) / 255;
		if (look == BattleBlock.Sigil.LOCKED)
		{
			int grey = (int) (60 + 110 * light);
			return new Color(grey, grey, grey + 6);
		}

		if (look != BattleBlock.Sigil.GOLD)
			return c;

		if (light < 0.55)
			return blend(GOLD_DARK, GOLD_MID, light / 0.55);

		return blend(GOLD_MID, GOLD_LIGHT, (light - 0.55) / 0.45);
	}

	private static Color blend(Color from, Color to, double amount)
	{
		double t = Math.max(0, Math.min(1, amount));
		return new Color((int) (from.getRed() + (to.getRed() - from.getRed()) * t),
			(int) (from.getGreen() + (to.getGreen() - from.getGreen()) * t),
			(int) (from.getBlue() + (to.getBlue() - from.getBlue()) * t));
	}
}
