/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.util.HashMap;
import java.util.Map;

import net.runelite.api.JagexColor;

/**
 * What the faces of a creature show while it is drawn in Sketch: nothing, the bare sheet, or their own colours. The
 * lines on it are {@link CreatureThreads}'.
 */
final class CreatureSketch
{
	/** What is being drawn. */
	enum Kind
	{
		/** It comes out: a sheet from the feet up, then the lines, then the colours. */
		APPEAR(false),

		/** It goes into a jar: colours and sheet go, then the lines are pulled in like threads. */
		CATCH(true),

		/** It gets out of a jar: the threads fly back into place, then sheet and colours follow. */
		FREE(false),

		/** It runs off: colours, sheet and lines go from the head down. */
		RUN(true);

		private final boolean leaves;

		Kind(boolean leaves)
		{
			this.leaves = leaves;
		}

		/** @return whether the creature is gone when it ends */
		boolean leaves()
		{
			return leaves;
		}
	}

	private static final int UNSEEN = 255;
	private static final int LEVELS = 12;
	private static final double WAVE = 0.18;
	private static final double WAVE_LENGTH = 0.05;

	/** How low and dark a face lies to count as the shadow under a creature, in model units and lightness. */
	private static final double SHADOW_BAND = 6;
	private static final int SHADOW_LIGHT = 8;
	private static final int SHADOW_CLEAR = 40;

	private final Kind kind;
	private final short paper;
	private final float[] sheetKeys;
	private final float[] colourKeys;
	private final boolean[] shadow;
	private final Map<Integer, Short> mixed = new HashMap<>();

	/**
	 * @param kind what is being drawn
	 * @param paper the colour of the bare sheet in the game's packed form
	 * @param keys when each face has its turn, from 0 to 1, as {@link ModelAssembly} orders them
	 * @param colourKeys the same for the colours that wash in
	 * @param shadow which faces are the creature's shadow, which never turns to paper
	 */
	CreatureSketch(Kind kind, short paper, float[] keys, float[] colourKeys, boolean[] shadow)
	{
		this.kind = kind;
		this.paper = paper;
		this.sheetKeys = keys;
		this.colourKeys = colourKeys;
		this.shadow = shadow;
	}

	/** @return what is being drawn */
	Kind kind()
	{
		return kind;
	}

	/**
	 * @param p how far something has got
	 * @param from where a part of it starts
	 * @param to where that part ends
	 * @return how far that part has got, from 0 to 1
	 */
	static double ramp(double p, double from, double to)
	{
		return Math.max(0.0, Math.min(1.0, (p - from) / (to - from)));
	}

	private static double wave(double key, double p, double front)
	{
		return ramp(p, key * (1.0 - front), key * (1.0 - front) + front);
	}

	/**
	 * @param kind what is being drawn
	 * @param key when the face has its turn
	 * @param p how far the drawing has got, from 0 to 1
	 * @return how much of the face's own colour shows, from 0 for bare paper to 1
	 */
	static double colour(Kind kind, double key, double p)
	{
		switch (kind)
		{
			case APPEAR:
				return wave(key, ramp(p, 0.52, 1.0), 0.22);
			case FREE:
				return wave(key, ramp(p, 0.55, 1.0), 0.25);
			case CATCH:
				return 1.0 - wave(key, ramp(p, 0.0, 0.34), 0.3);
			default:
				return 1.0 - wave(key, ramp(p, 0.0, 0.55), 0.35);
		}
	}

	/**
	 * @param kind what is being drawn
	 * @param key when the face has its turn
	 * @param p how far the drawing has got, from 0 to 1
	 * @return how much of the face is there at all, paper or coloured, from 0 to 1
	 */
	static double sheet(Kind kind, double key, double p)
	{
		switch (kind)
		{
			case APPEAR:
				return wave(key, ramp(p, 0.0, 0.3), 0.3);
			case FREE:
				return wave(key, ramp(p, 0.38, 0.68), 0.4);
			case CATCH:
				return 1.0 - wave(key, ramp(p, 0.16, 0.55), 0.3);
			default:
				return 1.0 - wave(key, ramp(p, 0.28, 0.8), 0.3);
		}
	}

	/**
	 * Sets a model's faces for one moment, in place.
	 *
	 * @param colors one colour per face in the game's packed form; may be null
	 * @param transparencies one value per face, 0 for solid up to 255 for unseen
	 * @param textures one texture id per face, -1 for none; may be null
	 * @param p how far the drawing has got, from 0 to 1
	 */
	void paint(short[] colors, byte[] transparencies, short[] textures, double p)
	{
		int faces = Math.min(sheetKeys.length, transparencies.length);
		for (int face = 0; face < faces; face++)
		{
			double colour = colour(kind, colourKeys[face], p);
			double sheet = sheet(kind, sheetKeys[face], p);
			if (shadow[face])
			{
				transparencies[face] = (byte) ModelAssembly.fade(transparencies[face] & UNSEEN,
					Math.min(colour, sheet));
				continue;
			}

			transparencies[face] = (byte) ModelAssembly.fade(transparencies[face] & UNSEEN, sheet);
			if (colour >= 1.0 || colors == null || face >= colors.length)
				continue;

			boolean textured = textures != null && face < textures.length && textures[face] != -1;
			if (!textured)
			{
				colors[face] = mix(colors[face], colour);
			}
			else if (colour < 0.5)
			{
				textures[face] = -1;
				colors[face] = paper;
			}
		}
	}

	private short mix(short own, double share)
	{
		int level = (int) Math.round(share * LEVELS);
		if (level <= 0)
			return paper;

		if (level >= LEVELS)
			return own;

		return mixed.computeIfAbsent((own & 0xFFFF) * (LEVELS + 1) + level, key -> JagexColor.rgbToHSL(
			ShardStream.mix(PortraitPainter.color(paper).getRGB(), PortraitPainter.color(own).getRGB(),
				level / (double) LEVELS), 1.0));
	}

	/**
	 * Makes an order uneven, so colour washes in with a wavy front instead of a straight one.
	 *
	 * @param keys when each face has its turn
	 * @param x vertex x coordinates
	 * @param y vertex y coordinates
	 * @param z vertex z coordinates
	 * @param corner each face's first corner
	 * @return the uneven order, from 0 to 1
	 */
	static float[] wavy(float[] keys, float[] x, float[] y, float[] z, int[] corner)
	{
		float[] wavy = new float[keys.length];
		for (int face = 0; face < keys.length; face++)
		{
			int v = corner[face];
			double at = v < 0 || v >= Math.min(x.length, Math.min(y.length, z.length)) ? 0
				: Math.sin(x[v] * WAVE_LENGTH + 1) * Math.sin(y[v] * WAVE_LENGTH + 2) * Math.cos(z[v] * WAVE_LENGTH);
			wavy[face] = (float) Math.max(0.0, Math.min(1.0, keys[face] * (1.0 - WAVE) + WAVE * (0.5 + at / 2)));
		}

		return wavy;
	}

	/**
	 * Finds the flat dark faces on the ground that some creatures carry as their shadow.
	 *
	 * @param y vertex y coordinates; up is negative
	 * @param corners each face's three corners
	 * @param faces how many faces there are
	 * @param colors one packed colour per face; may be null
	 * @param transparencies one value per face; may be null
	 * @return for each face, whether it is shadow
	 */
	static boolean[] shadows(float[] y, int[][] corners, int faces, short[] colors, byte[] transparencies)
	{
		double ground = -Double.MAX_VALUE;
		for (float at : y)
			ground = Math.max(ground, at);

		boolean[] shadow = new boolean[faces];
		for (int face = 0; face < faces; face++)
		{
			boolean low = true;
			for (int[] corner : corners)
				low &= corner[face] >= 0 && corner[face] < y.length && y[corner[face]] >= ground - SHADOW_BAND;

			boolean dark = colors != null && face < colors.length
				&& JagexColor.unpackLuminance(colors[face]) < SHADOW_LIGHT;
			boolean clear = transparencies != null && face < transparencies.length
				&& (transparencies[face] & UNSEEN) > SHADOW_CLEAR;
			shadow[face] = low && (dark || clear);
		}

		return shadow;
	}
}
