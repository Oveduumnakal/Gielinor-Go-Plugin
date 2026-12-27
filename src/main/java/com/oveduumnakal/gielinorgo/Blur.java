/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** Blurs one colour of a picture, kept as a number for each pixel. Holds no RuneLite types. */
final class Blur
{
	private Blur()
	{
	}

	/**
	 * Gives each pixel the mean of the square of pixels round it.
	 *
	 * @param from the numbers, row by row
	 * @param width how wide the picture is
	 * @param height how high the picture is
	 * @param reach how many pixels the square goes to each side
	 * @return the blurred numbers
	 */
	static float[] soft(float[] from, int width, int height, int reach)
	{
		return blurred(blurred(from, width, height, 1, width, reach), height, width, width, 1, reach);
	}

	/** Gives the mean of so many pixels on both sides along each line, by keeping a running sum. */
	private static float[] blurred(float[] from, int length, int lines, int step, int next, int reach)
	{
		float[] out = new float[from.length];
		for (int line = 0; line < lines; line++)
		{
			double sum = 0;
			int count = 0;
			for (int i = 0; i < Math.min(reach, length); i++, count++)
				sum += from[line * next + i * step];

			for (int i = 0; i < length; i++)
			{
				if (i + reach < length)
				{
					sum += from[line * next + (i + reach) * step];
					count++;
				}

				if (i - reach > 0)
				{
					sum -= from[line * next + (i - reach - 1) * step];
					count--;
				}

				out[line * next + i * step] = (float) (sum / count);
			}
		}

		return out;
	}
}
