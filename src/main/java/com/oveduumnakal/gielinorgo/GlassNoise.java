/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** Chance that comes out the same every time, for the streaks and the small differences in stained glass. */
final class GlassNoise
{
	private GlassNoise()
	{
	}

	/**
	 * @param a one number
	 * @param b another
	 * @return a number from 0 to 1 that belongs to the two
	 */
	static double of(int a, int b)
	{
		int n = a * 374761393 + b * 668265263;
		n = (n ^ n >>> 13) * 1274126177;
		return ((n ^ n >>> 16) & 0xFFFF) / 65535.0;
	}

	/**
	 * Gives noise that changes smoothly from place to place, in lumps about one wide.
	 *
	 * @param x the place across
	 * @param y the place down
	 * @return from 0 to 1
	 */
	static double at(double x, double y)
	{
		int left = (int) Math.floor(x);
		int top = (int) Math.floor(y);
		double u = eased(x - left);
		double v = eased(y - top);
		double above = of(left, top) * (1 - u) + of(left + 1, top) * u;
		double below = of(left, top + 1) * (1 - u) + of(left + 1, top + 1) * u;
		return above * (1 - v) + below * v;
	}

	private static double eased(double t)
	{
		return t * t * (3 - 2 * t);
	}
}
