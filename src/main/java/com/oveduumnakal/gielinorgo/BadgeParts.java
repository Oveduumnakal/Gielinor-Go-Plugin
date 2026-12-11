/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The flat shapes a city's badge is drawn from. Coordinates run x to the right and y up from the middle of the badge.
 * Holds no RuneLite types.
 */
final class BadgeParts
{
	/** How many corners a full circle is drawn with. */
	private static final int ROUND = 24;

	/** One filled shape: its outline and its colour. */
	static final class Part
	{
		private final Color color;
		private final double[][] outline;

		private Part(Color color, double[][] outline)
		{
			this.color = color;
			this.outline = outline;
		}

		/** @return the colour of the shape */
		Color color()
		{
			return color;
		}

		/** @return the corners, each an x and a y; callers must not change them */
		double[][] outline()
		{
			return outline;
		}
	}

	private BadgeParts()
	{
	}

	/**
	 * @param xy the corners, as x and y in turn
	 * @return the corners as points
	 */
	static double[][] points(double... xy)
	{
		double[][] out = new double[xy.length / 2][];
		for (int i = 0; i < out.length; i++)
			out[i] = new double[] {xy[2 * i], xy[2 * i + 1]};

		return out;
	}

	/**
	 * @param color the colour
	 * @param xy the corners, as x and y in turn
	 * @return a shape with those corners
	 */
	static Part poly(Color color, double... xy)
	{
		return new Part(color, points(xy));
	}

	/**
	 * @param color the colour
	 * @param left the left edge
	 * @param bottom the bottom edge
	 * @param right the right edge
	 * @param top the top edge
	 * @return a rectangle
	 */
	static Part box(Color color, double left, double bottom, double right, double top)
	{
		return poly(color, left, bottom, right, bottom, right, top, left, top);
	}

	/**
	 * @param color the colour
	 * @param cx the middle, across
	 * @param cy the middle, up
	 * @param rx half the width
	 * @param ry half the height
	 * @return an oval
	 */
	static Part oval(Color color, double cx, double cy, double rx, double ry)
	{
		double[][] out = new double[ROUND][];
		for (int i = 0; i < ROUND; i++)
		{
			double a = 2 * Math.PI * i / ROUND;
			out[i] = new double[] {cx + rx * Math.cos(a), cy + ry * Math.sin(a)};
		}

		return new Part(color, out);
	}

	/**
	 * @param color the colour
	 * @param cx the middle, across
	 * @param cy the middle, up
	 * @param radius the radius
	 * @return a circle
	 */
	static Part disc(Color color, double cx, double cy, double radius)
	{
		return oval(color, cx, cy, radius, radius);
	}

	/**
	 * @param color the colour
	 * @param cx the middle, across
	 * @param cy the middle, up
	 * @param outer how far the points reach
	 * @param inner how far the dips between them reach
	 * @param count how many points, the first pointing up
	 * @return a star
	 */
	static Part star(Color color, double cx, double cy, double outer, double inner, int count)
	{
		double[][] out = new double[count * 2][];
		for (int i = 0; i < out.length; i++)
		{
			double a = Math.PI / 2 + Math.PI * i / count;
			double r = i % 2 == 0 ? outer : inner;
			out[i] = new double[] {cx + r * Math.cos(a), cy + r * Math.sin(a)};
		}

		return new Part(color, out);
	}

	/**
	 * @param cx the middle of the circle, across
	 * @param cy the middle of the circle, up
	 * @param radius the radius
	 * @param from the angle to start at, in degrees, anticlockwise from the right
	 * @param to the angle to end at
	 * @return points along that part of the circle
	 */
	static List<double[]> arc(double cx, double cy, double radius, double from, double to)
	{
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i <= ROUND / 2; i++)
		{
			double a = Math.toRadians(from + (to - from) * i / (ROUND / 2));
			out.add(new double[] {cx + radius * Math.cos(a), cy + radius * Math.sin(a)});
		}

		return out;
	}

	/**
	 * @param color the colour
	 * @param curve the points of a curved side, from {@link #arc}
	 * @param xy the rest of the corners, as x and y in turn
	 * @return the shape that follows the curve and then the corners
	 */
	static Part curved(Color color, List<double[]> curve, double... xy)
	{
		List<double[]> out = new ArrayList<>(curve);
		Collections.addAll(out, points(xy));
		return new Part(color, out.toArray(new double[0][]));
	}

	/**
	 * Draws a thick line through some points.
	 *
	 * @param color the colour
	 * @param width how thick
	 * @param xy the points, as x and y in turn
	 * @return one shape for each stretch of the line and one for each joint
	 */
	static List<Part> line(Color color, double width, double... xy)
	{
		double[][] through = points(xy);
		List<Part> out = new ArrayList<>();
		for (int i = 0; i + 1 < through.length; i++)
		{
			double[] a = through[i];
			double[] b = through[i + 1];
			double length = Math.max(1e-6, Math.hypot(b[0] - a[0], b[1] - a[1]));
			double dx = -(b[1] - a[1]) / length * width / 2;
			double dy = (b[0] - a[0]) / length * width / 2;
			out.add(poly(color, a[0] + dx, a[1] + dy, b[0] + dx, b[1] + dy, b[0] - dx, b[1] - dy, a[0] - dx,
				a[1] - dy));
		}

		for (double[] joint : through)
			out.add(disc(color, joint[0], joint[1], width / 2));

		return out;
	}

	/**
	 * @param parts some shapes
	 * @param degrees how far to turn them about the middle, anticlockwise
	 * @return the shapes, turned
	 */
	static List<Part> turned(List<Part> parts, double degrees)
	{
		double c = Math.cos(Math.toRadians(degrees));
		double s = Math.sin(Math.toRadians(degrees));
		List<Part> out = new ArrayList<>();
		for (Part part : parts)
		{
			double[][] moved = new double[part.outline.length][];
			for (int i = 0; i < moved.length; i++)
			{
				double[] p = part.outline[i];
				moved[i] = new double[] {p[0] * c - p[1] * s, p[0] * s + p[1] * c};
			}

			out.add(new Part(part.color, moved));
		}

		return out;
	}

	/**
	 * @param groups shapes and lists of shapes, in the order they are painted
	 * @return them all in one list
	 */
	static List<Part> all(Object... groups)
	{
		List<Part> out = new ArrayList<>();
		for (Object group : groups)
		{
			if (group instanceof Part)
			{
				out.add((Part) group);
				continue;
			}

			for (Object one : (List<?>) group)
				out.add((Part) one);
		}

		return Collections.unmodifiableList(out);
	}

	/**
	 * @param parts some shapes
	 * @return the shapes in a list
	 */
	static List<Part> list(Part... parts)
	{
		return Arrays.asList(parts);
	}
}
