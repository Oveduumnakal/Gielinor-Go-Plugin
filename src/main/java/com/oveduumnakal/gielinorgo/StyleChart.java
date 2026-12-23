/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/**
 * The five combat styles at the corners of a pentagon, with an arrow from each to the two it beats: one along the
 * edge to the next corner clockwise and one across the star to the corner after that. While motion loops, each style
 * is picked out in turn for {@link #TURN_MS}: its two arrows to the styles it beats turn green, the two from the
 * styles that beat it turn red, and the others fade back. Over {@link #BLEND_MS} the ring glides along the edge to the
 * next style and each arrow that changes eases through its faded colour into the new one. Holds no RuneLite types.
 */
final class StyleChart
{
	/** The styles clockwise from the top; each beats the two that follow it. */
	static final CombatType[] CLOCKWISE =
		{CombatType.STAB, CombatType.SLASH, CombatType.RANGED, CombatType.CRUSH, CombatType.MAGIC};

	/** How long each style stays picked out, in milliseconds. */
	static final long TURN_MS = 1000;

	/** How long the colours and the ring take to pass from one style to the next, in milliseconds. */
	static final long BLEND_MS = 600;

	private static final String LEGEND = "beats";
	private static final String LOSES = "loses to";
	private static final float FADED = 0.3f;
	private static final double WIDEST = Math.sin(Math.toRadians(72));
	private static final double LOWEST = Math.sin(Math.toRadians(54));
	private static final double CLEAR = 0.72;

	private StyleChart()
	{
	}

	/**
	 * Draws the chart as large as the room allows, in its middle.
	 *
	 * @param g the graphics
	 * @param style the window style
	 * @param room where it may draw
	 * @param text draws the words
	 * @param nowMs the clock, for which style is picked out
	 * @param mode the motion mode; nothing is picked out unless motion loops
	 */
	static void draw(Graphics2D g, WindowStyle style, Rectangle room, PageText text, long nowMs, MotionMode mode)
	{
		int picked = picked(nowMs, mode);
		int before = picked < 0 ? -1 : Math.floorMod(picked - 1, CLOCKWISE.length);
		double blend = blend(nowMs, mode);
		Font small = style.font(WindowFonts.Face.SMALL, IntroChoices.SMALL_UNITS);
		FontMetrics fm = g.getFontMetrics(small);
		int row = fm.getHeight();
		int name = 0;
		for (CombatType type : CLOCKWISE)
			name = Math.max(name, fm.stringWidth(type.label()) + 2);

		int icon = Math.max(1, Math.min(row * 5 / 2, room.height / 5));
		double wide = (room.width - Math.max(icon, name)) / (2 * WIDEST);
		double high = (room.height - icon - 2 * row) / (1 + LOWEST);
		double radius = Math.max(0.0, Math.min(wide, high));
		double tall = radius * (1 + LOWEST) + icon + 2 * row;
		double middle = room.getCenterX();
		double centre = room.y + (room.height - tall) / 2 + row + icon / 2.0 + radius;
		Point2D[] corners = new Point2D[CLOCKWISE.length];
		for (int i = 0; i < corners.length; i++)
		{
			double angle = Math.toRadians(-90 + 360.0 * i / corners.length);
			corners[i] = new Point2D.Double(middle + radius * Math.cos(angle), centre + radius * Math.sin(angle));
		}

		Graphics2D lines = (Graphics2D) g.create();
		lines.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		lines.setColor(style.color(ThemeColor.SUBTEXT));
		lines.setStroke(new BasicStroke(Math.max(1f, icon / 14f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		double head = Math.max(4.0, icon * 0.4);
		Color plain = style.color(ThemeColor.SUBTEXT);
		Color strong = style.color(ThemeColor.HP_FILL);
		Color weak = style.color(ThemeColor.HP_DANGER);
		for (int i = 0; i < corners.length; i++)
		{
			for (int step = 1; step <= 2; step++)
			{
				int target = (i + step) % corners.length;
				Color was = colour(before, i, target, plain, strong, weak);
				Color now = colour(picked, i, target, plain, strong, weak);
				Color rest = WindowTheme.fade(plain, FADED);
				lines.setColor(blend < 0.5 ? mix(was, rest, 2 * blend) : mix(rest, now, 2 * blend - 1));
				arrow(lines, corners[i], corners[target], icon * CLEAR, head);
			}
		}

		double legendY = room.y + row;
		double left = room.x + head;
		legend(lines, g, text, small, fm, left, legendY, head, row, picked < 0 ? plain : strong, LEGEND);
		if (picked >= 0)
			legend(lines, g, text, small, fm, left, legendY + row, head, row, weak, LOSES);

		lines.dispose();

		Color saved = g.getColor();
		g.setColor(style.color(ThemeColor.TEXT));
		for (int i = 0; i < corners.length; i++)
		{
			CombatType type = CLOCKWISE[i];
			Point2D at = corners[i];
			if (i == picked)
			{
				Point2D from = corners[before];
				double x = from.getX() + (at.getX() - from.getX()) * blend;
				double y = from.getY() + (at.getY() - from.getY()) * blend;
				style.pickedRing(g, new Ellipse2D.Double(x - icon * 0.62, y - icon * 0.62, icon * 1.24, icon * 1.24),
					ThemeColor.ACCENT);
			}

			StyleIcons.draw(g, type, at.getX() - icon / 2.0, at.getY() - icon / 2.0, icon);
			boolean low = at.getY() > centre;
			int y = (int) Math.round(low ? at.getY() + icon / 2.0 : at.getY() - icon / 2.0 - row);
			int width = fm.stringWidth(type.label()) + 2;
			Rectangle box = new Rectangle((int) Math.round(at.getX() - width / 2.0), y, width, row);
			text.draw(g, type.label(), box, small, ThemeColor.TEXT, PageText.Align.LEFT);
		}

		g.setColor(saved);
	}

	/**
	 * @param nowMs the clock
	 * @param mode the motion mode
	 * @return the place in {@link #CLOCKWISE} of the style picked out now, or -1 when motion does not loop
	 */
	static int picked(long nowMs, MotionMode mode)
	{
		if (!mode.loops())
			return -1;

		return (int) Math.floorMod(nowMs / TURN_MS, (long) CLOCKWISE.length);
	}

	/**
	 * @param nowMs the clock
	 * @param mode the motion mode
	 * @return how far the passage from the last style to the one picked out now has gone, eased, from 0 to 1
	 */
	static double blend(long nowMs, MotionMode mode)
	{
		if (!mode.loops())
			return 1.0;

		double into = Math.floorMod(nowMs, TURN_MS) / (double) BLEND_MS;
		return into >= 1.0 ? 1.0 : Easing.IN_OUT_SINE.apply(into);
	}

	/** @return an arrow's colour while the given style is picked out, or plain when none is */
	private static Color colour(int picked, int from, int to, Color plain, Color strong, Color weak)
	{
		if (picked < 0)
			return plain;

		if (picked == from)
			return strong;

		return picked == to ? weak : WindowTheme.fade(plain, FADED);
	}

	/** @return the colour a share of the way from one to the other, alpha included */
	private static Color mix(Color from, Color to, double share)
	{
		double t = Math.max(0.0, Math.min(1.0, share));
		return new Color(part(from.getRed(), to.getRed(), t), part(from.getGreen(), to.getGreen(), t),
			part(from.getBlue(), to.getBlue(), t), part(from.getAlpha(), to.getAlpha(), t));
	}

	private static int part(int from, int to, double t)
	{
		return (int) Math.round(from + (to - from) * t);
	}

	/** One legend row: a short arrow in the colour, then its word. */
	private static void legend(Graphics2D lines, Graphics2D g, PageText text, Font small, FontMetrics fm, double left,
		double y, double head, int row, Color colour, String word)
	{
		lines.setColor(colour);
		arrow(lines, new Point2D.Double(left, y), new Point2D.Double(left + 2 * head, y), 0, head);
		Rectangle box = new Rectangle((int) Math.round(left + 2 * head + 3), (int) Math.round(y - row / 2.0),
			fm.stringWidth(word) + 2, row);
		text.draw(g, word, box, small, ThemeColor.SUBTEXT, PageText.Align.LEFT);
	}

	/** A line from one point towards another, stopping short of both by the gap, with its head at the far end. */
	private static void arrow(Graphics2D g, Point2D from, Point2D to, double gap, double head)
	{
		double length = from.distance(to);
		if (length <= 2 * gap + head)
			return;

		double dx = (to.getX() - from.getX()) / length;
		double dy = (to.getY() - from.getY()) / length;
		double tipX = to.getX() - dx * gap;
		double tipY = to.getY() - dy * gap;
		double baseX = tipX - dx * head;
		double baseY = tipY - dy * head;
		g.draw(new Line2D.Double(from.getX() + dx * gap, from.getY() + dy * gap, baseX, baseY));
		Path2D point = new Path2D.Double();
		point.moveTo(tipX, tipY);
		point.lineTo(baseX - dy * head / 2, baseY + dx * head / 2);
		point.lineTo(baseX + dy * head / 2, baseY - dx * head / 2);
		point.closePath();
		g.fill(point);
	}
}
