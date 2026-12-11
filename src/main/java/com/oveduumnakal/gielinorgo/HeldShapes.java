/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * What each held item looks like, in the same style as the jars and bag items: turned, faceted shapes with painted
 * highlights, drawn by {@link JarRenderer}. Berries come from {@link BerryShapes}. Holds no RuneLite types.
 */
final class HeldShapes
{
	private static final Color STEEL = new Color(0xB4BEC7);
	private static final Color IRON = new Color(0x6E747C);
	private static final Color STONE = new Color(0x9A9488);
	private static final Color WOOD = new Color(0x966E46);
	private static final Color GOLD = new Color(0xE0B038);

	private static final double[][] WEIGHT = {{0, 8}, {38, 8}, {46, 22}, {40, 62}, {30, 72}, {0, 72}};
	private static final double[][] BOWL = {{0, 14}, {24, 14}, {40, 26}, {50, 46}, {52, 56}, {45, 58}};
	private static final double[][] STEW = {{45, 54}, {30, 60}, {0, 62}};
	private static final double[][] SACK = {{0, 4}, {34, 5}, {47, 20}, {47, 38}, {34, 60}, {16, 72}};
	private static final double[][] SACK_TIE = {{16, 71}, {20, 74}, {20, 79}, {15, 81}};
	private static final double[][] SACK_TOP = {{14, 80}, {27, 98}, {18, 96}, {0, 90}};

	private HeldShapes()
	{
	}

	/**
	 * Builds one held item.
	 *
	 * @param item which item
	 * @return the model
	 */
	static JarModel build(HeldItem item)
	{
		if (item.berry() != null)
			return BerryShapes.build(item.berry());

		JarModel model = new JarModel();
		List<JarModel.Face> faces = model.faces();
		switch (item)
		{
			case HONING_STEEL:
				honingSteel(faces);
				break;

			case WHETSTONE:
				whetstone(faces);
				break;

			case MAUL_WEIGHT:
				maulWeight(faces);
				break;

			case FLETCHING_KIT:
				arrows(faces);
				break;

			case RUNE_POUCH:
				runePouch(faces);
				break;

			case COOKED_MEAL:
				meal(faces);
				break;

			default:
				charm(faces);
				break;
		}

		return model;
	}

	private static void honingSteel(List<JarModel.Face> faces)
	{
		rod(faces, new double[] {-18, 36}, new double[] {48, 108}, 15, STEEL, 0);
		rod(faces, new double[] {-48, 3}, new double[] {-18, 36}, 19, WOOD, 1);
		rod(faces, new double[] {-30, 40}, new double[] {-6, 18}, 9, GOLD, 2);
		glint(faces, new double[][] {{-2, 58}, {30, 93}, {27, 95}, {-5, 61}}, 210);
	}

	private static void whetstone(List<JarModel.Face> faces)
	{
		flat(faces, new double[][] {{-54, 40}, {26, 72}, {54, 58}, {-26, 24}}, scaled(STONE, 1.22), 0);
		flat(faces, new double[][] {{-54, 40}, {-26, 24}, {-26, 4}, {-54, 20}}, scaled(STONE, 0.62), 0);
		flat(faces, new double[][] {{-26, 24}, {54, 58}, {54, 38}, {-26, 4}}, scaled(STONE, 0.9), 0);
		flat(faces, new double[][] {{-18, 14}, {46, 41}, {46, 47}, {-18, 20}}, new Color(0x7E5A3A), 1);
		spark(faces, new double[] {24, 92}, 16);
		spark(faces, new double[] {46, 78}, 9);
		glint(faces, new double[][] {{-42, 41}, {4, 59}, {10, 57}, {-36, 39}}, 200);
	}

	private static void maulWeight(List<JarModel.Face> faces)
	{
		rod(faces, new double[] {-22, 68}, new double[] {-14, 100}, 11, IRON, 0);
		rod(faces, new double[] {22, 68}, new double[] {14, 100}, 11, IRON, 0);
		rod(faces, new double[] {-19, 99}, new double[] {19, 99}, 12, IRON, 1);
		turned(faces, WEIGHT, IRON, 2);
		glint(faces, new double[][] {{-31, 24}, {-22, 20}, {-20, 54}, {-27, 58}}, 190);
		glint(faces, new double[][] {{-30, 12}, {-21, 11}, {-21, 17}, {-29, 18}}, 160);
	}

	private static void arrows(List<JarModel.Face> faces)
	{
		double[][][] shafts = {{{-14, 6}, {-40, 94}}, {{14, 6}, {40, 94}}, {{0, 4}, {0, 106}}};
		Color[] feathers = {new Color(0xE8E2D4), new Color(0xE8E2D4), new Color(0xC8382C)};
		for (int i = 0; i < shafts.length; i++)
		{
			double[] low = shafts[i][0];
			double[] high = shafts[i][1];
			double length = Math.hypot(high[0] - low[0], high[1] - low[1]);
			double ux = (high[0] - low[0]) / length;
			double uy = (high[1] - low[1]) / length;
			int order = i * 3;
			rod(faces, low, high, 7, WOOD, order);
			flat(faces, new double[][] {along(low, ux, uy, 2, 15), along(low, ux, uy, 26, 3),
				along(low, ux, uy, 8, 0), along(low, ux, uy, 26, -3), along(low, ux, uy, 2, -15)},
				feathers[i], order + 1);
			flat(faces, new double[][] {along(high, ux, uy, 15, 0), along(high, ux, uy, -6, 11),
				along(high, ux, uy, 0, 0)}, scaled(STEEL, 1.15), order + 2);
			flat(faces, new double[][] {along(high, ux, uy, 15, 0), along(high, ux, uy, 0, 0),
				along(high, ux, uy, -6, -11)}, scaled(STEEL, 0.75), order + 2);
		}

		rod(faces, new double[] {-18, 36}, new double[] {18, 36}, 11, new Color(0x4E7A34), 9);
	}

	private static void runePouch(List<JarModel.Face> faces)
	{
		Color cloth = new Color(0x74508E);
		turned(faces, SACK_TOP, scaled(cloth, 0.9), 0);
		turned(faces, SACK, cloth, 1);
		turned(faces, SACK_TIE, GOLD, 2);
		flat(faces, new double[][] {{0, 52}, {17, 33}, {0, 14}, {-17, 33}}, new Color(0xE6F0FA), 3);
		flat(faces, new double[][] {{0, 44}, {10, 33}, {0, 22}, {-10, 33}}, new Color(0x2E86E0), 4);
		glint(faces, new double[][] {{-35, 22}, {-28, 19}, {-25, 46}, {-31, 48}}, 170);
	}

	private static void meal(List<JarModel.Face> faces)
	{
		turned(faces, BOWL, WOOD, 0);
		turned(faces, STEW, new Color(0xB4641E), 1);
		chunk(faces, new double[] {-18, 64, 8}, 12, new Color(0xE8801E), 2);
		chunk(faces, new double[] {16, 63, -6}, 13, new Color(0xE8D090), 2);
		chunk(faces, new double[] {4, 62, 16}, 11, new Color(0x7A3A22), 3);
		glint(faces, new double[][] {{-14, 82}, {-8, 92}, {-14, 104}, {-8, 112}, {-18, 104}, {-13, 94}, {-19, 84}},
			170);
		glint(faces, new double[][] {{12, 80}, {18, 90}, {12, 100}, {17, 106}, {7, 100}, {13, 90}, {7, 82}}, 130);
		glint(faces, new double[][] {{-38, 36}, {-29, 27}, {-27, 36}, {-37, 47}}, 150);
	}

	private static void charm(List<JarModel.Face> faces)
	{
		rod(faces, new double[] {-40, 114}, new double[] {0, 74}, 7, GOLD, 0);
		rod(faces, new double[] {40, 114}, new double[] {0, 74}, 7, GOLD, 0);
		flat(faces, new double[][] {{-12, 76}, {12, 76}, {36, 52}, {36, 28}, {12, 4}, {-12, 4}, {-36, 28}, {-36, 52}},
			GOLD, 1);
		Color gem = new Color(0x2EB45A);
		double[][] rim = {{-9, 66}, {9, 66}, {26, 49}, {26, 31}, {9, 14}, {-9, 14}, {-26, 31}, {-26, 49}};
		double[] shades = {1.35, 1.1, 0.9, 0.7, 0.6, 0.75, 1.0, 1.25};
		for (int i = 0; i < rim.length; i++)
			flat(faces, new double[][] {rim[i], rim[(i + 1) % rim.length], {0, 40}}, scaled(gem, shades[i]), 2);

		glint(faces, new double[][] {{-18, 47}, {-8, 59}, {-4, 54}, {-14, 43}}, 220);
	}

	private static double[] along(double[] from, double ux, double uy, double forward, double side)
	{
		return new double[] {from[0] + ux * forward - uy * side, from[1] + uy * forward + ux * side};
	}

	/** A straight bar with a light half and a dark half, which reads as round. */
	private static void rod(List<JarModel.Face> faces, double[] from, double[] to, double width, Color color,
		int order)
	{
		double length = Math.max(1e-6, Math.hypot(to[0] - from[0], to[1] - from[1]));
		double ux = (to[0] - from[0]) / length;
		double uy = (to[1] - from[1]) / length;
		double half = width / 2;
		flat(faces, new double[][] {along(from, ux, uy, 0, half), along(from, ux, uy, length, half), to, from},
			scaled(color, 1.15), order);
		flat(faces, new double[][] {from, to, along(from, ux, uy, length, -half), along(from, ux, uy, 0, -half)},
			scaled(color, 0.72), order);
	}

	/** A shape turned round the middle, lit face by face. */
	private static void turned(List<JarModel.Face> faces, double[][] profile, Color color, int order)
	{
		List<JarModel.Face> round = new ArrayList<>();
		JarLathe.lathe(round, profile, JarModel.Layer.CONTENT, color, order);
		for (int i = 0; i < round.size(); i++)
		{
			double angle = (i % JarLathe.SIDES) * 2 * Math.PI / JarLathe.SIDES;
			double lit = Math.max(0, -0.46 * Math.sin(angle) + 0.65 * Math.cos(angle));
			faces.add(new JarModel.Face(JarModel.Layer.CONTENT, scaled(color, 0.68 + 0.5 * lit), order, 0,
				round.get(i).points()));
		}
	}

	private static void chunk(List<JarModel.Face> faces, double[] at, double size, Color color, int order)
	{
		List<JarModel.Face> cut = new ArrayList<>();
		JarLathe.gem(cut, at, new double[] {size, size * 0.8, size}, 0.4, color);
		for (int i = 0; i < cut.size(); i++)
		{
			faces.add(new JarModel.Face(JarModel.Layer.CONTENT, scaled(color, i % 2 == 0 ? 1.12 : 0.82), order, 0,
				cut.get(i).points()));
		}
	}

	private static void spark(List<JarModel.Face> faces, double[] at, double size)
	{
		double thin = size * 0.24;
		flat(faces, new double[][] {{at[0], at[1] + size}, {at[0] + thin, at[1] + thin}, {at[0] + size, at[1]},
			{at[0] + thin, at[1] - thin}, {at[0], at[1] - size}, {at[0] - thin, at[1] - thin}, {at[0] - size, at[1]},
			{at[0] - thin, at[1] + thin}}, new Color(0xFFE07A), 2);
	}

	private static void flat(List<JarModel.Face> faces, double[][] outline, Color color, int order)
	{
		double[][] points = new double[outline.length][];
		for (int i = 0; i < points.length; i++)
			points[i] = new double[] {outline[i][0], outline[i][1] - JarLathe.PIVOT, 0};

		faces.add(new JarModel.Face(JarModel.Layer.CONTENT, color, order, 0, points));
	}

	private static void glint(List<JarModel.Face> faces, double[][] outline, int alpha)
	{
		double[][] points = new double[outline.length][];
		for (int i = 0; i < points.length; i++)
			points[i] = new double[] {outline[i][0], outline[i][1] - JarLathe.PIVOT, 20};

		faces.add(new JarModel.Face(JarModel.Layer.SHINE, new Color(255, 255, 255, alpha), 0, 0, points));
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
