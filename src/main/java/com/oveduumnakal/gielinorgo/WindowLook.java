/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/**
 * The colours and the material the plugin's windows are painted in, picked with the Theme setting. How the window
 * opens is the other half of its look, and is set apart from this. Holds no RuneLite types.
 */
public enum WindowLook
{
	/** RuneLite's own grey and orange, painted as solid fills with slanted sides. */
	RUNELITE_DARK("RuneLite dark", WindowAnimation.SMOOTH),

	/** The same greys as frosted glass with steel blue edges and silver accents. What a new player starts with. */
	GLASS_SILVER("Glass silver", WindowAnimation.SHARD),

	/** Bright parchment with ink edges, a leather header and a wax-red lead row. */
	FIELD_JOURNAL("Field journal", WindowAnimation.SKETCH);

	private final String label;
	private final WindowAnimation animation;

	WindowLook(String label, WindowAnimation animation)
	{
		this.label = label;
		this.animation = animation;
	}

	/** @return how the window, its parts and the creatures come and go in this theme; each theme has its own (#812) */
	WindowAnimation animation()
	{
		return animation;
	}

	/**
	 * Gives the theme that stands for the two settings that came before the Theme list, "Glass look" and "Glass
	 * border". Bronze glass is gone and Field journal took its place (#794).
	 *
	 * @param glassLook what "Glass look" was saved as, or null when it was not
	 * @param glassBorder what "Glass border" was saved as, or null when it was not
	 * @return the theme
	 */
	static WindowLook ofOldSettings(String glassLook, String glassBorder)
	{
		if ("false".equals(glassLook))
			return RUNELITE_DARK;

		return "BRONZE".equals(glassBorder) ? FIELD_JOURNAL : GLASS_SILVER;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
