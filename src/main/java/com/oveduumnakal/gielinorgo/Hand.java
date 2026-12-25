/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.Random;

/**
 * The hand one drawing of the Field journal theme is made by: how loose it is, and the chance its lines, strokes and
 * letters stray by. The same hand draws the same thing the same way every time, so a drawing stays as it is while it is
 * on screen, and another hand draws everything a little differently. The window has one for as long as it is open, and
 * each page, menu, dialog and pop-up has its own. Used on the thread that paints. Holds no RuneLite types.
 */
final class Hand
{
	/** How loose a hand is at least and at most. */
	private static final double SLIGHT = 0.7;
	private static final double MEDIUM = 1.2;

	private static final long STEADY = 802;

	/** How many places there are within a pixel. */
	private static final double PARTS = 32;
	private static final Random PICK = new Random();
	private static volatile Hand only;

	final double loose;
	final long seed;

	/** Whether only what is inked is drawn, with plain fills instead of pencil strokes. */
	final boolean inkOnly;

	private double fromX;
	private double fromY;

	/**
	 * @param loose how loose it is, about 1
	 * @param seed picks how it strays
	 */
	Hand(double loose, long seed)
	{
		this(loose, seed, false);
	}

	private Hand(double loose, long seed, boolean inkOnly)
	{
		this.loose = loose;
		this.seed = seed;
		this.inkOnly = inkOnly;
	}

	/** @return the hand of whatever has not picked one, always the same */
	static Hand steady()
	{
		return new Hand((SLIGHT + MEDIUM) / 2, STEADY);
	}

	/** @return another hand, for something that opens now */
	static Hand next()
	{
		Hand held = only;
		if (held != null)
			return new Hand(held.loose, held.seed);

		return new Hand(SLIGHT + (MEDIUM - SLIGHT) * PICK.nextDouble(), PICK.nextLong());
	}

	/**
	 * Gives the same hand every time from now on, so pictures can be compared.
	 *
	 * @param hand the hand, or null to pick again
	 */
	static void only(Hand hand)
	{
		only = hand;
	}

	/** @return this hand without its pencil strokes, for finding the lines the Sketch animation inks */
	Hand inkOnly()
	{
		Hand out = new Hand(loose, seed, true);
		out.from(fromX, fromY);
		return out;
	}

	/** @return this hand with its pencil strokes, for what is drawn the same with and without them */
	Hand whole()
	{
		if (!inkOnly)
			return this;

		Hand out = new Hand(loose, seed);
		out.from(fromX, fromY);
		return out;
	}

	/**
	 * Says where the things drawn next are measured from. What moves as a whole, such as a list that scrolls or a tip
	 * that follows the pointer, is measured from a point that moves with it, or it would be drawn anew at every step.
	 *
	 * @param x the point, across
	 * @param y the point, down
	 */
	void from(double x, double y)
	{
		fromX = x;
		fromY = y;
	}

	/**
	 * Gives the chance for drawing one thing.
	 *
	 * @param box where the thing is
	 * @param salt tells apart what is drawn in the same place
	 * @return the numbers, the same ones for the same thing
	 */
	Random chance(Rectangle2D box, int salt)
	{
		return new Random(Math.round(box.getX() - fromX) * 73_856_093L ^ Math.round(box.getY() - fromY) * 19_349_663L
			^ Math.round(box.getWidth()) * 83_492_791L ^ Math.round(box.getHeight()) * 2_654_435_761L ^ salt * 7_919L
			^ seed * 0x9E3779B97F4A7C15L);
	}

	/**
	 * Gives what decides how something at this place is drawn: two of them are drawn alike when these are equal.
	 *
	 * @param box where it is
	 * @return the hand and the place as this hand measures it
	 */
	Object place(Rectangle2D box)
	{
		return Arrays.asList(seed, loose, inkOnly, Math.round((box.getX() - fromX) * PARTS),
			Math.round((box.getY() - fromY) * PARTS));
	}

	/**
	 * @param chance where the number comes from
	 * @param most the most it strays
	 * @return a number between minus the most and the most
	 */
	static double off(Random chance, double most)
	{
		return (chance.nextDouble() * 2 - 1) * most;
	}

	/**
	 * Adds one stroke between two points: it bends a little and its ends miss a little, a long one less for its length.
	 * After rough.js, which Excalidraw draws with.
	 *
	 * @param path the path the stroke is added to
	 * @param x1 where it starts
	 * @param y1 where it starts
	 * @param x2 where it ends
	 * @param y2 where it ends
	 * @param chance how it strays
	 * @param rough how much it strays
	 * @param miss how far its ends miss, in pixels
	 */
	static void line(Path2D path, double x1, double y1, double x2, double y2, Random chance, double rough, double miss)
	{
		double length = Math.hypot(x2 - x1, y2 - y1);
		double gain = length < 200 ? 1 : length > 500 ? 0.4 : 1.233334 - 0.0016668 * length;
		double k = rough * gain;
		double sway = Math.min(2, length / 10) * k;
		double at = 0.2 + chance.nextDouble() * 0.2;
		double bendX = off(chance, (y2 - y1) / 80) * k;
		double bendY = off(chance, (x1 - x2) / 80) * k;
		double end = miss * k;
		path.moveTo(x1 + off(chance, end), y1 + off(chance, end));
		path.curveTo(bendX + x1 + (x2 - x1) * at + off(chance, sway), bendY + y1 + (y2 - y1) * at + off(chance, sway),
			bendX + x1 + 2 * (x2 - x1) * at + off(chance, sway), bendY + y1 + 2 * (y2 - y1) * at + off(chance, sway),
			x2 + off(chance, end), y2 + off(chance, end));
	}
}
