/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * Turns colours into Oklab and back: how light a colour is, then how red against green and how yellow against blue.
 * Equal steps look equally large, so light and colour can be changed apart. Tables stand in for the slow roots and
 * powers, close enough for a screen. Holds no RuneLite types.
 */
final class Oklab
{
	private static final int STEPS = 4096;

	/** Below this share of full light the roots are steep, so they are read from a table of their own. */
	private static final double DARK = 1 / 64.0;

	private static final float[] LINEAR = new float[256];
	private static final float[] ROOT = new float[STEPS + 2];
	private static final float[] DARK_ROOT = new float[STEPS + 2];
	private static final short[] SCREEN = new short[STEPS + 1];

	static
	{
		for (int i = 0; i < 256; i++)
		{
			double c = i / 255.0;
			LINEAR[i] = (float) (c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
		}

		for (int i = 0; i < ROOT.length; i++)
		{
			ROOT[i] = (float) Math.cbrt(i / (double) STEPS);
			DARK_ROOT[i] = (float) Math.cbrt(i * DARK / STEPS);
		}

		for (int i = 0; i <= STEPS; i++)
		{
			double c = i / (double) STEPS;
			SCREEN[i] = (short) Math.round(255 * (c <= 0.0031308 ? 12.92 * c
				: 1.055 * Math.pow(c, 1 / 2.4) - 0.055));
		}
	}

	private Oklab()
	{
	}

	/**
	 * Turns a colour into Oklab.
	 *
	 * @param rgb the colour
	 * @param out where the three numbers go
	 * @param at the place of the first
	 */
	static void of(int rgb, float[] out, int at)
	{
		float r = LINEAR[rgb >> 16 & 0xFF];
		float g = LINEAR[rgb >> 8 & 0xFF];
		float b = LINEAR[rgb & 0xFF];
		float l = root(0.41222147f * r + 0.53633254f * g + 0.05144599f * b);
		float m = root(0.2119035f * r + 0.6806995f * g + 0.10739696f * b);
		float s = root(0.08830246f * r + 0.28171884f * g + 0.6299787f * b);
		out[at] = 0.21045426f * l + 0.7936178f * m - 0.00407205f * s;
		out[at + 1] = 1.9779985f * l - 2.4285922f * m + 0.4505937f * s;
		out[at + 2] = 0.02590404f * l + 0.78277177f * m - 0.80867577f * s;
	}

	private static float root(float v)
	{
		boolean dark = v < DARK;
		float at = (float) (dark ? v / DARK : v) * STEPS;
		int i = Math.min(STEPS, (int) at);
		float[] table = dark ? DARK_ROOT : ROOT;
		return table[i] + (table[i + 1] - table[i]) * (at - i);
	}

	/**
	 * Turns Oklab into the nearest colour a screen can show.
	 *
	 * @param light how light, from 0 to 1
	 * @param red how red, or green below zero
	 * @param yellow how yellow, or blue below zero
	 * @return the colour, solid
	 */
	static int rgb(float light, float red, float yellow)
	{
		float l = light + 0.39633778f * red + 0.21580376f * yellow;
		float m = light - 0.105561346f * red - 0.06385417f * yellow;
		float s = light - 0.08948418f * red - 1.2914856f * yellow;
		l = l * l * l;
		m = m * m * m;
		s = s * s * s;
		return 0xFF000000 | screen(4.0767417f * l - 3.3077116f * m + 0.23096994f * s) << 16
			| screen(-1.268438f * l + 2.6097574f * m - 0.34131938f * s) << 8
			| screen(-0.0041960863f * l - 0.7034186f * m + 1.7076147f * s);
	}

	private static int screen(float v)
	{
		return SCREEN[v <= 0 ? 0 : v >= 1 ? STEPS : (int) (v * STEPS + 0.5f)];
	}
}
