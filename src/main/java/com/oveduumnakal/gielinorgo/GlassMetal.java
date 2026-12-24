/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

import java.awt.Color;

/**
 * The metal of the Glass silver theme. It sets two things: the thin steel blue border round raised and pressed-in
 * elements and pop-ups, three colours of one metal (light, middle, dark) so a 1 pixel line reads as polished metal;
 * and the neutral silver that stands for "active" in place of a flat orange (the primary button, the lead row,
 * experience bars, the active tab's label and underline). The silver is kept off blue so the jar bar, which is light
 * blue, stays different from the experience bar. Holds no RuneLite types.
 */
final class GlassMetal
{
	/** The one metal glass has. */
	static final GlassMetal SILVER = new GlassMetal(new int[] {0xD6F1FF, 0x7FD3F7, 0x3F7896},
		new int[] {0xF1F1F0, 0xA9A9A7, 0x6E6E6D}, 0x8C8C8A, 0xC9C9C7, 0xE9E9E8, 0x181818);

	private final Color[] border;
	private final Color[] accent;
	private final Color litLow;
	private final int lead;
	private final int leadEdge;
	private final int accentText;

	private GlassMetal(int[] border, int[] accent, int litLow, int lead, int leadEdge, int accentText)
	{
		this.border = colors(border);
		this.accent = colors(accent);
		this.litLow = new Color(litLow);
		this.lead = lead;
		this.leadEdge = leadEdge;
		this.accentText = accentText;
	}

	private static Color[] colors(int[] rgb)
	{
		Color[] out = new Color[rgb.length];
		for (int i = 0; i < rgb.length; i++)
			out[i] = new Color(rgb[i]);

		return out;
	}

	/** @return the colour of the border at the top edge */
	Color high()
	{
		return border[0];
	}

	/** @return the colour of the border half way down */
	Color middle()
	{
		return border[1];
	}

	/** @return the colour of the border at the bottom edge */
	Color low()
	{
		return border[2];
	}

	/** @return the light end of the accent metal: the top of an accent fill, the active tab's label */
	Color accentHigh()
	{
		return accent[0];
	}

	/** @return the body colour of the accent metal, the flat accent of the solid look */
	Color accentMid()
	{
		return accent[1];
	}

	/** @return the dark end of the accent metal: the bottom of an accent fill */
	Color accentLow()
	{
		return accent[2];
	}

	/**
	 * @return the dark end of the metal of a lit row, such as the lead row: lighter than {@link #accentLow}, so the
	 *         dark text and signs on the row read down to its foot (#726)
	 */
	Color litLow()
	{
		return litLow;
	}

	/** @return the fill of the lead row as an RGB value */
	int leadRgb()
	{
		return lead;
	}

	/** @return the edge of the lead row as an RGB value */
	int leadEdgeRgb()
	{
		return leadEdge;
	}

	/** @return the colour of the text on the accent, as an RGB value */
	int accentTextRgb()
	{
		return accentText;
	}
}
