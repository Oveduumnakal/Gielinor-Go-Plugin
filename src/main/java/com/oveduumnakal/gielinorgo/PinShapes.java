/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * What the pin looks like, in the same style as the jars and bag items: a faceted push pin with a steel needle and a
 * painted highlight, gold when pinned and grey when not. The design is the one approved on issue #539. Holds no
 * RuneLite types.
 */
final class PinShapes
{
	private static final Color GOLD = new Color(0xF2A71B);
	private static final Color GREY = new Color(0x8C8C8C);
	private static final Color STEEL = new Color(0xC4CED7);

	/** The pin from its point up, each part as pairs of radius and height. */
	private static final double[][] NEEDLE = {{0, -14}, {7, 8}, {7, 44}};
	private static final double[][] COLLAR = {{0, 38}, {37, 38}, {42, 46}, {34, 55}, {0, 55}};
	private static final double[][] WAIST = {{25, 54}, {19, 68}, {23, 86}};
	private static final double[][] CAP = {{0, 84}, {34, 84}, {38, 95}, {30, 106}, {0, 110}};

	/** The highlight on the cap, as distance right of the middle and height, and how far forward it lies. */
	private static final double[][] SHINE = {{-27, 92}, {-17, 102}, {-6, 101}, {-18, 91}};
	private static final double SHINE_FORWARD = 40;

	private PinShapes()
	{
	}

	/**
	 * Builds the pin.
	 *
	 * @param pinned whether it is the gold pin of a pinned thing
	 * @return the model, standing upright
	 */
	static JarModel build(boolean pinned)
	{
		Color body = pinned ? GOLD : GREY;
		JarModel pin = new JarModel();
		List<JarModel.Face> faces = pin.faces();
		turned(faces, NEEDLE, STEEL, 0);
		turned(faces, COLLAR, body, 1);
		turned(faces, WAIST, body.darker(), 2);
		turned(faces, CAP, body, 3);

		double[][] shine = new double[SHINE.length][];
		for (int i = 0; i < shine.length; i++)
			shine[i] = new double[] {SHINE[i][0], SHINE[i][1] - JarLathe.PIVOT, SHINE_FORWARD};

		faces.add(new JarModel.Face(JarModel.Layer.SHINE, new Color(255, 255, 255, 210), 0, 0, shine));
		return pin;
	}

	/** A shape turned round the middle, lit face by face. */
	private static void turned(List<JarModel.Face> faces, double[][] profile, Color color, int order)
	{
		List<JarModel.Face> round = new ArrayList<>();
		JarLathe.lathe(round, profile, JarModel.Layer.CONTENT, color, order);
		for (int i = 0; i < round.size(); i++)
		{
			double angle = (i % JarLathe.SIDES) * 2 * Math.PI / JarLathe.SIDES;
			double lit = 0.72 + 0.55 * Math.max(0, -0.46 * Math.sin(angle) + 0.65 * Math.cos(angle));
			Color shaded = new Color(channel(color.getRed() * lit), channel(color.getGreen() * lit),
				channel(color.getBlue() * lit));
			faces.add(new JarModel.Face(JarModel.Layer.CONTENT, shaded, order, 0, round.get(i).points()));
		}
	}

	private static int channel(double value)
	{
		return (int) Math.min(255, value);
	}
}
